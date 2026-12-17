package ca.tariqsingh.tokenprinter

/**
 * A card's colours as Scryfall gives them ("W", "U", "B", "R", "G"), for printing on the
 * black-and-white label: circled letters like mana symbols, and the colour words.
 * No colours is colorless ("C").
 */
object ManaColors {
    val ORDER = listOf("W", "U", "B", "R", "G")
    const val COLORLESS = "C"
    private val WORDS = mapOf("W" to "White", "U" to "Blue", "B" to "Black", "R" to "Red", "G" to "Green")

    /** Only real colours, once each, in WUBRG order. */
    fun normalize(colors: Collection<String>): List<String> =
        ORDER.filter { c -> colors.any { it.equals(c, ignoreCase = true) } }

    /** The letters in circles on the label: the colours, or "C" for colorless. */
    fun symbols(colors: List<String>): List<String> = normalize(colors).ifEmpty { listOf(COLORLESS) }

    /** "Green", "White/Blue", "Colorless". */
    fun words(colors: List<String>): String =
        normalize(colors).map { WORDS.getValue(it) }.ifEmpty { listOf("Colorless") }.joinToString("/")

    fun word(color: String): String = WORDS[color] ?: "Colorless"
}
