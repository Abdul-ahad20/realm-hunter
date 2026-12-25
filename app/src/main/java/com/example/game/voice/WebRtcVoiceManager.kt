package com.example.game.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.util.Log
import com.example.game.data.GameRepository
import com.example.game.engine.GamePhysics
import com.example.game.model.MapDefinition
import com.example.game.model.RoomMember
import com.example.game.model.Vec3
import com.example.game.model.VoiceChannel
import com.example.game.model.VoiceSignal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.ConcurrentHashMap

/**
 * Production WebRTC proximity voice chat engine with:
 * - Real Android AudioManager communication routing (speakerphone on API 24-37+ + AudioFocus)
 * - Proper SDP offer/answer sequencing & ICE candidate queueing (eliminates silent negotiation races)
 * - Works in BOTH Lobby (full volume) AND live 3D Matches (distance + wall occlusion)
 * - Strict Spectator voice isolation so caught players can never leak hiding spots
 * - Live voice status telemetry & per-player mute
 */
class WebRtcVoiceManager(
    context: Context,
    private val repository: GameRepository,
    private val localUid: String,
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var factory: PeerConnectionFactory? = null
    private var localAudioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    private val peers = ConcurrentHashMap<String, PeerConnection>()
    private val remoteTracks = ConcurrentHashMap<String, AudioTrack>()
    private val remoteDescReady = ConcurrentHashMap<String, Boolean>()
    private val pendingIceCandidates = ConcurrentHashMap<String, MutableList<IceCandidate>>()
    private val processedSignalIds = ConcurrentHashMap.newKeySet<String>()

    private var activeRoomId: String? = null
    private val _mutedUids = MutableStateFlow<Set<String>>(emptySet())
    val mutedUids: StateFlow<Set<String>> = _mutedUids.asStateFlow()

    private val _voiceStatus = MutableStateFlow("Ready")
    val voiceStatus: StateFlow<String> = _voiceStatus.asStateFlow()

    @Volatile var micEnabled: Boolean = false
        private set
    @Volatile var speakerEnabled: Boolean = true
        private set
    @Volatile var voiceVolume: Float = 0.95f

    @Volatile private var initialized = false

    @Synchronized
    fun initializeIfNeeded() {
        if (initialized) return
        try {
            configureAudioRouting(inRoom = true)
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(appContext)
                    .setEnableInternalTracer(false)
                    .createInitializationOptions()
            )
            val adm = JavaAudioDeviceModule.builder(appContext)
                .setUseHardwareAcousticEchoCanceler(true)
                .setUseHardwareNoiseSuppressor(true)
                .createAudioDeviceModule()
            factory = PeerConnectionFactory.builder()
                .setAudioDeviceModule(adm)
                .createPeerConnectionFactory()
            val constraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
            }
            localAudioSource = factory?.createAudioSource(constraints)
            localAudioTrack = factory?.createAudioTrack("rh_audio_$localUid", localAudioSource)?.apply {
                setEnabled(micEnabled)
                setVolume(1.0)
            }
            initialized = true
            _voiceStatus.value = "Voice Ready"
        } catch (e: Exception) {
            Log.w("WebRtcVoice", "WebRTC init unavailable: ${e.message}")
            _voiceStatus.value = "Audio Limited"
        }
    }

    /** Routes call audio cleanly to phone/PC speaker so voice is loud & clear instead of silent earpiece! */
    @Suppress("DEPRECATION")
    private fun configureAudioRouting(inRoom: Boolean) {
        val am = audioManager ?: return
        try {
            if (!inRoom) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    am.clearCommunicationDevice()
                } else {
                    am.isSpeakerphoneOn = false
                }
                am.mode = AudioManager.MODE_NORMAL
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                    audioFocusRequest = null
                }
                return
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest == null) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setWillPauseWhenDucked(false)
                    .build()
                audioFocusRequest = req
                am.requestAudioFocus(req)
            }

            am.mode = AudioManager.MODE_IN_COMMUNICATION
            am.isMicrophoneMute = !micEnabled

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val devices = am.availableCommunicationDevices
                val preferred = if (speakerEnabled) {
                    devices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                            it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                            it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    } ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                } else {
                    devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
                }
                if (preferred != null) {
                    am.setCommunicationDevice(preferred)
                }
            } else {
                am.isSpeakerphoneOn = speakerEnabled
            }
        } catch (e: Exception) {
            Log.w("WebRtcVoice", "Audio routing warning: ${e.message}")
        }
    }

    fun attachRoom(roomId: String) {
        if (activeRoomId == roomId) return
        detachRoom()
        activeRoomId = roomId
        initializeIfNeeded()
        configureAudioRouting(inRoom = true)
    }

    fun setMicActive(enabled: Boolean) {
        micEnabled = enabled
        if (enabled) initializeIfNeeded()
        audioManager?.let {
            try {
                it.isMicrophoneMute = !enabled
            } catch (_: Exception) {
            }
        }
        localAudioTrack?.setEnabled(enabled)
        if (activeRoomId != null) {
            configureAudioRouting(inRoom = true)
        }
        _voiceStatus.value = when {
            enabled -> "Mic Live"
            peers.isNotEmpty() -> "Connected"
            else -> "Voice Ready"
        }
    }

    fun setSpeakerActive(enabled: Boolean) {
        speakerEnabled = enabled
        if (activeRoomId != null) {
            configureAudioRouting(inRoom = true)
        }
        if (!enabled) {
            remoteTracks.values.forEach { it.setVolume(0.0) }
        } else {
            remoteTracks.values.forEach { it.setVolume(voiceVolume.toDouble()) }
        }
    }

    fun toggleMutePlayer(targetUid: String) {
        val current = _mutedUids.value.toMutableSet()
        if (targetUid in current) current.remove(targetUid) else current.add(targetUid)
        _mutedUids.value = current
        remoteTracks[targetUid]?.setVolume(if (targetUid in current || !speakerEnabled) 0.0 else voiceVolume.toDouble())
    }

    fun syncPeers(members: List<RoomMember>) {
        val roomId = activeRoomId ?: return
        val f = factory ?: return
        val others = members.map { it.userId }.filter { it != localUid }.toSet()

        val toRemove = peers.keys.filter { it !in others }
        for (uid in toRemove) {
            peers.remove(uid)?.close()
            remoteTracks.remove(uid)
            remoteDescReady.remove(uid)
            pendingIceCandidates.remove(uid)
        }

        for (peerUid in others) {
            if (!peers.containsKey(peerUid)) {
                val pc = createPeerConnection(roomId, peerUid, f) ?: continue
                peers[peerUid] = pc
                if (localUid < peerUid) {
                    val offerConstraints = MediaConstraints().apply {
                        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    }
                    pc.createOffer(object : SimpleSdpObserver() {
                        override fun onCreateSuccess(desc: SessionDescription?) {
                            desc ?: return
                            pc.setLocalDescription(object : SimpleSdpObserver() {
                                override fun onSetSuccess() {
                                    scope.launch {
                                        repository.sendVoiceSignal(roomId, peerUid, "OFFER", desc.description)
                                    }
                                }
                            }, desc)
                        }
                    }, offerConstraints)
                }
            }
        }
    }

    /** Keeps Lobby voice chat live & loud (everyone can hear each other clearly in Lobby). */
    fun updateLobbyVolumes(members: List<RoomMember>) {
        val muted = _mutedUids.value
        for (m in members) {
            if (m.userId == localUid) continue
            val track = remoteTracks[m.userId] ?: continue
            val canHear = speakerEnabled && m.userId !in muted && m.micEnabled
            track.setVolume(if (canHear) voiceVolume.toDouble() else 0.0)
        }
    }

    fun handleIncomingSignals(signals: List<VoiceSignal>) {
        val roomId = activeRoomId ?: return
        val f = factory ?: return
        for (sig in signals) {
            if (!processedSignalIds.add(sig.id)) continue
            scope.launch { repository.deleteVoiceSignal(roomId, sig.id) }
            val pc = peers[sig.fromUid] ?: createPeerConnection(roomId, sig.fromUid, f)?.also {
                peers[sig.fromUid] = it
            } ?: continue

            when (sig.signalType) {
                "OFFER" -> {
                    val sdp = SessionDescription(SessionDescription.Type.OFFER, sig.payload)
                    pc.setRemoteDescription(object : SimpleSdpObserver() {
                        override fun onSetSuccess() {
                            remoteDescReady[sig.fromUid] = true
                            flushPendingIce(sig.fromUid, pc)
                            val answerConstraints = MediaConstraints().apply {
                                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                            }
                            pc.createAnswer(object : SimpleSdpObserver() {
                                override fun onCreateSuccess(desc: SessionDescription?) {
                                    desc ?: return
                                    pc.setLocalDescription(object : SimpleSdpObserver() {
                                        override fun onSetSuccess() {
                                            scope.launch {
                                                repository.sendVoiceSignal(roomId, sig.fromUid, "ANSWER", desc.description)
                                            }
                                        }
                                    }, desc)
                                }
                            }, answerConstraints)
                        }
                    }, sdp)
                }
                "ANSWER" -> {
                    val sdp = SessionDescription(SessionDescription.Type.ANSWER, sig.payload)
                    pc.setRemoteDescription(object : SimpleSdpObserver() {
                        override fun onSetSuccess() {
                            remoteDescReady[sig.fromUid] = true
                            flushPendingIce(sig.fromUid, pc)
                        }
                    }, sdp)
                }
                "ICE" -> {
                    try {
                        val json = JSONObject(sig.payload)
                        val candidate = IceCandidate(
                            json.getString("sdpMid"),
                            json.getInt("sdpMLineIndex"),
                            json.getString("candidate")
                        )
                        if (remoteDescReady[sig.fromUid] == true) {
                            pc.addIceCandidate(candidate)
                        } else {
                            pendingIceCandidates.getOrPut(sig.fromUid) { mutableListOf() }.add(candidate)
                        }
                    } catch (e: Exception) {
                        Log.w("WebRtcVoice", "Malformed ICE candidate: ${e.message}")
                    }
                }
            }
        }
    }

    private fun flushPendingIce(peerUid: String, pc: PeerConnection) {
        val queued = pendingIceCandidates.remove(peerUid) ?: return
        for (ice in queued) {
            pc.addIceCandidate(ice)
        }
    }

    /**
     * Real 3D proximity attenuation, solid wall muffling, per-player mute,
     * AND strict Spectator voice channel isolation.
     */
    fun updateSpatialVolumes(
        map: MapDefinition,
        localPos: Vec3,
        localChannel: VoiceChannel,
        members: List<RoomMember>,
    ) {
        val muted = _mutedUids.value
        for (m in members) {
            if (m.userId == localUid) continue
            val track = remoteTracks[m.userId] ?: continue
            if (!speakerEnabled || m.userId in muted || !m.micEnabled) {
                track.setVolume(0.0)
                continue
            }
            if (localChannel != m.parsedVoiceChannel) {
                track.setVolume(0.0)
                continue
            }
            if (localChannel == VoiceChannel.SPECTATOR) {
                track.setVolume(voiceVolume.toDouble())
                continue
            }
            val otherPos = Vec3(m.posX.toFloat(), m.posY.toFloat(), m.posZ.toFloat())
            val dist = localPos.distanceTo(otherPos)
            val maxHearDist = 22f
            val distAtten = (1f - (dist / maxHearDist)).coerceIn(0f, 1f)
            val wallCount = GamePhysics.countOccludingWalls(map, localPos, otherPos)
            val wallAtten = when (wallCount) {
                0 -> 1.0f
                1 -> 0.56f
                2 -> 0.28f
                else -> 0.12f
            }
            track.setVolume((distAtten * distAtten * wallAtten * voiceVolume).toDouble())
        }
    }

    private fun attachRemoteTrack(peerUid: String, track: AudioTrack) {
        track.setEnabled(true)
        val initialVol = if (speakerEnabled && peerUid !in _mutedUids.value) voiceVolume.toDouble() else 0.0
        track.setVolume(initialVol)
        remoteTracks[peerUid] = track
    }

    private fun createPeerConnection(roomId: String, peerUid: String, f: PeerConnectionFactory): PeerConnection? {
        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
        )
        val config = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }
        val pc = f.createPeerConnection(config, object : PeerConnection.Observer {
            override fun onIceCandidate(candidate: IceCandidate?) {
                candidate ?: return
                val payload = JSONObject().apply {
                    put("sdpMid", candidate.sdpMid)
                    put("sdpMLineIndex", candidate.sdpMLineIndex)
                    put("candidate", candidate.sdp)
                }.toString()
                scope.launch { repository.sendVoiceSignal(roomId, peerUid, "ICE", payload) }
            }

            override fun onTrack(transceiver: RtpTransceiver?) {
                val track = transceiver?.receiver?.track()
                if (track is AudioTrack) {
                    attachRemoteTrack(peerUid, track)
                }
            }

            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                val track = receiver?.track()
                if (track is AudioTrack) {
                    attachRemoteTrack(peerUid, track)
                }
            }

            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                _voiceStatus.value = when (state) {
                    PeerConnection.IceConnectionState.CONNECTED,
                    PeerConnection.IceConnectionState.COMPLETED -> if (micEnabled) "Mic Live" else "Connected"
                    PeerConnection.IceConnectionState.CHECKING -> "Connecting…"
                    PeerConnection.IceConnectionState.DISCONNECTED,
                    PeerConnection.IceConnectionState.FAILED -> "Reconnecting…"
                    else -> _voiceStatus.value
                }
            }

            override fun onSignalingChange(s: PeerConnection.SignalingState?) {}
            override fun onIceConnectionReceivingChange(b: Boolean) {}
            override fun onIceGatheringChange(s: PeerConnection.IceGatheringState?) {}
            override fun onIceCandidatesRemoved(arr: Array<out IceCandidate>?) {}
            override fun onAddStream(stream: MediaStream?) {}
            override fun onRemoveStream(stream: MediaStream?) {}
            override fun onDataChannel(dc: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
        }) ?: return null

        localAudioTrack?.let { pc.addTrack(it, listOf("rh_stream_$localUid")) }
        return pc
    }

    fun detachRoom() {
        activeRoomId = null
        peers.values.forEach { it.close() }
        peers.clear()
        remoteTracks.clear()
        remoteDescReady.clear()
        pendingIceCandidates.clear()
        processedSignalIds.clear()
        micEnabled = false
        localAudioTrack?.setEnabled(false)
        configureAudioRouting(inRoom = false)
        _voiceStatus.value = "Ready"
    }

    fun dispose() {
        detachRoom()
        localAudioTrack?.dispose()
        localAudioSource?.dispose()
        factory?.dispose()
        factory = null
        initialized = false
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) { Log.w("WebRtcVoice", "SDP create fail: $error") }
        override fun onSetFailure(error: String?) { Log.w("WebRtcVoice", "SDP set fail: $error") }
    }
}
