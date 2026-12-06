package cu.telefonia.pueblo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        Shortcut.read(intent)
    }

    override fun onResume() {
        super.onResume()
        License.check(applicationContext)
        Overlay.check(this)
        Overlay.sync(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Settings.load(applicationContext)
        License.check(applicationContext)
        Overlay.check(this)
        Nauta.restore(applicationContext)
        if (savedInstanceState == null) Shortcut.read(intent)
        setContent {
            val scheme = if (IsLight) lightColorScheme(
                primary = Mint, onPrimary = OnAccent, background = Night, surface = Card,
                surfaceContainer = Card, surfaceContainerHigh = Card, onSurface = Ink, onSurfaceVariant = Soft
            ) else darkColorScheme(
                primary = Mint, onPrimary = OnAccent, background = Night, surface = Card,
                surfaceContainer = Card, surfaceContainerHigh = Card, onSurface = Ink, onSurfaceVariant = Soft
            )
            val light = IsLight
            SideEffect {
                val bars = WindowCompat.getInsetsController(window, window.decorView)
                bars.isAppearanceLightStatusBars = light
                bars.isAppearanceLightNavigationBars = light
                @Suppress("DEPRECATION")
                run {
                    window.statusBarColor = Top.toArgb()
                    window.navigationBarColor = Night.toArgb()
                }
                window.decorView.setBackgroundColor(Night.toArgb())
            }
            LaunchedEffect(Unit) {
                while (true) {
                    License.check(applicationContext)
                    delay(30_000)
                }
            }
            MaterialTheme(colorScheme = scheme) {
                Surface(Modifier.fillMaxSize(), color = Night) { if (License.state.active) App() else LockScreen() }
            }
        }
    }
}

@Composable
private fun App() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var licenseOpen by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val typing = keyboardOpen()
    LaunchedEffect(License.state.licensed) { if (License.state.licensed) licenseOpen = false }
    fun go(page: Int) {
        focus.clearFocus()
        tab = page
    }
    BackHandler(enabled = tab != 0) { go(0) }
    val context = LocalContext.current
    LaunchedEffect(Nauta.session, Settings.floating, Nauta.windowClosed, Overlay.allowed) {
        Overlay.sync(context.applicationContext)
    }
    val pages = rememberSaveableStateHolder()
    LaunchedEffect(Shortcut.pending) {
        when (Shortcut.pending) {
            null -> {}
            Shortcut.NAUTA -> {
                Shortcut.done()
                go(1)
                Nauta.refresh(context.applicationContext)
            }
            else -> go(0) // la pantalla principal ejecuta el código
        }
    }

    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Top, Night, Night)))
            .safeDrawingPadding()
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (!typing) TopBar(tab) { go(it) }
            if (!typing && !License.state.licensed) LicenseTab { licenseOpen = true }
            Crossfade(tab, Modifier.weight(1f), animationSpec = tween(350), label = "página") { page ->
                pages.SaveableStateProvider(page) {
                    when (page) {
                        0 -> Home(Modifier.fillMaxSize()) { licenseOpen = true }
                        1 -> NautaScreen(Modifier.fillMaxSize())
                        2 -> ThemesScreen(Modifier.fillMaxSize()) { go(0) }
                        4 -> SettingsScreen(Modifier.fillMaxSize()) { go(0) }
                        else -> AboutScreen(Modifier.fillMaxSize()) { go(0) }
                    }
                }
            }
        }
        if (!typing) {
            SessionWindow()
        }
        // Fuera de la columna: abrir el teclado para pegar la licencia no debe cerrar este diálogo
        if (licenseOpen && !License.state.licensed) LicenseDialog { licenseOpen = false }
        if (License.thanks) ThanksPopup()
    }
}

// Agradecimiento al activar: se cierra solo a los 2 segundos, con la X pequeña o tocando en cualquier parte
@Composable
private fun ThanksPopup() {
    LaunchedEffect(Unit) {
        delay(2000)
        License.thanks = false
    }
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { License.thanks = false },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.padding(32.dp).clip(shape).background(Card).border(1.dp, Mint, shape)) {
            Column(
                Modifier.padding(horizontal = 28.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("★", color = Sun, fontSize = 28.sp)
                Text("¡Gracias por activar la aplicación!", color = Ink, fontSize = 18.sp,
                    fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(License.state.text, color = Mint, fontSize = 12.sp, textAlign = TextAlign.Center)
            }
            Box(
                Modifier.align(Alignment.TopEnd).padding(6.dp).size(24.dp).clip(RoundedCornerShape(12.dp))
                    .background(Soft.copy(alpha = 0.18f)).clickable { License.thanks = false },
                contentAlignment = Alignment.Center
            ) { Text("✕", color = Soft, fontSize = 11.sp) }
        }
    }
}

