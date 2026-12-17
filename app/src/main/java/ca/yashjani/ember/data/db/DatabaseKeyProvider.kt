package ca.yashjani.ember.data.db

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Supplies the SQLCipher passphrase (plan §10).
 *
 * A random 256-bit passphrase is generated once, wrapped with an AES-GCM key that never leaves
 * the Android Keystore, and stored in `noBackupFilesDir`. Without the Keystore key the wrapped
 * passphrase (and so the database) is unreadable.
 */
@Singleton
class DatabaseKeyProvider
@Inject
constructor(@param:ApplicationContext private val context: Context) {
    @Synchronized
    fun getOrCreatePassphrase(): ByteArray {
        val file = File(context.noBackupFilesDir, WRAPPED_KEY_FILE)
        val keystoreKey = getOrCreateKeystoreKey()
        return if (file.exists()) {
            unwrap(file.readBytes(), keystoreKey)
        } else {
            val passphrase = ByteArray(PASSPHRASE_BYTES).also { SecureRandom().nextBytes(it) }
            val tmp = File(file.parentFile, "$WRAPPED_KEY_FILE.tmp")
            tmp.writeBytes(wrap(passphrase, keystoreKey))
            check(tmp.renameTo(file)) { "Could not persist database key" }
            passphrase
        }
    }

    private fun wrap(passphrase: ByteArray, key: SecretKey): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        return cipher.iv + cipher.doFinal(passphrase)
    }

    private fun unwrap(blob: ByteArray, key: SecretKey): ByteArray {
        val iv = blob.copyOfRange(0, IV_BYTES)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(blob, IV_BYTES, blob.size - IV_BYTES)
    }

    private fun getOrCreateKeystoreKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val spec =
            KeyGenParameterSpec
                .Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_BITS)
                .build()
        return KeyGenerator
            .getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            .apply { init(spec) }
            .generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "ember_db_key_wrapper"
        const val WRAPPED_KEY_FILE = "ember_db.key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_BITS = 256
        const val PASSPHRASE_BYTES = 32
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
