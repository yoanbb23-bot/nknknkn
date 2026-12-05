package cu.telefonia.pueblo

import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun NautaScreen(modifier: Modifier) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val vault = remember { Vault(context) }
    val saved = remember { vault.load("cuenta")?.takeIf { it.size == 2 } }
    var user by remember { mutableStateOf(saved?.get(0) ?: "") }
    var password by remember { mutableStateOf(saved?.get(1) ?: "") }
    var remember by rememberSaveable { mutableStateOf(vault.available) }
    var visible by remember { mutableStateOf(false) }
    var hasSaved by remember { mutableStateOf(saved != null) }
    LaunchedEffect(Unit) { Nauta.restore(context.applicationContext) }
    LaunchedEffect(Nauta.busy) { if (!Nauta.busy) hasSaved = vault.load("cuenta") != null }
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Nauta Hogar", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        val session = Nauta.session
        if (session == null) {
            Text("Conéctese a su Wi-Fi de Nauta Hogar e inicie sesión", color = Soft, fontSize = 13.sp,
                textAlign = TextAlign.Center)
            OutlinedTextField(
                value = user, onValueChange = { user = it }, singleLine = true, shape = shape,
                label = { Text("Usuario") }, placeholder = { Text("usuario@nauta.com.cu", color = Soft) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = password, onValueChange = { password = it }, singleLine = true, shape = shape,
                label = { Text("Contraseña") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = { TextButton(onClick = { visible = !visible }) { Text(if (visible) "Ocultar" else "Ver") } },
                modifier = Modifier.fillMaxWidth()
            )
            if (vault.available) Row(
                Modifier.fillMaxWidth().clickable { remember = !remember },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = remember, onCheckedChange = { remember = it })
                Text("Guardar usuario y contraseña", color = Color.White)
            }
            Action("Iniciar sesión", Mint, !Nauta.busy && user.isNotBlank() && password.isNotEmpty()) {
                focus.clearFocus()
                Nauta.login(context, user, password, remember && vault.available)
            }
            if (hasSaved) TextButton(enabled = !Nauta.busy, onClick = {
                vault.remove("cuenta")
                user = ""
                password = ""
                hasSaved = false
            }) { Text("Borrar datos guardados", color = Coral) }
        } else {
            Text("Conectado como", color = Soft)
            Text(session.username, color = Mint, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Nauta.time?.let { Text("Tiempo disponible: $it", color = Color.White, fontSize = 16.sp) }
            Action("Actualizar tiempo", Sky, !Nauta.busy) { Nauta.refresh(context) }
            Action("Cerrar sesión", Coral, !Nauta.busy) { Nauta.logout(context) }
            if (!Nauta.busy && Nauta.message.isNotEmpty()) TextButton(onClick = { Nauta.discard(context) }) {
                Text("Olvidar esta sesión", color = Soft)
            }
        }
        if (Nauta.busy) CircularProgressIndicator()
        if (Nauta.message.isNotEmpty()) Text(Nauta.message, color = Sun, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Action(text: String, color: Color, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().height(50.dp),
        shape = RoundedCornerShape(25.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = color, contentColor = Night,
            disabledContainerColor = Card, disabledContentColor = Soft
        )
    ) { Text(text, fontWeight = FontWeight.Bold) }
}
