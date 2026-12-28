package com.openminis.app.provider.gateway

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.JsonParser
import com.openminis.app.data.model.LLMModel
import com.openminis.app.data.model.ProviderCredential
import com.openminis.app.data.model.ProviderInstance
import com.openminis.app.data.model.ProviderType
import com.openminis.app.data.repository.ProviderRepository
import dev.aigw.core.provider.CreditInfo
import dev.aigw.core.provider.Provider
import dev.aigw.core.provider.ProviderAccount
import dev.aigw.core.provider.ProviderActionResult
import dev.aigw.core.provider.ProviderHooks
import dev.aigw.core.provider.ProviderModel
import dev.aigw.core.provider.codebuddy.CodeBuddyProvider
import dev.aigw.core.provider.kiro.KiroProvider
import dev.aigw.core.provider.loomy.LoomyProvider
import dev.aigw.core.provider.raccoon.RaccoonProvider
import dev.aigw.core.provider.today.TodayProvider
import dev.aigw.core.provider.trae.TraeConstants
import dev.aigw.core.provider.trae.TraeProvider
import dev.aigw.core.provider.trae.TraeVersion
import dev.aigw.core.store.KeyValueStore
import java.util.concurrent.ConcurrentHashMap

/**
 * 嵌入式网关供应商宿主：直接复用 Android-AI-gateway 的 6 个供应商引擎
 * （Trae、Loomy、WorkBuddy、小浣熊、Kiro、Today AI），无需启动本地 HTTP 代理端口。
 */
object GatewayCoreHost {

    private class AndroidKvStore(private val prefs: SharedPreferences) : KeyValueStore {
        override fun getString(key: String): String? = prefs.getString(key, null)
        override fun putString(key: String, value: String) {
            prefs.edit().putString(key, value).apply()
        }
        override fun remove(key: String) {
            prefs.edit().remove(key).apply()
        }
    }

    @Volatile
    private var initialized = false
    private lateinit var appContext: Context
    private val providers = ConcurrentHashMap<ProviderType, Provider>()

