package com.brokenpipe.myloyaltycards

import androidx.annotation.ArrayRes
import java.text.Normalizer

/** A shop with a built-in logo. [names] are in the form [normalize] returns. */
class Shop(val background: Long, @param:ArrayRes val logo: Int, vararg val names: String)

val SHOPS = listOf(
    Shop(0xFF000000, R.array.logo_adidas, "adidas"),
    Shop(0xFF002157, R.array.logo_airfrance, "air france"),
    Shop(0xFF04ACE6, R.array.logo_albertheijn, "albert heijn"),
    Shop(0xFF2490D7, R.array.logo_aldinord, "aldi", "aldi nord"),
    Shop(0xFF00005F, R.array.logo_aldisud, "aldi sud"),
    Shop(0xFF68A51C, R.array.logo_asda, "asda"),
    Shop(0xFFD6180B, R.array.logo_auchan, "auchan"),
    Shop(0xFF05054B, R.array.logo_boots, "boots"),
    Shop(0xFFFD5300, R.array.logo_boulanger, "boulanger"),
    Shop(0xFFD62300, R.array.logo_burgerking, "burger king"),
    Shop(0xFF003F8A, R.array.logo_carrefour, "carrefour"),
    Shop(0xFF0078D7, R.array.logo_castorama, "castorama"),
    Shop(0xFF272425, R.array.logo_centrakor, "centrakor"),
    Shop(0xFFCF103E, R.array.logo_chupachups, "chupa chups"),
    Shop(0xFFE61845, R.array.logo_cora, "cora"),
    Shop(0xFF1D2C54, R.array.logo_cultura, "cultura"),
    Shop(0xFFEB1B23, R.array.logo_darty, "darty"),
    Shop(0xFF3743BB, R.array.logo_decathlon, "decathlon"),
    Shop(0xFF002878, R.array.logo_dm, "dm"),
    Shop(0xFF1B66B3, R.array.logo_edeka, "edeka"),
    Shop(0xFFE1A925, R.array.logo_fnac, "fnac"),
    Shop(0xFFEC6237, R.array.logo_franprix, "franprix"),
    Shop(0xFF417926, R.array.logo_geantcasino, "geant casino", "geant"),
    Shop(0xFF000000, R.array.logo_gemo, "gemo"),
    Shop(0xFFE50010, R.array.logo_handm, "h m", "h et m", "h and m"),
    Shop(0xFF231F20, R.array.logo_hilton, "hilton"),
    Shop(0xFF0058A3, R.array.logo_ikea, "ikea"),
    Shop(0xFFE2001A, R.array.logo_intermarche, "intermarche"),
    Shop(0xFFE10915, R.array.logo_kaufland, "kaufland"),
    Shop(0xFFF40027, R.array.logo_kfc, "kfc"),
    Shop(0xFF002A54, R.array.logo_kiabi, "kiabi"),
    Shop(0xFFF49000, R.array.logo_leclerc, "leclerc", "e leclerc"),
    Shop(0xFF78BE20, R.array.logo_leroymerlin, "leroy merlin"),
    Shop(0xFF0050AA, R.array.logo_lidl, "lidl"),
    Shop(0xFFA70023, R.array.logo_marriott, "marriott"),
    Shop(0xFFDB0007, R.array.logo_mcdonalds, "mcdonalds", "mcdonald", "mcdo"),
    Shop(0xFFDF0000, R.array.logo_mediamarkt, "media markt"),
    Shop(0xFFFB1911, R.array.logo_monoprix, "monoprix"),
    Shop(0xFFDD0D0D, R.array.logo_mrbricolage, "mr bricolage", "monsieur bricolage"),
    Shop(0xFFCF0A2C, R.array.logo_newbalance, "new balance"),
    Shop(0xFF111111, R.array.logo_nike, "nike"),
    Shop(0xFF3E4E49, R.array.logo_pointvert, "point vert", "magasin vert"),
    Shop(0xFF242B2F, R.array.logo_puma, "puma"),
    Shop(0xFFE41D1B, R.array.logo_reebok, "reebok"),
    Shop(0xFFCC071E, R.array.logo_rewe, "rewe"),
    Shop(0xFFC3002D, R.array.logo_rossmann, "rossmann"),
    Shop(0xFFEB680B, R.array.logo_saturn, "saturn"),
    Shop(0xFFFFD500, R.array.logo_shell, "shell"),
    Shop(0xFFCA0939, R.array.logo_sncf, "sncf"),
    Shop(0xFF006241, R.array.logo_starbucks, "starbucks"),
    Shop(0xFF38096C, R.array.logo_tacobell, "taco bell"),
    Shop(0xFFCC0000, R.array.logo_target, "target"),
    Shop(0xFF00539F, R.array.logo_tesco, "tesco"),
    Shop(0xFF000000, R.array.logo_thenorthface, "north face"),
    Shop(0xFF1D1D1D, R.array.logo_underarmour, "under armour"),
    Shop(0xFFFF0000, R.array.logo_uniqlo, "uniqlo"),
    Shop(0xFFFF6900, R.array.logo_zalando, "zalando"),
    Shop(0xFF000000, R.array.logo_zara, "zara"),
)

/** The shop a card name refers to, preferring the most specific match, or null. */
fun findShop(cardName: String): Shop? {
    val name = normalize(cardName)
    return SHOPS
        .flatMap { shop -> shop.names.map { it to shop } }
        .filter { (alias, _) -> " $alias " in " $name " || alias.squash() == name.squash() }
        .maxByOrNull { (alias, _) -> alias.length }
        ?.second
}

/** True if [cardName] says no more than the logo does, unlike "Ikea Family" or "Ikea Paul". */
fun Shop.isExactly(cardName: String): Boolean =
    names.any { it.squash() == normalize(cardName).squash() }

/** Lower case words without accents or punctuation, so "E.Leclerc" becomes "e leclerc". */
internal fun normalize(name: String): String =
    Normalizer.normalize(name, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+|['\u2019]"), "")
        .lowercase()
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()

private fun String.squash() = replace(" ", "")
