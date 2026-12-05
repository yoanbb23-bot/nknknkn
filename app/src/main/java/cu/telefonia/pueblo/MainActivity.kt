package cu.telefonia.pueblo

import android.Manifest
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
    override fun onResume() {
        super.onResume()
        Overlay.check(this)
        Overlay.sync(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Settings.load(applicationContext)
        Overlay.check(this)
        Nauta.restore(applicationContext)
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
            MaterialTheme(colorScheme = scheme) {
                Surface(Modifier.fillMaxSize(), color = Night) { App() }
            }
        }
    }
}

@Composable
private fun App() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val focus = LocalFocusManager.current
    val typing = keyboardOpen()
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

    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Top, Night, Night)))
            .safeDrawingPadding()
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!typing) TopBar(tab) { go(it) }
            Crossfade(tab, Modifier.weight(1f), animationSpec = tween(350), label = "página") { page ->
                pages.SaveableStateProvider(page) {
                    when (page) {
                        0 -> Home(Modifier.fillMaxSize())
                        1 -> NautaScreen(Modifier.fillMaxSize())
                        2 -> SettingsScreen(Modifier.fillMaxSize()) { go(0) }
                        else -> AboutScreen(Modifier.fillMaxSize()) { go(0) }
                    }
                }
            }
        }
        if (!typing) {
            WhatsAppBubble()
            SessionWindow()
        }
    }
}

@Composable
private fun keyboardOpen() = WindowInsets.ime.getBottom(LocalDensity.current) > 0

@Composable
private fun Home(modifier: Modifier) {
    val typing = keyboardOpen()
    var plans by rememberSaveable { mutableStateOf(false) }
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

    if (plans) PlansDialog(onClose = { plans = false }) {
        plans = false
        execute(it)
    }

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

    Column(
        modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ElegantHeader()
        // Cuadrícula de 3 columnas; se oculta mientras se escribe el número
        if (typing) Spacer(Modifier.weight(1f))
        else cubaCodes.chunked(3).forEachIndexed { line, row ->
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { item ->
                    CodeTile(item, entrance(line + row.indexOf(item)).weight(1f).fillMaxHeight()) {
                        if (item.code == "*133#") {
                            focus.clearFocus()
                            plans = true
                        } else execute(item.code)
                    }
                }
            }
        }
        OutlinedTextField(
            value = number,
            onValueChange = { number = it.take(20) },
            placeholder = { Text("Número de teléfono", color = Soft) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CallButton("Llamar con *99", Mint, clean.isNotEmpty(), Modifier.weight(1f)) { execute("*99$clean") }
            CallButton("Llamar oculto", Sun, clean.isNotEmpty(), Modifier.weight(1f)) { execute("#31#$clean") }
        }
        if (!typing) Spacer(Modifier.height(52.dp))
    }
}

@Composable
private fun CallButton(
    text: String, color: Color, enabled: Boolean, modifier: Modifier,
    selected: Boolean = true, onClick: () -> Unit
) {
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier.height(46.dp),
        shape = RoundedCornerShape(23.dp),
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
private fun CodeTile(item: Code, modifier: Modifier, onClick: () -> Unit) {
    val strokes = remember(item.icon) {
        drawings.getValue(item.icon).split("M").filter { it.isNotBlank() }
            .map { PathParser().parsePathString("M$it").toPath() }
    }
    val intro = remember { Animatable(0f) }
    LaunchedEffect(Unit) { intro.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val zoom by animateFloatAsState(if (pressed) 0.94f else 1f, label = "pulso")
    val shape = RoundedCornerShape(18.dp)

    Column(
        modifier
            .graphicsLayer { scaleX = zoom; scaleY = zoom }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(item.color.copy(alpha = 0.16f), Card)))
            .border(1.dp, item.color.copy(alpha = if (pressed) 0.9f else 0.28f), shape)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(Modifier.weight(1f).fillMaxWidth().padding(2.dp)) {
            val side = minOf(size.width, size.height)
            translate((size.width - side) / 2f, (size.height - side) / 2f) {
                scale(side / 100f, Offset.Zero) {
                    val line = Stroke(4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    for (path in strokes) {
                        val measure = PathMeasure()
                        measure.setPath(path, false)
                        val part = Path()
                        measure.getSegment(0f, measure.length * intro.value, part, true)
                        drawPath(part, item.color, style = line)
                    }
                }
            }
        }
        Text(item.title, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (item.code != "*133#") Text(item.code, color = Soft, fontSize = 10.sp, maxLines = 1)
    }
}
