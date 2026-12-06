package cu.telefonia.pueblo

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun LineIcon(name: String, color: Color, modifier: Modifier, progress: () -> Float = { 1f }) {
    val strokes = remember(name) {
        drawings.getValue(name).split("M").filter { it.isNotBlank() }
            .map { PathParser().parsePathString("M$it").toPath() }
    }
    // Cada dibujo se centra según su contorno para que todos se vean del mismo tamaño
    val bounds = remember(name) {
        strokes.map { it.getBounds() }.reduce { a, b ->
            Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom))
        }
    }
    Canvas(modifier) {
        val factor = minOf(size.width, size.height) / (maxOf(bounds.width, bounds.height) + 7f)
        val drawn = progress()
        translate(size.width / 2f - bounds.center.x * factor, size.height / 2f - bounds.center.y * factor) {
            scale(factor, Offset.Zero) {
                val line = Stroke(6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                strokes.forEach {
                    if (drawn >= 1f) drawPath(it, color, style = line) else {
                        drawPath(it, color.copy(alpha = 0.25f), style = line)
                        val measure = PathMeasure()
                        measure.setPath(it, false)
                        val part = Path()
                        measure.getSegment(0f, measure.length * drawn, part, true)
                        drawPath(part, color, style = line)
                    }
                }
            }
        }
    }
}

// Icono dentro de un círculo con halo que late, flota y vuelve a trazarse
@Composable
fun AnimatedBadge(name: String, color: Color, index: Int, size: Dp) {
    val loop = rememberInfiniteTransition(label = "icono")
    val time = loop.animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "ciclo")
    fun phase() = (time.value + index * 0.13f) % 1f
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val p = phase()
            val radius = this.size.minDimension / 2f
            drawCircle(color.copy(alpha = 0.18f), radius * 0.96f)
            drawCircle(color.copy(alpha = 0.5f * (1f - p)), radius * (0.8f + 0.2f * p), style = Stroke(1.5.dp.toPx()))
        }
        LineIcon(
            name, color,
            Modifier.size(size * 0.66f).graphicsLayer {
                val wave = sin(phase() * 2f * PI.toFloat())
                translationY = wave * 2.5.dp.toPx()
                rotationZ = wave * 5f
                scaleX = 1f + 0.07f * wave
                scaleY = scaleX
            }
        ) { (phase() / 0.3f).coerceAtMost(1f) }
    }
}

// Entrada escalonada de los elementos
@Composable
fun entrance(index: Int): Modifier {
    val value = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 55L)
        value.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }
    return Modifier.graphicsLayer {
        alpha = value.value.coerceIn(0f, 1f)
        scaleX = 0.7f + 0.3f * value.value
        scaleY = scaleX
        translationY = (1f - value.value) * 60f
    }
}

private val planLooks = listOf("signal", "phone", "mail", "familia", "codes")

@Composable
fun PlansDialog(
    onClose: () -> Unit, title: String = "Comprar planes",
    options: List<Pair<String, String>> = planShortcuts, onBuy: (String) -> Unit
) {
    Dialog(onDismissRequest = onClose) {
        val outer = RoundedCornerShape(28.dp)
        Column(
            Modifier.fillMaxWidth().clip(outer).background(Brush.verticalGradient(listOf(Top, Night)))
                .border(1.dp, Mint.copy(alpha = 0.5f), outer)
                .verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, color = Ink, fontSize = 30.sp, fontFamily = FontFamily(fonts().script))
            val colors = listOf(Mint, Sun, Sky, Coral, Mint)
            options.forEachIndexed { index, (name, code) ->
                val shape = RoundedCornerShape(20.dp)
                val color = colors[index % colors.size]
                Row(
                    entrance(index).fillMaxWidth().clip(shape)
                        .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.30f), Card)))
                        .border(1.dp, color.copy(alpha = 0.6f), shape)
                        .clickable { onBuy(code) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedBadge(planLooks[index % planLooks.size], color, index, 52.dp)
                    Text(name, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f).padding(horizontal = 14.dp))
                    Text("›", color = color, fontSize = 26.sp)
                }
            }
            TextButton(onClick = onClose) { Text("Cerrar", color = Soft) }
        }
    }
}

