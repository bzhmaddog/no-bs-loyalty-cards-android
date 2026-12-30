package com.brokenpipe.myloyaltycards

import android.graphics.BitmapFactory
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** A card as read from a backup. [picture] is an image file's content. */
class SavedCard(val name: String, val code: ScannedCode, val uses: Int, val picture: ByteArray?)

private const val LIST = "cards.json"
private const val VERSION = 1

/** Far more than real backups need. Keeps a broken or hostile file from filling the memory. */
private const val MAX_BYTES = 64 * 1024 * 1024

/** Writes a zip with the list of cards and their pictures. */
fun writeBackup(cards: List<Card>, output: OutputStream) {
    ZipOutputStream(output).use { zip ->
        val pictures = cards.mapNotNull { it.picture }.filter { it.isFile }
        val list = JSONArray()
        cards.forEach { card ->
            list.put(
                JSONObject()
                    .put("name", card.name)
                    .put("content", card.code.content)
                    .put("format", card.code.format.name)
                    .put("uses", card.uses)
                    .putOpt("picture", card.picture?.takeIf { it in pictures }?.name)
            )
        }
        zip.putNextEntry(ZipEntry(LIST))
        zip.write(JSONObject().put("version", VERSION).put("cards", list).toString(2).toByteArray())
        pictures.forEach { picture ->
            zip.putNextEntry(ZipEntry(picture.name))
            picture.inputStream().use { it.copyTo(zip) }
        }
    }
}

/** Reads what [writeBackup] wrote. Throws an [IOException] for anything else. */
fun readBackup(input: InputStream): List<SavedCard> {
    val files = readFiles(input)
    val list = files[LIST] ?: throw IOException("No list of cards")
    try {
        val root = JSONObject(String(list))
        if (root.getInt("version") > VERSION) throw IOException("Made by a newer version")
        val cards = root.getJSONArray("cards")
        return List(cards.length()) { readCard(cards.getJSONObject(it), files) }
    } catch (e: JSONException) {
        throw IOException(e)
    }
}

private fun readCard(json: JSONObject, files: Map<String, ByteArray>): SavedCard {
    val name = json.getString("name").trim()
    val format = SUPPORTED_FORMATS.find { it.name == json.getString("format") }
    if (name.isEmpty() || format == null) throw IOException("Not a card")
    val code = ScannedCode(json.getString("content"), format)
    // A code that can't be drawn would crash the app each time the card is opened.
    if (runCatching { encode(code) }.isFailure) throw IOException("Not a valid code")
    val picture = files[json.optString("picture")]?.takeIf(::isImage)
    return SavedCard(name, code, json.optInt("uses").coerceAtLeast(0), picture)
}

private fun isImage(data: ByteArray): Boolean {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
    return bounds.outWidth in 1..MAX_SIZE && bounds.outHeight in 1..MAX_SIZE
}

private fun readFiles(input: InputStream): Map<String, ByteArray> {
    val files = mutableMapOf<String, ByteArray>()
    var total = 0
    val buffer = ByteArray(64 * 1024)
    try {
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val content = ByteArrayOutputStream()
                while (true) {
                    val count = zip.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > MAX_BYTES) throw IOException("Too large")
                    content.write(buffer, 0, count)
                }
                files[entry.name] = content.toByteArray()
            }
        }
    } catch (e: IllegalArgumentException) {
        // Thrown for names that aren't text.
        throw IOException(e)
    }
    return files
}
