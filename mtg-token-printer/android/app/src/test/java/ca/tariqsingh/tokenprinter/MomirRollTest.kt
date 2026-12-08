package ca.tariqsingh.tokenprinter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MomirRollTest {
    private val bears = Token(id = "b", name = "Grizzly Bears", typeLine = "Token Creature — Bear", power = "2", toughness = "2",
        thumbUrl = "https://cards.scryfall.io/small/front/a/b/b.jpg", artUrl = "https://cards.scryfall.io/art_crop/front/a/b/b.jpg?1")

    @Test
    fun historyKeepsEverythingAcrossASave() {
        val rolls = listOf(MomirRoll(bears, 2, 4, 1_000L), MomirRoll(bears.copy(id = "c"), 3, null, 2_000L))
        assertEquals(rolls, MomirRoll.listFromJson(MomirRoll.listToJson(rolls)))
    }

    @Test
    fun historyIsCappedAndSurvivesJunk() {
        val many = List(MomirRoll.MAX + 5) { MomirRoll(bears, it, null, it.toLong()) }
        val kept = MomirRoll.listFromJson(MomirRoll.listToJson(many))
        assertEquals(MomirRoll.MAX, kept.size)
        assertEquals(0, kept.first().manaValue)
        assertEquals(emptyList<MomirRoll>(), MomirRoll.listFromJson("not json"))
        assertEquals(1, MomirRoll.listFromJson("[{\"nope\":1}," + MomirRoll(bears, 1, null, 0).toJson() + "]").size)
    }

    @Test
    fun details() {
        assertEquals("MV 3 · turn 4", MomirRoll(bears, 3, 4, 0).details)
        assertEquals("MV 3", MomirRoll(bears, 3, null, 0).details)
    }

    @Test
    fun colorImageIsTheNormalSizeOfTheArtLink() {
        assertEquals("https://cards.scryfall.io/normal/front/a/b/b.jpg?1", bears.colorUrl)
        assertNull(bears.copy(artUrl = null).colorUrl)
        assertNull(bears.copy(artUrl = "https://example.com/x.jpg").colorUrl)
    }
}
