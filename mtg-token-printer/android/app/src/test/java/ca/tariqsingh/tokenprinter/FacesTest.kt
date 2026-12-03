package ca.tariqsingh.tokenprinter

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Double-faced cards and tokens, from real Scryfall JSON (trimmed) in test resources. */
class FacesTest {
    private fun card(name: String) =
        Scryfall.summarize(JSONObject(javaClass.getResource("/scryfall/$name.json")!!.readText()))

    @Test
    fun transformCreatureHasBothSides() {
        val delver = card("transform_delver")
        assertEquals("Delver of Secrets", delver.name)
        assertEquals("1/1", delver.pt)
        assertTrue(delver.artUrl!!.contains("/front/"))
        val back = delver.back!!
        assertEquals("Insectile Aberration", back.name)
        assertEquals("Creature — Human Insect", back.typeLine)
        assertEquals("Flying", back.text)
        assertEquals("3/2", back.pt)
        assertTrue(back.artUrl!!.contains("/back/"))
        assertEquals(delver.id, back.id)
    }

    @Test
    fun modalDfcBackCanBeAPlaneswalker() {
        val valki = card("mdfc_valki")
        assertEquals("Valki, God of Lies", valki.name)
        assertEquals("2/1", valki.pt)
        val tibalt = valki.back!!
        assertEquals("Tibalt, Cosmic Impostor", tibalt.name)
        assertEquals("Legendary Planeswalker — Tibalt", tibalt.typeLine)
        assertNull(tibalt.pt)
    }

    @Test
    fun doubleFacedToken() {
        val incubator = card("dfc_token_incubator")
        assertEquals("Incubator", incubator.name)
        assertEquals("{2}: Transform this artifact.", incubator.text)
        assertNull(incubator.pt)
        assertEquals("Phyrexian", incubator.back!!.name)
        assertEquals("0/0", incubator.back!!.pt)
        assertEquals("", incubator.back!!.text)
    }

    @Test
    fun singleFacedCardHasNoBack() {
        val bears = card("single_bears")
        assertEquals("Grizzly Bears", bears.name)
        assertNull(bears.back)
    }

    @Test
    fun flippingSwapsSidesAndBack() {
        val delver = card("transform_delver")
        val flipped = delver.flipped()
        assertEquals("Insectile Aberration", flipped.name)
        assertEquals("Delver of Secrets", flipped.back!!.name)
        assertNull(flipped.back!!.back)
        assertEquals(delver, flipped.flipped())
        val bears = card("single_bears")
        assertEquals(bears, bears.flipped())
    }

    @Test
    fun printedSideIsRememberedWithItsOtherSide() {
        val flipped = card("transform_delver").flipped().withPt("4", "3")
        val saved = Token.fromJson(JSONObject(flipped.toJson().toString()))
        assertEquals(flipped, saved)
        assertEquals("Insectile Aberration", saved.name)
        assertEquals("Delver of Secrets", saved.back!!.name)
    }

    @Test
    fun copiesKeepBothSides() {
        val copy = CopyRule.RATADRABIK.copy(card("mdfc_valki"))
        assertEquals("Token Creature — God Zombie", copy.typeLine)
        assertEquals("2/2", copy.pt)
        // Tibalt stops being legendary and stays a planeswalker, so no P/T box.
        assertEquals("Token Planeswalker — Tibalt Zombie", copy.back!!.typeLine)
        assertNull(copy.back!!.pt)
        val balloon = CopyRule.BALLOON.copy(card("transform_delver")).flipped()
        assertEquals("Insectile Aberration", balloon.name)
        assertEquals("1/1", balloon.pt)
    }
}
