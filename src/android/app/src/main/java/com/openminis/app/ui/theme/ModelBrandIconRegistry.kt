package com.openminis.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.data.model.ProviderType
import com.openminis.app.ui.settings.providerBrandMark
import kotlin.math.absoluteValue

/**
 * Kelivo / LobeHub-inspired model family + model-variant icon registry.
 * Maps model IDs (stripping optional provider namespaces) to distinct brand vectors
 * and deterministic per-model accent palettes + micro variant badges so that
 * every model variant is visually distinguishable.
 */
object ModelBrandIconRegistry {

    private data class BrandRule(
        val regex: Regex,
        val icon: ImageVector,
        val baseAccent: Color,
    )

    private fun boundaryRegex(pattern: String): Regex =
        Regex("(?:^|[^a-z0-9])(?:$pattern)", RegexOption.IGNORE_CASE)

    // Extra vector marks for families beyond AppIcons' initial 21 brands
    private val brandHunyuan: ImageVector by lazy {
        vector24("BrandHunyuan", Color(0xFF0052D9)) {
            path(fill = SolidColor(Color(0xFF0052D9))) {
                moveTo(12f, 2f)
                curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
                curveTo(2f, 17.52f, 6.48f, 22f, 12f, 22f)
                curveTo(17.52f, 22f, 22f, 17.52f, 22f, 12f)
                curveTo(22f, 6.48f, 17.52f, 2f, 12f, 2f)
                close()
                moveTo(12f, 5.2f)
                curveTo(14.5f, 5.2f, 16.5f, 7.2f, 16.5f, 9.7f)
                curveTo(16.5f, 12.2f, 12f, 13.5f, 12f, 16f)
                curveTo(12f, 17.4f, 13.1f, 18.5f, 14.5f, 18.5f)
                curveTo(10.5f, 18.8f, 7.5f, 15.8f, 7.5f, 12f)
                curveTo(7.5f, 8.2f, 9.5f, 5.2f, 12f, 5.2f)
                close()
            }
        }
    }

    private val brandErnie: ImageVector by lazy {
        vector24("BrandErnie", Color(0xFF2932E1)) {
            path(
                stroke = SolidColor(Color(0xFF2932E1)),
                strokeLineWidth = 2.4f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(6f, 6f); lineTo(18f, 6f)
                moveTo(6f, 12f); lineTo(15f, 12f)
                moveTo(6f, 18f); lineTo(18f, 18f)
                moveTo(6f, 6f); lineTo(6f, 18f)
            }
        }
    }

