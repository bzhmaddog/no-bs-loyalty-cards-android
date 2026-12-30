package com.brokenpipe.myloyaltycards

import com.google.zxing.BarcodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BarcodesTest {
    private class Frame(val data: ByteArray, val stride: Int, val width: Int, val height: Int)

    /** Renders [code] the way a camera would see it: dark modules on a white margin. */
    private fun frame(code: ScannedCode, sideways: Boolean = false, padding: Int = 0): Frame {
        val matrix = encode(code)
        val scale = 4
        val margin = 15 * scale
        val linear = matrix.height == 1
        val w = matrix.width * scale + 2 * margin
        val h = (if (linear) 100 else matrix.height * scale) + 2 * margin
        fun dark(x: Int, y: Int): Boolean {
            val mx = Math.floorDiv(x - margin, scale)
            val my = if (linear && y in margin until h - margin) 0 else Math.floorDiv(y - margin, scale)
            return mx in 0 until matrix.width && my in 0 until matrix.height && matrix[mx, my]
        }
        val width = if (sideways) h else w
        val height = if (sideways) w else h
        val stride = width + padding
        val data = ByteArray(stride * height) { -1 }
        for (y in 0 until height) for (x in 0 until width) {
            if (if (sideways) dark(y, x) else dark(x, y)) data[y * stride + x] = 0
        }
        return Frame(data, stride, width, height)
    }

    private fun decode(frame: Frame) =
        decodeLuminance(frame.data, frame.stride, frame.width, frame.height)

    private fun assertRoundTrip(content: String, format: BarcodeFormat) {
        val code = ScannedCode(content, format)
        assertEquals(code, decode(frame(code)))
    }

    @Test
    fun everySupportedFormatRoundTrips() {
        val samples = mapOf(
            BarcodeFormat.EAN_13 to "2612345678905",
            BarcodeFormat.EAN_8 to "96385074",
            BarcodeFormat.UPC_A to "036000291452",
            BarcodeFormat.UPC_E to "01234565",
            BarcodeFormat.CODE_128 to "Member-0042",
            BarcodeFormat.CODE_39 to "ABC-1234",
            BarcodeFormat.CODE_93 to "ABC1234",
            BarcodeFormat.ITF to "12345678901231",
            BarcodeFormat.CODABAR to "A12345B",
            BarcodeFormat.QR_CODE to "https://example.com/c/42",
            BarcodeFormat.AZTEC to "AZTEC-42",
            BarcodeFormat.DATA_MATRIX to "DM-42",
            BarcodeFormat.PDF_417 to "PDF-42",
        )
        assertEquals(SUPPORTED_FORMATS.toSet(), samples.keys)
        samples.forEach { (format, content) -> assertRoundTrip(content, format) }
    }

    @Test
    fun sidewaysLinearCodeDecodes() {
        val code = ScannedCode("Member-0042", BarcodeFormat.CODE_128)
        assertEquals(code, decode(frame(code, sideways = true)))
    }

    @Test
    fun paddedRowsDecode() {
        val code = ScannedCode("Member-0042", BarcodeFormat.CODE_128)
        assertEquals(code, decode(frame(code, padding = 32)))
    }

    @Test
    fun nonAsciiQrKeepsItsText() = assertRoundTrip("Café 東京", BarcodeFormat.QR_CODE)

    @Test
    fun gs1SeparatorsAreKeptButNotDisplayed() {
        val content = "]C110ABC\u001D2112345"
        assertRoundTrip(content, BarcodeFormat.CODE_128)
        assertEquals("10ABC 2112345", displayText(content))
    }

    @Test
    fun blankFrameHasNoCode() {
        assertNull(decodeLuminance(ByteArray(200 * 100) { -1 }, 200, 200, 100))
    }
}
