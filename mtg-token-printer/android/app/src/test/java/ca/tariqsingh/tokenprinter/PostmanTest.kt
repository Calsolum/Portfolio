package ca.tariqsingh.tokenprinter

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Traveling Postman: which random cards count, and which of their tokens can be chosen. */
class PostmanTest {
    private fun card(vararg parts: Triple<String, String, String>) = JSONObject(
        mapOf(
            "all_parts" to parts.mapIndexed { i, (component, name, type) ->
                mapOf("id" to "id$i", "component" to component, "name" to name, "type_line" to type)
            },
        ),
    )

    @Test
    fun aTokenMakerOffersItsTokens() {
        // Krenko, Mob Boss, as Scryfall lists it.
        val krenko = card(Triple("token", "Goblin", "Token Creature — Goblin"), Triple("combo_piece", "Krenko, Mob Boss", "Legendary Creature — Goblin Warrior"))
        assertEquals(listOf("id0"), Postman.tokenIds(krenko))
    }

    @Test
    fun copiesAndEmblemsDontCount() {
        // Kiki-Jiki only makes copies; Elspeth's emblem isn't a token but her Soldiers are.
        val kiki = card(Triple("token", "Copy", "Token"), Triple("combo_piece", "Kiki-Jiki, Mirror Breaker", "Legendary Creature — Goblin Shaman"))
        assertEquals(emptyList<String>(), Postman.tokenIds(kiki))
        val elspeth = card(
            Triple("combo_piece", "Elspeth, Sun's Champion", "Legendary Planeswalker — Elspeth"),
            Triple("token", "Elspeth, Sun's Champion Emblem", "Emblem — Elspeth"),
            Triple("token", "Soldier", "Token Creature — Soldier"),
        )
        assertEquals(listOf("id2"), Postman.tokenIds(elspeth))
        assertEquals(emptyList<String>(), Postman.tokenIds(JSONObject()))
    }

    @Test
    fun eachTokenOnce() {
        val two = card(Triple("token", "Treasure", "Token Artifact — Treasure"), Triple("token", "Treasure", "Token Artifact — Treasure"), Triple("token", "Clue", "Token Artifact — Clue"))
        assertEquals(listOf("id0", "id2"), Postman.tokenIds(two))
    }

    @Test
    fun randomCardsAreRealCardsUnlessAllCards() {
        assertEquals("o:create o:token -is:token -t:emblem game:paper -is:funny", Postman.query(allCards = false))
        assertEquals("o:create o:token -is:token -t:emblem", Postman.query(allCards = true))
    }

    @Test
    fun aDeliveryIsKeptWhole() {
        val source = Token(id = "k", name = "Krenko, Mob Boss", typeLine = "Legendary Creature — Goblin Warrior", power = "3", toughness = "3")
        val goblin = Token(id = "g", name = "Goblin", typeLine = "Token Creature — Goblin", power = "1", toughness = "1")
        val delivery = Delivery(source, listOf(goblin, goblin.copy(id = "h")))
        assertEquals(delivery, Delivery.fromJson(JSONObject(delivery.toJson().toString())))
    }

    @Test
    fun voice() {
        listOf("postman", "The Traveling Postman", "travelling postman", "post man", "postman delivery").forEach {
            assertEquals(it, VoiceCommand(1, "", postman = true), VoiceCommand.parse(it))
        }
        // "Token" is dropped like anywhere else.
        assertTrue(VoiceCommand.parse("postman token")!!.postman)
        assertEquals(false, VoiceCommand.parse("goblin")!!.postman)
    }
}
