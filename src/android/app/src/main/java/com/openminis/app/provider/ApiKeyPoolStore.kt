package com.openminis.app.provider

import android.content.Context
import android.content.SharedPreferences
import com.openminis.app.data.model.LLMError
import com.openminis.app.util.EncryptedPrefsFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class ApiKeyPoolEntry(
    val key: String,
    val label: String = "",
    val enabled: Boolean = true,
    val failCount: Int = 0,
    val cooldownUntilMs: Long = 0L,
    val lastError: String? = null,
    val lastUsedAtMs: Long = 0L,
    val lastLatencyMs: Long? = null,
    val lastVerifiedAtMs: Long = 0L,
) {
    fun isInCooldown(nowMs: Long = System.currentTimeMillis()): Boolean =
        cooldownUntilMs > nowMs
}

/**
 * Multi-key pool registry and health/cooldown tracker backed by the encrypted
 * `"provider_secrets"` preferences store.
 *
 * Keys are saved per instance under `"apikey_pool_<instanceId>"` and kept
 * compatible with the single legacy `"apikey_<instanceId>"` slot so existing
 * routing, quota, and credential checks remain consistent.
 */
object ApiKeyPoolStore {
    private const val PREF_SECRETS = "provider_secrets"
    private const val KEY_PRIMARY_PREFIX = "apikey_"
    private const val KEY_POOL_PREFIX = "apikey_pool_"

    private const val AUTH_COOLDOWN_MS = 10 * 60_000L
    private const val DEFAULT_RATE_LIMIT_COOLDOWN_MS = 60_000L
    private const val MIN_RATE_LIMIT_COOLDOWN_MS = 10_000L
    private const val MAX_RATE_LIMIT_COOLDOWN_MS = 5 * 60_000L

    private val lock = Any()
    @Volatile
    private var prefsProvider: (() -> SharedPreferences)? = null
    @Volatile
    private var fallbackPrefs: SharedPreferences? = null

    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    fun bindPrefsProvider(provider: () -> SharedPreferences) {
        prefsProvider = provider
    }

    private fun resolvePrefs(context: Context? = null): SharedPreferences? {
        prefsProvider?.let { return runCatching { it.invoke() }.getOrNull() }
        fallbackPrefs?.let { return it }
        if (context != null) {
            return runCatching {
                EncryptedPrefsFactory.safeCreate(context.applicationContext, PREF_SECRETS).also {
                    fallbackPrefs = it
                }
            }.getOrNull()
        }
        return null
    }

    fun getPool(instanceId: String, context: Context? = null): List<ApiKeyPoolEntry> {
        val prefs = resolvePrefs(context) ?: return emptyList()
        synchronized(lock) {
            val entries = readPoolLocked(prefs, instanceId)
            val legacyPrimary = prefs.getString("$KEY_PRIMARY_PREFIX$instanceId", null)?.trim().orEmpty()
            if (entries.isNotEmpty()) {
                return if (legacyPrimary.isNotEmpty() && entries.none { it.key == legacyPrimary }) {
                    listOf(ApiKeyPoolEntry(key = legacyPrimary)) + entries
                } else {
                    entries
                }
            }
            return if (legacyPrimary.isNotEmpty()) {
                listOf(ApiKeyPoolEntry(key = legacyPrimary))
            } else {
                emptyList()
            }
        }
    }

    fun savePool(
        instanceId: String,
        entries: List<ApiKeyPoolEntry>,
        context: Context? = null,
    ) {
        val prefs = resolvePrefs(context) ?: return
        val normalized = deduplicateEntries(entries)
        synchronized(lock) {
            writePoolLocked(prefs, instanceId, normalized)
            val primary = normalized.firstOrNull { it.enabled }?.key ?: normalized.firstOrNull()?.key
            prefs.edit().apply {
                if (primary.isNullOrBlank()) remove("$KEY_PRIMARY_PREFIX$instanceId")
                else putString("$KEY_PRIMARY_PREFIX$instanceId", primary)
            }.apply()
        }
        bumpRevision()
    }

