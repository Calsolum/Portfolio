package ca.tariqsingh.tokenprinter

import org.json.JSONArray
import org.json.JSONObject

/** One creature Momir made: the token, the mana value rolled, the Commander turn (null in Classic) and when. */
data class MomirRoll(val token: Token, val manaValue: Int, val turn: Int?, val atMillis: Long) {
    fun toJson(): JSONObject = JSONObject()
        .put("token", token.toJson())
        .put("mv", manaValue)
        .put("turn", turn ?: JSONObject.NULL)
        .put("at", atMillis)

    /** "MV 3 · turn 4" or "MV 3". */
    val details: String get() = "MV $manaValue" + (turn?.let { " · turn $it" } ?: "")

    companion object {
        const val MAX = 100

        fun fromJson(o: JSONObject) = MomirRoll(
            token = Token.fromJson(o.getJSONObject("token")),
            manaValue = o.getInt("mv"),
            turn = if (o.isNull("turn")) null else o.getInt("turn"),
            atMillis = o.getLong("at"),
        )

        /** Newest first, at most [MAX]; a broken entry is skipped rather than losing the rest. */
        fun listToJson(rolls: List<MomirRoll>): String =
            JSONArray().also { a -> rolls.take(MAX).forEach { a.put(it.toJson()) } }.toString()

        fun listFromJson(json: String): List<MomirRoll> {
            val array = runCatching { JSONArray(json) }.getOrElse { return emptyList() }
            return (0 until array.length()).mapNotNull { i -> runCatching { fromJson(array.getJSONObject(i)) }.getOrNull() }
        }
    }
}
