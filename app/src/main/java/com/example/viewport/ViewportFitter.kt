package com.example.viewport

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Self-contained, game-agnostic viewport scaling and safe-area fitting module.
 * Reusable across any grid- or world-based Compose/Canvas game.
 */
enum class FitMode(val labelRu: String, val descRu: String) {
    SAFE_PLAYFIELD(
        labelRu = "Сейф-зона",
        descRu = "Поле внутри вырезов и жестов, фон тянется на весь экран"
    ),
    FIT_CENTER(
        labelRu = "По центру",
        descRu = "Весь лабиринт целиком с симметричными полями"
    ),
    FILL_BLEED(
        labelRu = "Полный экран",
        descRu = "Максимальный размер поля и заливка биома без рамок"
    )
}

/**
 * Safe insets in physical pixels, combining system bars, DisplayCutout,
 * and optional rounded-corner hardware margins.
 */
data class InsetsPx(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 0f,
    val bottom: Float = 0f,
    val cornerRadiusPx: Float = 0f
) {
    /** Extra horizontal/vertical inset induced by rounded phone corners. */
    val cornerSafeInsetPx: Float
        get() = if (cornerRadiusPx > 0f) cornerRadiusPx * 0.28f else 0f

    val effectiveLeft: Float get() = max(left, cornerSafeInsetPx)
    val effectiveRight: Float get() = max(right, cornerSafeInsetPx)
    val effectiveTop: Float get() = max(top, cornerSafeInsetPx * 0.6f)
    val effectiveBottom: Float get() = max(bottom, cornerSafeInsetPx * 0.8f)

    companion object {
        val Zero = InsetsPx()
    }
}

/** Immutable floating-point rectangle in pixel space. */
data class FloatRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val centerX: Float get() = left + width * 0.5f
    val centerY: Float get() = top + height * 0.5f

    fun contains(x: Float, y: Float): Boolean =
        x >= left && x <= right && y >= top && y <= bottom
}

data class GridCoord(val col: Int, val row: Int)
data class WorldPoint(val x: Float, val y: Float)
data class ScreenPoint(val x: Float, val y: Float)

/**
 * Quantized cache key for rebuilding procedural/scaled ImageBitmap sprites
 * only when physical tile size, DPI bucket, or visual theme changes.
 */
data class AssetCacheKey(
    val tileSizePx: Int,
    val densityBucket: Int,
    val themeId: String,
    val skinId: String
)

/**
 * Output specification produced by [ViewportFitter.compute].
 */
data class ViewportSpec(
    val screenWidthPx: Float,
    val screenHeightPx: Float,
    val density: Float,
    val gridCols: Int,
    val gridRows: Int,
    val tileSizePx: Float,
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
    val playfieldRect: FloatRect,
    val safeRect: FloatRect,
    val bleedRect: FloatRect,
    val borderThicknessPx: Float,
    val fitMode: FitMode
) {
    val logicalWidth: Float get() = gridCols.toFloat()
    val logicalHeight: Float get() = gridRows.toFloat()
    val aspectRatio: Float
        get() = if (screenHeightPx > 0f) screenWidthPx / screenHeightPx else 1f

    /** Convert physical screen coordinates into normalized world coordinates (in tile units). */
    fun screenToWorld(screenX: Float, screenY: Float): WorldPoint {
        val safeTile = if (tileSizePx > 0f) tileSizePx else 1f
        return WorldPoint(
            x = (screenX - offsetX) / safeTile,
            y = (screenY - offsetY) / safeTile
        )
    }

    /** Convert physical screen coordinates into a discrete grid cell, or null if outside playfield. */
    fun screenToGrid(screenX: Float, screenY: Float): GridCoord? {
        if (!playfieldRect.contains(screenX, screenY)) return null
        val world = screenToWorld(screenX, screenY)
        val col = floor(world.x).toInt()
        val row = floor(world.y).toInt()
        return if (col in 0 until gridCols && row in 0 until gridRows) {
            GridCoord(col, row)
        } else {
            null
        }
    }

    /** Convert world coordinates (in tile units) back into screen pixels. */
    fun worldToScreen(worldX: Float, worldY: Float): ScreenPoint = ScreenPoint(
        x = offsetX + worldX * tileSizePx,
        y = offsetY + worldY * tileSizePx
    )

    /** Top-left screen pixel coordinate for a given grid cell. */
    fun cellToScreen(col: Int, row: Int): ScreenPoint =
        worldToScreen(col.toFloat(), row.toFloat())

    /** Center screen pixel coordinate for a given grid cell. */
    fun cellCenterToScreen(col: Int, row: Int): ScreenPoint =
        worldToScreen(col + 0.5f, row + 0.5f)

    /** Compute quantized cache key so sprites are sharp at actual DPI without per-frame churn. */
    fun assetCacheKey(themeId: String, skinId: String): AssetCacheKey {
        val safeTile = max(8, tileSizePx.roundToInt())
        val bucket = (density * 100f).roundToInt()
        return AssetCacheKey(
            tileSizePx = safeTile,
            densityBucket = bucket,
            themeId = themeId,
            skinId = skinId
        )
    }

    fun needsAssetRebuild(currentKey: AssetCacheKey?, themeId: String, skinId: String): Boolean {
        return currentKey != assetCacheKey(themeId, skinId)
    }
}

