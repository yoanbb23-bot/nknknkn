package com.parkbella.estudio

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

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

// Tarjeta del menú principal: al tocarla destella como un flash y se rompe
@Composable
fun ShatterCard(title: String, subtitle: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Box(
        modifier
            .fillMaxWidth()
            .height(96.dp)
            .drawWithContent {
                val t = progress.value
                if (t == 0f) {
                    drawContent()
                } else {
                    val w = size.width
                    val h = size.height
                    val center = Offset(w * 0.5f, h * 0.5f)
                    val edge = listOf(
                        Offset(0f, 0f), Offset(w * 0.35f, 0f), Offset(w * 0.7f, 0f), Offset(w, 0f),
                        Offset(w, h * 0.6f), Offset(w, h), Offset(w * 0.6f, h), Offset(w * 0.25f, h),
                        Offset(0f, h), Offset(0f, h * 0.4f)
                    )
                    for (i in edge.indices) {
                        val a = edge[i]
                        val b = edge[(i + 1) % edge.size]
                        val piece = Path().apply {
                            moveTo(center.x, center.y)
                            lineTo(a.x, a.y)
                            lineTo(b.x, b.y)
                            close()
                        }
                        val away = (a + b) / 2f - center
                        val move = away * (t * 0.45f)
                        translate(move.x, move.y + h * 0.25f * t * t) {
                            clipPath(piece) { this@drawWithContent.drawContent() }
                            drawPath(piece, Color.White.copy(alpha = 1f - t),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                        }
                    }
                    drawRect(Color.White.copy(alpha = (1f - t * 2.5f).coerceIn(0f, 0.9f)))
                }
            }
            .clip(Corner)
            .background(Panel)
            .border(1.dp, Accent, Corner)
            .clickable(enabled = !progress.isRunning) {
                scope.launch {
                    progress.animateTo(1f, tween(180, easing = LinearEasing))
                    onClick()
                    progress.snapTo(0f)
                }
            }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Column {
            Text(title, color = Accent, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = Color(0xFFBBBBBB), fontSize = 13.sp, maxLines = 2,
                lineHeight = 16.sp, overflow = TextOverflow.Ellipsis)
        }
    }
}
