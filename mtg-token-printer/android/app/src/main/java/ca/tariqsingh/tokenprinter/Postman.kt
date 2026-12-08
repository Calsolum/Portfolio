package ca.tariqsingh.tokenprinter

import org.json.JSONArray
import org.json.JSONObject

/**
 * The Traveling Postman (Unknown Event playtest card), Legendary Creature — Human Artist, Flying:
 * "Whenever The Traveling Postman deals combat damage to a player, choose Magic cards at random
 * until you find one that creates a token other than a copy. Create a token of the type of your
 * choice that card can create."
 *
 * Scryfall's random card stands in for "choose Magic cards at random", and each card's list of
 * related tokens says which tokens it can create. Copies (Scryfall's "Copy" token) and emblems
 * don't count, so a card that only makes those is passed over like any other.
 */
object Postman {
    const val CARD = "The Traveling Postman"
    const val ORACLE = "Whenever The Traveling Postman deals combat damage to a player, choose Magic cards at random " +
        "until you find one that creates a token other than a copy. Create a token of the type of your choice that card can create."

    /** Random cards to turn over before giving up (each is one Scryfall request). */
    const val MAX_TRIES = 12

    /**
     * Cards whose text creates a token, so most random picks pay off. Real cards only unless
     * [allCards]: no Un-set or digital-only cards.
     */
    fun query(allCards: Boolean): String =
        "o:create o:token -is:token -t:emblem" + if (allCards) "" else " game:paper -is:funny"

    /** Scryfall ids of the tokens [card] can create, other than copies and emblems, one per name. */
    fun tokenIds(card: JSONObject): List<String> {
        val parts = card.optJSONArray("all_parts") ?: JSONArray()
        return (0 until parts.length())
            .map { parts.getJSONObject(it) }
            .filter { it.optString("component") == "token" && isRealToken(it) }
            .distinctBy { it.optString("name") }
            .map { it.getString("id") }
    }

    private fun isRealToken(part: JSONObject): Boolean {
        val name = part.optString("name")
        val type = part.optString("type_line")
        return name != "Copy" && !type.startsWith("Emblem") && !type.contains("Emblem —")
    }
}

/** What the Postman brought: the random card that was found and the tokens it can create, to choose one. */
data class Delivery(val source: Token, val tokens: List<Token>) {
    fun toJson(): JSONObject = JSONObject()
        .put("source", source.toJson())
        .put("tokens", JSONArray().also { a -> tokens.forEach { a.put(it.toJson()) } })

    companion object {
        fun fromJson(o: JSONObject): Delivery {
            val tokens = o.getJSONArray("tokens")
            return Delivery(Token.fromJson(o.getJSONObject("source")), List(tokens.length()) { Token.fromJson(tokens.getJSONObject(it)) })
        }
    }
}
