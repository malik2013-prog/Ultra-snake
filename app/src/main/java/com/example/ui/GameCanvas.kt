package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.BuildConfig
import com.example.assets.AssetKey
import com.example.assets.AssetPack
import com.example.assets.BiomeId
import com.example.assets.ScalePattern
import com.example.assets.SnakeSkin
import com.example.assets.TrailShape
import com.example.assets.TrailStyle
import com.example.multiplayer.MultiplayerPlayer
import com.example.engine.Cell
import com.example.engine.Direction
import com.example.engine.FoodItem
import com.example.engine.FoodType
import com.example.engine.GameSnapshot
import com.example.engine.HazardState
import com.example.engine.ParticleKind
import com.example.viewport.ViewportSpec
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** State for the vanishing ghost swipe indicator rendered around touch anchor. */
data class GestureVisualState(
    val active: Boolean = false,
    val anchorX: Float = 0f,
    val anchorY: Float = 0f,
    val vectorX: Float = 0f,
    val vectorY: Float = 0f,
    val lastDirection: Direction? = null,
    val alpha: Float = 0f,
    val isHoldDashing: Boolean = false,
    val dashEnergy: Float = 1f
)

@Composable
fun GameCanvas(
    snapshot: GameSnapshot,
    viewport: ViewportSpec,
    assetPack: AssetPack,
    skin: SnakeSkin,
    trail: TrailStyle,
    gestureVisual: GestureVisualState,
    showGhost: Boolean,
    rivalPlayers: List<MultiplayerPlayer> = emptyList(),
    festiveMode: Boolean = true,
    modifier: Modifier = Modifier
) {
    // Ensure resolution-exact cached bitmaps exist (zero allocation per frame)
    val cacheKey = viewport.assetCacheKey(snapshot.biome.name, skin.id)
    assetPack.ensureBuilt(cacheKey, snapshot.biome)

    // Precompute ambient bleed dust motes deterministically
    val ambientMotes = remember {
        val rng = Random(2026)
        List(26) {
            AmbientMote(
                nx = rng.nextFloat(),
                ny = rng.nextFloat(),
                speed = 0.012f + rng.nextFloat() * 0.025f,
                phase = rng.nextFloat() * 6.28f,
                radius = 1.6f + rng.nextFloat() * 2.8f
            )
        }
    }

    // Precompute parallax snowflakes for New Year mode
    val snowflakes = remember {
        val rng = Random(2027)
        List(44) { idx ->
            AmbientMote(
                nx = rng.nextFloat(),
                ny = rng.nextFloat(),
                speed = if (idx < 16) 0.028f + rng.nextFloat() * 0.02f else 0.052f + rng.nextFloat() * 0.036f,
                phase = rng.nextFloat() * 6.28f,
                radius = if (idx < 16) 1.8f + rng.nextFloat() * 1.4f else 2.8f + rng.nextFloat() * 2.6f
            )
        }
    }

    val floatingTextPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setShadowLayer(6f, 0f, 2f, android.graphics.Color.BLACK)
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val t = snapshot.timeElapsedSec
        val biome = snapshot.biome

        // 1. Full-bleed atmospheric backdrop (no black bars on any aspect ratio)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(biome.bleedInner, biome.bleedOuter),
                center = Offset(viewport.playfieldRect.centerX, viewport.playfieldRect.centerY),
                radius = (size.maxDimension * 0.78f).coerceAtLeast(1f)
            ),
            size = size
        )

        // Decorative subtle architectural rings and faint Ouroboros watermark in the bleed area
        drawBleedAtmosphere(
            biome = biome,
            viewport = viewport,
            motes = ambientMotes,
            t = t,
            fever = snapshot.feverActive,
            ouroborosActive = snapshot.ouroborosTimerSec > 0f
        )

        // 2. Camera shake offset in physical pixels
        val shakeMag = snapshot.shakeIntensity * viewport.tileSizePx * 0.24f
        val shakeX = if (shakeMag > 0.2f) sin(t * 78f) * shakeMag else 0f
        val shakeY = if (shakeMag > 0.2f) cos(t * 64f + 0.8f) * shakeMag else 0f

        withTransform({
            translate(left = shakeX, top = shakeY)
        }) {
            // 3. Carved stone frame around playfield
            drawPlayfieldFrame(viewport, biome, snapshot.feverActive, snapshot.boomerangCountdownSec, t)
            if (festiveMode) {
                drawFestiveGarland(viewport, t)
            }

            // 4. Cached checkerboard stone tiles
            val tileSizeInt = viewport.tileSizePx.roundToInt().coerceAtLeast(1)
            val evenBmp = assetPack[AssetKey.TILE_EVEN]
            val oddBmp = assetPack[AssetKey.TILE_ODD]
            val iceBmp = assetPack[AssetKey.ICE_TILE]

            for (row in 0 until snapshot.rows) {
                for (col in 0 until snapshot.cols) {
                    val left = (viewport.offsetX + col * viewport.tileSizePx).roundToInt()
                    val top = (viewport.offsetY + row * viewport.tileSizePx).roundToInt()
                    val img = if ((col + row) % 2 == 0) evenBmp else oddBmp
                    if (img != null) {
                        drawImage(
                            image = img,
                            dstOffset = IntOffset(left, top),
                            dstSize = IntSize(tileSizeInt, tileSizeInt)
                        )
                    }
                    if (iceBmp != null && Cell(col, row) in snapshot.iceCells) {
                        drawImage(
                            image = iceBmp,
                            dstOffset = IntOffset(left, top),
                            dstSize = IntSize(tileSizeInt, tileSizeInt),
                            alpha = 0.85f
                        )
                    }
                }
            }

            // 5. Wind current lanes (animated drifting chevrons)
            drawWindLanes(snapshot, viewport, biome, t)

            // 6. Runic Portals (rotating outer rings)
            drawPortals(snapshot, viewport, assetPack, t)

            // 6b. Dynamic hazards: Lava Vents & Rhythm Spike Traps
            drawLavaVents(snapshot, viewport, t)
            drawSpikeTraps(snapshot, viewport, t)

            // 7. Solid & cracked destructible walls
            val solidBmp = assetPack[AssetKey.WALL_SOLID]
            val crackedBmp = assetPack[AssetKey.WALL_CRACKED]
            if (solidBmp != null) {
                snapshot.solidWalls.forEach { cell ->
                    drawImage(
                        image = solidBmp,
                        dstOffset = IntOffset(
                            (viewport.offsetX + cell.x * viewport.tileSizePx).roundToInt(),
                            (viewport.offsetY + cell.y * viewport.tileSizePx).roundToInt()
                        ),
                        dstSize = IntSize(tileSizeInt, tileSizeInt)
                    )
                }
            }
            if (crackedBmp != null) {
                snapshot.crackedWalls.forEach { cell ->
                    drawImage(
                        image = crackedBmp,
                        dstOffset = IntOffset(
                            (viewport.offsetX + cell.x * viewport.tileSizePx).roundToInt(),
                            (viewport.offsetY + cell.y * viewport.tileSizePx).roundToInt()
                        ),
                        dstSize = IntSize(tileSizeInt, tileSizeInt)
                    )
                }
            }

            // 8. Personal-best Ghost replay snake
            if (showGhost && snapshot.ghostTrail.size >= 2) {
                drawGhostSnake(snapshot.ghostTrail, viewport)
            }

            // 9. Dash afterimages
            snapshot.afterimages.forEach { ghost ->
                val center = viewport.worldToScreen(ghost.x + 0.5f, ghost.y + 0.5f)
                val alpha = (ghost.life / ghost.maxLife).coerceIn(0f, 1f) * 0.42f
                drawCircle(
                    color = Color(ghost.colorArgb).copy(alpha = alpha),
                    radius = viewport.tileSizePx * 0.42f,
                    center = Offset(center.x, center.y)
                )
            }

            // 9b. Active Magnet pull beams
            drawMagnetBeams(snapshot, viewport, t)

            // 10. Food items with bob animation, glow, and countdown ring
            snapshot.foods.forEach { food ->
                drawFoodItem(food, viewport, assetPack, t)
            }

            // 10b. Patrolling Sentinel Orbs
            drawPatrolOrbs(snapshot, viewport, t)

            // 11. Living Snake (interpolated 60/120 FPS body, scales, gulp, eye tracking, tongue, Santa hat)
            if (snapshot.body.isNotEmpty()) {
                drawSnake(snapshot, viewport, skin, trail, t, festiveMode)
            }

            // 11b. Remote multiplayer rivals (ghost head markers & score tags + miniature Santa hats)
            if (rivalPlayers.isNotEmpty()) {
                drawMultiplayerRivals(rivalPlayers, viewport, t, floatingTextPaint, festiveMode)
            }

            // 12. Particles, Shards & Shockwaves
            drawParticles(snapshot, viewport)

            // 13. Floating score / status popups
            drawFloatingTexts(snapshot, viewport, floatingTextPaint)
        }

        // 13b. Atmospheric Lantern Cone in Night Hunt mode
        if (snapshot.mode.usesLantern && snapshot.body.isNotEmpty()) {
            drawLanternOverlay(snapshot, viewport, t)
        }

        // 14. Brief screen flash tint (Fever start, wall shatter, shield save, damage)
        if (snapshot.flashAlpha > 0.01f) {
            drawRect(
                color = Color(snapshot.flashColorArgb).copy(alpha = snapshot.flashAlpha),
                size = size
            )
        }

        // 15. Fever golden vignette / Chrono icy cyan vignette
        if (snapshot.feverActive) {
            val pulse = 0.14f + 0.08f * sin(t * 7f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color(0xFFECB43D).copy(alpha = pulse)),
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    radius = (size.maxDimension * 0.65f).coerceAtLeast(1f)
                ),
                size = size
            )
        } else if (snapshot.freezeTimerSec > 0f) {
            val pulse = 0.16f + 0.06f * sin(t * 4f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color(0xFF56C8DE).copy(alpha = pulse)),
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    radius = (size.maxDimension * 0.64f).coerceAtLeast(1f)
                ),
                size = size
            )
        }

        // 15b. Gentle multi-layer falling snow across the screen
        if (festiveMode) {
            drawSnowfall(snowflakes, viewport, t)
        }

        // 16. Ghost swipe gesture indicator (pure touch feedback, fades away on release)
        if (gestureVisual.alpha > 0.02f) {
            drawGestureIndicator(gestureVisual, viewport.density)
        }
    }
}

