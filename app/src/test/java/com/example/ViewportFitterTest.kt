package com.example

import com.example.viewport.FitMode
import com.example.viewport.InsetsPx
import com.example.viewport.ViewportFitter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewportFitterTest {

    @Test
    fun `handles 16_9 19_5_9 21_9 and foldable screens cleanly`() {
        val configs = listOf(
            Triple(1080f, 1920f, 2.75f), // 16:9
            Triple(1080f, 2340f, 2.75f), // 19.5:9
            Triple(1080f, 2520f, 3.0f),  // 21:9
            Triple(1800f, 2100f, 2.6f)   // Foldable inner square-ish
        )
        for ((w, h, density) in configs) {
            val (cols, rows) = ViewportFitter.recommendGridSize(w, h)
            val insets = InsetsPx(top = 96f, bottom = 72f, cornerRadiusPx = 80f)
            val spec = ViewportFitter.compute(
                screenWidthPx = w,
                screenHeightPx = h,
                density = density,
                gridCols = cols,
                gridRows = rows,
                insets = insets,
                fitMode = FitMode.SAFE_PLAYFIELD
            )
            assertTrue("Tile size must be positive for ${w}x$h", spec.tileSizePx >= 16f)
            assertTrue("Playfield left inside screen", spec.playfieldRect.left >= spec.safeRect.left)
            assertTrue("Playfield right inside screen", spec.playfieldRect.right <= spec.safeRect.right)
            assertTrue("Playfield top below cutout", spec.playfieldRect.top >= spec.safeRect.top)
            assertTrue("Playfield bottom above gesture bar", spec.playfieldRect.bottom <= spec.safeRect.bottom)
            assertEquals(0f, spec.bleedRect.left, 0.01f)
            assertEquals(w, spec.bleedRect.right, 0.01f)
            assertEquals(h, spec.bleedRect.bottom, 0.01f)
        }
    }

    @Test
    fun `screenToGrid and cellCenterToScreen round trip accurately`() {
        val spec = ViewportFitter.compute(
            screenWidthPx = 1080f,
            screenHeightPx = 2340f,
            density = 2.75f,
            gridCols = 16,
            gridRows = 24,
            insets = InsetsPx(top = 80f, bottom = 60f),
            fitMode = FitMode.FIT_CENTER
        )
        val center = spec.cellCenterToScreen(7, 13)
        val mapped = spec.screenToGrid(center.x, center.y)
        assertNotNull(mapped)
        assertEquals(7, mapped?.col)
        assertEquals(13, mapped?.row)

        // Points outside playfield return null
        assertNull(spec.screenToGrid(spec.playfieldRect.left - 10f, center.y))
        assertNull(spec.screenToGrid(spec.playfieldRect.right + 10f, center.y))
    }

    @Test
    fun `fill bleed yields larger or equal tile than safe playfield`() {
        val insets = InsetsPx(left = 24f, top = 110f, right = 24f, bottom = 90f, cornerRadiusPx = 70f)
        val safeSpec = ViewportFitter.compute(
            screenWidthPx = 1080f,
            screenHeightPx = 2400f,
            density = 2.75f,
            gridCols = 16,
            gridRows = 24,
            insets = insets,
            fitMode = FitMode.SAFE_PLAYFIELD
        )
        val bleedSpec = ViewportFitter.compute(
            screenWidthPx = 1080f,
            screenHeightPx = 2400f,
            density = 2.75f,
            gridCols = 16,
            gridRows = 24,
            insets = insets,
            fitMode = FitMode.FILL_BLEED
        )
        assertTrue(bleedSpec.tileSizePx >= safeSpec.tileSizePx)
    }

    @Test
    fun `assetCacheKey detects size density and theme changes`() {
        val specA = ViewportFitter.compute(1080f, 2340f, 2.75f, 16, 24)
        val keyA = specA.assetCacheKey("GARDEN", "jade_royal")
        assertFalse(specA.needsAssetRebuild(keyA, "GARDEN", "jade_royal"))
        assertTrue(specA.needsAssetRebuild(keyA, "CANYON", "jade_royal"))
        assertTrue(specA.needsAssetRebuild(keyA, "GARDEN", "amber_cobra"))

        val specB = ViewportFitter.compute(1440f, 3120f, 3.5f, 16, 24)
        assertTrue(specB.needsAssetRebuild(keyA, "GARDEN", "jade_royal"))
    }
}
