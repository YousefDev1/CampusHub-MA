package com.sgu.app

import com.sgu.app.core.network.EncryptedSnapshotStore
import com.sgu.app.core.network.SnapshotCipher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class EncryptedSnapshotStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class JvmAesGcmCipher(
        private val key: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey(),
        private val failDecrypt: Boolean = false,
    ) : SnapshotCipher {
        private val random = SecureRandom()

        override fun encrypt(plaintext: ByteArray): ByteArray {
            val iv = ByteArray(12).also { random.nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
            val encrypted = cipher.doFinal(plaintext)
            return ByteArray(1 + iv.size + encrypted.size).apply {
                this[0] = iv.size.toByte()
                System.arraycopy(iv, 0, this, 1, iv.size)
                System.arraycopy(encrypted, 0, this, 1 + iv.size, encrypted.size)
            }
        }

        override fun decrypt(ciphertextWithIv: ByteArray): ByteArray {
            if (failDecrypt) throw GeneralSecurityException("Simulated key invalidation")
            val ivLength = ciphertextWithIv[0].toInt() and 0xFF
            val iv = ciphertextWithIv.copyOfRange(1, 1 + ivLength)
            val encrypted = ciphertextWithIv.copyOfRange(1 + ivLength, ciphertextWithIv.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            return cipher.doFinal(encrypted)
        }
    }

    @Test
    fun `write and read round-trip encrypts data on disk`() {
        val dir = tempFolder.newFolder("cache")
        val store = EncryptedSnapshotStore(dir, JvmAesGcmCipher())
        val payload = """{"studentId":"2026001","gpa":3.85}"""

        store.writeSnapshotJson(payload)

        val encFile = File(dir, EncryptedSnapshotStore.DEFAULT_ENCRYPTED_FILENAME)
        assertTrue(encFile.exists())
        assertNotEquals(payload, encFile.readText(Charsets.UTF_8))
        assertEquals(payload, store.readSnapshotJson())
    }

    @Test
    fun `migrates legacy plaintext json to encrypted file and deletes legacy`() {
        val dir = tempFolder.newFolder("migrate")
        val legacyFile = File(dir, EncryptedSnapshotStore.DEFAULT_LEGACY_FILENAME)
        val payload = """{"courses":["CS101","MATH201"]}"""
        legacyFile.writeText(payload, Charsets.UTF_8)

        val store = EncryptedSnapshotStore(dir, JvmAesGcmCipher())
        val read = store.readSnapshotJson()

        assertEquals(payload, read)
        assertFalse(legacyFile.exists())
        assertTrue(File(dir, EncryptedSnapshotStore.DEFAULT_ENCRYPTED_FILENAME).exists())
    }

    @Test
    fun `corrupted encrypted file returns null and cleans up`() {
        val dir = tempFolder.newFolder("corrupt")
        val encFile = File(dir, EncryptedSnapshotStore.DEFAULT_ENCRYPTED_FILENAME)
        encFile.writeBytes(byteArrayOf(12, 1, 2, 3, 4, 5, 6, 7, 8, 9))

        val store = EncryptedSnapshotStore(dir, JvmAesGcmCipher())
        assertNull(store.readSnapshotJson())
        assertFalse(encFile.exists())
    }

    @Test
    fun `key invalidation on decrypt returns null and removes undecryptable file`() {
        val dir = tempFolder.newFolder("keyfail")
        val cipher = JvmAesGcmCipher()
        val store = EncryptedSnapshotStore(dir, cipher)
        store.writeSnapshotJson("""{"secret":"academic_record"}""")

        val failingStore = EncryptedSnapshotStore(dir, JvmAesGcmCipher(failDecrypt = true))
        assertNull(failingStore.readSnapshotJson())
        assertFalse(File(dir, EncryptedSnapshotStore.DEFAULT_ENCRYPTED_FILENAME).exists())
    }

    @Test
    fun `clearing snapshot deletes both encrypted and legacy files`() {
        val dir = tempFolder.newFolder("clear")
        val legacyFile = File(dir, EncryptedSnapshotStore.DEFAULT_LEGACY_FILENAME)
        legacyFile.writeText("{}", Charsets.UTF_8)

        val store = EncryptedSnapshotStore(dir, JvmAesGcmCipher())
        store.writeSnapshotJson("""{"a":1}""")
        store.writeSnapshotJson(null)

        assertFalse(legacyFile.exists())
        assertFalse(File(dir, EncryptedSnapshotStore.DEFAULT_ENCRYPTED_FILENAME).exists())
    }
}
