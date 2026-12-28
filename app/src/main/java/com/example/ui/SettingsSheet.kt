package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PlayerSettings
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.IvoryMuted
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JadePrimary
import com.example.viewport.FitMode
import kotlin.math.roundToInt

@Composable
fun SettingsSheet(
    settings: PlayerSettings,
    onSwipeThresholdChange: (Float) -> Unit,
    onFitModeChange: (FitMode) -> Unit,
    onToggleSfx: () -> Unit,
    onToggleAmbient: () -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleGhost: () -> Unit,
    onToggleFestive: () -> Unit = {},
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false) {},
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = ForestDeep,
            border = BorderStroke(1.dp, ForestOutline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "НАСТРОЙКИ",
                        style = MaterialTheme.typography.headlineSmall,
                        color = IvoryText
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_settings_button")
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = IvoryMuted
                        )
                    }
                }

                // Swipe sensitivity slider
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Порог свайпа",
                            style = MaterialTheme.typography.titleMedium,
                            color = IvoryText
                        )
                        Text(
                            text = "${settings.swipeThresholdDp.roundToInt()} dp",
                            style = MaterialTheme.typography.labelLarge,
                            color = AmberGold
                        )
                    }
                    Slider(
                        value = settings.swipeThresholdDp,
                        onValueChange = onSwipeThresholdChange,
                        valueRange = 14f..48f,
                        colors = SliderDefaults.colors(
                            thumbColor = AmberGold,
                            activeTrackColor = AmberGold,
                            inactiveTrackColor = ForestOutline
                        )
                    )
                }

                // Viewport FitMode selector
                Text(
                    text = "РЕЖИМ ЭКРАНА (VIEWPORT FITTER)",
                    style = MaterialTheme.typography.labelSmall,
                    color = JadePrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FitMode.entries.forEach { mode ->
                        val active = settings.fitMode == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onFitModeChange(mode) }
                                .testTag("fit_mode_${mode.name.lowercase()}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) JadePrimary.copy(alpha = 0.22f) else ForestSurface,
                            border = BorderStroke(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) JadePrimary else ForestOutline
                            )
                        ) {
                            Text(
                                text = mode.labelRu,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) IvoryText else IvoryMuted,
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp)
                            )
                        }
                    }
                }
                Text(
                    text = settings.fitMode.descRu,
                    style = MaterialTheme.typography.bodyMedium,
                    color = IvoryMuted
                )

                ToggleRow("Звуковые эффекты", !settings.sfxMuted, onToggleSfx, "toggle_sfx")
                ToggleRow("Новогодняя музыка", !settings.ambientMuted, onToggleAmbient, "toggle_ambient")
                ToggleRow("Новогодние шапочки и снег", settings.festiveMode, onToggleFestive, "toggle_festive")
                ToggleRow("Виброотклик", settings.hapticsEnabled, onToggleHaptics, "toggle_haptics")
                ToggleRow("Ghost-призрак рекорда", settings.showGhost, onToggleGhost, "toggle_ghost")

                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = IvoryText
        )
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = ForestDeep,
                checkedTrackColor = JadePrimary,
                uncheckedThumbColor = IvoryMuted,
                uncheckedTrackColor = ForestSurface
            )
        )
    }
}
