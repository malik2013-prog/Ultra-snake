package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.PlayerProgress
import com.example.engine.GameMode
import com.example.engine.GameSnapshot
import com.example.engine.RunSummary
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.ForestObsidian
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.GlacialCyan
import com.example.ui.theme.IvoryMuted
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JadeLight
import com.example.ui.theme.JadePrimary
import com.example.ui.theme.ScrimDark
import com.example.ui.theme.TerracottaCoral
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Celebration
import java.util.Calendar
import java.util.Locale
import kotlin.math.ceil

@Composable
fun TitleOverlay(
    selectedMode: GameMode,
    progress: PlayerProgress,
    muted: Boolean,
    onSelectMode: (GameMode) -> Unit,
    onPlay: () -> Unit,
    onOpenSkins: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenMultiplayer: () -> Unit = {},
    onOuroborosEasterEgg: () -> Unit = {},
    festiveMode: Boolean = true,
    onFirework: () -> Unit = {}
) {
    var titleTapCount by remember { mutableIntStateOf(0) }
    var showOuroborosToast by remember { mutableStateOf(false) }
    val countdownLabel = remember { computeNewYearBadgeText() }

    LaunchedEffect(showOuroborosToast) {
        if (showOuroborosToast) {
            delay(3200L)
            showOuroborosToast = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ForestObsidian.copy(alpha = 0.72f),
                        Color.Transparent,
                        ForestObsidian.copy(alpha = 0.45f),
                        ForestObsidian.copy(alpha = 0.88f)
                    )
                )
            )
    ) {
        // Top minimal utility bar (Skins, Settings, Sound)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = ForestDeep.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, ForestOutline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${progress.bestFor(selectedMode)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = AmberGlow
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(contentAlignment = Alignment.TopEnd) {
                    IconButton(
                        onClick = onOpenMultiplayer,
                        modifier = Modifier.testTag("open_multiplayer_button")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = ForestDeep.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, JadePrimary)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = stringResource(R.string.cd_multiplayer),
                                tint = JadeLight,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(20.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = AmberGold,
                        border = BorderStroke(1.dp, ForestObsidian)
                    ) {
                        Text(
                            text = "СКОРО",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, lineHeight = 9.sp),
                            color = ForestObsidian,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSkins,
                    modifier = Modifier.testTag("open_skins_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = ForestDeep.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, ForestOutline)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = stringResource(R.string.cd_skins),
                            tint = IvoryText,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(20.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("open_settings_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = ForestDeep.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, ForestOutline)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.cd_settings),
                            tint = IvoryText,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(20.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("mute_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = ForestDeep.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, ForestOutline)
                    ) {
                        Icon(
                            imageVector = if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = stringResource(R.string.cd_sound_toggle),
                            tint = if (muted) TerracottaCoral else JadeLight,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(20.dp)
                        )
                    }
                }
            }
        }

        // Bottom-anchored title & play dock leaving center AI demo unobstructed
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedVisibility(
                visible = showOuroborosToast,
                enter = fadeIn() + scaleIn(initialScale = 0.86f),
                exit = fadeOut()
            ) {
                Surface(
                    modifier = Modifier.padding(bottom = 8.dp),
                    shape = RoundedCornerShape(999.dp),
                    color = AmberGold.copy(alpha = 0.22f),
                    border = BorderStroke(1.2.dp, AmberGold)
                ) {
                    Text(
                        text = "∞ Вечный Уроборос пробуждён!",
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberGlow,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
            AnimatedVisibility(
                visible = festiveMode,
                enter = fadeIn() + scaleIn(initialScale = 0.88f),
                exit = fadeOut()
            ) {
                Surface(
                    modifier = Modifier
                        .padding(bottom = 10.dp)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onFirework)
                        .testTag("new_year_firework_badge"),
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFFD92B38).copy(alpha = 0.28f),
                    border = BorderStroke(1.2.dp, AmberGold.copy(alpha = 0.88f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AcUnit,
                            contentDescription = null,
                            tint = Color(0xFFD6F4FF),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = countdownLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberGlow
                        )
                        Icon(
                            imageVector = Icons.Rounded.Celebration,
                            contentDescription = null,
                            tint = AmberGold,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Text(
                text = "СУПЕР-ПУПЕР",
                style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = 4.sp),
                color = AmberGold
            )
            Text(
                text = "ЗМЕЙКА",
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 52.sp, lineHeight = 52.sp),
                color = IvoryText,
                modifier = Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        titleTapCount++
                        if (titleTapCount >= 5) {
                            titleTapCount = 0
                            showOuroborosToast = true
                            onOuroborosEasterEgg()
                        }
                    }
                    .testTag("title_snake_text")
            )

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = selectedMode.descRu,
                style = MaterialTheme.typography.bodyMedium,
                color = IvoryMuted,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Mode selector carousel (8 handcrafted maps & modes)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(GameMode.entries) { mode ->
                    val active = mode == selectedMode
                    val isNewYearMode = mode == GameMode.NEW_YEAR
                    val borderColor = when {
                        active && isNewYearMode -> AmberGold
                        active -> JadeLight
                        isNewYearMode -> Color(0xFFFF5A5F).copy(alpha = 0.72f)
                        else -> ForestOutline
                    }
                    val cardBg = when {
                        active && isNewYearMode -> Color(0xFFD92B38).copy(alpha = 0.28f)
                        active -> JadePrimary.copy(alpha = 0.24f)
                        isNewYearMode -> Color(0xFF281822).copy(alpha = 0.88f)
                        else -> ForestDeep.copy(alpha = 0.88f)
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectMode(mode) }
                            .testTag("mode_chip_${mode.id}"),
                        shape = RoundedCornerShape(14.dp),
                        color = cardBg,
                        border = BorderStroke(
                            width = if (active) 1.6.dp else 1.dp,
                            color = borderColor
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(26.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(mode.defaultBiome.accentMote)
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = mode.shortRu,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (active) IvoryText else IvoryMuted
                            )
                            Text(
                                text = "${progress.bestFor(mode)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) AmberGlow else IvoryMuted.copy(alpha = 0.7f)
                            )
                            Text(
                                text = "•".repeat(mode.difficultyStars),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) AmberGold else IvoryMuted.copy(alpha = 0.5f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = onPlay,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("play_button"),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = JadePrimary,
                    contentColor = ForestObsidian
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_play),
                    style = MaterialTheme.typography.headlineSmall
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.hint_controls),
                style = MaterialTheme.typography.labelSmall,
                color = IvoryMuted.copy(alpha = 0.78f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun MinimalGameHud(
    snapshot: GameSnapshot,
    bestScore: Int,
    muted: Boolean,
    onPause: () -> Unit,
    onToggleMute: () -> Unit
) {
    val scoreBump by animateFloatAsState(
        targetValue = if (snapshot.combo >= 3) 1.08f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 400f),
        label = "scoreBump"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Score & Best compact badge
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ForestDeep.copy(alpha = 0.76f),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (snapshot.feverActive) AmberGold else ForestOutline
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "${snapshot.score}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (snapshot.feverActive) AmberGlow else IvoryText,
                        modifier = Modifier.scale(scoreBump)
                    )
                    if (snapshot.combo >= 2) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (snapshot.feverActive) AmberGold else JadePrimary.copy(alpha = 0.28f)
                        ) {
                            Text(
                                text = "×${snapshot.combo}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (snapshot.feverActive) ForestObsidian else JadeLight,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "/ $bestScore",
                            style = MaterialTheme.typography.labelMedium,
                            color = IvoryMuted
                        )
                    }
                }
            }

            // Center mode/biome timer chip
            when {
                snapshot.timeRemainingSec >= 0f -> {
                    HudStatusPill(
                        icon = Icons.Rounded.Timer,
                        text = "${ceil(snapshot.timeRemainingSec).toInt()}с",
                        tint = if (snapshot.timeRemainingSec <= 10f) TerracottaCoral else AmberGlow
                    )
                }
                snapshot.boomerangCountdownSec >= 0f -> {
                    HudStatusPill(
                        icon = Icons.Rounded.SwapHoriz,
                        text = "${ceil(snapshot.boomerangCountdownSec).toInt()}с",
                        tint = if (snapshot.boomerangCountdownSec <= 2.5f) AmberGlow else JadeLight
                    )
                }
                snapshot.waveCountdownSec >= 0f -> {
                    HudStatusPill(
                        icon = Icons.Rounded.AutoAwesome,
                        text = "В${snapshot.waveNumber} • ${ceil(snapshot.waveCountdownSec).toInt()}с",
                        tint = JadeLight
                    )
                }
                snapshot.feverActive -> {
                    HudStatusPill(
                        icon = Icons.Rounded.AutoAwesome,
                        text = "FEVER x2",
                        tint = AmberGlow
                    )
                }
                else -> {
                    Text(
                        text = snapshot.biome.titleRu.uppercase(Locale.getDefault()),
                        style = MaterialTheme.typography.labelSmall,
                        color = IvoryMuted.copy(alpha = 0.72f)
                    )
                }
            }

            // Right compact utility icons (Mute + Pause)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("hud_mute_button")
                ) {
                    Icon(
                        imageVector = if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = stringResource(R.string.cd_sound_toggle),
                        tint = if (muted) TerracottaCoral else IvoryText.copy(alpha = 0.85f),
                        modifier = Modifier.size(21.dp)
                    )
                }
                IconButton(
                    onClick = onPause,
                    modifier = Modifier.testTag("hud_pause_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = ForestDeep.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, ForestOutline)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = stringResource(R.string.cd_pause),
                            tint = IvoryText,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(19.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Ultra-slim Dash Energy & active mutation/power-up timer chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = null,
                tint = if (snapshot.isDashing) AmberGlow else JadePrimary,
                modifier = Modifier.size(14.dp)
            )
            LinearProgressIndicator(
                progress = { snapshot.dashEnergy },
                modifier = Modifier
                    .width(84.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = if (snapshot.feverActive) AmberGold else JadePrimary,
                trackColor = ForestSurface.copy(alpha = 0.85f),
                strokeCap = StrokeCap.Round
            )

            Spacer(modifier = Modifier.weight(1f))

            if (snapshot.hasShield) {
                MutationChip(label = "ЩИТ", color = JadeLight)
            }
            if (snapshot.magnetTimerSec > 0f) {
                MutationChip(label = "МАГ ${ceil(snapshot.magnetTimerSec).toInt()}", color = TerracottaCoral)
            }
            if (snapshot.freezeTimerSec > 0f) {
                MutationChip(label = "ЛЁД ${ceil(snapshot.freezeTimerSec).toInt()}", color = GlacialCyan)
            }
            if (snapshot.crusherTimerSec > 0f) {
                MutationChip(label = "ДРОБ ${ceil(snapshot.crusherTimerSec).toInt()}", color = AmberGold)
            }
            if (snapshot.phaseTimerSec > 0f) {
                MutationChip(label = "ФАЗА ${ceil(snapshot.phaseTimerSec).toInt()}", color = GlacialCyan)
            }
            if (snapshot.ouroborosTimerSec > 0f) {
                MutationChip(label = "∞ УРОБ ${ceil(snapshot.ouroborosTimerSec).toInt()}", color = AmberGlow)
            }
        }
    }
}

@Composable
private fun HudStatusPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = ForestDeep.copy(alpha = 0.82f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Text(text = text, style = MaterialTheme.typography.labelMedium, color = tint)
        }
    }
}

@Composable
private fun MutationChip(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.2f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.8f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun PauseOverlay(
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onMenu: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ScrimDark),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            shape = RoundedCornerShape(28.dp),
            color = ForestDeep,
            border = BorderStroke(1.5.dp, ForestOutline)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = AmberGold,
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = stringResource(R.string.label_paused),
                    style = MaterialTheme.typography.displayMedium,
                    color = IvoryText
                )
                Text(
                    text = "Свайп в любую сторону меняет курс • Двойной тап или удержание включает рывок",
                    style = MaterialTheme.typography.bodyMedium,
                    color = IvoryMuted,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("resume_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JadePrimary,
                        contentColor = ForestObsidian
                    )
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_resume), style = MaterialTheme.typography.titleLarge)
                }
                OutlinedButton(
                    onClick = onRestart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("pause_restart_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ForestOutline)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = IvoryText)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_restart), color = IvoryText)
                }
                OutlinedButton(
                    onClick = onMenu,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("pause_menu_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ForestOutline)
                ) {
                    Icon(Icons.Rounded.Home, contentDescription = null, tint = IvoryMuted)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_menu), color = IvoryMuted)
                }
            }
        }
    }
}

