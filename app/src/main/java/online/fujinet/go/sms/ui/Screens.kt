package online.fujinet.go.sms.ui

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Eject
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SdCard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import online.fujinet.go.sms.BuildConfig
import online.fujinet.go.sms.MainActivity
import online.fujinet.go.sms.Media
import online.fujinet.go.sms.Prefs
import online.fujinet.go.sms.Session
import online.fujinet.go.sms.core.Console
import online.fujinet.go.sms.core.Machine
import online.fujinet.go.sms.core.Native

@Composable
fun Screens(ui: Ui) {
    val activity = LocalContext.current as MainActivity
    BackHandler { if (ui.gaming) ui.open(Screen.MENU) else ui.close() }
    LaunchedEffect(ui.gaming) { if (ui.gaming) activity.focusGame() }
    when (ui.screen) {
        Screen.MENU -> MenuPage(ui)
        Screen.CARTRIDGES -> CartridgesPage(ui)
        Screen.SETTINGS -> SettingsPage(ui)
        Screen.MAPPING -> MappingPage(ui)
        Screen.BIOS -> BiosPage(ui)
        Screen.WEB -> WebPage(ui)
        Screen.LOG -> LogPage(ui)
        Screen.HELP -> HelpPage(ui)
        Screen.ABOUT -> AboutPage(ui)
        null -> Unit
    }
}

@Composable
private fun MenuPage(ui: Ui) = Page(ui, "FujiNet Go SMS", help = "the-screen") {
    val changes by Session.changes.collectAsState()
    val external = Native.fujinetExternal()

    Item("Cartridges", "Open one of your own, or one you opened before", Icons.Default.FolderOpen, first = true) { ui.open(Screen.CARTRIDGES) }
    if (remember(changes) { Session.cartPath }.isNotEmpty())
        Item("Eject cartridge", "Back to CONFIG", Icons.Default.Eject) { Session.resetToConfig(); ui.closeAll() }
    Item("Import cartridge to SD", "Copy it to FujiNet's SD folder, for CONFIG to boot", Icons.Default.SdCard) { ui.closeAll(); ui.importToSd() }
    Item("Reset to CONFIG", "The way out of a game", Icons.Default.RestartAlt) { Session.resetToConfig(); ui.closeAll() }
    Item("Soft reset", "An opened cartridge starts over; one from FujiNet goes back to CONFIG", Icons.Default.RestartAlt) { Session.softReset(); ui.closeAll() }
    if (!ui.touch) Item("Pause button", "The one on the console", Icons.Default.Pause) { Session.tap(Machine.PAUSE); ui.closeAll() }

    Heading("Controls")
    Item("Controllers and keys", "Gamepads, players, key mapping", Icons.Default.Gamepad) { ui.open(Screen.MAPPING) }
    if (ui.touch) {
        Item("Touch controls", checked = remember(changes) { Prefs.controls.on }) { Prefs.controls.on = !Prefs.controls.on }
        Choice("Touch controls play", players(), remember(changes) { Prefs.player }.coerceIn(players().indices)) { Prefs.player = it }
    }

    Heading("FujiNet")
    Item("Configuration", if (external) "It is external: use its own web page" else "FujiNet's web page: hosts and files", Icons.Default.Public,
        enabled = !external && Native.fujinetRunning()) { ui.open(Screen.WEB) }
    Item("Restart FujiNet", "The console stays on", Icons.Default.RestartAlt, enabled = !external) {
        Session.run { Native.fujinetRestart() }
        ui.closeAll()
    }
    Item("Console log", icon = Icons.AutoMirrored.Filled.Article, enabled = !external) { ui.open(Screen.LOG) }

    Heading("App")
    Item("Settings", icon = Icons.Default.Settings) { ui.open(Screen.SETTINGS) }
    Item("Help", icon = Icons.AutoMirrored.Filled.HelpOutline) { ui.open(Screen.HELP) }
    Item("About", icon = Icons.Default.Info) { ui.open(Screen.ABOUT) }
    Item("Shut down", "Stops the console and FujiNet", Icons.Default.PowerSettingsNew) { ui.shutdown() }
}

