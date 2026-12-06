package ca.tariqsingh.tokenprinter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Each copy-maker in the Copies tab, on a legendary creature so "isn't legendary" shows. */
class CopyMakersTest {
    private val sheoldred = Token(
        id = "s",
        name = "Sheoldred, the Apocalypse",
        typeLine = "Legendary Creature — Phyrexian Praetor",
        text = "Deathtouch\nWhenever you draw a card, you gain 2 life.",
        power = "4",
        toughness = "5",
    )

    private fun check(rule: CopyRule, typeLine: String, pt: String?, textEnd: String? = null) {
        val copy = rule.copy(sheoldred)
        assertEquals(rule.name, typeLine, copy.typeLine)
        assertEquals(rule.name, pt, copy.pt)
        assertEquals("Sheoldred, the Apocalypse", copy.name)
        textEnd?.let { assertTrue("${rule.name}: ${copy.text}", copy.text.endsWith(it)) }
    }

    @Test fun ratadrabik() = check(CopyRule.RATADRABIK, "Token Creature — Phyrexian Praetor Zombie", "2/2", "(Black in addition to its other colors.)")
    @Test fun zinnia() = check(CopyRule.ZINNIA, "Legendary Token Creature — Phyrexian Praetor", "1/1")
    @Test fun kikiJiki() = check(CopyRule.KIKI_JIKI, "Legendary Token Creature — Phyrexian Praetor", "4/5", "(Sacrifice it at the beginning of the next end step.)")
    @Test fun twinflame() = check(CopyRule.TWINFLAME, "Legendary Token Creature — Phyrexian Praetor", "4/5", "(Exile it at the beginning of the next end step.)")
    @Test fun feldon() = check(CopyRule.FELDON, "Legendary Token Artifact Creature — Phyrexian Praetor", "4/5")
    @Test fun helm() = check(CopyRule.HELM, "Token Creature — Phyrexian Praetor", "4/5")
    @Test fun notLegendary() = check(CopyRule.NOT_LEGENDARY, "Token Creature — Phyrexian Praetor", "4/5")
    @Test fun scarabGod() = check(CopyRule.SCARAB_GOD, "Legendary Token Creature — Zombie", "4/4", "(Black.)")
    @Test fun nightmareShepherd() = check(CopyRule.NIGHTMARE_SHEPHERD, "Legendary Token Creature — Phyrexian Praetor Nightmare", "1/1")
    @Test fun hofri() = check(CopyRule.HOFRI, "Legendary Token Creature — Phyrexian Praetor Spirit", "4/5")
    @Test fun myrkul() = check(CopyRule.MYRKUL, "Legendary Token Enchantment", null)
    @Test fun kaya() = check(CopyRule.KAYA, "Legendary Token Creature — Phyrexian Praetor Spirit", "1/1", "(White.)")
    @Test fun echoingAssault() = check(CopyRule.ECHOING_ASSAULT, "Legendary Token Creature — Phyrexian Praetor", "1/1")
    @Test fun electroduplicate() = check(CopyRule.ELECTRODUPLICATE, "Legendary Token Creature — Phyrexian Praetor", "4/5", "At the beginning of the end step, sacrifice this token.")
    @Test fun willOfTheTemur() = check(CopyRule.WILL_OF_THE_TEMUR, "Legendary Token Creature — Phyrexian Praetor Dragon", "4/4")
    @Test fun croakingCounterpart() = check(CopyRule.CROAKING_COUNTERPART, "Legendary Token Creature — Frog", "1/1", "(Green.)")
    @Test fun sauron() = check(CopyRule.SAURON, "Legendary Token Creature — Wraith", "3/3")
    @Test fun grist() = check(CopyRule.GRIST, "Legendary Token Creature — Insect", "1/1", "(Black and green.)")
    @Test fun ardyn() = check(CopyRule.ARDYN, "Legendary Token Creature — Demon", "5/5", "(Black.)")
    @Test fun shelob() = check(CopyRule.SHELOB, "Legendary Token Artifact — Food", null, "{2}, {T}, Sacrifice this token: You gain 3 life.")
    @Test fun emberIsland() = check(CopyRule.EMBER_ISLAND, "Token Creature — Phyrexian Praetor Hero", "4/4")

    @Test
    fun keywordsGoFirst() {
        assertEquals("Haste\nDeathtouch\nWhenever you draw a card, you gain 2 life.\n(Sacrifice it at the beginning of the next end step.)", CopyRule.KIKI_JIKI.copy(sheoldred).text)
        assertEquals("Menace", CopyRule.SAURON.copy(sheoldred).text.lines().first())
    }

