package com.example.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class KeystoreCipherManager {

  fun generateAndWrapPassphrase(): WrappedPassphrase {
    val rawKey = ByteArray(32).apply { SecureRandom().nextBytes(this) }
    val hexPassphrase = rawKey.joinToString("") { "%02x".format(it) }.toByteArray(Charsets.UTF_8)
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
    val encrypted = cipher.doFinal(hexPassphrase)
    return WrappedPassphrase(
      ciphertextBase64 = Base64.encodeToString(encrypted, Base64.NO_WRAP),
      ivBase64 = Base64.encodeToString(cipher.iv, Base64.NO_WRAP),
      rawPassphrase = hexPassphrase,
    )
  }

  fun unwrapPassphrase(ciphertextBase64: String, ivBase64: String): ByteArray {
    val encrypted = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
    val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
    return cipher.doFinal(encrypted)
  }

  private fun getOrCreateSecretKey(): SecretKey {
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    if (existing != null) return existing

    val keyGenerator =
      KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec =
      KeyGenParameterSpec.Builder(
          KEY_ALIAS,
          KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .build()
    keyGenerator.init(spec)
    return keyGenerator.generateKey()
  }

  data class WrappedPassphrase(
    val ciphertextBase64: String,
    val ivBase64: String,
    val rawPassphrase: ByteArray,
  )

  private companion object {
    const val ANDROID_KEYSTORE = "AndroidKeyStore"
    const val KEY_ALIAS = "leak_sqlcipher_master_key_v1"
    const val TRANSFORMATION = "AES/GCM/NoPadding"
  }
}