    /** Called when the single primary API key slot is updated via legacy APIs. */
    fun syncPrimaryKeySaved(instanceId: String, key: String, context: Context? = null) {
        val prefs = resolvePrefs(context) ?: return
        val clean = key.trim()
        synchronized(lock) {
            val current = readPoolLocked(prefs, instanceId).toMutableList()
            if (clean.isEmpty()) {
                prefs.edit().remove("$KEY_POOL_PREFIX$instanceId").apply()
            } else if (current.isEmpty()) {
                writePoolLocked(prefs, instanceId, listOf(ApiKeyPoolEntry(key = clean)))
            } else {
                val existingIdx = current.indexOfFirst { it.key == clean }
                if (existingIdx >= 0) {
                    val moved = current.removeAt(existingIdx).copy(
                        enabled = true,
                        failCount = 0,
                        cooldownUntilMs = 0L,
                        lastError = null,
                    )
                    current.add(0, moved)
                } else {
                    // Replace slot 0 when editing primary key while preserving backup keys.
                    val preserved = if (current.size > 1) current.drop(1) else emptyList()
                    current.clear()
                    current.add(ApiKeyPoolEntry(key = clean))
                    current.addAll(preserved)
                }
                writePoolLocked(prefs, instanceId, deduplicateEntries(current))
            }
        }
        bumpRevision()
    }

    fun clearPool(instanceId: String, context: Context? = null) {
        val prefs = resolvePrefs(context) ?: return
        synchronized(lock) {
            prefs.edit().remove("$KEY_POOL_PREFIX$instanceId").apply()
        }
        bumpRevision()
    }

    fun resetCooldowns(instanceId: String, context: Context? = null) {
        val prefs = resolvePrefs(context) ?: return
        synchronized(lock) {
            val current = readPoolLocked(prefs, instanceId)
            if (current.isEmpty()) return
            val reset = current.map { it.copy(failCount = 0, cooldownUntilMs = 0L, lastError = null) }
            writePoolLocked(prefs, instanceId, reset)
        }
        bumpRevision()
    }

    /**
     * Return candidate keys ordered by health: active non-cooldown keys first
     * (fewer failures first), followed by cooldown keys ordered by earliest recovery.
     */
    fun getOrderedCandidates(
        instanceId: String,
        fallbackPrimaryKey: String?,
        context: Context? = null,
    ): List<String> {
        val now = System.currentTimeMillis()
        val pool = getPool(instanceId, context)
        val combined = LinkedHashMap<String, ApiKeyPoolEntry>()
        val cleanFallback = fallbackPrimaryKey?.trim().orEmpty()
        for (entry in pool) {
            combined[entry.key] = entry
        }
        if (cleanFallback.isNotEmpty() && !combined.containsKey(cleanFallback)) {
            combined[cleanFallback] = ApiKeyPoolEntry(key = cleanFallback)
        }

        val enabled = combined.values.filter { it.enabled }
        if (enabled.isEmpty()) {
            return if (cleanFallback.isNotEmpty()) listOf(cleanFallback) else emptyList()
        }
        val healthy = enabled.filter { !it.isInCooldown(now) }
            .sortedBy { it.failCount }
        val cooling = enabled.filter { it.isInCooldown(now) }
            .sortedWith(compareBy<ApiKeyPoolEntry> { it.cooldownUntilMs }.thenBy { it.failCount })
        return (healthy + cooling).map { it.key }
    }

    fun isRotatableKeyError(error: Throwable): Boolean {
        if (error is LLMError.InvalidApiKey || error is LLMError.RateLimited) return true
        if (error is LLMError.ProviderError) {
            if (error.httpStatus in setOf(401, 402, 403, 429)) return true
            return containsKeyOrQuotaHint(error.detail)
        }
        return containsKeyOrQuotaHint(error.message.orEmpty())
    }

