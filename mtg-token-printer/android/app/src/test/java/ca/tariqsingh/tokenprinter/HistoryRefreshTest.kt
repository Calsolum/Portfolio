package ca.tariqsingh.tokenprinter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Refresh history: fill in only what's missing, re-applying the copy-maker's colour changes. */
class HistoryRefreshTest {
    // What Scryfall returns now.
    private val elvesCard = Token(id = "abc", name = "Llanowar Elves", typeLine = "Creature — Elf Druid", power = "1", toughness = "1",
        artist = "Someone", thumbUrl = "t", artUrl = "a", colors = listOf("G"))
    private val delverCard = Token(id = "dlv", name = "Delver of Secrets", typeLine = "Creature — Human Wizard", colors = listOf("U"),
        back = Token(id = "dlv", name = "Insectile Aberration", typeLine = "Creature — Human Insect", colors = listOf("U")))

    // What was saved before 2.13: no colours.
    private fun saved(t: Token) = t.copy(colors = null, back = t.back?.copy(colors = null))

    @Test
    fun sources() {
        assertEquals(null to "abc", HistoryRefresh.source("abc"))
        assertEquals(CopyRule.BALLOON to "abc", HistoryRefresh.source("balloon:abc"))
        assertEquals(CopyRule.MOMIR to "abc", HistoryRefresh.source("momir:abc"))
        assertNull(HistoryRefresh.source(null))
        assertNull(HistoryRefresh.source("nosuchmaker:abc"))
    }

    @Test
    fun aPlainTokenGetsItsColors() {
        val old = saved(elvesCard)
        assertTrue(HistoryRefresh.needsRefresh(old))
        assertEquals(elvesCard, HistoryRefresh.refresh(old, elvesCard))
    }

    @Test
    fun copiesGetTheirCopyMakersColors() {
        val balloon = saved(CopyRule.BALLOON.copy(elvesCard))
        assertEquals("abc", HistoryRefresh.scryfallId(balloon))
        assertEquals(listOf("R", "G"), HistoryRefresh.refresh(balloon, elvesCard).colors)
        val preston = saved(CopyRule.PRESTON.copy(elvesCard))
        assertEquals(listOf("W"), HistoryRefresh.refresh(preston, elvesCard).colors)
        val momir = saved(MomirGame.token(elvesCard, 4))
        val refreshed = HistoryRefresh.refresh(momir, elvesCard)
        assertEquals(listOf("G"), refreshed.colors)
        assertEquals("Momir · turn 4", refreshed.setName)
    }

    @Test
    fun whatWasSetIsKept() {
        // An edited P/T, a Balloon's 1/1 and text, and colours already there all stay.
        val edited = saved(elvesCard).withPt("5", "6").copy(text = "Edited")
        val out = HistoryRefresh.refresh(edited, elvesCard)
        assertEquals("5/6", out.pt)
        assertEquals("Edited", out.text)
        assertEquals("balloon:abc", HistoryRefresh.refresh(saved(CopyRule.BALLOON.copy(elvesCard)), elvesCard).id)
        val already = elvesCard.copy(colors = listOf("W"))
        assertFalse(HistoryRefresh.needsRefresh(already))
        assertEquals(listOf("W"), HistoryRefresh.refresh(already, elvesCard).colors)
    }

    @Test
    fun bothSidesAndAPrintedBackSide() {
        val out = HistoryRefresh.refresh(saved(delverCard), delverCard)
        assertEquals(listOf("U"), out.colors)
        assertEquals(listOf("U"), out.back!!.colors)
        // Printed with the back up: matched by name.
        val flipped = HistoryRefresh.refresh(saved(delverCard).flipped(), delverCard.copy(back = delverCard.back!!.copy(colors = listOf("B"))))
        assertEquals("Insectile Aberration", flipped.name)
        assertEquals(listOf("B"), flipped.colors)
        assertEquals(listOf("U"), flipped.back!!.colors)
    }

    @Test
    fun missingArtIsFilledIn() {
        val out = HistoryRefresh.refresh(saved(elvesCard).copy(artUrl = null, thumbUrl = null, artist = ""), elvesCard)
        assertEquals("a", out.artUrl)
        assertEquals("t", out.thumbUrl)
        assertEquals("Someone", out.artist)
    }

    @Test
    fun makeYourOwnTokensAreLeftAlone() {
        val custom = Token(id = null, name = "Bear", typeLine = "Token Creature — Bear")
        assertFalse(HistoryRefresh.needsRefresh(custom))
        assertNull(HistoryRefresh.scryfallId(custom))
    }

    @Test
    fun resultMessages() {
        assertEquals("Updated 38. Couldn't find 2 on Scryfall.", HistoryRefresh.Result(38, 2, 0).message)
        assertEquals("Updated 3. 1 made-your-own token stays as it is.", HistoryRefresh.Result(3, 0, 1).message)
        assertEquals("Everything was already up to date.", HistoryRefresh.Result(0, 0, 0).message)
    }
}
