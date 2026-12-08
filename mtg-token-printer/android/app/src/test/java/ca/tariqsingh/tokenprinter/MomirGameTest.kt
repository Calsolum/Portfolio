package ca.tariqsingh.tokenprinter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MomirGameTest {
    @Test
    fun turnsCountUpAndStayInRange() {
        assertEquals(2, MomirGame.next(1))
        assertEquals(MomirGame.MAX_TURN, MomirGame.next(MomirGame.MAX_TURN))
        assertEquals(1, MomirGame.clampTurn(0))
        assertEquals(1, MomirGame.clampTurn(-5))
        assertEquals(12, MomirGame.clampTurn(12))
    }

    @Test
    fun manaValueFollowsTheTurnUpTo16() {
        assertEquals(1, MomirGame.manaValueFor(1))
        assertEquals(4, MomirGame.manaValueFor(4))
        assertEquals(16, MomirGame.manaValueFor(16))
        assertEquals(16, MomirGame.manaValueFor(25))
    }

    @Test
    fun commanderModeOnlyRollsCommanderLegalCreatures() {
        assertEquals("t:creature mv=4 game:paper -is:funny legal:commander", MomirGame.query(4, commander = true))
        assertEquals("t:creature mv=4 game:paper -is:funny", MomirGame.query(4, commander = false))
    }

    @Test
    fun allCardsDropsEveryLimit() {
        assertEquals("t:creature mv=4 -is:token", MomirGame.query(4, commander = true, allCards = true))
        assertEquals("t:creature mv=4 -is:token", MomirGame.query(4, commander = false, allCards = true))
    }

    @Test
    fun copyTargetsLeaveOutDigitalUnlessAllCards() {
        assertEquals("t:artifact -is:digital (altar)", copyQuery(CopyRule.MIRRORWORKS, "altar", allCards = false))
        assertEquals("t:artifact (altar)", copyQuery(CopyRule.MIRRORWORKS, "altar", allCards = true))
    }

    @Test
    fun tokensRememberTheTurn() {
        val creature = Token(id = "c", name = "Grizzly Bears", typeLine = "Creature — Bear", power = "2", toughness = "2", setName = "Alpha",
            back = Token(id = "c", name = "Back", typeLine = "Creature — Bear"))
        val made = MomirGame.token(creature, 4)
        assertEquals("Momir · turn 4", made.setName)
        assertEquals("Momir · turn 4", made.back!!.setName)
        assertEquals("Token Creature — Bear", made.typeLine)
        assertEquals("Momir", MomirGame.token(creature, null).setName)
        assertTrue(made.id!!.startsWith("momir:"))
    }
}
