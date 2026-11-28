package com.rakibul.hisabflow.data.ai

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Storage for the AI Assistant (Agent D, HisabFlow v1.2).
 *
 * SECURITY RULES (do not weaken):
 * - The API key lives ONLY in EncryptedSharedPreferences (AES-256-GCM,
 *   keyset in the Android Keystore). It is NEVER logged, NEVER put in a
 *   backup/export, NEVER committed, and NEVER returned by any debug dump.
 * - Provider / model / base URL are NOT secret: plain SharedPreferences.
 * - The cached OpenRouter model list is plain SharedPreferences and holds
 *   no key material.
 * - The encrypted prefs file ("hisabflow_ai_secure") is excluded from
 *   Android Auto Backup via res/xml/ai_backup_rules.xml.
 */
class AiSecureStore(context: Context) {

    private val appContext = context.applicationContext

    private val plainPrefs: SharedPreferences =
        appContext.getSharedPreferences("hisabflow_ai_prefs", Context.MODE_PRIVATE)
    private val cachePrefs: SharedPreferences =
        appContext.getSharedPreferences("hisabflow_ai_cache", Context.MODE_PRIVATE)

    /** Lazily built; EncryptedSharedPreferences can throw on a broken keyset. */
    private fun encryptedPrefs(): SharedPreferences {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            appContext,
            "hisabflow_ai_secure",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    suspend fun loadConfig(): AiConfig = withContext(Dispatchers.IO) {
        val hasKey = try {
            encryptedPrefs().contains(KEY_API_KEY) &&
                !encryptedPrefs().getString(KEY_API_KEY, null).isNullOrBlank()
        } catch (e: Exception) {
            false // Broken keystore: treat as "no key", never crash the app.
        }
        AiConfig(
            provider = AiProvider.fromId(plainPrefs.getString(KEY_PROVIDER, null)),
            model = plainPrefs.getString(KEY_MODEL, "") ?: "",
            baseUrl = plainPrefs.getString(KEY_BASE_URL, "") ?: "",
            hasKey = hasKey
        )
    }

    suspend fun saveConfig(provider: AiProvider, model: String, baseUrl: String) =
        withContext(Dispatchers.IO) {
            plainPrefs.edit()
                .putString(KEY_PROVIDER, provider.id)
                .putString(KEY_MODEL, model.trim())
                .putString(KEY_BASE_URL, baseUrl.trim().trimEnd('/'))
                .apply()
        }

    /** Returns the saved key, or null. Callers must never log or persist it. */
    suspend fun loadApiKey(): String? = withContext(Dispatchers.IO) {
        try {
            encryptedPrefs().getString(KEY_API_KEY, null)?.takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun saveApiKey(key: String) = withContext(Dispatchers.IO) {
        encryptedPrefs().edit().putString(KEY_API_KEY, key.trim()).apply()
    }

    suspend fun clearApiKey() = withContext(Dispatchers.IO) {
        try {
            encryptedPrefs().edit().remove(KEY_API_KEY).apply()
        } catch (e: Exception) {
            // Best effort; a broken keyset means there is no usable key anyway.
        }
    }

    suspend fun saveCachedModels(models: List<OpenRouterModel>) = withContext(Dispatchers.IO) {
        // Minimal hand-built JSON: id + name only (pricing is re-derived:
        // cached entries are free models, so the flag survives a reload).
        val json = buildString {
            append('[')
            models.forEachIndexed { idx, m ->
                if (idx > 0) append(',')
                append("{\"id\":${jsonStr(m.id)},\"name\":${jsonStr(m.name)}}")
            }
            append(']')
        }
        cachePrefs.edit()
            .putString(KEY_CACHED_MODELS, json)
            .putLong(KEY_CACHED_AT, System.currentTimeMillis())
            .apply()
    }

    suspend fun loadCachedModels(): List<OpenRouterModel> = withContext(Dispatchers.IO) {
        val json = cachePrefs.getString(KEY_CACHED_MODELS, null) ?: return@withContext emptyList()
        try {
            val root = MiniJson.parse(json) as? MiniJson.Value.Arr ?: return@withContext emptyList()
            root.items.mapNotNull { item ->
                val obj = item as? MiniJson.Value.Obj ?: return@mapNotNull null
                val id = obj.str("id") ?: return@mapNotNull null
                OpenRouterModel(id, obj.str("name") ?: id, "0", "0")
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun cachedModelsAt(): Long = withContext(Dispatchers.IO) {
        cachePrefs.getLong(KEY_CACHED_AT, 0L)
    }

    private fun jsonStr(raw: String): String {
        val sb = StringBuilder("\"")
        for (c in raw) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> sb.append(c)
            }
        }
        return sb.append('"').toString()
    }

    companion object {
        const val KEY_API_KEY = "ai_api_key"
        const val KEY_PROVIDER = "ai_provider"
        const val KEY_MODEL = "ai_model"
        const val KEY_BASE_URL = "ai_base_url"
        const val KEY_CACHED_MODELS = "openrouter_free_models"
        const val KEY_CACHED_AT = "openrouter_free_models_at"
    }
}
