package cu.telefonia.pueblo

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi

fun call(context: Context, code: String): Boolean = try {
    context.startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(code))))
    true
} catch (e: Exception) {
    false
}

// Consulta cuya respuesta se recibe dentro de la app (Android 8 o superior)
@RequiresApi(Build.VERSION_CODES.O)
object Ussd {
    @SuppressLint("MissingPermission")
    fun ask(context: Context, code: String, onReply: (String) -> Unit, onFail: () -> Unit): Boolean = try {
        val phone = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        phone.sendUssdRequest(code, object : TelephonyManager.UssdResponseCallback() {
            override fun onReceiveUssdResponse(t: TelephonyManager, request: String, response: CharSequence) {
                onReply(response.toString())
            }

            override fun onReceiveUssdResponseFailed(t: TelephonyManager, request: String, failureCode: Int) {
                onFail()
            }
        }, Handler(Looper.getMainLooper()))
        true
    } catch (e: Exception) {
        false
    }
}
