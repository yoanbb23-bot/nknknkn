package cu.telefonia.licencia

import java.math.BigInteger
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec

// Licencia firmada: CM1.<día de vencimiento, 0 = permanente>.<firma>
// La app solo lleva la clave pública; para crear licencias hace falta la secreta.
object Licencia {
    const val PUBLICA = "3059301306072a8648ce3d020106082a8648ce3d0301070342000462205ee254ff3e3fbeb0df50c9985845c13d7bc0196f71664b0565fcf3d82255de821dd1e7e14c52e84b5d37f7703dc1c6014477668ac4fcfb0bc6a5796edf85"

    fun publicKey(): PublicKey = KeyFactory.getInstance("EC")
        .generatePublic(X509EncodedKeySpec(PUBLICA.chunked(2).map { it.toInt(16).toByte() }.toByteArray()))

    fun privateKey(bytes: ByteArray): PrivateKey =
        KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(bytes))

    fun cleanDevice(text: String) = text.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }

    private fun message(device: String, expiry: Long) = "CubMobile|${cleanDevice(device)}|$expiry".toByteArray()

    fun create(key: PrivateKey, device: String, expiry: Long): String {
        val signer = Signature.getInstance("SHA256withECDSA")
        signer.initSign(key)
        signer.update(message(device, expiry))
        return "CM1.$expiry." + BigInteger(1, signer.sign()).toString(36)
    }

    // Devuelve el día de vencimiento (0 = permanente) o null si la licencia no es válida
    fun read(license: String, device: String, key: PublicKey = publicKey()): Long? = try {
        val parts = Regex("""CM1\.(\d+)\.([0-9a-z]+)""").find(license.filterNot { it.isWhitespace() })!!.groupValues
        val expiry = parts[1].toLong()
        val verifier = Signature.getInstance("SHA256withECDSA")
        verifier.initVerify(key)
        verifier.update(message(device, expiry))
        if (verifier.verify(BigInteger(parts[2], 36).toByteArray())) expiry else null
    } catch (e: Exception) {
        null
    }
}
