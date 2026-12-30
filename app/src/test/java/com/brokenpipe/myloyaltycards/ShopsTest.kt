package com.brokenpipe.myloyaltycards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopsTest {
    private fun assertLogo(logo: Int, vararg names: String) =
        names.forEach { assertEquals(it, logo, findShop(it)?.logo) }

    @Test
    fun commonSpellingsAreRecognised() {
        assertLogo(R.array.logo_leclerc, "Leclerc", "E.Leclerc", "e leclerc", "E.LECLERC Drive")
        assertLogo(R.array.logo_mrbricolage, "Mr.Bricolage", "Mr Bricolage", "mrbricolage")
        assertLogo(R.array.logo_pointvert, "Point Vert", "Magasin Vert", "Point Vert | Magasin Vert")
        assertLogo(R.array.logo_gemo, "Gémo", "GEMO")
        assertLogo(R.array.logo_geantcasino, "Géant Casino", "Geant")
        assertLogo(R.array.logo_handm, "H&M", "h & m", "HM")
        assertLogo(R.array.logo_mcdonalds, "McDonald's", "McDonald’s", "McDo")
        assertLogo(R.array.logo_ikea, "Ikea", "IKEA Family")
    }

    @Test
    fun mostSpecificShopWins() {
        assertLogo(R.array.logo_aldinord, "Aldi")
        assertLogo(R.array.logo_aldisud, "Aldi Süd")
    }

    @Test
    fun partsOfWordsDoNotMatch() {
        listOf("Zarafa", "Admiral", "Boulangerie Paul", "", "...").forEach { assertNull(it, findShop(it)) }
    }

    @Test
    fun onlyExtraWordsNeedSpellingOut() {
        val ikea = findShop("Ikea")!!
        assertTrue(ikea.isExactly("IKEA"))
        assertFalse(ikea.isExactly("Ikea Paul"))
    }
}
