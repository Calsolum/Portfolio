package ca.tariqsingh.tokenprinter

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The colours printed on the label: from Scryfall, after a copy-maker's changes, and as symbols and words. */
class ColorsTest {
    private val elves = Token(id = "e", name = "Llanowar Elves", typeLine = "Creature — Elf Druid", power = "1", toughness = "1", colors = listOf("G"))

    @Test
    fun symbolsAndWords() {
        assertEquals(listOf("G"), ManaColors.symbols(listOf("G")))
        assertEquals(listOf("W", "U"), ManaColors.symbols(listOf("U", "W")))
        assertEquals(listOf("C"), ManaColors.symbols(emptyList()))
        assertEquals("Green", ManaColors.words(listOf("G")))
        assertEquals("White/Blue", ManaColors.words(listOf("U", "W")))
        assertEquals("Colorless", ManaColors.words(emptyList()))
        assertEquals("White/Blue/Black/Red/Green", ManaColors.words(listOf("G", "R", "B", "U", "W")))
        assertEquals(listOf("B", "R"), ManaColors.normalize(listOf("r", "B", "R", "x")))
    }

    @Test
    fun scryfallColorsPerFace() {
        val delver = JSONObject(
            """{"id":"d","name":"Delver of Secrets // Insectile Aberration","layout":"transform","colors":null,
               "card_faces":[{"name":"Delver of Secrets","type_line":"Creature — Human Wizard","colors":["U"]},
                             {"name":"Insectile Aberration","type_line":"Creature — Human Insect","colors":["U"]}]}""",
        )
        val token = Scryfall.summarize(delver)
        assertEquals(listOf("U"), token.colors)
        assertEquals(listOf("U"), token.back!!.colors)
        val treasure = Scryfall.summarize(JSONObject("""{"id":"t","name":"Treasure","type_line":"Token Artifact — Treasure","colors":[]}"""))
        assertEquals(emptyList<String>(), treasure.colors)
        val goblin = Scryfall.summarize(JSONObject("""{"id":"g","name":"Goblin","type_line":"Token Creature — Goblin","colors":["R"]}"""))
        assertEquals(listOf("R"), goblin.colors)
        assertNull(Scryfall.summarize(JSONObject("""{"id":"x","name":"Old","type_line":"Token"}""")).colors)
    }

    @Test
    fun copyMakersChangeColorsAsTheirTextSays() {
        assertEquals(listOf("R", "G"), CopyRule.BALLOON.copy(elves).colors) // red in addition
        assertEquals(listOf("W"), CopyRule.PRESTON.copy(elves).colors) // a white Illusion
        assertEquals(listOf("B", "G"), CopyRule.RATADRABIK.copy(elves).colors) // black in addition
        assertEquals(listOf("B"), CopyRule.SCARAB_GOD.copy(elves).colors)
        assertEquals(listOf("W"), CopyRule.KAYA.copy(elves).colors)
        assertEquals(listOf("G"), CopyRule.CROAKING_COUNTERPART.copy(elves.copy(colors = listOf("U"))).colors)
        assertEquals(listOf("B"), CopyRule.SAURON.copy(elves).colors)
        assertEquals(listOf("B", "G"), CopyRule.GRIST.copy(elves.copy(colors = listOf("W"))).colors)
        assertEquals(listOf("B"), CopyRule.ARDYN.copy(elves).colors)
        // No colour named: the copy keeps the card's.
        assertEquals(listOf("G"), CopyRule.BRENARD.copy(elves).colors)
        assertEquals(listOf("G"), CopyRule.KIKI_JIKI.copy(elves).colors)
        assertEquals(listOf("G"), CopyRule.MOMIR.copy(elves).colors)
        assertEquals(emptyList<String>(), CopyRule.URZA.copy(elves.copy(typeLine = "Artifact", colors = emptyList())).colors)
        // Unknown stays unknown, unless the copy names its colours.
        assertNull(CopyRule.BALLOON.copy(elves.copy(colors = null)).colors)
        assertEquals(listOf("W"), CopyRule.PRESTON.copy(elves.copy(colors = null)).colors)
    }

    @Test
    fun bothSidesOfACopyGetTheirColors() {
        val front = elves.copy(colors = listOf("U"), back = elves.copy(name = "Back", colors = listOf("B")))
        val copy = CopyRule.BALLOON.copy(front)
        assertEquals(listOf("U", "R"), copy.colors)
        assertEquals(listOf("B", "R"), copy.back!!.colors)
    }

    @Test
    fun colorsAreSavedWithTheToken() {
        for (colors in listOf(listOf("W", "G"), emptyList(), null)) {
            val t = elves.copy(colors = colors)
            assertEquals(t, Token.fromJson(JSONObject(t.toJson().toString())))
        }
    }

    @Test
    fun whenTheLabelShowsColors() {
        assertEquals(listOf("G"), LabelRenderer.colorsToShow(elves, showColor = true))
        assertNull(LabelRenderer.colorsToShow(elves, showColor = false))
        assertNull(LabelRenderer.colorsToShow(elves.copy(colors = null), showColor = true))
        assertNull(LabelRenderer.colorsToShow(elves.copy(typeLine = "Emblem — Elspeth", colors = emptyList()), showColor = true))
    }
}
