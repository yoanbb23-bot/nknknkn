package cu.telefonia.pueblo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

// Temas: colores, modo oscuro AMOLED, tamaño de los iconos y actualización
@Composable
fun ThemesScreen(modifier: Modifier, onBack: () -> Unit) {
    val context = LocalContext.current
    var updating by rememberSaveable { mutableStateOf(false) }
    if (updating) UpdateDialog { updating = false }
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Volver", color = Mint) }
            Text("Temas", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }

        Section("Tema de color")
        palettes.forEachIndexed { index, item ->
            val shape = RoundedCornerShape(16.dp)
            Row(
                Modifier.fillMaxWidth().clip(shape).background(Card)
                    .border(1.dp, if (Settings.theme == index) Mint else Card, shape)
                    .clickable { Settings.chooseTheme(context, index) }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(item.name, color = Ink, modifier = Modifier.weight(1f))
                listOf(item.night, item.a, item.b, item.c).forEach {
                    Box(Modifier.padding(start = 6.dp).size(18.dp).clip(CircleShape).background(it).border(1.dp, Soft, CircleShape))
                }
                Text(if (Settings.theme == index) "✓" else "", color = Mint, modifier = Modifier.padding(start = 8.dp).width(16.dp))
            }
        }

        Section("Modo oscuro")
        Option("Modo oscuro AMOLED", "Fondo negro puro para ahorrar batería", Settings.amoled) {
            Settings.changeAmoled(context, it)
        }

        Section("Tamaño de los iconos")
        SizeSetting("Tamaño de los iconos", Settings.iconScale, 0.7f..1.4f) { Settings.changeIconScale(context, it) }
        SizeSetting("Tamaño de la letra de los iconos", Settings.labelScale, 0.7f..1.5f) { Settings.changeLabelScale(context, it) }
        TextButton(onClick = {
            Settings.changeIconScale(context, 1f)
            Settings.changeLabelScale(context, DEFAULT_LABEL)
        }) { Text("Restablecer tamaños", color = Sun) }

        Section("Actualización")
        Button(onClick = { updating = true }, modifier = Modifier.fillMaxWidth()) { Text("Actualizar") }
        Text("Versión instalada: ${Updater.versionName(context)}. La actualización interna es para los usuarios con licencia.",
            color = Soft, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 4.dp))
        Spacer(Modifier.height(12.dp))
    }
}

// Ajustes: funciones de la aplicación
@Composable
fun SettingsScreen(modifier: Modifier, onBack: () -> Unit) {
    val context = LocalContext.current
    var routerSaved by remember { mutableStateOf(RouterStore.load(context) != null) }
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Volver", color = Mint) }
            Text("Ajustes", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }

        Section("Nauta Hogar")
        Option("Ventana flotante de Nauta", "Tiempo conectado y restante mientras hay una sesión",
            Settings.floating && !Nauta.windowClosed) {
            Settings.changeFloating(context, it)
            Nauta.closeWindow(false)
        }
        if (!Overlay.allowed) TextButton(onClick = { Overlay.askPermission(context) }) {
            Text("Permitir que se vea sobre otras aplicaciones", color = Sun)
        }

        Section("Router")
        Text(if (routerSaved) "Hay un usuario y una contraseña de router guardados en este teléfono."
            else "Todavía no hay datos de router guardados.", color = Soft, fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 4.dp))
        if (routerSaved) TextButton(onClick = {
            RouterStore.forget(context)
            routerSaved = false
        }) { Text("Olvidar usuario y contraseña del router", color = Sun) }

        Section("Licencia")
        Text(License.state.text, color = Mint, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 4.dp))
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun Section(title: String) {
    Text(title, color = Sun, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp, start = 4.dp))
}

@Composable
private fun SizeSetting(title: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card).padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("${(value * 100).roundToInt()} %", color = Mint, fontWeight = FontWeight.Bold)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun Option(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontWeight = FontWeight.SemiBold)
            Text(detail, color = Soft, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
