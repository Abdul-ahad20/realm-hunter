package com.example.game

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.audio.SoundEngine
import com.example.game.data.GameRepository
import com.example.game.data.SettingsStore
import com.example.game.engine.CharacterRenderer
import com.example.game.engine.GamePhysics
import com.example.game.engine.PropAnimState
import com.example.game.engine.RenderFrameState
import com.example.game.engine.RenderPlayer
import com.example.game.maps.MapCatalog
import com.example.game.model.AnimState
import com.example.game.model.GameConstants
import com.example.game.model.GameRoom
import com.example.game.model.GraphicsQuality
import com.example.game.model.HidingSpotDef
import com.example.game.model.InteractiveProp
import com.example.game.model.MapDefinition
import com.example.game.model.MapId
import com.example.game.model.PlayerProfile
import com.example.game.model.PlayerRole
import com.example.game.model.PlayerSettings
import com.example.game.model.RoomMember
import com.example.game.model.RoomPhase
import com.example.game.model.SurfaceType
import com.example.game.model.Vec3
import com.example.game.model.VoiceChannel
import com.example.game.model.WinnerSide
import com.example.game.voice.WebRtcVoiceManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

enum class AppScreen {
    MENU, LOBBY, GAME, RESULTS
}

data class HudState(
    val timerSec: Int = 30,
    val phase: RoomPhase = RoomPhase.LOBBY,
    val role: PlayerRole = PlayerRole.HIDER,
    val stamina: Float = GameConstants.MAX_STAMINA,
    val isCrouching: Boolean = false,
    val isSprinting: Boolean = false,
    val isHidden: Boolean = false,
    val hidingLabel: String = "",
    val interactPrompt: String? = null,
    val canCatchTargetName: String? = null,
    val caughtCount: Int = 0,
    val remainingHiders: Int = 0,
    val eventBanner: String = "",
    val micEnabled: Boolean = false,
    val speakerEnabled: Boolean = true,
    val voiceStatus: String = "Ready",
    val pttHeld: Boolean = false,
    val connectionStatus: String = "Connected",
    val spectatingName: String = "",
)

data class GameUiState(
    val screen: AppScreen = AppScreen.MENU,
    val profile: PlayerProfile? = null,
    val settings: PlayerSettings = PlayerSettings(),
    val selectedMap: MapId = MapId.MANSION,
    val activeRoom: GameRoom? = null,
    val members: List<RoomMember> = emptyList(),
    val props: List<InteractiveProp> = emptyList(),
    val hud: HudState = HudState(),
    val errorMessage: String? = null,
    val infoBanner: String? = null,
    val isBusy: Boolean = false,
    val activeRoomIdForReconnect: String? = null,
    val mutedUids: Set<String> = emptySet(),
)

/**
 * Core MVVM ViewModel owning live room synchronization, exact 30s/5m round timers,
 * local 3D movement & hiding simulation, WebRTC proximity voice chat, and procedural SFX.
 */
