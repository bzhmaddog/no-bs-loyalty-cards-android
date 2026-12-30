package com.brokenpipe.myloyaltycards

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.MultiFormatWriter
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer

data class ScannedCode(val content: String, val format: BarcodeFormat)

private val LINEAR_FORMATS = listOf(
    BarcodeFormat.EAN_13,
    BarcodeFormat.EAN_8,
    BarcodeFormat.UPC_A,
    BarcodeFormat.UPC_E,
    BarcodeFormat.CODE_128,
    BarcodeFormat.CODE_39,
    BarcodeFormat.CODE_93,
    BarcodeFormat.ITF,
    BarcodeFormat.CODABAR,
)

/** Formats that can be both scanned and drawn again. */
val SUPPORTED_FORMATS = LINEAR_FORMATS + listOf(
    BarcodeFormat.QR_CODE,
    BarcodeFormat.AZTEC,
    BarcodeFormat.DATA_MATRIX,
    BarcodeFormat.PDF_417,
)

// ZXing reports the leading FNC1 of a GS1-128 code as "]C1" and later ones as a group separator.
private const val GS1_PREFIX = "]C1"
private const val GROUP_SEPARATOR = '\u001D'
private const val WRITER_FNC1 = '\u00F1'

/** Finds a code in an 8-bit greyscale image, or returns null. */
fun decodeLuminance(data: ByteArray, rowStride: Int, width: Int, height: Int): ScannedCode? {
    val code = decode(data, rowStride, width, height, SUPPORTED_FORMATS)
        // Linear codes are only read along rows, so look again with the image turned.
        ?: decode(rotate(data, rowStride, width, height), height, height, width, LINEAR_FORMATS)
    return code?.takeIf { runCatching { encode(it) }.isSuccess }
}

private fun decode(
    data: ByteArray,
    rowStride: Int,
    width: Int,
    height: Int,
    formats: List<BarcodeFormat>,
): ScannedCode? {
    val hints = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to formats,
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.ASSUME_GS1 to true,
        DecodeHintType.RETURN_CODABAR_START_END to true,
    )
    val source = PlanarYUVLuminanceSource(data, rowStride, height, 0, 0, width, height, false)
    return try {
        val result = MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source)), hints)
        ScannedCode(result.text, result.barcodeFormat)
    } catch (_: ReaderException) {
        null
    }
}

private fun rotate(data: ByteArray, rowStride: Int, width: Int, height: Int): ByteArray {
    val rotated = ByteArray(width * height)
    for (y in 0 until height) {
        for (x in 0 until width) {
            rotated[(width - 1 - x) * height + y] = data[y * rowStride + x]
        }
    }
    return rotated
}

/** One cell per module, without a quiet zone. Linear codes are a single row. */
fun encode(code: ScannedCode): BitMatrix {
    val content = if (code.format == BarcodeFormat.CODE_128 && code.content.startsWith(GS1_PREFIX)) {
        WRITER_FNC1.toString() + code.content.removePrefix(GS1_PREFIX).replace(GROUP_SEPARATOR, WRITER_FNC1)
    } else {
        code.content
    }
    val hints = buildMap<EncodeHintType, Any> {
        put(EncodeHintType.MARGIN, 0)
        if (code.format !in LINEAR_FORMATS && content.any { it.code > 127 }) {
            put(EncodeHintType.CHARACTER_SET, "UTF-8")
        }
    }
    return MultiFormatWriter().encode(content, code.format, 0, 0, hints)
}

/** The content as a person would read it, without GS1 control characters. */
fun displayText(content: String): String =
    content.removePrefix(GS1_PREFIX).replace(GROUP_SEPARATOR, ' ')
