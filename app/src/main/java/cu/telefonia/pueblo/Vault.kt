package cu.telefonia.pueblo

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.annotation.RequiresApi
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

// Datos cifrados con una clave que no sale del almacén seguro de Android (Android 6 o superior)
class Vault(context: Context) {
    private val prefs = context.getSharedPreferences("nauta", Context.MODE_PRIVATE)
    val available = Build.VERSION.SDK_INT >= 23

    fun save(name: String, parts: List<String>): Boolean {
        if (Build.VERSION.SDK_INT < 23) return false
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key())
            val data = cipher.doFinal(parts.joinToString("\u0000").toByteArray())
            prefs.edit().putString(name, text(cipher.iv) + ":" + text(data)).commit()
        } catch (e: Exception) {
            false
        }
    }

    fun load(name: String): List<String>? {
        if (Build.VERSION.SDK_INT < 23) return null
        return try {
            val stored = prefs.getString(name, null) ?: return null
            val (iv, data) = stored.split(":").map { Base64.decode(it, Base64.NO_WRAP) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(data)).split("\u0000")
        } catch (e: Exception) {
            null
        }
    }

    fun remove(name: String) = prefs.edit().remove(name).apply()

    private fun text(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)

    @RequiresApi(23)
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey("nauta", null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder("nauta", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }
}
