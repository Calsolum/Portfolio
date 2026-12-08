package ca.tariqsingh.tokenprinter

/**
 * What was said to the bubble: how many copies, which token, and whether it's a
 * Balloon or Brenard copy of a creature ([rule]) or an [emblem] rather than a plain token.
 *
 * "two goblins" -> 2 x token search "goblin"
 * "elspeth emblem" -> 1 x emblem search "elspeth"
 * "balloon copy of llanowar elves" -> 1 x Balloon copy of the creature "llanowar elves"
 * "print three food copies of grizzly bears" -> 3 x Brenard copy of "grizzly bears"
 * "preston llanowar elves" -> 1 x Preston (0/1 white Illusion) copy of "llanowar elves"
 * "two 4/4 oozes" -> 2 x token search "ooze", printed as 4/4
 * "momir 3" -> a random creature with mana value 3 (Momir Basic)
 * "copy of ashnod's altar" -> a plain token copy of "ashnod's altar" (the bubble tries tokens first: a copy of a Clue is a Clue)
 * "mirrorworks ashnod's altar" -> a Mirrorworks copy of the artifact "ashnod's altar"
 */
data class VoiceCommand(
    val copies: Int,
    val query: String,
    val rule: CopyRule? = null,
    val emblem: Boolean = false,
    /** Power/toughness said with the token ("4/4"), to fill in a "*" or replace the printed one. */
    val power: String? = null,
    val toughness: String? = null,
    /** Momir Basic: the mana value of the random creature to make. */
    val momir: Int? = null,
    /** "Back side of ..." / "... back": print the other side of a double-faced card. */
    val back: Boolean = false,
    /** Commander Momir's turn counter: "next turn" or "reset turns". */
    val turn: TurnAction? = null,
    /** The Traveling Postman dealt combat damage: a random token-maker's tokens to choose from. */
    val postman: Boolean = false,
) {
    enum class TurnAction { NEXT, RESET }

    companion object {
        /** [momir] value for a bare "momir": roll for the current turn. */
        const val MOMIR_THIS_TURN = -1
        const val MAX_COPIES = 10
        const val MAX_MANA_VALUE = 16

        private val FILLER = Regex("^(please |can you |could you )*(print|make|create|give me|i need|i want)( me)? ")
        private val COUNT_WORDS = mapOf(
            "a" to 1, "an" to 1, "one" to 1, "two" to 2, "to" to 2, "too" to 2, "three" to 3, "four" to 4,
            "for" to 4, "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
        )
        private val NUMBERS = listOf(
            "zero", "one", "two", "three", "four", "five", "six", "seven", "eight",
            "nine", "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen",
        )
        private val MOMIR = Regex("^(momir|mo mir|momo)( vig)?( basic)?( x)?( equals| is| at| of)? (\\S+) $")
        private val NEXT_TURN = Regex("^(next turn|new turn|turn up|add a turn|plus one turn|end (of )?turn|pass (the )?turn) $")
        private val RESET_TURNS = Regex("^(reset (the )?turns?|reset (the )?turn counter|turn reset|reset (the )?game|new game) $")
        private val MOMIR_ALONE = Regex("^(momir|mo mir|momo)( vig)?( basic)?( this turn)? $")
        // "postman", "the traveling postman", "travelling postman delivery", "post man".
        private val POSTMAN = Regex("^(the )?(travell?ing )?(post ?man|mailman)( deliver(y|s)?| damage)? $")
        private val BACK_BEFORE = Regex("^(the )?(back|flip|other|transformed)( side| face)?( of)? ")
        private val BACK_AFTER = Regex(" (back|flip|other|transformed|flipped)( side| face)? $")
        private val PT = Regex("(^| )(\\d+) ?(/|slash|by) ?(\\d+)(?= )")
        // "<copy-maker> <creature>", e.g. "ratadrabik sheoldred" or "balloon copy of llanowar elves".
        private val PLAIN_COPY = Regex("^(an? )?(exact )?(copy|copies)( of)? ")
        private val COPY_PREFIXES = CopyRule.ALL.mapNotNull { rule -> rule.spoken?.let { Regex("^($it)( of)? ") to rule } }

        /** Parse recognised speech; null when nothing is left to search for. */
        fun parse(spoken: String): VoiceCommand? {
            var s = spoken.lowercase().replace(Regex("[.!?,]"), " ").replace(Regex("\\s+"), " ").trim() + " "
            s = s.replace(FILLER, "").replace(Regex("\\btokens? "), "")

            if (NEXT_TURN.matches(s)) return VoiceCommand(1, "", turn = TurnAction.NEXT)
            if (RESET_TURNS.matches(s)) return VoiceCommand(1, "", turn = TurnAction.RESET)
            if (MOMIR_ALONE.matches(s)) return VoiceCommand(1, "", momir = MOMIR_THIS_TURN)
            if (POSTMAN.matches(s)) return VoiceCommand(1, "", postman = true)

            MOMIR.find(s)?.let { m ->
                val word = m.groupValues[6]
                val mv = word.toIntOrNull() ?: NUMBERS.indexOf(word).takeIf { it >= 0 } ?: return null
                return VoiceCommand(1, "", momir = mv.coerceIn(0, MAX_MANA_VALUE))
            }

            // "back side of delver of secrets", "the back of X", "X back side", "X flipped".
            var back = false
            BACK_BEFORE.find(s)?.let { m -> back = true; s = s.substring(m.range.last + 1) }
            BACK_AFTER.find(s)?.let { m -> back = true; s = s.removeRange(m.range) + " " }

            // "4/4", "4 slash 4" or "4 by 4" anywhere sets the power/toughness.
            var power: String? = null
            var toughness: String? = null
            PT.find(s)?.let { m ->
                power = m.groupValues[2]
                toughness = m.groupValues[4]
                s = s.removeRange(m.range).replace(Regex("\\s+"), " ").trimStart()
            }

            var copies = 1
            fun takeCount() {
                val word = s.substringBefore(" ")
                val n = word.toIntOrNull() ?: COUNT_WORDS[word]
                // "to"/"for" only count when more follows ("two goblins", not "for" alone).
                if (n != null && s.length > word.length + 1) {
                    copies = n
                    s = s.substringAfter(" ").replace(Regex("^(x |times )"), "")
                }
            }

            takeCount()
            var rule: CopyRule? = null
            // "chandra emblem" is an emblem search, not a copy of "emblem".
            val saysEmblem = s.contains(Regex("\\bemblems? "))
            // "copy of ashnod's altar", "two copies of clues": a plain token copy, unless a copy-maker follows.
            var plainCopy = false
            if (!saysEmblem) PLAIN_COPY.find(s)?.let { m ->
                if (s.substring(m.range.last + 1).isNotBlank()) {
                    plainCopy = true
                    s = s.substring(m.range.last + 1)
                }
            }
            for ((prefix, r) in COPY_PREFIXES) {
                if (saysEmblem) break
                val match = prefix.find(s) ?: continue
                // "balloon" or "food golem" on its own is a token search, not a copy of nothing.
                if (s.substring(match.range.last + 1).isBlank()) break
                rule = r
                s = s.substring(match.range.last + 1)
                break
            }
            if (rule == null && plainCopy) rule = CopyRule.TOKEN_COPY
            if (rule != null) takeCount()

            var words = s.trim().split(" ").filter { it.isNotEmpty() }
            // "emblem elspeth", "elspeth's emblem", "two elspeth emblems": the planeswalker's name, as said.
            val emblem = rule == null && words.size > 1 && words.any { it == "emblem" || it == "emblems" }
            if (emblem) {
                words = words.filter { it != "emblem" && it != "emblems" && it != "of" && it != "the" }
                    .map { it.removeSuffix("'s").removeSuffix("’s") }
            }
            // Card names are searched as said; token searches match Scryfall's singular names.
            val query = (if (rule == null && !emblem) words.map(::singular) else words).joinToString(" ")
            if (query.isBlank()) return null
            return VoiceCommand(copies.coerceIn(1, MAX_COPIES), query, rule, emblem, power, toughness, back = back)
        }

        /** "goblins" -> "goblin", "elves" -> "elf", "zombies" -> "zombie"; leaves "glass" and short words alone. */
        fun singular(word: String): String = when {
            word.length <= 3 || !word.endsWith("s") || word.endsWith("ss") -> word
            word.endsWith("lves") || word.endsWith("rves") -> word.dropLast(3) + "f"
            else -> word.dropLast(1)
        }
    }
}
