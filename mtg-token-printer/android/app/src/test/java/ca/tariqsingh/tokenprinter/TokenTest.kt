package ca.tariqsingh.tokenprinter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TokenTest {
    private val ooze = Token(id = "o", name = "Ooze", typeLine = "Token Creature — Ooze", text = "", power = "*", toughness = "*", artist = "")

    @Test
    fun variablePt() {
        assertTrue(ooze.variablePt)
        assertTrue(ooze.copy(power = "1+*", toughness = "1+*").variablePt)
        assertTrue(ooze.copy(power = "X", toughness = "X").variablePt)
        assertTrue(ooze.copy(power = "2", toughness = "*").variablePt)
        assertFalse(ooze.copy(power = "2", toughness = "2").variablePt)
        assertFalse(ooze.copy(power = "0", toughness = "-1").variablePt)
        assertFalse(ooze.copy(power = null, toughness = null).variablePt)
    }

    @Test
    fun withPtFillsInNumbers() {
        val made = ooze.withPt("4", " 5 ")
        assertEquals("4/5", made.pt)
        assertFalse(made.variablePt)
        assertEquals(ooze.name, made.name)
        assertEquals(ooze.text, made.text)
    }

    /** The app saves the open token and each tab's results as JSON, so a round trip must keep everything. */
    @Test
    fun jsonRoundTrip() {
        val full = ooze.copy(setName = "Set", thumbUrl = "https://example.com/t.jpg", artUrl = "https://example.com/a.jpg", artist = "Someone")
        assertEquals(full, Token.fromJson(org.json.JSONObject(full.toJson().toString())))
        val bare = Token(id = null, name = "Custom", typeLine = "Token Creature — Bear")
        assertEquals(bare, Token.fromJson(org.json.JSONObject(bare.toJson().toString())))
    }

    @Test
    fun blankKeepsThePrintedValue() {
        assertEquals("3/*", ooze.withPt("3", "").pt)
        assertEquals("*/*", ooze.withPt("", "").pt)
    }
}
