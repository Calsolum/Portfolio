package ca.tariqsingh.tokenprinter

import org.json.JSONObject

/** A token from Scryfall, or one typed in on the "Make your own" tab (id is null). */
data class Token(
    val id: String?,
    val name: String,
    val typeLine: String,
    val text: String = "",
    val power: String? = null,
    val toughness: String? = null,
    val artist: String = "",
    val setName: String = "",
    val thumbUrl: String? = null,
    val artUrl: String? = null,
    /** The other side of a double-faced card or token (transform, modal, flip), or null. */
    val back: Token? = null,
    /** Its colours, e.g. ["R", "G"]; empty is colorless; null when not known (tokens saved before 2.13). */
    val colors: List<String>? = null,
) {
    /** This card with its other side up; the side that was up becomes [back]. */
    fun flipped(): Token = back?.copy(back = copy(back = null)) ?: this

    /**
     * The whole card in colour (Scryfall's "normal" image), shown before the black-and-white label.
     * Scryfall's image links differ only by size, so it comes from the art crop; null without art.
     */
    val colorUrl: String? get() = artUrl?.takeIf { "/art_crop/" in it }?.replace("/art_crop/", "/normal/")

    val pt: String? get() = if (!power.isNullOrBlank() && !toughness.isNullOrBlank()) "$power/$toughness" else null

    /** Power or toughness set by an ability ("*", "X", "1+*"), so the real numbers are filled in before printing. */
    val variablePt: Boolean get() = isVariable(power) || isVariable(toughness)

    /** This token with the power/toughness someone typed in; blank keeps the printed value. */
    fun withPt(power: String, toughness: String): Token = copy(
        power = power.trim().ifEmpty { this.power },
        toughness = toughness.trim().ifEmpty { this.toughness },
    )

    fun toJson(): JSONObject = JSONObject()
        .put("id", id ?: JSONObject.NULL)
        .put("name", name)
        .put("type_line", typeLine)
        .put("text", text)
        .put("power", power ?: JSONObject.NULL)
        .put("toughness", toughness ?: JSONObject.NULL)
        .put("artist", artist)
        .put("set_name", setName)
        .put("thumb_url", thumbUrl ?: JSONObject.NULL)
        .put("art_url", artUrl ?: JSONObject.NULL)
        .put("back", back?.toJson() ?: JSONObject.NULL)
        .put("colors", colors?.let { org.json.JSONArray(it) } ?: JSONObject.NULL)

    companion object {
        private val PLAIN_NUMBER = Regex("^-?\\d+$")

        fun isVariable(value: String?): Boolean = !value.isNullOrBlank() && !PLAIN_NUMBER.matches(value.trim())

        fun fromJson(o: JSONObject): Token = Token(
            id = o.optStringOrNull("id"),
            name = o.optString("name"),
            typeLine = o.optString("type_line"),
            text = o.optString("text"),
            power = o.optStringOrNull("power"),
            toughness = o.optStringOrNull("toughness"),
            artist = o.optString("artist"),
            setName = o.optString("set_name"),
            thumbUrl = o.optStringOrNull("thumb_url"),
            artUrl = o.optStringOrNull("art_url"),
            back = o.optJSONObject("back")?.let { fromJson(it) },
            colors = o.optJSONArray("colors")?.let { a -> List(a.length()) { a.getString(it) } },
        )
    }
}

private fun JSONObject.optStringOrNull(key: String): String? =
    if (!has(key) || isNull(key)) null else optString(key).ifEmpty { null }

/** A failure the user should see as-is, e.g. "Turn on Bluetooth first." */
class ApiException(message: String) : Exception(message)
