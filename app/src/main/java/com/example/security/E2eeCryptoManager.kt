package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * End-to-End Encryption (E2EE) manager using authenticated AES-256-GCM.
 *
 * Supports two zero-knowledge modes:
 * 1. Device Hardware-Backed Keystore Mode (default): Uses an AndroidKeyStore AES-256 key.
 * 2. Cross-Device Vault Passphrase Mode: Derives a 256-bit AES key via PBKDF2-HMAC-SHA256
 *    (120,000 iterations) with a synced salt so encrypted notes can be decrypted on MatePad,
 *    phone, and other devices using the user's secret vault passphrase.
 */
class E2eeCryptoManager {

    private val secureRandom = SecureRandom()

    @Volatile
    private var passphraseKey: SecretKey? = null

    @Volatile
    private var passphraseFingerprint: String = ""

    fun hasActivePassphrase(): Boolean = passphraseKey != null

    fun generateSaltBase64(): String {
        val salt = ByteArray(16)
        secureRandom.nextBytes(salt)
        return Base64.encodeToString(salt, Base64.NO_WRAP)
    }

    /**
     * Unlocks the cross-device E2EE vault in memory using the user's passphrase and salt.
     * Passphrase itself is never persisted in plaintext or uploaded to the cloud.
     */
    fun unlockWithPassphrase(passphrase: String, saltBase64: String): String {
        require(passphrase.length >= 6) { "Kasa parolası en az 6 karakter olmalıdır." }
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val keyBytes = factory.generateSecret(spec).encoded
        val derived = SecretKeySpec(keyBytes, KeyProperties.KEY_ALGORITHM_AES)
        passphraseKey = derived
        passphraseFingerprint = computeFingerprint(keyBytes)
        return passphraseFingerprint
    }

    fun lockPassphraseVault() {
        passphraseKey = null
        passphraseFingerprint = ""
    }

    fun currentKeyFingerprint(): String {
        if (passphraseFingerprint.isNotEmpty()) return "KASA-$passphraseFingerprint"
        return "CIHAZ-AES256-GCM"
    }

    fun isEncryptedPayload(value: String): Boolean {
        return value.startsWith(PREFIX_PASSPHRASE) || value.startsWith(PREFIX_DEVICE)
    }

    /**
     * Encrypts plaintext into an authenticated AES-256-GCM payload:
     * `e2ee:v1:<mode>:<base64-iv>:<base64-ciphertext-and-tag>`
     */
    fun encrypt(plaintext: String): String {
        if (plaintext.isEmpty()) return ""
        val activePassKey = passphraseKey
        return if (activePassKey != null) {
            val iv = ByteArray(GCM_IV_LENGTH_BYTES)
            secureRandom.nextBytes(iv)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, activePassKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            "$PREFIX_PASSPHRASE${Base64.encodeToString(iv, Base64.NO_WRAP)}:${Base64.encodeToString(encrypted, Base64.NO_WRAP)}"
        } else {
            val key = getOrCreateDeviceKey()
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            "$PREFIX_DEVICE${Base64.encodeToString(iv, Base64.NO_WRAP)}:${Base64.encodeToString(encrypted, Base64.NO_WRAP)}"
        }
    }

    /**
     * Decrypts an authenticated AES-256-GCM payload back to UTF-8 text.
     * Returns a clear locked placeholder if the cross-device passphrase vault is locked.
     */
    fun decrypt(payload: String): DecryptResult {
        if (payload.isEmpty() || !isEncryptedPayload(payload)) {
            return DecryptResult.Plaintext(payload)
        }
        return try {
            when {
                payload.startsWith(PREFIX_PASSPHRASE) -> {
                    val key = passphraseKey ?: return DecryptResult.VaultLocked
                    val body = payload.removePrefix(PREFIX_PASSPHRASE)
                    val parts = body.split(":")
                    if (parts.size != 2) return DecryptResult.Error("Geçersiz şifreli veri biçimi.")
                    val iv = Base64.decode(parts[0], Base64.NO_WRAP)
                    val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
                    val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                    val plain = String(cipher.doFinal(ciphertext), Charsets.UTF_8)
                    DecryptResult.Plaintext(plain)
                }
                payload.startsWith(PREFIX_DEVICE) -> {
                    val key = getOrCreateDeviceKey()
                    val body = payload.removePrefix(PREFIX_DEVICE)
                    val parts = body.split(":")
                    if (parts.size != 2) return DecryptResult.Error("Geçersiz cihaz şifreleme biçimi.")
                    val iv = Base64.decode(parts[0], Base64.NO_WRAP)
                    val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
                    val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                    val plain = String(cipher.doFinal(ciphertext), Charsets.UTF_8)
                    DecryptResult.Plaintext(plain)
                }
                else -> DecryptResult.Plaintext(payload)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Decryption failed (wrong passphrase or different device key)", e)
            DecryptResult.Error("Şifre çözülemedi. Kasa parolanızı kontrol edin.")
        }
    }

    private fun getOrCreateDeviceKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(DEVICE_KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            DEVICE_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_LENGTH_BITS)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    private fun computeFingerprint(keyBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(keyBytes)
        return digest.take(6).joinToString("") { "%02X".format(it) }
    }

    sealed interface DecryptResult {
        data class Plaintext(val text: String) : DecryptResult
        data object VaultLocked : DecryptResult
        data class Error(val message: String) : DecryptResult
    }

    private companion object {
        const val TAG = "E2eeCryptoManager"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val DEVICE_KEY_ALIAS = "nurkalem_e2ee_master_v1"
        const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_LENGTH_BITS = 256
        const val GCM_IV_LENGTH_BYTES = 12
        const val GCM_TAG_LENGTH_BITS = 128
        const val PBKDF2_ITERATIONS = 120_000
        const val PREFIX_PASSPHRASE = "e2ee:v1:vault:"
        const val PREFIX_DEVICE = "e2ee:v1:device:"
    }
}
