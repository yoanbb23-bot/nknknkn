package com.parkbella.estudio

import androidx.core.content.ContextCompat
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.telephony.TelephonyManager
import android.os.Looper
import android.os.Handler
import android.os.Build
import android.content.pm.PackageManager
import android.annotation.SuppressLint
import android.Manifest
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
                shape = Corner,
                modifier = Modifier.fillMaxWidth().height(260.dp)
            )
            AppButton(
                "Enviar por WhatsApp",
                enabled = note.isNotBlank(),
                onClick = {
                    try {
                        openWhatsApp(context, "Hola Park Bella Estudio, esto es lo que quiero en mi paquete:\n\n$note")
                    } catch (e: Exception) {
                        Toast.makeText(context, "No se pudo abrir WhatsApp", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private val cubaCodes = listOf(
    "Saldo" to "*222#",
    "Bonos" to "*222*266#",
    "Datos" to "*222*328#",
    "Plan de voz" to "*222*869#",
    "Plan SMS" to "*222*767#",
    "Plan Amigos" to "*222*264#",
    "Límite recarga" to "*222*732#",
    "Comprar planes" to "*133#",
    "Transferir saldo" to "*234#",
    "Recargar cupón" to "*666",
    "Atención cliente" to "*2266",
    "Buzón de voz" to "*123",
    "Ambulancia" to "104",
    "Bomberos" to "105",
    "Policía" to "106",
    "Activar espera" to "*43#",
    "Quitar espera" to "#43#",
    "Quitar desvío" to "#21#",
    "Ver IMEI" to "*#06#"
)

private fun message(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

private fun open(context: Context, action: String, code: String) {
    try {
        context.startActivity(Intent(action, Uri.parse("tel:" + Uri.encode(code))))
    } catch (e: Exception) {
        message(context, "No se pudo ejecutar el código")
    }
}

// Las consultas *222 muestran la respuesta dentro de la app (Android 8 o superior).
// El resto se ejecuta directamente; los menús aparecen en una ventana sobre la app.
@SuppressLint("MissingPermission")
private fun run(context: Context, code: String, onReply: (String?) -> Unit) {
    if (code.startsWith("*222") && Build.VERSION.SDK_INT >= 26) {
        try {
            val phone = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            onReply("Consultando...")
            phone.sendUssdRequest(code, object : TelephonyManager.UssdResponseCallback() {
                override fun onReceiveUssdResponse(t: TelephonyManager, request: String, response: CharSequence) {
                    onReply(response.toString())
                }

                override fun onReceiveUssdResponseFailed(t: TelephonyManager, request: String, failureCode: Int) {
                    onReply(null)
                    open(context, Intent.ACTION_CALL, code)
                }
            }, Handler(Looper.getMainLooper()))
            return
        } catch (e: Exception) {
            onReply(null)
        }
    }
    open(context, Intent.ACTION_CALL, code)
}

@Composable
fun CodesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var number by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<String?>(null) }
    var reply by remember { mutableStateOf<String?>(null) }
    val clean = number.filter { it.isDigit() }

    val askCall = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        val code = pending
        pending = null
        if (code != null) {
            if (ok) run(context, code) { reply = it }
            else message(context, "Sin el permiso de llamadas no se puede ejecutar aquí")
        }
    }

    fun execute(code: String) {
        // Android no deja que una app marque sola emergencias ni muestre el IMEI
        if (code in listOf("104", "105", "106", "*#06#")) open(context, Intent.ACTION_DIAL, code)
        else if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED
        ) run(context, code) { reply = it }
        else {
            pending = code
            askCall.launch(Manifest.permission.CALL_PHONE)
        }
    }

    reply?.let { text ->
        AlertDialog(
            onDismissRequest = { reply = null },
            shape = Corner,
            title = { Text("Respuesta") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { reply = null }) { Text("Cerrar") } }
        )
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Códigos de Cuba", onBack)
        Column(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = number,
                onValueChange = { number = it },
                placeholder = { Text("Número de teléfono") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                shape = Corner,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AppButton("Llamar con *99", Modifier.weight(1f), enabled = clean.isNotEmpty()) {
                    execute("*99$clean")
                }
                AppButton("Llamar oculto", Modifier.weight(1f), enabled = clean.isNotEmpty()) {
                    execute("#31#$clean")
                }
            }
            // Cuadrícula de 3 columnas que ocupa justo el alto que queda
            cubaCodes.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { (title, code) ->
                        Column(
                            Modifier.weight(1f).fillMaxHeight().clip(Corner).background(Color(0xEE151515))
                                .border(1.dp, Color(0xFFD4AF37), Corner).clickable { execute(code) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(title, color = Color(0xFFD4AF37), fontSize = 12.sp, maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                            Text(code, color = Color.White, fontSize = 12.sp, maxLines = 1)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
