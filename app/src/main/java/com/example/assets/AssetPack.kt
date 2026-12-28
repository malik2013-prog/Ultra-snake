package com.example.assets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import com.example.viewport.AssetCacheKey
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * Resolution-aware procedural & resource-backed asset registry.
 *
 * Every tile/wall/food/portal sprite is cached at the exact pixel `tileSizePx`
 * provided by [com.example.viewport.ViewportFitter], ensuring crisp art with
 * zero per-frame bitmap allocations.
 *
 * To swap any procedural sprite with a real PNG/WebP/SVG(VectorDrawable) asset
 * from `res/drawable/`, simply pass `AssetSource.DrawableResource(R.drawable.xxx)`
 * into [overrides].
 */
class AssetPack(
    private val context: Context? = null,
    private val overrides: Map<AssetKey, AssetSource> = emptyMap()
) {
    private var activeKey: AssetCacheKey? = null
    private val cache = mutableMapOf<AssetKey, ImageBitmap>()

    val currentCacheKey: AssetCacheKey? get() = activeKey

    fun ensureBuilt(key: AssetCacheKey, biome: BiomeId) {
        if (activeKey == key && cache.isNotEmpty()) return
        cache.clear()
        val s = max(16, key.tileSizePx)
        AssetKey.entries.forEach { assetKey ->
            val override = overrides[assetKey]
            val bmp = if (override is AssetSource.DrawableResource && context != null) {
                loadAndScaleDrawable(context, override.resId, s)
            } else {
                renderProcedural(assetKey, s, biome)
            }
            cache[assetKey] = bmp.asImageBitmap()
        }
        activeKey = key
    }

    operator fun get(key: AssetKey): ImageBitmap? = cache[key]

    fun clear() {
        cache.clear()
        activeKey = null
    }

    private fun loadAndScaleDrawable(ctx: Context, resId: Int, sizePx: Int): Bitmap {
        val raw = BitmapFactory.decodeResource(ctx.resources, resId)
        if (raw != null) {
            val scaled = Bitmap.createScaledBitmap(raw, sizePx, sizePx, true)
            if (scaled != raw) raw.recycle()
            return scaled
        }
        val drawable = ContextCompat.getDrawable(ctx, resId)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        if (drawable != null) {
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(canvas)
        }
        return bmp
    }

    private fun renderProcedural(key: AssetKey, s: Int, biome: BiomeId): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        when (key) {
            AssetKey.TILE_EVEN -> drawGroundTile(c, s.toFloat(), biome, isEven = true)
            AssetKey.TILE_ODD -> drawGroundTile(c, s.toFloat(), biome, isEven = false)
            AssetKey.WALL_SOLID -> drawSolidWall(c, s.toFloat(), biome)
            AssetKey.WALL_CRACKED -> drawCrackedWall(c, s.toFloat(), biome)
            AssetKey.ICE_TILE -> drawIceTile(c, s.toFloat(), biome)
            AssetKey.FOOD_APPLE -> drawNormalFood(c, s.toFloat())
            AssetKey.FOOD_GOLD -> drawGoldFood(c, s.toFloat())
            AssetKey.FOOD_CRUSHER -> drawCrusherFood(c, s.toFloat())
            AssetKey.FOOD_PHASE -> drawPhaseFood(c, s.toFloat())
            AssetKey.FOOD_ROT -> drawRotFood(c, s.toFloat())
            AssetKey.FOOD_MAGNET -> drawMagnetFood(c, s.toFloat())
            AssetKey.FOOD_FREEZE -> drawFreezeFood(c, s.toFloat())
            AssetKey.FOOD_SHIELD -> drawShieldFood(c, s.toFloat())
            AssetKey.FOOD_FRENZY -> drawFrenzyFood(c, s.toFloat())
            AssetKey.FOOD_GIFT -> drawGiftFood(c, s.toFloat())
            AssetKey.PORTAL_RING_A -> drawPortalRing(c, s.toFloat(), isA = true)
            AssetKey.PORTAL_RING_B -> drawPortalRing(c, s.toFloat(), isA = false)
        }
        return bmp
    }

    private fun drawGroundTile(c: Canvas, s: Float, biome: BiomeId, isEven: Boolean) {
        val base = if (isEven) biome.tileEven.toArgb() else biome.tileOdd.toArgb()
        val vein = biome.tileVein.toArgb()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        p.color = base
        c.drawRect(0f, 0f, s, s, p)

        // Subtle stone inner bevel
        p.shader = LinearGradient(
            0f, 0f, s, s,
            adjustAlpha(android.graphics.Color.WHITE, if (isEven) 0.055f else 0.035f),
            adjustAlpha(android.graphics.Color.BLACK, 0.14f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(1f, 1f, s - 1f, s - 1f, p)
        p.shader = null

        // Deterministic micro-grain / stone veins
        val rng = Random(if (isEven) biome.ordinal * 91 + 7 else biome.ordinal * 91 + 31)
        p.color = adjustAlpha(vein, 0.42f)
        p.strokeWidth = max(1f, s * 0.028f)
        p.style = Paint.Style.STROKE
        if (isEven) {
            val path = Path().apply {
                moveTo(s * 0.14f, s * 0.78f)
                quadTo(s * 0.45f, s * 0.62f, s * 0.84f, s * 0.24f)
            }
            c.drawPath(path, p)
        } else {
            val path = Path().apply {
                moveTo(s * 0.18f, s * 0.28f)
                quadTo(s * 0.56f, s * 0.42f, s * 0.82f, s * 0.76f)
            }
            c.drawPath(path, p)
        }

        // Tiny carved stone corner speckles / moss dots
        p.style = Paint.Style.FILL
        repeat(4) {
            val px = rng.nextFloat() * s * 0.76f + s * 0.12f
            val py = rng.nextFloat() * s * 0.76f + s * 0.12f
            val r = s * (0.018f + rng.nextFloat() * 0.022f)
            p.color = adjustAlpha(
                if (it % 2 == 0) biome.accentMote.toArgb() else vein,
                if (it % 2 == 0) 0.12f else 0.35f
            )
            c.drawCircle(px, py, r, p)
        }

        // Crisp hairline grout border
        p.style = Paint.Style.STROKE
        p.strokeWidth = max(0.8f, s * 0.02f)
        p.color = adjustAlpha(android.graphics.Color.BLACK, 0.22f)
        c.drawRect(0.5f, 0.5f, s - 0.5f, s - 0.5f, p)
    }

    private fun drawSolidWall(c: Canvas, s: Float, biome: BiomeId) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val pad = s * 0.04f
        val rad = s * 0.16f
        val rect = RectF(pad, pad, s - pad, s - pad)

        // Drop shadow base
        p.color = biome.wallShadow.toArgb()
        c.drawRoundRect(RectF(pad, pad + s * 0.06f, s - pad, s - pad * 0.3f), rad, rad, p)

        // Carved stone slab gradient
        p.shader = LinearGradient(
            0f, 0f, s, s,
            biome.wallHighlight.toArgb(),
            biome.wallBase.toArgb(),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(rect, rad, rad, p)
        p.shader = null

        // Inset top face
        val inner = RectF(s * 0.14f, s * 0.12f, s * 0.86f, s * 0.78f)
        p.color = biome.wallBase.toArgb()
        c.drawRoundRect(inner, s * 0.1f, s * 0.1f, p)

        // Carved diamond relief emblem
        val cx = s * 0.5f
        val cy = s * 0.45f
        val dr = s * 0.17f
        val diamond = Path().apply {
            moveTo(cx, cy - dr)
            lineTo(cx + dr, cy)
            lineTo(cx, cy + dr)
            lineTo(cx - dr, cy)
            close()
        }
        p.color = adjustAlpha(biome.wallHighlight.toArgb(), 0.45f)
        c.drawPath(diamond, p)

        p.style = Paint.Style.STROKE
        p.strokeWidth = max(1f, s * 0.035f)
        p.color = adjustAlpha(biome.wallShadow.toArgb(), 0.65f)
        c.drawPath(diamond, p)

        // Top specular rim
        p.strokeWidth = max(1f, s * 0.04f)
        p.color = adjustAlpha(android.graphics.Color.WHITE, 0.25f)
        c.drawLine(s * 0.18f, s * 0.09f, s * 0.82f, s * 0.09f, p)

        // Fluffy snow cap on WINTER_EVE walls
        if (biome == BiomeId.WINTER_EVE) {
            p.style = Paint.Style.FILL
            p.color = 0xFFF2F9FF.toInt()
            val snow = Path().apply {
                moveTo(pad, pad + s * 0.20f)
                quadTo(s * 0.28f, pad + s * 0.30f, s * 0.5f, pad + s * 0.21f)
                quadTo(s * 0.72f, pad + s * 0.31f, s - pad, pad + s * 0.19f)
                lineTo(s - pad, pad + s * 0.06f)
                quadTo(s * 0.5f, pad - s * 0.02f, pad, pad + s * 0.06f)
                close()
            }
            c.drawPath(snow, p)
        }
    }

    private fun drawCrackedWall(c: Canvas, s: Float, biome: BiomeId) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val pad = s * 0.05f
        val rad = s * 0.15f
        val rect = RectF(pad, pad, s - pad, s - pad)

        // Warm clay / sandstone block body
        p.shader = LinearGradient(
            0f, 0f, 0f, s,
            blendColor(biome.crackedBase.toArgb(), android.graphics.Color.WHITE, 0.18f),
            blendColor(biome.crackedBase.toArgb(), android.graphics.Color.BLACK, 0.22f),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(rect, rad, rad, p)
        p.shader = null

        // Mortar fracture lines
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeJoin = Paint.Join.ROUND
        p.strokeWidth = max(1.4f, s * 0.055f)
        p.color = biome.crackedSeam.toArgb()

        val cracks = Path().apply {
            moveTo(s * 0.22f, s * 0.08f)
            lineTo(s * 0.42f, s * 0.34f)
            lineTo(s * 0.35f, s * 0.54f)
            lineTo(s * 0.62f, s * 0.72f)
            lineTo(s * 0.78f, s * 0.92f)
            moveTo(s * 0.42f, s * 0.34f)
            lineTo(s * 0.72f, s * 0.28f)
            moveTo(s * 0.35f, s * 0.54f)
            lineTo(s * 0.12f, s * 0.66f)
        }
        c.drawPath(cracks, p)

        // Subtle amber glint hinting it's breakable with Crusher
        p.strokeWidth = max(0.8f, s * 0.024f)
        p.color = adjustAlpha(0xFFFFD873.toInt(), 0.55f)
        c.drawLine(s * 0.44f, s * 0.35f, s * 0.71f, s * 0.29f, p)

        // Border stroke
        p.color = adjustAlpha(biome.crackedSeam.toArgb(), 0.7f)
        p.strokeWidth = max(1f, s * 0.035f)
        c.drawRoundRect(rect, rad, rad, p)
    }

    private fun drawIceTile(c: Canvas, s: Float, biome: BiomeId) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val iceArgb = biome.iceBase.toArgb()

        p.shader = LinearGradient(
            0f, 0f, s, s,
            blendColor(iceArgb, android.graphics.Color.WHITE, 0.32f),
            adjustAlpha(iceArgb, 0.68f),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(RectF(1f, 1f, s - 1f, s - 1f), s * 0.12f, s * 0.12f, p)
        p.shader = null

        // Diagonal glossy frost sheen bands
        p.color = adjustAlpha(android.graphics.Color.WHITE, 0.28f)
        val sheen = Path().apply {
            moveTo(s * 0.08f, s * 0.55f)
            lineTo(s * 0.55f, s * 0.08f)
            lineTo(s * 0.72f, s * 0.08f)
            lineTo(s * 0.08f, s * 0.72f)
            close()
        }
        c.drawPath(sheen, p)

        val sheen2 = Path().apply {
            moveTo(s * 0.35f, s * 0.92f)
            lineTo(s * 0.92f, s * 0.35f)
            lineTo(s * 0.92f, s * 0.46f)
            lineTo(s * 0.46f, s * 0.92f)
            close()
        }
        c.drawPath(sheen2, p)

        // Subtle rim
        p.style = Paint.Style.STROKE
        p.strokeWidth = max(1f, s * 0.03f)
        p.color = adjustAlpha(0xFFD8F7FF.toInt(), 0.5f)
        c.drawRoundRect(RectF(2f, 2f, s - 2f, s - 2f), s * 0.12f, s * 0.12f, p)
    }

    private fun drawNormalFood(c: Canvas, s: Float) {
        val cx = s * 0.5f
        val cy = s * 0.55f
        val r = s * 0.34f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Soft warm contact shadow
        p.color = adjustAlpha(android.graphics.Color.BLACK, 0.36f)
        c.drawOval(RectF(cx - r * 0.85f, s * 0.78f, cx + r * 0.85f, s * 0.94f), p)

        // Lush ruby fig / botanical apple silhouette
        p.shader = RadialGradient(
            cx - r * 0.32f, cy - r * 0.35f, r * 1.35f,
            intArrayOf(0xFFFF8C6E.toInt(), 0xFFE54D38.toInt(), 0xFF8F1F18.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, r, p)
        p.shader = null

        // Gloss highlight crescent
        p.color = adjustAlpha(0xFFFFE6D6.toInt(), 0.72f)
        c.drawOval(RectF(cx - r * 0.58f, cy - r * 0.56f, cx - r * 0.08f, cy - r * 0.18f), p)

        // Tiny amber seed flecks
        p.color = adjustAlpha(0xFFFFD873.toInt(), 0.65f)
        c.drawCircle(cx + r * 0.25f, cy + r * 0.18f, max(1f, s * 0.025f), p)
        c.drawCircle(cx + r * 0.05f, cy + r * 0.36f, max(1f, s * 0.022f), p)

        // Woody stem
        p.style = Paint.Style.STROKE
        p.strokeWidth = max(1.5f, s * 0.065f)
        p.strokeCap = Paint.Cap.ROUND
        p.color = 0xFF6B4226.toInt()
        val stem = Path().apply {
            moveTo(cx, cy - r * 0.86f)
            quadTo(cx + s * 0.05f, s * 0.14f, cx + s * 0.12f, s * 0.1f)
        }
        c.drawPath(stem, p)

        // Emerald leaf
        p.style = Paint.Style.FILL
        p.color = 0xFF42C97D.toInt()
        val leaf = Path().apply {
            moveTo(cx + s * 0.02f, s * 0.23f)
            quadTo(cx + s * 0.24f, s * 0.06f, cx + s * 0.32f, s * 0.24f)
            quadTo(cx + s * 0.16f, s * 0.31f, cx + s * 0.02f, s * 0.23f)
            close()
        }
        c.drawPath(leaf, p)
    }

    private fun drawGoldFood(c: Canvas, s: Float) {
        val cx = s * 0.5f
        val cy = s * 0.5f
        val r = s * 0.36f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Ambient golden aura
        p.shader = RadialGradient(
            cx, cy, s * 0.49f,
            intArrayOf(adjustAlpha(0xFFFFD864.toInt(), 0.52f), adjustAlpha(0xFFFFB21F.toInt(), 0f)),
            null,
            Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, s * 0.49f, p)
        p.shader = null

        // Faceted golden star-relic fruit
        val oct = Path()
        val pts = 8
        for (i in 0 until pts) {
            val angle = i * (2.0 * PI / pts) - PI / 2.0
            val rad = if (i % 2 == 0) r * 1.05f else r * 0.78f
            val x = cx + cos(angle).toFloat() * rad
            val y = cy + sin(angle).toFloat() * rad
            if (i == 0) oct.moveTo(x, y) else oct.lineTo(x, y)
        }
        oct.close()

        p.shader = LinearGradient(
            cx - r, cy - r, cx + r, cy + r,
            intArrayOf(0xFFFFF3B0.toInt(), 0xFFECB43D.toInt(), 0xFF9F6E13.toInt()),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawPath(oct, p)
        p.shader = null

        // Inner diamond facet
        val inner = Path().apply {
            moveTo(cx, cy - r * 0.48f)
            lineTo(cx + r * 0.42f, cy)
            lineTo(cx, cy + r * 0.48f)
            lineTo(cx - r * 0.42f, cy)
            close()
        }
        p.color = adjustAlpha(0xFFFFF8DC.toInt(), 0.7f)
        c.drawPath(inner, p)

        // Rim outline
        p.style = Paint.Style.STROKE
        p.strokeWidth = max(1.2f, s * 0.04f)
        p.color = 0xFF6B4707.toInt()
        c.drawPath(oct, p)
    }

    private fun drawCrusherFood(c: Canvas, s: Float) {
        val cx = s * 0.5f
        val cy = s * 0.5f
        val r = s * 0.36f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Forged iron-amber hexagonal nut
        val hex = Path()
        for (i in 0 until 6) {
            val angle = i * (PI / 3.0) - PI / 6.0
            val x = cx + cos(angle).toFloat() * r
            val y = cy + sin(angle).toFloat() * r
            if (i == 0) hex.moveTo(x, y) else hex.lineTo(x, y)
        }
        hex.close()

        p.shader = RadialGradient(
            cx - r * 0.25f, cy - r * 0.25f, r * 1.3f,
            intArrayOf(0xFFFFB25E.toInt(), 0xFFD96D29.toInt(), 0xFF5A2510.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawPath(hex, p)
        p.shader = null

        // Rivet rim
        p.style = Paint.Style.STROKE
        p.strokeWidth = max(1.4f, s * 0.055f)
        p.color = 0xFF3E190B.toInt()
        c.drawPath(hex, p)

        // Inner hammer/impact glyph (cross-chevron)
        p.style = Paint.Style.FILL
        p.color = 0xFFFFE5B8.toInt()
        val mark = Path().apply {
            moveTo(cx - r * 0.42f, cy - r * 0.14f)
            lineTo(cx + r * 0.42f, cy - r * 0.14f)
            lineTo(cx + r * 0.42f, cy + r * 0.16f)
            lineTo(cx + r * 0.12f, cy + r * 0.16f)
            lineTo(cx + r * 0.12f, cy + r * 0.48f)
            lineTo(cx - r * 0.12f, cy + r * 0.48f)
            lineTo(cx - r * 0.12f, cy + r * 0.16f)
            lineTo(cx - r * 0.42f, cy + r * 0.16f)
            close()
        }
        c.drawPath(mark, p)
    }

    private fun drawPhaseFood(c: Canvas, s: Float) {
        val cx = s * 0.5f
        val cy = s * 0.5f
        val r = s * 0.38f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Cyan opal aura
        p.shader = RadialGradient(
            cx, cy, s * 0.48f,
            intArrayOf(adjustAlpha(0xFF66E0F5.toInt(), 0.5f), adjustAlpha(0xFF1F788C.toInt(), 0f)),
            null,
            Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, s * 0.48f, p)
        p.shader = null

        // Tall crystal shard silhouette
        val crystal = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + r * 0.72f, cy - r * 0.12f)
            lineTo(cx + r * 0.45f, cy + r * 0.85f)
            lineTo(cx, cy + r)
            lineTo(cx - r * 0.45f, cy + r * 0.85f)
            lineTo(cx - r * 0.72f, cy - r * 0.12f)
            close()
        }
        p.shader = LinearGradient(
            cx - r * 0.6f, cy - r, cx + r * 0.6f, cy + r,
            intArrayOf(0xFFE3FCFF.toInt(), 0xFF4CC6DB.toInt(), 0xFF1B5B6E.toInt()),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawPath(crystal, p)
        p.shader = null

        // Inner vertical refraction edge
        p.style = Paint.Style.STROKE
        p.strokeWidth = max(1.1f, s * 0.036f)
        p.color = adjustAlpha(android.graphics.Color.WHITE, 0.75f)
        c.drawLine(cx, cy - r * 0.9f, cx, cy + r * 0.88f, p)
        c.drawLine(cx - r * 0.62f, cy - r * 0.12f, cx + r * 0.62f, cy - r * 0.12f, p)
    }

    private fun drawRotFood(c: Canvas, s: Float) {
        val cx = s * 0.5f
        val cy = s * 0.54f
        val r = s * 0.34f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Contact shadow
        p.color = adjustAlpha(android.graphics.Color.BLACK, 0.38f)
        c.drawOval(RectF(cx - r * 0.85f, s * 0.78f, cx + r * 0.85f, s * 0.92f), p)

        // Spotted plum truffle cap
        p.shader = RadialGradient(
            cx - r * 0.25f, cy - r * 0.25f, r * 1.25f,
            intArrayOf(0xFFC291BF.toInt(), 0xFF7D4B7E.toInt(), 0xFF3E223F.toInt()),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        val cap = Path().apply {
            moveTo(cx - r, cy + r * 0.25f)
            quadTo(cx - r * 0.95f, cy - r * 1.05f, cx, cy - r * 1.05f)
            quadTo(cx + r * 0.95f, cy - r * 1.05f, cx + r, cy + r * 0.25f)
            close()
        }
        c.drawPath(cap, p)
        p.shader = null

        // Pale stalk underneath
        p.color = 0xFFD9CBB8.toInt()
        c.drawRoundRect(
            RectF(cx - r * 0.35f, cy + r * 0.2f, cx + r * 0.35f, cy + r * 0.82f),
            s * 0.08f, s * 0.08f, p
        )

        // Luminous spore spots
        p.color = 0xFFF4E19F.toInt()
        c.drawCircle(cx - r * 0.38f, cy - r * 0.32f, r * 0.16f, p)
        c.drawCircle(cx + r * 0.28f, cy - r * 0.45f, r * 0.14f, p)
        c.drawCircle(cx + r * 0.06f, cy - r * 0.08f, r * 0.11f, p)
    }

    private fun drawMagnetFood(c: Canvas, s: Float) {
        val cx = s * 0.5f
        val cy = s * 0.5f
        val r = s * 0.34f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Warm magnetic aura
        p.shader = RadialGradient(
            cx, cy, s * 0.48f,
            intArrayOf(adjustAlpha(0xFFFFD873.toInt(), 0.42f), adjustAlpha(0xFFE5593F.toInt(), 0f)),
            null, Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, s * 0.48f, p)
        p.shader = null

        // Classic brass-red horseshoe magnet
        p.style = Paint.Style.STROKE
        p.strokeWidth = max(3f, s * 0.16f)
        p.strokeCap = Paint.Cap.BUTT
        p.color = 0xFFE5533E.toInt()
        val arcRect = RectF(cx - r * 0.72f, cy - r * 0.65f, cx + r * 0.72f, cy + r * 0.85f)
        c.drawArc(arcRect, 180f, 180f, false, p)
        // Side legs
        c.drawLine(cx - r * 0.72f, cy + r * 0.08f, cx - r * 0.72f, cy + r * 0.68f, p)
        c.drawLine(cx + r * 0.72f, cy + r * 0.08f, cx + r * 0.72f, cy + r * 0.68f, p)
        // Steel tips
        p.color = 0xFFF2ECE0.toInt()
        c.drawLine(cx - r * 0.72f, cy + r * 0.44f, cx - r * 0.72f, cy + r * 0.76f, p)
        c.drawLine(cx + r * 0.72f, cy + r * 0.44f, cx + r * 0.72f, cy + r * 0.76f, p)
        // Specular glint
        p.color = adjustAlpha(android.graphics.Color.WHITE, 0.5f)
        p.strokeWidth = max(1f, s * 0.03f)
        c.drawArc(RectF(cx - r * 0.82f, cy - r * 0.75f, cx + r * 0.82f, cy + r * 0.75f), 205f, 75f, false, p)
    }

    private fun drawFreezeFood(c: Canvas, s: Float) {
        val cx = s * 0.5f
        val cy = s * 0.5f
        val r = s * 0.36f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        p.shader = RadialGradient(
            cx, cy, s * 0.48f,
            intArrayOf(adjustAlpha(0xFF9DF0FF.toInt(), 0.55f), adjustAlpha(0xFF287D9C.toInt(), 0f)),
            null, Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, s * 0.48f, p)
        p.shader = null

        // Snowflake crystal arms
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = max(1.8f, s * 0.07f)
        p.color = 0xFFE3FBFF.toInt()
        for (k in 0 until 6) {
            val a = k * (PI / 3.0)
            val ex = cx + cos(a).toFloat() * r
            val ey = cy + sin(a).toFloat() * r
            c.drawLine(cx, cy, ex, ey, p)
            val bx = cx + cos(a).toFloat() * r * 0.58f
            val by = cy + sin(a).toFloat() * r * 0.58f
            val b1 = a + 0.65
            val b2 = a - 0.65
            c.drawLine(bx, by, bx + cos(b1).toFloat() * r * 0.28f, by + sin(b1).toFloat() * r * 0.28f, p)
            c.drawLine(bx, by, bx + cos(b2).toFloat() * r * 0.28f, by + sin(b2).toFloat() * r * 0.28f, p)
        }
        p.style = Paint.Style.FILL
        p.color = 0xFF56C8DE.toInt()
        c.drawCircle(cx, cy, r * 0.24f, p)
        p.color = android.graphics.Color.WHITE
        c.drawCircle(cx, cy, r * 0.1f, p)
    }

    private fun drawShieldFood(c: Canvas, s: Float) {
        val cx = s * 0.5f
        val cy = s * 0.5f
        val r = s * 0.36f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        p.shader = RadialGradient(
            cx, cy, s * 0.48f,
            intArrayOf(adjustAlpha(0xFF7BE8B4.toInt(), 0.48f), adjustAlpha(0xFF1A7A4C.toInt(), 0f)),
            null, Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, s * 0.48f, p)
        p.shader = null

        val shield = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + r * 0.85f, cy - r * 0.56f)
            quadTo(cx + r * 0.82f, cy + r * 0.42f, cx, cy + r)
            quadTo(cx - r * 0.82f, cy + r * 0.42f, cx - r * 0.85f, cy - r * 0.56f)
            close()
        }
        p.shader = LinearGradient(
            cx - r, cy - r, cx + r, cy + r,
            intArrayOf(0xFFFFE58F.toInt(), 0xFFECB43D.toInt(), 0xFF9F6E13.toInt()),
            floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP
        )
        c.drawPath(shield, p)
        p.shader = null

        // Emerald core inset
        val core = Path().apply {
            moveTo(cx, cy - r * 0.58f)
            lineTo(cx + r * 0.48f, cy - r * 0.3f)
            quadTo(cx + r * 0.44f, cy + r * 0.24f, cx, cy + r * 0.62f)
            quadTo(cx - r * 0.44f, cy + r * 0.24f, cx - r * 0.48f, cy - r * 0.3f)
            close()
        }
        p.color = 0xFF2FB373.toInt()
        c.drawPath(core, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = max(1.2f, s * 0.04f)
        p.color = 0xFF422C08.toInt()
        c.drawPath(shield, p)
    }

    private fun drawFrenzyFood(c: Canvas, s: Float) {
        val cx = s * 0.5f
        val cy = s * 0.5f
        val r = s * 0.22f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        p.shader = RadialGradient(
            cx, cy, s * 0.48f,
            intArrayOf(adjustAlpha(0xFFFFE57F.toInt(), 0.58f), adjustAlpha(0xFFECB43D.toInt(), 0f)),
            null, Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, s * 0.48f, p)
        p.shader = null

        // Cluster of 3 luminous golden berries
        val berries = listOf(
            cx to (cy - r * 0.65f),
            (cx - r * 0.78f) to (cy + r * 0.55f),
            (cx + r * 0.78f) to (cy + r * 0.55f)
        )
        berries.forEach { (bx, by) ->
            p.shader = RadialGradient(
                bx - r * 0.3f, by - r * 0.3f, r * 1.3f,
                intArrayOf(0xFFFFF8C4.toInt(), 0xFFECB43D.toInt(), 0xFF9E640C.toInt()),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
            c.drawCircle(bx, by, r * 0.92f, p)
            p.shader = null
            p.color = adjustAlpha(android.graphics.Color.WHITE, 0.75f)
            c.drawCircle(bx - r * 0.28f, by - r * 0.28f, r * 0.25f, p)
        }
    }

    private fun drawGiftFood(c: Canvas, s: Float) {
        val cx = s * 0.5f
        val cy = s * 0.54f
        val boxW = s * 0.66f
        val boxH = s * 0.58f
        val left = cx - boxW * 0.5f
        val top = cy - boxH * 0.45f
        val right = cx + boxW * 0.5f
        val bottom = cy + boxH * 0.55f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // Festive golden aura
        p.shader = RadialGradient(
            cx, cy, s * 0.49f,
            intArrayOf(adjustAlpha(0xFFFFE27A.toInt(), 0.55f), adjustAlpha(0xFFD9363E.toInt(), 0f)),
            null, Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, s * 0.49f, p)
        p.shader = null

        // Shadow
        p.color = adjustAlpha(android.graphics.Color.BLACK, 0.35f)
        c.drawOval(RectF(left, bottom - s * 0.06f, right, bottom + s * 0.08f), p)

        // Wrapped crimson box
        p.shader = LinearGradient(
            left, top, right, bottom,
            intArrayOf(0xFFFF5A5F.toInt(), 0xFFD92B38.toInt(), 0xFF8C1420.toInt()),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRoundRect(RectF(left, top, right, bottom), s * 0.09f, s * 0.09f, p)
        p.shader = null

        // Box lid
        val lidTop = top - s * 0.06f
        val lidBottom = top + s * 0.14f
        p.color = 0xFFE63946.toInt()
        c.drawRoundRect(RectF(left - s * 0.03f, lidTop, right + s * 0.03f, lidBottom), s * 0.07f, s * 0.07f, p)

        // Vertical & horizontal gold ribbons
        p.color = 0xFFFFD864.toInt()
        val ribW = s * 0.13f
        c.drawRect(cx - ribW * 0.5f, lidTop, cx + ribW * 0.5f, bottom, p)
        c.drawRect(left, cy - ribW * 0.32f, right, cy + ribW * 0.42f, p)

        // Top bow loops
        p.style = Paint.Style.STROKE
        p.strokeWidth = max(2f, s * 0.075f)
        p.strokeCap = Paint.Cap.ROUND
        p.color = 0xFFFFE58F.toInt()
        val bowL = Path().apply {
            moveTo(cx, lidTop)
            cubicTo(cx - s * 0.28f, lidTop - s * 0.22f, cx - s * 0.30f, lidTop + s * 0.06f, cx, lidTop)
        }
        val bowR = Path().apply {
            moveTo(cx, lidTop)
            cubicTo(cx + s * 0.28f, lidTop - s * 0.22f, cx + s * 0.30f, lidTop + s * 0.06f, cx, lidTop)
        }
        c.drawPath(bowL, p)
        c.drawPath(bowR, p)
        p.style = Paint.Style.FILL
        p.color = 0xFFFFF5CC.toInt()
        c.drawCircle(cx, lidTop, s * 0.055f, p)
    }

    private fun drawPortalRing(c: Canvas, s: Float, isA: Boolean) {
        val cx = s * 0.5f
        val cy = s * 0.5f
        val outer = s * 0.44f
        val coreColor = if (isA) 0xFF56C8DE.toInt() else 0xFFECB43D.toInt()
        val deepColor = if (isA) 0xFF104959.toInt() else 0xFF6B420B.toInt()
        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        p.shader = RadialGradient(
            cx, cy, outer,
            intArrayOf(0xFF0A1412.toInt(), deepColor, coreColor, adjustAlpha(coreColor, 0f)),
            floatArrayOf(0f, 0.48f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, outer, p)
        p.shader = null

        // Carved runic ticks around the ring
        p.style = Paint.Style.STROKE
        p.strokeWidth = max(1.4f, s * 0.055f)
        p.strokeCap = Paint.Cap.ROUND
        p.color = blendColor(coreColor, android.graphics.Color.WHITE, 0.35f)
        val arcRect = RectF(cx - s * 0.33f, cy - s * 0.33f, cx + s * 0.33f, cy + s * 0.33f)
        for (i in 0 until 4) {
            c.drawArc(arcRect, i * 90f + 12f, 52f, false, p)
        }
    }

    private fun adjustAlpha(color: Int, factor: Float): Int {
        val a = (android.graphics.Color.alpha(color) * factor).toInt().coerceIn(0, 255)
        return android.graphics.Color.argb(
            a,
            android.graphics.Color.red(color),
            android.graphics.Color.green(color),
            android.graphics.Color.blue(color)
        )
    }

    private fun blendColor(c1: Int, c2: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (android.graphics.Color.red(c1) * inv + android.graphics.Color.red(c2) * ratio).toInt()
        val g = (android.graphics.Color.green(c1) * inv + android.graphics.Color.green(c2) * ratio).toInt()
        val b = (android.graphics.Color.blue(c1) * inv + android.graphics.Color.blue(c2) * ratio).toInt()
        return android.graphics.Color.rgb(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
    }
}
