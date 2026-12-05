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
