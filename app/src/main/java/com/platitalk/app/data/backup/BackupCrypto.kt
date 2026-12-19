package com.platitalk.app.data.backup

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Authenticated encryption (AES-256-GCM) with PBKDF2-HMAC-SHA256 key derivation
 * using Android's standard JCA providers (0 KB external dependencies).
 */
internal object BackupCrypto {

    const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    const val DEFAULT_PBKDF2_ITERATIONS = 210_000
    const val MIN_PBKDF2_ITERATIONS = 100_000
    const val MAX_PBKDF2_ITERATIONS = 1_000_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128

    private val secureRandom = SecureRandom()

    data class EncryptedResult(
        val salt: ByteArray,
        val iv: ByteArray,
        val ciphertext: ByteArray,
        val iterations: Int
    )

    fun generateSalt(): ByteArray = ByteArray(SALT_BYTES).also(secureRandom::nextBytes)

    fun generateIv(): ByteArray = ByteArray(IV_BYTES).also(secureRandom::nextBytes)

    fun encrypt(
        plaintext: ByteArray,
        password: CharArray,
        aad: ByteArray,
        salt: ByteArray = generateSalt(),
        iv: ByteArray = generateIv(),
        iterations: Int = DEFAULT_PBKDF2_ITERATIONS
    ): EncryptedResult {
        val keyBytes = deriveKey(password, salt, iterations)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val keySpec = SecretKeySpec(keyBytes, "AES")
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))
            if (aad.isNotEmpty()) {
                cipher.updateAAD(aad)
            }
            val ciphertext = cipher.doFinal(plaintext)
            EncryptedResult(salt = salt, iv = iv, ciphertext = ciphertext, iterations = iterations)
        } finally {
            Arrays.fill(keyBytes, 0.toByte())
        }
    }

    fun decrypt(
        ciphertext: ByteArray,
        password: CharArray,
        salt: ByteArray,
        iv: ByteArray,
        aad: ByteArray,
        iterations: Int
    ): ByteArray {
        if (iterations !in MIN_PBKDF2_ITERATIONS..MAX_PBKDF2_ITERATIONS) {
            throw BackupException.CorruptedData("Parámetros criptográficos inválidos en el respaldo")
        }
        if (salt.size != SALT_BYTES || iv.size != IV_BYTES) {
            throw BackupException.CorruptedData("Parámetros de cifrado inválidos en el respaldo")
        }
        val keyBytes = deriveKey(password, salt, iterations)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val keySpec = SecretKeySpec(keyBytes, "AES")
            cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))
            if (aad.isNotEmpty()) {
                cipher.updateAAD(aad)
            }
            cipher.doFinal(ciphertext)
        } catch (_: AEADBadTagException) {
            throw BackupException.WrongPassword()
        } catch (err: Exception) {
            throw BackupException.CorruptedData("No se pudo descifrar el respaldo: ${err.localizedMessage ?: "error"}")
        } finally {
            Arrays.fill(keyBytes, 0.toByte())
        }
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
