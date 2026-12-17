package ca.tariqsingh.tokenprinter

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * The voice bubble: a mic button that floats over other apps (LifeTap during a
 * game). Tap it, say a token ("two goblins", "balloon llanowar elves"), and a
 * small card shows the best match with a Print button. Printing runs here, so
 * it carries on while another app is in front.
 *
 * It runs as a foreground service (microphone + connected device) started from
 * the app, which is what lets it listen and print while the app isn't visible.
 */
class BubbleService : Service() {
    private lateinit var deps: Deps
    private lateinit var wm: WindowManager
    private val scope = MainScope()
    private var bubble: TextView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var card: Card? = null
    private var recognizer: SpeechRecognizer? = null
    private var listening = false
    private var work: Job? = null
    private var printing = false

    override fun onBind(intent: Intent?) = null

    override fun onCreate() {
        super.onCreate()
        deps = Deps.get(this)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP || !canRun(this)) {
            if (intent?.action == ACTION_STOP) deps.prefs.bubbleEnabled = false
            stopSelf()
            return START_NOT_STICKY
        }
        startInForeground()
        if (bubble == null) showBubble()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        recognizer?.destroy()
        card?.remove()
        bubble?.let { wm.removeView(it) }
        super.onDestroy()
    }

    private fun startInForeground() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Voice bubble", NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, BubbleService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Token Printer voice bubble is on")
            .setContentText("Tap the bubble and say a token to print.")
            .setContentIntent(open)
            .addAction(0, "Turn off", stop)
            .setOngoing(true)
            .build()

        var types = 0
        if (Build.VERSION.SDK_INT >= 30 && granted(Manifest.permission.RECORD_AUDIO)) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        }
        if (Build.VERSION.SDK_INT >= 29 && (Build.VERSION.SDK_INT < 31 || granted(Manifest.permission.BLUETOOTH_CONNECT))) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, types)
    }

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    // --- The bubble ---------------------------------------------------------

    private fun showBubble() {
        val size = dp(56)
        val view = TextView(this).apply {
            text = "🎤"
            textSize = 24f
            gravity = Gravity.CENTER
            elevation = dp(6).toFloat()
            contentDescription = "Speak a token to print"
        }
        val params = overlayParams(size, size).apply {
            gravity = Gravity.TOP or Gravity.START
            x = resources.displayMetrics.widthPixels - size - dp(8)
            y = resources.displayMetrics.heightPixels / 3
        }
        view.setOnTouchListener(BubbleDrag(params, size))
        wm.addView(view, params)
        bubble = view
        bubbleParams = params
        setListening(false)
    }

    private fun setListening(on: Boolean) {
        listening = on
        bubble?.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (on) LISTENING else IDLE)
        }
    }

    /** Drags the bubble; a touch that doesn't move is a tap. Lets go at the nearest side. */
    private inner class BubbleDrag(private val params: WindowManager.LayoutParams, private val size: Int) :
        View.OnTouchListener {
        private val slop = ViewConfiguration.get(this@BubbleService).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var startX = 0
        private var startY = 0
        private var dragging = false

        override fun onTouch(v: View, e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY
                    startX = params.x; startY = params.y
                    dragging = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (!dragging && (abs(dx) > slop || abs(dy) > slop)) dragging = true
                    if (dragging) {
                        params.x = startX + dx.toInt()
                        params.y = startY + dy.toInt()
                        wm.updateViewLayout(v, params)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (dragging) {
                        val width = resources.displayMetrics.widthPixels
                        params.x = if (params.x + size / 2 < width / 2) dp(8) else width - size - dp(8)
                        wm.updateViewLayout(v, params)
                    } else {
                        v.performClick()
                        onBubbleTap()
                    }
                }
            }
            return true
        }
    }

    private fun overlayParams(width: Int, height: Int) = WindowManager.LayoutParams(
        width,
        height,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT,
    )

    // --- Listening ----------------------------------------------------------

    private fun onBubbleTap() {
        if (listening) {
            recognizer?.cancel()
            setListening(false)
            card().message("Stopped listening.")
            return
        }
        if (printing) {
            card().show()
            return
        }
        work?.cancel()
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            card().message("Speech recognition isn't available on this phone.", failed = true)
            return
        }
        if (!granted(Manifest.permission.RECORD_AUDIO)) {
            card().message("Token Printer needs the microphone. Turn the bubble off and on in the app.", failed = true)
            return
        }
        val r = recognizer ?: SpeechRecognizer.createSpeechRecognizer(this).also { recognizer = it }
        r.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle) {
                setListening(false)
                val heard = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val command = heard.firstNotNullOfOrNull { VoiceCommand.parse(it) }
                if (command == null) {
                    val said = heard.firstOrNull()
                    card().message(
                        if (said.isNullOrBlank()) "Didn't hear a token. Tap the bubble and try again."
                        else "Didn't catch a token in \"$said\". Tap the bubble and try again.",
                        failed = true,
                    )
                } else {
                    find(command)
                }
            }

            override fun onError(error: Int) {
                setListening(false)
                card().message(speechError(error), failed = true)
            }

            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
        setListening(true)
        card().message("Listening… say a token (\"two goblins\", \"ooze 4/4\") or \"momir 3\".")
        r.startListening(intent)
    }

    private fun speechError(code: Int) = when (code) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            "Didn't hear a token. Tap the bubble and try again."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
            "Token Printer needs the microphone. Turn the bubble off and on in the app."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Speech recognition needs the internet (or Google's offline speech pack)."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognition is busy. Try again."
        else -> "Speech recognition failed ($code). Try again."
    }

    // --- Finding and printing -----------------------------------------------

    private fun find(command: VoiceCommand) {
        work?.cancel()
        command.turn?.let { return turn(it) }
        command.momir?.let { return momir(it) }
        if (command.postman) return postman()
        work = scope.launch {
            var command = command
            val what = when {
                command.emblem -> "emblems"
                command.rule != null -> command.rule!!.targetNoun
                else -> "tokens"
            }
            card().message("Looking up \"${command.query}\"…")
            val found = try {
                val rule = command.rule
                when {
                    command.emblem -> deps.scryfall.searchEmblems(command.query)
                    // "Two copies of clues": a copy of a token is that token, so tokens come first.
                    rule == CopyRule.TOKEN_COPY -> {
                        val tokens = deps.scryfall.search(command.query.split(" ").joinToString(" ", transform = VoiceCommand::singular))
                        if (tokens.isNotEmpty()) tokens.also { command = command.copy(rule = null) }
                        else deps.scryfall.searchCopyTargets(rule, command.query, deps.prefs.allCards)
                    }
                    rule != null -> deps.scryfall.searchCopyTargets(rule, command.query, deps.prefs.allCards)
                    else -> deps.scryfall.search(command.query)
                }
            } catch (e: ApiException) {
                card().message(e.message ?: "Search failed.", failed = true)
                return@launch
            }
            if (found.isEmpty()) {
                card().message("No $what match \"${command.query}\".", failed = true)
                return@launch
            }
            val key = (command.rule?.key ?: if (command.emblem) "emblem" else "token") + ":" + command.query
            val remembered = deps.prefs.voiceChoice(key)
            // Your last pick first; when a power/toughness was said, tokens that print it (or a "*") next.
            val ordered = found.sortedWith(
                compareByDescending<Token> { it.id == remembered }
                    .thenByDescending { command.power != null && it.power == command.power && it.toughness == command.toughness }
                    .thenByDescending { command.power != null && it.variablePt },
            )
            show(command, key, ordered, 0)
        }
    }

    private suspend fun show(command: VoiceCommand, key: String, matches: List<Token>, index: Int) {
        val match = matches[index]
        val copied = command.rule?.copy(match) ?: match
        val base = if (command.back) copied.flipped() else copied
        val prefix = if (command.copies > 1) "${command.copies} × " else ""
        val next = if (matches.size > 1) {
            { work = scope.launch { show(command, key, matches, (index + 1) % matches.size) } }
        } else {
            null
        }
        present(Candidate(prefix, base, command.copies, key, match.id, next), startingPt(base, command.power, command.toughness))
    }

    /** "Next turn" / "reset turns": Commander Momir's turn counter. */
    private fun turn(action: VoiceCommand.TurnAction) {
        val turn = when (action) {
            VoiceCommand.TurnAction.NEXT -> MomirGame.next(deps.prefs.momirTurn)
            VoiceCommand.TurnAction.RESET -> MomirGame.FIRST_TURN
        }
        deps.prefs.momirTurn = turn
        work = scope.launch {
            val c = card()
            c.message(if (action == VoiceCommand.TurnAction.RESET) "New game: turn $turn." else "Turn $turn. \"Momir\" makes a ${MomirGame.manaValueFor(turn)}-drop.")
            delay(2_500)
            c.remove()
        }
    }

    /**
     * Momir: one random creature with mana value [spoken] (or the current turn's, for a bare
     * "momir"), as a token. Commander mode keeps to Commander-legal creatures and notes the
     * turn. No Next: a reroll would be cheating.
     */
    private fun momir(spoken: Int) {
        val commander = deps.prefs.momirCommander
        val turn = deps.prefs.momirTurn
        val mv = if (spoken == VoiceCommand.MOMIR_THIS_TURN) MomirGame.manaValueFor(turn) else spoken
        work = scope.launch {
            card().message("Momir: finding a random creature with mana value $mv…")
            val creature = try {
                deps.scryfall.random(MomirGame.query(mv, commander, deps.prefs.allCards))
            } catch (e: ApiException) {
                card().message(e.message ?: "Search failed.", failed = true)
                return@launch
            }
            if (creature == null) {
                card().message("No creatures have mana value $mv.", failed = true)
                return@launch
            }
            val token = MomirGame.token(creature, if (commander) turn else null)
            deps.prefs.addMomirRoll(MomirRoll(token, mv, if (commander) turn else null, System.currentTimeMillis()))
            val prefix = if (commander) "Turn $turn · Momir $mv: " else "Momir $mv: "
            present(Candidate(prefix, token, 1, null, null, null), startingPt(token, null, null))
        }
    }

    /**
     * The Traveling Postman: random cards until one makes a token other than a copy; its tokens
     * come up one at a time (Next) to choose from.
     */
    private fun postman() {
        work = scope.launch {
            card().message("Postman: turning over random cards…")
            val delivery = try {
                deps.scryfall.postmanDelivery(deps.prefs.allCards)
            } catch (e: ApiException) {
                card().message(e.message ?: "Search failed.", failed = true)
                return@launch
            }
            if (delivery == null) {
                card().message("No token-maker came up in ${Postman.MAX_TRIES} random cards. Say \"postman\" again.", failed = true)
                return@launch
            }
            showDelivery(delivery, 0)
        }
    }

    private suspend fun showDelivery(delivery: Delivery, index: Int) {
        val token = delivery.tokens[index]
        val count = delivery.tokens.size
        val prefix = "Postman (${delivery.source.name}${if (count > 1) ", ${index + 1} of $count" else ""}): "
        val next = if (count > 1) {
            { work = scope.launch { showDelivery(delivery, (index + 1) % count) } }
        } else {
            null
        }
        present(Candidate(prefix, token, 1, null, null, next), startingPt(token, null, null))
    }

    /** What the card offers: [base] before any power/toughness is set, and where printing records the pick. */
    private data class Candidate(
        val prefix: String,
        val base: Token,
        val copies: Int,
        val key: String?,
        val matchId: String?,
        val next: (() -> Unit)?,
    )

    /** Steppers start at the spoken P/T, else the printed numbers; null when the token's P/T needs no setting. */
    private fun startingPt(token: Token, power: String?, toughness: String?): Pair<Int, Int>? {
        if (power == null && !token.variablePt) return null
        val p = power?.toIntOrNull() ?: token.power?.toIntOrNull() ?: 1
        val t = toughness?.toIntOrNull() ?: token.toughness?.toIntOrNull() ?: 1
        return p to t
    }

    private suspend fun present(c: Candidate, pt: Pair<Int, Int>?, redraw: Boolean = false) {
        val token = pt?.let { c.base.withPt(it.first.toString(), it.second.toString()) } ?: c.base
        if (!redraw) card().message("Drawing ${token.name}…")
        val art = deps.scryfall.art(token.artUrl)
        val label = withContext(Dispatchers.Default) { LabelRenderer.render(token, art, deps.prefs.showColor) }
        // The card in colour beside the black-and-white label, so both are seen at a glance.
        val color = deps.scryfall.art(token.colorUrl)
        val onPt = pt?.let { { newPt: Pair<Int, Int> -> work = scope.launch { present(c, newPt, redraw = true) } } }
        val print = { print(token, label, c.copies, c.key, c.matchId) }
        // Double-faced: Flip shows the other side, with its own P/T.
        val onFlip = c.base.back?.let {
            {
                val flipped = c.copy(base = c.base.flipped())
                work = scope.launch { present(flipped, startingPt(flipped.base, null, null)) }
            }
        }
        card().candidate(c.prefix + token.name, listOfNotNull(token.typeLine, token.pt).joinToString("  ·  "), color, label, print, c.next, pt, onPt, onFlip)
    }

    private fun print(token: Token, label: Bitmap, copies: Int, key: String?, matchId: String?) {
        if (printing) return
        printing = true
        work = scope.launch {
            val c = card()
            c.printing("Sending to the printer…")
            try {
                val black = withContext(Dispatchers.Default) { toPrintBits(label) }
                deps.printer.print(black, label.height, copies) { message, fraction ->
                    c.printing("$message ${(fraction * 100).toInt()}%")
                }
                deps.prefs.addRecent(token)
                if (key != null && matchId != null) deps.prefs.setVoiceChoice(key, matchId)
                c.message(if (copies == 1) "Printed ${token.name}." else "Printed $copies × ${token.name}.")
                printing = false
                delay(3_000)
                c.remove()
            } catch (e: ApiException) {
                c.message(e.message?.let { if (it.startsWith("Print failed")) it else "Print failed: $it" } ?: "Print failed.", failed = true)
            } catch (e: SecurityException) {
                c.message("Print failed: Bluetooth permission was refused.", failed = true)
            } finally {
                printing = false
            }
        }
    }

    // --- The card -----------------------------------------------------------

    private fun card(): Card = card ?: Card().also { card = it }

    /** The small panel under the bubble: a message, or a match with Print / Next / Cancel. */
    private inner class Card {
        private val ctx = ContextThemeWrapper(this@BubbleService, android.R.style.Theme_Material_Light)
        private val title = TextView(ctx).apply { textSize = 16f; setTypeface(typeface, Typeface.BOLD); setTextColor(Color.BLACK) }
        private val subtitle = TextView(ctx).apply { textSize = 13f; setTextColor(Color.DKGRAY) }
        private val colorImage = ImageView(ctx).apply { adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER; contentDescription = "Card" }
        private val image = ImageView(ctx).apply { adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER; contentDescription = "Label preview" }
        /** The card in colour on the left, the black-and-white label on the right. */
        private val images = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            addView(colorImage, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply { marginEnd = dp(8) })
            addView(image, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
        }
        private val status = TextView(ctx).apply { textSize = 14f; setPadding(0, dp(8), 0, 0) }
        private var pt: Pair<Int, Int>? = null
        private var onPt: ((Pair<Int, Int>) -> Unit)? = null
        private val powerText = TextView(ctx).apply { textSize = 18f; setTextColor(Color.BLACK); setPadding(dp(8), 0, dp(8), 0) }
        private val toughnessText = TextView(ctx).apply { textSize = 18f; setTextColor(Color.BLACK); setPadding(dp(8), 0, dp(8), 0) }
        private fun stepper(text: String, change: (Pair<Int, Int>) -> Pair<Int, Int>) = Button(ctx).apply {
            this.text = text
            minWidth = 0
            minimumWidth = dp(44)
            setOnClickListener { pt?.let { old -> onPt?.invoke(change(old)) } }
        }
        private val ptRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(ctx).apply { text = "P"; setTextColor(Color.DKGRAY) })
            addView(stepper("−") { (p, t) -> (p - 1).coerceAtLeast(0) to t })
            addView(powerText)
            addView(stepper("+") { (p, t) -> (p + 1).coerceAtMost(99) to t })
            addView(TextView(ctx).apply { text = "   T"; setTextColor(Color.DKGRAY) })
            addView(stepper("−") { (p, t) -> p to (t - 1).coerceAtLeast(0) })
            addView(toughnessText)
            addView(stepper("+") { (p, t) -> p to (t + 1).coerceAtMost(99) })
        }
        private val printButton = Button(ctx).apply { text = "Print" }
        private val nextButton = Button(ctx).apply { text = "Next" }
        private val flipButton = Button(ctx).apply { text = "Flip" }
        private val closeButton = Button(ctx).apply { text = "Cancel" }
        private val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(8))
            elevation = dp(8).toFloat()
            background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = dp(20).toFloat() }
            addView(title)
            addView(subtitle)
            addView(images, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(220)).apply { topMargin = dp(8) })
            addView(ptRow)
            addView(status)
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.END
                addView(closeButton)
                addView(flipButton)
                addView(nextButton)
                addView(printButton)
            })
        }
        private var shown = false

        init {
            closeButton.setOnClickListener {
                if (!printing) work?.cancel()
                remove()
            }
        }

        fun show() {
            if (shown) return
            val width = minOf(resources.displayMetrics.widthPixels - dp(32), dp(360))
            val params = overlayParams(width, WindowManager.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = dp(72)
            }
            wm.addView(root, params)
            shown = true
        }

        fun remove() {
            if (shown) wm.removeView(root)
            shown = false
            if (card === this) card = null
        }

        fun message(text: String, failed: Boolean = false) {
            title.visibility = View.GONE
            subtitle.visibility = View.GONE
            images.visibility = View.GONE
            ptRow.visibility = View.GONE
            status.text = text
            status.setTextColor(if (failed) ERROR else Color.BLACK)
            printButton.visibility = View.GONE
            nextButton.visibility = View.GONE
            flipButton.visibility = View.GONE
            closeButton.text = if (failed) "Close" else "Cancel"
            closeButton.visibility = View.VISIBLE
            show()
        }

        fun candidate(
            name: String,
            details: String,
            color: Bitmap?,
            label: Bitmap,
            onPrint: () -> Unit,
            onNext: (() -> Unit)?,
            pt: Pair<Int, Int>? = null,
            onPt: ((Pair<Int, Int>) -> Unit)? = null,
            onFlip: (() -> Unit)? = null,
        ) {
            flipButton.visibility = if (onFlip != null) View.VISIBLE else View.GONE
            flipButton.isEnabled = true
            flipButton.setOnClickListener { onFlip?.invoke() }
            this.pt = pt
            this.onPt = onPt
            ptRow.visibility = if (pt != null) View.VISIBLE else View.GONE
            pt?.let { (p, t) -> powerText.text = "$p"; toughnessText.text = "$t" }
            title.text = name
            title.visibility = View.VISIBLE
            subtitle.text = details
            subtitle.visibility = View.VISIBLE
            colorImage.setImageBitmap(color)
            colorImage.visibility = if (color != null) View.VISIBLE else View.GONE
            image.setImageBitmap(label)
            images.visibility = View.VISIBLE
            status.text = ""
            printButton.visibility = View.VISIBLE
            printButton.isEnabled = true
            printButton.setOnClickListener { onPrint() }
            nextButton.visibility = if (onNext != null) View.VISIBLE else View.GONE
            nextButton.isEnabled = true
            nextButton.setOnClickListener { onNext?.invoke() }
            closeButton.text = "Cancel"
            closeButton.visibility = View.VISIBLE
            show()
        }

        fun printing(text: String) {
            status.text = text
            status.setTextColor(Color.BLACK)
            printButton.isEnabled = false
            nextButton.isEnabled = false
            flipButton.isEnabled = false
            ptRow.visibility = View.GONE
            closeButton.visibility = View.GONE
            show()
        }
    }

    companion object {
        private const val CHANNEL = "voice_bubble"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "ca.tariqsingh.tokenprinter.STOP_BUBBLE"
        private const val IDLE = 0xFF6750A4.toInt()
        private const val LISTENING = 0xFFD32F2F.toInt()
        private const val ERROR = 0xFFB3261E.toInt()

        /** The bubble needs "Display over other apps" and the microphone; printing also needs Bluetooth. */
        fun canRun(context: Context): Boolean =
            Settings.canDrawOverlays(context) &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, BubbleService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BubbleService::class.java))
        }
    }
}
