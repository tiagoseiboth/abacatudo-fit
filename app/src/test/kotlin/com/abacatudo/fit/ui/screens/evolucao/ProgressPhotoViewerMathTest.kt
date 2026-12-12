package com.abacatudo.fit.ui.screens.evolucao

import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressPhotoViewerMathTest {

    @Test
    fun clampPhotoScale_clampsRangeAndHandlesNonFinite() {
        assertEquals(1f, clampPhotoScale(0.4f), 0.0001f)
        assertEquals(2.25f, clampPhotoScale(2.25f), 0.0001f)
        assertEquals(4f, clampPhotoScale(6.8f), 0.0001f)
        assertEquals(1f, clampPhotoScale(Float.NaN), 0.0001f)
        assertEquals(1f, clampPhotoScale(Float.POSITIVE_INFINITY), 0.0001f)
    }

    @Test
    fun clampPhotoPan_returnsZeroWhenNotZoomedOrInvalidViewport() {
        assertEquals(0f to 0f, clampPhotoPan(120f, -80f, scale = 1f, viewportWidthPx = 1080, viewportHeightPx = 1920))
        assertEquals(0f to 0f, clampPhotoPan(120f, -80f, scale = 0.9f, viewportWidthPx = 1080, viewportHeightPx = 1920))
        assertEquals(0f to 0f, clampPhotoPan(120f, -80f, scale = 2f, viewportWidthPx = 0, viewportHeightPx = 1920))
        assertEquals(0f to 0f, clampPhotoPan(120f, -80f, scale = 2f, viewportWidthPx = 1080, viewportHeightPx = -10))
    }

    @Test
    fun clampPhotoPan_clampsOffsetsToZoomBoundsAndHandlesNaN() {
        // scale = 2f -> maxX = 1000 * 1 / 2 = 500, maxY = 2000 * 1 / 2 = 1000
        val clamped2x = clampPhotoPan(800f, -1500f, scale = 2f, viewportWidthPx = 1000, viewportHeightPx = 2000)
        assertEquals(500f, clamped2x.first, 0.0001f)
        assertEquals(-1000f, clamped2x.second, 0.0001f)

        // scale = 3f -> maxX = 1000 * 2 / 2 = 1000, maxY = 2000 * 2 / 2 = 2000
        val clamped3x = clampPhotoPan(420f, 1950f, scale = 3f, viewportWidthPx = 1000, viewportHeightPx = 2000)
        assertEquals(420f, clamped3x.first, 0.0001f)
        assertEquals(1950f, clamped3x.second, 0.0001f)

        val nanPan = clampPhotoPan(Float.NaN, Float.NEGATIVE_INFINITY, scale = 2f, viewportWidthPx = 1000, viewportHeightPx = 2000)
        assertEquals(0f, nanPan.first, 0.0001f)
        assertEquals(0f, nanPan.second, 0.0001f)
    }

    @Test
    fun resolveInitialPhotoIndex_findsMatchingIdOrFallsBackToZero() {
        val ids = listOf("p1", "p2", "p3")
        assertEquals(0, resolveInitialPhotoIndex(ids, "p1"))
        assertEquals(2, resolveInitialPhotoIndex(ids, "p3"))
        assertEquals(0, resolveInitialPhotoIndex(ids, "missing"))
        assertEquals(0, resolveInitialPhotoIndex(emptyList(), "p1"))
    }
}
