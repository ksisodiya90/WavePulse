package app.wavepulse.wifi.data

import android.util.Base64
import app.wavepulse.wifi.model.EncryptedExportPayload
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Passphrase-encrypted export/import for WavePulse local history & inventory.
 * Format: "WAVEPULSE_ENC_V1:<saltB64>:<ivB64>:<ciphertextB64>"
 * Uses PBKDF2WithHmacSHA256 (120,000 iterations) + AES-256-GCM.
 */
object EncryptedBackupManager {
    private const val MAGIC = "WAVEPULSE_ENC_V1"
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encryptBundle(payload: EncryptedExportPayload, passphrase: String): Result<String> = runCatching {
        require(passphrase.length >= 6) { "Use a passphrase of at least 6 characters" }
        val rng = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { rng.nextBytes(it) }
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        }
        val plain = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
        val ct = cipher.doFinal(plain)
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(ct, Base64.NO_WRAP)
        "$MAGIC:$saltB64:$ivB64:$ctB64"
    }

    fun decryptBundle(encoded: String, passphrase: String): Result<EncryptedExportPayload> = runCatching {
        val parts = encoded.trim().split(":")
        require(parts.size == 4 && parts[0] == MAGIC) { "Invalid WavePulse backup file format" }
        val salt = Base64.decode(parts[1], Base64.NO_WRAP)
        val iv = Base64.decode(parts[2], Base64.NO_WRAP)
        val ct = Base64.decode(parts[3], Base64.NO_WRAP)
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        }
        val plain = String(cipher.doFinal(ct), Charsets.UTF_8)
        json.decodeFromString<EncryptedExportPayload>(plain)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val bytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(bytes, "AES")
    }
}