@Composable
private fun keyboardOpen() = WindowInsets.ime.getBottom(LocalDensity.current) > 0

@Composable
private fun Home(modifier: Modifier, onNeedLicense: () -> Unit) {
    var pad by rememberSaveable { mutableStateOf(false) }
    var routerOpen by rememberSaveable { mutableStateOf(false) }
    var plans by rememberSaveable { mutableStateOf(false) }
    var waiting by rememberSaveable { mutableStateOf(false) }
    var networkInfo by rememberSaveable { mutableStateOf(false) }
    var wifiScan by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    var number by rememberSaveable { mutableStateOf("") }
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    var reply by rememberSaveable { mutableStateOf<String?>(null) }
    var asking by remember { mutableStateOf<String?>(null) }
    var ticket by remember { mutableIntStateOf(0) }
    val clean = cleanNumber(number)

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    fun dial(code: String) {
        if (!call(context, code)) toast("Este equipo no pudo ejecutar el código")
    }

    fun run(code: String) {
        // Las consultas *222 responden dentro de la app; el resto necesita la red telefónica
        if (code.startsWith("*222") && Build.VERSION.SDK_INT >= 26) {
            val mine = ++ticket
            asking = code
            val sent = Ussd.ask(context, code,
                onReply = { if (mine == ticket && asking != null) { asking = null; reply = it } },
                onFail = { if (mine == ticket && asking != null) { asking = null; dial(code) } })
            if (!sent) {
                asking = null
                dial(code)
            }
        } else dial(code)
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        val code = pending
        pending = null
        if (code != null) {
            if (ok) run(code)
            else toast("Active el permiso de Teléfono en los ajustes para usar los códigos")
        }
    }

    fun execute(code: String) {
        if (asking != null || pending != null) return
        focus.clearFocus()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED
        ) run(code) else {
            pending = code
            permission.launch(Manifest.permission.CALL_PHONE)
        }
    }

    // Si la red no contesta, la app no se queda esperando
    LaunchedEffect(ticket, asking) {
        if (asking != null) {
            delay(30_000)
            asking = null
            reply = "La red no respondió. Inténtelo de nuevo."
        }
    }

    LaunchedEffect(Shortcut.pending) {
        val code = when (Shortcut.pending) {
            Shortcut.BALANCE -> "*222#"
            Shortcut.TRANSFER -> "*234#"
            else -> null
        }
        if (code != null) {
            Shortcut.done()
            execute(code)
        }
    }

    if (plans) PlansDialog(onClose = { plans = false }) {
        plans = false
        execute(it)
    }
    if (waiting) PlansDialog(onClose = { waiting = false }, title = "Espera y desvío", options = waitingShortcuts) {
        waiting = false
        execute(it)
    }
    if (networkInfo) NetworkDialog { networkInfo = false }
    if (wifiScan) WifiScanDialog { wifiScan = false }
    if (routerOpen) RouterDialog { routerOpen = false }

    asking?.let { code ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Consultando $code") },
            text = { LinearProgressIndicator(Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(onClick = { asking = null }) { Text("Cancelar") } }
        )
    }
    reply?.let { text ->
        AlertDialog(
            onDismissRequest = { reply = null },
            title = { Text("Respuesta") },
            text = { Text(text, Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { reply = null }) { Text("Cerrar") } }
        )
    }

    val isCode = number.startsWith("*") || number.startsWith("#")
    fun paste() {
        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val text = clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        number = text.filter { it in "0123456789*#+" }.take(20)
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // Título y marcador arriba; los códigos (o el teclado propio) se reparten el alto libre sin deslizar
        ElegantHeader(compact = true)
        NumberField(number, pad, onToggle = { pad = !pad }, onErase = { number = number.dropLast(1) }, onClear = { number = "" })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isCode) CallButton("Marcar código", Mint, number.length > 1, Modifier.weight(1f)) { execute(number) }
            else CallButton("Llamar con *99", Mint, clean.isNotEmpty(), Modifier.weight(1f)) { execute("*99$clean") }
            CallButton("Llamar oculto", Sun, clean.isNotEmpty() && !isCode, Modifier.weight(1f)) { execute("#31#$clean") }
        }
        if (pad) {
            DialPad(
                Modifier.weight(1f).fillMaxWidth(),
                onKey = { if (number.length < 20) number += it },
                onErase = { number = number.dropLast(1) },
                onPaste = { paste() },
                onDone = { pad = false }
            )
        } else {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val box = this
                val gap = 4.dp
                val lines = cubaCodes.chunked(3)
                val height = ((box.maxHeight - gap * (lines.size - 1)) / lines.size * 0.96f * Settings.iconScale)
                    .coerceAtLeast(44.dp)
                val width = (box.maxWidth - 12.dp) / 3 * 0.96f
                Column(
                    Modifier.fillMaxWidth().heightIn(min = box.maxHeight).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    lines.forEachIndexed { line, row ->
                        // La última fila, si queda incompleta, se centra con el mismo tamaño de botón
                        Row(
                            Modifier.fillMaxWidth().height(height),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                        ) {
                            row.forEachIndexed { column, item ->
                                val locked = needsLicense(item.code) && !License.unlocked
                                CodeTile(item, line * 3 + column, locked, entrance(line + column).width(width).fillMaxHeight()) {
                                    focus.clearFocus()
                                    if (locked) onNeedLicense() else when (item.code) {
                                        "*133#" -> plans = true
                                        WAITING -> waiting = true
                                        NETWORK_INFO -> networkInfo = true
                                        WIFI_SCAN -> wifiScan = true
                                        ROUTER -> routerOpen = true
                                        else -> execute(item.code)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            ContactCard(compact = true)
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun NumberField(value: String, open: Boolean, onToggle: () -> Unit, onErase: () -> Unit, onClear: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().height(40.dp).clip(shape).background(Card)
            .border(1.dp, Mint.copy(alpha = if (open) 1f else 0.6f), shape)
            .clickable(onClick = onToggle).padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text("Toque para marcar un número", color = Soft, fontSize = 15.sp)
            else Text(value, color = Ink, fontSize = 17.sp, maxLines = 1)
        }
        if (value.isNotEmpty()) Box(
            Modifier.fillMaxHeight().width(46.dp)
                .combinedClickable(onClick = onErase, onLongClick = onClear),
            contentAlignment = Alignment.Center
        ) { Text("⌫", color = Sun, fontSize = 18.sp) }
    }
}

@Composable
private fun CallButton(
    text: String, color: Color, enabled: Boolean, modifier: Modifier,
    selected: Boolean = true, onClick: () -> Unit
) {
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier.height(38.dp),
        shape = RoundedCornerShape(19.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) color else Card,
            contentColor = if (selected) OnAccent else Ink,
            disabledContainerColor = Card, disabledContentColor = Soft
        ),
        contentPadding = PaddingValues(horizontal = 6.dp)
    ) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun CodeTile(item: Code, index: Int, locked: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val zoom by animateFloatAsState(if (pressed) 0.92f else 1f, label = "pulso")
    val shape = RoundedCornerShape(18.dp)
    val letter = Settings.labelScale

    BoxWithConstraints(
        modifier
            .graphicsLayer { scaleX = zoom; scaleY = zoom; alpha = if (locked) 0.55f else 1f }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(item.color.copy(alpha = 0.20f), Card)))
            .border(1.dp, item.color.copy(alpha = if (pressed) 0.9f else 0.35f), shape)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 2.dp)
    ) {
        // El icono animado toma casi todo el espacio que dejan los dos textos
        val badge = (maxHeight - 23.dp * letter - 3.dp).coerceIn(0.dp, 84.dp)
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (badge >= 18.dp) AnimatedBadge(item.icon, item.color, index, badge)
            Text(item.title, color = Ink, fontSize = (11 * letter).sp, lineHeight = (12 * letter).sp,
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (locked) "Con licencia" else subtitle(item.code), color = if (locked) Sun else Soft, fontSize = (10 * letter).sp,
                lineHeight = (11 * letter).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
