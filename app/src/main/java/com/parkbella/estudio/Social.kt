package com.parkbella.estudio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Accent = Color(0xFFD4AF37)

// Iconos propios (lienzo de 100 x 100): foto con corazón, personas y globo de chat
private const val PHOTO = "M14 16 L86 16 L86 84 L14 84 Z M50 68 C24 52 30 32 42 34 C47 35 50 40 50 43 C50 40 53 35 58 34 C70 32 76 52 50 68"
private const val PEOPLE = "M36 20 a14 14 0 1 0 0.1 0 M10 84 C10 46 62 46 62 84 M70 28 a10 10 0 1 0 0.1 0 M68 56 C82 54 92 64 92 80"
private const val BUBBLE = "M50 14 C26 14 10 28 10 46 C10 55 14 62 21 68 L16 86 L36 76 C40 77 45 78 50 78 C74 78 90 64 90 46 C90 28 74 14 50 14 M32 46 L33 46 M50 46 L51 46 M68 46 L69 46"

@Composable
private fun SocialButton(text: String, icon: String, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    val path = remember(icon) { PathParser().parsePathString(icon).toPath() }
    Column(
        modifier.height(58.dp).clip(Corner)
            .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.35f).compositeDark(), Color(0xFF0D0D0D))))
            .border(1.dp, Accent, Corner).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Canvas(Modifier.size(26.dp)) {
            scale(size.width / 100f, Offset.Zero) {
                drawPath(path, tint, style = Stroke(8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        Text(text, color = Color(0xFFFFE9A8), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

private fun Color.compositeDark() = Color(red * alpha, green * alpha, blue * alpha, 1f)

@Composable
fun SocialBar() {
    val context = LocalContext.current
    fun safely(action: () -> Unit) = try { action() } catch (e: Exception) { toast(context, "No se pudo abrir el enlace") }
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SocialButton("Instagram", PHOTO, Color(0xFFF06292), Modifier.weight(1f)) {
            safely { openUrl(context, INSTAGRAM_ESTUDIO_URL) }
        }
        SocialButton("Facebook", PEOPLE, Color(0xFF64A8FF), Modifier.weight(1f)) {
            safely { openUrl(context, FACEBOOK_URL) }
        }
        SocialButton("WhatsApp", BUBBLE, Color(0xFF4CE08A), Modifier.weight(1f)) {
            safely { openWhatsApp(context, "Hola Park Bella Estudio, quisiera información sobre sus sesiones de fotos.") }
        }
    }
}
