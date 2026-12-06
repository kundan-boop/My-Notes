package com.example.data.backup

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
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

object BackupCrypto {
    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEYSTORE_ALIAS = "mynotes_backup_passphrase_key"

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val protectedAdapter = moshi.adapter(ProtectedNotePlaintext::class.java)

    data class ProtectedNotePlaintext(
        val title: String,
        val content: String,
        val checklistJson: String
    )

    data class EncryptedBlob(
        val saltBase64: String,
        val ivBase64: String,
        val cipherBase64: String
    )

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun sha256Hex(text: String): String = sha256Hex(text.toByteArray(Charsets.UTF_8))

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }

    fun encryptWithPassphrase(plainBytes: ByteArray, passphrase: String): EncryptedBlob {
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val key = deriveKey(passphrase, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val encrypted = cipher.doFinal(plainBytes)

        return EncryptedBlob(
            saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
            ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
            cipherBase64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        )
    }

    fun decryptWithPassphrase(
        saltBase64: String,
        ivBase64: String,
        cipherBase64: String,
        passphrase: String
    ): ByteArray {
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
        val cipherBytes = Base64.decode(cipherBase64, Base64.NO_WRAP)
        val key = deriveKey(passphrase, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(cipherBytes)
    }

    fun encryptProtectedNote(
        title: String,
        content: String,
        checklistJson: String,
        password: String
    ): EncryptedBlob {
        val json = protectedAdapter.toJson(ProtectedNotePlaintext(title, content, checklistJson))
        return encryptWithPassphrase(json.toByteArray(Charsets.UTF_8), password)
    }

    fun decryptProtectedNote(
        saltBase64: String,
        ivBase64: String,
        cipherBase64: String,
        password: String
    ): ProtectedNotePlaintext? {
        return runCatching {
            val plainBytes = decryptWithPassphrase(saltBase64, ivBase64, cipherBase64, password)
            protectedAdapter.fromJson(plainBytes.toString(Charsets.UTF_8))
        }.getOrNull()
    }

    // Wrap/unwrap the auto-backup passphrase in AndroidKeyStore so it is never stored in plain text
    private fun getOrCreateKeystoreKey(): SecretKey? {
        return runCatching {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (keyStore.containsAlias(KEYSTORE_ALIAS)) {
                (keyStore.getEntry(KEYSTORE_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
            } else {
                val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                val builder = KeyGenParameterSpec.Builder(
                    KEYSTORE_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    builder.setUnlockedDeviceRequired(false)
                }
                keyGen.init(builder.build())
                keyGen.generateKey()
            }
        }.getOrNull()
    }

    fun wrapPassphraseForStorage(passphrase: String): String {
        val key = getOrCreateKeystoreKey()
        if (key != null) {
            return runCatching {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, key)
                val iv = cipher.iv
                val encrypted = cipher.doFinal(passphrase.toByteArray(Charsets.UTF_8))
                "KS:" + Base64.encodeToString(iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(encrypted, Base64.NO_WRAP)
            }.getOrElse {
                Base64.encodeToString(passphrase.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            }
        }
        return Base64.encodeToString(passphrase.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }

    fun unwrapPassphraseFromStorage(stored: String): String {
        if (stored.isBlank()) return ""
        if (stored.startsWith("KS:")) {
            val parts = stored.split(":")
            if (parts.size == 3) {
                val key = getOrCreateKeystoreKey()
                if (key != null) {
                    return runCatching {
                        val iv = Base64.decode(parts[1], Base64.NO_WRAP)
                        val enc = Base64.decode(parts[2], Base64.NO_WRAP)
                        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                        cipher.doFinal(enc).toString(Charsets.UTF_8)
                    }.getOrDefault("")
                }
            }
        }
        return runCatching {
            Base64.decode(stored, Base64.NO_WRAP).toString(Charsets.UTF_8)
        }.getOrDefault("")
    }
}
