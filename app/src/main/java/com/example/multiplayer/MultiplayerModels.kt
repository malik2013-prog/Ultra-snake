package com.example.multiplayer

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class RoomStatus {
    WAITING,
    PLAYING,
    FINISHED;

    companion object {
        fun fromRaw(raw: String?): RoomStatus =
            entries.firstOrNull { it.name == raw } ?: WAITING
    }
}

enum class AdminEventType(val titleRu: String, val descRu: String, val accentHex: Long) {
    NONE("Нет", "", 0xFFFFFFFFL),
    GOLDEN_RAIN("Золотой дождь", "5 золотых яблок всем игрокам", 0xFFECB43DL),
    FEVER_SURGE("Мега-Лихорадка", "Fever x2 и полный рывок всем", 0xFFFFD873L),
    CHRONO_FREEZE("Хроно-Сдвиг", "Замедление ловушек на 8 сек", 0xFF56C8DEL),
    SHIELD_BLESS("Эгида всем", "Защитный щит каждому игроку", 0xFF6CE3A7L),
    SPEED_STORM("Вихрь скорости", "Рывок + множитель x0.5 + золото", 0xFFFF8847L),
    OUROBOROS_RING("Зов Уробороса", "Аура ∞, неуязвимость и бонус", 0xFFFFE169L);

    companion object {
        val TRIGGERABLE: List<AdminEventType> = entries.filter { it != NONE }

        fun fromRaw(raw: String?): AdminEventType =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Игрок",
    val wins: Long = 0L,
    val matchesPlayed: Long = 0L,
    val bestMpScore: Long = 0L,
    val boundDeviceHash: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MultiplayerPlayer(
    val uid: String = "",
    val displayName: String = "Игрок",
    val score: Long = 0L,
    val length: Long = 4L,
    val alive: Boolean = true,
    val headX: Long = 8L,
    val headY: Long = 12L,
    val dir: String = "RIGHT",
    val skinId: String = "jade_royal",
    val ready: Boolean = true
)

data class MultiplayerRoom(
    val roomCode: String = "",
    val hostId: String = "",
    val mode: String = "classic",
    val status: RoomStatus = RoomStatus.WAITING,
    val memberUids: List<String> = emptyList(),
    val maxPlayers: Int = 4,
    val players: Map<String, MultiplayerPlayer> = emptyMap(),
    val activeEventType: AdminEventType = AdminEventType.NONE,
    val activeEventSeq: Long = 0L,
    val activeEventLabel: String = "",
    val activeEventBy: String = "",
    val winnerUid: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val sortedPlayers: List<MultiplayerPlayer>
        get() = players.values.sortedWith(
            compareByDescending<MultiplayerPlayer> { it.score }
                .thenByDescending { it.alive }
                .thenBy { it.displayName }
        )
}

sealed interface MpUiState<out T> {
    data object Loading : MpUiState<Nothing>
    data class Success<T>(val data: T) : MpUiState<T>
    data class Error(val message: String) : MpUiState<Nothing>
}