    fun ensureInitialized(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            appContext = context.applicationContext
            val kv = AndroidKvStore(
                appContext.getSharedPreferences("minis_gateway_kv", Context.MODE_PRIVATE),
            )
            val hooks = ProviderHooks(
                onAccountUpdated = { updated -> persistUpdatedAccount(updated) },
            )
            providers[ProviderType.trae] = TraeProvider(
                store = kv,
                version = { TraeVersion() },
                defaultModel = { TraeConstants.DEFAULT_CONFIG_NAME },
                hooks = hooks,
            )
            providers[ProviderType.loomy] = LoomyProvider(
                defaultModel = { "" },
                hooks = hooks,
            )
            providers[ProviderType.workbuddy] = CodeBuddyProvider(
                hooks = hooks,
            )
            providers[ProviderType.raccoon] = RaccoonProvider(
                hooks = hooks,
            )
            providers[ProviderType.kiro] = KiroProvider(
                hooks = hooks,
            )
            providers[ProviderType.todayAI] = TodayProvider(
                hooks = hooks,
            )
            initialized = true
        }
    }

    fun providerFor(context: Context, type: ProviderType): Provider? {
        ensureInitialized(context)
        return providers[type]
    }

    fun gatewayProviderId(type: ProviderType): String? = when (type) {
        ProviderType.trae -> "trae"
        ProviderType.loomy -> "loomy"
        ProviderType.workbuddy -> "codebuddy"
        ProviderType.raccoon -> "raccoon"
        ProviderType.kiro -> "kiro"
        ProviderType.todayAI -> "today"
        else -> null
    }

    /**
     * 将 OpenMinis 存储的凭证串解析为 [ProviderAccount]。
     * 支持：
     * 1. 标准 `ProviderAccount.toJson()` 序列化串；
     * 2. Kiro 裸 `ksk_...` API Key 或 `kiro-auth-token.json`。
     */
    fun parseAccount(
        context: Context,
        type: ProviderType,
        rawCredential: String,
        fallbackLabel: String = "",
    ): ProviderAccount? {
        val trimmed = rawCredential.trim()
        if (trimmed.isEmpty()) return null

        ProviderAccount.parse(trimmed)?.let { return it }

        val providerId = gatewayProviderId(type) ?: return null
        if (type == ProviderType.kiro) {
            val kiro = providerFor(context, ProviderType.kiro) as? KiroProvider
            if (kiro != null) {
                return if (trimmed.startsWith("{")) {
                    runCatching { kiro.importAuthJson(trimmed) }.getOrNull()
                } else {
                    runCatching { kiro.importApiKey(trimmed) }.getOrNull()
                }
            }
        }

        // 兜底：若直接传入了 secret JSON
        val obj = runCatching { JsonParser.parseString(trimmed).asJsonObject }.getOrNull()
        if (obj != null) {
            val uid = obj.get("uid")?.asString
                ?: obj.get("userId")?.asString
                ?: obj.get("sub")?.asString
                ?: "default"
            return ProviderAccount(
                providerId = providerId,
                uid = uid,
                nickname = fallbackLabel.ifBlank { type.displayName },
                secret = trimmed,
            )
        }
        return null
    }

    fun encodeAccount(account: ProviderAccount): String = account.toJson().toString()

    fun fetchModels(
        context: Context,
        instance: ProviderInstance,
        rawCredential: String?,
    ): List<LLMModel> {
        val provider = providerFor(context, instance.providerType) ?: return emptyList()
        val account = rawCredential?.let {
            parseAccount(context, instance.providerType, it, instance.label)
        }
        val catalog = provider.listModels(account)
        return catalog.models
            .filter { !provider.isInternalModel(it.id) }
            .map { toLLMModel(it, instance.providerType.displayName) }
    }

    fun fetchCredits(
        context: Context,
        instance: ProviderInstance,
        rawCredential: String,
    ): CreditInfo? {
        val provider = providerFor(context, instance.providerType) ?: return null
        val account = parseAccount(context, instance.providerType, rawCredential, instance.label) ?: return null
        return provider.fetchCredits(account)
    }

    fun performAction(
        context: Context,
        instance: ProviderInstance,
        rawCredential: String,
        action: String,
    ): ProviderActionResult? {
        val provider = providerFor(context, instance.providerType) ?: return null
        val account = parseAccount(context, instance.providerType, rawCredential, instance.label) ?: return null
        return provider.performAction(account, action)
    }

    private fun toLLMModel(m: ProviderModel, providerLabel: String): LLMModel {
        val id = m.id
        val lower = id.lowercase()
        val supportsVision = m.supportsVision ||
            lower.contains("vision") ||
            lower.contains("4o") ||
            lower.contains("claude") ||
            lower.contains("gemini") ||
            lower.contains("seed-2")
        val supportsReasoning = m.supportsThinking ||
            lower.contains("reasoner") ||
            lower.contains("r1") ||
            lower.contains("thinking") ||
            lower.contains("o1") ||
            lower.contains("o3") ||
            lower.contains("o4") ||
            lower.contains("claude")
        return LLMModel(
            id = id,
            displayName = m.displayName.ifBlank { id },
            provider = providerLabel,
            contextWindow = if (m.contextWindow > 0) m.contextWindow else 128_000,
            supportsReasoning = supportsReasoning,
            inputModalities = if (supportsVision) listOf("text", "image") else listOf("text"),
        )
    }

    private fun persistUpdatedAccount(updated: ProviderAccount) {
        if (!initialized) return
        runCatching {
            val repo = ProviderRepository.getInstance(appContext)
            val encoded = encodeAccount(updated)
            for (inst in repo.config.value.instances) {
                if (gatewayProviderId(inst.providerType) != updated.providerId) continue
                val existingRaw = repo.loadApiKey(inst.id) ?: continue
                val existingAcc = ProviderAccount.parse(existingRaw)
                if (existingAcc != null && existingAcc.uid == updated.uid) {
                    repo.saveApiKey(inst.id, encoded)
                    break
                }
            }
        }
    }
}