class GameViewModel(
    appContext: Context,
    private val repository: GameRepository,
    private val settingsStore: SettingsStore,
    val currentUserId: String,
    private val initialDisplayName: String?,
) : ViewModel() {

    val soundEngine = SoundEngine()
    val voiceManager = WebRtcVoiceManager(appContext, repository, currentUserId)
    val frameState = RenderFrameState().apply { localUserId = currentUserId }

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var roomJobs = mutableListOf<Job>()
    private var simLoopJob: Job? = null
    private var syncJob: Job? = null
    private var currentMapDef: MapDefinition = MapCatalog.get(MapId.MANSION)
    private val propAnimProgress = HashMap<String, Float>()
    private val lastPropRustleSeen = HashMap<String, Long>()

    // Real-time input vectors from landscape touch controls
    @Volatile private var joyX = 0f
    @Volatile private var joyY = 0f
    @Volatile private var wantsSprint = false
    @Volatile private var wantsCrouch = false
    @Volatile private var jumpQueued = false
    @Volatile private var velocityY = 0f
    @Volatile private var grounded = true
    @Volatile private var localSurface = SurfaceType.WOOD
    @Volatile private var footstepTimer = 0f
    @Volatile private var activeHidingSpot: HidingSpotDef? = null
    @Volatile private var lastCountdownSec = -1
    @Volatile private var spectatorIndex = 0
    @Volatile private var roundStatsRecordedFor = -1L

    var onMapChangedForRenderer: ((MapDefinition) -> Unit)? = null

    init {
        viewModelScope.launch {
            settingsStore.settingsFlow.collect { s ->
                soundEngine.sfxVolume = s.sfxVolume
                soundEngine.musicVolume = s.musicVolume
                voiceManager.voiceVolume = s.voiceVolume
                frameState.graphicsQuality = s.graphicsQuality
                _uiState.value = _uiState.value.copy(settings = s)
            }
        }
        viewModelScope.launch {
            voiceManager.mutedUids.collect { m ->
                _uiState.value = _uiState.value.copy(mutedUids = m)
            }
        }
        viewModelScope.launch {
            voiceManager.voiceStatus.collect { status ->
                _uiState.value = _uiState.value.copy(hud = _uiState.value.hud.copy(voiceStatus = status))
            }
        }
        viewModelScope.launch {
            val savedColor = _uiState.value.settings.preferredColorIndex
            repository.ensureProfile(initialDisplayName, savedColor)
                .onSuccess { prof ->
                    _uiState.value = _uiState.value.copy(
                        profile = prof,
                        settings = _uiState.value.settings.copy(preferredColorIndex = prof.colorIndex.toInt())
                    )
                }
            repository.findActiveRoomForReconnect().onSuccess { roomCode ->
                if (!roomCode.isNullOrBlank()) {
                    _uiState.value = _uiState.value.copy(activeRoomIdForReconnect = roomCode)
                }
            }
        }
        soundEngine.startAmbientMusic()
    }

    // ===== MENU & ROOM ACTIONS =====

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }

    fun clearInfo() {
        _uiState.value = _uiState.value.copy(infoBanner = null)
    }

    fun selectMenuMap(mapId: MapId) {
        _uiState.value = _uiState.value.copy(selectedMap = mapId)
        val room = _uiState.value.activeRoom
        if (room != null && room.hostId == currentUserId && room.parsedPhase == RoomPhase.LOBBY) {
            viewModelScope.launch {
                repository.updateRoomSettings(room.roomCode, mapId, null)
            }
        }
    }

    fun updateSettings(newSettings: PlayerSettings) {
        _uiState.value = _uiState.value.copy(settings = newSettings)
        soundEngine.sfxVolume = newSettings.sfxVolume
        soundEngine.musicVolume = newSettings.musicVolume
        voiceManager.voiceVolume = newSettings.voiceVolume
        frameState.graphicsQuality = newSettings.graphicsQuality
        viewModelScope.launch { settingsStore.save(newSettings) }
    }

    fun selectCharacterColor(colorIndex: Int) {
        val safe = colorIndex.coerceIn(0, 11)
        val updated = _uiState.value.settings.copy(preferredColorIndex = safe)
        updateSettings(updated)
        viewModelScope.launch {
            repository.updateProfileColor(safe)
            _uiState.value.activeRoom?.let { room ->
                repository.updateMemberColor(room.roomCode, safe)
            }
        }
    }

    fun createRoom(mapId: MapId, password: String, maxPlayers: Int) {
        val s = _uiState.value
        val name = s.profile?.displayName ?: initialDisplayName ?: "Hunter"
        _uiState.value = s.copy(isBusy = true, errorMessage = null)
        viewModelScope.launch {
            repository.createRoom(name, s.settings.preferredColorIndex, mapId, password, maxPlayers)
                .onSuccess { code -> attachToRoom(code) }
                .onFailure { e -> _uiState.value = _uiState.value.copy(errorMessage = e.message ?: "Could not create room") }
            _uiState.value = _uiState.value.copy(isBusy = false)
        }
    }

    fun joinRoom(roomCode: String, password: String) {
        val s = _uiState.value
        val name = s.profile?.displayName ?: initialDisplayName ?: "Hunter"
        _uiState.value = s.copy(isBusy = true, errorMessage = null)
        viewModelScope.launch {
            repository.joinRoom(roomCode, password, name, s.settings.preferredColorIndex)
                .onSuccess { code -> attachToRoom(code) }
                .onFailure { e -> _uiState.value = _uiState.value.copy(errorMessage = e.message ?: "Could not join room") }
            _uiState.value = _uiState.value.copy(isBusy = false)
        }
    }

    fun reconnectLastRoom() {
        val code = _uiState.value.activeRoomIdForReconnect ?: return
        joinRoom(code, "")
    }

    private fun attachToRoom(roomId: String) {
        detachRoomListeners()
        voiceManager.attachRoom(roomId)
        _uiState.value = _uiState.value.copy(
            screen = AppScreen.LOBBY,
            activeRoomIdForReconnect = null,
            errorMessage = null,
        )

        roomJobs += viewModelScope.launch {
            repository.observeRoom(roomId)
                .catch { e ->
                    val fs = generateSequence(e) { it.cause }.firstOrNull {
                        it is com.google.firebase.firestore.FirebaseFirestoreException
                    }
                    if (fs == null && e is CancellationException) throw e
                    _uiState.value = _uiState.value.copy(
                        hud = _uiState.value.hud.copy(connectionStatus = "Reconnecting…")
                    )
                }
                .collect { room ->
                    if (room == null) {
                        detachRoomListeners()
                        _uiState.value = _uiState.value.copy(activeRoom = null, screen = AppScreen.MENU)
                        return@collect
                    }
                    handleRoomUpdate(room)
                }
        }

        roomJobs += viewModelScope.launch {
            repository.observeRoomMembers(roomId)
                .catch { e ->
                    val fs = generateSequence(e) { it.cause }.firstOrNull {
                        it is com.google.firebase.firestore.FirebaseFirestoreException
                    }
                    if (fs == null && e is CancellationException) throw e
                }
                .collect { list ->
                    _uiState.value = _uiState.value.copy(members = list)
                    voiceManager.syncPeers(list)
                    if (_uiState.value.activeRoom?.parsedPhase == RoomPhase.LOBBY) {
                        voiceManager.updateLobbyVolumes(list)
                    }
                }
        }

        roomJobs += viewModelScope.launch {
            repository.observeRoomProps(roomId)
                .catch { e ->
                    val fs = generateSequence(e) { it.cause }.firstOrNull {
                        it is com.google.firebase.firestore.FirebaseFirestoreException
                    }
                    if (fs == null && e is CancellationException) throw e
                }
                .collect { props ->
                    handlePropUpdates(props)
                }
        }

        roomJobs += viewModelScope.launch {
            repository.observeVoiceSignals(roomId)
                .catch { e ->
                    val fs = generateSequence(e) { it.cause }.firstOrNull {
                        it is com.google.firebase.firestore.FirebaseFirestoreException
                    }
                    if (fs == null && e is CancellationException) throw e
                }
                .collect { signals ->
                    voiceManager.handleIncomingSignals(signals)
                }
        }
    }

    private fun handleRoomUpdate(room: GameRoom) {
        val prevRoom = _uiState.value.activeRoom
        val prevPhase = prevRoom?.parsedPhase
        val nextPhase = room.parsedPhase
        val mapChanged = prevRoom?.mapId != room.mapId || currentMapDef.mapId != room.parsedMap
        if (mapChanged) {
            currentMapDef = MapCatalog.get(room.parsedMap)
            onMapChangedForRenderer?.invoke(currentMapDef)
        }

        val targetScreen = when (nextPhase) {
            RoomPhase.LOBBY -> AppScreen.LOBBY
            RoomPhase.HIDING, RoomPhase.SEEKING -> AppScreen.GAME
            RoomPhase.RESULTS -> AppScreen.RESULTS
        }

        _uiState.value = _uiState.value.copy(
            activeRoom = room,
            selectedMap = room.parsedMap,
            screen = targetScreen,
            hud = _uiState.value.hud.copy(
                phase = nextPhase,
                eventBanner = room.lastEventText,
                connectionStatus = "Connected",
            )
        )

        if (nextPhase == RoomPhase.HIDING && prevPhase != RoomPhase.HIDING) {
            onEnterHidingPhase(room)
        } else if (nextPhase == RoomPhase.SEEKING && prevPhase != RoomPhase.SEEKING) {
            onEnterSeekingPhase(room)
        } else if (nextPhase == RoomPhase.RESULTS && prevPhase != RoomPhase.RESULTS) {
            onEnterResultsPhase(room)
        } else if (nextPhase == RoomPhase.LOBBY) {
            stopSimLoops()
        }
    }

    private fun onEnterHidingPhase(room: GameRoom) {
        activeHidingSpot = null
        velocityY = 0f
        grounded = true
        lastCountdownSec = -1
        roundStatsRecordedFor = -1L
        val myMember = _uiState.value.members.firstOrNull { it.userId == currentUserId }
        val isSeeker = room.seekerId == currentUserId
        val spawn = if (isSeeker) {
            currentMapDef.seekerWaitingPos
        } else {
            myMember?.let { Vec3(it.posX.toFloat(), it.posY.toFloat(), it.posZ.toFloat()) }
                ?: currentMapDef.hiderSpawns.firstOrNull() ?: Vec3()
        }
        frameState.localX = spawn.x
        frameState.localY = spawn.y
        frameState.localZ = spawn.z
        frameState.localYawDeg = 0f
        frameState.camYawDeg = 180f
        frameState.localIsSeeker = isSeeker
        frameState.localIsHidden = false
        frameState.localIsCaught = false
        frameState.spectatorTarget = null
        frameState.phase = RoomPhase.HIDING
        _uiState.value = _uiState.value.copy(
            hud = _uiState.value.hud.copy(
                role = if (isSeeker) PlayerRole.SEEKER else PlayerRole.HIDER,
                stamina = GameConstants.MAX_STAMINA,
                isHidden = false,
                hidingLabel = "",
                isCrouching = false,
            )
        )
        startSimLoops()
    }

    private fun onEnterSeekingPhase(room: GameRoom) {
        frameState.phase = RoomPhase.SEEKING
        if (room.seekerId == currentUserId) {
            // Release Seeker cleanly from waiting alcove!
            val rel = currentMapDef.seekerReleasePos
            frameState.localX = rel.x
            frameState.localY = rel.y
            frameState.localZ = rel.z
        }
        soundEngine.playRoundStartHorn()
        soundEngine.playWardrobeDoor(opening = true)
        startSimLoops()
    }

    private fun onEnterResultsPhase(room: GameRoom) {
        stopSimLoops()
        soundEngine.playVictoryFanfare()
        if (roundStatsRecordedFor != room.roundNumber) {
            roundStatsRecordedFor = room.roundNumber
            val isSeeker = room.seekerId == currentUserId
            val won = (room.parsedWinner == WinnerSide.SEEKER && isSeeker) ||
                (room.parsedWinner == WinnerSide.HIDERS && !isSeeker)
            val myCatches = if (isSeeker) _uiState.value.members.count { it.caughtState && it.userId != currentUserId } else 0
            viewModelScope.launch { repository.recordMatchResult(won, myCatches) }
        }
    }

    private fun handlePropUpdates(props: List<InteractiveProp>) {
        _uiState.value = _uiState.value.copy(props = props)
        val room = _uiState.value.activeRoom ?: return
        val isSeeker = room.seekerId == currentUserId
        // STRICT FAIR PLAY: During HIDING phase, Seeker hears NO prop sounds at all!
        if (isSeeker && room.parsedPhase == RoomPhase.HIDING) {
            for (p in props) lastPropRustleSeen[p.propKey] = p.rustleSeq
            return
        }
        for (p in props) {
            val prevSeq = lastPropRustleSeen[p.propKey] ?: -1L
            if (prevSeq != -1L && p.rustleSeq > prevSeq && p.lastActorId != currentUserId && !isSeeker) {
                val spot = currentMapDef.hidingSpots.firstOrNull { it.id == p.propKey }
                if (spot != null) {
                    val dist = Vec3(frameState.localX, frameState.localY, frameState.localZ).distanceTo(spot.interactPos)
                    if (dist < 14f) {
                        val atten = (1f - dist / 14f).coerceIn(0.1f, 1f)
                        if (spot.kind == com.example.game.model.HidingKind.CURTAIN) {
                            soundEngine.playCurtainRustle(atten)
                        } else if (spot.isSecret) {
                            soundEngine.playSecretPassage()
                        } else {
                            soundEngine.playWardrobeDoor(p.openState)
                        }
                    }
                }
            }
            lastPropRustleSeen[p.propKey] = p.rustleSeq
        }
    }

    // ===== LOBBY CONTROLS =====

    fun toggleReady() {
        val room = _uiState.value.activeRoom ?: return
        val me = _uiState.value.members.firstOrNull { it.userId == currentUserId } ?: return
        viewModelScope.launch {
            repository.updateMemberReady(room.roomCode, !me.readyState)
        }
    }

    fun startRound() {
        val room = _uiState.value.activeRoom ?: return
        val members = _uiState.value.members
        if (members.size < GameConstants.MIN_PLAYERS) {
            _uiState.value = _uiState.value.copy(errorMessage = "Need at least 2 real players in the room to start.")
            return
        }
        viewModelScope.launch {
            repository.startRound(room, members)
                .onFailure { e -> _uiState.value = _uiState.value.copy(errorMessage = e.message) }
        }
    }

    fun returnToLobby() {
        val room = _uiState.value.activeRoom ?: return
        viewModelScope.launch {
            repository.returnToLobby(room)
        }
    }

    fun leaveRoom() {
        val roomId = _uiState.value.activeRoom?.roomCode
        stopSimLoops()
        detachRoomListeners()
        voiceManager.detachRoom()
        _uiState.value = _uiState.value.copy(
            screen = AppScreen.MENU,
            activeRoom = null,
            members = emptyList(),
            props = emptyList(),
        )
        if (roomId != null) {
            viewModelScope.launch { repository.leaveRoom(roomId) }
        }
    }

    // ===== TOUCH CONTROLS & VOICE =====

    fun setJoystick(x: Float, y: Float) {
        joyX = x.coerceIn(-1f, 1f)
        joyY = y.coerceIn(-1f, 1f)
    }

    fun addCameraDrag(dx: Float, dy: Float) {
        val sens = _uiState.value.settings.cameraSensitivity * 0.24f
        frameState.camYawDeg = (frameState.camYawDeg - dx * sens) % 360f
        frameState.camPitchDeg = (frameState.camPitchDeg + dy * sens * 0.72f).coerceIn(-18f, 58f)
    }

    fun triggerJump() {
        if (activeHidingSpot != null || frameState.localIsCaught) return
        jumpQueued = true
    }

    fun setSprint(active: Boolean) {
        wantsSprint = active
    }

    fun toggleCrouch() {
        wantsCrouch = !wantsCrouch
        _uiState.value = _uiState.value.copy(hud = _uiState.value.hud.copy(isCrouching = wantsCrouch))
    }

    fun addCameraZoom(delta: Float) {
        frameState.camDistance = (frameState.camDistance + delta).coerceIn(2.6f, 7.2f)
    }

    fun setKeyboardCrouch(crouching: Boolean) {
        wantsCrouch = crouching
        _uiState.value = _uiState.value.copy(hud = _uiState.value.hud.copy(isCrouching = wantsCrouch))
    }

    fun testSpeakerSound() {
        soundEngine.playTestChime()
        _uiState.value = _uiState.value.copy(infoBanner = "Test chime played!")
    }

    fun toggleMic(permissionGranted: Boolean) {
        if (!permissionGranted) {
            _uiState.value = _uiState.value.copy(errorMessage = "Microphone permission is required for voice chat.")
            return
        }
        val next = !voiceManager.micEnabled
        voiceManager.setMicActive(next)
        soundEngine.playUiClick()
        _uiState.value = _uiState.value.copy(hud = _uiState.value.hud.copy(micEnabled = next))
        // Immediately sync mic state to room so friends' Lobby/Proximity audio unlocks instantly!
        _uiState.value.activeRoom?.let { room ->
            viewModelScope.launch {
                repository.syncLocalTransform(
                    roomId = room.roomCode,
                    x = frameState.localX,
                    y = frameState.localY,
                    z = frameState.localZ,
                    yawDeg = frameState.localYawDeg,
                    anim = frameState.localAnim,
                    hidingSpotId = activeHidingSpot?.id ?: "",
                    micEnabled = next,
                    speaking = next,
                )
            }
        }
    }

    fun setPttHeld(held: Boolean, permissionGranted: Boolean) {
        if (held && !permissionGranted) {
            _uiState.value = _uiState.value.copy(errorMessage = "Microphone permission is required for Push-to-Talk.")
            return
        }
        voiceManager.setMicActive(held)
        _uiState.value = _uiState.value.copy(hud = _uiState.value.hud.copy(pttHeld = held, micEnabled = held))
    }

    fun toggleSpeaker() {
        val next = !voiceManager.speakerEnabled
        voiceManager.setSpeakerActive(next)
        soundEngine.speakerMuted = !next
        if (next) soundEngine.playUiClick()
        _uiState.value = _uiState.value.copy(hud = _uiState.value.hud.copy(speakerEnabled = next))
        if (_uiState.value.activeRoom?.parsedPhase == RoomPhase.LOBBY) {
            voiceManager.updateLobbyVolumes(_uiState.value.members)
        }
    }

    fun toggleMutePlayer(targetUid: String) {
        voiceManager.toggleMutePlayer(targetUid)
        soundEngine.playUiClick()
    }

    fun cycleSpectatorTarget(delta: Int) {
        val alive = _uiState.value.members.filter { !it.caughtState && it.userId != currentUserId }
        if (alive.isEmpty()) return
        spectatorIndex = (spectatorIndex + delta + alive.size) % alive.size
        val target = alive[spectatorIndex]
        _uiState.value = _uiState.value.copy(hud = _uiState.value.hud.copy(spectatingName = target.displayName))
    }

    // ===== HIDING, INVESTIGATING & CATCHING =====

    fun triggerInteract() {
        val room = _uiState.value.activeRoom ?: return
        if (frameState.localIsCaught) return

        // Exit current hiding spot
        val currentlyInside = activeHidingSpot
        if (currentlyInside != null) {
            activeHidingSpot = null
            frameState.localX = currentlyInside.exitPos.x
            frameState.localY = currentlyInside.exitPos.y
            frameState.localZ = currentlyInside.exitPos.z
            frameState.localIsHidden = false
            playSpotAudio(currentlyInside, opening = true)
            _uiState.value = _uiState.value.copy(
                hud = _uiState.value.hud.copy(isHidden = false, hidingLabel = "")
            )
            syncPropState(room, currentlyInside, openState = false, occupied = false)
            return
        }

        val myPos = Vec3(frameState.localX, frameState.localY, frameState.localZ)
        val spot = GamePhysics.findNearestHidingSpot(currentMapDef, myPos) ?: return
        val isSeeker = room.seekerId == currentUserId

        if (isSeeker && room.parsedPhase == RoomPhase.SEEKING) {
            // Seeker opens/investigates the hiding object!
            val currentOpen = propAnimProgress[spot.id] ?: 0f
            val nextOpen = currentOpen < 0.5f
            propAnimProgress[spot.id] = if (nextOpen) 1f else 0f
            playSpotAudio(spot, opening = nextOpen)
            syncPropState(room, spot, openState = nextOpen, occupied = false)

            // Check if a Hider is genuinely inside this spot!
            val victim = _uiState.value.members.firstOrNull {
                it.userId != currentUserId && !it.caughtState && it.hidingSpotId == spot.id
            }
            if (victim != null) {
                soundEngine.playCatchSting()
                viewModelScope.launch {
                    repository.catchHider(room, victim, _uiState.value.members)
                }
            }
        } else if (!isSeeker) {
            // Hider slips neatly inside the hiding location!
            activeHidingSpot = spot
            frameState.localX = spot.insidePos.x
            frameState.localY = spot.insidePos.y
            frameState.localZ = spot.insidePos.z
            frameState.localYawDeg = spot.facingYaw
            frameState.localIsHidden = true
            playSpotAudio(spot, opening = false)
            _uiState.value = _uiState.value.copy(
                hud = _uiState.value.hud.copy(isHidden = true, hidingLabel = spot.label)
            )
            syncPropState(room, spot, openState = false, occupied = true)
        }
    }

    fun triggerCatch() {
        val room = _uiState.value.activeRoom ?: return
        if (room.seekerId != currentUserId || room.parsedPhase != RoomPhase.SEEKING) return
        val myPos = Vec3(frameState.localX, frameState.localY, frameState.localZ)
        val victim = _uiState.value.members.firstOrNull { m ->
            // Hidden players CANNOT be caught via proximity button — Seeker must physically open the hiding prop!
            if (m.userId == currentUserId || m.caughtState || m.hidingSpotId.isNotBlank()) return@firstOrNull false
            val targetPos = Vec3(m.posX.toFloat(), m.posY.toFloat(), m.posZ.toFloat())
            GamePhysics.canCatchPlayer(currentMapDef, myPos, targetPos)
        } ?: return

        soundEngine.playCatchSting()
        viewModelScope.launch {
            repository.catchHider(room, victim, _uiState.value.members)
        }
    }

    private fun playSpotAudio(spot: HidingSpotDef, opening: Boolean) {
        when {
            spot.kind == com.example.game.model.HidingKind.CURTAIN -> soundEngine.playCurtainRustle(1f)
            spot.isSecret -> soundEngine.playSecretPassage()
            else -> soundEngine.playWardrobeDoor(opening)
        }
    }

    private fun syncPropState(room: GameRoom, spot: HidingSpotDef, openState: Boolean, occupied: Boolean) {
        val existingSeq = _uiState.value.props.firstOrNull { it.propKey == spot.id }?.rustleSeq ?: 0L
        viewModelScope.launch {
            repository.toggleProp(room.roomCode, spot.id, openState, false, room.memberUids, existingSeq)
        }
    }

    // ===== 60 FPS SIMULATION & 12 Hz NETWORK SYNC =====

    private fun startSimLoops() {
        if (simLoopJob?.isActive == true) return
        simLoopJob = viewModelScope.launch {
            var lastMs = System.currentTimeMillis()
            while (isActive) {
                val now = System.currentTimeMillis()
                val dt = ((now - lastMs) / 1000f).coerceIn(0.005f, 0.05f)
                lastMs = now
                tickSimulation(dt, now)
                delay(16L)
            }
        }
        syncJob = viewModelScope.launch {
            var lastSentX = Float.NaN
            var lastSentY = Float.NaN
            var lastSentZ = Float.NaN
            var lastSentYaw = Float.NaN
            var lastSentAnim: AnimState? = null
            var lastSentSpot = ""
            var lastSentMic = false
            var lastSendMs = 0L

            while (isActive) {
                val room = _uiState.value.activeRoom
                if (room != null && (room.parsedPhase == RoomPhase.HIDING || room.parsedPhase == RoomPhase.SEEKING)) {
                    val now = System.currentTimeMillis()
                    val qx = kotlin.math.round(frameState.localX * 20f) / 20f
                    val qy = kotlin.math.round(frameState.localY * 20f) / 20f
                    val qz = kotlin.math.round(frameState.localZ * 20f) / 20f
                    val qYaw = kotlin.math.round(frameState.localYawDeg / 2f) * 2f
                    val spotId = activeHidingSpot?.id ?: ""
                    val mic = voiceManager.micEnabled

                    val moved = lastSentX.isNaN() ||
                        kotlin.math.abs(qx - lastSentX) >= 0.05f ||
                        kotlin.math.abs(qy - lastSentY) >= 0.05f ||
                        kotlin.math.abs(qz - lastSentZ) >= 0.05f ||
                        kotlin.math.abs(qYaw - lastSentYaw) >= 2f
                    val stateChanged = frameState.localAnim != lastSentAnim ||
                        spotId != lastSentSpot ||
                        mic != lastSentMic
                    val heartbeatDue = (now - lastSendMs) >= 2500L

                    if (moved || stateChanged || heartbeatDue) {
                        lastSentX = qx
                        lastSentY = qy
                        lastSentZ = qz
                        lastSentYaw = qYaw
                        lastSentAnim = frameState.localAnim
                        lastSentSpot = spotId
                        lastSentMic = mic
                        lastSendMs = now
                        repository.syncLocalTransform(
                            roomId = room.roomCode,
                            x = qx,
                            y = qy,
                            z = qz,
                            yawDeg = qYaw,
                            anim = frameState.localAnim,
                            hidingSpotId = spotId,
                            micEnabled = mic,
                            speaking = mic,
                        )
                    }
                }
                delay(140L) // Smart delta-throttled sync (~7 Hz max while moving, 0.4 Hz when still)
            }
        }
    }

    private fun stopSimLoops() {
        simLoopJob?.cancel(); simLoopJob = null
        syncJob?.cancel(); syncJob = null
    }

    private fun tickSimulation(dt: Float, nowMs: Long) {
        val room = _uiState.value.activeRoom ?: return
        val members = _uiState.value.members
        val phase = room.parsedPhase
        val isSeeker = room.seekerId == currentUserId
        val me = members.firstOrNull { it.userId == currentUserId }
        val isCaught = me?.caughtState == true

        // Update remaining timer & automatic phase transitions!
        val remMs = (room.phaseEndsAtMs - nowMs).coerceAtLeast(0L)
        val remSec = ((remMs + 999L) / 1000L).toInt()
        if (remSec != lastCountdownSec && remSec in 1..10) {
            soundEngine.playCountdownTick(urgent = (phase == RoomPhase.SEEKING))
            lastCountdownSec = remSec
        }
        if (remMs <= 0L && room.phaseEndsAtMs > 0L) {
            if (phase == RoomPhase.HIDING && (room.hostId == currentUserId || isSeeker)) {
                viewModelScope.launch { repository.advanceToSeeking(room.roomCode) }
            } else if (phase == RoomPhase.SEEKING && room.hostId == currentUserId) {
                viewModelScope.launch { repository.endRoundByTimeout(room, members) }
            }
        }

        // Duplicate-color automatic shade/accessory resolver
        val colorOccurrences = HashMap<Int, Int>()
        val colorMap = HashMap<String, Pair<Int, Int>>() // uid -> (rgb, accessory)
        for (m in members) {
            val baseIdx = m.colorIndex.toInt()
            val count = colorOccurrences.getOrDefault(baseIdx, 0)
            colorOccurrences[baseIdx] = count + 1
            val rgb = CharacterRenderer.resolvedColorRgb(baseIdx, count)
            colorMap[m.userId] = rgb to count.coerceAtMost(2)
        }
        frameState.localColorRgb = colorMap[currentUserId]?.first
            ?: CharacterRenderer.resolvedColorRgb(_uiState.value.settings.preferredColorIndex, 0)

        var stamina = _uiState.value.hud.stamina
        var sprintingNow = false
        var localAnim = if (activeHidingSpot != null) AnimState.HIDE else AnimState.IDLE

        if (!isCaught && activeHidingSpot == null && (phase == RoomPhase.HIDING || phase == RoomPhase.SEEKING)) {
            val mag = hypot(joyX, joyY)
            if (wantsSprint && mag > 0.2f && stamina > 3f && !wantsCrouch) {
                sprintingNow = true
                stamina = (stamina - 24f * dt).coerceAtLeast(0f)
            } else {
                stamina = (stamina + 16f * dt).coerceAtMost(GameConstants.MAX_STAMINA)
            }
            var moveSpeed = when {
                wantsCrouch -> GameConstants.CROUCH_SPEED
                sprintingNow -> GameConstants.SPRINT_SPEED
                else -> GameConstants.WALK_SPEED
            }
            if (isSeeker) moveSpeed *= GameConstants.SEEKER_SPEED_BONUS

            val yawRad = frameState.camYawDeg * PI.toFloat() / 180f
            val fwdX = -sin(yawRad)
            val fwdZ = -cos(yawRad)
            val rightX = cos(yawRad)
            val rightZ = -sin(yawRad)
            val moveX = (rightX * joyX + fwdX * (-joyY)) * moveSpeed
            val moveZ = (rightZ * joyX + fwdZ * (-joyY)) * moveSpeed

            if (jumpQueued && grounded) {
                velocityY = GameConstants.JUMP_VELOCITY
                grounded = false
                soundEngine.playJump()
            }
            jumpQueued = false

            val wasGrounded = grounded
            val step = GamePhysics.stepPlayer(
                map = currentMapDef,
                x = frameState.localX,
                y = frameState.localY,
                z = frameState.localZ,
                vy = velocityY,
                moveX = moveX,
                moveZ = moveZ,
                dtSec = dt,
                crouching = wantsCrouch,
                isSeekerLockedInWaiting = isSeeker,
                phase = phase,
            )
            frameState.localX = step.x
            frameState.localY = step.y
            frameState.localZ = step.z
            velocityY = step.vy
            grounded = step.grounded
            localSurface = step.surface
            if (!wasGrounded && grounded) soundEngine.playLand(localSurface)

            if (mag > 0.1f) {
                frameState.localYawDeg = Math.toDegrees(kotlin.math.atan2(moveX.toDouble(), moveZ.toDouble())).toFloat()
                footstepTimer -= dt
                if (grounded && footstepTimer <= 0f) {
                    soundEngine.playFootstep(localSurface, sprintingNow)
                    footstepTimer = when {
                        sprintingNow -> 0.28f
                        wantsCrouch -> 0.58f
                        else -> 0.42f
                    }
                }
            }
            localAnim = when {
                !grounded -> AnimState.JUMP
                wantsCrouch -> AnimState.CROUCH
                mag > 0.15f && sprintingNow -> AnimState.RUN
                mag > 0.15f -> AnimState.WALK
                else -> AnimState.IDLE
            }
        }

        // Update animated props smoothly
        val propsByKey = _uiState.value.props.associateBy { it.propKey }
        val propAnimMap = HashMap<String, PropAnimState>()
        for (spot in currentMapDef.hidingSpots) {
            val serverProp = propsByKey[spot.id]
            val target = if (serverProp?.openState == true) 1f else 0f
            val cur = propAnimProgress[spot.id] ?: target
            val next = cur + (target - cur) * (dt * 7.5f).coerceAtMost(1f)
            propAnimProgress[spot.id] = next
            // ZERO hints ever: occupied hiding spots never shake or rustle!
            propAnimMap[spot.id] = PropAnimState(
                openProgress = next,
                swayPhase = (spot.id.hashCode() % 100) * 0.1f,
                rustleAmount = 0f,
            )
        }

        // Remote players & spectator camera target
        val remoteList = members.filter { it.userId != currentUserId }.map { m ->
            val pair = colorMap[m.userId] ?: (0x00ACC1 to 0)
            RenderPlayer(
                userId = m.userId,
                x = m.posX.toFloat(),
                y = m.posY.toFloat(),
                z = m.posZ.toFloat(),
                yawDeg = m.yaw.toFloat(),
                colorRgb = pair.first,
                anim = m.parsedAnim,
                isSeeker = m.userId == room.seekerId,
                isHidden = m.hidingSpotId.isNotBlank(),
                isCaught = m.caughtState,
                accessoryIndex = pair.second,
            )
        }

        if (isCaught) {
            val alive = members.filter { !it.caughtState && it.userId != currentUserId }
            val specTarget = alive.getOrNull(spectatorIndex % alive.size.coerceAtLeast(1))
            frameState.spectatorTarget = specTarget?.let { Vec3(it.posX.toFloat(), it.posY.toFloat() + 1.4f, it.posZ.toFloat()) }
        } else {
            frameState.spectatorTarget = null
        }

        frameState.localAnim = localAnim
        frameState.localIsSeeker = isSeeker
        frameState.localIsCaught = isCaught
        frameState.localIsHidden = activeHidingSpot != null
        frameState.phase = phase
        frameState.remotePlayers = remoteList
        frameState.propStates = propAnimMap

        // Spatial WebRTC proximity + wall occlusion + spectator channel isolation!
        voiceManager.updateSpatialVolumes(
            map = currentMapDef,
            localPos = Vec3(frameState.localX, frameState.localY, frameState.localZ),
            localChannel = if (isCaught) VoiceChannel.SPECTATOR else VoiceChannel.LIVE,
            members = members,
        )

        // Contextual interaction & catch prompts
        val myPos = Vec3(frameState.localX, frameState.localY, frameState.localZ)
        val nearestSpot = if (!isCaught) GamePhysics.findNearestHidingSpot(currentMapDef, myPos) else null
        val prompt = when {
            activeHidingSpot != null -> "Exit ${activeHidingSpot!!.label}"
            nearestSpot != null && isSeeker && phase == RoomPhase.SEEKING -> "Check ${nearestSpot.label}"
            nearestSpot != null && !isSeeker -> "Hide: ${nearestSpot.label}"
            else -> null
        }
        val catchTarget = if (isSeeker && phase == RoomPhase.SEEKING) {
            members.firstOrNull { m ->
                // STRICT NO-HINT: hidden players NEVER trigger the Catch prompt!
                m.userId != currentUserId && !m.caughtState && m.hidingSpotId.isBlank() &&
                    GamePhysics.canCatchPlayer(currentMapDef, myPos, Vec3(m.posX.toFloat(), m.posY.toFloat(), m.posZ.toFloat()))
            }?.displayName
        } else null

        val totalHiders = members.count { it.userId != room.seekerId }
        val caughtCount = members.count { it.caughtState && it.userId != room.seekerId }

        _uiState.value = _uiState.value.copy(
            hud = _uiState.value.hud.copy(
                timerSec = remSec,
                phase = phase,
                role = when {
                    isCaught -> PlayerRole.SPECTATOR
                    isSeeker -> PlayerRole.SEEKER
                    else -> PlayerRole.HIDER
                },
                stamina = stamina,
                isSprinting = sprintingNow,
                interactPrompt = prompt,
                canCatchTargetName = catchTarget,
                caughtCount = caughtCount,
                remainingHiders = (totalHiders - caughtCount).coerceAtLeast(0),
            )
        )
    }

    private fun detachRoomListeners() {
        roomJobs.forEach { it.cancel() }
        roomJobs.clear()
    }

    override fun onCleared() {
        super.onCleared()
        stopSimLoops()
        detachRoomListeners()
        voiceManager.dispose()
        soundEngine.release()
    }
}
