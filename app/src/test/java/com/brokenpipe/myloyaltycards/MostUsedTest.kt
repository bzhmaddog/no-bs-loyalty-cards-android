package com.brokenpipe.myloyaltycards

import com.google.zxing.BarcodeFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class MostUsedTest {
    private fun card(name: String, uses: Int) =
        Card(name.hashCode().toLong(), name, ScannedCode("1", BarcodeFormat.CODE_128), uses = uses)

    @Test
    fun mostUsedComeFirstAndTiesKeepTheirOrder() {
        val cards = listOf(card("Aldi", 0), card("Cora", 2), card("Fnac", 0), card("Ikea", 5), card("Lidl", 2))
        assertEquals(listOf("Ikea", "Cora", "Lidl", "Aldi"), mostUsed(cards, 4).map { it.name })
        assertEquals(5, mostUsed(cards, 6).size)
    }
}
