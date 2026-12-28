package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.BuildConfig
import com.example.R
import com.example.assets.SnakeSkin
import com.example.engine.GameMode
import com.example.firebase.AdminDeviceManager
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.onGoogleSignInClicked
import com.example.multiplayer.AdminEventType
import com.example.multiplayer.MpUiState
import com.example.multiplayer.MultiplayerRoom
import com.example.multiplayer.RoomStatus
import com.example.multiplayer.UserProfile
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.ForestObsidian
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.IvoryMuted
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JadeLight
import com.example.ui.theme.JadePrimary
import com.example.ui.theme.ScrimDark
import com.example.ui.theme.TerracottaCoral

@Composable
fun MultiplayerAuthScreen(
    onAuthSuccess: () -> Unit,
    onDismiss: () -> Unit,
    isFirebaseAvailable: Boolean = true,
    unavailableMessage: String? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(unavailableMessage) }

    LaunchedEffect(isFirebaseAvailable, credentialManager) {
        val cm = credentialManager ?: return@LaunchedEffect
        if (!isFirebaseAvailable) return@LaunchedEffect
        attemptAutoSignIn(
            context = context,
            credentialManager = cm,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ScrimDark),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape = RoundedCornerShape(28.dp),
            color = ForestDeep,
            border = BorderStroke(1.5.dp, ForestOutline)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Groups, contentDescription = null, tint = JadeLight)
                        Text(
                            text = stringResource(R.string.label_multiplayer_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = IvoryText
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("mp_auth_close")) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close), tint = IvoryMuted)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Войдите через Google-аккаунт, чтобы создавать онлайн-комнаты до 4 игроков, видеть соперников и сохранять статистику побед.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = IvoryMuted,
                    textAlign = TextAlign.Center
                )

                if (errorMsg != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = TerracottaCoral,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = {
                        val cm = credentialManager
                        if (!isFirebaseAvailable || cm == null) {
                            errorMsg = unavailableMessage
                                ?: "Онлайн-мультиплеер недоступен на этом устройстве."
                            return@Button
                        }
                        isLoading = true
                        errorMsg = null
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = cm,
                            onAuthSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMsg = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isLoading = false
                            }
                        )
                    },
                    enabled = !isLoading && isFirebaseAvailable && credentialManager != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("google_sign_in_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JadePrimary,
                        contentColor = ForestObsidian
                    )
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = ForestObsidian,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_sign_in_google),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MultiplayerLobbyOverlay(
    currentUserId: String,
    userDisplayName: String,
    selectedMode: GameMode,
    selectedSkinId: String,
    profileState: MpUiState<UserProfile?>,
    roomsState: MpUiState<List<MultiplayerRoom>>,
    activeRoom: MultiplayerRoom?,
    isBusy: Boolean,
    statusMessage: String?,
    errorMessage: String?,
    onCreateRoom: (GameMode) -> Unit,
    onJoinRoom: (String) -> Unit,
    onOpenRoom: (String) -> Unit,
    onLeaveRoom: () -> Unit,
    onStartMatch: () -> Unit,
    onRematch: () -> Unit,
    onDeleteRoom: (String) -> Unit,
    onTriggerAdminEvent: (AdminEventType) -> Unit,
    onBindDevice: () -> Unit = {},
    onUnbindDevice: () -> Unit = {},
    onSignOut: () -> Unit,
    onClose: () -> Unit
) {
    var joinCode by remember { mutableStateOf("") }
    var chosenMode by remember { mutableStateOf(selectedMode) }
    val context = LocalContext.current
    val deviceHash = remember(context) { AdminDeviceManager.currentDeviceHash(context) }
    val shortDeviceId = remember(deviceHash) { AdminDeviceManager.shortFingerprint(deviceHash) }
    var localBoundTrigger by remember { mutableStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ScrimDark)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 660.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            shape = RoundedCornerShape(28.dp),
            color = ForestDeep,
            border = BorderStroke(1.5.dp, ForestOutline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Groups, contentDescription = null, tint = JadeLight)
                            Text(
                                text = activeRoom?.let { "КОМНАТА ${it.roomCode}" } ?: "ОНЛАЙН-ЛОББИ",
                                style = MaterialTheme.typography.headlineSmall,
                                color = IvoryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = userDisplayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGlow
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onSignOut, modifier = Modifier.testTag("mp_sign_out_button")) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Выйти", tint = TerracottaCoral)
                        }
                        IconButton(onClick = onClose, modifier = Modifier.testTag("mp_close_button")) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close), tint = IvoryMuted)
                        }
                    }
                }

                // Inline banners
                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = TerracottaCoral
                    )
                } else if (statusMessage != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = JadeLight
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (activeRoom != null) {
                    RoomDetailSection(
                        room = activeRoom,
                        currentUserId = currentUserId,
                        onLeaveRoom = onLeaveRoom,
                        onStartMatch = onStartMatch,
                        onRematch = onRematch,
                        onTriggerAdminEvent = onTriggerAdminEvent
                    )
                } else {
                    // Profile summary strip
                    val profile = (profileState as? MpUiState.Success)?.data
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MpStatBadge(Modifier.weight(1f), "ПОБЕДЫ", "${profile?.wins ?: 0}")
                        MpStatBadge(Modifier.weight(1f), "МАТЧИ", "${profile?.matchesPlayed ?: 0}")
                        MpStatBadge(Modifier.weight(1f), "РЕКОРД", "${profile?.bestMpScore ?: 0}")
                    }

                    // Device binding panel (DEBUG build) — pairs SHA-256 fingerprint with verified admin account
                    if (BuildConfig.DEBUG) {
                        val isBound = remember(localBoundTrigger, profile?.boundDeviceHash) {
                            AdminDeviceManager.isCurrentDeviceBound(context, profile?.boundDeviceHash.orEmpty())
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = ForestSurface,
                            border = BorderStroke(
                                1.dp,
                                if (isBound) JadeLight else AmberGold.copy(alpha = 0.65f)
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AdminPanelSettings,
                                            contentDescription = null,
                                            tint = if (isBound) JadeLight else AmberGlow,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (isBound) {
                                                "УСТРОЙСТВО ПРИВЯЗАНО ($shortDeviceId)"
                                            } else {
                                                "АДМИН-УСТРОЙСТВО ($shortDeviceId)"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isBound) JadeLight else AmberGlow
                                        )
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                cm?.setPrimaryClip(ClipData.newPlainText("device_hash", deviceHash))
                                            }
                                            .heightIn(min = 48.dp)
                                            .testTag("copy_device_hash_button"),
                                        shape = RoundedCornerShape(8.dp),
                                        color = ForestDeep,
                                        border = BorderStroke(1.dp, ForestOutline)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "КОПИР.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = IvoryMuted,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            if (isBound) {
                                                onUnbindDevice()
                                            } else {
                                                onBindDevice()
                                            }
                                            localBoundTrigger++
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("bind_admin_device_button"),
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isBound) TerracottaCoral.copy(alpha = 0.25f) else AmberGold,
                                            contentColor = if (isBound) IvoryText else ForestObsidian
                                        )
                                    ) {
                                        Text(
                                            text = if (isBound) "ОТВЯЗАТЬ УСТРОЙСТВО" else "ПРИВЯЗАТЬ ЭТО УСТРОЙСТВО",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Mode chips for new room
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(GameMode.entries) { mode ->
                            val active = mode == chosenMode
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { chosenMode = mode },
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) JadePrimary.copy(alpha = 0.24f) else ForestSurface,
                                border = BorderStroke(1.dp, if (active) JadeLight else ForestOutline)
                            ) {
                                Text(
                                    text = mode.shortRu,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) IvoryText else IvoryMuted,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Create room button
                    Button(
                        onClick = { onCreateRoom(chosenMode) },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("mp_create_room_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = JadePrimary,
                            contentColor = ForestObsidian
                        )
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("СОЗДАТЬ КОМНАТУ (${chosenMode.shortRu})", style = MaterialTheme.typography.labelLarge)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Join by code
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = joinCode,
                            onValueChange = { joinCode = it.uppercase().take(12) },
                            placeholder = { Text("Код комнаты", color = IvoryMuted) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mp_join_code_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = JadeLight,
                                unfocusedBorderColor = ForestOutline,
                                focusedTextColor = IvoryText,
                                unfocusedTextColor = IvoryText
                            )
                        )
                        Button(
                            onClick = { onJoinRoom(joinCode) },
                            enabled = !isBusy && joinCode.length >= 4,
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("mp_join_room_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmberGold,
                                contentColor = ForestObsidian
                            )
                        ) {
                            Text("ВОЙТИ", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "МОИ КОМНАТЫ",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberGold
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    when (roomsState) {
                        MpUiState.Loading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = JadePrimary, modifier = Modifier.size(28.dp))
                            }
                        }
                        is MpUiState.Error -> {
                            Text(roomsState.message, color = TerracottaCoral, style = MaterialTheme.typography.bodyMedium)
                        }
                        is MpUiState.Success -> {
                            val rooms = roomsState.data
                            if (rooms.isEmpty()) {
                                Text(
                                    text = "Пока нет комнат — создайте свою или введите код друга.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = IvoryMuted,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.heightIn(max = 200.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(rooms, key = { it.roomCode }) { room ->
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { onOpenRoom(room.roomCode) },
                                            shape = RoundedCornerShape(14.dp),
                                            color = ForestSurface,
                                            border = BorderStroke(1.dp, ForestOutline)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column {
                                                    Text(
                                                        text = "${room.roomCode} • ${GameMode.byId(room.mode).shortRu}",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = IvoryText
                                                    )
                                                    Text(
                                                        text = "${room.memberUids.size}/${room.maxPlayers} игр. • ${
                                                            when (room.status) {
                                                                RoomStatus.WAITING -> "Ожидание"
                                                                RoomStatus.PLAYING -> "Идёт матч"
                                                                RoomStatus.FINISHED -> "Завершён"
                                                            }
                                                        }",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (room.status == RoomStatus.PLAYING) JadeLight else IvoryMuted
                                                    )
                                                }
                                                if (room.hostId == currentUserId) {
                                                    IconButton(onClick = { onDeleteRoom(room.roomCode) }) {
                                                        Icon(Icons.Rounded.Close, contentDescription = "Удалить", tint = IvoryMuted)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomDetailSection(
    room: MultiplayerRoom,
    currentUserId: String,
    onLeaveRoom: () -> Unit,
    onStartMatch: () -> Unit,
    onRematch: () -> Unit,
    onTriggerAdminEvent: (AdminEventType) -> Unit
) {
    val isHost = room.hostId == currentUserId
    val winner = room.players[room.winnerUid]

    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = ForestSurface,
            border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.65f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("КОД ДЛЯ ДРУЗЕЙ", style = MaterialTheme.typography.labelSmall, color = IvoryMuted)
                    Text(
                        text = room.roomCode,
                        style = MaterialTheme.typography.headlineMedium.copy(letterSpacing = 3.sp),
                        color = AmberGlow
                    )
                }
                Text(
                    text = "${room.memberUids.size}/${room.maxPlayers}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = JadeLight
                )
            }
        }

        if (room.status == RoomStatus.FINISHED && winner != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = AmberGold.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, AmberGold)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = AmberGlow)
                    Text(
                        text = "Победитель: ${winner.displayName} (${winner.score})",
                        style = MaterialTheme.typography.titleMedium,
                        color = AmberGlow
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("ИГРОКИ", style = MaterialTheme.typography.labelSmall, color = IvoryMuted)
        Spacer(modifier = Modifier.height(6.dp))

        LazyColumn(
            modifier = Modifier.heightIn(max = 170.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(room.sortedPlayers, key = { it.uid }) { player ->
                val pSkin = SnakeSkin.byId(player.skinId)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = ForestSurface,
                    border = BorderStroke(
                        1.dp,
                        if (player.uid == currentUserId) JadeLight else ForestOutline
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(pSkin.bodyPrimary)
                            )
                            Text(
                                text = player.displayName + if (player.uid == room.hostId) " ★" else "",
                                style = MaterialTheme.typography.titleMedium,
                                color = IvoryText
                            )
                        }
                        Text(
                            text = "${player.score} • ${if (player.alive) "В игре" else "Финиш"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (player.alive) JadeLight else IvoryMuted
                        )
                    }
                }
            }
        }

        if (BuildConfig.DEBUG) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "DEBUG • АДМИН-ИВЕНТЫ ДЛЯ КОМНАТЫ",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFFFD864)
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(AdminEventType.TRIGGERABLE) { evt ->
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onTriggerAdminEvent(evt) }
                            .testTag("lobby_admin_evt_${evt.name}"),
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFD93848).copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, Color(evt.accentHex))
                    ) {
                        Text(
                            text = evt.titleRu,
                            style = MaterialTheme.typography.labelSmall,
                            color = IvoryText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onLeaveRoom,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("mp_leave_room_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ForestOutline)
            ) {
                Text("К списку", color = IvoryMuted)
            }
            if (isHost && room.status == RoomStatus.WAITING) {
                Button(
                    onClick = onStartMatch,
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("mp_start_match_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JadePrimary,
                        contentColor = ForestObsidian
                    )
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("СТАРТ МАТЧА", style = MaterialTheme.typography.labelLarge)
                }
            } else if (isHost && room.status == RoomStatus.FINISHED) {
                Button(
                    onClick = onRematch,
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("mp_rematch_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberGold,
                        contentColor = ForestObsidian
                    )
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("РЕВАНШ", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/** Compact live scoreboard + DEBUG-only Admin Events panel shown during active multiplayer matches. */
@Composable
fun MultiplayerInGameHud(
    room: MultiplayerRoom,
    currentUserId: String,
    onTriggerAdminEvent: (AdminEventType) -> Unit
) {
    var showAdminPanel by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 14.dp)
            .navigationBarsPadding()
    ) {
        // Mini rival standings strip at bottom-left
        Surface(
            modifier = Modifier.align(Alignment.BottomStart),
            shape = RoundedCornerShape(14.dp),
            color = ForestDeep.copy(alpha = 0.78f),
            border = BorderStroke(1.dp, ForestOutline)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "КОМНАТА ${room.roomCode}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberGlow
                )
                room.sortedPlayers.take(4).forEach { p ->
                    Text(
                        text = "${p.displayName.take(10)}: ${p.score}${if (!p.alive) " ✕" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (p.uid == currentUserId) JadeLight else IvoryText
                    )
                }
            }
        }

        // Debug-only Admin Events launcher & floating bar (completely stripped in release builds!)
        if (BuildConfig.DEBUG) {
            Column(
                modifier = Modifier.align(Alignment.BottomEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedVisibility(
                    visible = showAdminPanel,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ForestDeep.copy(alpha = 0.94f),
                        border = BorderStroke(1.2.dp, Color(0xFFD93848))
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "DEBUG • ИВЕНТЫ",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFFD864)
                            )
                            AdminEventType.TRIGGERABLE.forEach { evt ->
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onTriggerAdminEvent(evt)
                                            showAdminPanel = false
                                        }
                                        .testTag("ingame_admin_evt_${evt.name}"),
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(evt.accentHex).copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, Color(evt.accentHex).copy(alpha = 0.85f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        val icon = when (evt) {
                                            AdminEventType.SHIELD_BLESS -> Icons.Rounded.Shield
                                            AdminEventType.SPEED_STORM -> Icons.Rounded.Bolt
                                            else -> Icons.Rounded.AutoAwesome
                                        }
                                        Icon(icon, contentDescription = null, tint = Color(evt.accentHex), modifier = Modifier.size(15.dp))
                                        Text(
                                            text = evt.titleRu,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = IvoryText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                IconButton(
                    onClick = { showAdminPanel = !showAdminPanel },
                    modifier = Modifier.testTag("toggle_admin_events_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFD93848).copy(alpha = 0.88f),
                        border = BorderStroke(1.5.dp, AmberGold)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AdminPanelSettings,
                            contentDescription = stringResource(R.string.label_admin_events),
                            tint = Color(0xFFFFD864),
                            modifier = Modifier
                                .padding(10.dp)
                                .size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MpStatBadge(modifier: Modifier, label: String, value: String) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = ForestSurface,
        border = BorderStroke(1.dp, ForestOutline)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = AmberGlow)
            Text(label, style = MaterialTheme.typography.labelSmall, color = IvoryMuted)
        }
    }
}
