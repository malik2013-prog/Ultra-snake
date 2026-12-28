package com.example.multiplayer

import android.content.Context
import com.example.BuildConfig
import com.example.R
import com.example.engine.GameMode
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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
import kotlin.random.Random

/**
 * Authenticated Firestore repository for Google-account multiplayer rooms,
 * owner-scoped user profiles, and debug-only verified admin events.
 */
class MultiplayerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Требуется вход через Google-аккаунт")

    private fun sanitizeName(raw: String?): String {
        val cleaned = (raw ?: "Игрок").trim().replace(Regex("\\s+"), " ")
        return cleaned.ifBlank { "Игрок" }.take(40)
    }

    private fun sanitizeRoomCode(raw: String): String =
        raw.trim().uppercase().replace(Regex("[^A-Z0-9_\\-]"), "").take(12)

    private fun generateRoomCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(alphabet[Random.nextInt(alphabet.length)]) }
        }
    }

    private fun playerEntryMap(player: MultiplayerPlayer): Map<String, Any> = mapOf(
        "displayName" to sanitizeName(player.displayName),
        "score" to player.score.coerceIn(0L, 10_000_000L),
        "length" to player.length.coerceIn(1L, 1_000L),
        "alive" to player.alive,
        "headX" to player.headX.coerceIn(0L, 64L),
        "headY" to player.headY.coerceIn(0L, 64L),
        "dir" to player.dir.takeIf { it in VALID_DIRS }.orEmpty().ifBlank { "RIGHT" },
        "skinId" to player.skinId.ifBlank { "jade_royal" }.take(40),
        "ready" to player.ready
    )

    @Suppress("UNCHECKED_CAST")
    private fun DocumentSnapshot.toRoomOrNull(): MultiplayerRoom? {
        if (!exists()) return null
        val data = data ?: return null
        val memberList = (data["memberUids"] as? List<*>)
            ?.mapNotNull { it as? String }
            .orEmpty()
        val rawPlayers = data["players"] as? Map<*, *> ?: emptyMap<Any?, Any?>()
        val parsedPlayers = buildMap<String, MultiplayerPlayer> {
            rawPlayers.forEach { (k, v) ->
                val uid = k as? String ?: return@forEach
                val entry = v as? Map<*, *> ?: return@forEach
                put(
                    uid,
                    MultiplayerPlayer(
                        uid = uid,
                        displayName = (entry["displayName"] as? String).orEmpty().ifBlank { "Игрок" },
                        score = (entry["score"] as? Number)?.toLong() ?: 0L,
                        length = (entry["length"] as? Number)?.toLong() ?: 4L,
                        alive = (entry["alive"] as? Boolean) ?: true,
                        headX = (entry["headX"] as? Number)?.toLong() ?: 8L,
                        headY = (entry["headY"] as? Number)?.toLong() ?: 12L,
                        dir = (entry["dir"] as? String).orEmpty().ifBlank { "RIGHT" },
                        skinId = (entry["skinId"] as? String).orEmpty().ifBlank { "jade_royal" },
                        ready = (entry["ready"] as? Boolean) ?: true
                    )
                )
            }
        }
        return MultiplayerRoom(
            roomCode = (data["roomCode"] as? String).orEmpty().ifBlank { id },
            hostId = (data["hostId"] as? String).orEmpty(),
            mode = (data["mode"] as? String).orEmpty().ifBlank { GameMode.CLASSIC.id },
            status = RoomStatus.fromRaw(data["status"] as? String),
            memberUids = memberList,
            maxPlayers = ((data["maxPlayers"] as? Number)?.toInt() ?: 4).coerceIn(2, 4),
            players = parsedPlayers,
            activeEventType = AdminEventType.fromRaw(data["activeEventType"] as? String),
            activeEventSeq = (data["activeEventSeq"] as? Number)?.toLong() ?: 0L,
            activeEventLabel = (data["activeEventLabel"] as? String).orEmpty(),
            activeEventBy = (data["activeEventBy"] as? String).orEmpty(),
            winnerUid = (data["winnerUid"] as? String).orEmpty(),
            createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    suspend fun ensureUserProfile(displayName: String): Result<UserProfile> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = uid, userId = uid, displayName = sanitizeName(displayName))
                Result.success(existing)
            } else {
                val cleanName = sanitizeName(displayName)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "wins" to 0L,
                    "matchesPlayed" to 0L,
                    "bestMpScore" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(UserProfile(id = uid, userId = uid, displayName = cleanName))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordMatchResult(score: Long, won: Boolean): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val prevBest = (snap.getLong("bestMpScore") ?: 0L)
            val nextBest = maxOf(prevBest, score.coerceAtLeast(0L))
            docRef.update(
                mapOf(
                    "wins" to FieldValue.increment(if (won) 1L else 0L),
                    "matchesPlayed" to FieldValue.increment(1L),
                    "bestMpScore" to nextBest,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun bindDeviceHash(deviceHash: String): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val normalized = deviceHash.trim().lowercase()
            require(normalized.isEmpty() || normalized.matches(Regex("^[a-f0-9]{64}$"))) {
                "Некорректный формат SHA-256 ключа устройства"
            }
            docPath = "users/$uid"
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "boundDeviceHash" to normalized,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeMyProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyRooms(uid: String): Flow<List<MultiplayerRoom>> = flow {
        val path = "rooms"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { querySnap ->
                    querySnap.documents
                        .mapNotNull { it.toRoomOrNull() }
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoom(roomCode: String, uid: String): Flow<MultiplayerRoom?> = flow {
        val cleanCode = sanitizeRoomCode(roomCode)
        val path = "rooms/$cleanCode"
        emitAll(
            db.collection("rooms").document(cleanCode)
                .snapshots()
                .map { snap -> snap.toRoomOrNull() }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createRoom(mode: GameMode, displayName: String, skinId: String): Result<MultiplayerRoom> {
        var docPath = "rooms"
        return try {
            val uid = requireUserId()
            val code = generateRoomCode()
            docPath = "rooms/$code"
            val selfPlayer = MultiplayerPlayer(
                uid = uid,
                displayName = sanitizeName(displayName),
                skinId = skinId.ifBlank { "jade_royal" }.take(40)
            )
            val payload = mapOf(
                "hostId" to uid,
                "roomCode" to code,
                "mode" to mode.id,
                "status" to RoomStatus.WAITING.name,
                "memberUids" to listOf(uid),
                "maxPlayers" to 4L,
                "players" to mapOf(uid to playerEntryMap(selfPlayer)),
                "activeEventType" to AdminEventType.NONE.name,
                "activeEventSeq" to 0L,
                "activeEventLabel" to "",
                "activeEventBy" to "",
                "winnerUid" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("rooms").document(code).set(payload).await()
            Result.success(
                MultiplayerRoom(
                    roomCode = code,
                    hostId = uid,
                    mode = mode.id,
                    status = RoomStatus.WAITING,
                    memberUids = listOf(uid),
                    maxPlayers = 4,
                    players = mapOf(uid to selfPlayer)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(rawCode: String, displayName: String, skinId: String): Result<String> {
        val code = sanitizeRoomCode(rawCode)
        val docPath = "rooms/$code"
        return try {
            val uid = requireUserId()
            require(code.length in 4..12) { "Введите корректный код комнаты (4–12 символов)" }
            val docRef = db.collection("rooms").document(code)
            val snap = docRef.get().await()
            val room = snap.toRoomOrNull() ?: return Result.failure(IllegalArgumentException("Комната $code не найдена"))
            if (uid in room.memberUids) {
                return Result.success(code)
            }
            if (room.status != RoomStatus.WAITING) {
                return Result.failure(IllegalStateException("Матч в комнате $code уже начался"))
            }
            if (room.memberUids.size >= room.maxPlayers) {
                return Result.failure(IllegalStateException("Комната $code заполнена (${room.maxPlayers}/${room.maxPlayers})"))
            }
            val selfPlayer = MultiplayerPlayer(
                uid = uid,
                displayName = sanitizeName(displayName),
                skinId = skinId.ifBlank { "jade_royal" }.take(40)
            )
            val nextMembers = (room.memberUids + uid).distinct()
            docRef.update(
                mapOf(
                    "memberUids" to nextMembers,
                    "players.$uid" to playerEntryMap(selfPlayer),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncPlayerState(roomCode: String, player: MultiplayerPlayer): Result<Unit> {
        val code = sanitizeRoomCode(roomCode)
        val docPath = "rooms/$code"
        return try {
            val uid = requireUserId()
            db.collection("rooms").document(code).update(
                mapOf(
                    "players.$uid" to playerEntryMap(player.copy(uid = uid)),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun startMatch(roomCode: String): Result<Unit> {
        val code = sanitizeRoomCode(roomCode)
        val docPath = "rooms/$code"
        return try {
            requireUserId()
            db.collection("rooms").document(code).update(
                mapOf(
                    "status" to RoomStatus.PLAYING.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun finishMatch(roomCode: String, winnerUid: String): Result<Unit> {
        val code = sanitizeRoomCode(roomCode)
        val docPath = "rooms/$code"
        return try {
            requireUserId()
            db.collection("rooms").document(code).update(
                mapOf(
                    "status" to RoomStatus.FINISHED.name,
                    "winnerUid" to winnerUid.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resetRoomForRematch(roomCode: String): Result<Unit> {
        val code = sanitizeRoomCode(roomCode)
        val docPath = "rooms/$code"
        return try {
            requireUserId()
            db.collection("rooms").document(code).update(
                mapOf(
                    "status" to RoomStatus.WAITING.name,
                    "winnerUid" to "",
                    "activeEventType" to AdminEventType.NONE.name,
                    "activeEventLabel" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    /** Strictly debug-only multiplayer admin event broadcast (also enforced by Firestore rules). */
    suspend fun triggerAdminEvent(
        roomCode: String,
        eventType: AdminEventType,
        adminName: String
    ): Result<Unit> {
        if (!BuildConfig.DEBUG) {
            return Result.failure(SecurityException("Админ-ивенты доступны только в debug-сборке"))
        }
        val code = sanitizeRoomCode(roomCode)
        val docPath = "rooms/$code"
        return try {
            requireUserId()
            db.collection("rooms").document(code).update(
                mapOf(
                    "activeEventType" to eventType.name,
                    "activeEventSeq" to FieldValue.increment(1L),
                    "activeEventLabel" to eventType.titleRu.take(64),
                    "activeEventBy" to sanitizeName(adminName),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRoom(roomCode: String): Result<Unit> {
        val code = sanitizeRoomCode(roomCode)
        val docPath = "rooms/$code"
        return try {
            requireUserId()
            db.collection("rooms").document(code).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        private val VALID_DIRS = setOf("UP", "DOWN", "LEFT", "RIGHT")
    }
}
