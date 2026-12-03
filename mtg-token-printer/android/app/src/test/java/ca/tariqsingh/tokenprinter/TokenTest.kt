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

    @Test
    fun blankKeepsThePrintedValue() {
        assertEquals("3/*", ooze.withPt("3", "").pt)
        assertEquals("*/*", ooze.withPt("", "").pt)
    }
}