private data class AmbientMote(
    val nx: Float,
    val ny: Float,
    val speed: Float,
    val phase: Float,
    val radius: Float
)

private fun DrawScope.drawBleedAtmosphere(
    biome: BiomeId,
    viewport: ViewportSpec,
    motes: List<AmbientMote>,
    t: Float,
    fever: Boolean,
    ouroborosActive: Boolean
) {
    // Subtle rotating Ouroboros serpent-ring watermark behind the board
    val ringCenter = Offset(viewport.playfieldRect.centerX, viewport.playfieldRect.centerY)
    val ringRadius = min(viewport.playfieldRect.width, viewport.playfieldRect.height) * 0.56f
    val ringColor = if (ouroborosActive || fever) Color(0xFFECB43D) else biome.accentMote
    val ringAlpha = if (ouroborosActive) 0.22f + 0.06f * sin(t * 7f) else 0.075f
    val strokeW = (viewport.density * 3.2f).coerceAtLeast(2f)

    rotate(degrees = (t * if (ouroborosActive) 28f else 6f) % 360f, pivot = ringCenter) {
        drawArc(
            color = ringColor.copy(alpha = ringAlpha),
            startAngle = 14f,
            sweepAngle = 330f,
            useCenter = false,
            topLeft = Offset(ringCenter.x - ringRadius, ringCenter.y - ringRadius),
            size = Size(ringRadius * 2f, ringRadius * 2f),
            style = Stroke(width = strokeW, cap = StrokeCap.Round)
        )
        // Small inner rune circle
        drawCircle(
            color = ringColor.copy(alpha = ringAlpha * 0.55f),
            radius = ringRadius * 0.88f,
            center = ringCenter,
            style = Stroke(width = strokeW * 0.38f)
        )
        // Stylized serpent head closing toward the tail tip at ~0 degrees
        val headAngle = Math.toRadians(6.0)
        val hx = ringCenter.x + cos(headAngle).toFloat() * ringRadius
        val hy = ringCenter.y + sin(headAngle).toFloat() * ringRadius
        val headR = strokeW * 2.2f
        val headPath = Path().apply {
            moveTo(hx - headR * 0.4f, hy - headR * 1.4f)
            lineTo(hx + headR * 1.0f, hy - headR * 0.1f)
            lineTo(hx - headR * 0.2f, hy + headR * 0.9f)
            lineTo(hx - headR * 1.0f, hy - headR * 0.3f)
            close()
        }
        drawPath(headPath, ringColor.copy(alpha = ringAlpha * 1.45f))
    }

    val accent = if (fever) Color(0xFFFFD873) else biome.accentMote
    motes.forEach { m ->
        val x = ((m.nx + sin(t * 0.4f + m.phase) * 0.03f) * size.width)
        val y = (((m.ny - t * m.speed) % 1f + 1f) % 1f) * size.height
        // Soften motes inside playfield so game silhouettes stay crystal clear
        val inside = viewport.playfieldRect.contains(x, y)
        val alpha = (if (inside) 0.07f else 0.28f) * (0.55f + 0.45f * sin(t * 2.1f + m.phase))
        drawCircle(
            color = accent.copy(alpha = alpha),
            radius = m.radius * viewport.density * 0.5f,
            center = Offset(x, y)
        )
    }
}

private fun DrawScope.drawPlayfieldFrame(
    viewport: ViewportSpec,
    biome: BiomeId,
    fever: Boolean,
    boomerangCountdown: Float,
    t: Float
) {
    val r = viewport.playfieldRect
    val b = viewport.borderThicknessPx.coerceAtLeast(4f)
    val outerLeft = r.left - b
    val outerTop = r.top - b
    val outerW = r.width + b * 2f
    val outerH = r.height + b * 2f
    val corner = CornerRadius(b * 0.72f, b * 0.72f)

    // Deep drop shadow grounding the board
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.48f),
        topLeft = Offset(outerLeft + 2f, outerTop + b * 0.45f),
        size = Size(outerW, outerH),
        cornerRadius = corner
    )

    // Outer beveled stone frame
    val borderColorTop = when {
        fever -> Color(0xFFECB43D)
        boomerangCountdown in 0f..2.2f -> {
            val blink = 0.5f + 0.5f * sin(t * 14f)
            Color(
                red = biome.borderTop.red + (0.92f - biome.borderTop.red) * blink,
                green = biome.borderTop.green + (0.70f - biome.borderTop.green) * blink,
                blue = biome.borderTop.blue + (0.24f - biome.borderTop.blue) * blink
            )
        }
        else -> biome.borderTop
    }

    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(borderColorTop, biome.borderSide),
            start = Offset(outerLeft, outerTop),
            end = Offset(outerLeft + outerW, outerTop + outerH)
        ),
        topLeft = Offset(outerLeft, outerTop),
        size = Size(outerW, outerH),
        cornerRadius = corner
    )

    // Inner recessed lip around tiles
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.35f),
        topLeft = Offset(r.left - 2f, r.top - 2f),
        size = Size(r.width + 4f, r.height + 4f),
        cornerRadius = CornerRadius(4f, 4f)
    )

    // Corner brass/gold rivets
    val rivetOffset = b * 0.5f
    val rivetRadius = (b * 0.19f).coerceIn(2f, 5f)
    val corners = listOf(
        Offset(outerLeft + rivetOffset, outerTop + rivetOffset),
        Offset(outerLeft + outerW - rivetOffset, outerTop + rivetOffset),
        Offset(outerLeft + rivetOffset, outerTop + outerH - rivetOffset),
        Offset(outerLeft + outerW - rivetOffset, outerTop + outerH - rivetOffset)
    )
    corners.forEach { c ->
        drawCircle(color = Color(0xFF2B2112), radius = rivetRadius * 1.2f, center = c)
        drawCircle(color = Color(0xFFECB43D).copy(alpha = 0.85f), radius = rivetRadius * 0.78f, center = c)
    }
}