    fun reportSuccess(
        instanceId: String,
        key: String,
        context: Context? = null,
        latencyMs: Long? = null,
    ) {
        val prefs = resolvePrefs(context) ?: return
        val clean = key.trim()
        if (clean.isEmpty()) return
        val now = System.currentTimeMillis()
        var changed = false
        synchronized(lock) {
            val current = readPoolLocked(prefs, instanceId)
            if (current.isEmpty()) return
            val updated = current.map { entry ->
                if (entry.key == clean) {
                    if (entry.failCount != 0 || entry.cooldownUntilMs != 0L ||
                        entry.lastError != null || latencyMs != null
                    ) {
                        changed = true
                    }
                    entry.copy(
                        failCount = 0,
                        cooldownUntilMs = 0L,
                        lastError = null,
                        lastUsedAtMs = now,
                        lastLatencyMs = latencyMs ?: entry.lastLatencyMs,
                        lastVerifiedAtMs = if (latencyMs != null) now else entry.lastVerifiedAtMs,
                    )
                } else {
                    entry
                }
            }
            if (changed) {
                writePoolLocked(prefs, instanceId, updated)
            }
        }
        if (changed) bumpRevision()
    }

    fun recordProbeSuccess(
        instanceId: String,
        key: String,
        latencyMs: Long,
        context: Context? = null,
    ) {
        val prefs = resolvePrefs(context) ?: return
        val clean = key.trim()
        if (clean.isEmpty()) return
        val now = System.currentTimeMillis()
        synchronized(lock) {
            val current = readPoolLocked(prefs, instanceId).ifEmpty {
                listOf(ApiKeyPoolEntry(key = clean))
            }
            val found = current.any { it.key == clean }
            val updated = if (found) {
                current.map { entry ->
                    if (entry.key == clean) {
                        entry.copy(
                            failCount = 0,
                            cooldownUntilMs = 0L,
                            lastError = null,
                            lastUsedAtMs = now,
                            lastLatencyMs = latencyMs,
                            lastVerifiedAtMs = now,
                        )
                    } else {
                        entry
                    }
                }
            } else {
                current + ApiKeyPoolEntry(
                    key = clean,
                    lastUsedAtMs = now,
                    lastLatencyMs = latencyMs,
                    lastVerifiedAtMs = now,
                )
            }
            writePoolLocked(prefs, instanceId, updated)
        }
        bumpRevision()
    }

    fun reportFailure(
        instanceId: String,
        key: String,
        error: Throwable,
        context: Context? = null,
    ) {
        val prefs = resolvePrefs(context) ?: return
        val clean = key.trim()
        if (clean.isEmpty() || !isRotatableKeyError(error)) return
        val now = System.currentTimeMillis()
        val cooldownMs = computeCooldownMs(error)
        val summary = summarizeError(error)
        synchronized(lock) {
            val current = readPoolLocked(prefs, instanceId).ifEmpty {
                listOf(ApiKeyPoolEntry(key = clean))
            }
            val found = current.any { it.key == clean }
            val updated = if (found) {
                current.map { entry ->
                    if (entry.key == clean) {
                        entry.copy(
                            failCount = entry.failCount + 1,
                            cooldownUntilMs = now + cooldownMs,
                            lastError = summary,
                            lastUsedAtMs = now,
                        )
                    } else {
                        entry
                    }
                }
            } else {
                current + ApiKeyPoolEntry(
                    key = clean,
                    failCount = 1,
                    cooldownUntilMs = now + cooldownMs,
                    lastError = summary,
                    lastUsedAtMs = now,
                )
            }
            writePoolLocked(prefs, instanceId, updated)
        }
        bumpRevision()
    }

    private fun computeCooldownMs(error: Throwable): Long = when (error) {
        is LLMError.RateLimited -> {
            val sec = error.retryAfterSec
            if (sec != null && sec > 0) {
                (sec * 1000L).coerceIn(MIN_RATE_LIMIT_COOLDOWN_MS, MAX_RATE_LIMIT_COOLDOWN_MS)
            } else {
                DEFAULT_RATE_LIMIT_COOLDOWN_MS
            }
        }
        is LLMError.InvalidApiKey -> AUTH_COOLDOWN_MS
        is LLMError.ProviderError -> {
            if (error.httpStatus == 429) DEFAULT_RATE_LIMIT_COOLDOWN_MS else AUTH_COOLDOWN_MS
        }
        else -> DEFAULT_RATE_LIMIT_COOLDOWN_MS
    }

