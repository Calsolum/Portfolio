package ca.tariqsingh.tokenprinter

/**
 * Settings → Refresh history: tokens saved before a feature existed (colours, in 2.13) get it
 * filled in from Scryfall. Only what's missing is filled; anything set when it was printed
 * (edited P/T, the Momir turn note, a copy-maker's changes) stays as it was.
 */
object HistoryRefresh {
    /**
     * The copy-maker and Scryfall id a saved token came from: "balloon:abc" is a Balloon copy of
     * card "abc", "abc" is the card itself. Null for Make your own tokens (no id) and unknown makers.
     */
    fun source(id: String?): Pair<CopyRule?, String>? {
        if (id.isNullOrBlank()) return null
        val colon = id.indexOf(':')
        if (colon < 0) return null to id
        val key = id.substring(0, colon)
        val rule = if (key == CopyRule.MOMIR.key) CopyRule.MOMIR else CopyRule.byKey(key) ?: return null
        return rule to id.substring(colon + 1)
    }

    fun scryfallId(token: Token): String? = source(token.id)?.second

    /** Needs refreshing: it came from Scryfall and is missing colours (on either side). */
    fun needsRefresh(token: Token): Boolean =
        scryfallId(token) != null && (token.colors == null || token.back?.let { it.colors == null } == true)

    /** [token] with what's missing filled in from [card], the Scryfall card it came from. */
    fun refresh(token: Token, card: Token): Token {
        val rule = source(token.id)?.first
        fun fill(side: Token): Token {
            // Match the side by name: a printed back side is saved with its back up.
            val face = listOfNotNull(card, card.back).firstOrNull { it.name == side.name } ?: card
            return side.copy(
                colors = side.colors ?: rule?.colors(face.colors) ?: face.colors,
                artist = side.artist.ifBlank { face.artist },
                thumbUrl = side.thumbUrl ?: face.thumbUrl,
                artUrl = side.artUrl ?: face.artUrl,
            )
        }
        return fill(token).copy(back = token.back?.let { fill(it) })
    }

    /** What a refresh did, for the message under the button. */
    data class Result(val updated: Int, val notFound: Int, val skipped: Int) {
        val message: String get() = buildString {
            append(if (updated == 0 && notFound == 0) "Everything was already up to date." else "Updated $updated.")
            if (notFound > 0) append(" Couldn't find $notFound on Scryfall.")
            if (skipped > 0) append(" $skipped made-your-own ${if (skipped == 1) "token stays" else "tokens stay"} as ${if (skipped == 1) "it is" else "they are"}.")
        }
    }
}
