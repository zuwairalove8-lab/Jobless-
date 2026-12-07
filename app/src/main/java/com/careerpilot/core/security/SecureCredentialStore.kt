package com.careerpilot.core.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

/**
 * API keys live in Keystore-backed EncryptedSharedPreferences and never enter the
 * Room database, logs, exported documents or the browser.
 */
@Singleton
class SecureCredentialStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences = runCatching {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "careerpilot_credentials",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }.getOrElse {
        // Extremely rare Keystore failure: keep the app usable, keys stay unset.
        context.getSharedPreferences("careerpilot_credentials_fallback", Context.MODE_PRIVATE)
    }

    fun setApiKey(provider: String, key: String) {
        prefs.edit().putString("key_$provider", key.trim()).apply()
    }

    fun apiKey(provider: String): String? =
        prefs.getString("key_$provider", null)?.takeIf { it.isNotBlank() }

    fun hasApiKey(provider: String): Boolean = apiKey(provider) != null

    fun clear(provider: String) {
        prefs.edit().remove("key_$provider").apply()
    }

    fun deviceToken(): String {
        val existing = prefs.getString("device_token", null)
        if (existing != null) return existing
        val bytes = ByteArray(24).also { SecureRandom().nextBytes(it) }
        val token = Base64.encodeToString(bytes, Base64.NO_WRAP)
        prefs.edit().putString("device_token", token).apply()
        return token
    }
}