private fun DrawScope.drawWindLanes(
    snapshot: GameSnapshot,
    viewport: ViewportSpec,
    biome: BiomeId,
    t: Float
) {
    val tile = viewport.tileSizePx
    snapshot.windLanes.forEach { lane ->
        val angleDeg = Math.toDegrees(lane.direction.angleRad().toDouble()).toFloat()
        lane.cells.forEach { cell ->
            val cx = viewport.offsetX + (cell.x + 0.5f) * tile
            val cy = viewport.offsetY + (cell.y + 0.5f) * tile
            val phase = ((t * 2.4f + (cell.x + cell.y) * 0.32f) % 1f)
            val alpha = sin(phase * PI.toFloat()) * 0.52f
            val shift = (phase - 0.5f) * tile * 0.42f
            val ox = cx + lane.direction.dx * shift
            val oy = cy + lane.direction.dy * shift

            rotate(degrees = angleDeg, pivot = Offset(ox, oy)) {
                val p = Path().apply {
                    moveTo(ox - tile * 0.18f, oy - tile * 0.22f)
                    lineTo(ox + tile * 0.16f, oy)
                    lineTo(ox - tile * 0.18f, oy + tile * 0.22f)
                }
                drawPath(
                    path = p,
                    color = biome.windColor.copy(alpha = alpha),
                    style = Stroke(width = tile * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

private fun DrawScope.drawPortals(
    snapshot: GameSnapshot,
    viewport: ViewportSpec,
    assetPack: AssetPack,
    t: Float
) {
    val tileInt = viewport.tileSizePx.roundToInt().coerceAtLeast(1)
    val bmpA = assetPack[AssetKey.PORTAL_RING_A]
    val bmpB = assetPack[AssetKey.PORTAL_RING_B]
    snapshot.portals.forEach { pair ->
        listOf(pair.a to bmpA, pair.b to bmpB).forEachIndexed { idx, (cell, img) ->
            if (img != null) {
                val cx = viewport.offsetX + (cell.x + 0.5f) * viewport.tileSizePx
                val cy = viewport.offsetY + (cell.y + 0.5f) * viewport.tileSizePx
                val deg = if (idx == 0) t * 68f else -t * 68f
                rotate(degrees = deg, pivot = Offset(cx, cy)) {
                    drawImage(
                        image = img,
                        dstOffset = IntOffset(
                            (cx - viewport.tileSizePx * 0.5f).roundToInt(),
                            (cy - viewport.tileSizePx * 0.5f).roundToInt()
                        ),
                        dstSize = IntSize(tileInt, tileInt)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawGhostSnake(ghostTrail: List<Cell>, viewport: ViewportSpec) {
    val tile = viewport.tileSizePx
    ghostTrail.forEachIndexed { idx, cell ->
        val frac = 1f - idx.toFloat() / ghostTrail.size.toFloat()
        val cx = viewport.offsetX + (cell.x + 0.5f) * tile
        val cy = viewport.offsetY + (cell.y + 0.5f) * tile
        drawCircle(
            color = Color(0xFFB4F0D1).copy(alpha = 0.08f + frac * 0.16f),
            radius = tile * (0.24f + frac * 0.14f),
            center = Offset(cx, cy)
        )
        if (idx == 0) {
            drawCircle(
                color = Color(0xFFEAFBF2).copy(alpha = 0.34f),
                radius = tile * 0.42f,
                center = Offset(cx, cy),
                style = Stroke(width = 2f)
            )
        }
    }
}

private fun DrawScope.drawFoodItem(
    food: FoodItem,
    viewport: ViewportSpec,
    assetPack: AssetPack,
    t: Float
) {
    val key = when (food.type) {
        FoodType.NORMAL -> AssetKey.FOOD_APPLE
        FoodType.GOLD -> AssetKey.FOOD_GOLD
        FoodType.CRUSHER -> AssetKey.FOOD_CRUSHER
        FoodType.PHASE -> AssetKey.FOOD_PHASE
        FoodType.ROT -> AssetKey.FOOD_ROT
        FoodType.MAGNET -> AssetKey.FOOD_MAGNET
        FoodType.FREEZE -> AssetKey.FOOD_FREEZE
        FoodType.SHIELD -> AssetKey.FOOD_SHIELD
        FoodType.FRENZY -> AssetKey.FOOD_FRENZY
        FoodType.GIFT -> AssetKey.FOOD_GIFT
    }
    val bmp = assetPack[key] ?: return
    val tile = viewport.tileSizePx
    val cx = viewport.offsetX + (food.cell.x + 0.5f) * tile
    val cy = viewport.offsetY + (food.cell.y + 0.5f) * tile

    val bob = sin(t * 4.2f + food.cell.x * 0.7f) * tile * 0.055f
    val pulse = 1f + sin(t * 5.2f) * if (food.type == FoodType.GOLD || food.type == FoodType.FRENZY || food.type == FoodType.GIFT) 0.09f else 0.04f
    val drawSize = (tile * pulse).roundToInt().coerceAtLeast(1)

    // Timed food ring indicator
    if (food.maxTtlSec > 0f) {
        val ringColor = when (food.type) {
            FoodType.GOLD, FoodType.FRENZY -> Color(0xFFECB43D)
            FoodType.GIFT -> Color(0xFFFF5A5F)
            FoodType.CRUSHER -> Color(0xFFEB8A3E)
            FoodType.PHASE -> Color(0xFF56C8DE)
            FoodType.ROT -> Color(0xFFC291BF)
            FoodType.MAGNET -> Color(0xFFE76045)
            FoodType.FREEZE -> Color(0xFF9DF0FF)
            FoodType.SHIELD -> Color(0xFF6CE3A7)
            else -> Color.White
        }
        val ringR = tile * 0.48f
        drawArc(
            color = ringColor.copy(alpha = 0.85f),
            startAngle = -90f,
            sweepAngle = 360f * food.lifeFraction,
            useCenter = false,
            topLeft = Offset(cx - ringR, cy - ringR),
            size = Size(ringR * 2f, ringR * 2f),
            style = Stroke(width = (tile * 0.075f).coerceAtLeast(2f), cap = StrokeCap.Round)
        )
    }

    drawImage(
        image = bmp,
        dstOffset = IntOffset(
            (cx - drawSize * 0.5f).roundToInt(),
            (cy - drawSize * 0.5f + bob).roundToInt()
        ),
        dstSize = IntSize(drawSize, drawSize)
    )
}

private fun DrawScope.drawSnake(
    snapshot: GameSnapshot,
    viewport: ViewportSpec,
    skin: SnakeSkin,
    trail: TrailStyle,
    t: Float,
    festiveMode: Boolean
) {
    val tile = viewport.tileSizePx
    val p = snapshot.stepProgress
    val body = snapshot.body
    val prev = snapshot.prevBody
    val count = body.size
    val isPhasing = snapshot.phaseTimerSec > 0f
    val isCrusher = snapshot.crusherTimerSec > 0f
    val isFever = snapshot.feverActive

    // Compute 60/120 FPS smoothly interpolated centers for every segment
    val points = List(count) { i ->
        val cur = body[i]
        val prv = prev.getOrElse(i) { cur }
        val dx = cur.x - prv.x
        val dy = cur.y - prv.y
        val ix = if (abs(dx) > 2) cur.x.toFloat() else prv.x + dx * p
        val iy = if (abs(dy) > 2) cur.y.toFloat() else prv.y + dy * p
        Offset(
            x = viewport.offsetX + (ix + 0.5f) * tile,
            y = viewport.offsetY + (iy + 0.5f) * tile
        )
    }

    val bodyAlpha = if (isPhasing) 0.62f + 0.2f * sin(t * 24f) else 1f
    val glitchOffset = if (isPhasing) sin(t * 48f) * tile * 0.08f else 0f

    // Subtle trail accents emerging behind tail
    if (points.size >= 2) {
        val tail = points.last()
        val prevTail = points[points.lastIndex - 1]
        val tdx = tail.x - prevTail.x
        val tdy = tail.y - prevTail.y
        if (abs(tdx) < tile * 2.5f && abs(tdy) < tile * 2.5f) {
            repeat(3) { k ->
                val f = ((t * 3.5f + k * 0.33f) % 1f)
                val px = tail.x + tdx * f * 0.55f + sin(t * 9f + k * 2.1f) * tile * 0.14f
                val py = tail.y + tdy * f * 0.55f + cos(t * 8f + k * 1.7f) * tile * 0.14f
                val r = tile * (0.14f - f * 0.09f).coerceAtLeast(0.03f)
                val color = if (k % 2 == 0) trail.primaryColor else trail.secondaryColor
                drawTrailShape(trail.shapeKind, Offset(px, py), r, color.copy(alpha = (1f - f) * 0.62f))
            }
        }
    }

    // Contact drop shadow beneath entire snake
    for (i in points.lastIndex downTo 0) {
        val pt = points[i]
        val taper = segmentTaper(i, count)
        drawCircle(
            color = Color.Black.copy(alpha = 0.28f * bodyAlpha),
            radius = tile * 0.44f * taper,
            center = Offset(pt.x, pt.y + tile * 0.10f)
        )
    }

    // Outer continuous outline links (avoid drawing across portal/border jumps!)
    for (i in 0 until points.lastIndex) {
        val a = points[i]
        val b = points[i + 1]
        if (abs(a.x - b.x) < tile * 1.8f && abs(a.y - b.y) < tile * 1.8f) {
            val taper = (segmentTaper(i, count) + segmentTaper(i + 1, count)) * 0.5f
            drawLine(
                color = skin.outlineColor.copy(alpha = bodyAlpha),
                start = a,
                end = b,
                strokeWidth = tile * 0.88f * taper,
                cap = StrokeCap.Round
            )
        }
    }

    // Draw articulated body segments from tail -> neck
    for (i in points.lastIndex downTo 1) {
        val pt = points[i]
        val nextPt = points[i - 1]
        val jump = abs(pt.x - nextPt.x) > tile * 1.8f || abs(pt.y - nextPt.y) > tile * 1.8f
        val segNorm = i.toFloat() / (count - 1).coerceAtLeast(1)

        // Gulp bulge inflating segment when swallowed fruit travels past
        val gulpBoost = snapshot.gulpProgresses.maxOfOrNull { gp ->
            val d = abs(gp - segNorm)
            if (d < 0.18f) (1f - d / 0.18f) * 0.24f else 0f
        } ?: 0f

        val taper = segmentTaper(i, count) + gulpBoost
        val segRadius = tile * 0.41f * taper

        // Connecting filled spine bridge
        if (!jump) {
            val spineColor = if (isFever) Color(0xFFECB43D) else skin.bodyPrimary
            drawLine(
                color = spineColor.copy(alpha = bodyAlpha),
                start = pt,
                end = nextPt,
                strokeWidth = segRadius * 1.92f,
                cap = StrokeCap.Round
            )
        }

        // Segment core fill with subtle belly shading
        val coreColor = if (i % 2 == 0) skin.bodyPrimary else skin.bellyColor
        drawCircle(
            color = coreColor.copy(alpha = bodyAlpha),
            radius = segRadius,
            center = Offset(pt.x + if (i % 2 == 0) glitchOffset else -glitchOffset, pt.y)
        )

        // Procedural scale ornament according to selected SnakeSkin
        if (!jump) {
            val angleDeg = Math.toDegrees(atan2(nextPt.y - pt.y, nextPt.x - pt.x).toDouble()).toFloat()
            rotate(degrees = angleDeg, pivot = pt) {
                drawScaleOrnament(skin, pt, segRadius, i, bodyAlpha, isFever)
            }
        }
    }

    // Active mutation & power-up halos around head
    val head = points[0]
    if (snapshot.magnetTimerSec > 0f) {
        val wave = (t * 2.2f) % 1f
        drawCircle(
            color = Color(0xFFFFB25E).copy(alpha = (1f - wave) * 0.55f),
            radius = tile * (0.7f + wave * 2.4f),
            center = head,
            style = Stroke(width = (tile * 0.06f).coerceAtLeast(1.5f))
        )
    }
    if (isCrusher) {
        val r = tile * (0.62f + 0.08f * sin(t * 14f))
        drawCircle(color = Color(0xFFFFA83E).copy(alpha = 0.38f), radius = r, center = head)
    }
    if (isFever) {
        val r = tile * (0.68f + 0.1f * sin(t * 16f))
        drawCircle(color = Color(0xFFFFD873).copy(alpha = 0.32f), radius = r, center = head)
    }
    if (snapshot.ouroborosTimerSec > 0f) {
        val or = tile * (0.78f + 0.08f * sin(t * 10f))
        drawCircle(color = Color(0xFFECB43D).copy(alpha = 0.22f), radius = or, center = head)
        rotate(degrees = (t * 145f) % 360f, pivot = head) {
            drawArc(
                color = Color(0xFFFFE169).copy(alpha = 0.92f),
                startAngle = 18f,
                sweepAngle = 324f,
                useCenter = false,
                topLeft = Offset(head.x - or, head.y - or),
                size = Size(or * 2f, or * 2f),
                style = Stroke(width = (tile * 0.095f).coerceAtLeast(2.2f), cap = StrokeCap.Round)
            )
            // Golden miniature serpent head node biting its tail
            val nodeX = head.x + or
            val nodeY = head.y
            drawCircle(Color(0xFF1F4D37), radius = tile * 0.14f, center = Offset(nodeX, nodeY))
            drawCircle(Color(0xFFFFE169), radius = tile * 0.10f, center = Offset(nodeX, nodeY))
        }
    }
    if (BuildConfig.DEBUG && skin.isDebugOnly) {
        val ar = tile * (0.82f + 0.05f * sin(t * 9f))
        rotate(degrees = -(t * 60f) % 360f, pivot = head) {
            val hex = Path()
            for (k in 0 until 6) {
                val a = k * (PI / 3.0)
                val px = head.x + cos(a).toFloat() * ar
                val py = head.y + sin(a).toFloat() * ar
                if (k == 0) hex.moveTo(px, py) else hex.lineTo(px, py)
            }
            hex.close()
            drawPath(
                path = hex,
                color = Color(0xFFD93848).copy(alpha = 0.78f),
                style = Stroke(width = (tile * 0.075f).coerceAtLeast(1.8f))
            )
            drawPath(
                path = hex,
                color = Color(0xFFF2C14E).copy(alpha = 0.5f),
                style = Stroke(width = (tile * 0.03f).coerceAtLeast(1f))
            )
        }
    }
    if (snapshot.hasShield) {
        val sr = tile * (0.70f + 0.04f * sin(t * 8f))
        drawCircle(
            color = Color(0xFF6CE3A7).copy(alpha = 0.22f),
            radius = sr,
            center = head
        )
        drawCircle(
            color = Color(0xFFECB43D).copy(alpha = 0.82f),
            radius = sr,
            center = head,
            style = Stroke(width = (tile * 0.08f).coerceAtLeast(2f))
        )
        drawArc(
            color = Color.White.copy(alpha = 0.72f),
            startAngle = (t * 90f) % 360f,
            sweepAngle = 62f,
            useCenter = false,
            topLeft = Offset(head.x - sr, head.y - sr),
            size = Size(sr * 2f, sr * 2f),
            style = Stroke(width = (tile * 0.09f).coerceAtLeast(2f), cap = StrokeCap.Round)
        )
    }

    val invulnBlink = if (snapshot.invulnTimerSec > 0f && ((t * 16f).toInt() % 2 == 0)) 0.45f else 1f

    // Articulated head with eye-tracking, flicking forked tongue & festive Santa hat
    drawSnakeHead(
        head = head,
        snapshot = snapshot,
        tile = tile,
        skin = skin,
        t = t,
        alpha = bodyAlpha * invulnBlink,
        isPhasing = isPhasing,
        festiveMode = festiveMode
    )
}

private fun DrawScope.drawScaleOrnament(
    skin: SnakeSkin,
    center: Offset,
    r: Float,
    index: Int,
    alpha: Float,
    isFever: Boolean
) {
    val ornamentColor = (if (isFever) Color(0xFFFFF1B0) else skin.bodySecondary).copy(alpha = 0.78f * alpha)
    when (skin.pattern) {
        ScalePattern.DIAMOND -> {
            val path = Path().apply {
                moveTo(center.x + r * 0.55f, center.y)
                lineTo(center.x, center.y - r * 0.45f)
                lineTo(center.x - r * 0.55f, center.y)
                lineTo(center.x, center.y + r * 0.45f)
                close()
            }
            drawPath(path, ornamentColor)
        }
        ScalePattern.CHEVRON -> {
            val path = Path().apply {
                moveTo(center.x - r * 0.35f, center.y - r * 0.55f)
                lineTo(center.x + r * 0.38f, center.y)
                lineTo(center.x - r * 0.35f, center.y + r * 0.55f)
            }
            drawPath(path, ornamentColor, style = Stroke(width = (r * 0.32f).coerceAtLeast(1.5f), cap = StrokeCap.Round))
        }
        ScalePattern.HEX -> {
            val path = Path()
            for (k in 0 until 6) {
                val a = k * (PI / 3.0)
                val x = center.x + cos(a).toFloat() * r * 0.52f
                val y = center.y + sin(a).toFloat() * r * 0.52f
                if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, ornamentColor, style = Stroke(width = (r * 0.18f).coerceAtLeast(1.2f)))
        }
        ScalePattern.BANDS -> {
            if (index % 2 == 1) {
                drawRect(
                    color = ornamentColor,
                    topLeft = Offset(center.x - r * 0.25f, center.y - r * 0.85f),
                    size = Size(r * 0.5f, r * 1.7f)
                )
            }
        }
        ScalePattern.RUNIC -> {
            drawCircle(ornamentColor, radius = r * 0.26f, center = center)
            drawCircle(
                ornamentColor.copy(alpha = 0.45f * alpha),
                radius = r * 0.56f,
                center = center,
                style = Stroke(width = (r * 0.14f).coerceAtLeast(1f))
            )
        }
        ScalePattern.MOLTEN -> {
            val path = Path().apply {
                moveTo(center.x - r * 0.5f, center.y - r * 0.45f)
                lineTo(center.x + r * 0.1f, center.y)
                lineTo(center.x + r * 0.55f, center.y - r * 0.35f)
                moveTo(center.x + r * 0.1f, center.y)
                lineTo(center.x - r * 0.25f, center.y + r * 0.5f)
            }
            drawPath(path, ornamentColor, style = Stroke(width = (r * 0.24f).coerceAtLeast(1.4f), cap = StrokeCap.Round))
        }
        ScalePattern.LOTUS -> {
            drawOval(ornamentColor, Offset(center.x - r * 0.55f, center.y - r * 0.24f), Size(r * 1.1f, r * 0.48f))
            drawCircle(Color.White.copy(alpha = 0.55f * alpha), r * 0.18f, center)
        }
        ScalePattern.OUROBOROS -> {
            val ringR = r * 0.54f
            drawArc(
                color = ornamentColor,
                startAngle = 22f,
                sweepAngle = 316f,
                useCenter = false,
                topLeft = Offset(center.x - ringR, center.y - ringR),
                size = Size(ringR * 2f, ringR * 2f),
                style = Stroke(width = (r * 0.20f).coerceAtLeast(1.4f), cap = StrokeCap.Round)
            )
            drawCircle(
                color = Color(0xFFFFE169).copy(alpha = 0.9f * alpha),
                radius = r * 0.18f,
                center = Offset(center.x + ringR * 0.92f, center.y)
            )
        }
        ScalePattern.ADMIN_CROWN -> {
            // Crimson-framed imperial gold crown chevron ornament (DEBUG build only)
            val crown = Path().apply {
                moveTo(center.x - r * 0.45f, center.y + r * 0.35f)
                lineTo(center.x - r * 0.52f, center.y - r * 0.30f)
                lineTo(center.x - r * 0.16f, center.y - r * 0.02f)
                lineTo(center.x, center.y - r * 0.48f)
                lineTo(center.x + r * 0.16f, center.y - r * 0.02f)
                lineTo(center.x + r * 0.52f, center.y - r * 0.30f)
                lineTo(center.x + r * 0.45f, center.y + r * 0.35f)
                close()
            }
            drawPath(crown, ornamentColor)
            drawPath(crown, Color(0xFFD93848).copy(alpha = 0.85f * alpha), style = Stroke(width = (r * 0.11f).coerceAtLeast(1f)))
        }
        ScalePattern.CANDY_STRIPE -> {
            val stripeW = (r * 0.36f).coerceAtLeast(2f)
            drawLine(
                color = Color(0xFFFFF8EE).copy(alpha = 0.86f * alpha),
                start = Offset(center.x - r * 0.28f, center.y - r * 0.72f),
                end = Offset(center.x + r * 0.28f, center.y + r * 0.72f),
                strokeWidth = stripeW,
                cap = StrokeCap.Round
            )
            if (index % 3 == 0) {
                drawCircle(
                    color = Color(0xFFFFD864).copy(alpha = 0.92f * alpha),
                    radius = r * 0.20f,
                    center = center
                )
            }
        }
    }
}

private fun DrawScope.drawSnakeHead(
    head: Offset,
    snapshot: GameSnapshot,
    tile: Float,
    skin: SnakeSkin,
    t: Float,
    alpha: Float,
    isPhasing: Boolean,
    festiveMode: Boolean
) {
    // Smoothly orient head angle from prevDirection -> direction
    val a0 = snapshot.prevDirection.angleRad()
    val a1 = snapshot.direction.angleRad()
    var delta = a1 - a0
    if (delta > PI.toFloat()) delta -= (2.0 * PI).toFloat()
    if (delta < -PI.toFloat()) delta += (2.0 * PI).toFloat()
    val headAngleRad = a0 + delta * min(1f, snapshot.stepProgress * 2.2f)
    val headAngleDeg = Math.toDegrees(headAngleRad.toDouble()).toFloat()

    // Find nearest food for live eye-tracking
    val nearestFood = snapshot.foods.minByOrNull { it.cell.manhattan(snapshot.body.first()) }
    val eyeTargetAngleRad = if (nearestFood != null) {
        val fx = nearestFood.cell.x - snapshot.body.first().x
        val fy = nearestFood.cell.y - snapshot.body.first().y
        atan2(fy.toFloat(), fx.toFloat())
    } else {
        headAngleRad
    }
    var lookOffset = eyeTargetAngleRad - headAngleRad
    while (lookOffset > PI.toFloat()) lookOffset -= (2.0 * PI).toFloat()
    while (lookOffset < -PI.toFloat()) lookOffset += (2.0 * PI).toFloat()
    val clampedLook = lookOffset.coerceIn(-0.8f, 0.8f)

    // Tongue flick frequency increases when close to food
    val distToFood = nearestFood?.cell?.manhattan(snapshot.body.first()) ?: 99
    val flickCycle = (t * (if (distToFood <= 4) 3.4f else 1.5f)) % 1f
    val tongueOut = if (flickCycle < 0.28f) sin(flickCycle / 0.28f * PI.toFloat()) else 0f

    rotate(degrees = headAngleDeg, pivot = head) {
        // Forked darting tongue
        if (tongueOut > 0.08f && !snapshot.isGameOver) {
            val baseLen = tile * (0.42f + tongueOut * 0.42f)
            val wobble = sin(t * 36f) * tile * 0.06f
            val tonguePath = Path().apply {
                moveTo(head.x + tile * 0.34f, head.y)
                lineTo(head.x + baseLen, head.y + wobble)
                moveTo(head.x + baseLen, head.y + wobble)
                lineTo(head.x + baseLen + tile * 0.16f, head.y + wobble - tile * 0.12f)
                moveTo(head.x + baseLen, head.y + wobble)
                lineTo(head.x + baseLen + tile * 0.16f, head.y + wobble + tile * 0.12f)
            }
            drawPath(
                path = tonguePath,
                color = skin.tongueColor.copy(alpha = alpha),
                style = Stroke(width = (tile * 0.065f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
            )
        }

        // Tapered viper/serpent head contour
        val r = tile * 0.50f
        val headOutline = Path().apply {
            moveTo(head.x + r * 1.18f, head.y)
            cubicTo(
                head.x + r * 1.0f, head.y - r * 0.85f,
                head.x - r * 0.25f, head.y - r * 1.05f,
                head.x - r * 0.90f, head.y - r * 0.72f
            )
            lineTo(head.x - r * 0.90f, head.y + r * 0.72f)
            cubicTo(
                head.x - r * 0.25f, head.y + r * 1.05f,
                head.x + r * 1.0f, head.y + r * 0.85f,
                head.x + r * 1.18f, head.y
            )
            close()
        }

        if (isPhasing) {
            withTransform({ translate(left = tile * 0.08f, top = 0f) }) {
                drawPath(headOutline, Color(0xFF56C8DE).copy(alpha = 0.35f))
            }
            withTransform({ translate(left = -tile * 0.08f, top = 0f) }) {
                drawPath(headOutline, Color(0xFFE76045).copy(alpha = 0.30f))
            }
        }

        // Outline & sculpted base
        drawPath(
            path = headOutline,
            color = skin.outlineColor.copy(alpha = alpha),
            style = Stroke(width = (tile * 0.11f).coerceAtLeast(2f), join = StrokeJoin.Round)
        )
        drawPath(
            path = headOutline,
            color = (if (snapshot.feverActive) Color(0xFFECB43D) else skin.bodyPrimary).copy(alpha = alpha)
        )

        // Crown specular highlight ridge
        val crest = Path().apply {
            moveTo(head.x + r * 0.65f, head.y)
            lineTo(head.x - r * 0.1f, head.y - r * 0.30f)
            lineTo(head.x - r * 0.68f, head.y)
            lineTo(head.x - r * 0.1f, head.y + r * 0.30f)
            close()
        }
        drawPath(crest, skin.headHighlight.copy(alpha = 0.45f * alpha))

        // Nostrils
        drawCircle(skin.outlineColor.copy(alpha = alpha), r * 0.09f, Offset(head.x + r * 0.84f, head.y - r * 0.17f))
        drawCircle(skin.outlineColor.copy(alpha = alpha), r * 0.09f, Offset(head.x + r * 0.84f, head.y + r * 0.17f))

        // Eyes with real-time food tracking
        val eyeCenters = listOf(
            Offset(head.x + r * 0.18f, head.y - r * 0.50f),
            Offset(head.x + r * 0.18f, head.y + r * 0.50f)
        )
        val eyeR = r * 0.28f
        eyeCenters.forEach { ec ->
            // Brow socket
            drawCircle(skin.outlineColor.copy(alpha = alpha), eyeR * 1.18f, ec)
            // Iris
            drawCircle(skin.eyeIris.copy(alpha = alpha), eyeR, ec)
            // Tracking vertical slit pupil
            val pupilOffset = Offset(
                x = cos(clampedLook) * eyeR * 0.28f,
                y = sin(clampedLook) * eyeR * 0.28f
            )
            val pupilCenter = ec + pupilOffset
            drawOval(
                color = Color(0xFF0A100D).copy(alpha = alpha),
                topLeft = Offset(pupilCenter.x - eyeR * 0.24f, pupilCenter.y - eyeR * 0.62f),
                size = Size(eyeR * 0.48f, eyeR * 1.24f)
            )
            // Crisp specular glint dot
            drawCircle(
                color = Color.White.copy(alpha = 0.85f * alpha),
                radius = eyeR * 0.24f,
                center = Offset(ec.x + eyeR * 0.28f, ec.y - eyeR * 0.28f)
            )
        }

        // Festive Santa hat sitting snugly on the snake head (always upright relative to head!)
        if (festiveMode) {
            drawSantaHat(
                center = Offset(head.x - r * 0.22f, head.y),
                hatScale = r * 1.15f,
                t = t,
                alpha = alpha,
                headAngleDeg = headAngleDeg
            )
        }
    }
}

private fun DrawScope.drawSantaHat(
    center: Offset,
    hatScale: Float,
    t: Float,
    alpha: Float,
    headAngleDeg: Float
) {
    // Counter-rotate slightly so the hat looks natural from every travel direction
    rotate(degrees = -headAngleDeg * 0.72f, pivot = center) {
        val sway = sin(t * 5.2f) * hatScale * 0.14f
        val brimY = center.y - hatScale * 0.36f
        val brimW = hatScale * 0.82f

        // Crimson curved conical body
        val cone = Path().apply {
            moveTo(center.x - brimW, brimY)
            cubicTo(
                center.x - brimW * 0.55f, brimY - hatScale * 1.05f,
                center.x + hatScale * 0.12f, brimY - hatScale * 1.25f,
                center.x + brimW * 0.88f + sway, brimY - hatScale * 0.44f + sway * 0.4f
            )
            cubicTo(
                center.x + brimW * 0.65f, brimY - hatScale * 0.12f,
                center.x + brimW * 0.80f, brimY - hatScale * 0.05f,
                center.x + brimW, brimY
            )
            close()
        }
        drawPath(cone, Color(0xFF91131B).copy(alpha = alpha), style = Stroke(width = (hatScale * 0.14f).coerceAtLeast(1.4f), join = StrokeJoin.Round))
        drawPath(cone, Color(0xFFD92B38).copy(alpha = alpha))

        // Glossy top highlight ribbon on crimson hat
        val highlight = Path().apply {
            moveTo(center.x - brimW * 0.42f, brimY - hatScale * 0.28f)
            quadraticTo(
                center.x - brimW * 0.05f, brimY - hatScale * 0.82f,
                center.x + brimW * 0.48f + sway * 0.5f, brimY - hatScale * 0.52f
            )
        }
        drawPath(highlight, Color(0xFFFF8F96).copy(alpha = 0.58f * alpha), style = Stroke(width = (hatScale * 0.14f).coerceAtLeast(1.2f), cap = StrokeCap.Round))

        // Fluffy white fur brim
        drawLine(
            color = Color(0xFFDCE6EE).copy(alpha = alpha),
            start = Offset(center.x - brimW * 1.04f, brimY + hatScale * 0.06f),
            end = Offset(center.x + brimW * 1.04f, brimY + hatScale * 0.06f),
            strokeWidth = (hatScale * 0.44f).coerceAtLeast(2.4f),
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFFFFFBF4).copy(alpha = alpha),
            start = Offset(center.x - brimW, brimY),
            end = Offset(center.x + brimW, brimY),
            strokeWidth = (hatScale * 0.36f).coerceAtLeast(2f),
            cap = StrokeCap.Round
        )

        // Bouncy white pom-pom at hat tip
        val pomCenter = Offset(center.x + brimW * 0.96f + sway, brimY - hatScale * 0.36f + sway * 0.4f)
        drawCircle(Color(0xFFDCE6EE).copy(alpha = alpha), radius = hatScale * 0.26f, center = Offset(pomCenter.x, pomCenter.y + hatScale * 0.05f))
        drawCircle(Color(0xFFFFFFFF).copy(alpha = alpha), radius = hatScale * 0.24f, center = pomCenter)
    }
}

private fun segmentTaper(index: Int, count: Int): Float {
    if (count <= 1) return 1f
    val f = index.toFloat() / (count - 1).toFloat()
    return when {
        f < 0.72f -> 0.96f - f * 0.14f
        else -> {
            val tailT = (f - 0.72f) / 0.28f
            (0.86f - tailT * 0.46f).coerceAtLeast(0.36f)
        }
    }
}

private fun DrawScope.drawTrailShape(kind: TrailShape, center: Offset, r: Float, color: Color) {
    when (kind) {
        TrailShape.DROP -> drawCircle(color, r, center)
        TrailShape.DIAMOND -> {
            val p = Path().apply {
                moveTo(center.x, center.y - r * 1.2f)
                lineTo(center.x + r, center.y)
                lineTo(center.x, center.y + r * 1.2f)
                lineTo(center.x - r, center.y)
                close()
            }
            drawPath(p, color)
        }
        TrailShape.SHARD -> {
            drawRect(color, Offset(center.x - r * 0.7f, center.y - r * 0.7f), Size(r * 1.4f, r * 1.4f))
        }
        TrailShape.LEAF -> {
            drawOval(color, Offset(center.x - r * 1.2f, center.y - r * 0.65f), Size(r * 2.4f, r * 1.3f))
        }
        TrailShape.STAR -> {
            val p = Path()
            for (k in 0 until 8) {
                val a = k * (PI / 4.0)
                val rad = if (k % 2 == 0) r * 1.35f else r * 0.52f
                val x = center.x + cos(a).toFloat() * rad
                val y = center.y + sin(a).toFloat() * rad
                if (k == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
            drawPath(p, color)
        }
    }
}

private fun DrawScope.drawParticles(snapshot: GameSnapshot, viewport: ViewportSpec) {
    val tile = viewport.tileSizePx
    snapshot.particles.forEach { p ->
        val pt = viewport.worldToScreen(p.x, p.y)
        val r = p.size * tile
        val color = Color(p.colorArgb).copy(alpha = p.alpha)
        when (p.kind) {
            ParticleKind.RING -> {
                drawCircle(
                    color = color,
                    radius = r * (1.8f - p.alpha * 0.9f),
                    center = Offset(pt.x, pt.y),
                    style = Stroke(width = (tile * 0.08f).coerceAtLeast(1.5f))
                )
            }
            ParticleKind.SHOCKWAVE -> {
                val expand = (1f - p.alpha) * 3.8f + 0.5f
                drawCircle(
                    color = color.copy(alpha = p.alpha * 0.85f),
                    radius = r * expand,
                    center = Offset(pt.x, pt.y),
                    style = Stroke(width = (tile * 0.14f * p.alpha).coerceAtLeast(1.6f))
                )
            }
            ParticleKind.SHARD -> {
                rotate(degrees = p.rotation, pivot = Offset(pt.x, pt.y)) {
                    drawRect(
                        color = color,
                        topLeft = Offset(pt.x - r * 0.7f, pt.y - r * 0.45f),
                        size = Size(r * 1.4f, r * 0.9f)
                    )
                }
            }
            ParticleKind.FIREWORK -> {
                val glowR = (r * 2.1f).coerceAtLeast(1f)
                drawCircle(color = color.copy(alpha = p.alpha * 0.35f), radius = glowR, center = Offset(pt.x, pt.y))
                rotate(degrees = p.rotation, pivot = Offset(pt.x, pt.y)) {
                    drawTrailShape(TrailShape.STAR, Offset(pt.x, pt.y), r * 1.35f, color)
                }
                drawCircle(color = Color.White.copy(alpha = p.alpha * 0.85f), radius = r * 0.45f, center = Offset(pt.x, pt.y))
            }
            else -> {
                drawCircle(color = color, radius = r, center = Offset(pt.x, pt.y))
            }
        }
    }
}

private fun DrawScope.drawFloatingTexts(
    snapshot: GameSnapshot,
    viewport: ViewportSpec,
    paint: android.graphics.Paint
) {
    val tile = viewport.tileSizePx
    snapshot.floatingTexts.forEach { ft ->
        val pt = viewport.worldToScreen(ft.x, ft.y)
        paint.color = android.graphics.Color.argb(
            (ft.alpha * 255f).toInt().coerceIn(0, 255),
            android.graphics.Color.red(ft.colorArgb),
            android.graphics.Color.green(ft.colorArgb),
            android.graphics.Color.blue(ft.colorArgb)
        )
        paint.textSize = (tile * 0.52f * ft.scale).coerceIn(18f, 44f)
        drawContext.canvas.nativeCanvas.drawText(ft.text, pt.x, pt.y, paint)
    }
}

private fun DrawScope.drawGestureIndicator(gesture: GestureVisualState, density: Float) {
    val a = gesture.alpha.coerceIn(0f, 1f)
    val anchor = Offset(gesture.anchorX, gesture.anchorY)
    val ringRadius = 38f * density

    // Faint compass halo around anchor
    drawCircle(
        color = Color(0xFFF4F0E4).copy(alpha = 0.16f * a),
        radius = ringRadius,
        center = anchor,
        style = Stroke(width = 1.6f * density)
    )

    // Hold-Dash circular charge indicator
    if (gesture.isHoldDashing) {
        drawArc(
            color = Color(0xFFECB43D).copy(alpha = 0.85f * a),
            startAngle = -90f,
            sweepAngle = 360f * gesture.dashEnergy,
            useCenter = false,
            topLeft = Offset(anchor.x - ringRadius * 1.18f, anchor.y - ringRadius * 1.18f),
            size = Size(ringRadius * 2.36f, ringRadius * 2.36f),
            style = Stroke(width = 3.2f * density, cap = StrokeCap.Round)
        )
    }

    // Center touch dot
    drawCircle(
        color = Color(0xFF6CE3A7).copy(alpha = 0.45f * a),
        radius = 5f * density,
        center = anchor
    )

    // Directional arc & ghost vector arrow
    val dir = gesture.lastDirection
    if (dir != null) {
        val centerDeg = Math.toDegrees(dir.angleRad().toDouble()).toFloat()
        drawArc(
            color = Color(0xFF6CE3A7).copy(alpha = 0.72f * a),
            startAngle = centerDeg - 38f,
            sweepAngle = 76f,
            useCenter = false,
            topLeft = Offset(anchor.x - ringRadius, anchor.y - ringRadius),
            size = Size(ringRadius * 2f, ringRadius * 2f),
            style = Stroke(width = 3f * density, cap = StrokeCap.Round)
        )

        val tipDist = ringRadius + 16f * density
        val tipX = anchor.x + dir.dx * tipDist
        val tipY = anchor.y + dir.dy * tipDist
        rotate(degrees = centerDeg, pivot = Offset(tipX, tipY)) {
            val arrow = Path().apply {
                moveTo(tipX + 6f * density, tipY)
                lineTo(tipX - 6f * density, tipY - 6f * density)
                lineTo(tipX - 6f * density, tipY + 6f * density)
                close()
            }
            drawPath(arrow, Color(0xFF6CE3A7).copy(alpha = 0.78f * a))
        }
    } else if (gesture.vectorX != 0f || gesture.vectorY != 0f) {
        drawLine(
            color = Color(0xFFF4F0E4).copy(alpha = 0.4f * a),
            start = anchor,
            end = Offset(anchor.x + gesture.vectorX, anchor.y + gesture.vectorY),
            strokeWidth = 2.2f * density,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawLavaVents(snapshot: GameSnapshot, viewport: ViewportSpec, t: Float) {
    val tile = viewport.tileSizePx
    snapshot.lavaVents.forEach { v ->
        val cx = viewport.offsetX + (v.cell.x + 0.5f) * tile
        val cy = viewport.offsetY + (v.cell.y + 0.5f) * tile
        val center = Offset(cx, cy)

        // Basalt caldera base
        drawCircle(Color(0xFF1F110E), radius = tile * 0.44f, center = center)
        when (v.state) {
            HazardState.IDLE -> {
                drawCircle(Color(0xFF5A2516), radius = tile * 0.24f, center = center)
            }
            HazardState.WARN -> {
                val pulse = 0.5f + 0.5f * sin(t * 22f)
                drawCircle(Color(0xFFFF7A33).copy(alpha = 0.25f + pulse * 0.35f), tile * 0.44f, center)
                drawCircle(
                    color = Color(0xFFFFB25E).copy(alpha = 0.9f),
                    radius = tile * (0.28f + v.stateFrac * 0.16f),
                    center = center,
                    style = Stroke(width = (tile * 0.08f).coerceAtLeast(2f))
                )
            }
            HazardState.ACTIVE -> {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFF2B0), Color(0xFFFF7A33), Color(0xFFB3250B)),
                        center = center,
                        radius = (tile * 0.48f).coerceAtLeast(1f)
                    ),
                    radius = tile * (0.46f + 0.05f * sin(t * 18f)),
                    center = center
                )
            }
        }
    }
}

private fun DrawScope.drawSpikeTraps(snapshot: GameSnapshot, viewport: ViewportSpec, t: Float) {
    val tile = viewport.tileSizePx
    snapshot.spikeTraps.forEach { trap ->
        val left = viewport.offsetX + trap.cell.x * tile + tile * 0.08f
        val top = viewport.offsetY + trap.cell.y * tile + tile * 0.08f
        val s = tile * 0.84f
        val cx = left + s * 0.5f
        val cy = top + s * 0.5f

        drawRoundRect(
            color = Color(0xFF282217),
            topLeft = Offset(left, top),
            size = Size(s, s),
            cornerRadius = CornerRadius(tile * 0.14f, tile * 0.14f)
        )
        drawRoundRect(
            color = Color(0xFF6B5A38),
            topLeft = Offset(left, top),
            size = Size(s, s),
            cornerRadius = CornerRadius(tile * 0.14f, tile * 0.14f),
            style = Stroke(width = (tile * 0.05f).coerceAtLeast(1.2f))
        )

        val slots = listOf(
            Offset(cx - s * 0.24f, cy - s * 0.24f),
            Offset(cx + s * 0.24f, cy - s * 0.24f),
            Offset(cx - s * 0.24f, cy + s * 0.24f),
            Offset(cx + s * 0.24f, cy + s * 0.24f)
        )
        when (trap.state) {
            HazardState.IDLE -> {
                slots.forEach { pt -> drawCircle(Color(0xFF14110B), s * 0.11f, pt) }
            }
            HazardState.WARN -> {
                val glow = 0.55f + 0.45f * sin(t * 24f)
                slots.forEach { pt ->
                    drawCircle(Color(0xFFE76045).copy(alpha = glow), s * 0.13f, pt)
                }
            }
            HazardState.ACTIVE -> {
                slots.forEach { pt ->
                    val spike = Path().apply {
                        moveTo(pt.x, pt.y - s * 0.22f)
                        lineTo(pt.x + s * 0.12f, pt.y + s * 0.12f)
                        lineTo(pt.x - s * 0.12f, pt.y + s * 0.12f)
                        close()
                    }
                    drawPath(spike, Color(0xFFF3EFE2))
                    drawPath(spike, Color(0xFFE76045), style = Stroke(width = 1.4f))
                }
            }
        }
    }
}

private fun DrawScope.drawPatrolOrbs(snapshot: GameSnapshot, viewport: ViewportSpec, t: Float) {
    val tile = viewport.tileSizePx
    val smashable = snapshot.crusherTimerSec > 0f || snapshot.feverActive
    snapshot.patrolOrbs.forEach { orb ->
        val pStart = viewport.worldToScreen(orb.start.x + 0.5f, orb.start.y + 0.5f)
        val pEnd = viewport.worldToScreen(orb.end.x + 0.5f, orb.end.y + 0.5f)
        drawLine(
            color = Color(0xFFF4F0E4).copy(alpha = 0.14f),
            start = Offset(pStart.x, pStart.y),
            end = Offset(pEnd.x, pEnd.y),
            strokeWidth = (tile * 0.08f).coerceAtLeast(2f),
            cap = StrokeCap.Round
        )

        val pt = viewport.worldToScreen(orb.worldX + 0.5f, orb.worldY + 0.5f)
        val center = Offset(pt.x, pt.y)
        val coreColor = if (smashable) Color(0xFFFFD873) else Color(0xFFE76045)
        val rimColor = if (smashable) Color(0xFFECB43D) else Color(0xFF421A13)

        rotate(degrees = t * 140f, pivot = center) {
            val spikes = 6
            val p = Path()
            for (k in 0 until spikes * 2) {
                val a = k * (PI / spikes)
                val rad = if (k % 2 == 0) tile * 0.46f else tile * 0.28f
                val x = center.x + cos(a).toFloat() * rad
                val y = center.y + sin(a).toFloat() * rad
                if (k == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
            drawPath(p, rimColor)
            drawPath(p, coreColor, style = Stroke(width = (tile * 0.06f).coerceAtLeast(1.5f)))
        }
        drawCircle(coreColor, radius = tile * 0.19f, center = center)
        drawCircle(Color.White.copy(alpha = 0.85f), radius = tile * 0.07f, center = center)
    }
}

private fun DrawScope.drawMagnetBeams(snapshot: GameSnapshot, viewport: ViewportSpec, t: Float) {
    snapshot.magnetBeams.forEach { b ->
        val a = (b.life / 0.25f).coerceIn(0f, 1f)
        val p1 = viewport.worldToScreen(b.fromX, b.fromY)
        val p2 = viewport.worldToScreen(b.toX, b.toY)
        drawLine(
            color = Color(0xFFFFC166).copy(alpha = a * 0.9f),
            start = Offset(p1.x, p1.y),
            end = Offset(p2.x, p2.y),
            strokeWidth = (viewport.tileSizePx * (0.09f + 0.04f * sin(t * 45f))).coerceAtLeast(2f),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawLanternOverlay(snapshot: GameSnapshot, viewport: ViewportSpec, t: Float) {
    val head = snapshot.body.firstOrNull() ?: return
    val p = snapshot.stepProgress
    val prv = snapshot.prevBody.firstOrNull() ?: head
    val dx = head.x - prv.x; val dy = head.y - prv.y
    val hx = if (abs(dx) > 2) head.x.toFloat() else prv.x + dx * p
    val hy = if (abs(dy) > 2) head.y.toFloat() else prv.y + dy * p
    val sc = viewport.worldToScreen(hx + 0.5f, hy + 0.5f)
    val flicker = 1f + sin(t * 7.2f) * 0.04f
    val radius = (viewport.tileSizePx * 5.8f * flicker).coerceAtLeast(1f)

    drawRect(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to Color.Transparent,
                0.42f to Color(0xFF061012).copy(alpha = 0.16f),
                0.78f to Color(0xFF050D0F).copy(alpha = 0.58f),
                1f to Color(0xFF030809).copy(alpha = 0.80f)
            ),
            center = Offset(sc.x, sc.y),
            radius = radius
        ),
        size = size
    )
}

private fun DrawScope.drawMultiplayerRivals(
    rivals: List<MultiplayerPlayer>,
    viewport: ViewportSpec,
    t: Float,
    paint: android.graphics.Paint,
    festiveMode: Boolean
) {
    val tile = viewport.tileSizePx
    val maxCol = (viewport.gridCols - 1).coerceAtLeast(0).toFloat()
    val maxRow = (viewport.gridRows - 1).coerceAtLeast(0).toFloat()
    val prevSize = paint.textSize
    val prevColor = paint.color

    rivals.forEachIndexed { idx, rival ->
        val cx = rival.headX.toFloat().coerceIn(0f, maxCol) + 0.5f
        val cy = rival.headY.toFloat().coerceIn(0f, maxRow) + 0.5f
        val pt = viewport.worldToScreen(cx, cy)
        val center = Offset(pt.x, pt.y)
        val rivalSkin = SnakeSkin.byId(rival.skinId)
        val baseAlpha = if (rival.alive) 0.78f else 0.25f
        val pulse = 1f + sin(t * 5.2f + idx * 1.4f) * 0.14f

        // Outer translucent pulse ring
        drawCircle(
            color = rivalSkin.bodyPrimary.copy(alpha = 0.26f * baseAlpha),
            radius = tile * 0.58f * pulse,
            center = center
        )
        drawCircle(
            color = rivalSkin.bodySecondary.copy(alpha = 0.85f * baseAlpha),
            radius = tile * 0.36f,
            center = center,
            style = Stroke(width = (tile * 0.08f).coerceAtLeast(1.6f))
        )
        // Core head dot
        drawCircle(
            color = rivalSkin.bodyPrimary.copy(alpha = 0.90f * baseAlpha),
            radius = tile * 0.24f,
            center = center
        )
        // Miniature festive Santa hat on every rival snake!
        if (festiveMode && rival.alive) {
            drawSantaHat(
                center = Offset(center.x, center.y - tile * 0.12f),
                hatScale = tile * 0.44f,
                t = t + idx * 1.3f,
                alpha = baseAlpha,
                headAngleDeg = 0f
            )
        }

        // Compact rival name + score tag floating above marker
        val shortName = rival.displayName.trim().ifBlank { "Игрок" }.take(8)
        val label = if (rival.alive) "$shortName · ${rival.score}" else "$shortName ✕"
        paint.textSize = (tile * 0.36f).coerceIn(14f, 28f)
        paint.color = android.graphics.Color.argb(
            (baseAlpha * 255f).toInt().coerceIn(40, 255),
            244,
            240,
            228
        )
        val textOffsetY = if (festiveMode && rival.alive) tile * 0.86f else tile * 0.52f
        drawContext.canvas.nativeCanvas.drawText(label, center.x, center.y - textOffsetY, paint)
    }

    paint.textSize = prevSize
    paint.color = prevColor
}

private fun DrawScope.drawFestiveGarland(viewport: ViewportSpec, t: Float) {
    val r = viewport.playfieldRect
    val b = viewport.borderThicknessPx.coerceAtLeast(4f)
    val left = r.left - b * 0.52f
    val right = r.right + b * 0.52f
    val top = r.top - b * 0.52f
    val bottom = r.bottom + b * 0.52f
    val bulbColors = listOf(
        Color(0xFFFF4D5A), // Ruby
        Color(0xFFFFD864), // Warm gold
        Color(0xFF4CE09B), // Emerald
        Color(0xFF6DD4EE), // Frost cyan
        Color(0xFFFF9B54)  // Amber
    )
    val wireColor = Color(0xFF1A2D24).copy(alpha = 0.85f)
    val stepPx = (viewport.tileSizePx * 1.15f).coerceAtLeast(24f)

    // Delicate snow trim pillow along the top frame edge
    drawLine(
        color = Color(0xFFF2F9FF).copy(alpha = 0.85f),
        start = Offset(r.left, top - b * 0.14f),
        end = Offset(r.right, top - b * 0.14f),
        strokeWidth = (b * 0.34f).coerceAtLeast(2.2f),
        cap = StrokeCap.Round
    )

    val points = mutableListOf<Offset>()
    var x = left + stepPx * 0.4f
    while (x < right - stepPx * 0.25f) {
        points.add(Offset(x, top))
        x += stepPx
    }
    var y = top + stepPx * 0.7f
    while (y < bottom - stepPx * 0.4f) {
        points.add(Offset(right, y))
        y += stepPx * 1.25f
    }
    x = right - stepPx * 0.4f
    while (x > left + stepPx * 0.25f) {
        points.add(Offset(x, bottom))
        x -= stepPx
    }
    y = bottom - stepPx * 0.7f
    while (y > top + stepPx * 0.4f) {
        points.add(Offset(left, y))
        y -= stepPx * 1.25f
    }

    drawLine(wireColor, Offset(left, top), Offset(right, top), strokeWidth = 1.6f * viewport.density)
    drawLine(wireColor, Offset(left, bottom), Offset(right, bottom), strokeWidth = 1.6f * viewport.density)
    drawLine(wireColor, Offset(left, top), Offset(left, bottom), strokeWidth = 1.6f * viewport.density)
    drawLine(wireColor, Offset(right, top), Offset(right, bottom), strokeWidth = 1.6f * viewport.density)

    val baseR = (b * 0.26f).coerceIn(2.6f, 6.2f)
    points.forEachIndexed { idx, pt ->
        val c = bulbColors[idx % bulbColors.size]
        val twinkle = 0.55f + 0.45f * sin(t * 4.4f + idx * 1.15f)
        drawCircle(
            color = c.copy(alpha = 0.28f * twinkle),
            radius = baseR * 2.15f,
            center = pt
        )
        drawCircle(
            color = c.copy(alpha = 0.78f + 0.22f * twinkle),
            radius = baseR * (0.92f + 0.14f * twinkle),
            center = pt
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.85f * twinkle),
            radius = baseR * 0.34f,
            center = Offset(pt.x - baseR * 0.2f, pt.y - baseR * 0.2f)
        )
    }
}

private fun DrawScope.drawSnowfall(
    flakes: List<AmbientMote>,
    viewport: ViewportSpec,
    t: Float
) {
    flakes.forEach { f ->
        val sway = sin(t * 0.9f + f.phase) * 0.032f + sin(t * 1.9f + f.phase * 2.1f) * 0.01f
        val x = (((f.nx + sway) % 1f) + 1f) % 1f * size.width
        val y = ((f.ny + t * f.speed) % 1f) * size.height
        val inside = viewport.playfieldRect.contains(x, y)
        val alpha = if (inside) 0.24f else 0.72f
        val r = f.radius * viewport.density * 0.62f
        drawCircle(
            color = Color(0xFFF2F9FF).copy(alpha = alpha * (0.65f + 0.35f * sin(t * 2.5f + f.phase))),
            radius = r,
            center = Offset(x, y)
        )
        if (f.radius > 3.8f) {
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.9f),
                radius = r * 0.45f,
                center = Offset(x, y)
            )
        }
    }
}
