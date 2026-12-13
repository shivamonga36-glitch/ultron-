package com.ultron.assistant

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** The Gemini key, encrypted on this phone with an Android Keystore key. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("ultron", Context.MODE_PRIVATE)

    var apiKey: String
        get() = runCatching {
            val stored = Base64.decode(prefs.getString("gemini_key", null)!!, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, stored, 0, 12))
            String(cipher.doFinal(stored, 12, stored.size - 12))
        }.getOrDefault("")
        set(value) {
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.ENCRYPT_MODE, key())
            val stored = cipher.iv + cipher.doFinal(value.toByteArray())
            prefs.edit().putString("gemini_key", Base64.encodeToString(stored, Base64.NO_WRAP)).apply()
        }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as SecretKey?)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val ALIAS = "ultron_token"
        const val TRANSFORM = "AES/GCM/NoPadding"
    }
}
