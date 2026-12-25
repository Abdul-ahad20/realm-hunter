package com.example.game.data

import com.example.game.maps.MapCatalog
import com.example.game.model.AnimState
import com.example.game.model.GameConstants
import com.example.game.model.GameRoom
import com.example.game.model.InteractiveProp
import com.example.game.model.MapId
import com.example.game.model.PlayerProfile
import com.example.game.model.PlayerRole
import com.example.game.model.RoomMember
import com.example.game.model.RoomPhase
import com.example.game.model.Vec3
import com.example.game.model.VoiceChannel
import com.example.game.model.VoiceSignal
import com.example.game.model.WinnerSide
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Authoritative multiplayer repository backed by Firebase Firestore.
 * Uses the provisioned named database ID injected at the factory boundary.
 */
class GameRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private val secureRandom = SecureRandom()

    private fun hashPassword(roomCode: String, password: String): String {
        if (password.isBlank()) return ""
        val salt = "realm_hunters_v3:$roomCode".toByteArray(Charsets.UTF_8)
        val derivedBytes = try {
            val spec = PBEKeySpec(password.toCharArray(), salt, 25_000, 256)
            val skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            skf.generateSecret(spec).encoded
        } catch (_: Exception) {
            val digest = MessageDigest.getInstance("SHA-256")
            var bytes = "$roomCode:$password:realm_hunters_v3".toByteArray(Charsets.UTF_8)
            repeat(25_000) {
                digest.reset()
                bytes = digest.digest(bytes)
            }
            bytes
        }
        return derivedBytes.joinToString("") { "%02x".format(it) }
    }

    private fun verifyPasswordConstantTime(inputHash: String, expectedHash: String): Boolean {
        return MessageDigest.isEqual(
            inputHash.toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8),
        )
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(chars[secureRandom.nextInt(chars.length)]) }
        }
    }

    private fun sanitizedDisplayName(raw: String?): String {
        val cleaned = (raw ?: "Hunter").trim().take(28)
        return if (cleaned.isBlank()) "Hunter" else cleaned
    }

    // ===== PLAYER PROFILE =====

    suspend fun ensureProfile(preferredName: String?, colorIndex: Int): Result<PlayerProfile> {
        var path = "players/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("players").document(uid)
            path = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(PlayerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) return Result.success(existing)
            }
            val safeName = sanitizedDisplayName(preferredName ?: auth.currentUser?.displayName)
            val safeColor = colorIndex.coerceIn(0, 11).toLong()
            val payload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "colorIndex" to safeColor,
                "wins" to 0L,
                "catches" to 0L,
                "matchesPlayed" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(PlayerProfile(id = uid, userId = uid, displayName = safeName, colorIndex = safeColor))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileColor(colorIndex: Int): Result<Unit> {
        var path = "players/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("players").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "colorIndex" to colorIndex.coerceIn(0, 11).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordMatchResult(won: Boolean, catchesAdded: Int): Result<Unit> {
        var path = "players/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("players").document(uid)
            path = ref.path
            val updates = mutableMapOf<String, Any>(
                "matchesPlayed" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (won) updates["wins"] = FieldValue.increment(1L)
            if (catchesAdded > 0) updates["catches"] = FieldValue.increment(catchesAdded.toLong())
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ===== ROOMS (PRIVATE BY ROOM ID + PASSWORD ONLY) =====

    fun observeRoom(roomId: String): Flow<GameRoom?> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId"
        emitAll(
            db.collection("rooms").document(roomId)
                .snapshots()
                .map { it.toObject(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { e -> logAndRethrow(e, OperationType.GET, path, uid) }
        )
    }

    fun observeRoomMembers(roomId: String): Flow<List<RoomMember>> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId/members"
        emitAll(
            db.collection("rooms").document(roomId).collection("members")
                .whereArrayContains("memberUids", uid)
                .limit(GameConstants.MAX_PLAYERS.toLong())
                .snapshots()
                .map { qs ->
                    qs.toObjects(RoomMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.userId }
                }
                .catch { e -> logAndRethrow(e, OperationType.LIST, path, uid) }
        )
    }

    fun observeRoomProps(roomId: String): Flow<List<InteractiveProp>> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId/props"
        emitAll(
            db.collection("rooms").document(roomId).collection("props")
                .whereArrayContains("memberUids", uid)
                .limit(64L)
                .snapshots()
                .map { qs ->
                    qs.toObjects(InteractiveProp::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { e -> logAndRethrow(e, OperationType.LIST, path, uid) }
        )
    }

    fun observeVoiceSignals(roomId: String): Flow<List<VoiceSignal>> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId/voiceSignals"
        emitAll(
            db.collection("rooms").document(roomId).collection("voiceSignals")
                .whereEqualTo("toUid", uid)
                .limit(40L)
                .snapshots()
                .map { qs ->
                    qs.toObjects(VoiceSignal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { e -> logAndRethrow(e, OperationType.LIST, path, uid) }
        )
    }

    suspend fun findActiveRoomForReconnect(): Result<String?> {
        var path = "rooms"
        return try {
            val uid = requireUserId()
            val qs = db.collection("rooms")
                .whereArrayContains("memberUids", uid)
                .limit(10L)
                .get()
                .await()
            val rooms = qs.toObjects(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            val active = rooms.firstOrNull { it.parsedPhase != RoomPhase.LOBBY } ?: rooms.firstOrNull()
            Result.success(active?.roomCode?.takeIf { it.isNotBlank() })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun createRoom(
        displayName: String,
        colorIndex: Int,
        mapId: MapId,
        password: String,
        maxPlayers: Int = GameConstants.MAX_PLAYERS,
    ): Result<String> {
        var path = "rooms"
        return try {
            val uid = requireUserId()
            val trimmedPass = password.trim()
            require(trimmedPass.length >= 3) { "Set a room password (at least 3 characters)." }
            val roomCode = generateRoomCode()
            val roomRef = db.collection("rooms").document(roomCode)
            val memberRef = roomRef.collection("members").document(uid)
            path = roomRef.path
            val passHash = hashPassword(roomCode, trimmedPass)
            val nowMs = System.currentTimeMillis()
            val spawn = MapCatalog.get(mapId).hiderSpawns.firstOrNull() ?: Vec3()
            val safeCap = maxPlayers.coerceIn(GameConstants.MIN_PLAYERS, GameConstants.MAX_PLAYERS).toLong()

            val roomPayload = mapOf(
                "roomCode" to roomCode,
                "hostId" to uid,
                "mapId" to mapId.id,
                "publicRoom" to false,
                "passwordEnabled" to true,
                "passwordHash" to passHash,
                "phase" to RoomPhase.LOBBY.name,
                "roundNumber" to 0L,
                "seekerId" to "",
                "firstCaughtId" to "",
                "nextSeekerId" to "",
                "winnerSide" to WinnerSide.NONE.name,
                "phaseEndsAtMs" to 0L,
                "roundStartedAtMs" to 0L,
                "maxPlayers" to safeCap,
                "memberUids" to listOf(uid),
                "playerCount" to 1L,
                "lastEventText" to "Room created",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val memberPayload = mapOf(
                "userId" to uid,
                "roomId" to roomCode,
                "displayName" to sanitizedDisplayName(displayName),
                "colorIndex" to colorIndex.coerceIn(0, 11).toLong(),
                "readyState" to true,
                "role" to PlayerRole.HIDER.name,
                "caughtState" to false,
                "caughtAtMs" to 0L,
                "caughtOrder" to 0L,
                "posX" to spawn.x.toDouble(),
                "posY" to spawn.y.toDouble(),
                "posZ" to spawn.z.toDouble(),
                "yaw" to 0.0,
                "animState" to AnimState.IDLE.name,
                "hidingSpotId" to "",
                "micEnabled" to false,
                "speakingState" to false,
                "voiceChannel" to VoiceChannel.LIVE.name,
                "memberUids" to listOf(uid),
                "lastSeenMs" to nowMs,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            db.batch()
                .set(roomRef, roomPayload)
                .set(memberRef, memberPayload)
                .commit()
                .await()

            Result.success(roomCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(
        rawCode: String,
        password: String,
        displayName: String,
        colorIndex: Int,
    ): Result<String> {
        val code = rawCode.trim().uppercase()
        var path = "rooms/$code"
        return try {
            val uid = requireUserId()
            require(code.matches(Regex("^[A-Z0-9]{4,12}$"))) { "Enter a valid room code." }
            val roomRef = db.collection("rooms").document(code)
            val roomSnap = roomRef.get().await()
            if (!roomSnap.exists()) {
                return Result.failure(IllegalArgumentException("Room $code not found."))
            }
            val room = roomSnap.toObject(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Could not read room $code."))

            // Already a member -> reconnect cleanly!
            if (uid in room.memberUids) {
                return Result.success(code)
            }
            if (room.parsedPhase != RoomPhase.LOBBY) {
                return Result.failure(IllegalStateException("Match already in progress."))
            }
            if (room.memberUids.size >= room.maxPlayers.toInt()) {
                return Result.failure(IllegalStateException("Room is full."))
            }
            if (room.passwordEnabled) {
                require(password.trim().isNotEmpty()) { "Enter the room password to join." }
                val inputHash = hashPassword(code, password.trim())
                if (!verifyPasswordConstantTime(inputHash, room.passwordHash)) {
                    return Result.failure(IllegalArgumentException("Incorrect room password."))
                }
            }

            val updatedUids = (room.memberUids + uid).distinct().take(GameConstants.MAX_PLAYERS)
            val spawnList = MapCatalog.get(room.parsedMap).hiderSpawns
            val spawn = spawnList[updatedUids.indexOf(uid) % spawnList.size]
            val nowMs = System.currentTimeMillis()
            val batch = db.batch()
            batch.update(
                roomRef,
                mapOf(
                    "memberUids" to updatedUids,
                    "playerCount" to updatedUids.size.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            // Keep denormalized memberUids in sync atomically across siblings!
            for (existingUid in room.memberUids) {
                batch.update(
                    roomRef.collection("members").document(existingUid),
                    mapOf("memberUids" to updatedUids, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.set(
                roomRef.collection("members").document(uid),
                mapOf(
                    "userId" to uid,
                    "roomId" to code,
                    "displayName" to sanitizedDisplayName(displayName),
                    "colorIndex" to colorIndex.coerceIn(0, 11).toLong(),
                    "readyState" to false,
                    "role" to PlayerRole.HIDER.name,
                    "caughtState" to false,
                    "caughtAtMs" to 0L,
                    "caughtOrder" to 0L,
                    "posX" to spawn.x.toDouble(),
                    "posY" to spawn.y.toDouble(),
                    "posZ" to spawn.z.toDouble(),
                    "yaw" to 0.0,
                    "animState" to AnimState.IDLE.name,
                    "hidingSpotId" to "",
                    "micEnabled" to false,
                    "speakingState" to false,
                    "voiceChannel" to VoiceChannel.LIVE.name,
                    "memberUids" to updatedUids,
                    "lastSeenMs" to nowMs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveRoom(roomId: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            val snap = roomRef.get().await()
            val room = snap.toObject(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.success(Unit)
            val remaining = room.memberUids.filter { it != uid }
            val batch = db.batch()
            if (remaining.isEmpty()) {
                batch.delete(roomRef.collection("members").document(uid))
                batch.delete(roomRef)
            } else {
                val newHost = if (room.hostId == uid) remaining.first() else room.hostId
                batch.update(
                    roomRef,
                    mapOf(
                        "memberUids" to remaining,
                        "playerCount" to remaining.size.toLong(),
                        "hostId" to newHost,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                for (mUid in remaining) {
                    batch.update(
                        roomRef.collection("members").document(mUid),
                        mapOf("memberUids" to remaining, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
                batch.delete(roomRef.collection("members").document(uid))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMemberReady(roomId: String, ready: Boolean): Result<Unit> {
        val path = "rooms/$roomId/members"
        return try {
            val uid = requireUserId()
            db.collection("rooms").document(roomId).collection("members").document(uid)
                .update(mapOf("readyState" to ready, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMemberColor(roomId: String, colorIndex: Int): Result<Unit> {
        val path = "rooms/$roomId/members"
        return try {
            val uid = requireUserId()
            db.collection("rooms").document(roomId).collection("members").document(uid)
                .update(
                    mapOf(
                        "colorIndex" to colorIndex.coerceIn(0, 11).toLong(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRoomSettings(roomId: String, mapId: MapId, password: String?): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val updates = mutableMapOf<String, Any>(
                "mapId" to mapId.id,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (password != null && password.trim().length >= 3) {
                val hash = hashPassword(roomId, password.trim())
                updates["passwordEnabled"] = true
                updates["passwordHash"] = hash
            }
            db.collection("rooms").document(roomId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ===== EXACT 30s / 5m GAME RULES & FIRST-CAUGHT RULE =====

    suspend fun startRound(room: GameRoom, members: List<RoomMember>): Result<Unit> {
        val path = "rooms/${room.roomCode}"
        return try {
            val uid = requireUserId()
            require(room.hostId == uid) { "Only the host can start the round." }
            require(members.size >= GameConstants.MIN_PLAYERS) { "Need at least 2 players to start." }

            // FIRST CAUGHT RULE: if nextSeekerId exists and is still in the room, they MUST be Seeker!
            val eligibleUids = members.map { it.userId }
            val chosenSeeker = when {
                room.nextSeekerId.isNotBlank() && room.nextSeekerId in eligibleUids -> room.nextSeekerId
                room.roundNumber > 0L && room.seekerId.isNotBlank() -> {
                    eligibleUids.filter { it != room.seekerId }.randomOrNull() ?: eligibleUids.random()
                }
                else -> eligibleUids.random()
            }

            val mapDef = MapCatalog.get(room.parsedMap)
            val now = System.currentTimeMillis()
            val endsAt = now + GameConstants.HIDING_DURATION_MS // Exactly 30 seconds!

            val roomRef = db.collection("rooms").document(room.roomCode)
            val batch = db.batch()
            batch.update(
                roomRef,
                mapOf(
                    "phase" to RoomPhase.HIDING.name,
                    "roundNumber" to (room.roundNumber + 1L),
                    "seekerId" to chosenSeeker,
                    "firstCaughtId" to "",
                    "nextSeekerId" to "",
                    "winnerSide" to WinnerSide.NONE.name,
                    "roundStartedAtMs" to now,
                    "phaseEndsAtMs" to endsAt,
                    "lastEventText" to "30s to hide! Seeker is locked.",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            var hiderIdx = 0
            for (m in members) {
                val isSeeker = m.userId == chosenSeeker
                val spawn = if (isSeeker) {
                    mapDef.seekerWaitingPos
                } else {
                    mapDef.hiderSpawns[hiderIdx++ % mapDef.hiderSpawns.size]
                }
                batch.update(
                    roomRef.collection("members").document(m.userId),
                    mapOf(
                        "role" to if (isSeeker) PlayerRole.SEEKER.name else PlayerRole.HIDER.name,
                        "caughtState" to false,
                        "caughtAtMs" to 0L,
                        "caughtOrder" to 0L,
                        "posX" to spawn.x.toDouble(),
                        "posY" to spawn.y.toDouble(),
                        "posZ" to spawn.z.toDouble(),
                        "yaw" to 0.0,
                        "animState" to AnimState.IDLE.name,
                        "hidingSpotId" to "",
                        "voiceChannel" to VoiceChannel.LIVE.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun advanceToSeeking(roomId: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            val now = System.currentTimeMillis()
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "phase" to RoomPhase.SEEKING.name,
                    "phaseEndsAtMs" to (now + GameConstants.SEEKING_DURATION_MS), // Exactly 5 minutes!
                    "lastEventText" to "Seeker released! 5:00 to survive.",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun catchHider(room: GameRoom, target: RoomMember, allMembers: List<RoomMember>): Result<Boolean> {
        val path = "rooms/${room.roomCode}/members/${target.userId}"
        return try {
            val uid = requireUserId()
            require(uid == room.seekerId) { "Only the Seeker can catch players." }
            if (target.caughtState || target.userId == room.seekerId) return Result.success(false)

            val caughtCountSoFar = allMembers.count { it.caughtState && it.userId != room.seekerId }
            val newOrder = caughtCountSoFar + 1
            val isFirstCaught = room.firstCaughtId.isBlank() && newOrder == 1
            val now = System.currentTimeMillis()

            val totalHiders = allMembers.count { it.userId != room.seekerId }
            val allCaught = newOrder >= totalHiders

            val roomRef = db.collection("rooms").document(room.roomCode)
            val batch = db.batch()
            batch.update(
                roomRef.collection("members").document(target.userId),
                mapOf(
                    "role" to PlayerRole.SPECTATOR.name,
                    "caughtState" to true,
                    "caughtAtMs" to now,
                    "caughtOrder" to newOrder.toLong(),
                    "animState" to AnimState.CAUGHT.name,
                    "hidingSpotId" to "",
                    "voiceChannel" to VoiceChannel.SPECTATOR.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            val roomUpdates = mutableMapOf<String, Any>(
                "lastEventText" to if (isFirstCaught) "${target.displayName} caught FIRST — Next Seeker!" else "${target.displayName} caught!",
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (isFirstCaught) {
                roomUpdates["firstCaughtId"] = target.userId
                roomUpdates["nextSeekerId"] = target.userId
            }
            if (allCaught) {
                roomUpdates["phase"] = RoomPhase.RESULTS.name
                roomUpdates["winnerSide"] = WinnerSide.SEEKER.name
                roomUpdates["phaseEndsAtMs"] = now
            }
            batch.update(roomRef, roomUpdates)
            batch.commit().await()
            Result.success(allCaught)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun endRoundByTimeout(room: GameRoom, members: List<RoomMember>): Result<Unit> {
        val path = "rooms/${room.roomCode}"
        return try {
            val nextSeeker = if (room.firstCaughtId.isNotBlank()) {
                room.firstCaughtId
            } else {
                // Nobody caught before 5m timeout -> pick random Hider (not previous Seeker)
                members.filter { it.userId != room.seekerId }.randomOrNull()?.userId ?: room.seekerId
            }
            db.collection("rooms").document(room.roomCode).update(
                mapOf(
                    "phase" to RoomPhase.RESULTS.name,
                    "winnerSide" to WinnerSide.HIDERS.name,
                    "nextSeekerId" to nextSeeker,
                    "phaseEndsAtMs" to System.currentTimeMillis(),
                    "lastEventText" to "Time expired! Hiders survive.",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun returnToLobby(room: GameRoom): Result<Unit> {
        val path = "rooms/${room.roomCode}"
        return try {
            db.collection("rooms").document(room.roomCode).update(
                mapOf(
                    "phase" to RoomPhase.LOBBY.name,
                    "winnerSide" to WinnerSide.NONE.name,
                    "phaseEndsAtMs" to 0L,
                    "lastEventText" to "Back in lobby",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ===== LOW-LATENCY LIVE SYNC =====

    suspend fun syncLocalTransform(
        roomId: String,
        x: Float,
        y: Float,
        z: Float,
        yawDeg: Float,
        anim: AnimState,
        hidingSpotId: String,
        micEnabled: Boolean,
        speaking: Boolean,
    ): Result<Unit> {
        val path = "rooms/$roomId/members"
        return try {
            val uid = requireUserId()
            db.collection("rooms").document(roomId).collection("members").document(uid)
                .update(
                    mapOf(
                        "posX" to x.toDouble().coerceIn(-199.0, 199.0),
                        "posY" to y.toDouble().coerceIn(-39.0, 79.0),
                        "posZ" to z.toDouble().coerceIn(-199.0, 199.0),
                        "yaw" to ((yawDeg % 360f).toDouble()),
                        "animState" to anim.name,
                        "hidingSpotId" to hidingSpotId.take(64),
                        "micEnabled" to micEnabled,
                        "speakingState" to speaking,
                        "lastSeenMs" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Transient dropped transform frame is non-fatal
            Result.failure(e)
        }
    }

    suspend fun toggleProp(
        roomId: String,
        propKey: String,
        openState: Boolean,
        occupiedHint: Boolean,
        memberUids: List<String>,
        currentRustleSeq: Long,
    ): Result<Unit> {
        val path = "rooms/$roomId/props/$propKey"
        return try {
            val uid = requireUserId()
            val ref = db.collection("rooms").document(roomId).collection("props").document(propKey)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "openState" to openState,
                        "rustleSeq" to (currentRustleSeq + 1L),
                        "lastActorId" to uid,
                        "occupiedHint" to false, // Zero hints ever leaked to Seeker!
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "roomId" to roomId,
                        "propKey" to propKey,
                        "openState" to openState,
                        "rustleSeq" to 1L,
                        "lastActorId" to uid,
                        "occupiedHint" to false, // Zero hints ever leaked to Seeker!
                        "memberUids" to memberUids.take(GameConstants.MAX_PLAYERS),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ===== WEBRTC VOICE SIGNALING =====

    suspend fun sendVoiceSignal(roomId: String, toUid: String, signalType: String, payload: String): Result<Unit> {
        val path = "rooms/$roomId/voiceSignals"
        return try {
            val uid = requireUserId()
            val ref = db.collection("rooms").document(roomId).collection("voiceSignals").document()
            ref.set(
                mapOf(
                    "roomId" to roomId,
                    "fromUid" to uid,
                    "toUid" to toUid,
                    "signalType" to signalType,
                    "payload" to payload.take(11900),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVoiceSignal(roomId: String, signalId: String) {
        try {
            db.collection("rooms").document(roomId).collection("voiceSignals").document(signalId).delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best-effort cleanup
        }
    }

    private fun logAndRethrow(error: Throwable, op: OperationType, path: String, expectedUid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        if (auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(root, op, path)
        }
        throw root
    }
}
