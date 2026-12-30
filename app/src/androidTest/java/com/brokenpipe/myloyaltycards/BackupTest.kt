package com.brokenpipe.myloyaltycards

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.zxing.BarcodeFormat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
class BackupTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val old = CardStore(context, databaseName = null)
    private val new = CardStore(context, databaseName = null)
    private val file = File(context.cacheDir, "backup.zip")
    private val gs1 = ScannedCode("]C110ABC\u001D21", BarcodeFormat.CODE_128)
    private val ean = ScannedCode("2612345678905", BarcodeFormat.EAN_13)

    @After
    fun tearDown() {
        runBlocking {
            listOf(old, new).forEach { store ->
                store.load()
                store.cards.value.orEmpty().forEach { store.delete(it.id) }
                store.close()
            }
        }
        file.delete()
    }

    private fun zip(list: String) = ZipOutputStream(file.outputStream()).use {
        it.putNextEntry(ZipEntry("cards.json"))
        it.write(list.toByteArray())
    }

    @Test
    fun everythingComesBack() = runBlocking {
        val id = old.add("G\u00e9mo \"Paul\"", gs1)
        old.add("Ikea", ean)
        repeat(3) { old.recordUse(id) }
        val image = File(context.cacheDir, "picture.png")
        image.outputStream().use {
            Bitmap.createBitmap(300, 200, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        assertTrue(old.setPicture(id, Uri.fromFile(image)))
        image.delete()
        assertTrue(old.saveBackup(Uri.fromFile(file)))
        // As after uninstalling: the original pictures are gone.
        old.cards.value!!.forEach { old.delete(it.id) }

        assertEquals(2, new.restoreBackup(Uri.fromFile(file)))
        val (gemo, ikea) = new.cards.value!!
        assertEquals(listOf("G\u00e9mo \"Paul\"", gs1, 3), listOf(gemo.name, gemo.code, gemo.uses))
        assertEquals(300, BitmapFactory.decodeFile(gemo.picture!!.path).width)
        assertEquals(listOf("Ikea", ean, 0, null), listOf(ikea.name, ikea.code, ikea.uses, ikea.picture))
    }

    @Test
    fun cardsAlreadyHereAreKeptAndNotDuplicated() = runBlocking {
        old.add("Ikea", ean)
        old.add("Fnac", gs1)
        assertTrue(old.saveBackup(Uri.fromFile(file)))
        new.add("Ikea renamed", ean)
        assertEquals(1, new.restoreBackup(Uri.fromFile(file)))
        assertEquals(0, new.restoreBackup(Uri.fromFile(file)))
        assertEquals(listOf("Fnac", "Ikea renamed"), new.cards.value?.map { it.name })
    }

    @Test
    fun otherFilesAreRefusedAndChangeNothing() = runBlocking {
        val good = """{"name":"Ikea","content":"2612345678905","format":"EAN_13"}"""
        file.writeText("not a zip")
        assertNull(new.restoreBackup(Uri.fromFile(file)))
        listOf(
            "not json",
            """{"version":1}""",
            """{"version":2,"cards":[$good]}""",
            """{"version":1,"cards":[$good,{"name":"Bad","content":"12","format":"EAN_13"}]}""",
            """{"version":1,"cards":[$good,{"name":"Bad","content":"12","format":"NOPE"}]}""",
        ).forEach {
            zip(it)
            assertNull(it, new.restoreBackup(Uri.fromFile(file)))
        }
        assertEquals(emptyList<Card>(), new.cards.value)
        assertNull(new.restoreBackup(Uri.fromFile(File(context.cacheDir, "missing.zip"))))

        zip("""{"version":1,"cards":[$good]}""")
        assertNotNull(new.restoreBackup(Uri.fromFile(file)))
        assertEquals(1, new.cards.value?.size)
    }
}