/** Who the screen's Control Pad can be: a tablet has room for two of them. */
@Composable
private fun players() = listOf("Player 1", "Player 2") +
    if (LocalConfiguration.current.smallestScreenWidthDp >= 600) listOf("Both players") else emptyList()

@Composable
private fun CartridgesPage(ui: Ui) = Page(ui, "Cartridges", help = "cartridges") {
    var version by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val carts = remember(version) { Media.carts(context) }
    Item("Open a file…", ".sms, .sg, .bin, .rom or a .zip of one", Icons.Default.FolderOpen, first = true) {
        ui.closeAll(); ui.openCartridge()
    }
    Heading("Opened before")
    if (carts.isEmpty()) Text("None yet.", Modifier.padding(horizontal = 14.dp), color = Dim)
    val current = Session.cartPath
    for (cart in carts) Item(cart.nameWithoutExtension, if (cart.path == current) "Playing" else "", end = {
        if (cart.path != current) IconButton({ Media.remove(cart); version++ }) { Icon(Icons.Default.Delete, "Remove ${cart.name}", tint = Dim) }
    }) { Session.run { Media.play(cart) }; ui.closeAll() }
}

@Composable
private fun SettingsPage(ui: Ui) = Page(ui, "Settings", help = "settings") {
    val changes by Session.changes.collectAsState()
    val activity = LocalContext.current as MainActivity
    fun number(key: String, def: Int) = Native.getInt(key, def)
    fun apply(key: String, value: Int) { Native.setInt(key, value); Session.restart() }
    Heading("Console")
    val console = Console.all[remember(changes) { number("console", 0) }.coerceIn(Console.all.indices)]
    Choice("Console", Console.all.map { it.name }, console.index, "Restarts it") { apply("console", it) }
    if (console.biosSocket) {
        val fits = remember(changes, console) {
            (0 until Native.biosCount()).filter { Native.biosConsoles(it) shr console.index and 1 != 0 && Native.biosAvailable(it) }
        }
        val now = remember(changes, console) { Native.consoleBios(console.index) }
        Choice("BIOS", listOf("None") + fits.map(Native::biosTitle), fits.indexOfFirst { Native.biosName(it) == now } + 1,
            if (fits.isEmpty()) "None imported for this console. It does not need one" else "The console's own start-up screen. Restarts it") {
            Native.setConsoleBios(console.index, if (it == 0) "" else Native.biosName(fits[it - 1]))
            Session.restart()
        }
    }
    if (console.fmUnit) {
        val fitted = remember(changes) { number("fm_unit", 1) } != 0
        val mutes = remember(changes) { number("fm_unit_mutes_psg", 0) } != 0
        Item("FM Sound Unit", "The YM2413 add-on. Restarts the console", checked = fitted) { apply("fm_unit", if (fitted) 0 else 1) }
        Item("FM mutes the PSG", "Only the FM sound is heard while a game has it on", enabled = fitted, checked = mutes) {
            apply("fm_unit_mutes_psg", if (mutes) 0 else 1)
        }
    }
    Item("BIOS and FM files", "Which ones are in, and importing another") { ui.open(Screen.BIOS) }

    Heading("Picture")
    fun display(smooth: Boolean, aspect: Boolean) { Native.setDisplayOptions(smooth, aspect); Session.changed() }
    val smooth = remember(changes) { number("smooth", 0) != 0 }
    val aspect = remember(changes) { number("aspect", 0) == 0 }
    Item("TV aspect", "Wide pixels, as a television showed them; square when off", checked = aspect) { display(smooth, !aspect) }
    Item("Smooth scaling", "Blends the pixels when the picture is stretched", checked = smooth) { display(!smooth, aspect) }
    if (!ui.tv) Item("Full screen", "Hides the status and navigation bars", checked = Prefs.fullscreen.on) {
        Prefs.fullscreen.on = !Prefs.fullscreen.on
        activity.systemBars()
    }

    Heading("Sound")
    var volume by remember { mutableFloatStateOf(number("volume", 100).toFloat()) }
    Item("Volume", "${volume.toInt()}%", end = {
        Slider(volume, { volume = it; Native.setVolume(it.toInt()) }, Modifier.weightless(), valueRange = 0f..100f)
    })
    Item("Sound behind other apps", "The console runs on there either way", checked = Prefs.soundBehind.on) { Prefs.soundBehind.on = !Prefs.soundBehind.on }

    if (ui.touch) {
        Heading("Touch")
        Item("Vibrate", checked = Prefs.haptics.on) { Prefs.haptics.on = !Prefs.haptics.on }
        Item("Swap sides", "The D-pad under the right thumb, 1 and 2 under the left", checked = Prefs.swapSides.on) {
            Prefs.swapSides.on = !Prefs.swapSides.on
        }
    }

    Heading("FujiNet")
    val external = remember(changes) { number("fujinet_external", 0) != 0 }
    var ask by remember { mutableStateOf(false) }
    Item("External FujiNet", if (external) Native.getStr("fujinet_external_addr", "").ifEmpty { "127.0.0.1:11508" }
        else "Use another FujiNet's bus-over-IP listener instead", checked = external) {
        if (external) apply("fujinet_external", 0) else ask = true
    }
    if (ask) {
        var text by remember { mutableStateOf(Native.getStr("fujinet_external_addr", "")) }
        val valid = Native.validHostPort(text.trim())
        AlertDialog(
            onDismissRequest = { ask = false },
            title = { Text("External FujiNet") },
            text = {
                OutlinedTextField(text, { text = it }, singleLine = true, isError = !valid, label = { Text("Address:port") },
                    placeholder = { Text("192.168.1.20:11508") },
                    supportingText = { if (!valid) Text("Not an address:port") })
            },
            confirmButton = {
                TextButton({
                    ask = false
                    Native.setStr("fujinet_external_addr", text.trim())
                    apply("fujinet_external", 1)
                }, enabled = valid) { Text("Use it") }
            },
            dismissButton = { TextButton({ ask = false }) { Text("Cancel") } },
        )
    }
}