@Composable
fun TopBar(tab: Int, onPage: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        TabButton("Códigos", "codes", tab == 0, Modifier.weight(1f)) { onPage(0) }
        TabButton("Nauta Hogar", "signal", tab == 1, Modifier.weight(1.2f)) { onPage(1) }
        Box {
            val shape = RoundedCornerShape(16.dp)
            Box(
                Modifier.size(46.dp).clip(shape).background(Card).border(1.dp, Sun.copy(alpha = 0.7f), shape)
                    .clickable(onClickLabel = "Menú") { open = true },
                contentAlignment = Alignment.Center
            ) { Text("☰", color = Sun, fontSize = 19.sp) }
            androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                listOf("Temas" to 2, "Ajustes" to 4, "Acerca de" to 3).forEach { (name, page) ->
                    androidx.compose.material3.DropdownMenuItem(text = { Text(name) }, onClick = { open = false; onPage(page) })
                }
            }
        }
    }
}

@Composable
private fun TabButton(text: String, icon: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val glow by animateFloatAsState(if (selected) 1f else 0f, tween(450), label = "pestaña")
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.height(46.dp)
            .graphicsLayer { scaleX = 0.96f + 0.04f * glow; scaleY = scaleX }
            .clip(shape)
            .background(Card)
            .background(Brush.horizontalGradient(listOf(Mint.copy(alpha = glow), Sky.copy(alpha = glow))))
            .border(1.dp, Mint.copy(alpha = 0.55f), shape)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val color = if (selected) OnAccent else Ink
        LineIcon(icon, color, Modifier.size(18.dp))
        Spacer(Modifier.width(7.dp))
        Text(text, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

private val aboutText = listOf(
    "Soy un desarrollador independiente, diseñador y fotógrafo, apasionado por la tecnología y la creación de soluciones digitales que puedan aportar algo positivo a la sociedad.",
    "He desarrollado Cub.Mobile como una iniciativa personal, con el propósito de facilitar, en la medida de lo posible, el acceso, la consulta y el uso de los servicios de telefonía para la población cubana.",
    "Esta aplicación nace de la idea de poner la tecnología al servicio de las personas, ofreciendo una herramienta práctica, sencilla y accesible que ayude a los usuarios a gestionar y aprovechar mejor los recursos y servicios de telefonía disponibles.",
    "Detrás de este proyecto hay esfuerzo, dedicación y el deseo de contribuir, desde mis conocimientos y posibilidades, a hacer un poco más fácil el día a día de los cubanos.",
    "Gracias por utilizar Cub.Mobile y apoyar este proyecto independiente."
)

// Programas usados: solo el logo y el nombre, uno al lado del otro.
// Si existe el archivo assets/logos/<archivo>.png se usa como logo; si no, se muestra una inicial elegante.
private val usedPrograms = listOf(
    "GitHub" to "github", "Android Studio" to "androidstudio", "GIMP" to "gimp", "Claude" to "claude"
)

@Composable
private fun ProgramBadge(name: String, file: String, color: Color, modifier: Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val logo = remember(file) {
        try {
            context.assets.open("logos/$file.png").use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.size(52.dp).clip(CircleShape).background(Card).border(1.dp, color.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (logo != null) androidx.compose.foundation.Image(logo, name, Modifier.size(30.dp))
            else Text(name.first().toString(), color = color, fontSize = 22.sp, fontWeight = FontWeight.Light,
                fontFamily = FontFamily.Serif)
        }
        Text(name, color = Soft, fontSize = 10.sp, maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
fun AboutScreen(modifier: Modifier, onBack: () -> Unit) {
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) { Text("‹ Volver", color = Mint) }
        ElegantHeader(showSubtitle = false)
        Text(License.state.text, color = Mint, fontSize = 13.sp)
        val card = RoundedCornerShape(22.dp)
        Column(
            Modifier.fillMaxWidth().clip(card).background(Card).border(1.dp, Mint.copy(alpha = 0.35f), card).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Acerca del desarrollador", color = Sun, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            aboutText.forEach { Text(it, color = Ink, fontSize = 13.sp, lineHeight = 19.sp) }
            Text("Desarrollado con dedicación para Ustedes Totalmente Gratis.", color = Mint, fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold, lineHeight = 19.sp)
        }
        ContactCard()
        Text("Creada con", color = Soft, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            val colors = listOf(Mint, Sun, Sky, Coral)
            usedPrograms.forEachIndexed { index, (name, file) ->
                ProgramBadge(name, file, colors[index % colors.size], entrance(index + 2).weight(1f))
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
