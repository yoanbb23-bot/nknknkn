package cu.cubmobile.licencias

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Base64
import android.view.View
import android.view.WindowManager
import android.widget.*
import cu.telefonia.licencia.Licencia
import java.security.PrivateKey
import java.security.Signature

// Solo para el dueño: crea licencias con la clave secreta, que se pega una vez
class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("clave", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        draw()
    }

    // Acepta la clave solo si corresponde a la que verifica la aplicación
    private fun parse(text: String): PrivateKey? = try {
        val key = Licencia.privateKey(Base64.decode(text.filterNot { it.isWhitespace() }, Base64.DEFAULT))
        val data = "prueba".toByteArray()
        val signature = Signature.getInstance("SHA256withECDSA").run { initSign(key); update(data); sign() }
        val ok = Signature.getInstance("SHA256withECDSA").run { initVerify(Licencia.publicKey()); update(data); verify(signature) }
        if (ok) key else null
    } catch (e: Exception) {
        null
    }

    private fun say(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    private fun draw() {
        val pad = (20 * resources.displayMetrics.density).toInt()
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }
        fun add(view: View) = box.addView(view, LinearLayout.LayoutParams(-1, -2))
        fun text(value: String, size: Float = 15f) = TextView(this).apply { this.text = value; textSize = size }.also { add(it) }
        fun field(hintText: String) = EditText(this).apply { hint = hintText }.also { add(it) }
        fun button(value: String, action: () -> Unit) = Button(this).apply { text = value; setOnClickListener { action() } }.also { add(it) }

        text("Cub.Mobile Licencias", 22f)
        val key = parse(prefs.getString("secreta", "") ?: "")
        if (key == null) {
            text("Pegue su clave secreta (solo la primera vez)")
            val input = field("Clave secreta")
            button("Guardar clave") {
                val value = input.text.toString()
                if (parse(value) == null) say("La clave no es correcta") else {
                    prefs.edit().putString("secreta", value).apply()
                    draw()
                }
            }
        } else {
            text("Código del teléfono del usuario")
            val device = field("XXXX-XXXX-XXXX")
            text("Nivel y duración")
            // Gratis: por seguirlo en redes, un mes. Ultimate: de pago
            val options = listOf(
                "Gratis (redes sociales) · 30 días" to 30L,
                "Ultimate (de pago) · 1 año" to 365L,
                "Ultimate (de pago) · permanente" to 0L
            )
            val spinner = Spinner(this).apply {
                adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, options.map { it.first })
            }
            add(spinner)
            var license = ""
            lateinit var output: TextView
            button("Generar licencia") {
                val code = Licencia.cleanDevice(device.text.toString())
                if (code.length != 12) say("El código debe tener 12 caracteres") else {
                    val choice = spinner.selectedItemPosition
                    val days = options[choice].second
                    val expiry = if (days == 0L) 0L else System.currentTimeMillis() / 86_400_000L + days
                    license = Licencia.create(key, code, expiry, ultimate = choice > 0)
                    output.text = license
                }
            }
            output = text("", 13f).apply { setTextIsSelectable(true) }
            button("Copiar") {
                if (license.isEmpty()) say("Primero genere la licencia") else {
                    (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                        .setPrimaryClip(ClipData.newPlainText("licencia", license))
                    say("Licencia copiada")
                }
            }
            button("Enviar (WhatsApp u otra app)") {
                if (license.isEmpty()) say("Primero genere la licencia") else startActivity(Intent.createChooser(
                    Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, license), "Enviar licencia"))
            }
        }
        setContentView(ScrollView(this).apply { addView(box) })
    }
}
