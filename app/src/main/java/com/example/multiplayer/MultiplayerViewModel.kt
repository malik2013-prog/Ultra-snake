package com.example.multiplayer

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.engine.GameMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Plain ViewModel scoped per authenticated Google UID via `viewModel(key = uid, factory = ...)`.
 */
class MultiplayerViewModel(
    private val repository: MultiplayerRepository,
    val currentUserId: String,
    initialDisplayName: String
) : ViewModel() {

    private val cleanDisplayName = initialDisplayName.trim().ifBlank { "Игрок" }.take(40)

    private val _activeRoomCode = MutableStateFlow<String?>(null)
    val activeRoomCode: StateFlow<String?> = _activeRoomCode.asStateFlow()

    private val _activeRoom = MutableStateFlow<MultiplayerRoom?>(null)
    val activeRoom: StateFlow<MultiplayerRoom?> = _activeRoom.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _pendingAdminEvent = MutableStateFlow<Pair<Long, AdminEventType>?>(null)
    val pendingAdminEvent: StateFlow<Pair<Long, AdminEventType>?> = _pendingAdminEvent.asStateFlow()

    private var roomObserveJob: Job? = null
    private var lastObservedEventSeq: Long = -1L

    val profileState: StateFlow<MpUiState<UserProfile?>> = repository.observeMyProfile(currentUserId)
        .map<UserProfile?, MpUiState<UserProfile?>> { MpUiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Profile observe failed", root)
            emit(MpUiState.Error(root.message ?: "Ошибка профиля"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = MpUiState.Loading
        )

    val myRoomsState: StateFlow<MpUiState<List<MultiplayerRoom>>> = repository.observeMyRooms(currentUserId)
        .map<List<MultiplayerRoom>, MpUiState<List<MultiplayerRoom>>> { MpUiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Rooms observe failed", root)
            emit(MpUiState.Error(root.message ?: "Не удалось загрузить комнаты"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = MpUiState.Loading
        )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(cleanDisplayName)
        }
    }

    fun clearMessages() {
        _errorMessage.value = null
        _statusMessage.value = null
    }

    fun consumePendingAdminEvent(seq: Long) {
        if (_pendingAdminEvent.value?.first == seq) {
            _pendingAdminEvent.value = null
        }
    }

    fun createRoom(mode: GameMode, skinId: String) {
        if (_isBusy.value) return
        _isBusy.value = true
        _errorMessage.value = null
        viewModelScope.launch {
            val result = repository.createRoom(mode, cleanDisplayName, skinId)
            _isBusy.value = false
            result.onSuccess { room ->
                attachToRoom(room.roomCode)
                _statusMessage.value = "Комната ${room.roomCode} создана"
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Не удалось создать комнату"
            }
        }
    }

    fun joinRoom(roomCode: String, skinId: String) {
        if (_isBusy.value) return
        _isBusy.value = true
        _errorMessage.value = null
        viewModelScope.launch {
            val result = repository.joinRoom(roomCode, cleanDisplayName, skinId)
            _isBusy.value = false
            result.onSuccess { code ->
                attachToRoom(code)
                _statusMessage.value = "Вход в комнату $code"
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Не удалось войти в комнату"
            }
        }
    }

    fun attachToRoom(roomCode: String) {
        val code = roomCode.trim().uppercase()
        if (code.isBlank()) return
        if (_activeRoomCode.value == code && roomObserveJob?.isActive == true) return
        roomObserveJob?.cancel()
        lastObservedEventSeq = -1L
        _activeRoomCode.value = code
        _errorMessage.value = null

        roomObserveJob = viewModelScope.launch {
            repository.observeRoom(code, currentUserId)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val root = fsErr ?: error
                    Log.w(TAG, "Room observe error", root)
                    _errorMessage.value = root.message ?: "Связь с комнатой прервана"
                }
                .collect { room ->
                    if (room == null) {
                        _activeRoom.value = null
                        return@collect
                    }
                    if (lastObservedEventSeq == -1L) {
                        lastObservedEventSeq = room.activeEventSeq
                    } else if (room.activeEventSeq > lastObservedEventSeq && room.activeEventType != AdminEventType.NONE) {
                        lastObservedEventSeq = room.activeEventSeq
                        _pendingAdminEvent.value = room.activeEventSeq to room.activeEventType
                    }
                    _activeRoom.value = room
                }
        }
    }

    fun leaveRoomView() {
        roomObserveJob?.cancel()
        roomObserveJob = null
        _activeRoomCode.value = null
        _activeRoom.value = null
        _pendingAdminEvent.value = null
        lastObservedEventSeq = -1L
    }

    fun startMatch() {
        val code = _activeRoomCode.value ?: return
        viewModelScope.launch {
            repository.startMatch(code).onFailure { err ->
                _errorMessage.value = err.message ?: "Не удалось начать матч"
            }
        }
    }

    fun syncMyMatchState(
        score: Int,
        length: Int,
        alive: Boolean,
        headX: Int,
        headY: Int,
        dir: String,
        skinId: String
    ) {
        val code = _activeRoomCode.value ?: return
        val room = _activeRoom.value ?: return
        if (room.status == RoomStatus.FINISHED) return
        viewModelScope.launch {
            repository.syncPlayerState(
                roomCode = code,
                player = MultiplayerPlayer(
                    uid = currentUserId,
                    displayName = cleanDisplayName,
                    score = score.toLong().coerceAtLeast(0L),
                    length = length.toLong().coerceAtLeast(1L),
                    alive = alive,
                    headX = headX.toLong().coerceIn(0L, 64L),
                    headY = headY.toLong().coerceIn(0L, 64L),
                    dir = dir,
                    skinId = skinId,
                    ready = true
                )
            )
        }
    }

    fun finishMatch(winnerUid: String, myScore: Int) {
        val code = _activeRoomCode.value ?: return
        val room = _activeRoom.value ?: return
        viewModelScope.launch {
            if (room.hostId == currentUserId && room.status == RoomStatus.PLAYING) {
                repository.finishMatch(code, winnerUid)
            }
            repository.recordMatchResult(myScore.toLong(), won = winnerUid == currentUserId)
        }
    }

    fun requestRematch(skinId: String) {
        val code = _activeRoomCode.value ?: return
        viewModelScope.launch {
            repository.resetRoomForRematch(code).onSuccess {
                repository.syncPlayerState(
                    code,
                    MultiplayerPlayer(
                        uid = currentUserId,
                        displayName = cleanDisplayName,
                        skinId = skinId
                    )
                )
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Ошибка перезапуска матча"
            }
        }
    }

    /** Debug-only live admin event trigger for multiplayer matches. */
    fun triggerAdminEvent(eventType: AdminEventType) {
        if (!BuildConfig.DEBUG) return
        val code = _activeRoomCode.value ?: return
        viewModelScope.launch {
            repository.triggerAdminEvent(code, eventType, cleanDisplayName)
                .onSuccess {
                    _statusMessage.value = "Ивент: ${eventType.titleRu}"
                }
                .onFailure { err ->
                    _errorMessage.value = "Нужны права админа: ${err.message ?: "нет доступа"}"
                }
        }
    }

    fun bindDeviceHash(deviceHash: String) {
        viewModelScope.launch {
            repository.bindDeviceHash(deviceHash)
                .onSuccess {
                    _statusMessage.value = if (deviceHash.isBlank()) {
                        "Устройство отвязано"
                    } else {
                        "Устройство привязано к аккаунту"
                    }
                }
                .onFailure { err ->
                    _errorMessage.value = err.message ?: "Не удалось сохранить привязку устройства"
                }
        }
    }

    fun deleteRoom(code: String) {
        viewModelScope.launch {
            repository.deleteRoom(code).onSuccess {
                if (_activeRoomCode.value == code) leaveRoomView()
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Не удалось удалить комнату"
            }
        }
    }

    override fun onCleared() {
        roomObserveJob?.cancel()
        super.onCleared()
    }

    private companion object {
        const val TAG = "MultiplayerVM"
    }
}
