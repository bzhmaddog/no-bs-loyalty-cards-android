package com.brokenpipe.myloyaltycards

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.IOException
import java.util.UUID

/** Plenty for half a screen's width, and small enough to load quickly. */
const val MAX_SIZE = 1024

/** Saves a reduced copy of the image at [source] in [directory], or returns null if it can't be read. */
fun copyPicture(context: Context, source: Uri, directory: File): File? {
    val bitmap = try {
        decodeReduced(context, source)
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    } ?: return null
    directory.mkdirs()
    val file = File(directory, "${UUID.randomUUID()}.webp")
    @Suppress("DEPRECATION") // The replacement needs API 30. This one keeps transparency too.
    val saved = file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.WEBP, 90, it) }
    return file.takeIf { saved }
}

private fun decodeReduced(context: Context, source: Uri): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        // Also turns photos the right way up.
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, source)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSampleSize(sampleSize(info.size.width, info.size.height))
        }
    }
    fun decode(options: BitmapFactory.Options) = context.contentResolver.openInputStream(source)?.use {
        BitmapFactory.decodeStream(it, null, options)
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    decode(bounds)
    if (bounds.outWidth <= 0) return null
    return decode(BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight) })
}

private fun sampleSize(width: Int, height: Int): Int {
    var size = 1
    while (maxOf(width, height) / size > MAX_SIZE) size *= 2
    return size
}