    @Test
    fun everyMakerIsListedOnceWithANameAndVoice() {
        assertEquals(CopyRule.ALL.size, CopyRule.ALL.map { it.key }.toSet().size)
        CopyRule.ALL.forEach {
            assertTrue(it.key, it.name.isNotBlank() && it.summary.isNotBlank() && it.spoken != null)
            assertEquals(it, CopyRule.byKey(it.key))
        }
        assertNull(CopyRule.byKey("nope"))
    }

    private val altar = Token(id = "a", name = "Ashnod's Altar", typeLine = "Artifact", text = "Sacrifice a creature: Add {C}{C}.")

    private fun checkAltar(rule: CopyRule, typeLine: String, pt: String?, text: String) {
        val copy = rule.copy(altar)
        assertEquals(rule.name, typeLine, copy.typeLine)
        assertEquals(rule.name, pt, copy.pt)
        assertEquals(rule.name, text, copy.text)
        assertEquals("Ashnod's Altar", copy.name)
    }

    @Test fun tokenCopyOfAnArtifactHasNoPt() = checkAltar(CopyRule.TOKEN_COPY, "Token Artifact", null, "Sacrifice a creature: Add {C}{C}.")
    @Test fun mirrorworks() = checkAltar(CopyRule.MIRRORWORKS, "Token Artifact", null, "Sacrifice a creature: Add {C}{C}.")
    @Test fun saheeliRai() = checkAltar(CopyRule.SAHEELI_RAI, "Token Artifact", null, "Haste\nSacrifice a creature: Add {C}{C}.\n(Exile it at the beginning of the next end step.)")
    @Test fun saheeliGifted() = checkAltar(CopyRule.SAHEELI_GIFTED, "Token Artifact", null, "Haste\nSacrifice a creature: Add {C}{C}.\n(Exile it at the beginning of the next end step.)")
    @Test fun molten() = checkAltar(CopyRule.MOLTEN, "Token Artifact", null, "Haste\nSacrifice a creature: Add {C}{C}.\n(Sacrifice it at the beginning of the next end step.)")
    @Test fun saheeliRadiant() = checkAltar(CopyRule.SAHEELI_RADIANT, "Token Artifact Creature", "5/5", "Haste\nSacrifice a creature: Add {C}{C}.\n(Sacrifice it at the beginning of the next end step.)")
    @Test fun urza() = checkAltar(CopyRule.URZA, "Token Artifact Creature — Soldier", "1/1", "Sacrifice a creature: Add {C}{C}.\n(Gets +2/+2 while you control Urza, Prince of Kroog.)")
    @Test fun vesuvan() = check(CopyRule.VESUVAN, "Token Creature — Phyrexian Praetor", "4/5")
    @Test fun saheeliRadiantOnALegendaryEquipment() =
        assertEquals("Legendary Token Artifact Creature — Equipment", CopyRule.SAHEELI_RADIANT.typeLine("Legendary Artifact — Equipment"))

    @Test
    fun eachMakerSearchesWhatItCanCopy() {
        assertEquals(CopyRule.CREATURES, CopyRule.HELM.targets)
        assertEquals(CopyRule.CREATURES, CopyRule.FELDON.targets)
        assertEquals(CopyRule.ARTIFACTS, CopyRule.MIRRORWORKS.targets)
        assertEquals(CopyRule.ARTIFACTS, CopyRule.URZA.targets)
        assertEquals(CopyRule.ARTIFACTS_OR_CREATURES, CopyRule.SAHEELI_RAI.targets)
        assertEquals(CopyRule.ARTIFACTS_OR_CREATURES, CopyRule.MOLTEN.targets)
        assertEquals(CopyRule.PERMANENTS, CopyRule.TOKEN_COPY.targets)
        assertEquals(CopyRule.PERMANENTS, CopyRule.WILL_OF_THE_TEMUR.targets)
        assertEquals(CopyRule.CREATURES_OR_ENCHANTMENTS, CopyRule.KAYA.targets)
        assertEquals("Ashnod's Altar", CopyRule.MIRRORWORKS.example)
        assertEquals("Llanowar Elves", CopyRule.BALLOON.example)
        assertEquals("Mythos of Illuna", CopyRule.TOKEN_COPY.artCard)
        assertEquals("Mirrorworks", CopyRule.MIRRORWORKS.artCard)
    }
}