@Composable
fun GameOverOverlay(
    summary: RunSummary,
    onInstantRestart: () -> Unit,
    onMenu: () -> Unit,
    onOpenSkins: () -> Unit
) {
    AnimatedVisibility(
        visible = true,
        enter = fadeIn() + scaleIn(initialScale = 0.92f),
        exit = fadeOut()
    ) {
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
                border = BorderStroke(
                    width = 1.5.dp,
                    color = if (summary.isNewRecord) AmberGold else ForestOutline
                )
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (summary.isNewRecord) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = AmberGold.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, AmberGold)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = AmberGlow, modifier = Modifier.size(16.dp))
                                Text(
                                    text = stringResource(R.string.label_new_record),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberGlow
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Text(
                        text = summary.score.toString(),
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 54.sp),
                        color = if (summary.isNewRecord) AmberGlow else IvoryText
                    )
                    Text(
                        text = summary.reason.titleRu,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TerracottaCoral
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Run breakdown grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatCell(Modifier.weight(1f), "ДЛИНА", "${summary.maxLength}")
                        StatCell(Modifier.weight(1f), "ПЛОДЫ", "${summary.applesEaten}")
                        StatCell(Modifier.weight(1f), "КОМБО", "×${summary.bestCombo}")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatCell(Modifier.weight(1f), "СТЕНЫ/СТР", "${summary.wallsSmashed}/${summary.orbsSmashed}")
                        StatCell(Modifier.weight(1f), "БЛИЗКО", "${summary.nearMisses}")
                        StatCell(Modifier.weight(1f), "РЕКОРД", "${maxOf(summary.score, summary.previousBest)}")
                    }

                    if (summary.earnedMedals.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(summary.earnedMedals) { medal ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = AmberGold.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.7f))
                                ) {
                                    Text(
                                        text = medal,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberGlow,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    val unlockedAll = summary.newlyUnlockedSkins + summary.newlyUnlockedTrails
                    if (unlockedAll.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onOpenSkins),
                            shape = RoundedCornerShape(14.dp),
                            color = JadePrimary.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, JadePrimary)
                        ) {
                            Text(
                                text = "Открыто: ${unlockedAll.joinToString(", ")}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = JadeLight,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = onInstantRestart,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("restart_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = JadePrimary,
                            contentColor = ForestObsidian
                        )
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_restart), style = MaterialTheme.typography.headlineSmall)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onMenu,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("gameover_menu_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ForestOutline)
                        ) {
                            Icon(Icons.Rounded.Home, contentDescription = null, tint = IvoryMuted, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_menu), color = IvoryMuted)
                        }
                        OutlinedButton(
                            onClick = onOpenSkins,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("gameover_skins_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ForestOutline)
                        ) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("СКИНЫ", color = AmberGlow)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCell(modifier: Modifier, label: String, value: String) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = ForestSurface,
        border = BorderStroke(1.dp, ForestOutline.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = IvoryText
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = IvoryMuted
            )
        }
    }
}

