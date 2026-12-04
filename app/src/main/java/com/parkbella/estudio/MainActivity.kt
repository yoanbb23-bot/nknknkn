package com.parkbella.estudio

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ============================================================
//  CONFIGURACIÓN: cambia estos datos por los reales del estudio
// ============================================================

// Número de WhatsApp con código de país, sin "+", espacios ni guiones.
// OJO: se asumió código de Cuba (53) + el número 53425590.
// Si el código de país es otro, cámbialo aquí.
const val WHATSAPP_NUMBER = "5353425590"

// Redes sociales. Para Facebook, lo ideal es pegar el enlace exacto
// del perfil o página (ábrelo en Facebook > Compartir > Copiar enlace).
const val FACEBOOK_URL = "https://www.facebook.com/share/1E8XYgFmrc/"
const val INSTAGRAM_ESTUDIO_URL = "https://www.instagram.com/parkbellaestudios"

// Cuántas fotos muestra cada galería (fotos 1 hasta este número).
const val PHOTO_COUNT = 8

// Paquetes y precios. Edita nombres, precios y lo que incluye cada uno.
val packs = listOf(
    Pack(
        "Photobook 8x12 pulgadas",
        listOf(
            PackOption("20 páginas", "\$000"),
            PackOption("22 páginas plus", "\$000"),
            PackOption("30 páginas", "\$000"),
            PackOption("30 páginas plus", "\$000")
        )
    ),
    Pack(
        "Photobook 10x12 pulgadas",
        listOf(
            PackOption("20 páginas", "\$000"),
            PackOption("22 páginas plus", "\$000"),
            PackOption("30 páginas", "\$000"),
            PackOption("30 páginas plus", "\$000")
        )
    ),
    Pack(
        "Photobook 12x16 pulgadas",
        listOf(
            PackOption("20 páginas", "\$000"),
            PackOption("22 páginas plus", "\$000"),
            PackOption("30 páginas", "\$000"),
            PackOption("30 páginas plus", "\$000")
        )
    )
)

// ============================================================

private val Gold = Color(0xFFD4AF37)
private val Black = Color(0xFF000000)
private val CardColor = Color(0xFF151515)

data class Gallery(val key: String, val title: String, val subtitle: String)
data class PackOption(val label: String, val price: String)
data class Pack(val name: String, val options: List<PackOption>)

// "key" es el prefijo del nombre de las fotos en res/drawable.
// Ejemplo: quince_1.jpg, quince_2.jpg ...
val galleries = listOf(
    Gallery("quince", "Quinceañeras", "Tu día más especial"),
    Gallery("ninos", "Niños y Bebés", "Recuerdos que crecen"),
    Gallery("familiar", "Familiar", "Momentos en familia"),
    Gallery("embarazo", "Embarazadas", "Una espera hermosa")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Gold,
                    onPrimary = Black,
                    background = Black,
                    onBackground = Color.White,
                    surface = CardColor,
                    onSurface = Color.White
                )
            ) {
                App()
            }
        }
    }
}

fun openWhatsApp(context: Context, message: String) {
    val url = "https://wa.me/$WHATSAPP_NUMBER?text=" + Uri.encode(message)
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
}

fun openUrl(context: Context, url: String) {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
}

@Composable
fun App() {
    val context = LocalContext.current
    var screen by remember { mutableStateOf("home") }

    BackHandler(enabled = screen != "home") { screen = "home" }

    Box(Modifier.fillMaxSize().background(Black)) {
    // Fondo de la app: se dibuja detrás de todo, no recibe toques
    Image(
        painter = painterResource(R.drawable.fondo),
        contentDescription = null,
        modifier = Modifier.matchParentSize(),
        contentScale = ContentScale.Crop
    )

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (screen != "camera" && screen != "notes" && screen != "codes") ExtendedFloatingActionButton(
                onClick = {
                    openWhatsApp(
                        context,
                        "Hola Park Bella Estudio, quisiera información sobre sus sesiones de fotos."
                    )
                },
                containerColor = Color(0xFF25D366),
                contentColor = Color.White
            ) {
                Text("WhatsApp", fontWeight = FontWeight.Bold)
            }
        }
    ) { padding ->
        Box(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            when (screen) {
                "home" -> HomeScreen { screen = it }
                "packages" -> PackagesScreen { screen = "home" }
                "camera" -> CameraScreen { screen = "home" }
                "notes" -> NotesScreen { screen = "home" }
                "codes" -> CodesScreen { screen = "home" }
                else -> {
                    val g = galleries.first { it.key == screen }
                    GalleryScreen(g) { screen = "home" }
                }
            }
        }
    }
    }
}

