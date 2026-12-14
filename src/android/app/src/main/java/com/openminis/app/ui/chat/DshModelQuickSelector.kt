package com.openminis.app.ui.chat

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.openminis.app.data.model.ProviderType
import com.openminis.app.data.model.ThinkingLevel
import com.openminis.app.ui.settings.providerBrandMark
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.ChatColors
import com.openminis.app.ui.theme.LiquidGlassStyle
import com.openminis.app.ui.theme.ios26LiquidGlass
import com.openminis.app.ui.theme.rememberLiquidGlassConfig
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * [Arrosam/dsh-model-quick-selector]
 * Unified Model Seat + Quick-Select Model List (vertical drag) +
 * Codex-style gradient starfield Reasoning-Effort Slider (horizontal drag / popover menu).
 */
internal data class QuickModelOption(
    val id: String,
    val label: String,
    val isGroup: Boolean,
    val isSelected: Boolean,
)

private val EffortAmber = Color(0xFFD99B52)
private val EffortOchre = Color(0xFFD9822B)
private val EffortTerracotta = Color(0xFFC96442)
private val EffortDeepRust = Color(0xFFA84A2A)

internal fun dshEffortAccentColor(level: ThinkingLevel, fallback: Color): Color = when {
    !level.isEnabled -> fallback
    level == ThinkingLevel.LOW -> EffortAmber
    level == ThinkingLevel.MEDIUM -> EffortOchre
    level == ThinkingLevel.HIGH -> EffortTerracotta
    else -> EffortDeepRust
}

private fun dshGradientEndColor(fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return when {
        t < 0.45f -> lerp(EffortAmber, EffortOchre, t / 0.45f)
        t < 0.8f -> lerp(EffortOchre, EffortTerracotta, (t - 0.45f) / 0.35f)
        else -> lerp(EffortTerracotta, EffortDeepRust, (t - 0.8f) / 0.2f)
    }
}