private fun computeNewYearBadgeText(): String {
    val now = Calendar.getInstance()
    val month = now.get(Calendar.MONTH)
    val day = now.get(Calendar.DAY_OF_MONTH)
    val targetYear = if (month == Calendar.JANUARY && day <= 10) {
        return "С НОВЫМ ${now.get(Calendar.YEAR)} ГОДОМ! • САЛЮТ"
    } else {
        now.get(Calendar.YEAR) + 1
    }
    val nextNy = Calendar.getInstance().apply {
        set(targetYear, Calendar.JANUARY, 1, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val diffMs = (nextNy.timeInMillis - now.timeInMillis).coerceAtLeast(0L)
    val days = (diffMs / (1000L * 60L * 60L * 24L)).toInt()
    val hours = ((diffMs / (1000L * 60L * 60L)) % 24L).toInt()
    return when {
        days <= 0 -> "ДО $targetYear: $hours ч • САЛЮТ"
        else -> "ДО НГ $targetYear: ${days}д ${hours}ч • САЛЮТ"
    }
}

@Composable
fun MultiplayerComingSoonDialog(onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ScrimDark)
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .clickable(enabled = false) {},
            shape = RoundedCornerShape(28.dp),
            color = ForestDeep,
            border = BorderStroke(1.5.dp, AmberGold.copy(alpha = 0.75f))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = AmberGold.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.65f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = AmberGlow,
                        modifier = Modifier
                            .padding(14.dp)
                            .size(32.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = AmberGold.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, AmberGold)
                ) {
                    Text(
                        text = "СКОРО",
                        style = MaterialTheme.typography.labelLarge,
                        color = AmberGlow,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "МУЛЬТИПЛЕЕР",
                    style = MaterialTheme.typography.headlineSmall,
                    color = IvoryText
                )
                Text(
                    text = "Онлайн-режим появится в одном из следующих обновлений. А пока мы добавляем новые карты, скины, музыку и праздничные события!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = IvoryMuted,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("multiplayer_soon_close_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JadePrimary,
                        contentColor = ForestObsidian
                    )
                ) {
                    Text("ПОНЯТНО", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
