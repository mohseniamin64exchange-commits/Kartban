package com.example.data

import android.util.Base64
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal object BackupEncryption {
    const val MIN_PASSWORD_LENGTH = 12
    const val MAX_FILE_SIZE = 32 * 1024 * 1024
    private const val PREFIX = "KARTBAN-ENC-1:"
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private val random = SecureRandom()

    fun encrypt(json: String, password: String): ByteArray {
        require(password.length >= MIN_PASSWORD_LENGTH)
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(PREFIX.toByteArray(Charsets.UTF_8))
        val data = salt + iv + cipher.doFinal(json.toByteArray(Charsets.UTF_8))
        return (PREFIX + Base64.encodeToString(data, Base64.NO_WRAP))
            .toByteArray(Charsets.UTF_8)
            .also { require(it.size <= MAX_FILE_SIZE) }
    }

    fun decode(file: String, password: String): String {
        if (file.trimStart().startsWith("{")) return file // Legacy plaintext backup.
        require(file.startsWith(PREFIX) && password.isNotEmpty())
        val data = Base64.decode(file.removePrefix(PREFIX), Base64.NO_WRAP)
        require(data.size >= SALT_BYTES + IV_BYTES + TAG_BITS / 8)
        val salt = data.copyOfRange(0, SALT_BYTES)
        val iv = data.copyOfRange(SALT_BYTES, SALT_BYTES + IV_BYTES)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(PREFIX.toByteArray(Charsets.UTF_8))
        return cipher.doFinal(data, SALT_BYTES + IV_BYTES, data.size - SALT_BYTES - IV_BYTES)
            .toString(Charsets.UTF_8)
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, 1_300_000, 256)
        try {
            // This provider algorithm is available on Android API 24.
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
            return try { SecretKeySpec(bytes, "AES") } finally { bytes.fill(0) }
        } finally {
            spec.clearPassword()
        }
    }
}

