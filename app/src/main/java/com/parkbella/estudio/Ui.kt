package com.parkbella.estudio

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

val Corner = RoundedCornerShape(6.dp)
private val Accent = Color(0xFFD4AF37)
private val Panel = Color(0xEE151515)

// Botón común: misma altura, mismas esquinas y mismo estilo en toda la app
@Composable
fun AppButton(
    text: String,
    modifier: Modifier = Modifier,
    selected: Boolean = true,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = Corner,
        border = BorderStroke(1.dp, if (enabled) Accent else Color(0xFF555555)),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) Accent else Panel,
            contentColor = if (selected) Color.Black else Color.White,
            disabledContainerColor = Panel,
            disabledContentColor = Color(0xFF777777)
        ),
        contentPadding = PaddingValues(horizontal = 4.dp),
        modifier = modifier.height(48.dp)
    ) {
        Text(text, fontSize = 13.sp, maxLines = 2, lineHeight = 15.sp,
            textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
    }
}

// Tarjeta del menú principal: al tocarla se cierra un diafragma, como al tomar una foto
@Composable
fun ApertureCard(title: String, subtitle: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val closed = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Box(
        modifier
            .clip(Corner)
            .drawWithContent {
                drawContent()
                val t = closed.value
                if (t > 0f) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val far = size.width + size.height
                    val radius = (hypot(size.width, size.height) / 2f) * 1.16f * (1f - t)
                    fun point(i: Int, r: Float): Offset {
                        val angle = Math.toRadians(i * 60.0 + t * 70.0)
                        return center + Offset((cos(angle) * r).toFloat(), (sin(angle) * r).toFloat())
                    }
                    // Seis láminas que giran y dejan un hueco hexagonal cada vez menor
                    for (i in 0 until 6) {
                        val a = point(i, radius)
                        val b = point(i + 1, radius)
                        val blade = Path().apply {
                            moveTo(a.x, a.y)
                            lineTo(b.x, b.y)
                            point(i + 1, far).let { lineTo(it.x, it.y) }
                            point(i, far).let { lineTo(it.x, it.y) }
                            close()
                        }
                        drawPath(blade, if (i % 2 == 0) Color(0xFF101010) else Color(0xFF1D1D1D))
                        val tail = a + (a - b) * 3f
                        drawLine(Accent, tail, b, 1.dp.toPx())
                    }
                }
            }
            .background(Panel)
            .border(1.dp, Accent, Corner)
            .clickable(enabled = !closed.isRunning) {
                scope.launch {
                    closed.animateTo(1f, tween(170, easing = FastOutSlowInEasing))
                    onClick()
                    closed.snapTo(0f)
                }
            }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = Accent, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2,
                lineHeight = 18.sp, textAlign = TextAlign.Center)
            Text(subtitle, color = Color(0xFFBBBBBB), fontSize = 11.sp, maxLines = 2,
                lineHeight = 13.sp, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
        }
    }
}

// Botón de red social: los tres miden lo mismo y cada uno lleva su color
@Composable
fun BrandButton(text: String, brush: Brush, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(50.dp).clip(Corner).background(brush).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