private data class KelivoModelBrandRule(
    val regex: Regex,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

private fun kelivoBoundaryRegex(pattern: String): Regex =
    Regex("(?:^|[^a-z0-9])(?:$pattern)", RegexOption.IGNORE_CASE)

private val KELIVO_MODEL_BRAND_RULES: List<KelivoModelBrandRule> by lazy {
    listOf(
        KelivoModelBrandRule(kelivoBoundaryRegex("codex|(?:chat)?gpt|o[134](?=$|[^a-z0-9])|openai"), AppIcons.BrandOpenAI),
        KelivoModelBrandRule(kelivoBoundaryRegex("gemini|antigravity"), AppIcons.BrandGemini),
        KelivoModelBrandRule(kelivoBoundaryRegex("(?:code|recurrent|shield|pali)?gemma"), AppIcons.BrandGemma),
        KelivoModelBrandRule(kelivoBoundaryRegex("claude"), AppIcons.BrandClaude),
        KelivoModelBrandRule(kelivoBoundaryRegex("anthropic"), AppIcons.BrandAnthropic),
        KelivoModelBrandRule(kelivoBoundaryRegex("deepseek"), AppIcons.BrandDeepSeek),
        KelivoModelBrandRule(kelivoBoundaryRegex("kimi|moonshot|月之暗面|k3(?=$|[^a-z0-9])"), AppIcons.BrandKimi),
        KelivoModelBrandRule(kelivoBoundaryRegex("(?:code)?qwen|qwq|qvq|dashscope"), AppIcons.BrandQwen),
        KelivoModelBrandRule(kelivoBoundaryRegex("doubao|豆包|seed(?:ance|ream|uplex|asr|tts)?(?=$|[^a-z0-9]|\\d)"), AppIcons.BrandDoubao),
        KelivoModelBrandRule(kelivoBoundaryRegex("(?:chat)?glm|zhipu|智谱"), AppIcons.BrandZhipu),
        KelivoModelBrandRule(kelivoBoundaryRegex("minimax|hailuo|abab"), AppIcons.BrandMiniMax),
        KelivoModelBrandRule(kelivoBoundaryRegex("grok"), AppIcons.BrandGrok),
        KelivoModelBrandRule(kelivoBoundaryRegex("xai"), AppIcons.BrandXAI),
        KelivoModelBrandRule(kelivoBoundaryRegex("mistral|mixtral|magistral|ministral|devstral|codestral|pixtral|voxtral"), AppIcons.BrandMistral),
        KelivoModelBrandRule(kelivoBoundaryRegex("(?:code|tiny)?llama|meta-"), AppIcons.BrandMeta),
        KelivoModelBrandRule(kelivoBoundaryRegex("stepfun|step(?=$|[^a-z0-9]|\\d)|阶跃"), AppIcons.BrandStepFun),
        KelivoModelBrandRule(kelivoBoundaryRegex("cohere|command(?=$|[-_ ])"), AppIcons.BrandCohere),
        KelivoModelBrandRule(kelivoBoundaryRegex("perplexity|sonar"), AppIcons.BrandPerplexity),
        KelivoModelBrandRule(kelivoBoundaryRegex("ollama"), AppIcons.BrandOllama),
        KelivoModelBrandRule(kelivoBoundaryRegex("copilot"), AppIcons.BrandCopilot),
        KelivoModelBrandRule(kelivoBoundaryRegex("openrouter"), AppIcons.BrandOpenRouter),
    )
}

internal fun resolveKelivoModelBrandIcon(
    modelNameOrId: String,
    fallbackProviderType: ProviderType? = null,
): androidx.compose.ui.graphics.vector.ImageVector {
    val raw = modelNameOrId.trim()
    if (raw.isNotEmpty()) {
        // 对照 Kelivo ModelBrand.match：先剥离命名空间（如 openrouter/deepseek-r1 -> deepseek-r1），再回退全称
        val tail = raw.substringAfterLast('/')
        val candidates = if (tail == raw) listOf(raw) else listOf(tail, raw)
        for (candidate in candidates) {
            KELIVO_MODEL_BRAND_RULES.firstOrNull { it.regex.containsMatchIn(candidate) }?.let {
                return it.icon
            }
        }
    }
    return fallbackProviderType?.let { providerBrandMark(it).first } ?: AppIcons.Cloud
}

@Composable
internal fun ModelFamilyBrandIcon(
    modelNameOrId: String,
    fallbackProviderType: ProviderType? = null,
    modifier: Modifier = Modifier,
) {
    val brandIcon = resolveKelivoModelBrandIcon(
        modelNameOrId = modelNameOrId,
        fallbackProviderType = fallbackProviderType,
    )
    Icon(
        imageVector = brandIcon,
        contentDescription = null,
        tint = if (brandIcon === AppIcons.Cloud) ChatColors.secondaryText else Color.Unspecified,
        modifier = modifier.size(16.dp),
    )
}

/**
 * 双圆叠放品牌徽章（Overlapping Avatar Stack），用于协同胶囊与推荐组合卡片。
 */
@Composable
internal fun OverlappingBrandIcons(
    firstModelId: String,
    firstProviderType: ProviderType?,
    secondModelId: String,
    secondProviderType: ProviderType?,
    cutoutColor: Color = Color.White,
    circleSize: androidx.compose.ui.unit.Dp = 22.dp,
    iconSize: androidx.compose.ui.unit.Dp = 12.dp,
) {
    val overlapOffset = circleSize * 0.68f
    Box(
        modifier = Modifier
            .width(circleSize + overlapOffset)
            .height(circleSize),
    ) {
        Box(
            modifier = Modifier
                .offset(x = overlapOffset)
                .size(circleSize)
                .clip(CircleShape)
                .background(Color.White)
                .border(1.5.dp, cutoutColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            ModelFamilyBrandIcon(
                modelNameOrId = secondModelId,
                fallbackProviderType = secondProviderType,
                modifier = Modifier.size(iconSize),
            )
        }
        Box(
            modifier = Modifier
                .size(circleSize)
                .clip(CircleShape)
                .background(Color(0xFFF4F1EA))
                .border(1.5.dp, cutoutColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            ModelFamilyBrandIcon(
                modelNameOrId = firstModelId,
                fallbackProviderType = firstProviderType,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
internal fun DshModelSeatButton(
    modelLabel: String,
    modelIdHint: String = modelLabel,
    activeProviderType: ProviderType? = null,
    currentThinkingLevel: ThinkingLevel,
    availableThinkingLevels: List<ThinkingLevel>,
    supportsThinking: Boolean,
    quickModels: List<QuickModelOption>,
    isAuthed: Boolean,
    composerTopInWindow: Int? = null,
    composerLeftInWindow: Int? = null,
    composerWidthPx: Int? = null,
    statusDotContent: @Composable () -> Unit,
    onSelectThinkingLevel: (ThinkingLevel) -> Unit,
    onSelectQuickModel: (QuickModelOption) -> Unit,
    onOpenFullModelPicker: () -> Unit,
    pipelineLabel: String? = null,
    pipelinePlannerModelId: String? = null,
    pipelinePlannerProviderType: ProviderType? = null,
    pipelineExecutorModelId: String? = null,
    pipelineExecutorProviderType: ProviderType? = null,
    liquidGlassEnabled: Boolean = false,
    onOpenPipelineSheet: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    // [T-android-dsh-popover-glass] 弹层材质开关：跟随外观设置的液态玻璃配置，
    // 关闭时完整回退到原先的白色卡片，保证旧观感不丢。
    val liquidGlassConfig = rememberLiquidGlassConfig()
    val glassPopover = liquidGlassEnabled && liquidGlassConfig.enabled
    val currentPipelineLabel by androidx.compose.runtime.rememberUpdatedState(pipelineLabel)
    val currentOnOpenPipelineSheet by androidx.compose.runtime.rememberUpdatedState(onOpenPipelineSheet)

    val effortLevels = remember(availableThinkingLevels) {
        listOf(ThinkingLevel.OFF) + availableThinkingLevels.filter { it != ThinkingLevel.OFF }
    }
    val hasSlider = supportsThinking && effortLevels.size >= 2

    var showMenu by remember { mutableStateOf(false) }
    var horizontalDragging by remember { mutableStateOf(false) }
    var verticalDragging by remember { mutableStateOf(false) }

    val initialEffortIdx = remember(currentThinkingLevel, effortLevels) {
        if (!currentThinkingLevel.isEnabled) 0
        else effortLevels.indexOf(currentThinkingLevel).takeIf { it >= 0 } ?: 0
    }
    var dragEffortIdx by remember(initialEffortIdx) { mutableIntStateOf(initialEffortIdx) }
    var dragFraction by remember(initialEffortIdx, effortLevels.size) {
        mutableStateOf(
            if (effortLevels.size <= 1) 0f else initialEffortIdx.toFloat() / (effortLevels.size - 1).toFloat(),
        )
    }

    val currentSelectedModelIdx = remember(quickModels) {
        quickModels.indexOfFirst { it.isSelected }.takeIf { it >= 0 } ?: 0
    }
    var highlightedModelIdx by remember(currentSelectedModelIdx) { mutableIntStateOf(currentSelectedModelIdx) }

    val effortColor = dshEffortAccentColor(currentThinkingLevel, ChatColors.tertiaryText)
    val fallbackClearPx = with(density) { 84.dp.roundToPx() }
    val gapAboveComposerPx = with(density) { 8.dp.roundToPx() }
    val rowHeightPx = with(density) { 40.dp.toPx() }
    val slopPx = with(density) { 6.dp.toPx() }
    val stepWidthPx = with(density) { 44.dp.toPx() }
    val aboveComposerProvider = remember(composerTopInWindow, composerLeftInWindow, fallbackClearPx, gapAboveComposerPx) {
        object : androidx.compose.ui.window.PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: androidx.compose.ui.unit.IntRect,
                windowSize: androidx.compose.ui.unit.IntSize,
                layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                popupContentSize: androidx.compose.ui.unit.IntSize,
            ): IntOffset {
                val x = (composerLeftInWindow ?: (anchorBounds.right - popupContentSize.width))
                    .coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
                val targetBottom = composerTopInWindow?.minus(gapAboveComposerPx)
                    ?: (anchorBounds.top - fallbackClearPx)
                val y = (targetBottom - popupContentSize.height).coerceAtLeast(0)
                return IntOffset(x, y)
            }
        }
    }
    val exactWidthModifier = remember(composerWidthPx, density) {
        if (composerWidthPx != null && composerWidthPx > 0) {
            Modifier.width(with(density) { composerWidthPx.toDp() })
        } else {
            Modifier.fillMaxWidth().padding(horizontal = 12.dp)
        }
    }

    Box {
        // Refined Model Seat pill: clean transparent surface (subtle tint when active),
        // crisp primary-ink model name, and a delicate effort badge without noisy dots.
        val isSeatInteracting = showMenu || horizontalDragging || verticalDragging
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .height(34.dp)
                .widthIn(max = 220.dp)
                .clip(CircleShape)
                .background(
                    when {
                        liquidGlassEnabled -> Color.Transparent
                        pipelineLabel != null -> Color(0xFFF4F1EA)
                        isSeatInteracting -> ChatColors.primaryText.copy(alpha = 0.05f)
                        else -> Color.Transparent
                    },
                )
                .pointerInput(hasSlider, effortLevels, quickModels, initialEffortIdx, currentSelectedModelIdx, pipelineLabel) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var totalDx = 0f
                        var totalDy = 0f
                        var mode = 0 // 0=undecided, 1=horizontal(effort), 2=vertical(quick-models)
                        dragEffortIdx = initialEffortIdx
                        dragFraction = if (effortLevels.size <= 1) 0f else initialEffortIdx.toFloat() / (effortLevels.size - 1).toFloat()
                        highlightedModelIdx = currentSelectedModelIdx

                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val d = change.positionChange()
                            totalDx += d.x
                            totalDy += d.y

                            if (mode == 0) {
                                if (abs(totalDx) > slopPx && abs(totalDx) >= abs(totalDy) && hasSlider) {
                                    mode = 1
                                    horizontalDragging = true
                                    showMenu = false
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } else if (abs(totalDy) > slopPx && abs(totalDy) > abs(totalDx) && quickModels.size >= 2) {
                                    mode = 2
                                    verticalDragging = true
                                    showMenu = false
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }

                            if (mode == 1) {
                                change.consume()
                                val deltaSteps = totalDx / stepWidthPx
                                val baseIdx = initialEffortIdx.toFloat()
                                val rawIdx = (baseIdx + deltaSteps).coerceIn(0f, (effortLevels.size - 1).toFloat())
                                dragFraction = rawIdx / (effortLevels.size - 1).toFloat()
                                val snapped = rawIdx.roundToInt().coerceIn(0, effortLevels.lastIndex)
                                if (snapped != dragEffortIdx) {
                                    dragEffortIdx = snapped
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            } else if (mode == 2) {
                                change.consume()
                                val deltaRows = (totalDy / rowHeightPx).roundToInt()
                                val nextIdx = (currentSelectedModelIdx + deltaRows).coerceIn(0, quickModels.lastIndex)
                                if (nextIdx != highlightedModelIdx) {
                                    highlightedModelIdx = nextIdx
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        } while (change.pressed)

                        if (mode == 1) {
                            horizontalDragging = false
                            val chosen = effortLevels.getOrNull(dragEffortIdx)
                            if (chosen != null && chosen != currentThinkingLevel) {
                                onSelectThinkingLevel(chosen)
                            }
                        } else if (mode == 2) {
                            verticalDragging = false
                            val chosenModel = quickModels.getOrNull(highlightedModelIdx)
                            if (chosenModel != null && !chosenModel.isSelected) {
                                onSelectQuickModel(chosenModel)
                            }
                        } else {
                            val activePipeline = currentPipelineLabel
                            val openPipeline = currentOnOpenPipelineSheet
                            if (activePipeline != null && openPipeline != null) {
                                openPipeline()
                            } else {
                                showMenu = !showMenu
                            }
                        }
                    }
                }
                .padding(start = if (pipelineLabel != null) 6.dp else 10.dp, end = 10.dp),
        ) {
            if (pipelineLabel != null) {
                val parts = pipelineLabel.split("→").map { it.trim() }
                if (parts.size == 2) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f, fill = false),
                    ) {
                        OverlappingBrandIcons(
                            firstModelId = pipelinePlannerModelId ?: parts[0],
                            firstProviderType = pipelinePlannerProviderType,
                            secondModelId = pipelineExecutorModelId ?: parts[1],
                            secondProviderType = pipelineExecutorProviderType,
                            cutoutColor = if (liquidGlassEnabled) Color(0xFFF8F6F1) else Color(0xFFF4F1EA),
                        )
                        Text(
                            text = "${parts[0]} · ${parts[1]}",
                            style = TextStyle(
                                fontSize = 12.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.15).sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                                lineHeightStyle = LineHeightStyle(
                                    alignment = LineHeightStyle.Alignment.Center,
                                    trim = LineHeightStyle.Trim.Both,
                                ),
                            ),
                            color = ChatColors.primaryText.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Text(
                        text = pipelineLabel,
                        style = TextStyle(
                            fontSize = 12.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.15).sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                            lineHeightStyle = LineHeightStyle(
                                alignment = LineHeightStyle.Alignment.Center,
                                trim = LineHeightStyle.Trim.Both,
                            ),
                        ),
                        color = ChatColors.primaryText.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            } else {
                ModelFamilyBrandIcon(
                    modelNameOrId = if (modelIdHint.isNotBlank()) modelIdHint else modelLabel,
                    fallbackProviderType = activeProviderType,
                )
                Text(
                    text = modelLabel,
                    style = TextStyle(
                        fontSize = 13.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = (-0.15).sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                        lineHeightStyle = LineHeightStyle(
                            alignment = LineHeightStyle.Alignment.Center,
                            trim = LineHeightStyle.Trim.Both,
                        ),
                    ),
                    color = if (isAuthed) ChatColors.primaryText.copy(alpha = 0.86f) else ChatColors.tertiaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            if (pipelineLabel == null && supportsThinking && currentThinkingLevel.isEnabled) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(effortColor.copy(alpha = 0.11f))
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = currentThinkingLevel.displayName,
                        style = TextStyle(
                            fontSize = 11.sp,
                            lineHeight = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                            lineHeightStyle = LineHeightStyle(
                                alignment = LineHeightStyle.Alignment.Center,
                                trim = LineHeightStyle.Trim.Both,
                            ),
                        ),
                        color = effortColor,
                        maxLines = 1,
                    )
                }
            }
        }

        // 1. Horizontal Drag Overlay: compact floating Codex bar above composer
        if (horizontalDragging && hasSlider) {
            val previewLevel = effortLevels.getOrElse(dragEffortIdx) { currentThinkingLevel }
            val previewColor = dshEffortAccentColor(previewLevel, ChatColors.secondaryText)
            Popup(
                popupPositionProvider = aboveComposerProvider,
                properties = PopupProperties(focusable = false),
            ) {
                Box(modifier = exactWidthModifier) {
                    DshModelPopoverSurface(
                        glass = glassPopover,
                        glassStyle = liquidGlassConfig.style,
                        shape = RoundedCornerShape(22.dp),
                        fallbackColor = ChatColors.inputBg,
                        fallbackBorder = BorderStroke(0.75.dp, previewColor.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "推理等级",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = ChatColors.secondaryText,
                            )
                            Text(
                                text = previewLevel.displayName,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = previewColor,
                            )
                        }
                        CodexStarfieldEffortSlider(
                            levels = effortLevels,
                            selectedIndex = dragEffortIdx,
                            externalFraction = dragFraction,
                            glassTrack = glassPopover,
                            onSelectLevel = onSelectThinkingLevel,
                        )
                        }
                    }
                }
            }
        }

        // 2. Vertical Drag Overlay: Quick-Select Model List above composer
        if (verticalDragging && quickModels.isNotEmpty()) {
            Popup(
                popupPositionProvider = aboveComposerProvider,
                properties = PopupProperties(focusable = false),
            ) {
                DshModelPopoverSurface(
                    glass = glassPopover,
                    glassStyle = liquidGlassConfig.style,
                    shape = RoundedCornerShape(16.dp),
                    fallbackColor = ChatColors.inputBg,
                    fallbackBorder = BorderStroke(0.75.dp, ChatColors.inputBorder),
                    cornerRadiusHint = 16.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(min = 190.dp, max = 250.dp)
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        quickModels.forEachIndexed { idx, item ->
                            val highlighted = idx == highlightedModelIdx
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (highlighted) {
                                            if (glassPopover) Color.White.copy(alpha = 0.58f) else ChatColors.toolCapsuleBg
                                        } else {
                                            Color.Transparent
                                        },
                                    )
                                    .padding(horizontal = 10.dp),
                            ) {
                                Text(
                                    text = item.label,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (highlighted || item.isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (highlighted) ChatColors.primaryText else ChatColors.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (item.isSelected) {
                                    Icon(
                                        imageVector = AppIcons.Check,
                                        contentDescription = null,
                                        tint = EffortTerracotta,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Click Popover Menu: Model row + Reasoning Effort row with embedded Codex starfield slider
        if (showMenu) {
            val activeEffortColor = dshEffortAccentColor(currentThinkingLevel, ChatColors.secondaryText)
            val borderGlowColor = if (currentThinkingLevel.isEnabled && initialEffortIdx >= effortLevels.lastIndex - 1) {
                EffortTerracotta.copy(alpha = 0.35f)
            } else {
                ChatColors.inputBorder
            }
            Popup(
                popupPositionProvider = aboveComposerProvider,
                onDismissRequest = { showMenu = false },
                properties = PopupProperties(focusable = true),
            ) {
                Box(modifier = exactWidthModifier) {
                    DshModelPopoverSurface(
                        glass = glassPopover,
                        glassStyle = liquidGlassConfig.style,
                        shape = RoundedCornerShape(22.dp),
                        fallbackColor = ChatColors.inputBg,
                        fallbackBorder = BorderStroke(0.75.dp, borderGlowColor),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                        ) {
                        // Row 0: 工作模式（双模型接力协同入口）
                        if (onOpenPipelineSheet != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showMenu = false
                                        onOpenPipelineSheet()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Text(
                                    text = "工作模式",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = ChatColors.primaryText,
                                )
                                Spacer(Modifier.weight(1f))
                                val menuParts = pipelineLabel?.split("→")?.map { it.trim() }
                                if (menuParts != null && menuParts.size == 2) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        OverlappingBrandIcons(
                                            firstModelId = pipelinePlannerModelId ?: menuParts[0],
                                            firstProviderType = pipelinePlannerProviderType,
                                            secondModelId = pipelineExecutorModelId ?: menuParts[1],
                                            secondProviderType = pipelineExecutorProviderType,
                                            cutoutColor = ChatColors.inputBg,
                                        )
                                        Text(
                                            text = "${menuParts[0]} · ${menuParts[1]}",
                                            fontSize = 12.5.sp,
                                            color = Color(0xFFC85A32),
                                        )
                                    }
                                } else {
                                    Text(
                                        text = pipelineLabel ?: "单模型直答",
                                        fontSize = 12.5.sp,
                                        color = if (pipelineLabel != null) Color(0xFFC85A32) else ChatColors.secondaryText,
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    AppIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = ChatColors.tertiaryText,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            DshPopoverDivider(
                                glass = glassPopover,
                                fallbackColor = ChatColors.inputBorder.copy(alpha = 0.6f),
                                modifier = Modifier.padding(horizontal = 14.dp),
                            )
                        }
                        // Row 1: Model selector
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showMenu = false
                                    onOpenFullModelPicker()
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Text(
                                text = "模型",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = ChatColors.primaryText,
                            )
                            Spacer(Modifier.weight(1f))
                            ModelFamilyBrandIcon(
                                modelNameOrId = if (modelIdHint.isNotBlank()) modelIdHint else modelLabel,
                                fallbackProviderType = activeProviderType,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = modelLabel,
                                fontSize = 13.sp,
                                color = ChatColors.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                AppIcons.ChevronRight,
                                contentDescription = null,
                                tint = ChatColors.tertiaryText,
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        if (hasSlider) {
                            DshPopoverDivider(
                                glass = glassPopover,
                                fallbackColor = ChatColors.separator,
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(horizontal = 14.dp),
                            )

                            // Row 2: Reasoning effort header + embedded Codex starfield slider
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "推理等级",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = ChatColors.primaryText,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = currentThinkingLevel.displayName,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = activeEffortColor,
                                    )
                                }

                                CodexStarfieldEffortSlider(
                                    levels = effortLevels,
                                    selectedIndex = initialEffortIdx,
                                    glassTrack = glassPopover,
                                    onSelectLevel = onSelectThinkingLevel,
                                )
                            }
                        }
                        }
                    }
                }
            }
        }
    }
}

/**
 * [T-android-dsh-popover-glass] 模型快捷弹层的统一外壳。
 *
 * 液态玻璃开启时套用 iOS 26 光学材质（多段渐变透射底色 + 左上镜面高光描边 +
 * 内侧折射暗边 + 柔和景深投影），让弹层像一块悬浮的玻璃；关闭时完整回退到
 * 原来的不透明白色卡片与细描边。
 *
 * 投影固定 6dp：Compose Popup 是独立窗口，AndroidPopup 只为 ≤8dp 预留阴影空间，
 * 更大的投影会被窗口边界裁成一条直线（与 MinisMenu 同一约束）。
 */
@Composable
private fun DshModelPopoverSurface(
    glass: Boolean,
    glassStyle: LiquidGlassStyle,
    shape: RoundedCornerShape,
    fallbackColor: Color,
    fallbackBorder: BorderStroke,
    modifier: Modifier = Modifier,
    cornerRadiusHint: androidx.compose.ui.unit.Dp = 22.dp,
    content: @Composable () -> Unit,
) {
    if (glass) {
        Box(
            modifier = modifier.ios26LiquidGlass(
                shape = shape,
                style = glassStyle,
                elevation = 6.dp,
                cornerRadiusHint = cornerRadiusHint,
            ),
        ) { content() }
    } else {
        Surface(
            shape = shape,
            color = fallbackColor,
            shadowElevation = 0.dp,
            border = fallbackBorder,
            modifier = modifier,
        ) { content() }
    }
}

/**
 * [T-android-dsh-popover-glass] 弹层内分隔线：玻璃上是细腻的白色高光线
 * （与截图中行间那道浅白细线一致），回退样式保留原有暖灰细线。
 */
@Composable
private fun DshPopoverDivider(
    glass: Boolean,
    fallbackColor: Color,
    thickness: androidx.compose.ui.unit.Dp = 0.5.dp,
    modifier: Modifier = Modifier,
) {
    HorizontalDivider(
        modifier = modifier,
        thickness = thickness,
        color = if (glass) Color.White.copy(alpha = 0.62f) else fallbackColor,
    )
}

/**
 * [Arrosam/dsh-model-quick-selector] Codex-style 28dp track & 28dp circular knob
 * with continuous blue-to-purple gradient fill and deterministic starfield particles.
 */
@Composable
internal fun CodexStarfieldEffortSlider(
    levels: List<ThinkingLevel>,
    selectedIndex: Int,
    externalFraction: Float? = null,
    // [T-android-dsh-popover-glass] 玻璃弹层里轨道改用半透明白色玻璃槽 + 高光细边，
    // 白底弹层保持原来的暖米色胶囊底。
    glassTrack: Boolean = false,
    onSelectLevel: (ThinkingLevel) -> Unit,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val trackHeightDp = 28.dp
    val knobSizeDp = 28.dp
    val tickSizeDp = 5.dp

    var localIndex by remember(selectedIndex) { mutableIntStateOf(selectedIndex) }
    val targetFraction = externalFraction ?: if (levels.size <= 1) 0f else {
        localIndex.toFloat() / (levels.size - 1).toFloat()
    }
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 85),
        label = "dshKnobFraction",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "dshStars")
    val starPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "starPhase",
    )

    // Deterministic 22-star field (ySlot, xOffset, radiusDp, alpha)
    val stars = remember {
        List(22) { i ->
            val yFrac = ((i * 7 + 3) % 22) / 21f
            val xSeed = ((i * 13 + 5) % 29) / 29f
            val r = 1.1f + (i % 3) * 0.55f
            val a = 0.45f + (i % 4) * 0.14f
            floatArrayOf(xSeed, yFrac, r, a)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(trackHeightDp)
            .clip(CircleShape)
            .background(if (glassTrack) Color.White.copy(alpha = 0.50f) else ChatColors.toolCapsuleBg)
            .then(
                if (glassTrack) {
                    Modifier.border(0.5.dp, Color.White.copy(alpha = 0.58f), CircleShape)
                } else {
                    Modifier
                },
            )
            .pointerInput(levels) {
                if (levels.size < 2) return@pointerInput
                val knobRadiusPx = with(density) { (knobSizeDp / 2).toPx() }
                val travelPx = (size.width - 2f * knobRadiusPx).coerceAtLeast(1f)

                fun pickFromX(x: Float) {
                    val raw = ((x - knobRadiusPx) / travelPx).coerceIn(0f, 1f)
                    val snapped = (raw * (levels.size - 1)).roundToInt().coerceIn(0, levels.lastIndex)
                    if (snapped != localIndex) {
                        localIndex = snapped
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectLevel(levels[snapped])
                    }
                }

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pickFromX(down.position.x)
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.positionChange() != Offset.Zero) {
                            change.consume()
                            pickFromX(change.position.x)
                        }
                    } while (change.pressed)
                }
            },
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val knobPx = with(density) { knobSizeDp.toPx() }
        val knobRadiusPx = knobPx / 2f
        val travelPx = (widthPx - knobPx).coerceAtLeast(0f)
        val knobCenterX = knobRadiusPx + travelPx * animatedFraction
        val fillWidthPx = (knobCenterX + knobRadiusPx).coerceIn(knobPx, widthPx)
        val isActive = animatedFraction > 0.02f

        // Gradient fill + Starfield energy layer (only when non-OFF)
        if (isActive) {
            val endColor = dshGradientEndColor(animatedFraction)
            val fillWidthDp = with(density) { fillWidthPx.toDp() }
            Box(
                modifier = Modifier
                    .width(fillWidthDp)
                    .height(trackHeightDp)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(EffortAmber, endColor))),
            ) {
                val energyAlpha = ((animatedFraction - 0.15f) / 0.85f).coerceIn(0f, 1f)
                if (energyAlpha > 0.05f) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        stars.forEachIndexed { idx, s ->
                            val speed = 0.6f + (idx % 5) * 0.25f
                            val xNorm = (s[0] + starPhase * speed) % 1f
                            val px = xNorm * size.width
                            val py = 0.16f * size.height + s[1] * 0.68f * size.height
                            drawCircle(
                                color = Color.White.copy(alpha = s[3] * energyAlpha),
                                radius = s[2].dp.toPx(),
                                center = Offset(px, py),
                            )
                        }
                    }
                }
            }
        }

        // Stop dots (5dp) centered at each stop's knob center
        if (levels.size >= 2) {
            val tickPx = with(density) { tickSizeDp.toPx() }
            levels.forEachIndexed { idx, _ ->
                val frac = idx.toFloat() / (levels.size - 1).toFloat()
                val cx = knobRadiusPx + travelPx * frac
                val reached = frac <= animatedFraction + 0.01f && isActive
                val dotLeftDp = with(density) { (cx - tickPx / 2f).toDp() }
                Box(
                    modifier = Modifier
                        .offset(x = dotLeftDp, y = (trackHeightDp - tickSizeDp) / 2)
                        .size(tickSizeDp)
                        .clip(CircleShape)
                        .background(
                            if (reached) Color.White.copy(alpha = 0.78f)
                            else ChatColors.primaryText.copy(alpha = 0.22f),
                        ),
                )
            }
        }

        // 28dp circular white knob (center always stays within [14dp, width - 14dp])
        val knobLeftDp = with(density) { (knobCenterX - knobRadiusPx).toDp() }
        Box(
            modifier = Modifier
                .offset(x = knobLeftDp, y = 0.dp)
                .size(knobSizeDp)
                .shadow(elevation = 3.dp, shape = CircleShape)
                .clip(CircleShape)
                .background(Color.White)
                .border(0.5.dp, Color.Black.copy(alpha = 0.06f), CircleShape),
        )
    }
}