private fun Modifier.weightless() = this.padding(start = 12.dp).fillMaxWidth(0.6f)

@Composable
private fun MappingPage(ui: Ui) = Page(ui, "Controllers and keys", help = "controllers-and-keys") {
    val changes by Session.changes.collectAsState()
    var version by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(if (ui.capturing) 40 else 500); ui.pollCapture(); version++ } }

    Heading("Gamepads")
    val enabled = remember(changes) { Native.getInt("enable_gamepad", 1) != 0 }
    Item("Use gamepads", "Restarts the console", checked = enabled) {
        Native.setInt("enable_gamepad", if (enabled) 0 else 1)
        Session.restart()
    }
    val pads = remember(version) { Native.padCount() }
    if (pads == 0) Text("None connected. A USB or Bluetooth gamepad is picked up as it appears.", Modifier.padding(horizontal = 14.dp), color = Dim)
    for (i in 0 until pads) Choice(remember(version) { Native.padName(i) }, listOf("Automatic") + (1..2).map { "Player $it" },
        remember(version) { Native.padAssignment(i) } + 1,
        remember(version) { Native.padPort(i) }.let { if (it >= 0) "Plays player ${it + 1}" else "Plays nothing" }) {
        Native.padAssign(i, it - 1); version++
    }
    val stick = remember(changes) { Native.getInt("analog_joystick", 1) != 0 }
    Item("Left stick drives the D-pad", "Off, only a gamepad's own D-pad does", checked = stick) {
        Native.setAnalog(!stick)
        Session.changed()
    }

    Heading("Map")
    Text(ui.mapNote.ifEmpty { "Pick a control, then press the key or gamepad button it should have." },
        Modifier.padding(horizontal = 14.dp, vertical = 4.dp), color = if (ui.capturing) Accent else Dim)
    if (ui.touch) Item("Show bindings on the controls", checked = Prefs.showBindings.on) { Prefs.showBindings.on = !Prefs.showBindings.on }
    var sure by remember { mutableStateOf(false) }
    Item("Defaults", "Every key and button as it was, and gamepads pick their players") { sure = true }
    if (sure) AlertDialog(
        onDismissRequest = { sure = false },
        title = { Text("Reset the controls?") },
        text = { Text("Every key and gamepad button goes back to its default, and every gamepad picks its player by itself.") },
        confirmButton = {
            TextButton({
                sure = false
                Native.bindingsReset()
                for (i in 0 until Native.padCount()) Native.padAssign(i, -1)
                ui.mapNote = "Every control is back to its default."
                version++
            }) { Text("Reset") }
        },
        dismissButton = { TextButton({ sure = false }) { Text("Cancel") } },
    )
    for (target in 0 until Machine.TARGETS) {
        if (target == Machine.DEBUG_TARGET) continue          // the desktop's debugger
        val key = remember(version, target) { Native.bindingKey(target) }
        val button = remember(version, target) { Native.bindingButton(target) }
        val what = listOfNotNull(if (key != 0) Native.keysymName(key) else null, if (button >= 0) Native.padButtonName(button) else null)
        Item(Native.targetName(target).orEmpty(), if (ui.target == target) "Press a key or a button…" else what.joinToString(" · ").ifEmpty { "Nothing" },
            end = {
                if (what.isNotEmpty() && ui.target != target) IconButton({ Native.bindingClear(target); version++ }) {
                    Icon(Icons.Default.Delete, "Clear ${Native.targetName(target)}", tint = Dim)
                }
            }) { ui.stopMapping(); ui.capture(target) }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebPage(ui: Ui) = Page(ui, "FujiNet", help = "fujinet", wide = true, scroll = false) {
    AndroidView({ context ->
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            // FujiNet's own pages stay here; a link out goes to the browser.
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    if (request.url.host == "127.0.0.1") return false
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, request.url)) }
                    return true
                }
            }
            loadUrl(Native.webUiUrl())
            requestFocus()
        }
    }, Modifier.fillMaxSize(), onRelease = { it.destroy() })
}

