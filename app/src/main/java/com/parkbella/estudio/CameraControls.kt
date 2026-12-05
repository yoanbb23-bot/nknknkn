package com.parkbella.estudio

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Yellow = Color(0xFFD4AF37)
private val Glass = Color(0xE6141008)
private val Red = Color(0xFFFF3B30)

// Opción de la barra superior: amarilla cuando está activada
@Composable
fun TopToggle(text: String, active: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(width = 76.dp, height = 36.dp).alpha(if (enabled) 1f else 0.4f)
            .clip(CircleShape).background(Glass).border(1.dp, Yellow, CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (active) Yellow else Color(0xFFFFE9A8), fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun ZoomDot(text: String, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(Glass).border(1.dp, Yellow, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (active) Yellow else Color(0xFFFFE9A8), fontSize = 12.sp,
            fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ModeLabel(text: String, active: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(width = 90.dp, height = 36.dp).clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (active) Yellow else Color(0xFFFFE9A8), fontSize = 14.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    }
}

// Disparador redondo: blanco para foto, rojo para video, cuadrado mientras graba
@Composable
fun Shutter(video: Boolean, recording: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val inner by animateDpAsState(if (recording) 30.dp else if (pressed) 52.dp else 62.dp, label = "disparador")
    val corner by animateDpAsState(if (recording) 6.dp else 31.dp, label = "forma")
    Box(
        Modifier.size(78.dp).alpha(if (enabled) 1f else 0.4f).border(4.dp, Yellow, CircleShape)
            .clip(CircleShape)
            .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
            .semantics { contentDescription = if (!video) "Tomar foto" else if (recording) "Detener" else "Grabar" },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(inner).clip(RoundedCornerShape(corner)).background(if (video) Red else Yellow))
    }
}

@Composable
fun GalleryButton(enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).alpha(if (enabled) 1f else 0.4f).clip(RoundedCornerShape(8.dp))
            .background(Glass).border(1.dp, Yellow, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = "Galería" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(28.dp)) {
            val w = size.width
            drawCircle(Yellow, w * 0.11f, Offset(w * 0.7f, w * 0.27f))
            drawPath(Path().apply {
                moveTo(0f, w * 0.85f)
                lineTo(w * 0.34f, w * 0.38f)
                lineTo(w * 0.58f, w * 0.68f)
                lineTo(w * 0.72f, w * 0.54f)
                lineTo(w, w * 0.85f)
                close()
            }, Yellow)
        }
    }
}

@Composable
fun FlipButton(enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).alpha(if (enabled) 1f else 0.4f).clip(CircleShape).background(Glass)
            .border(1.dp, Yellow, CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = "Girar cámara" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(28.dp)) {
            val w = size.width
            val line = Stroke(2.5.dp.toPx())
            for (start in listOf(200f, 20f)) {
                drawArc(Yellow, start, 130f, false, Offset(w * 0.12f, w * 0.12f),
                    Size(w * 0.76f, w * 0.76f), style = line)
            }
            // Puntas de las flechas al final de cada arco
            drawPath(Path().apply {
                moveTo(w * 0.70f, w * 0.34f); lineTo(w * 0.98f, w * 0.26f); lineTo(w * 0.88f, w * 0.55f); close()
            }, Yellow)
            drawPath(Path().apply {
                moveTo(w * 0.30f, w * 0.66f); lineTo(w * 0.02f, w * 0.74f); lineTo(w * 0.12f, w * 0.45f); close()
            }, Yellow)
        }
    }
}
