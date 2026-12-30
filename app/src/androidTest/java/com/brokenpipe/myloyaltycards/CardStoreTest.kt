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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class CardStoreTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val code = ScannedCode("]C110ABC\u001D21é", BarcodeFormat.CODE_128)
    private lateinit var store: CardStore

    @Before
    fun setUp() {
        context.deleteDatabase(DATABASE)
        store = CardStore(context, DATABASE)
    }

    @After
    fun tearDown() {
        store.close()
        context.deleteDatabase(DATABASE)
    }

    private fun names() = store.cards.value?.map { it.name }

    @Test
    fun cardsAreUnknownUntilLoaded() = runBlocking {
        assertNull(store.cards.value)
        store.load()
        assertEquals(emptyList<Card>(), store.cards.value)
    }

    @Test
    fun changesAreReflected() = runBlocking {
        val id = store.add("Ikea", code)
        assertEquals(listOf(Card(id, "Ikea", code)), store.cards.value)
        store.rename(id, "IKEA Family")
        assertEquals(listOf(Card(id, "IKEA Family", code)), store.cards.value)
        store.delete(id)
        assertEquals(emptyList<Card>(), store.cards.value)
    }

    @Test
    fun orderIgnoresCaseAndAccents() = runBlocking {
        listOf("Zara", "ikea", "Étam", "Decathlon", "Fnac").forEach { store.add(it, code) }
        assertEquals(listOf("Decathlon", "Étam", "Fnac", "ikea", "Zara"), names())
    }

    @Test
    fun cardsSurviveReopening() = runBlocking {
        val id = store.add("Ikea", code)
        store.close()
        store = CardStore(context, DATABASE)
        store.load()
        assertEquals(listOf(Card(id, "Ikea", code)), store.cards.value)
    }

    @Test
    fun cardsFromTheFirstVersionAreKept() = runBlocking {
        context.openOrCreateDatabase(DATABASE, Context.MODE_PRIVATE, null).use { db ->
            db.execSQL(
                "CREATE TABLE cards (id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "name TEXT NOT NULL, content TEXT NOT NULL, format TEXT NOT NULL)"
            )
            db.execSQL("INSERT INTO cards VALUES (7, 'Ikea', '2612345678905', 'EAN_13')")
            db.version = 1
        }
        store.load()
        val expected = Card(7, "Ikea", ScannedCode("2612345678905", BarcodeFormat.EAN_13))
        assertEquals(listOf(expected), store.cards.value)
    }

    @Test
    fun cardsFromTheSecondVersionAreKept() = runBlocking {
        context.openOrCreateDatabase(DATABASE, Context.MODE_PRIVATE, null).use { db ->
            db.execSQL(
                "CREATE TABLE cards (id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "name TEXT NOT NULL, content TEXT NOT NULL, format TEXT NOT NULL, picture TEXT)"
            )
            db.execSQL("INSERT INTO cards VALUES (7, 'Ikea', '2612345678905', 'EAN_13', 'a.webp')")
            db.version = 2
        }
        store.recordUse(7)
        val card = store.cards.value!!.single()
        assertEquals("a.webp", card.picture?.name)
        assertEquals(1, card.uses)
    }

    @Test
    fun usesAreCountedAndSurviveReopening() = runBlocking {
        val id = store.add("Ikea", code)
        store.add("Fnac", code)
        repeat(2) { store.recordUse(id) }
        store.close()
        store = CardStore(context, DATABASE)
        store.load()
        assertEquals(listOf("Fnac" to 0, "Ikea" to 2), store.cards.value?.map { it.name to it.uses })
    }

    @Test
    fun pictureIsCopiedReducedAndCleanedUp() = runBlocking {
        val id = store.add("Ikea", code)
        val image = File(context.cacheDir, "photo.png")
        image.outputStream().use {
            Bitmap.createBitmap(3000, 1500, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        assertTrue(store.setPicture(id, Uri.fromFile(image)))
        image.delete()
        val first = store.cards.value!!.single().picture!!
        assertEquals(750, BitmapFactory.decodeFile(first.path).width)

        val broken = File(context.cacheDir, "broken.png").apply { writeText("not an image") }
        assertFalse(store.setPicture(id, Uri.fromFile(broken)))
        assertEquals(first, store.cards.value!!.single().picture)

        store.delete(id)
        assertFalse(first.exists())
    }

    private companion object {
        const val DATABASE = "card-store-test.db"
    }
}
