package com.parkbella.estudio

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun NotesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("notas", Context.MODE_PRIVATE) }
    var note by remember { mutableStateOf(prefs.getString("nota", "") ?: "") }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Mis notas", onBack)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Escribe lo que quieres en tu paquete. La nota se guarda sola.", color = Color.White)
            OutlinedTextField(
                value = note,
                onValueChange = {
                    note = it
                    prefs.edit().putString("nota", it).apply()
                },
                label = { Text("Mi nota") },
                modifier = Modifier.fillMaxWidth().height(260.dp)
            )
            Button(
                enabled = note.isNotBlank(),
                onClick = {
                    try {
                        openWhatsApp(context, "Hola Park Bella Estudio, esto es lo que quiero en mi paquete:\n\n$note")
                    } catch (e: Exception) {
                        Toast.makeText(context, "No se pudo abrir WhatsApp", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Enviar por WhatsApp") }
        }
    }
}

private val cubaCodes = listOf(
    "Saldo y consultas" to listOf(
        "Consultar saldo" to "*222#",
        "Consultar bonos" to "*222*266#",
        "Consultar datos móviles" to "*222*328#",
        "Estado del plan de voz" to "*222*869#",
        "Estado del plan de SMS" to "*222*767#",
        "Estado del Plan Amigos" to "*222*264#",
        "Límite de recarga mensual" to "*222*732#"
    ),
    "Planes, recargas y saldo" to listOf(
        "Comprar planes" to "*133#",
        "Transferir o adelantar saldo" to "*234#",
        "Recargar con cupón" to "*666"
    ),
    "Atención y emergencias" to listOf(
        "Atención al cliente móvil" to "*2266",
        "Buzón de voz" to "*123",
        "Ambulancia" to "104",
        "Bomberos" to "105",
        "Policía" to "106"
    ),
    "Llamadas y teléfono" to listOf(
        "Activar llamada en espera" to "*43#",
        "Desactivar llamada en espera" to "#43#",
        "Quitar desvío de llamadas" to "#21#",
        "Ver IMEI" to "*#06#"
    )
)

private fun dial(context: Context, code: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(code))))
    } catch (e: Exception) {
        Toast.makeText(context, "No se pudo abrir el teléfono", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun CodesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var number by remember { mutableStateOf("") }
    val clean = number.filter { it.isDigit() }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Códigos de Cuba", onBack)
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = number,
                        onValueChange = { number = it },
                        label = { Text("Número de teléfono") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = clean.isNotEmpty(),
                        onClick = { dial(context, "*99$clean") },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Llamar con *99 (paga quien recibe)") }
                    Button(
                        enabled = clean.isNotEmpty(),
                        onClick = { dial(context, "#31#$clean") },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Llamar ocultando mi número") }
                }
            }
            cubaCodes.forEach { (section, codes) ->
                item { Text(section, color = Color(0xFFD4AF37), fontSize = 17.sp) }
                items(codes) { (title, code) ->
                    MenuCard(title, code) { dial(context, code) }
                }
            }
        }
    }
}
