package com.brokenpipe.myloyaltycards

import android.graphics.Bitmap
import android.net.Uri
import android.view.WindowManager.LayoutParams
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.zxing.BarcodeFormat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class AppTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val store =
        CardStore(InstrumentationRegistry.getInstrumentation().targetContext, databaseName = null)

    @After
    fun tearDown() = store.close()

    private fun text(@StringRes id: Int, vararg args: Any) = rule.activity.getString(id, *args)

    private fun start(vararg names: String) {
        runBlocking {
            store.load()
            names.forEach { store.add(it, ScannedCode(NUMBER, BarcodeFormat.EAN_13)) }
        }
        rule.setContent { LoyaltyCardsApp(store) }
    }

    private fun openMenuItem(@StringRes item: Int) {
        rule.onNodeWithContentDescription(text(R.string.more)).performClick()
        rule.onNodeWithText(text(item)).performClick()
    }

    private fun brightness() = rule.runOnIdle { rule.activity.window.attributes.screenBrightness }

    private fun keepsScreenOn() = rule.runOnIdle {
        rule.activity.window.attributes.flags and LayoutParams.FLAG_KEEP_SCREEN_ON != 0
    }

    @Test
    fun emptyListInvitesToScan() {
        start()
        rule.onNodeWithText(text(R.string.list_empty)).assertIsDisplayed()
    }

    @Test
    fun tappingACardShowsItsCode() {
        start("Ikea", "Decathlon")
        rule.onNodeWithContentDescription("Ikea").performClick()
        rule.onNodeWithContentDescription(text(R.string.code_description)).assertIsDisplayed()
        rule.onNodeWithText(NUMBER).assertIsDisplayed()
        rule.onNodeWithContentDescription("Decathlon").assertDoesNotExist()
    }

    @Test
    fun openingACardCountsAsAUse() {
        start("Ikea", "Decathlon")
        rule.onNodeWithContentDescription("Ikea").performClick()
        rule.waitUntil { store.cards.value?.find { it.name == "Ikea" }?.uses == 1 }
        assertEquals(0, store.cards.value?.find { it.name == "Decathlon" }?.uses)
    }

    @Test
    fun similarCardsCanBeToldApart() {
        start("Ikea", "Ikea Paul")
        rule.onNodeWithContentDescription("Ikea Paul").performClick()
        rule.onNodeWithText("Ikea Paul").assertIsDisplayed()
    }

    @Test
    fun everyLogoCanBeDrawn() {
        val shop = mutableStateOf(SHOPS.first())
        val code = ScannedCode(NUMBER, BarcodeFormat.EAN_13)
        rule.setContent { CardTile(Card(1, shop.value.names.first(), code), onClick = {}) }
        SHOPS.forEach {
            assertEquals(it.logo, findShop(it.names.first())?.logo)
            shop.value = it
            rule.onNodeWithContentDescription(it.names.first()).assertIsDisplayed()
        }
    }

    @Test
    fun pictureCanBeRemoved() {
        start("Ikea")
        val image = File(rule.activity.cacheDir, "logo.png")
        image.outputStream().use {
            Bitmap.createBitmap(30, 20, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        runBlocking { store.setPicture(store.cards.value!!.single().id, Uri.fromFile(image)) }
        rule.onNodeWithContentDescription("Ikea").performClick()
        openMenuItem(R.string.remove_picture)
        rule.waitUntil { store.cards.value?.single()?.picture == null }
        rule.onNodeWithContentDescription(text(R.string.more)).performClick()
        rule.onNodeWithText(text(R.string.change_picture)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.remove_picture)).assertDoesNotExist()
    }

    @Test
    fun cardCanBeRenamedButNotToBlank() {
        start("Ikea")
        rule.onNodeWithContentDescription("Ikea").performClick()
        openMenuItem(R.string.rename)
        rule.onNode(hasSetTextAction()).performTextReplacement("   ")
        rule.onNodeWithText(text(R.string.save)).assertIsNotEnabled()
        rule.onNode(hasSetTextAction()).performTextReplacement(" IKEA Family ")
        rule.onNodeWithText(text(R.string.save)).performClick()
        rule.waitUntil { store.cards.value?.single()?.name == "IKEA Family" }
        rule.onNodeWithText("IKEA Family").assertIsDisplayed()
    }

    @Test
    fun deletingAsksFirst() {
        start("Ikea")
        rule.onNodeWithContentDescription("Ikea").performClick()
        openMenuItem(R.string.delete)
        rule.onNodeWithText(text(R.string.delete_title, "Ikea")).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.cancel)).performClick()
        assertEquals(1, store.cards.value?.size)

        openMenuItem(R.string.delete)
        rule.onNodeWithText(text(R.string.delete)).performClick()
        rule.waitUntil { store.cards.value?.isEmpty() == true }
        rule.onNodeWithText(text(R.string.list_empty)).assertIsDisplayed()
    }

    @Test
    fun screenIsBrightAndAwakeOnlyOnACard() {
        start("Ikea")
        rule.onNodeWithContentDescription("Ikea").performClick()
        assertEquals(LayoutParams.BRIGHTNESS_OVERRIDE_FULL, brightness())
        assertTrue(keepsScreenOn())
        rule.onNodeWithContentDescription(text(R.string.back)).performClick()
        assertEquals(LayoutParams.BRIGHTNESS_OVERRIDE_NONE, brightness())
        assertFalse(keepsScreenOn())
    }

    private companion object {
        const val NUMBER = "2612345678905"
    }
}
