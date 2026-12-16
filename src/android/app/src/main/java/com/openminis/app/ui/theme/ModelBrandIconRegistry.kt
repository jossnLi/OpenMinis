package com.openminis.app.ui.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openminis.app.data.model.ProviderType
import com.openminis.app.ui.settings.providerBrandMark

/**
 * Kelivo / LobeHub-style official model brand icon registry.
 * Every vector uses authentic official SVG path geometry without artificial
 * background tiles or occluding badges. Single-color official emblems (e.g.
 * OpenAI, Flux, Midjourney) optionally carry generation-specific official tints
 * (e.g. GPT-3.5 green, GPT-4 violet, GPT-4o ink, GPT-5 indigo, o1/o3/o4 amber).
 */
object ModelBrandIconRegistry {

    private data class BrandRule(
        val regex: Regex,
        val icon: ImageVector,
        val allowGenerationTint: Boolean = false,
    )

    private fun boundaryRegex(pattern: String): Regex =
        Regex("(?:^|[^a-z0-9])(?:$pattern)", RegexOption.IGNORE_CASE)

    // Official @lobehub/icons Z.ai / GLM sharp geometric Z emblem (replaces tiny dotted Zhipu mark at small sizes)
    private val brandGlmZai: ImageVector by lazy {
        ImageVector.Builder("BrandGlmZai", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M12.105 2L9.927 4.953H.653L2.83 2h9.276zM23.254 19.048L21.078 22h-9.242l2.174-2.952h9.244zM24 2L9.264 22H0L14.736 2H24z"),
                fill = SolidColor(Color(0xFF2563EB)),
                pathFillType = PathFillType.EvenOdd,
            )
        }.build()
    }

    // Official @lobehub/icons MiniMax gradient wave emblem (sharp at 20-24dp)
    private val brandMiniMaxClear: ImageVector by lazy {
        ImageVector.Builder("BrandMiniMaxClear", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M16.278 2c1.156 0 2.093.927 2.093 2.07v12.501a.74.74 0 00.744.709.74.74 0 00.743-.709V9.099a2.06 2.06 0 012.071-2.049A2.06 2.06 0 0124 9.1v6.561a.649.649 0 01-.652.645.649.649 0 01-.653-.645V9.1a.762.762 0 00-.766-.758.762.762 0 00-.766.758v7.472a2.037 2.037 0 01-2.048 2.026 2.037 2.037 0 01-2.048-2.026v-12.5a.785.785 0 00-.788-.753.785.785 0 00-.789.752l-.001 15.904A2.037 2.037 0 0113.441 22a2.037 2.037 0 01-2.048-2.026V18.04c0-.356.292-.645.652-.645.36 0 .652.289.652.645v1.934c0 .263.142.506.372.638.23.131.514.131.744 0a.734.734 0 00.372-.638V4.07c0-1.143.937-2.07 2.093-2.07zm-5.674 0c1.156 0 2.093.927 2.093 2.07v11.523a.648.648 0 01-.652.645.648.648 0 01-.652-.645V4.07a.785.785 0 00-.789-.78.785.785 0 00-.789.78v14.013a2.06 2.06 0 01-2.07 2.048 2.06 2.06 0 01-2.071-2.048V9.1a.762.762 0 00-.766-.758.762.762 0 00-.766.758v3.8a2.06 2.06 0 01-2.071 2.049A2.06 2.06 0 010 12.9v-1.378c0-.357.292-.646.652-.646.36 0 .653.29.653.646V12.9c0 .418.343.757.766.757s.766-.339.766-.757V9.099a2.06 2.06 0 012.07-2.048 2.06 2.06 0 012.071 2.048v8.984c0 .419.343.758.767.758.423 0 .766-.339.766-.758V4.07c0-1.143.937-2.07 2.093-2.07z"),
                fill = Brush.linearGradient(
                    colors = listOf(Color(0xFFE2167E), Color(0xFFFE603C)),
                    start = Offset(0f, 12f),
                    end = Offset(24f, 12f),
                ),
            )
        }.build()
    }

    // Official @lobehub/icons SVG vectors for models outside AppIcons' built-in 21 brands
    private val brandHunyuan: ImageVector by lazy {
        ImageVector.Builder("BrandHunyuan", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M12 0a12 12 0 1 0 0 24a12 12 0 1 0 0-24z"),
                fill = SolidColor(Color(0xFF0055E9)),
            )
            addPath(
                pathData = addPathNodes("M12 0c.518 0 1.028.033 1.528.096A6.188 6.188 0 0112.12 12.28l-.12.001c-2.99 0-5.242 2.179-5.554 5.11-.223 2.086.353 4.412 2.242 6.146C3.672 22.1 0 17.479 0 12 0 5.373 5.373 0 12 0z"),
                fill = SolidColor(Color(0xFFA8DFF5)),
            )
            addPath(
                pathData = addPathNodes("M5.286 5a2.438 2.438 0 01.682 3.38c-3.962 5.966-3.215 10.743 2.648 15.136C3.636 22.056 0 17.452 0 12c0-1.787.39-3.482 1.09-5.006.253-.435.525-.872.817-1.311A2.438 2.438 0 015.286 5z"),
                fill = SolidColor(Color(0xFF0055E9)),
            )
            addPath(
                pathData = addPathNodes("M12.98.04c.272.021.543.053.81.093.583.106 1.117.254 1.538.44 6.638 2.927 8.07 10.052 1.748 15.642a4.125 4.125 0 01-5.822-.358c-1.51-1.706-1.3-4.184.357-5.822.858-.848 3.108-1.223 4.045-2.441 1.257-1.634 2.122-6.009-2.523-7.506L12.98.039z"),
                fill = SolidColor(Color(0xFF00BCFF)),
            )
            addPath(
                pathData = addPathNodes("M13.528.096A6.187 6.187 0 0112 12.281a5.75 5.75 0 00-1.71.255c.147-.905.595-1.784 1.321-2.501.858-.848 3.108-1.223 4.045-2.441 1.27-1.651 2.14-6.104-2.676-7.554.184.014.367.033.548.056z"),
                fill = SolidColor(Color(0xFFECECEE)),
            )
        }.build()
    }

    private val brandYi: ImageVector by lazy {
        ImageVector.Builder("BrandYi", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M18.62 13.927c.611 0 1.107.505 1.107 1.128v5.817c0 .623-.496 1.128-1.108 1.128a1.118 1.118 0 01-1.108-1.128v-5.817c0-.623.496-1.128 1.108-1.128zM16.59 3.052a1.094 1.094 0 011.562-.129c.466.404.522 1.116.126 1.59l-5.938 7.111v9.147c0 .624-.496 1.129-1.108 1.129a1.118 1.118 0 01-1.108-1.129v-9.477l.003-.088.01-.087c.015-.232.102-.462.261-.654l6.192-7.413zM2.906 2.256a1.094 1.094 0 011.559.157l4.387 5.45a1.142 1.142 0 01-.155 1.587 1.094 1.094 0 01-1.559-.157l-4.387-5.45a1.144 1.144 0 01.06-1.498l.095-.09z"),
                fill = SolidColor(Color(0xFF111827)),
                pathFillType = PathFillType.EvenOdd,
            )
            addPath(
                pathData = addPathNodes("M20.146 9.313a1.354 1.379 0 1 0 0 2.758a1.354 1.379 0 1 0 0-2.758z"),
                fill = SolidColor(Color(0xFF00FF25)),
            )
        }.build()
    }

    private val brandBaichuan: ImageVector by lazy {
        ImageVector.Builder("BrandBaichuan", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M7.333 2h-3.2l-2 4.333V17.8L0 22h5.2l2.028-4.2L7.333 2zm7.334 0h-5.2v20h5.2V2zM16.8 7.733H22V22h-5.2V7.733zM22 2h-5.2v4.133H22V2z"),
                fill = Brush.linearGradient(
                    colors = listOf(Color(0xFFFEC13E), Color(0xFFFF6933)),
                    start = Offset(4f, 2f),
                    end = Offset(22f, 22f),
                ),
            )
        }.build()
    }

    private val brandSpark: ImageVector by lazy {
        ImageVector.Builder("BrandSpark", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M2 13.08C2 9.182 4.772 6.367 9.32 2.122c-.65 7.883 6.41 8.272 5.023 12.214-.99 2.815-4.244 1.949-4.59 1.342 0 0 1.212.347 1.385-.866.174-1.213-2.252-1.862-3.81-4.937-2.6 2.988-.954 9.008 4.2 9.008 4.764 0 6.583-4.937 4.894-8.099 0 0 4.071.693 4.418 3.811.346 3.119-3.638 8.533-9.095 8.403C6.288 22.868 2 18.84 2 13.08z"),
                fill = SolidColor(Color(0xFF3DC8F9)),
            )
            addPath(
                pathData = addPathNodes("M17.852 6.107L11.615 0c-.52 5.933.866 8.374 4.894 9.485 2.729.753 3.307 1.04 4.504 2.772-.338-2.407-.78-3.812-3.161-6.15z"),
                fill = SolidColor(Color(0xFFEA0100)),
            )
            addPath(
                pathData = addPathNodes("M9.033 18.323c.709.354 1.542.56 2.495.56 4.764 0 6.583-4.937 4.894-8.099 0 0 4.071.693 4.418 3.811.156 1.403-.565 3.27-1.902 4.89-3.458 1.57-7.29.84-9.905-1.162z"),
                fill = SolidColor(Color(0xFF1652D8)),
                pathFillType = PathFillType.EvenOdd,
            )
        }.build()
    }

    private val brandFlux: ImageVector by lazy {
        ImageVector.Builder("BrandFlux", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M0 20.683L12.01 2.5 24 20.683h-2.233L12.009 5.878 3.471 18.806h12.122l1.239 1.877H0z"),
                fill = SolidColor(Color(0xFF18181B)),
            )
            addPath(
                pathData = addPathNodes("M8.069 16.724l2.073-3.115 2.074 3.115H8.069zM18.24 20.683l-5.668-8.707h2.177l5.686 8.707h-2.196zM19.74 11.676l2.13-3.19 2.13 3.19h-4.26z"),
                fill = SolidColor(Color(0xFF18181B)),
            )
        }.build()
    }

    private val brandNvidia: ImageVector by lazy {
        ImageVector.Builder("BrandNvidia", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M10.212 8.976V7.62c.127-.01.256-.017.388-.021 3.596-.117 5.957 3.184 5.957 3.184s-2.548 3.647-5.282 3.647a3.227 3.227 0 01-1.063-.175v-4.109c1.4.174 1.681.812 2.523 2.258l1.873-1.627a4.905 4.905 0 00-3.67-1.846 6.594 6.594 0 00-.729.044m0-4.476v2.025c.13-.01.259-.019.388-.024 5.002-.174 8.261 4.226 8.261 4.226s-3.743 4.69-7.643 4.69c-.338 0-.675-.031-1.007-.092v1.25c.278.038.558.057.838.057 3.629 0 6.253-1.91 8.794-4.169.421.347 2.146 1.193 2.501 1.564-2.416 2.083-8.048 3.763-11.24 3.763-.308 0-.603-.02-.894-.048V19.5H24v-15H10.21zm0 9.756v1.068c-3.356-.616-4.287-4.21-4.287-4.21a7.173 7.173 0 014.287-2.138v1.172h-.005a3.182 3.182 0 00-2.502 1.178s.615 2.276 2.507 2.931m-5.961-3.3c1.436-1.935 3.604-3.148 5.961-3.336V6.523C5.81 6.887 2 10.723 2 10.723s2.158 6.427 8.21 7.015v-1.166C5.77 16 4.25 10.958 4.25 10.958h-.002z"),
                fill = SolidColor(Color(0xFF74B71B)),
            )
        }.build()
    }

    private val brandMidjourney: ImageVector by lazy {
        ImageVector.Builder("BrandMidjourney", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M3.653 2.026C6.073 3.06 8.69 4.941 10.8 7.258c2.46 2.7 4.109 5.828 4.637 9.149a.31.31 0 01-.421.335c-2.348-.945-4.54-1.258-6.59-1.02-1.739.2-3.337.792-4.816 1.703-.294.182-.62-.182-.405-.454 1.856-2.355 2.581-4.99 2.343-7.794-.195-2.292-1.031-4.61-2.284-6.709a.31.31 0 01.388-.442zM10.04 4.45c1.778.543 3.892 2.102 5.782 4.243 1.984 2.248 3.552 4.934 4.347 7.582a.31.31 0 01-.401.38l-.022-.01-.386-.154a10.594 10.594 0 00-.291-.112l-.016-.006c-.68-.247-1.199-.291-1.944-.101a.31.31 0 01-.375-.218C15.378 11.123 13.073 7.276 9.775 5c-.291-.201-.072-.653.266-.55zM22.369 17.676c-1.387 1.259-3.17 2.378-5.332 3.417l-.45.197c-.45.15-.95-.08-1.3-.32-.4-.27-.9-.2-1.35.08-.45.28-1 .32-1.5.04-.4-.22-.9-.18-1.35.1-.45.28-1 .32-1.5.04-.4-.22-.9-.18-1.35.1-.45.28-1 .32-1.5.04-.4-.22-.9-.18-1.35.1-.45.28-1 .32-1.5.04l-1-.65.65-1.2 19.65-1.26z"),
                fill = SolidColor(Color(0xFF1E293B)),
                pathFillType = PathFillType.EvenOdd,
            )
        }.build()
    }

    private val brandSiliconFlow: ImageVector by lazy {
        ImageVector.Builder("BrandSiliconFlow", 24.dp, 24.dp, 24f, 24f).apply {
            addPath(
                pathData = addPathNodes("M22.956 6.521H12.522c-.577 0-1.044.468-1.044 1.044v3.13c0 .577-.466 1.044-1.043 1.044H1.044c-.577 0-1.044.467-1.044 1.044v4.174C0 17.533.467 18 1.044 18h10.434c.577 0 1.044-.467 1.044-1.043v-3.13c0-.578.466-1.044 1.043-1.044h9.391c.577 0 1.044-.467 1.044-1.044V7.565c0-.576-.467-1.044-1.044-1.044z"),
                fill = SolidColor(Color(0xFF6E29F6)),
                pathFillType = PathFillType.EvenOdd,
            )
        }.build()
    }

    private val RULES: List<BrandRule> by lazy {
        listOf(
            BrandRule(boundaryRegex("codex|(?:chat)?gpt|dall-?e|whisper|tts-|o[134](?=$|[^a-z0-9])|openai"), AppIcons.BrandOpenAI, allowGenerationTint = true),
            BrandRule(boundaryRegex("gemini|imagen|veo|antigravity"), AppIcons.BrandGemini),
            BrandRule(boundaryRegex("(?:code|recurrent|shield|pali)?gemma"), AppIcons.BrandGemma),
            BrandRule(boundaryRegex("claude"), AppIcons.BrandClaude),
            BrandRule(boundaryRegex("anthropic"), AppIcons.BrandAnthropic),
            BrandRule(boundaryRegex("deepseek|janus"), AppIcons.BrandDeepSeek),
            BrandRule(boundaryRegex("kimi|moonshot|月之暗面|k2|k3(?=$|[^a-z0-9])"), AppIcons.BrandKimi),
            BrandRule(boundaryRegex("(?:code)?qwen|qwq|qvq|wanx"), AppIcons.BrandQwen),
            BrandRule(boundaryRegex("bailian|dashscope"), AppIcons.BrandBailian),
            BrandRule(boundaryRegex("doubao|豆包|seed(?:ance|ream|uplex|asr|tts)?(?=$|[^a-z0-9]|\\d)"), AppIcons.BrandDoubao),
            BrandRule(boundaryRegex("(?:chat)?glm|cogview|zhipu|智谱|z\\.ai"), brandGlmZai),
            BrandRule(boundaryRegex("minimax|hailuo|abab"), brandMiniMaxClear),
            BrandRule(boundaryRegex("grok"), AppIcons.BrandGrok),
            BrandRule(boundaryRegex("xai"), AppIcons.BrandXAI),
            BrandRule(boundaryRegex("mistral|mixtral|magistral|ministral|devstral|codestral|pixtral|voxtral"), AppIcons.BrandMistral),
            BrandRule(boundaryRegex("(?:code|tiny)?llama|meta-"), AppIcons.BrandMeta),
            BrandRule(boundaryRegex("stepfun|step(?=$|[^a-z0-9]|\\d)|阶跃"), AppIcons.BrandStepFun),
            BrandRule(boundaryRegex("cohere|command(?=$|[-_ ])|aya"), AppIcons.BrandCohere),
            BrandRule(boundaryRegex("perplexity|sonar"), AppIcons.BrandPerplexity),
            BrandRule(boundaryRegex("hunyuan|混元"), brandHunyuan),
            BrandRule(boundaryRegex("yi-(?:large|medium|vision|spark|lightning|34b|9b|6b)|01-ai"), brandYi),
            BrandRule(boundaryRegex("baichuan|百川"), brandBaichuan),
            BrandRule(boundaryRegex("spark|星火"), brandSpark),
            BrandRule(boundaryRegex("flux|schnell|kontext"), brandFlux, allowGenerationTint = true),
            BrandRule(boundaryRegex("midjourney"), brandMidjourney, allowGenerationTint = true),
            BrandRule(boundaryRegex("nemotron|nvidia"), brandNvidia),
            BrandRule(boundaryRegex("siliconflow|kolors"), brandSiliconFlow),
            BrandRule(boundaryRegex("ollama"), AppIcons.BrandOllama),
            BrandRule(boundaryRegex("copilot"), AppIcons.BrandCopilot),
            BrandRule(boundaryRegex("openrouter"), AppIcons.BrandOpenRouter),
        )
    }

    fun resolveBrandIcon(
        modelNameOrId: String,
        fallbackProviderType: ProviderType? = null,
    ): ImageVector {
        val raw = modelNameOrId.trim()
        if (raw.isNotEmpty()) {
            val tail = raw.substringAfterLast('/')
            val candidates = if (tail == raw) listOf(raw) else listOf(tail, raw)
            for (candidate in candidates) {
                RULES.firstOrNull { it.regex.containsMatchIn(candidate) }?.let { return it.icon }
            }
        }
        return fallbackProviderType?.let { providerBrandMark(it).first } ?: AppIcons.Cloud
    }

    internal data class ResolvedIcon(
        val icon: ImageVector,
        val tint: Color,
    )

    internal fun resolveIconWithTint(
        modelIdOrName: String,
        fallbackProviderType: ProviderType? = null,
    ): ResolvedIcon {
        val raw = modelIdOrName.trim()
        val tail = raw.substringAfterLast('/')
        val lower = tail.lowercase()
        val candidates = if (tail == raw) listOf(raw) else listOf(tail, raw)

        var matched: BrandRule? = null
        for (c in candidates) {
            matched = RULES.firstOrNull { it.regex.containsMatchIn(c) }
            if (matched != null) break
        }

        if (matched == null) {
            val fallback = fallbackProviderType?.let { providerBrandMark(it) }
            return ResolvedIcon(
                icon = fallback?.first ?: AppIcons.Cloud,
                tint = fallback?.second ?: Color.Unspecified,
            )
        }

        // Preserve authentic monochrome / generation-specific colors for OpenAI & Flux
        val tint = if (matched.allowGenerationTint && matched.icon === AppIcons.BrandOpenAI) {
            when {
                lower.contains("gpt-3.5") -> Color(0xFF10A37F)
                lower.contains("gpt-5") -> Color(0xFF4F46E5)
                Regex("""\bo[134](?=$|[^a-z0-9])""").containsMatchIn(lower) -> Color(0xFFD97706)
                lower.contains("gpt-4o") -> Color(0xFF0D9488)
                lower.contains("gpt-4") -> Color(0xFF8B5CF6)
                lower.contains("dall") || lower.contains("image") -> Color(0xFFEC4899)
                else -> Color.Unspecified
            }
        } else {
            Color.Unspecified
        }

        return ResolvedIcon(icon = matched.icon, tint = tint)
    }
}

/**
 * Pure, unoccluded official Kelivo/LobeHub-style brand vector for any model ID.
 */
@Composable
fun ModelVariantIcon(
    modelIdOrName: String,
    fallbackProviderType: ProviderType? = null,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier,
    customIconToken: String? = null,
) {
    val context = LocalContext.current
    val customBitmap = remember(customIconToken) {
        com.openminis.app.data.provider.ProviderIconStore.bitmap(context, customIconToken)
    }
    if (customBitmap != null) {
        Image(
            bitmap = customBitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(size * 0.24f)),
        )
        return
    }
    val resolved = remember(modelIdOrName, fallbackProviderType) {
        ModelBrandIconRegistry.resolveIconWithTint(modelIdOrName, fallbackProviderType)
    }
    Icon(
        imageVector = resolved.icon,
        contentDescription = null,
        tint = if (resolved.icon === AppIcons.Cloud && resolved.tint == Color.Unspecified) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            resolved.tint
        },
        modifier = modifier.size(size),
    )
}