    private val brandYi: ImageVector by lazy {
        vector24("BrandYi", Color(0xFF006D5B)) {
            path(
                stroke = SolidColor(Color(0xFF006D5B)),
                strokeLineWidth = 2.5f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5f, 5f); lineTo(12f, 13f); lineTo(19f, 5f)
                moveTo(12f, 13f); lineTo(12f, 20f)
            }
        }
    }

    private val brandBaichuan: ImageVector by lazy {
        vector24("BrandBaichuan", Color(0xFFFF6A00)) {
            path(
                stroke = SolidColor(Color(0xFFFF6A00)),
                strokeLineWidth = 2.3f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 16f); lineTo(9f, 7f); lineTo(13f, 13f); lineTo(16f, 8f); lineTo(20f, 16f)
            }
        }
    }

    private val brandSpark: ImageVector by lazy {
        vector24("BrandSpark", Color(0xFFE11D48)) {
            path(fill = SolidColor(Color(0xFFE11D48))) {
                moveTo(12f, 2f); lineTo(14.6f, 9.4f); lineTo(22f, 12f)
                lineTo(14.6f, 14.6f); lineTo(12f, 22f); lineTo(9.4f, 14.6f)
                lineTo(2f, 12f); lineTo(9.4f, 9.4f); close()
            }
        }
    }

    private val brandFlux: ImageVector by lazy {
        vector24("BrandFlux", Color(0xFF18181B)) {
            path(
                stroke = SolidColor(Color(0xFF18181B)),
                strokeLineWidth = 2.2f,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3f); lineTo(20f, 12f); lineTo(12f, 21f); lineTo(4f, 12f); close()
                moveTo(12f, 8f); lineTo(16f, 12f); lineTo(12f, 16f); lineTo(8f, 12f); close()
            }
        }
    }

    private val brandNvidia: ImageVector by lazy {
        vector24("BrandNvidia", Color(0xFF76B900)) {
            path(
                stroke = SolidColor(Color(0xFF76B900)),
                strokeLineWidth = 2.3f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(4f, 12f); curveTo(7f, 6f, 17f, 6f, 20f, 12f)
                curveTo(17f, 18f, 7f, 18f, 4f, 12f)
                moveTo(12f, 9.5f); curveTo(13.4f, 9.5f, 14.5f, 10.6f, 14.5f, 12f)
                curveTo(14.5f, 13.4f, 13.4f, 14.5f, 12f, 14.5f)
            }
        }
    }

    private val brandPhi: ImageVector by lazy {
        vector24("BrandPhi", Color(0xFF0078D4)) {
            path(
                stroke = SolidColor(Color(0xFF0078D4)),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 3f); lineTo(12f, 21f)
                moveTo(6f, 12f); curveTo(6f, 8f, 18f, 8f, 18f, 12f)
                curveTo(18f, 16f, 6f, 16f, 6f, 12f)
            }
        }
    }

    private val brandSiliconFlow: ImageVector by lazy {
        vector24("BrandSiliconFlow", Color(0xFF6D28D9)) {
            path(
                stroke = SolidColor(Color(0xFF6D28D9)),
                strokeLineWidth = 2.3f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(5f, 8f); curveTo(9f, 5f, 15f, 11f, 19f, 8f)
                moveTo(5f, 12.5f); curveTo(9f, 9.5f, 15f, 15.5f, 19f, 12.5f)
                moveTo(5f, 17f); curveTo(9f, 14f, 15f, 20f, 19f, 17f)
            }
        }
    }

    private val RULES: List<BrandRule> by lazy {
        listOf(
            BrandRule(boundaryRegex("codex|(?:chat)?gpt|dall-?e|whisper|tts-|o[134](?=$|[^a-z0-9])|openai"), AppIcons.BrandOpenAI, Color(0xFF10A37F)),
            BrandRule(boundaryRegex("gemini|imagen|veo|antigravity"), AppIcons.BrandGemini, Color(0xFF2563EB)),
            BrandRule(boundaryRegex("(?:code|recurrent|shield|pali)?gemma"), AppIcons.BrandGemma, Color(0xFF4285F4)),
            BrandRule(boundaryRegex("claude"), AppIcons.BrandClaude, Color(0xFFD97757)),
            BrandRule(boundaryRegex("anthropic"), AppIcons.BrandAnthropic, Color(0xFF18181B)),
            BrandRule(boundaryRegex("deepseek|janus"), AppIcons.BrandDeepSeek, Color(0xFF4D6BFE)),
            BrandRule(boundaryRegex("kimi|moonshot|月之暗面|k2|k3(?=$|[^a-z0-9])"), AppIcons.BrandKimi, Color(0xFF1E293B)),
            BrandRule(boundaryRegex("(?:code)?qwen|qwq|qvq|dashscope|wanx"), AppIcons.BrandQwen, Color(0xFF6366F1)),
            BrandRule(boundaryRegex("doubao|豆包|seed(?:ance|ream|uplex|asr|tts)?(?=$|[^a-z0-9]|\\d)"), AppIcons.BrandDoubao, Color(0xFF0EA5E9)),
            BrandRule(boundaryRegex("(?:chat)?glm|cogview|zhipu|智谱"), AppIcons.BrandZhipu, Color(0xFF3B82F6)),
            BrandRule(boundaryRegex("minimax|hailuo|abab"), AppIcons.BrandMiniMax, Color(0xFFE11D48)),
            BrandRule(boundaryRegex("grok"), AppIcons.BrandGrok, Color(0xFF111827)),
            BrandRule(boundaryRegex("xai"), AppIcons.BrandXAI, Color(0xFF111827)),
            BrandRule(boundaryRegex("mistral|mixtral|magistral|ministral|devstral|codestral|pixtral|voxtral"), AppIcons.BrandMistral, Color(0xFFF97316)),
            BrandRule(boundaryRegex("(?:code|tiny)?llama|meta-"), AppIcons.BrandMeta, Color(0xFF0668E1)),
            BrandRule(boundaryRegex("stepfun|step(?=$|[^a-z0-9]|\\d)|阶跃"), AppIcons.BrandStepFun, Color(0xFF2563EB)),
            BrandRule(boundaryRegex("cohere|command(?=$|[-_ ])|aya"), AppIcons.BrandCohere, Color(0xFF39594D)),
            BrandRule(boundaryRegex("perplexity|sonar"), AppIcons.BrandPerplexity, Color(0xFF20808D)),
            BrandRule(boundaryRegex("hunyuan|混元"), brandHunyuan, Color(0xFF0052D9)),
            BrandRule(boundaryRegex("ernie|文心"), brandErnie, Color(0xFF2932E1)),
            BrandRule(boundaryRegex("yi-(?:large|medium|vision|spark|lightning|34b|9b|6b)|01-ai"), brandYi, Color(0xFF006D5B)),
            BrandRule(boundaryRegex("baichuan|百川"), brandBaichuan, Color(0xFFFF6A00)),
            BrandRule(boundaryRegex("spark|星火"), brandSpark, Color(0xFFE11D48)),
            BrandRule(boundaryRegex("flux|schnell|dev(?=$|[^a-z])|kontext"), brandFlux, Color(0xFF334155)),
            BrandRule(boundaryRegex("nemotron|nvidia"), brandNvidia, Color(0xFF76B900)),
            BrandRule(boundaryRegex("phi-[1234]|microsoft/phi"), brandPhi, Color(0xFF0078D4)),
            BrandRule(boundaryRegex("siliconflow|kolors"), brandSiliconFlow, Color(0xFF6D28D9)),
            BrandRule(boundaryRegex("ollama"), AppIcons.BrandOllama, Color(0xFF18181B)),
            BrandRule(boundaryRegex("copilot"), AppIcons.BrandCopilot, Color(0xFF2563EB)),
            BrandRule(boundaryRegex("openrouter"), AppIcons.BrandOpenRouter, Color(0xFF64748B)),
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

    internal data class VariantVisual(
        val icon: ImageVector,
        val accentColor: Color,
        val badgeText: String?,
    )

    /**
     * Produce a deterministic per-model visual signature (brand icon + distinct variant tint + short badge)
     * so every specific model ID in a list gets its own recognizable look.
     */
    internal fun resolveVariantVisual(
        modelIdOrName: String,
        fallbackProviderType: ProviderType? = null,
    ): VariantVisual {
        val raw = modelIdOrName.trim()
        val tail = raw.substringAfterLast('/')
        val lower = tail.lowercase()

        var matchedRule: BrandRule? = null
        val candidates = if (tail == raw) listOf(raw) else listOf(tail, raw)
        for (c in candidates) {
            matchedRule = RULES.firstOrNull { it.regex.containsMatchIn(c) }
            if (matchedRule != null) break
        }

        val icon = matchedRule?.icon
            ?: fallbackProviderType?.let { providerBrandMark(it).first }
            ?: AppIcons.Cloud
        val baseColor = matchedRule?.baseAccent ?: Color(0xFF475569)

        // Extract concise 1..2 char variant badge so siblings never look identical
        val badge = extractVariantBadge(lower)
        // Deterministic hue shift based on full model string so every distinct model ID differs subtly
        val variantColor = deriveVariantColor(baseColor, lower)

        return VariantVisual(
            icon = icon,
            accentColor = variantColor,
            badgeText = badge,
        )
    }

    private fun extractVariantBadge(lower: String): String? = when {
        Regex("""\bo1\b|o1-""").containsMatchIn(lower) -> "o1"
        Regex("""\bo3\b|o3-""").containsMatchIn(lower) -> "o3"
        Regex("""\bo4\b|o4-""").containsMatchIn(lower) -> "o4"
        lower.contains("gpt-5.4") || lower.contains("5.4") -> "5.4"
        lower.contains("gpt-5") -> "5"
        lower.contains("4.5") -> "4.5"
        lower.contains("4.1") -> "4.1"
        lower.contains("4o") -> "4o"
        lower.contains("gpt-4") -> "4"
        lower.contains("gpt-3.5") -> "3.5"
        lower.contains("codex") -> "Cx"
        lower.contains("opus") -> "Op"
        lower.contains("sonnet") -> "Sn"
        lower.contains("haiku") -> "Hk"
        lower.contains("r1") || lower.contains("reasoner") -> "R1"
        lower.contains("v3") -> "V3"
        lower.contains("v2.5") || lower.contains("v2") -> "V2"
        lower.contains("janus") -> "Jn"
        lower.contains("flash-lite") || lower.contains("lite") -> "Lt"
        lower.contains("flash") -> "Fl"
        lower.contains("ultra") -> "Ul"
        lower.contains("pro") -> "Pr"
        lower.contains("qwq") -> "Qw"
        lower.contains("coder") -> "Cd"
        lower.contains("seedream") -> "Sd"
        lower.contains("image") || lower.contains("dall") || lower.contains("imagen") -> "Im"
        lower.contains("mini") -> "Mn"
        lower.contains("nano") -> "Nn"
        lower.contains("turbo") -> "Tb"
        lower.contains("max") -> "Mx"
        else -> {
            // Fall back to a compact 2-char token from the tail version/suffix
            val suffix = lower.substringAfterLast('-').take(2).uppercase()
            suffix.takeIf { it.isNotEmpty() && it.all { ch -> ch.isLetterOrDigit() } }
        }
    }

    private fun deriveVariantColor(base: Color, idLower: String): Color {
        val hash = idLower.hashCode().absoluteValue
        // Shift RGB slightly within a harmonious +/- 28 range per model ID
        val rShift = ((hash % 49) - 24) / 255f
        val gShift = (((hash / 7) % 49) - 24) / 255f
        val bShift = (((hash / 49) % 49) - 24) / 255f
        return Color(
            red = (base.red + rShift).coerceIn(0.08f, 0.92f),
            green = (base.green + gShift).coerceIn(0.08f, 0.92f),
            blue = (base.blue + bShift).coerceIn(0.08f, 0.92f),
            alpha = 1f,
        )
    }

    private fun vector24(
        name: String,
        @Suppress("UNUSED_PARAMETER") tint: Color,
        block: ImageVector.Builder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(block).build()
}

/**
 * Renders a distinct, model-variant-aware brand badge for any model ID.
 * Each model family gets its official Kelivo/LobeHub-style vector icon, while each
 * specific model variant receives a unique accent halo and compact variant tag.
 */
@Composable
fun ModelVariantIcon(
    modelIdOrName: String,
    fallbackProviderType: ProviderType? = null,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier,
) {
    val visual = remember(modelIdOrName, fallbackProviderType) {
        ModelBrandIconRegistry.resolveVariantVisual(modelIdOrName, fallbackProviderType)
    }
    val showBadge = size >= 18.dp && !visual.badgeText.isNullOrBlank()

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(if (showBadge) size + 4.dp else size),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(size * 0.28f))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            visual.accentColor.copy(alpha = 0.16f),
                            visual.accentColor.copy(alpha = 0.06f),
                        ),
                    ),
                ),
        ) {
            Icon(
                imageVector = visual.icon,
                contentDescription = null,
                tint = if (visual.icon === AppIcons.Cloud) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    Color.Unspecified
                },
                modifier = Modifier.size(size * 0.72f),
            )
        }

        if (showBadge) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = visual.accentColor,
                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp),
            ) {
                Text(
                    text = visual.badgeText!!,
                    fontSize = 7.sp,
                    lineHeight = 8.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 2.5.dp, vertical = 0.5.dp),
                )
            }
        }
    }
}
