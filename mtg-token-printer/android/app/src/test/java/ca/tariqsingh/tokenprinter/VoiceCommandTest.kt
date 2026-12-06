package ca.tariqsingh.tokenprinter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceCommandTest {
    private fun parse(s: String) = VoiceCommand.parse(s)

    @Test
    fun plainTokens() {
        assertEquals(VoiceCommand(1, "treasure"), parse("Treasure"))
        assertEquals(VoiceCommand(2, "goblin"), parse("two goblins"))
        assertEquals(VoiceCommand(3, "zombie"), parse("3 zombie tokens"))
        assertEquals(VoiceCommand(1, "elf warrior"), parse("an elf warrior"))
        assertEquals(VoiceCommand(4, "wolf"), parse("Print four wolves."))
        // A plain copy: the bubble tries tokens first, so this still finds Clue tokens.
        assertEquals(VoiceCommand(2, "clues", CopyRule.TOKEN_COPY), parse("make me 2 copies of clues"))
    }

    @Test
    fun countIsClamped() {
        assertEquals(VoiceCommand(10, "soldier"), parse("40 soldiers"))
        assertEquals(VoiceCommand(1, "soldier"), parse("0 soldiers"))
    }

    @Test
    fun balloonCopies() {
        assertEquals(VoiceCommand(1, "llanowar elves", CopyRule.BALLOON), parse("balloon llanowar elves"))
        assertEquals(VoiceCommand(1, "llanowar elves", CopyRule.BALLOON), parse("Balloon copy of Llanowar Elves"))
        assertEquals(VoiceCommand(2, "grizzly bears", CopyRule.BALLOON), parse("two balloon copies of grizzly bears"))
        assertEquals(VoiceCommand(2, "grizzly bears", CopyRule.BALLOON), parse("jolly balloon man two grizzly bears"))
    }

    @Test
    fun brenardCopies() {
        assertEquals(VoiceCommand(1, "grizzly bears", CopyRule.BRENARD), parse("Brenard grizzly bears"))
        assertEquals(VoiceCommand(3, "grizzly bears", CopyRule.BRENARD), parse("print three food copies of grizzly bears"))
        assertEquals(VoiceCommand(1, "sol ring", CopyRule.BRENARD), parse("food golem copy of sol ring"))
    }

    @Test
    fun prestonCopies() {
        assertEquals(VoiceCommand(1, "llanowar elves", CopyRule.PRESTON), parse("Preston llanowar elves"))
        assertEquals(VoiceCommand(2, "grizzly bears", CopyRule.PRESTON), parse("two illusion copies of grizzly bears"))
        assertEquals(VoiceCommand(1, "sol ring", CopyRule.PRESTON), parse("preston the vanisher copy of sol ring"))
        assertEquals(VoiceCommand(1, "illusion"), parse("illusion"))
    }

    @Test
    fun otherCopyMakers() {
        assertEquals(VoiceCommand(1, "sheoldred", CopyRule.RATADRABIK), parse("Ratadrabik Sheoldred"))
        assertEquals(VoiceCommand(1, "sheoldred", CopyRule.RATADRABIK), parse("ratadrabik of urborg copy of sheoldred"))
        assertEquals(VoiceCommand(2, "pestermite", CopyRule.KIKI_JIKI), parse("two kiki jiki copies of pestermite"))
        assertEquals(VoiceCommand(1, "grave titan", CopyRule.SCARAB_GOD), parse("scarab god grave titan"))
        assertEquals(VoiceCommand(1, "grave titan", CopyRule.NIGHTMARE_SHEPHERD), parse("nightmare shepherd grave titan"))
        assertEquals(VoiceCommand(1, "solemn simulacrum", CopyRule.HELM), parse("helm of the host solemn simulacrum"))
        assertEquals(VoiceCommand(1, "llanowar elves", CopyRule.ZINNIA), parse("zinnia llanowar elves"))
        assertEquals(VoiceCommand(2, "grizzly bears", CopyRule.ZINNIA), parse("two offspring copies of grizzly bears"))
    }

    @Test
    fun copyMakerNamesDontSwallowOtherSearches() {
        assertEquals(VoiceCommand(1, "nightmare horror"), parse("nightmare horror"))
        assertEquals(VoiceCommand(1, "chandra", emblem = true), parse("chandra emblem"))
        assertEquals(VoiceCommand(1, "kaya", emblem = true), parse("kaya emblem"))
        assertEquals(VoiceCommand(1, "zombie"), parse("zombie"))
    }

    @Test
    fun backSides() {
        assertEquals(VoiceCommand(1, "delver of secret", back = true), parse("back side of delver of secrets"))
        assertEquals(VoiceCommand(1, "delver of secret", back = true), parse("delver of secrets back"))
        assertEquals(VoiceCommand(2, "incubator", back = true), parse("two incubators flipped"))
        assertEquals(VoiceCommand(1, "valki god of lies", CopyRule.RATADRABIK, back = true), parse("the back of ratadrabik valki god of lies"))
        assertEquals(VoiceCommand(1, "delver of secret"), parse("delver of secrets"))
    }

    @Test
    fun commanderMomirTurns() {
        assertEquals(VoiceCommand(1, "", turn = VoiceCommand.TurnAction.NEXT), parse("Next turn"))
        assertEquals(VoiceCommand(1, "", turn = VoiceCommand.TurnAction.NEXT), parse("pass the turn"))
        assertEquals(VoiceCommand(1, "", turn = VoiceCommand.TurnAction.RESET), parse("reset turns"))
        assertEquals(VoiceCommand(1, "", turn = VoiceCommand.TurnAction.RESET), parse("new game"))
        assertEquals(VoiceCommand(1, "", momir = VoiceCommand.MOMIR_THIS_TURN), parse("Momir"))
        assertEquals(VoiceCommand(1, "", momir = VoiceCommand.MOMIR_THIS_TURN), parse("momir vig"))
        assertEquals(VoiceCommand(1, "", momir = 5), parse("momir 5"))
    }

    @Test
    fun bareTokenNamesStayTokenSearches() {
        assertEquals(VoiceCommand(2, "food"), parse("two food"))
        assertEquals(VoiceCommand(1, "food golem"), parse("food golem"))
        assertEquals(VoiceCommand(1, "balloon"), parse("balloon tokens"))
    }

    @Test
    fun emblems() {
        assertEquals(VoiceCommand(1, "elspeth", emblem = true), parse("emblem elspeth"))
        assertEquals(VoiceCommand(1, "elspeth", emblem = true), parse("Elspeth emblem"))
        assertEquals(VoiceCommand(2, "elspeth", emblem = true), parse("two Elspeth emblems"))
        assertEquals(VoiceCommand(1, "elspeth", emblem = true), parse("print elspeth's emblem"))
        // Scryfall finds "Elspeth, Sun's Champion Emblem" from "elspeth sun champion" too.
        assertEquals(VoiceCommand(1, "elspeth sun champion", emblem = true), parse("the emblem of Elspeth, Sun's Champion"))
        // Plural planeswalker names aren't made singular like token searches.
        assertEquals(VoiceCommand(1, "jace beleren", emblem = true), parse("jace beleren emblem"))
    }

    @Test
    fun momir() {
        assertEquals(VoiceCommand(1, "", momir = 3), parse("momir 3"))
        assertEquals(VoiceCommand(1, "", momir = 3), parse("Momir three"))
        assertEquals(VoiceCommand(1, "", momir = 5), parse("momir vig x equals 5"))
        assertEquals(VoiceCommand(1, "", momir = 0), parse("momir zero"))
        assertEquals(VoiceCommand(1, "", momir = 16), parse("momir 40"))
        assertNull(parse("momir banana"))
    }

    @Test
    fun powerAndToughness() {
        assertEquals(VoiceCommand(2, "ooze", power = "4", toughness = "4"), parse("two 4/4 oozes"))
        assertEquals(VoiceCommand(1, "ooze", power = "4", toughness = "4"), parse("ooze 4/4"))
        assertEquals(VoiceCommand(1, "ooze", power = "3", toughness = "5"), parse("ooze 3 by 5"))
        assertEquals(VoiceCommand(1, "elemental", power = "2", toughness = "2"), parse("print a 2 slash 2 elemental token"))
        assertEquals(VoiceCommand(3, "goblin"), parse("3 goblins"))
    }

    @Test
    fun nothingToSearch() {
        assertNull(parse(""))
        assertNull(parse("print"))
        assertNull(parse("tokens"))
    }

    @Test
    fun singular() {
        assertEquals("goblin", VoiceCommand.singular("goblins"))
        assertEquals("elf", VoiceCommand.singular("elves"))
        assertEquals("dwarf", VoiceCommand.singular("dwarves"))
        assertEquals("glass", VoiceCommand.singular("glass"))
        assertEquals("ox", VoiceCommand.singular("ox"))
    }

    @Test
    fun artifactCopies() {
        val altar = "ashnod's altar"
        assertEquals(VoiceCommand(1, altar, CopyRule.TOKEN_COPY), parse("copy of Ashnod's Altar"))
        assertEquals(VoiceCommand(1, altar, CopyRule.TOKEN_COPY), parse("make a token copy of ashnod's altar"))
        assertEquals(VoiceCommand(2, altar, CopyRule.TOKEN_COPY), parse("two copies of ashnod's altar"))
        assertEquals(VoiceCommand(1, altar, CopyRule.MIRRORWORKS), parse("mirrorworks ashnod's altar"))
        assertEquals(VoiceCommand(1, altar, CopyRule.MIRRORWORKS), parse("mirror works copy of ashnod's altar"))
        assertEquals(VoiceCommand(1, altar, CopyRule.SAHEELI_RAI), parse("saheeli rai ashnod's altar"))
        assertEquals(VoiceCommand(1, altar, CopyRule.SAHEELI_RAI), parse("saheeli copy of ashnod's altar"))
        assertEquals(VoiceCommand(1, altar, CopyRule.SAHEELI_GIFTED), parse("saheeli the gifted ashnod's altar"))
        assertEquals(VoiceCommand(1, altar, CopyRule.MOLTEN), parse("molten duplication ashnod's altar"))
        assertEquals(VoiceCommand(1, altar, CopyRule.SAHEELI_RADIANT), parse("saheeli radiant creator ashnod's altar"))
        assertEquals(VoiceCommand(1, altar, CopyRule.URZA), parse("urza ashnod's altar"))
        assertEquals(VoiceCommand(1, altar, CopyRule.VESUVAN), parse("vesuvan duplimancy ashnod's altar"))
        // A copy-maker after "copy of" still wins.
        assertEquals(VoiceCommand(1, "llanowar elves", CopyRule.BALLOON), parse("copy of balloon llanowar elves"))
        // "Copy" alone is a token search.
        assertEquals(VoiceCommand(1, "copy"), parse("copy"))
    }
}
