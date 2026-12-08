package ca.tariqsingh.tokenprinter

/**
 * Momir for Commander: a turn counter that the random creature's mana value follows
 * (turn 4 → a random 4-drop, capped at 16), with creatures limited to ones legal in Commander.
 */
object MomirGame {
    const val FIRST_TURN = 1
    const val MAX_TURN = 99

    fun next(turn: Int): Int = (turn + 1).coerceAtMost(MAX_TURN)

    fun clampTurn(turn: Int): Int = turn.coerceIn(FIRST_TURN, MAX_TURN)

    /** The mana value a turn rolls by default. */
    fun manaValueFor(turn: Int): Int = turn.coerceIn(0, VoiceCommand.MAX_MANA_VALUE)

    /**
     * Classic is any paper creature; Commander mode also needs it to be legal in Commander.
     * [allCards] (Settings) drops every limit: banned, Un-set, digital-only and all.
     */
    fun query(mv: Int, commander: Boolean, allCards: Boolean = false): String = when {
        allCards -> "t:creature mv=$mv -is:token"
        commander -> CopyRule.momirQuery(mv) + " legal:commander"
        else -> CopyRule.momirQuery(mv)
    }

    /** Shown under the token in Printed recently, e.g. "Momir · turn 4". */
    fun note(turn: Int?): String = if (turn == null) "Momir" else "Momir · turn $turn"

    /** The Momir token for a rolled creature, marked with the turn it was made on (both sides). */
    fun token(creature: Token, turn: Int?): Token {
        val copy = CopyRule.MOMIR.copy(creature)
        return copy.copy(setName = note(turn), back = copy.back?.copy(setName = note(turn)))
    }
}
