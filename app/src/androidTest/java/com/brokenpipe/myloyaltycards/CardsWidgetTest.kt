package com.brokenpipe.myloyaltycards

import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.core.graphics.get
import androidx.core.view.isVisible
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.zxing.BarcodeFormat
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class CardsWidgetTest {
    @get:Rule
    val rule = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val code = ScannedCode("2612345678905", BarcodeFormat.EAN_13)

    private fun show(vararg names: String): View {
        val cards = names.mapIndexed { index, name -> Card(index + 1L, name, code) }
        lateinit var view: View
        instrumentation.runOnMainSync {
            view = widgetViews(context, cards).apply(context, FrameLayout(context))
        }
        return view
    }

    private fun View.tiles() =
        listOf(R.id.tile_1, R.id.tile_2, R.id.tile_3, R.id.tile_4, R.id.tile_5, R.id.tile_6)
            .map { findViewById<ImageView>(it) }

    @Test
    fun tilesShowTheCardsInOrder() {
        val view = show("Ikea", "Boulangerie Paul", "Fnac")
        assertEquals(
            listOf("Ikea", "Boulangerie Paul", "Fnac"),
            view.tiles().filter { it.isVisible }.map { it.contentDescription },
        )
        assertTrue(view.tiles().take(3).all { it.hasOnClickListeners() && it.drawable != null })
        assertTrue(view.findViewById<View>(R.id.row_2).isVisible)
        assertFalse(view.findViewById<View>(R.id.row_3).isVisible)
        assertFalse(view.findViewById<View>(R.id.empty).isVisible)
    }

    @Test
    fun withoutCardsItInvitesToAddOne() {
        val view = show()
        assertTrue(view.findViewById<View>(R.id.empty).isVisible)
        assertFalse(view.findViewById<View>(R.id.row_1).isVisible)
    }

    @Test
    fun everyKindOfTileCanBeDrawn() {
        val names = SHOPS.map { it.names.first() } + listOf("Ikea Paul", "Intersport", "X", "Extraordinarilylongshopname")
        names.forEach { name ->
            val tile = drawTile(context, Card(1, name, code))
            val background = tile[tile.width / 2, 12]
            val drawn = (0 until tile.width step 2).any { x -> (40 until tile.height step 2).any { y -> tile[x, y] != background } }
            assertTrue(name, drawn)
        }
        // A picture that has gone missing falls back to the name.
        val missing = drawTile(context, Card(1, "Ikea", code, File("missing")))
        assertNotEquals(0, missing[missing.width / 2, 12])
    }

    @Test
    fun cardOpensViewOnlyAndCountsAsAUse() {
        val store = (context.applicationContext as LoyaltyCardsApplication).store
        val id = runBlocking { store.add("Widget test", code) }
        try {
            ActivityScenario.launch<CardActivity>(CardActivity.intent(context, id)).use {
                rule.waitUntil { store.cards.value?.find { it.id == id }?.uses == 1 }
                rule.onNodeWithText("Widget test").assertIsDisplayed()
                rule.onNodeWithContentDescription(context.getString(R.string.code_description)).assertIsDisplayed()
                rule.onNodeWithContentDescription(context.getString(R.string.more)).assertDoesNotExist()
                it.recreate()
                rule.onNodeWithText("Widget test").assertIsDisplayed()
                assertEquals(1, store.cards.value?.find { card -> card.id == id }?.uses)
            }
        } finally {
            runBlocking { store.delete(id) }
        }
    }
}