@Composable
private fun LogPage(ui: Ui) = Page(ui, "FujiNet console log", help = "the-console-log", wide = true, scroll = false) {
    val context = LocalContext.current
    val lines by produceState(emptyList<String>()) {
        while (true) { value = withContext(Dispatchers.IO) { Native.fujinetLog().lines() }; delay(1000) }
    }
    val list = rememberLazyListState()
    val atEnd = !list.canScrollForward
    LaunchedEffect(lines.size) { if (atEnd && lines.isNotEmpty()) list.scrollToItem(lines.lastIndex) }
    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
        TextButton({
            (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                .setPrimaryClip(ClipData.newPlainText("FujiNet log", lines.takeLast(2000).joinToString("\n")))
        }) { Text("Copy") }
    }
    LazyColumn(Modifier.fillMaxSize().background(Color.Black).focusable().padding(6.dp), list) {
        items(lines) { Text(it, fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 14.sp, color = Color(0xFFC8C4BC)) }
    }
}

@Composable
private fun AboutPage(ui: Ui) = Page(ui, "About") {
    val context = LocalContext.current
    fun browse(url: String) { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
    Text("FujiNet Go SMS ${BuildConfig.VERSION_NAME}\n\nA Sega Master System with a built-in FujiNet. The emulator comes from MAME: " +
        "its Master System and VDP (BSD-3-Clause), with ymfm for the FM sound.\n\n" +
        "Core ${BuildConfig.CORE_VERSION} · FujiNet ${BuildConfig.FUJINET_COMMIT}\n\n" +
        "Copyright © 2026 Thomas Cherryhomes — GPL-3.0-or-later", Modifier.padding(14.dp))
    Item("fujinet.online", first = true) { browse("https://fujinet.online/") }
    Item("Source code") { browse("https://github.com/FujiNetWIFI/fujinet-go-sms") }
    Item("Licences and credits") { ui.open(Screen.HELP, "about-and-licences") }
}
