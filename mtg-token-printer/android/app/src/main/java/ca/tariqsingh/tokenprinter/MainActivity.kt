package ca.tariqsingh.tokenprinter

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.net.Uri
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.key
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import org.json.JSONObject
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.Coil
import coil.ImageLoader
import coil.compose.AsyncImage
import okhttp3.OkHttpClient
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val deps = Deps.get(this)
        // Scryfall's image server refuses OkHttp's default User-Agent (400), which left every
        // thumbnail blank; send the app's own, as the API calls do.
        Coil.setImageLoader(
            ImageLoader.Builder(this)
                .okHttpClient {
                    OkHttpClient.Builder()
                        .addInterceptor { chain ->
                            chain.proceed(chain.request().newBuilder().header("User-Agent", Scryfall.USER_AGENT).build())
                        }
                        .build()
                }
                .build(),
        )
        // The bubble's service stops with the app process; bring it back if it was left on.
        if (deps.prefs.bubbleEnabled && BubbleService.canRun(this)) BubbleService.start(this)
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) { App(deps) }
            }
        }
    }
}

/** Bluetooth permissions this Android version needs before scanning and connecting. */
private val bluetoothPermissions: Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

private sealed interface Screen {
    data object Home : Screen
    data object Settings : Screen
    data class Detail(val token: Token) : Screen
}

/** Saves the open screen (and a detail screen's token) so folding/unfolding the phone doesn't lose it. */
private val ScreenSaver = Saver<Screen, String>(
    save = {
        when (it) {
            Screen.Home -> "home"
            Screen.Settings -> "settings"
            is Screen.Detail -> it.token.toJson().toString()
        }
    },
    restore = {
        when (it) {
            "home" -> Screen.Home
            "settings" -> Screen.Settings
            else -> Screen.Detail(Token.fromJson(JSONObject(it)))
        }
    },
)

/** Search results kept across leaving and coming back to a tab. */
private val TokenListSaver = Saver<List<Token>, ArrayList<String>>(
    save = { list -> ArrayList(list.map { it.toJson().toString() }) },
    restore = { saved -> saved.map { Token.fromJson(JSONObject(it)) } },
)

