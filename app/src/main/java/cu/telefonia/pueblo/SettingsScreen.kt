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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SettingsScreen(modifier: Modifier, onBack: () -> Unit) {
    val context = LocalContext.current
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Volver", color = Mint) }
            Text("Ajustes", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Text("Temas", color = Soft)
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
        Option("Modo oscuro AMOLED", "Fondo negro puro para ahorrar batería", Settings.amoled) {
            Settings.changeAmoled(context, it)
        }
        Option("Ventana flotante de Nauta", "Tiempo conectado y restante mientras hay una sesión",
            Settings.floating && !Nauta.windowClosed) {
            Settings.changeFloating(context, it)
            Nauta.closeWindow(false)
        }
        if (!Overlay.allowed) TextButton(onClick = { Overlay.askPermission(context) }) {
            Text("Permitir que se vea sobre otras aplicaciones", color = Sun)
        }
        Text("Licencia", color = Soft)
        Text(License.state.text, color = Ink)
        LicenseForm()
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
