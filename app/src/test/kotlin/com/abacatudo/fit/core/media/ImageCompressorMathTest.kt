package com.abacatudo.fit.core.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageCompressorMathTest {

    @Test
    fun `parseExifDateToIso handles standard EXIF format and rejects invalid values`() {
        assertEquals("2026-12-10T18:30:45", ImageCompressor.parseExifDateToIso("2026:12:10 18:30:45"))
        assertNull(ImageCompressor.parseExifDateToIso("1990:01:01 00:00:00"))
        assertNull(ImageCompressor.parseExifDateToIso(""))
        assertNull(ImageCompressor.parseExifDateToIso(null))
    }

    @Test
    fun `selectCompressedBytes respects 300 KB checkin and 500 KB progress limits`() {
        val checkin = ImageCompressor.selectCompressedBytes(
            initialWidth = 3000,
            initialHeight = 4000,
            maxDimensionPx = ImageCompressor.CHECKIN_MAX_DIMENSION_PX,
            maxBytes = ImageCompressor.CHECKIN_MAX_OUTPUT_BYTES,
        ) { _, _, q ->
            ByteArray(q * 4000) // só passa abaixo de ~76%
        }
        assertNotNull(checkin)
        assertTrue(checkin!!.first.size <= ImageCompressor.CHECKIN_MAX_OUTPUT_BYTES)

        val progress = ImageCompressor.selectCompressedBytes(
            initialWidth = 3000,
            initialHeight = 4000,
            maxDimensionPx = ImageCompressor.PROGRESS_MAX_DIMENSION_PX,
            maxBytes = ImageCompressor.PROGRESS_MAX_OUTPUT_BYTES,
        ) { _, _, q ->
            ByteArray(q * 5000)
        }
        assertNotNull(progress)
        assertTrue(progress!!.first.size <= ImageCompressor.PROGRESS_MAX_OUTPUT_BYTES)
    }
}