/**
 * Pure Kotlin viewport fitter independent of Compose or Android runtime classes,
 * making it deterministic, fast, and trivially unit-testable on any JVM.
 */
object ViewportFitter {

    /**
     * Compute optimal [ViewportSpec] for arbitrary phone ratios (16:9, 19.5:9, 21:9, foldables),
     * DisplayCutout insets, rounded hardware corners, and reserved HUD space.
     *
     * @param screenWidthPx Full viewport width in physical pixels.
     * @param screenHeightPx Full viewport height in physical pixels.
     * @param density Logical display density (`LocalDensity.current.density`).
     * @param gridCols Number of horizontal logical grid cells.
     * @param gridRows Number of vertical logical grid cells.
     * @param insets System bars, cutout, and rounded-corner insets in pixels.
     * @param fitMode Desired fitting strategy.
     * @param topHudReserveDp Vertical space reserved above the board for HUD elements.
     * @param bottomReserveDp Vertical space reserved below the board (e.g., gesture hint/margin).
     * @param outerMarginDp Additional breathing margin around the board frame.
     * @param snapToWholePixels Snap tile size to integer pixels to prevent sub-pixel shimmer.
     */
    fun compute(
        screenWidthPx: Float,
        screenHeightPx: Float,
        density: Float,
        gridCols: Int,
        gridRows: Int,
        insets: InsetsPx = InsetsPx.Zero,
        fitMode: FitMode = FitMode.SAFE_PLAYFIELD,
        topHudReserveDp: Float = 76f,
        bottomReserveDp: Float = 24f,
        outerMarginDp: Float = 12f,
        snapToWholePixels: Boolean = true
    ): ViewportSpec {
        val safeW = max(1f, screenWidthPx)
        val safeH = max(1f, screenHeightPx)
        val safeDensity = if (density > 0f) density else 1f
        val cols = max(1, gridCols)
        val rows = max(1, gridRows)

        val bleedRect = FloatRect(0f, 0f, safeW, safeH)
        val topHudPx = topHudReserveDp * safeDensity
        val bottomReservePx = bottomReserveDp * safeDensity
        val outerMarginPx = outerMarginDp * safeDensity

        val safeRect = FloatRect(
            left = insets.effectiveLeft.coerceIn(0f, safeW * 0.45f),
            top = insets.effectiveTop.coerceIn(0f, safeH * 0.45f),
            right = (safeW - insets.effectiveRight).coerceIn(safeW * 0.55f, safeW),
            bottom = (safeH - insets.effectiveBottom).coerceIn(safeH * 0.55f, safeH)
        )

        val targetRect = when (fitMode) {
            FitMode.SAFE_PLAYFIELD -> FloatRect(
                left = safeRect.left + outerMarginPx,
                top = safeRect.top + topHudPx,
                right = safeRect.right - outerMarginPx,
                bottom = safeRect.bottom - bottomReservePx
            )
            FitMode.FIT_CENTER -> {
                val padX = max(insets.effectiveLeft, insets.effectiveRight) + outerMarginPx * 1.5f
                val padTop = max(insets.effectiveTop + topHudPx, outerMarginPx * 2f)
                val padBottom = max(insets.effectiveBottom + bottomReservePx, outerMarginPx * 2f)
                FloatRect(
                    left = padX,
                    top = padTop,
                    right = safeW - padX,
                    bottom = safeH - padBottom
                )
            }
            FitMode.FILL_BLEED -> {
                val slimPad = outerMarginPx * 0.35f
                FloatRect(
                    left = max(insets.left * 0.5f, slimPad),
                    top = max(insets.top + topHudPx * 0.72f, slimPad),
                    right = safeW - max(insets.right * 0.5f, slimPad),
                    bottom = safeH - max(insets.bottom * 0.5f, slimPad)
                )
            }
        }

        val availW = max(cols.toFloat(), targetRect.width)
        val availH = max(rows.toFloat(), targetRect.height)

        val rawTileW = availW / cols.toFloat()
        val rawTileH = availH / rows.toFloat()
        val rawTile = min(rawTileW, rawTileH)

        // Reserve subtle border frame inside the target box for stone carving bevel
        val frameFactor = when (fitMode) {
            FitMode.FILL_BLEED -> 0.30f
            FitMode.FIT_CENTER -> 0.65f
            FitMode.SAFE_PLAYFIELD -> 0.55f
        }
        val effectiveCols = cols + frameFactor * 2f
        val effectiveRows = rows + frameFactor * 2f
        val framedTile = min(availW / effectiveCols, availH / effectiveRows)

        val chosenTile = min(rawTile, framedTile).let { candidate ->
            if (snapToWholePixels && candidate >= 4f) floor(candidate) else max(1f, candidate)
        }

        val boardW = chosenTile * cols
        val boardH = chosenTile * rows

        val offsetX = (targetRect.left + (targetRect.width - boardW) * 0.5f)
            .let { if (snapToWholePixels) it.roundToInt().toFloat() else it }
        val offsetY = (targetRect.top + (targetRect.height - boardH) * 0.5f)
            .let { if (snapToWholePixels) it.roundToInt().toFloat() else it }

        val playfieldRect = FloatRect(
            left = offsetX,
            top = offsetY,
            right = offsetX + boardW,
            bottom = offsetY + boardH
        )

        return ViewportSpec(
            screenWidthPx = safeW,
            screenHeightPx = safeH,
            density = safeDensity,
            gridCols = cols,
            gridRows = rows,
            tileSizePx = chosenTile,
            scale = chosenTile / (16f * safeDensity),
            offsetX = offsetX,
            offsetY = offsetY,
            playfieldRect = playfieldRect,
            safeRect = safeRect,
            bleedRect = bleedRect,
            borderThicknessPx = chosenTile * frameFactor,
            fitMode = fitMode
        )
    }

    /**
     * Suggest an ideal logical grid dimension for a portrait phone so tiles feel lush
     * across 16:9, 19.5:9, 21:9, and foldable displays while keeping gameplay fair.
     */
    fun recommendGridSize(
        screenWidthPx: Float,
        screenHeightPx: Float,
        baseCols: Int = 16
    ): Pair<Int, Int> {
        val ratio = if (screenWidthPx > 0f) screenHeightPx / screenWidthPx else 1.78f
        val rows = when {
            ratio < 1.35f -> 18 // Square-ish foldable inner screen
            ratio < 1.7f -> 20  // Classic 16:9 / compact phone
            ratio < 2.05f -> 24 // Modern 19.5:9 phone
            else -> 26          // Tall 21:9 / 20.5:9 cinema phone
        }
        return baseCols to rows
    }
}
