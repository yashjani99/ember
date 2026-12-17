package ca.yashjani.ember.data.backup

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Backup encryption (plan §10). The backup must be restorable on a new phone, where the Android
 * Keystore is empty, so its key comes from a passphrase the user chooses: PBKDF2-HMAC-SHA256
 * (310,000 iterations) → AES-256-GCM. For automatic weekly backups the derived key is kept on this
 * device, wrapped by a Keystore key. The passphrase itself is never stored.
 *
 * File format: "EMB1" | salt (16) | iv (12) | ciphertext+tag.
 */
object BackupCrypto {
    private val MAGIC = "EMB1".toByteArray()
    const val ITERATIONS = 310_000
    private const val SALT = 16
    private const val IV = 12

    fun newSalt(): ByteArray = ByteArray(SALT).also { SecureRandom().nextBytes(it) }

    fun deriveKey(passphrase: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(passphrase, salt, ITERATIONS, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded.also { spec.clearPassword() }
    }

    fun encrypt(plain: ByteArray, key: ByteArray, salt: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"))
        val body = cipher.doFinal(plain)
        return ByteBuffer
            .allocate(MAGIC.size + SALT + IV + body.size)
            .put(MAGIC)
            .put(salt)
            .put(cipher.iv)
            .put(body)
            .array()
    }

    fun saltOf(blob: ByteArray): ByteArray {
        require(blob.size > MAGIC.size + SALT + IV && blob.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) { "Not an Ember backup" }
        return blob.copyOfRange(MAGIC.size, MAGIC.size + SALT)
    }

    /** Throws [javax.crypto.AEADBadTagException] when the passphrase is wrong or the file was altered. */
    fun decrypt(blob: ByteArray, key: ByteArray): ByteArray {
        saltOf(blob)
        val ivStart = MAGIC.size + SALT
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, blob, ivStart, IV))
        return cipher.doFinal(blob, ivStart + IV, blob.size - ivStart - IV)
    }
}

/** Keeps the derived backup key on-device, wrapped by a non-exportable Keystore key. */
@Singleton
class BackupKeyStore
@Inject
constructor(@param:ApplicationContext private val context: Context) {
    private val file get() = File(context.noBackupFilesDir, "backup.key")

    val hasKey: Boolean get() = file.exists()

    /** Returns (salt, key) or null when no passphrase was set on this device. */
    fun load(): Pair<ByteArray, ByteArray>? {
        if (!file.exists()) return null
        val blob = file.readBytes()
        val salt = blob.copyOfRange(0, 16)
        val iv = blob.copyOfRange(16, 28)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, wrapper(), GCMParameterSpec(128, iv))
        return salt to cipher.doFinal(blob, 28, blob.size - 28)
    }

    fun save(salt: ByteArray, key: ByteArray) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, wrapper())
        file.writeBytes(salt + cipher.iv + cipher.doFinal(key))
    }

    fun clear() {
        file.delete()
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(ALIAS)
    }

    private fun wrapper(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val spec =
            KeyGenParameterSpec
                .Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply { init(spec) }.generateKey()
    }

    private companion object {
        const val ALIAS = "ember_backup_key_wrapper"
    }
}