    private fun summarizeError(error: Throwable): String {
        val raw = when (error) {
            is LLMError.InvalidApiKey -> error.detail.ifBlank { "密钥无效或已失效" }
            is LLMError.RateLimited -> error.detail?.takeIf { it.isNotBlank() } ?: "触发速率限制 (429)"
            is LLMError.ProviderError -> {
                val code = error.httpStatus?.let { "HTTP $it " }.orEmpty()
                "$code${error.detail}"
            }
            else -> error.message ?: error.javaClass.simpleName
        }
        return raw.replace(Regex("\\s+"), " ").trim().take(90)
    }

    private fun containsKeyOrQuotaHint(text: String): Boolean {
        if (text.isBlank()) return false
        val lower = text.lowercase(Locale.ROOT)
        return lower.contains("invalid_api_key") ||
            lower.contains("invalid api key") ||
            lower.contains("incorrect api key") ||
            lower.contains("insufficient_quota") ||
            lower.contains("exceeded your current quota") ||
            lower.contains("rate_limit") ||
            lower.contains("rate limit") ||
            lower.contains("too many requests") ||
            lower.contains("billing") ||
            lower.contains("access_rejected")
    }

    private fun deduplicateEntries(entries: List<ApiKeyPoolEntry>): List<ApiKeyPoolEntry> {
        val seen = LinkedHashMap<String, ApiKeyPoolEntry>()
        for (entry in entries) {
            val clean = entry.key.trim()
            if (clean.isEmpty()) continue
            if (!seen.containsKey(clean)) {
                seen[clean] = entry.copy(key = clean, label = entry.label.trim())
            }
        }
        return seen.values.toList()
    }

    private fun readPoolLocked(prefs: SharedPreferences, instanceId: String): List<ApiKeyPoolEntry> {
        val raw = prefs.getString("$KEY_POOL_PREFIX$instanceId", null) ?: return emptyList()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val key = obj.optString("key", "").trim()
                    if (key.isEmpty()) continue
                    add(
                        ApiKeyPoolEntry(
                            key = key,
                            label = obj.optString("label", ""),
                            enabled = obj.optBoolean("enabled", true),
                            failCount = obj.optInt("failCount", 0),
                            cooldownUntilMs = obj.optLong("cooldownUntilMs", 0L),
                            lastError = obj.optString("lastError", "").ifBlank { null },
                            lastUsedAtMs = obj.optLong("lastUsedAtMs", 0L),
                            lastLatencyMs = if (obj.has("lastLatencyMs")) obj.optLong("lastLatencyMs") else null,
                            lastVerifiedAtMs = obj.optLong("lastVerifiedAtMs", 0L),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writePoolLocked(
        prefs: SharedPreferences,
        instanceId: String,
        entries: List<ApiKeyPoolEntry>,
    ) {
        if (entries.isEmpty()) {
            prefs.edit().remove("$KEY_POOL_PREFIX$instanceId").apply()
            return
        }
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("key", e.key)
                    if (e.label.isNotEmpty()) put("label", e.label)
                    put("enabled", e.enabled)
                    put("failCount", e.failCount)
                    put("cooldownUntilMs", e.cooldownUntilMs)
                    if (!e.lastError.isNullOrEmpty()) put("lastError", e.lastError)
                    put("lastUsedAtMs", e.lastUsedAtMs)
                    e.lastLatencyMs?.let { put("lastLatencyMs", it) }
                    if (e.lastVerifiedAtMs > 0L) put("lastVerifiedAtMs", e.lastVerifiedAtMs)
                },
            )
        }
        prefs.edit().putString("$KEY_POOL_PREFIX$instanceId", arr.toString()).apply()
    }

    private fun bumpRevision() {
        _revision.value = _revision.value + 1L
    }
}
