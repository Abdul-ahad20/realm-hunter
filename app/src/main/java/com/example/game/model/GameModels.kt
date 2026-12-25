package com.example.game.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

object GameConstants {
    const val HIDING_DURATION_MS = 30_000L // Exactly 30 seconds
    const val SEEKING_DURATION_MS = 300_000L // Exactly 5 minutes
    const val MIN_PLAYERS = 2
    const val MAX_PLAYERS = 12
    const val CATCH_DISTANCE = 2.45f
    const val INTERACT_DISTANCE = 2.55f
    const val PLAYER_RADIUS = 0.36f
    const val PLAYER_HEIGHT_STAND = 1.62f
    const val PLAYER_HEIGHT_CROUCH = 1.05f
    const val WALK_SPEED = 4.4f
    const val SPRINT_SPEED = 7.4f
    const val CROUCH_SPEED = 2.55f
    const val SEEKER_SPEED_BONUS = 1.07f
    const val JUMP_VELOCITY = 7.6f
    const val GRAVITY = 20.5f
    const val MAX_STAMINA = 100f
}

enum class RoomPhase {
    LOBBY, HIDING, SEEKING, RESULTS;

    companion object {
        fun fromRaw(raw: String): RoomPhase =
            entries.firstOrNull { it.name == raw } ?: LOBBY
    }
}

enum class WinnerSide {
    NONE, SEEKER, HIDERS;

    companion object {
        fun fromRaw(raw: String): WinnerSide =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class PlayerRole {
    HIDER, SEEKER, SPECTATOR;

    companion object {
        fun fromRaw(raw: String): PlayerRole =
            entries.firstOrNull { it.name == raw } ?: HIDER
    }
}

enum class AnimState {
    IDLE, WALK, RUN, JUMP, CROUCH, HIDE, CAUGHT, VICTORY;

    companion object {
        fun fromRaw(raw: String): AnimState =
            entries.firstOrNull { it.name == raw } ?: IDLE
    }
}

enum class VoiceChannel {
    LIVE, SPECTATOR;

    companion object {
        fun fromRaw(raw: String): VoiceChannel =
            entries.firstOrNull { it.name == raw } ?: LIVE
    }
}

enum class SurfaceType {
    WOOD, TILE, GRASS, STONE, CARPET, WATER
}

enum class HidingKind {
    WARDROBE, CUPBOARD, UNDER_BED, BEHIND_FURNITURE, CURTAIN,
    CABINET, BUSH, TREE, ROCK, SECRET_BOOKCASE, SECRET_ROOM, ALCOVE, BOXES, DOOR
}

enum class GraphicsQuality(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High");

    companion object {
        fun fromRaw(raw: String?): GraphicsQuality =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class MapId(
    val id: String,
    val title: String,
    val subtitle: String,
    val difficultyLabel: String
) {
    MANSION("mansion", "Luxury Mansion", "Grand estate, pool, basement & secret vault", "Grand Estate"),
    HOTEL("hotel", "Abandoned Hotel", "Lobby, corridors, laundry, rooftop & boiler", "Abandoned Wing"),
    SCHOOL("school", "Haunted School", "Classrooms, library, lab, gym & courtyard", "Night Campus"),
    VILLAGE("village", "Japanese Village", "Shoji houses, bamboo grove & temple shrine", "Bamboo Shrine"),
    RESORT("resort", "Luxury Resort", "Pool terrace, beach cabanas & seaside cafe", "Ocean Terrace"),
    FORTRESS("fortress", "Old Fortress", "Stone keep, towers, tunnels & chambers", "Citadel Keep");

    companion object {
        fun fromId(raw: String): MapId =
            entries.firstOrNull { it.id == raw } ?: MANSION
    }
}

@Keep
@IgnoreExtraProperties
data class PlayerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Hunter",
    val colorIndex: Long = 0L,
    val wins: Long = 0L,
    val catches: Long = 0L,
    val matchesPlayed: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GameRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val hostId: String = "",
    val mapId: String = MapId.MANSION.id,
    val publicRoom: Boolean = false,
    val passwordEnabled: Boolean = false,
    val passwordHash: String = "",
    val phase: String = RoomPhase.LOBBY.name,
    val roundNumber: Long = 0L,
    val seekerId: String = "",
    val firstCaughtId: String = "",
    val nextSeekerId: String = "",
    val winnerSide: String = WinnerSide.NONE.name,
    val phaseEndsAtMs: Long = 0L,
    val roundStartedAtMs: Long = 0L,
    val maxPlayers: Long = 12L,
    val memberUids: List<String> = emptyList(),
    val playerCount: Long = 0L,
    val lastEventText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedPhase: RoomPhase get() = RoomPhase.fromRaw(phase)
    val parsedWinner: WinnerSide get() = WinnerSide.fromRaw(winnerSide)
    val parsedMap: MapId get() = MapId.fromId(mapId)
}

@Keep
@IgnoreExtraProperties
data class RoomMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val roomId: String = "",
    val displayName: String = "Player",
    val colorIndex: Long = 0L,
    val readyState: Boolean = false,
    val role: String = PlayerRole.HIDER.name,
    val caughtState: Boolean = false,
    val caughtAtMs: Long = 0L,
    val caughtOrder: Long = 0L,
    val posX: Double = 0.0,
    val posY: Double = 0.0,
    val posZ: Double = 0.0,
    val yaw: Double = 0.0,
    val animState: String = AnimState.IDLE.name,
    val hidingSpotId: String = "",
    val micEnabled: Boolean = false,
    val speakingState: Boolean = false,
    val voiceChannel: String = VoiceChannel.LIVE.name,
    val memberUids: List<String> = emptyList(),
    val lastSeenMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedRole: PlayerRole get() = PlayerRole.fromRaw(role)
    val parsedAnim: AnimState get() = AnimState.fromRaw(animState)
    val parsedVoiceChannel: VoiceChannel get() = VoiceChannel.fromRaw(voiceChannel)
}

@Keep
@IgnoreExtraProperties
data class InteractiveProp(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val propKey: String = "",
    val openState: Boolean = false,
    val rustleSeq: Long = 0L,
    val lastActorId: String = "",
    val occupiedHint: Boolean = false,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class VoiceSignal(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val fromUid: String = "",
    val toUid: String = "",
    val signalType: String = "ICE",
    val payload: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

data class PlayerSettings(
    val graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM,
    val cameraSensitivity: Float = 1.0f,
    val controlScale: Float = 1.0f,
    val musicVolume: Float = 0.45f,
    val sfxVolume: Float = 0.85f,
    val voiceVolume: Float = 0.9f,
    val pushToTalkEnabled: Boolean = false,
    val preferredColorIndex: Int = 0,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
