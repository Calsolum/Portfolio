package ca.tariqsingh.tokenprinter

import android.content.Context
import org.json.JSONArray

/** The printer's Bluetooth address, the last few tokens printed and the voice bubble's settings, kept on the phone. */
class Prefs(context: Context) {
    private val prefs = context.getSharedPreferences("token_printer", Context.MODE_PRIVATE)

    /** Remembered after the first scan, so later prints connect without searching. */
    var printerAddress: String?
        get() = prefs.getString("printer_address", null)
        set(value) = prefs.edit().putString("printer_address", value).apply()

    /** The voice bubble is on; it comes back when the app is next opened. */
    var bubbleEnabled: Boolean
        get() = prefs.getBoolean("bubble_enabled", false)
        set(value) = prefs.edit().putBoolean("bubble_enabled", value).apply()

    /** How fast rows go to the printer: [PACE_FAST] (niimbluelib's, the default) or [PACE_PI] (the Pi's 40 ms a row). */
    var printPace: String
        get() = prefs.getString("print_pace", PACE_FAST) ?: PACE_FAST
        set(value) = prefs.edit().putString("print_pace", value).apply()

    /** Row timings from the last print (Settings → Print log), to show where a pause came from. */
    var printLog: String?
        get() = prefs.getString("print_log", null)
        set(value) = prefs.edit().putString("print_log", value).apply()

    /** Momir tab: Commander mode (turn counter, Commander-legal creatures) instead of Classic. */
    var momirCommander: Boolean
        get() = prefs.getBoolean("momir_commander", false)
        set(value) = prefs.edit().putBoolean("momir_commander", value).apply()

    /** Commander Momir's turn, kept until Reset (a new game). */
    var momirTurn: Int
        get() = prefs.getInt("momir_turn", MomirGame.FIRST_TURN)
        set(value) = prefs.edit().putInt("momir_turn", MomirGame.clampTurn(value)).apply()

    /** Print the token's colours on the label (circled W U B R G / C and the colour words). */
    var showColor: Boolean
        get() = prefs.getBoolean("show_color", true)
        set(value) = prefs.edit().putBoolean("show_color", value).apply()

    /** "All cards": searches and Momir leave out no card for being banned, digital-only or from an Un-set. */
    var allCards: Boolean
        get() = prefs.getBoolean("all_cards", false)
        set(value) = prefs.edit().putBoolean("all_cards", value).apply()

    /** Every creature Momir made, newest first, so one can be looked at or printed again. */
    fun momirHistory(): List<MomirRoll> = MomirRoll.listFromJson(prefs.getString("momir_history", "[]") ?: "[]")

    fun addMomirRoll(roll: MomirRoll) =
        prefs.edit().putString("momir_history", MomirRoll.listToJson(listOf(roll) + momirHistory())).apply()

    fun clearMomirHistory() = prefs.edit().remove("momir_history").apply()

    /** Replace the Momir history (Refresh history), keeping its order. */
    fun setMomirHistory(rolls: List<MomirRoll>) = prefs.edit().putString("momir_history", MomirRoll.listToJson(rolls)).apply()

    /** The copy-making card last picked in the Copies tab. */
    var copyMaker: String?
        get() = prefs.getString("copy_maker", null)
        set(value) = prefs.edit().putString("copy_maker", value).apply()

    /** Which result a spoken search last printed, so "goblin" keeps finding the same Goblin. */
    fun voiceChoice(key: String): String? = prefs.getString("voice_choice:$key", null)

    fun setVoiceChoice(key: String, id: String) = prefs.edit().putString("voice_choice:$key", id).apply()

    fun recent(): List<Token> {
        val array = JSONArray(prefs.getString("recent", "[]"))
        return List(array.length()) { Token.fromJson(array.getJSONObject(it)) }
    }

    fun addRecent(token: Token) {
        val list = listOf(token) + recent().filterNot { it.sameAs(token) }
        val array = JSONArray()
        list.take(MAX_RECENT).forEach { array.put(it.toJson()) }
        prefs.edit().putString("recent", array.toString()).apply()
    }

    /** Replace Printed recently (Refresh history), keeping its order. */
    fun setRecent(tokens: List<Token>) {
        val array = JSONArray()
        tokens.take(MAX_RECENT).forEach { array.put(it.toJson()) }
        prefs.edit().putString("recent", array.toString()).apply()
    }

    private fun Token.sameAs(other: Token) =
        if (id != null) id == other.id else other.id == null && name == other.name && typeLine == other.typeLine

    companion object {
        const val PACE_FAST = "fast"
        const val PACE_PI = "pi"
        const val MAX_RECENT = 12
    }
}
