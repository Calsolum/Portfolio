package ca.tariqsingh.tokenprinter

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

/**
 * Token search and art straight from Scryfall's free API. Scryfall asks for a
 * User-Agent, about 10 requests a second at most, and caching; art is cached
 * on the phone so a token printed before needs no download.
 */
class Scryfall(private val cacheDir: File) {
    private val gate = Mutex()
    private var last = 0L

    suspend fun search(query: String): List<Token> = find("is:token ($query)", "unique=art&order=released&dir=desc")

    /** Planeswalker emblems ("Elspeth, Sun's Champion Emblem"); Scryfall keeps them apart from tokens. */
    suspend fun searchEmblems(query: String): List<Token> = find("t:emblem ($query)", "unique=art&order=released&dir=desc")

    /**
     * Cards [rule] can copy (creatures, artifacts, any permanent), one printing each, most-played
     * first. Digital-only cards are left out unless [allCards] is on.
     */
    suspend fun searchCopyTargets(rule: CopyRule, query: String, allCards: Boolean = false): List<Token> =
        find(copyQuery(rule, query, allCards), "unique=cards&order=edhrec")

    /** One random card matching [query], or null when none does. */
    suspend fun random(query: String): Token? = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(query, "UTF-8")
        val (code, body) = get("$API/cards/random?q=$q")
        when (code) {
            200 -> summarize(JSONObject(body.decodeToString()))
            404 -> null
            else -> throw ApiException("Scryfall search failed ($code).")
        }
    }

    private suspend fun find(query: String, options: String): List<Token> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(query, "UTF-8")
        val (code, body) = get("$API/cards/search?q=$q&$options")
        when (code) {
            200 -> {
                val data = JSONObject(body.decodeToString()).getJSONArray("data")
                List(minOf(data.length(), 40)) { summarize(data.getJSONObject(it)) }
            }
            404 -> emptyList() // Scryfall's answer for "no matches"
            else -> throw ApiException("Scryfall search failed ($code).")
        }
    }

    /** The token's art crop, or null when it has none or the download fails. */
    suspend fun art(url: String?): Bitmap? = withContext(Dispatchers.IO) {
        if (url == null) return@withContext null
        val file = File(cacheDir, "art-" + sha1(url) + ".jpg")
        if (!file.exists()) {
            val (code, body) = try {
                get(url)
            } catch (e: ApiException) {
                return@withContext null
            }
            if (code != 200) return@withContext null
            file.writeBytes(body)
        }
        BitmapFactory.decodeFile(file.path)
    }

    /**
     * Cards by Scryfall id, [BATCH] per request (Scryfall's limit) and no faster than its rate
     * limit. Ids it doesn't know are left out. [progress] gets how many ids have been looked up.
     */
    suspend fun cardsById(ids: List<String>, progress: (done: Int, total: Int) -> Unit = { _, _ -> }): Map<String, Token> =
        withContext(Dispatchers.IO) {
            val unique = ids.distinct()
            val found = mutableMapOf<String, Token>()
            unique.chunked(BATCH).forEachIndexed { i, chunk ->
                progress(i * BATCH, unique.size)
                val identifiers = JSONArray().apply { chunk.forEach { put(JSONObject().put("id", it)) } }
                val (code, body) = get("$API/cards/collection", JSONObject().put("identifiers", identifiers).toString())
                if (code != 200) throw ApiException("Scryfall lookup failed ($code).")
                val data = JSONObject(body.decodeToString()).optJSONArray("data") ?: JSONArray()
                for (j in 0 until data.length()) {
                    val card = data.getJSONObject(j)
                    found[card.getString("id")] = summarize(card)
                }
            }
            progress(unique.size, unique.size)
            found
        }

    /**
     * The Traveling Postman: turn over random cards until one creates a token other than a copy,
     * and return it with those tokens (fetched in one request). Null after [Postman.MAX_TRIES] misses.
     */
    suspend fun postmanDelivery(allCards: Boolean): Delivery? = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(Postman.query(allCards), "UTF-8")
        repeat(Postman.MAX_TRIES) {
            val (code, body) = get("$API/cards/random?q=$q")
            if (code != 200) throw ApiException("Scryfall search failed ($code).")
            val card = JSONObject(body.decodeToString())
            val ids = Postman.tokenIds(card)
            if (ids.isEmpty()) return@repeat
            val identifiers = JSONArray().apply { ids.forEach { put(JSONObject().put("id", it)) } }
            val (tokensCode, tokensBody) = get("$API/cards/collection", JSONObject().put("identifiers", identifiers).toString())
            if (tokensCode != 200) throw ApiException("Scryfall search failed ($tokensCode).")
            val data = JSONObject(tokensBody.decodeToString()).optJSONArray("data") ?: JSONArray()
            val tokens = List(data.length()) { summarize(data.getJSONObject(it)) }
            if (tokens.isNotEmpty()) return@withContext Delivery(summarize(card), tokens)
        }
        null
    }

    /**
     * Art crops for these card names (the copy-makers' icons), from one Scryfall request,
     * kept on the phone afterwards. Names Scryfall doesn't know are left out.
     */
    suspend fun artCrops(names: List<String>): Map<String, String> = withContext(Dispatchers.IO) {
        val file = File(cacheDir, "copy-maker-art-" + sha1(names.joinToString("|")) + ".json")
        val json = if (file.exists()) {
            file.readText()
        } else {
            val ids = JSONArray().apply { names.forEach { put(JSONObject().put("name", it)) } }
            val (code, body) = get("$API/cards/collection", JSONObject().put("identifiers", ids).toString())
            if (code != 200) throw ApiException("Scryfall search failed ($code).")
            body.decodeToString().also { file.writeText(it) }
        }
        val data = JSONObject(json).optJSONArray("data") ?: JSONArray()
        buildMap {
            for (i in 0 until data.length()) {
                val card = data.getJSONObject(i)
                val face = card.optJSONArray("card_faces")?.optJSONObject(0)
                val url = (card.optJSONObject("image_uris") ?: face?.optJSONObject("image_uris"))?.optString("art_crop") ?: continue
                // Match on the full name or either face ("Grist, Voracious Larva // Grist, the Plague Swarm").
                val faces = card.optString("name").split(" // ")
                names.filter { it == card.optString("name") || it in faces }.forEach { put(it, url) }
            }
        }
    }

    private suspend fun get(url: String, postJson: String? = null): Pair<Int, ByteArray> {
        gate.withLock {
            val wait = MIN_INTERVAL_MS - (System.currentTimeMillis() - last)
            if (wait > 0) delay(wait)
            last = System.currentTimeMillis()
        }
        val conn = URL(url).openConnection() as HttpURLConnection
        return try {
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.setRequestProperty("Accept", "application/json;q=0.9,*/*;q=0.8")
            if (postJson != null) {
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(postJson.toByteArray()) }
            }
            conn.connectTimeout = 10_000
            conn.readTimeout = 20_000
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            code to (stream?.use { it.readBytes() } ?: ByteArray(0))
        } catch (e: IOException) {
            throw ApiException("Couldn't reach Scryfall. Is the phone online?")
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val API = "https://api.scryfall.com"
        const val USER_AGENT = "TokenPrinter/2.0 (Android)"
        private const val MIN_INTERVAL_MS = 100L
        /** Scryfall's /cards/collection takes at most 75 identifiers. */
        const val BATCH = 75

        /** Layouts whose two faces are two sides (or ends) you choose between when printing. */
        private val TWO_SIDED = setOf("transform", "modal_dfc", "double_faced_token", "flip", "reversible_card")

        /**
         * Reduce a Scryfall card to what the label needs: the front face, with the other
         * side as [Token.back] for double-faced cards and tokens. Each side uses its own
         * name, type line, text, power/toughness and art, falling back to the card's.
         */
        fun summarize(card: JSONObject): Token {
            val faces = card.optJSONArray("card_faces")
            val front = summarizeFace(card, faces?.optJSONObject(0) ?: JSONObject(), first = true)
            val twoSided = faces != null && faces.length() > 1 && card.optString("layout") in TWO_SIDED
            return if (twoSided) front.copy(back = summarizeFace(card, faces!!.getJSONObject(1), first = false)) else front
        }

        private fun summarizeFace(card: JSONObject, face: JSONObject, first: Boolean): Token {
            // The front face may take what's missing from the card; the back only shares the card's art and artist.
            fun pick(key: String, sources: List<JSONObject>): String? =
                sources.firstOrNull { it.has(key) && !it.isNull(key) }?.optString(key)?.ifEmpty { null }
            val own = if (first) listOf(card, face) else listOf(face)
            val images = face.optJSONObject("image_uris") ?: card.optJSONObject("image_uris")
            return Token(
                id = card.getString("id"),
                name = face.optString("name").ifEmpty { card.optString("name") },
                typeLine = face.optString("type_line").ifEmpty { card.optString("type_line") },
                text = pick("oracle_text", own) ?: "",
                power = pick("power", own),
                toughness = pick("toughness", own),
                artist = pick("artist", listOf(face, card)) ?: "",
                setName = card.optString("set_name"),
                thumbUrl = images?.optString("small")?.ifEmpty { null },
                artUrl = images?.optString("art_crop")?.ifEmpty { null },
                // Each face has its own colours (a white front can transform into a black back).
                colors = (face.optJSONArray("colors") ?: card.optJSONArray("colors"))
                    ?.let { a -> ManaColors.normalize(List(a.length()) { a.getString(it) }) },
            )
        }

        private fun sha1(s: String) = MessageDigest.getInstance("SHA-1")
            .digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}

/** The Scryfall query for [rule]'s copy targets; [allCards] keeps digital-only cards in. */
fun copyQuery(rule: CopyRule, query: String, allCards: Boolean): String =
    rule.targets + (if (allCards) "" else " -is:digital") + " ($query)"