@Composable
fun HomeScreen(onNavigate: (String) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 32.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "PARK BELLA",
                    color = Gold,
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 6.sp
                )
                Text(
                    "ESTUDIO",
                    color = Color.White,
                    fontSize = 18.sp,
                    letterSpacing = 12.sp
                )
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier
                        .fillMaxWidth(0.4f)
                        .height(2.dp)
                        .background(Gold)
                )
                Spacer(Modifier.height(24.dp))
            }
        }
        items(galleries) { g ->
            MenuCard(g.title, g.subtitle) { onNavigate(g.key) }
        }
        item {
            MenuCard("Paquetes y Precios", "Encuentra el paquete ideal") { onNavigate("packages") }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f)) { MenuCard("Cámara Pro", "Belleza, HDR y video") { onNavigate("camera") } }
                Box(Modifier.weight(1f)) { MenuCard("Mis notas", "Sobre tu paquete") { onNavigate("notes") } }
            }
        }
        item {
            MenuCard("Códigos de Cuba", "Saldo, *99, planes y más") { onNavigate("codes") }
        }
        item {
            val context = LocalContext.current
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(10.dp))
                Text("SÍGUENOS", color = Gold, fontSize = 14.sp, letterSpacing = 4.sp)
                Spacer(Modifier.height(10.dp))
                SocialButton("Instagram · @parkbellaestudios") {
                    openUrl(context, INSTAGRAM_ESTUDIO_URL)
                }
                Spacer(Modifier.height(8.dp))
                SocialButton("Facebook · Obdulia Carratalá") {
                    openUrl(context, FACEBOOK_URL)
                }
            }
        }
    }
}

@Composable
fun SocialButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CardColor)
            .border(1.dp, Gold, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontSize = 15.sp)
    }
}

@Composable
fun MenuCard(title: String, subtitle: String, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardColor)
            .border(1.dp, Gold, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(20.dp)
    ) {
        Text(title, color = Gold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, color = Color(0xFFBBBBBB), fontSize = 14.sp)
    }
}

@Composable
fun ScreenHeader(title: String, onBack: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onBack) {
            Text("‹ Volver", color = Gold, fontSize = 16.sp)
        }
        Spacer(Modifier.weight(1f))
        Text(title, color = Gold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.padding(horizontal = 36.dp))
    }
}

@Composable
fun GalleryScreen(g: Gallery, onBack: () -> Unit) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf<Int?>(null) }

    BackHandler(enabled = selected != null) { selected = null }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(g.title, onBack)
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 100.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items((1..PHOTO_COUNT).toList()) { i ->
                    Photo(
                        context, g.key, i,
                        Modifier
                            .aspectRatio(0.75f)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, Gold, RoundedCornerShape(12.dp))
                            .clickable { selected = i }
                    )
                }
            }
        }

        selected?.let { i ->
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.95f))
                    .clickable { selected = null },
                contentAlignment = Alignment.Center
            ) {
                Photo(
                    context, g.key, i,
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(0.75f)
                        .padding(16.dp),
                    ContentScale.Fit
                )
            }
        }
    }
}

@Composable
fun Photo(
    context: Context,
    key: String,
    index: Int,
    modifier: Modifier,
    fit: ContentScale = ContentScale.Crop
) {
    val id = remember(key, index) {
        context.resources.getIdentifier("${key}_$index", "drawable", context.packageName)
    }
    if (id != 0) {
        Image(
            painter = painterResource(id),
            contentDescription = null,
            modifier = modifier,
            contentScale = fit
        )
    } else {
        Box(
            modifier.background(
                Brush.verticalGradient(listOf(Color(0xFF2A2A2A), Color(0xFF0D0D0D)))
            ),
            contentAlignment = Alignment.Center
        ) {
            Text("Foto $index", color = Gold, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun PackagesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Paquetes y Precios", onBack)
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(packs) { p ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(CardColor)
                        .border(1.dp, Gold, RoundedCornerShape(16.dp))
                        .padding(20.dp)
                ) {
                    Text(p.name, color = Gold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    p.options.forEach { o ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    openWhatsApp(
                                        context,
                                        "Hola Park Bella Estudio, me interesa el ${p.name}, ${o.label}."
                                    )
                                }
                                .padding(vertical = 12.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "✦  ${o.label}",
                                color = Color(0xFFDDDDDD),
                                fontSize = 15.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                o.price,
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Toca una opción para pedirla por WhatsApp",
                        color = Gold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
