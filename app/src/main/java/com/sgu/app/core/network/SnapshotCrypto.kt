package com.sgu.app.core.network

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Abstraction for authenticated encryption/decryption of sensitive local snapshot caches.
 * Allows Android Keystore-backed AES-256-GCM in production and deterministic/JVM ciphers in tests.
 */
interface SnapshotCipher {
    fun encrypt(plaintext: ByteArray): ByteArray
    fun decrypt(ciphertextWithIv: ByteArray): ByteArray
}

/**
 * Android Keystore-backed AES-256-GCM cipher.
 * Prepends a 12-byte random IV to the authenticated ciphertext.
 */
class AndroidKeystoreSnapshotCipher(
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
) : SnapshotCipher {

    override fun encrypt(plaintext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plaintext)
        return ByteArray(1 + iv.size + encrypted.size).apply {
            this[0] = iv.size.toByte()
            System.arraycopy(iv, 0, this, 1, iv.size)
            System.arraycopy(encrypted, 0, this, 1 + iv.size, encrypted.size)
        }
    }

    override fun decrypt(ciphertextWithIv: ByteArray): ByteArray {
        if (ciphertextWithIv.size < 2) {
            throw IllegalArgumentException("Corrupted encrypted payload")
        }
        val ivLength = ciphertextWithIv[0].toInt() and 0xFF
        if (ivLength <= 0 || ciphertextWithIv.size <= 1 + ivLength) {
            throw IllegalArgumentException("Invalid IV length in encrypted payload")
        }
        val iv = ciphertextWithIv.copyOfRange(1, 1 + ivLength)
        val encrypted = ciphertextWithIv.copyOfRange(1 + ivLength, ciphertextWithIv.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        return cipher.doFinal(encrypted)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val DEFAULT_KEY_ALIAS = "sgu_snapshot_cache_aes256_gcm_v1"
    }
}

/**
 * Manages encrypted snapshot persistence with safe, verified migration from legacy plaintext
 * `sgu_snapshot_cache_v1.json` and graceful recovery from corrupted or undecryptable files.
 */
class EncryptedSnapshotStore(
    private val directory: File,
    private val cipher: SnapshotCipher,
    private val encryptedFilename: String = DEFAULT_ENCRYPTED_FILENAME,
    private val legacyPlaintextFilename: String = DEFAULT_LEGACY_FILENAME,
) {
    private val lock = Any()
    private val encryptedFile: File get() = File(directory, encryptedFilename)
    private val legacyFile: File get() = File(directory, legacyPlaintextFilename)

    fun readSnapshotJson(): String? = synchronized(lock) {
        if (encryptedFile.exists()) {
            return runCatching {
                val bytes = encryptedFile.readBytes()
                String(cipher.decrypt(bytes), Charsets.UTF_8)
            }.getOrElse {
                // Corrupted or undecryptable (e.g., key invalidated): remove bad file and recover cleanly.
                encryptedFile.delete()
                null
            }
        }

        if (legacyFile.exists()) {
            val plaintext = runCatching { legacyFile.readText(Charsets.UTF_8) }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: run {
                    legacyFile.delete()
                    return null
                }

            // Migrate plaintext -> encrypted, verify decryption before deleting legacy plaintext.
            val migrated = runCatching {
                writeEncryptedAtomically(plaintext)
                val verified = String(cipher.decrypt(encryptedFile.readBytes()), Charsets.UTF_8)
                verified == plaintext
            }.getOrDefault(false)

            if (migrated) {
                legacyFile.delete()
                return plaintext
            } else {
                // Migration failed: keep legacy file untouched? No, we can still return plaintext
                // for this session without deleting it, or clean up partial .enc.
                if (encryptedFile.exists()) encryptedFile.delete()
                return plaintext
            }
        }

        return null
    }

    fun writeSnapshotJson(json: String?) = synchronized(lock) {
        runCatching {
            if (json.isNullOrBlank()) {
                File(directory, "${encryptedFilename}.tmp").delete()
                encryptedFile.delete()
                legacyFile.delete()
            } else {
                writeEncryptedAtomically(json)
                if (legacyFile.exists()) {
                    legacyFile.delete()
                }
            }
        }
        Unit
    }

    private fun writeEncryptedAtomically(json: String) {
        if (!directory.exists()) {
            directory.mkdirs()
        }
        val tmpFile = File(directory, "${encryptedFilename}.tmp")
        val encryptedBytes = cipher.encrypt(json.toByteArray(Charsets.UTF_8))
        tmpFile.writeBytes(encryptedBytes)
        if (!tmpFile.renameTo(encryptedFile)) {
            tmpFile.copyTo(encryptedFile, overwrite = true)
            tmpFile.delete()
        }
    }

    companion object {
        const val DEFAULT_ENCRYPTED_FILENAME = "sgu_snapshot_cache_v1.enc"
        const val DEFAULT_LEGACY_FILENAME = "sgu_snapshot_cache_v1.json"
    }
}
