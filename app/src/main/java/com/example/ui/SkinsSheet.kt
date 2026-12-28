package com.example.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.assets.SnakeSkin
import com.example.assets.TrailStyle
import com.example.data.PlayerProgress
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.IvoryMuted
import com.example.ui.theme.IvoryText
import com.example.ui.theme.JadePrimary

@Composable
fun SkinsSheet(
    progress: PlayerProgress,
    selectedSkinId: String,
    selectedTrailId: String,
    festiveMode: Boolean = true,
    onSelectSkin: (String) -> Unit,
    onSelectTrail: (String) -> Unit,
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
                .heightIn(max = 580.dp)
                .clickable(enabled = false) {},
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = ForestDeep,
            border = BorderStroke(1.dp, ForestOutline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ЧЕШУЯ И ШЛЕЙФЫ",
                        style = MaterialTheme.typography.headlineSmall,
                        color = IvoryText
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_skins_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = IvoryMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(
                            text = "СКИНЫ ЗМЕЙКИ",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                        )
                    }
                    items(SnakeSkin.availableSkins()) { skin ->
                        val unlocked = skin.id in progress.unlockedSkinIds || (skin.isDebugOnly && BuildConfig.DEBUG)
                        val selected = skin.id == selectedSkinId
                        SkinRowCard(
                            skin = skin,
                            unlocked = unlocked,
                            selected = selected,
                            festiveMode = festiveMode,
                            onClick = { if (unlocked) onSelectSkin(skin.id) }
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "ШЛЕЙФЫ ХВОСТА",
                            style = MaterialTheme.typography.labelSmall,
                            color = JadePrimary,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    items(TrailStyle.ALL) { trail ->
                        val unlocked = trail.id in progress.unlockedTrailIds
                        val selected = trail.id == selectedTrailId
                        TrailRowCard(
                            trail = trail,
                            unlocked = unlocked,
                            selected = selected,
                            onClick = { if (unlocked) onSelectTrail(trail.id) }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }
        }
    }
}

@Composable
private fun SkinRowCard(
    skin: SnakeSkin,
    unlocked: Boolean,
    selected: Boolean,
    festiveMode: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = unlocked, onClick = onClick)
            .testTag("skin_card_${skin.id}"),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) ForestSurface.copy(alpha = 1f) else ForestSurface.copy(alpha = 0.65f),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) AmberGold else ForestOutline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Live miniature procedural snake swatch
            Canvas(
                modifier = Modifier
                    .size(width = 76.dp, height = 38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0C1710))
            ) {
                val cy = size.height * 0.5f
                val alpha = if (unlocked) 1f else 0.4f
                drawLine(
                    color = skin.outlineColor.copy(alpha = alpha),
                    start = Offset(14f, cy),
                    end = Offset(size.width - 18f, cy),
                    strokeWidth = 22f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = skin.bodyPrimary.copy(alpha = alpha),
                    start = Offset(14f, cy),
                    end = Offset(size.width - 18f, cy),
                    strokeWidth = 17f,
                    cap = StrokeCap.Round
                )
                for (i in 0..3) {
                    val x = 18f + i * 14f
                    val d = Path().apply {
                        moveTo(x + 5f, cy)
                        lineTo(x, cy - 5f)
                        lineTo(x - 5f, cy)
                        lineTo(x, cy + 5f)
                        close()
                    }
                    drawPath(d, skin.bodySecondary.copy(alpha = alpha * 0.9f))
                }
                val hx = size.width - 16f
                drawCircle(skin.bodyPrimary.copy(alpha = alpha), 11f, Offset(hx, cy))
                drawCircle(skin.eyeIris.copy(alpha = alpha), 3.1f, Offset(hx + 3f, cy - 4.5f))
                drawCircle(skin.eyeIris.copy(alpha = alpha), 3.1f, Offset(hx + 3f, cy + 4.5f))
                if (festiveMode) {
                    val brimY = cy - 9.5f
                    val hat = Path().apply {
                        moveTo(hx - 10f, brimY)
                        quadraticTo(hx - 5f, brimY - 12f, hx + 6f, brimY - 6f)
                        lineTo(hx + 9f, brimY)
                        close()
                    }
                    drawPath(hat, Color(0xFFD92B38).copy(alpha = alpha))
                    drawLine(
                        color = Color.White.copy(alpha = alpha),
                        start = Offset(hx - 10f, brimY),
                        end = Offset(hx + 9f, brimY),
                        strokeWidth = 4.5f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(Color.White.copy(alpha = alpha), 3.4f, Offset(hx + 7f, brimY - 6f))
                }
            }

            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = skin.titleRu,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (unlocked) IvoryText else IvoryMuted
                    )
                    if (skin.isDebugOnly) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFD93848).copy(alpha = 0.24f),
                            border = BorderStroke(1.dp, Color(0xFFD93848))
                        ) {
                            Text(
                                text = "ADMIN",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFFD864),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = if (unlocked) "Открыто" else skin.unlockHintRu,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (unlocked) JadePrimary else IvoryMuted.copy(alpha = 0.78f)
                )
            }
            if (selected) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AmberGold)
            } else if (!unlocked) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = IvoryMuted.copy(alpha = 0.65f))
            }
        }
    }
}

@Composable
private fun TrailRowCard(
    trail: TrailStyle,
    unlocked: Boolean,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = unlocked, onClick = onClick)
            .testTag("trail_card_${trail.id}"),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) ForestSurface else ForestSurface.copy(alpha = 0.65f),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) JadePrimary else ForestOutline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Canvas(
                modifier = Modifier
                    .size(width = 76.dp, height = 34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0C1710))
            ) {
                val cy = size.height * 0.5f
                val alpha = if (unlocked) 1f else 0.35f
                for (i in 0..4) {
                    val x = 14f + i * 13f
                    val r = 2.5f + i * 1.4f
                    val c = if (i % 2 == 0) trail.primaryColor else trail.secondaryColor
                    drawCircle(c.copy(alpha = alpha * (0.4f + i * 0.14f)), r, Offset(x, cy))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = trail.titleRu,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (unlocked) IvoryText else IvoryMuted
                )
                Text(
                    text = if (unlocked) "Открыто" else trail.unlockHintRu,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (unlocked) JadePrimary else IvoryMuted.copy(alpha = 0.78f)
                )
            }
            if (selected) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = JadePrimary)
            } else if (!unlocked) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = IvoryMuted.copy(alpha = 0.65f))
            }
        }
    }
}
