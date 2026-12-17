package ca.tariqsingh.tokenprinter

/**
 * A card that makes a token copy of a creature, artifact or other permanent "except" for
 * some changes. [copy] applies those changes to the card: same name, art and abilities,
 * the card's power/toughness, its extra types and abilities, and a reminder
 * line for whatever isn't printed on the token itself (colour, when it leaves).
 *
 * Each rule follows the card's Oracle text. "In addition to its other types"
 * adds types; without it ("it's a 4/4 black Zombie") the new creature types
 * replace the old ones, and a colour named without "in addition to its other
 * colors" replaces the creature's colours.
 */
data class CopyRule(
    val key: String,
    /** The copy's power/toughness, or null to keep the creature's own. */
    val power: String?,
    val toughness: String?,
    /** Card types the copy gains, e.g. "Artifact". */
    val addTypes: List<String> = emptyList(),
    /** Subtypes the copy gains, e.g. "Food", "Golem". */
    val addSubtypes: List<String> = emptyList(),
    /** True when the copy's subtypes are only [addSubtypes] ("it's a 0/1 white Illusion", not "in addition to its other types"). */
    val replaceSubtypes: Boolean = false,
    /** The copy's only card types ("it's an enchantment and loses all other card types"); its old subtypes go too. */
    val setTypes: List<String>? = null,
    /** "Except it isn't legendary." */
    val notLegendary: Boolean = false,
    /** Keywords the copy gains; printed first, and bare lines of them are dropped from the original. */
    val keywords: List<String> = emptyList(),
    /** Other abilities the copy gains, printed after the original's. */
    val abilities: List<String> = emptyList(),
    val reminder: String? = null,
    /** The card that makes these copies, as shown in the Copies tab. */
    val name: String = "",
    /** Other cards that make the same copy. */
    val alsoFrom: List<String> = emptyList(),
    /** One line on what the copy is, for the Copies tab. */
    val summary: String = "",
    /** What to say to the bubble before a creature's name: a regex, e.g. "ratadrabik( of urborg)?". */
    val spoken: String? = null,
    /** What it can copy, as a Scryfall query: most copy only creatures. */
    val targets: String = CREATURES,
    /** [targets] in words, for the search box and the bubble: "creatures", "artifacts", "permanents". */
    val targetNoun: String = "creatures",
    /** The card whose art is the icon: [name], unless that isn't a card ("Token copy"). */
    val artCard: String = name,
    /** The copy's only colours ("it's a 0/1 white Illusion"), or null to keep the card's. */
    val setColors: List<String>? = null,
    /** Colours added "in addition to its other colors" (The Jolly Balloon Man's red). */
    val addColors: List<String> = emptyList(),
) {
    /** The copy's colours: [setColors], or the card's plus [addColors]; null when the card's aren't known. */
    fun colors(card: List<String>?): List<String>? = when {
        setColors != null -> ManaColors.normalize(setColors)
        card == null -> null
        else -> ManaColors.normalize(card + addColors)
    }

    /** A card to suggest in the search box. */
    val example: String get() = if (targets == CREATURES || targets == CREATURES_OR_ENCHANTMENTS) "Llanowar Elves" else "Ashnod's Altar"

    /** The token copy of [card]; a double-faced creature's other side is copied the same way, so either can be printed. */
    fun copy(card: Token): Token = copyFace(card).copy(back = card.back?.let { copyFace(it) })

    private fun copyFace(card: Token): Token {
        val kept = card.text.lines().map { it.trim() }.filter { it.isNotEmpty() && !isOnlyKeywords(it) }
        val keywordLine = keywords.joinToString(", ").replaceFirstChar { it.uppercase() }.ifEmpty { null }
        val text = listOfNotNull(keywordLine) + kept + abilities + listOfNotNull(reminder?.let { "($it)" })
        val typeLine = typeLine(card.typeLine)
        // A copy that stops being a creature (Myrkul, Shelob) has no power/toughness to print.
        val creature = typeLine.substringBefore("—").contains("Creature")
        return card.copy(
            id = card.id?.let { "$key:$it" },
            typeLine = typeLine,
            text = text.joinToString("\n"),
            power = if (creature) power ?: card.power else null,
            toughness = if (creature) toughness ?: card.toughness else null,
            colors = colors(card.colors),
        )
    }

    /** "Legendary Creature — Human Clown" plus Artifact and Food Golem is "Legendary Token Artifact Creature — Human Clown Food Golem". */
    fun typeLine(original: String): String {
        // Double-faced cards list both faces ("A // B"); the copy is the front face.
        val front = original.substringBefore(" // ").trim()
        val words = front.substringBefore("—").trim().split(" ").filter { it.isNotEmpty() && it != "Token" }
        val (allSupertypes, types) = words.partition { it in SUPERTYPES }
        val supertypes = if (notLegendary) allSupertypes - "Legendary" else allSupertypes
        val cardTypes = (setTypes ?: (addTypes.filterNot { it in types } + types)).sortedBy { TYPE_ORDER.indexOf(it) }
        val subtypes = front.substringAfter("—", "").trim().split(" ").filter { it.isNotEmpty() }
        val allSubtypes = when {
            replaceSubtypes || setTypes != null -> addSubtypes
            else -> subtypes + addSubtypes.filterNot { add -> subtypes.any { it.equals(add, ignoreCase = true) } }
        }
        val head = (supertypes + "Token" + cardTypes).joinToString(" ")
        return if (allSubtypes.isEmpty()) head else head + " — " + allSubtypes.joinToString(" ")
    }

    private fun isOnlyKeywords(line: String): Boolean =
        keywords.isNotEmpty() && line.split(",").all { part -> keywords.any { it.equals(part.trim(), ignoreCase = true) } }

    companion object {
        /** Scryfall queries for what a copy-maker can copy. */
        const val CREATURES = "t:creature"
        const val ARTIFACTS = "t:artifact"
        const val ARTIFACTS_OR_CREATURES = "(t:artifact or t:creature)"
        const val CREATURES_OR_ENCHANTMENTS = "(t:creature or (t:enchantment -t:aura))"
        const val PERMANENTS = "is:permanent"

        private val SUPERTYPES = setOf("Legendary", "Snow", "Basic", "World")

        // Unknown types sort first (indexOf = -1), so "Kindred" etc. keep their place ahead.
        private val TYPE_ORDER = listOf("Enchantment", "Artifact", "Creature")

        private const val SACRIFICE_AT_END = "Sacrifice it at the beginning of the next end step."
        private const val EXILE_AT_END = "Exile it at the beginning of the next end step."

        /**
         * The Jolly Balloon Man: "Create a token that's a copy of another target creature
         * you control, except it's a 1/1 red Balloon creature in addition to its other
         * colors and types and it has flying and haste. Sacrifice it at the beginning of
         * the next end step."
         */
        val BALLOON = CopyRule(
            key = "balloon",
            addColors = listOf("R"),
            power = "1",
            toughness = "1",
            addSubtypes = listOf("Balloon"),
            keywords = listOf("flying", "haste"),
            reminder = "Red in addition to its other colors. $SACRIFICE_AT_END",
            name = "The Jolly Balloon Man",
            summary = "A 1/1 red Balloon with flying and haste, sacrificed at the next end step.",
            spoken = "(the )?(jolly )?balloon( man)?( copy| copies)?",
        )

        /**
         * Brenard, Ginger Sculptor: "Whenever another nontoken creature you control dies,
         * you may exile it. If you do, create a token that's a copy of that creature, except
         * it's a 1/1 Food Golem artifact creature in addition to its other types and it has
         * "{2}, {T}, Sacrifice this token: You gain 3 life."" Brenard also gives each Food
         * or Golem you control +2/+2 and trample, which the reminder notes.
         */
        val BRENARD = CopyRule(
            key = "brenard",
            power = "1",
            toughness = "1",
            addTypes = listOf("Artifact"),
            addSubtypes = listOf("Food", "Golem"),
            abilities = listOf("{2}, {T}, Sacrifice this token: You gain 3 life."),
            reminder = "Gets +2/+2 and has trample while you control Brenard, Ginger Sculptor.",
            name = "Brenard, Ginger Sculptor",
            summary = "A 1/1 Food Golem artifact that sacrifices for 3 life.",
            spoken = "brenard( copy| copies)?|food golem( copy| copies)?|(food|golem) (copy|copies)",
        )

        /**
         * Preston, the Vanisher: "...create a token that's a copy of that creature, except it's
         * a 0/1 white Illusion." No "in addition to", so the Illusion replaces its creature
         * types and white replaces its colors; it keeps its card types and abilities.
         */
        val PRESTON = CopyRule(
            key = "preston",
            setColors = listOf("W"),
            power = "0",
            toughness = "1",
            addSubtypes = listOf("Illusion"),
            replaceSubtypes = true,
            reminder = "White.",
            name = "Preston, the Vanisher",
            summary = "A 0/1 white Illusion (its other creature types are replaced).",
            spoken = "preston( the vanisher)?( copy| copies)?|illusion (copy|copies)",
        )

        /**
         * Ratadrabik of Urborg: "Whenever another legendary creature you control dies, create a
         * token that's a copy of that creature, except it's not legendary and it's a 2/2 black
         * Zombie in addition to its other colors and types."
         */
        val RATADRABIK = CopyRule(
            key = "ratadrabik",
            addColors = listOf("B"),
            power = "2",
            toughness = "2",
            addSubtypes = listOf("Zombie"),
            notLegendary = true,
            reminder = "Black in addition to its other colors.",
            name = "Ratadrabik of Urborg",
            summary = "Not legendary, a 2/2 black Zombie in addition to its other types.",
            spoken = "(rata ?drabik|ratta ?drabik|rada ?drabik|ratadrabic)( of urborg)?( copy| copies)?|zombie (copy|copies)",
        )

        /** Kiki-Jiki, Mirror Breaker (and Reflection of Kiki-Jiki): "...except it has haste. Sacrifice it at the beginning of the next end step." */
        val KIKI_JIKI = CopyRule(
            key = "kiki",
            power = null,
            toughness = null,
            keywords = listOf("haste"),
            reminder = SACRIFICE_AT_END,
            name = "Kiki-Jiki, Mirror Breaker",
            alsoFrom = listOf("Reflection of Kiki-Jiki"),
            summary = "The creature with haste, sacrificed at the next end step.",
            spoken = "(kiki( ?jiki)?|kiki ?g ?g)( mirror breaker)?( copy| copies)?",
        )

        /** Twinflame, Splinter Twin: "...except it has haste. Exile that token at the beginning of the next end step." Mimic Vat makes the same token. */
        val TWINFLAME = CopyRule(
            key = "twinflame",
            power = null,
            toughness = null,
            keywords = listOf("haste"),
            reminder = EXILE_AT_END,
            name = "Twinflame",
            alsoFrom = listOf("Splinter Twin", "Mimic Vat"),
            summary = "The creature with haste, exiled at the next end step.",
            spoken = "(twin ?flame|splinter twin|mimic vat)( copy| copies)?",
        )

        /**
         * Feldon of the Third Path: "...a copy of target creature card in your graveyard, except
         * it's an artifact in addition to its other types. It gains haste. Sacrifice it at the
         * beginning of the next end step."
         */
        val FELDON = CopyRule(
            key = "feldon",
            power = null,
            toughness = null,
            addTypes = listOf("Artifact"),
            keywords = listOf("haste"),
            reminder = SACRIFICE_AT_END,
            name = "Feldon of the Third Path",
            summary = "An artifact in addition to its other types, with haste, sacrificed at the next end step.",
            spoken = "feldon( of the third path)?( copy| copies)?",
        )

        /** Helm of the Host: "...a copy of equipped creature, except the token isn't legendary. That token gains haste." */
        val HELM = CopyRule(
            key = "helm",
            power = null,
            toughness = null,
            notLegendary = true,
            keywords = listOf("haste"),
            name = "Helm of the Host",
            summary = "Not legendary, with haste.",
            spoken = "helm( of the host)?( copy| copies)?",
        )

        /** Impostor Syndrome, Quantum Misalignment, Multiversal Recruitment: "...a copy of [a creature], except it isn't legendary." */
        val NOT_LEGENDARY = CopyRule(
            key = "nonlegendary",
            power = null,
            toughness = null,
            notLegendary = true,
            name = "Impostor Syndrome",
            alsoFrom = listOf("Quantum Misalignment", "Multiversal Recruitment"),
            summary = "The creature, just not legendary.",
            spoken = "(impostor syndrome|imposter syndrome|quantum misalignment|multiversal recruitment|non ?legendary (copy|copies))( copy| copies)?",
        )

        /**
         * The Scarab God, God-Pharaoh's Gift, Lazotep Quarry, Hashaton: "...except it's a 4/4 black
         * Zombie." The Zombie replaces its creature types and black replaces its colors.
         */
        val SCARAB_GOD = CopyRule(
            key = "scarab",
            setColors = listOf("B"),
            power = "4",
            toughness = "4",
            addSubtypes = listOf("Zombie"),
            replaceSubtypes = true,
            reminder = "Black.",
            name = "The Scarab God",
            alsoFrom = listOf("God-Pharaoh's Gift", "Lazotep Quarry", "Hashaton, Scarab's Fist"),
            summary = "A 4/4 black Zombie (its other creature types are replaced).",
            spoken = "((the )?scarab god|god pharaoh'?s? gift|lazotep quarry|hashaton)( copy| copies)?",
        )

        /** Nightmare Shepherd: "...except it's 1/1 and it's a Nightmare in addition to its other types." */
        val NIGHTMARE_SHEPHERD = CopyRule(
            key = "nightmare",
            power = "1",
            toughness = "1",
            addSubtypes = listOf("Nightmare"),
            name = "Nightmare Shepherd",
            summary = "A 1/1 Nightmare in addition to its other types.",
            spoken = "nightmare shepherd( copy| copies)?|nightmare (copy|copies)",
        )

        /** Hofri Ghostforge: "...except it's a Spirit in addition to its other types and it has "When this token leaves the battlefield, return the exiled card to its owner's graveyard."" */
        val HOFRI = CopyRule(
            key = "hofri",
            power = null,
            toughness = null,
            addSubtypes = listOf("Spirit"),
            abilities = listOf("When this token leaves the battlefield, return the exiled card to its owner's graveyard."),
            reminder = "Gets +1/+1 and has trample and haste while you control Hofri Ghostforge.",
            name = "Hofri Ghostforge",
            summary = "A Spirit in addition to its other types; returns the card when it leaves.",
            spoken = "(hofri( ghostforge)?|spirit (copy|copies))( copy| copies)?",
        )

        /** Myrkul, Lord of Bones: "...except it's an enchantment and loses all other card types." No longer a creature, so no P/T. */
        val MYRKUL = CopyRule(
            key = "myrkul",
            power = null,
            toughness = null,
            setTypes = listOf("Enchantment"),
            name = "Myrkul, Lord of Bones",
            summary = "An enchantment that's no longer a creature (no power/toughness).",
            spoken = "(myrkul|mirkul|mir cool)( lord of bones)?( copy| copies)?",
        )

        /** Kaya, Intangible Slayer (−3, "target creature or enchantment", not an Aura): "...except it's a 1/1 white Spirit creature with flying in addition to its other types." */
        val KAYA = CopyRule(
            key = "kaya",
            setColors = listOf("W"),
            power = "1",
            toughness = "1",
            addTypes = listOf("Creature"),
            addSubtypes = listOf("Spirit"),
            keywords = listOf("flying"),
            reminder = "White.",
            name = "Kaya, Intangible Slayer",
            summary = "A 1/1 white Spirit with flying in addition to its other types.",
            spoken = "kaya( intangible slayer)?( copy| copies)?",
            targets = CREATURES_OR_ENCHANTMENTS,
            targetNoun = "creatures or enchantments",
        )

        /** Echoing Assault: "...except it's 1/1. The token enters tapped and attacking that player. Sacrifice it at the beginning of the next end step." */
        val ECHOING_ASSAULT = CopyRule(
            key = "echoing",
            power = "1",
            toughness = "1",
            reminder = "Enters tapped and attacking. $SACRIFICE_AT_END",
            name = "Echoing Assault",
            summary = "A 1/1 that enters tapped and attacking, sacrificed at the next end step.",
            spoken = "echoing assault( copy| copies)?",
        )

        /** Electroduplicate, Chandra, Flameshaper: "...except it has haste and "At the beginning of the end step, sacrifice this token."" */
        val ELECTRODUPLICATE = CopyRule(
            key = "electro",
            power = null,
            toughness = null,
            keywords = listOf("haste"),
            abilities = listOf("At the beginning of the end step, sacrifice this token."),
            name = "Electroduplicate",
            alsoFrom = listOf("Chandra, Flameshaper"),
            summary = "The creature with haste and \"At the beginning of the end step, sacrifice this token.\"",
            spoken = "(electro ?duplicate|chandra( flameshaper)?)( copy| copies)?",
        )

        /** Will of the Temur: "...a copy of target permanent, except it's a 4/4 Dragon creature with flying in addition to its other types." */
        val WILL_OF_THE_TEMUR = CopyRule(
            key = "temur",
            power = "4",
            toughness = "4",
            addTypes = listOf("Creature"),
            addSubtypes = listOf("Dragon"),
            keywords = listOf("flying"),
            name = "Will of the Temur",
            summary = "A 4/4 Dragon with flying in addition to its other types.",
            spoken = "(will of the temur|temur|dragon (copy|copies))( copy| copies)?",
            targets = PERMANENTS,
            targetNoun = "permanents",
        )

        /** Croaking Counterpart: "...except it's a 1/1 green Frog." */
        val CROAKING_COUNTERPART = CopyRule(
            key = "croaking",
            setColors = listOf("G"),
            power = "1",
            toughness = "1",
            addSubtypes = listOf("Frog"),
            replaceSubtypes = true,
            reminder = "Green.",
            name = "Croaking Counterpart",
            summary = "A 1/1 green Frog (its other creature types are replaced).",
            spoken = "(croaking counterpart|frog (copy|copies))( copy| copies)?",
        )

        /**
         * Sauron, the Necromancer: "...a tapped and attacking token that's a copy of that card,
         * except it's a 3/3 black Wraith with menace. At the beginning of the next end step, exile
         * that token unless Sauron is your Ring-bearer."
         */
        val SAURON = CopyRule(
            key = "sauron",
            setColors = listOf("B"),
            power = "3",
            toughness = "3",
            addSubtypes = listOf("Wraith"),
            replaceSubtypes = true,
            keywords = listOf("menace"),
            reminder = "Black. Exiled at the next end step unless Sauron is your Ring-bearer.",
            name = "Sauron, the Necromancer",
            summary = "A 3/3 black Wraith with menace (its other creature types are replaced).",
            spoken = "(sauron( the necromancer)?|wraith (copy|copies))( copy| copies)?",
        )

        /** Grist, Voracious Larva // Grist, the Plague Swarm (−6): "...except it's a 1/1 black and green Insect." */
        val GRIST = CopyRule(
            key = "grist",
            setColors = listOf("B", "G"),
            power = "1",
            toughness = "1",
            addSubtypes = listOf("Insect"),
            replaceSubtypes = true,
            reminder = "Black and green.",
            name = "Grist, the Plague Swarm",
            summary = "A 1/1 black and green Insect (its other creature types are replaced).",
            spoken = "(grist( the plague swarm)?|insect (copy|copies))( copy| copies)?",
        )

        /** Ardyn, the Usurper: "...except it's a 5/5 black Demon." */
        val ARDYN = CopyRule(
            key = "ardyn",
            setColors = listOf("B"),
            power = "5",
            toughness = "5",
            addSubtypes = listOf("Demon"),
            replaceSubtypes = true,
            reminder = "Black.",
            name = "Ardyn, the Usurper",
            summary = "A 5/5 black Demon (its other creature types are replaced).",
            spoken = "(ardyn( the usurper)?|arden|demon (copy|copies))( copy| copies)?",
        )

        /**
         * Shelob, Child of Ungoliant: "...except it's a Food artifact with "{2}, {T}, Sacrifice this
         * token: You gain 3 life," and it loses all other card types." No longer a creature.
         */
        val SHELOB = CopyRule(
            key = "shelob",
            power = null,
            toughness = null,
            setTypes = listOf("Artifact"),
            addSubtypes = listOf("Food"),
            abilities = listOf("{2}, {T}, Sacrifice this token: You gain 3 life."),
            name = "Shelob, Child of Ungoliant",
            summary = "A Food artifact that's no longer a creature, keeping its abilities.",
            spoken = "shelob( child of ungoliant)?( copy| copies)?",
        )

        /** Ember Island Production: "...except it's not legendary and it's a 4/4 Hero in addition to its other types." */
        val EMBER_ISLAND = CopyRule(
            key = "ember",
            power = "4",
            toughness = "4",
            addSubtypes = listOf("Hero"),
            notLegendary = true,
            name = "Ember Island Production",
            summary = "Not legendary, a 4/4 Hero in addition to its other types.",
            spoken = "(ember island( production)?|hero (copy|copies))( copy| copies)?",
        )

        /**
         * Zinnia, Valley's Voice: "Creature spells you cast gain offspring {2}" — offspring makes
         * "a 1/1 token copy of it" when the creature enters. Only the P/T changes. Cards with
         * offspring of their own make the same token.
         */
        val ZINNIA = CopyRule(
            key = "zinnia",
            power = "1",
            toughness = "1",
            name = "Zinnia, Valley's Voice",
            alsoFrom = listOf("Offspring"),
            summary = "Offspring: a 1/1 copy of the creature.",
            spoken = "(zinnia( valley'?s? voice)?|offspring)( copy| copies)?",
        )

        /**
         * A plain token copy: the permanent exactly, as a token. Mythos of Illuna ("a copy of target
         * permanent"), Replication Technique, Fractured Identity and Stolen Identity make it. The
         * bubble's "copy of ashnod's altar" makes one.
         */
        val TOKEN_COPY = CopyRule(
            key = "copy",
            power = null,
            toughness = null,
            name = "Token copy",
            alsoFrom = listOf("Mythos of Illuna", "Replication Technique", "Fractured Identity", "Stolen Identity"),
            summary = "An exact copy of any permanent, as a token.",
            spoken = "(mythos( of illuna)?|replication technique|fractured identity|stolen identity)( copy| copies)?",
            targets = PERMANENTS,
            targetNoun = "permanents",
            artCard = "Mythos of Illuna",
        )

        /**
         * Mirrorworks: "...create a token that's a copy of that artifact." Prototype Portal ("a copy
         * of the exiled card", an artifact) and Mechanized Production ("a copy of enchanted
         * artifact") make the same exact copy.
         */
        val MIRRORWORKS = CopyRule(
            key = "mirrorworks",
            power = null,
            toughness = null,
            name = "Mirrorworks",
            alsoFrom = listOf("Prototype Portal", "Mechanized Production"),
            summary = "An exact copy of the artifact.",
            spoken = "(mirror ?works|prototype portal|mechanized production)( copy| copies)?",
            targets = ARTIFACTS,
            targetNoun = "artifacts",
        )

        /**
         * Saheeli Rai (−2): "Create a token that's a copy of target artifact or creature you control,
         * except it's an artifact in addition to its other types. That token gains haste. Exile it
         * at the beginning of the next end step."
         */
        val SAHEELI_RAI = CopyRule(
            key = "saheelirai",
            power = null,
            toughness = null,
            addTypes = listOf("Artifact"),
            keywords = listOf("haste"),
            reminder = EXILE_AT_END,
            name = "Saheeli Rai",
            summary = "An artifact in addition to its other types, with haste, exiled at the next end step.",
            spoken = "saheeli( rai| ray)?(?! the| radiant)( copy| copies)?",
            targets = ARTIFACTS_OR_CREATURES,
            targetNoun = "artifacts or creatures",
        )

        /**
         * Saheeli, the Gifted (−7): "For each artifact you control, create a token that's a copy of
         * it. Those tokens gain haste. Exile those tokens at the beginning of the next end step."
         * Cogwork Assembler: "...a copy of target artifact. That token gains haste. Exile it at the
         * beginning of the next end step."
         */
        val SAHEELI_GIFTED = CopyRule(
            key = "saheeligifted",
            power = null,
            toughness = null,
            keywords = listOf("haste"),
            reminder = EXILE_AT_END,
            name = "Saheeli, the Gifted",
            alsoFrom = listOf("Cogwork Assembler"),
            summary = "The artifact with haste, exiled at the next end step.",
            spoken = "(saheeli the gifted|cogwork assembler)( copy| copies)?",
            targets = ARTIFACTS,
            targetNoun = "artifacts",
        )

        /**
         * Molten Duplication, Saheeli, the Sun's Brilliance: "...a copy of target artifact or creature
         * you control, except it's an artifact in addition to its other types. It gains haste.
         * Sacrifice it at the beginning of the next end step."
         */
        val MOLTEN = CopyRule(
            key = "molten",
            power = null,
            toughness = null,
            addTypes = listOf("Artifact"),
            keywords = listOf("haste"),
            reminder = SACRIFICE_AT_END,
            name = "Molten Duplication",
            alsoFrom = listOf("Saheeli, the Sun's Brilliance"),
            summary = "An artifact in addition to its other types, with haste, sacrificed at the next end step.",
            spoken = "(molten duplication|saheeli the suns? brilliance)( copy| copies)?",
            targets = ARTIFACTS_OR_CREATURES,
            targetNoun = "artifacts or creatures",
        )

        /**
         * Saheeli, Radiant Creator: "...a copy of target permanent you control, except it's a 5/5
         * artifact creature in addition to its other types and has haste. Sacrifice it at the
         * beginning of the next end step."
         */
        val SAHEELI_RADIANT = CopyRule(
            key = "saheeliradiant",
            power = "5",
            toughness = "5",
            addTypes = listOf("Artifact", "Creature"),
            keywords = listOf("haste"),
            reminder = SACRIFICE_AT_END,
            name = "Saheeli, Radiant Creator",
            summary = "A 5/5 artifact creature in addition to its other types, with haste, sacrificed at the next end step.",
            spoken = "saheeli radiant( creator)?( copy| copies)?",
            targets = PERMANENTS,
            targetNoun = "permanents",
        )

        /** Urza, Prince of Kroog: "...a copy of target artifact you control, except it's a 1/1 Soldier creature in addition to its other types." */
        val URZA = CopyRule(
            key = "urza",
            power = "1",
            toughness = "1",
            addTypes = listOf("Creature"),
            addSubtypes = listOf("Soldier"),
            reminder = "Gets +2/+2 while you control Urza, Prince of Kroog.",
            name = "Urza, Prince of Kroog",
            summary = "A 1/1 Soldier creature in addition to its other types.",
            spoken = "(urza( prince of kroog)?|soldier (copy|copies))( copy| copies)?",
            targets = ARTIFACTS,
            targetNoun = "artifacts",
        )

        /** Vesuvan Duplimancy: "...a copy of that artifact or creature, except it's not legendary." */
        val VESUVAN = CopyRule(
            key = "vesuvan",
            power = null,
            toughness = null,
            notLegendary = true,
            name = "Vesuvan Duplimancy",
            summary = "The artifact or creature, just not legendary.",
            spoken = "vesuvan( duplimancy)?( copy| copies)?",
            targets = ARTIFACTS_OR_CREATURES,
            targetNoun = "artifacts or creatures",
        )

        /** Every copy-maker in the Copies tab: the ones asked for first, then the most played. */
        val ALL = listOf(
            BALLOON, BRENARD, PRESTON, RATADRABIK, ZINNIA,
            TOKEN_COPY, MIRRORWORKS, SAHEELI_RAI, SAHEELI_GIFTED, MOLTEN, SAHEELI_RADIANT, URZA, VESUVAN,
            KIKI_JIKI, TWINFLAME, FELDON, HELM, NOT_LEGENDARY, SCARAB_GOD, NIGHTMARE_SHEPHERD, HOFRI,
            MYRKUL, KAYA, ECHOING_ASSAULT, ELECTRODUPLICATE, WILL_OF_THE_TEMUR, CROAKING_COUNTERPART,
            SAURON, GRIST, ARDYN, SHELOB, EMBER_ISLAND,
        )

        fun byKey(key: String?): CopyRule? = ALL.firstOrNull { it.key == key }

        /**
         * Momir Vig, Simic Visionary (the Momir Basic avatar): "{X}, Discard a card: Create a
         * token that's a copy of a creature card with mana value X chosen at random."
         * The copy is the creature exactly, just a token.
         */
        val MOMIR = CopyRule(key = "momir", power = null, toughness = null)

        /** Scryfall query for Momir's random creature with mana value [mv]: paper cards, no joke sets. */
        fun momirQuery(mv: Int) = "t:creature mv=$mv game:paper -is:funny"
    }
}