private val TABS = listOf("Search", "Emblems", "Copies", "Momir", "Make your own")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun App(deps: Deps) {
    var screen by rememberSaveable(stateSaver = ScreenSaver) { mutableStateOf<Screen>(Screen.Home) }
    // The tab and everything typed or found on each tab outlive a trip to a token and back.
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabState = rememberSaveableStateHolder()
    BackHandler(enabled = screen != Screen.Home) { screen = Screen.Home }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (val s = screen) {
                            Screen.Home -> "Token Printer"
                            Screen.Settings -> "Printer & voice"
                            is Screen.Detail -> s.token.name
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    if (screen != Screen.Home) {
                        IconButton(onClick = { screen = Screen.Home }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    if (screen == Screen.Home) {
                        IconButton(onClick = { screen = Screen.Settings }) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings")
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (val s = screen) {
                Screen.Home -> HomeScreen(deps, tab, { tab = it }, tabState) { screen = Screen.Detail(it) }
                Screen.Settings -> PrinterScreen(deps.prefs)
                is Screen.Detail -> DetailScreen(deps, s.token, TABS[tab]) { screen = Screen.Home }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    deps: Deps,
    tab: Int,
    selectTab: (Int) -> Unit,
    tabState: SaveableStateHolder,
    open: (Token) -> Unit,
) {
    Column {
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 0.dp) {
            TABS.forEachIndexed { i, name -> Tab(selected = tab == i, onClick = { selectTab(i) }, text = { Text(name) }) }
        }
        tabState.SaveableStateProvider(tab) { TabContent(deps, tab, open) }
    }
}

@Composable
private fun TabContent(deps: Deps, tab: Int, open: (Token) -> Unit) {
    run {
        when (tab) {
            0 -> SearchTab(deps, open)
            1 -> EmblemTab(deps, open)
            2 -> CopiesTab(deps, open)
            3 -> MomirTab(deps, open)
            else -> CustomTab(open)
        }
    }
}

/**
 * Momir Basic: pick the mana value you paid X for, and get one random creature with that
 * mana value as a token. The detail screen has Print and Back only, so there's no reroll.
 */
@Composable
private fun MomirTab(deps: Deps, open: (Token) -> Unit) {
    val scope = rememberCoroutineScope()
    var mv by rememberSaveable { mutableIntStateOf(2) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxWidth().padding(16.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "Momir Vig: pay X, discard a card, and make a token copy of a random creature with mana value X.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Text("Mana value", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 24.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
            OutlinedButton(onClick = { mv--; error = null }, enabled = mv > 0 && !loading, modifier = Modifier.size(72.dp)) {
                Text("−", style = MaterialTheme.typography.headlineMedium)
            }
            Text(
                "$mv",
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(120.dp).padding(horizontal = 8.dp),
                textAlign = TextAlign.Center,
            )
            OutlinedButton(
                onClick = { mv++; error = null },
                enabled = mv < VoiceCommand.MAX_MANA_VALUE && !loading,
                modifier = Modifier.size(72.dp),
            ) {
                Text("+", style = MaterialTheme.typography.headlineMedium)
            }
        }
        Button(
            onClick = {
                loading = true
                error = null
                scope.launch {
                    try {
                        val creature = deps.scryfall.random(CopyRule.momirQuery(mv))
                        if (creature == null) error = "No creatures have mana value $mv." else open(CopyRule.MOMIR.copy(creature))
                    } catch (e: ApiException) {
                        error = e.message
                    } finally {
                        loading = false
                    }
                }
            },
            enabled = !loading,
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(top = 8.dp),
        ) { Text(if (loading) "Finding a creature…" else "Make a random $mv-drop") }
        if (loading) CircularProgressIndicator(Modifier.padding(16.dp))
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 12.dp)) }
        Text(
            "No rerolls: the token you get is the one you print. Say \"momir 3\" to the bubble for the same thing.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}

@Composable
private fun SearchTab(deps: Deps, open: (Token) -> Unit) = CardSearch(
    label = "Search tokens (e.g. goblin, treasure, 1/1 soldier)",
    noun = "tokens",
    search = deps.scryfall::search,
    recent = remember { deps.prefs.recent() },
    open = open,
    preview = { token -> labelPreview(deps, token) },
)

/** A small copy of the label as it printed (Balloon, Momir, edited P/T and all), for the history list. */
private suspend fun labelPreview(deps: Deps, token: Token): Bitmap = withContext(Dispatchers.Default) {
    val label = LabelRenderer.render(token, deps.scryfall.art(token.artUrl))
    Bitmap.createScaledBitmap(label, label.width / 4, label.height / 4, true).also { if (it !== label) label.recycle() }
}

/** Planeswalker emblems, searched by the planeswalker's name. */
@Composable
private fun EmblemTab(deps: Deps, open: (Token) -> Unit) = CardSearch(
    label = "Search emblems (e.g. elspeth, chandra)",
    noun = "emblems",
    search = deps.scryfall::searchEmblems,
    recent = emptyList(),
    open = open,
)

/** Pick any creature and the label is the token copy `rule` makes of it. */
@Composable
private fun CopiesTab(deps: Deps, open: (Token) -> Unit) {
    var rule by remember { mutableStateOf(CopyRule.byKey(deps.prefs.copyMaker) ?: CopyRule.BALLOON) }
    var picking by remember { mutableStateOf(false) }
    Column {
        // Which card is making the copy: Balloon Man, Brenard, Preston, Ratadrabik and the rest.
        Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
            OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(rule.name, fontWeight = FontWeight.SemiBold)
                    if (rule.alsoFrom.isNotEmpty()) {
                        Text("also " + rule.alsoFrom.joinToString(", "), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text("▾", style = MaterialTheme.typography.titleLarge)
            }
            DropdownMenu(expanded = picking, onDismissRequest = { picking = false }) {
                CopyRule.ALL.forEach { r ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(r.name, fontWeight = if (r == rule) FontWeight.Bold else FontWeight.Normal)
                                Text(r.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                        onClick = {
                            rule = r
                            deps.prefs.copyMaker = r.key
                            picking = false
                        },
                    )
                }
            }
        }
        Text(rule.summary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        CardSearch(
            label = "Search creatures to copy (e.g. Llanowar Elves)",
            noun = "creatures",
            search = deps.scryfall::searchCreatures,
            recent = emptyList(),
            open = { open(rule.copy(it)) },
        )
    }
}

@Composable
private fun CardSearch(
    label: String,
    noun: String,
    search: suspend (String) -> List<Token>,
    recent: List<Token>,
    open: (Token) -> Unit,
    hint: String? = null,
    /** Draws a recently printed token's label for its row; null shows the Scryfall thumbnail. */
    preview: (suspend (Token) -> Bitmap)? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var results by rememberSaveable(stateSaver = TokenListSaver) { mutableStateOf<List<Token>>(emptyList()) }
    // What [results] were found for, so coming back to the tab doesn't search again.
    var searched by rememberSaveable { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(query) {
        if (query.trim() == searched && query.trim().length >= 2) return@LaunchedEffect
        error = null
        if (query.trim().length < 2) {
            results = emptyList()
            searched = ""
            return@LaunchedEffect
        }
        delay(400) // wait for typing to pause; a new keystroke cancels this
        loading = true
        try {
            results = search(query.trim())
            searched = query.trim()
            if (results.isEmpty()) error = "No $noun match \"${query.trim()}\"."
        } catch (e: ApiException) {
            error = e.message
        } finally {
            loading = false
        }
    }

    Column(Modifier.padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(label) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
        if (hint != null && query.trim().length < 2) {
            Text(hint, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 12.dp))
        }
        if (loading) CircularProgressIndicator(Modifier.padding(16.dp).align(Alignment.CenterHorizontally))
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 12.dp)) }

        val showingRecent = query.trim().length < 2
        val list = if (showingRecent) recent else results
        if (showingRecent && recent.isNotEmpty()) {
            Text("Printed recently", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
        }
        LazyColumn {
            items(list, key = { (it.id ?: "custom") + it.name + it.typeLine }) { token ->
                TokenRow(token, if (showingRecent) preview else null) { open(token) }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun TokenRow(token: Token, preview: (suspend (Token) -> Bitmap)? = null, onClick: () -> Unit) {
    val label by produceState<Bitmap?>(null, token, preview) {
        if (preview != null) value = try { preview(token) } catch (e: Exception) { null }
    }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val image = label
        if (image != null) {
            Image(
                image.asImageBitmap(),
                contentDescription = "Label preview",
                modifier = Modifier.width(56.dp).aspectRatio(LabelRenderer.WIDTH.toFloat() / LabelRenderer.HEIGHT)
                    .border(1.dp, MaterialTheme.colorScheme.outline),
            )
            Spacer(Modifier.width(12.dp))
        } else if (token.thumbUrl != null) {
            // The card's own thumbnail while the label draws (or for search results).
            AsyncImage(model = token.thumbUrl, contentDescription = null, modifier = Modifier.width(56.dp).aspectRatio(0.716f))
            Spacer(Modifier.width(12.dp))
        } else if (preview != null) {
            Spacer(Modifier.width(68.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(token.name, fontWeight = FontWeight.SemiBold)
            Text(token.typeLine, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (token.setName.isNotEmpty()) {
                Text(token.setName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        token.pt?.let { Text(it, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp)) }
    }
}

@Composable
private fun CustomTab(open: (Token) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var typeLine by rememberSaveable { mutableStateOf("Token Creature — ") }
    var power by rememberSaveable { mutableStateOf("") }
    var toughness by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }

    Column(
        Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(typeLine, { typeLine = it }, label = { Text("Type line") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(power, { power = it.take(4) }, label = { Text("Power") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(toughness, { toughness = it.take(4) }, label = { Text("Toughness") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(text, { text = it }, label = { Text("Rules text (optional)") }, minLines = 3, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                open(
                    Token(
                        id = null,
                        name = name.trim(),
                        typeLine = typeLine.trim().removeSuffix("—").trim(),
                        text = text.trim(),
                        power = power.trim().ifEmpty { null },
                        toughness = toughness.trim().ifEmpty { null },
                    ),
                )
            },
            enabled = name.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Preview") }
    }
}

@Composable
private fun DetailScreen(deps: Deps, token: Token, from: String, back: () -> Unit) {
    // Double-faced cards and tokens: choose which side to print. Each side starts fresh (its own P/T).
    var showBack by rememberSaveable { mutableStateOf(false) }
    val sides = token.back?.let { token.name to it.name }
    key(showBack) {
        FaceDetail(deps, if (showBack) token.flipped() else token, from, back, sides, showBack) { showBack = it }
    }
}

@Composable
private fun FaceDetail(
    deps: Deps,
    original: Token,
    from: String,
    back: () -> Unit,
    sides: Pair<String, String>?,
    showBack: Boolean,
    chooseSide: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // "*" tokens need their numbers; any other token can have its P/T changed with Edit P/T.
    var editingPt by remember { mutableStateOf(original.variablePt) }
    var power by remember { mutableStateOf(original.power.takeUnless { Token.isVariable(it) }.orEmpty()) }
    var toughness by remember { mutableStateOf(original.toughness.takeUnless { Token.isVariable(it) }.orEmpty()) }
    val token = if (editingPt) original.withPt(power, toughness) else original
    var label by remember { mutableStateOf<Bitmap?>(null) }
    var copies by remember { mutableIntStateOf(1) }
    var printed by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var failed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    // Keep the screen on while printing so Android doesn't slow the app mid-label.
    val view = LocalView.current
    DisposableEffect(busy) {
        view.keepScreenOn = busy
        onDispose { view.keepScreenOn = false }
    }

    LaunchedEffect(token) {
        delay(250) // let typing in the P/T fields pause before redrawing
        val art = deps.scryfall.art(token.artUrl)
        label = withContext(Dispatchers.Default) { LabelRenderer.render(token, art) }
    }

    fun startPrint() {
        val bitmap = label ?: return
        busy = true
        failed = false
        scope.launch {
            try {
                val black = withContext(Dispatchers.Default) { toPrintBits(bitmap) }
                deps.printer.print(black, bitmap.height, copies) { message, fraction ->
                    status = message
                    progress = fraction
                }
                deps.prefs.addRecent(token)
                status = if (copies == 1) "Printed." else "Printed $copies copies."
                printed = true
            } catch (e: ApiException) {
                failed = true
                status = e.message?.let { if (it.startsWith("Print failed")) it else "Print failed: $it" }
            } catch (e: SecurityException) {
                failed = true
                status = "Print failed: Bluetooth permission was refused."
            } finally {
                busy = false
            }
        }
    }

    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.all { it }) {
            startPrint()
        } else {
            failed = true
            status = "Print failed: Token Printer needs Bluetooth permission to reach the printer."
        }
    }

    Column(
        Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (sides != null) {
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showBack,
                    onClick = { chooseSide(false) },
                    enabled = !busy,
                    label = { Text("Front: ${sides.first}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = showBack,
                    onClick = { chooseSide(true) },
                    enabled = !busy,
                    label = { Text("Back: ${sides.second}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Box(
            Modifier.fillMaxWidth(0.75f).aspectRatio(LabelRenderer.WIDTH.toFloat() / LabelRenderer.HEIGHT).border(1.dp, MaterialTheme.colorScheme.outline),
            contentAlignment = Alignment.Center,
        ) {
            val bitmap = label
            if (bitmap != null) {
                Image(bitmap.asImageBitmap(), contentDescription = "Label preview", modifier = Modifier.fillMaxSize())
            } else {
                CircularProgressIndicator()
            }
        }

        if (editingPt) {
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = power,
                    onValueChange = { power = it.take(4) },
                    label = { Text("Power") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
                Text("/", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 8.dp))
                OutlinedTextField(
                    value = toughness,
                    onValueChange = { toughness = it.take(4) },
                    label = { Text("Toughness") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
            }
            if (original.variablePt) {
                Text(
                    "Printed as ${original.pt}. Fill in the numbers for this one; the rules text stays on the label.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        if (!original.variablePt && original.pt != null) {
            TextButton(onClick = { editingPt = !editingPt }, enabled = !busy) {
                Text(if (editingPt) "Use printed P/T (${original.pt})" else "Edit P/T")
            }
        }

        Row(Modifier.padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { copies-- }, enabled = copies > 1 && !busy) { Text("−") }
            Text("$copies ${if (copies == 1) "copy" else "copies"}", modifier = Modifier.padding(horizontal = 20.dp))
            OutlinedButton(onClick = { copies++ }, enabled = copies < 10 && !busy) { Text("+") }
        }

        Button(
            onClick = {
                val missing = bluetoothPermissions.filter {
                    ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
                }
                if (missing.isEmpty()) startPrint() else askPermission.launch(missing.toTypedArray())
            },
            enabled = !busy && label != null && !(editingPt && (Token.isVariable(token.power) || Token.isVariable(token.toughness))),
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text(if (busy) "Printing…" else "Print") }

        if (busy) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = 16.dp))
        status?.let {
            Text(
                it,
                color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
        // One tap back to the tab you came from, with its search or mana value still there.
        if (printed && !busy) {
            OutlinedButton(onClick = back, modifier = Modifier.fillMaxWidth().height(56.dp).padding(top = 8.dp)) {
                Text("Back to $from")
            }
        }
    }
}

@Composable
private fun PrinterScreen(prefs: Prefs) {
    val context = LocalContext.current
    var address by remember { mutableStateOf(prefs.printerAddress) }

    Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Token Printer prints straight to the NIIMBOT B1 over Bluetooth. Load the 50×80 mm labels and turn the printer on.")
        Text(
            "The printer takes one connection at a time, so it has to be free: not connected to the Kitchen Hub or the NIIMBOT app.",
            style = MaterialTheme.typography.bodySmall,
        )
        Text(if (address != null) "Remembered printer: $address" else "No printer remembered yet. The first print finds it.")
        if (address != null) {
            OutlinedButton(onClick = { prefs.printerAddress = null; address = null }) { Text("Forget this printer") }
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        BubbleSettings(prefs)
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Spacer(Modifier.size(8.dp))
        Text(
            "Token data and art come from Scryfall. Token Printer ${context.packageManager.getPackageInfo(context.packageName, 0).versionName}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Turns the voice bubble on or off. Turning it on walks through what it needs:
 * "Display over other apps", the microphone, Bluetooth, and (optionally) the
 * notification that keeps it running.
 */
@Composable
private fun BubbleSettings(prefs: Prefs) {
    val context = LocalContext.current
    var on by remember { mutableStateOf(prefs.bubbleEnabled && BubbleService.canRun(context)) }
    var note by remember { mutableStateOf<String?>(null) }

    fun turnOn() {
        prefs.bubbleEnabled = true
        BubbleService.start(context)
        on = true
        note = null
    }

    val askPermissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val required = listOf(Manifest.permission.RECORD_AUDIO) + bluetoothPermissions
        if (required.all { p -> ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED }) {
            turnOn()
        } else {
            note = "The bubble needs the microphone to hear you and Bluetooth to reach the printer."
        }
    }

    fun askRuntimePermissions() {
        val wanted = listOf(Manifest.permission.RECORD_AUDIO) + bluetoothPermissions +
            if (Build.VERSION.SDK_INT >= 33) listOf(Manifest.permission.POST_NOTIFICATIONS) else emptyList()
        val missing = wanted.filter { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) turnOn() else askPermissions.launch(missing.toTypedArray())
    }

    val askOverlay = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (Settings.canDrawOverlays(context)) {
            askRuntimePermissions()
        } else {
            note = "Turn on \"Allow display over other apps\" for Token Printer to use the bubble."
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Voice bubble", fontWeight = FontWeight.SemiBold)
            Text(
                "A mic button that floats over other apps, like LifeTap. Tap it and say a token: " +
                    "\"two goblins\", \"treasure\", \"elspeth emblem\", \"balloon llanowar elves\", \"ratadrabik sheoldred\" or any copy-maker from the Copies tab and a creature. Add numbers for a * token (\"ooze 4/4\"), or say \"momir 3\" for Momir. " +
                    "It shows the match with a Print button.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Switch(
            checked = on,
            onCheckedChange = { wanted ->
                if (!wanted) {
                    prefs.bubbleEnabled = false
                    BubbleService.stop(context)
                    on = false
                } else if (!Settings.canDrawOverlays(context)) {
                    askOverlay.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                } else {
                    askRuntimePermissions()
                }
            },
            modifier = Modifier.padding(start = 12.dp),
        )
    }
    note?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
}
