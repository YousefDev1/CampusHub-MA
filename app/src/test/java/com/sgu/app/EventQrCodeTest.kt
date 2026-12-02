package com.sgu.app

import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.sgu.app.ui.screens.events.encodeQrBitMatrix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EventQrCodeTest {

    @Test
    fun `encodeQrBitMatrix produces valid square matrix with quiet zone`() {
        val matrix = encodeQrBitMatrix("SGU-EVT-101-2024001")
        assertTrue("Matrix must not be empty", matrix.isNotEmpty())
        val size = matrix.size
        assertTrue("QR with 2-module quiet zone must be at least 25x25", size >= 25)
        assertTrue("All rows must equal matrix height", matrix.all { it.size == size })

        // Outer 2-module quiet zone must be all false (white)
        for (i in 0 until size) {
            assertFalse("Top quiet zone row 0 col $i", matrix[0][i])
            assertFalse("Top quiet zone row 1 col $i", matrix[1][i])
            assertFalse("Bottom quiet zone row ${size - 1} col $i", matrix[size - 1][i])
            assertFalse("Bottom quiet zone row ${size - 2} col $i", matrix[size - 2][i])
            assertFalse("Left quiet zone row $i col 0", matrix[i][0])
            assertFalse("Left quiet zone row $i col 1", matrix[i][1])
            assertFalse("Right quiet zone row $i col ${size - 1}", matrix[i][size - 1])
            assertFalse("Right quiet zone row $i col ${size - 2}", matrix[i][size - 2])
        }
    }

    @Test
    fun `encodeQrBitMatrix includes valid 7x7 finder patterns in three corners`() {
        val matrix = encodeQrBitMatrix("SGU-EVT-202-2024999")
        val size = matrix.size
        val margin = 2

        fun assertFinderAt(startRow: Int, startCol: Int) {
            for (r in 0..6) {
                for (c in 0..6) {
                    val expected = (r == 0 || r == 6 || c == 0 || c == 6) || (r in 2..4 && c in 2..4)
                    assertEquals(
                        "Finder mismatch at ($startRow+$r, $startCol+$c)",
                        expected,
                        matrix[startRow + r][startCol + c]
                    )
                }
            }
        }

        assertFinderAt(margin, margin)
        assertFinderAt(margin, size - margin - 7)
        assertFinderAt(size - margin - 7, margin)
    }

    @Test
    fun `distinct payloads produce distinct QR matrices`() {
        val m1 = encodeQrBitMatrix("SGU-EVT-001-2024001")
        val m2 = encodeQrBitMatrix("SGU-EVT-002-2024002")
        assertNotEquals(m1, m2)
    }

    @Test
    fun `encodeQrBitMatrix round-trips through ZXing QRCodeReader`() {
        val payload = "SGU-PASS-2026-STUDENT-42"
        val matrix = encodeQrBitMatrix(payload)
        val scale = 8
        val width = matrix.first().size * scale
        val height = matrix.size * scale
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val row = matrix[y / scale]
            for (x in 0 until width) {
                pixels[y * width + x] = if (row[x / scale]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
            }
        }
        val source = RGBLuminanceSource(width, height, pixels)
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        val decoded = QRCodeReader().decode(bitmap)
        assertEquals(payload, decoded.text)
    }

    @Test
    fun `blank payload falls back to empty matrix`() {
        assertTrue(encodeQrBitMatrix("").isEmpty())
        assertTrue(encodeQrBitMatrix("   ").isEmpty())
    }
}
