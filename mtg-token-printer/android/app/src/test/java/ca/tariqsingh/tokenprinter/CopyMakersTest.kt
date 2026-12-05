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
}
