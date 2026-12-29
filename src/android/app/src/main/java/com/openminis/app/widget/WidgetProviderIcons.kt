package com.openminis.app.widget

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Hub
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.openminis.app.data.model.ProviderType
import com.openminis.app.quota.QuotaVendor
import com.openminis.app.ui.settings.defaultOfficialBuiltinToken
import com.openminis.app.ui.settings.providerIcon

/**
 * [FEAT-WIDGET-USAGE-POLISH-ANDROID] Provider icons for home-screen widgets
 * and the widget configuration screen: prefers official built-in brand assets
 * and official vectors instead of generic monochrome placeholders.
 */
object WidgetProviderIcons {

    data class Style(val icon: ImageVector, val color: Color)

    val DEFAULT = Style(Icons.Default.Cloud, Color(0xFF9E9E9E))

    private val compatible: ImageVector = Icons.Default.Hub

    private fun ofType(type: ProviderType): Style = providerIcon(type).let { Style(it.first, it.second) }

    /**
     * Resolves an official `builtin:<asset>` token from [assets/magpie_icons/]
     * so widgets display the exact official brand artwork used inside the app.
     */
    fun officialBuiltinToken(vendor: QuotaVendor?, type: ProviderType?): String? {
        when (vendor) {
            QuotaVendor.openAIPlatform, QuotaVendor.codexSubscription -> return "builtin:openai"
            QuotaVendor.anthropicPlatform, QuotaVendor.claudeSubscription -> return "builtin:claude"
            QuotaVendor.geminiAPIKey, QuotaVendor.geminiCodeAssist -> return "builtin:gemini"
            QuotaVendor.openRouter -> return "builtin:openrouter"
            QuotaVendor.xAI -> return "builtin:xai"
            QuotaVendor.kimiCode -> return "builtin:kimi"
            QuotaVendor.githubCopilot -> return "builtin:githubcopilot"
            QuotaVendor.antigravity -> return "builtin:antigravity"
            QuotaVendor.deepSeek -> return "builtin:deepseek"
            QuotaVendor.moonshot -> return "builtin:moonshot"
            QuotaVendor.siliconFlow -> return "builtin:siliconcloud"
            QuotaVendor.xiaomiMiMo -> return "builtin:xiaomimimo"
            QuotaVendor.miniMax -> return "builtin:minimax"
            QuotaVendor.openCode -> return "builtin:newapi"
            QuotaVendor.zhipu -> return "builtin:zhipu"
            QuotaVendor.stepFun -> return "builtin:stepfun"
            QuotaVendor.modelScope -> return "builtin:modelscope"
            QuotaVendor.ollamaCloud -> return "builtin:ollama"
            QuotaVendor.aiHubMix -> return "builtin:aihubmix"
            QuotaVendor.customRelay, QuotaVendor.unknown, null -> Unit
        }
        return when (type) {
            ProviderType.openAI, ProviderType.openAIResponses -> "builtin:openai"
            ProviderType.anthropic -> "builtin:claude"
            ProviderType.gemini -> "builtin:gemini"
            ProviderType.openRouter -> "builtin:openrouter"
            ProviderType.xAI -> "builtin:xai"
            ProviderType.kimiCode -> "builtin:kimi"
            ProviderType.githubCopilot -> "builtin:githubcopilot"
            ProviderType.antigravity -> "builtin:antigravity"
            else -> type?.let { defaultOfficialBuiltinToken(it) }
        }
    }

    fun style(vendor: QuotaVendor): Style = when (vendor) {
        QuotaVendor.openAIPlatform, QuotaVendor.codexSubscription -> ofType(ProviderType.openAI)
        QuotaVendor.anthropicPlatform, QuotaVendor.claudeSubscription -> ofType(ProviderType.anthropic)
        QuotaVendor.geminiAPIKey, QuotaVendor.geminiCodeAssist -> ofType(ProviderType.gemini)
        QuotaVendor.openRouter -> ofType(ProviderType.openRouter)
        QuotaVendor.xAI -> ofType(ProviderType.xAI)
        QuotaVendor.kimiCode -> ofType(ProviderType.kimiCode)
        QuotaVendor.githubCopilot -> ofType(ProviderType.githubCopilot)
        QuotaVendor.antigravity -> Style(Icons.Default.Cloud, Color(0xFF42A5F5))
        QuotaVendor.deepSeek -> Style(compatible, Color(0xFF4D6BFE))
        QuotaVendor.moonshot -> Style(compatible, Color(0xFF5C6BC0))
        QuotaVendor.siliconFlow -> Style(compatible, Color(0xFF7C4DFF))
        QuotaVendor.xiaomiMiMo -> Style(compatible, Color(0xFFFF6900))
        QuotaVendor.miniMax -> Style(compatible, Color(0xFFE0457B))
        QuotaVendor.openCode -> Style(compatible, Color(0xFF546E7A))
        QuotaVendor.zhipu -> Style(compatible, Color(0xFF3859FF))
        QuotaVendor.stepFun -> Style(compatible, Color(0xFF00897B))
        QuotaVendor.modelScope -> Style(compatible, Color(0xFF624AFF))
        QuotaVendor.ollamaCloud -> Style(compatible, Color(0xFF455A64))
        QuotaVendor.aiHubMix -> Style(compatible, Color(0xFF8E24AA))
        QuotaVendor.customRelay -> Style(compatible, Color(0xFF009688))
        QuotaVendor.unknown -> DEFAULT
    }

    fun style(vendor: QuotaVendor?, type: ProviderType?): Style = when {
        vendor != null && vendor != QuotaVendor.unknown -> style(vendor)
        type != null -> ofType(type)
        else -> DEFAULT
    }
}
