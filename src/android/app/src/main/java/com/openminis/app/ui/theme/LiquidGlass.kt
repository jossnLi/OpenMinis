package com.openminis.app.ui.theme

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openminis.app.ui.settings.KEY_GLASS_STYLE
import com.openminis.app.ui.settings.getAppearancePrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

const val KEY_LIQUID_GLASS_ENABLED = "appearance.liquid_glass_enabled"
const val KEY_LIQUID_GLASS_STYLE = "appearance.liquid_glass_style"
const val KEY_LIQUID_GLASS_LENS_DP = "appearance.liquid_glass_lens_dp"
const val KEY_LIQUID_GLASS_BLUR_DP = "appearance.liquid_glass_blur_dp"
const val KEY_LIQUID_GLASS_CHROMATIC = "appearance.liquid_glass_chromatic"
const val KEY_LIQUID_GLASS_READABILITY_GUARD = "appearance.liquid_glass_readability_guard"

enum class LiquidGlassStyle(
    val code: Int,
    val labelZh: String,
    val labelEn: String,
) {
    CLEAR(0, "棱镜水滴", "Clear"),
    LIQUID(1, "标准玻璃", "Liquid"),
    TINTED(2, "轻雾面", "Tinted");

    companion object {
        fun fromCode(code: Int): LiquidGlassStyle =
            entries.firstOrNull { it.code == code } ?: LIQUID
    }
}

data class LiquidGlassConfig(
    val enabled: Boolean = true,
    val style: LiquidGlassStyle = LiquidGlassStyle.LIQUID,
    val lensStrengthDp: Float = 24f,
    val blurDp: Float = 8f,
    val chromaticEnabled: Boolean = true,
    val readabilityGuard: Boolean = true,
)

object LiquidGlassStore {
    private val _config = MutableStateFlow(LiquidGlassConfig())
    val config: StateFlow<LiquidGlassConfig> = _config.asStateFlow()

    @Volatile
    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val prefs = getAppearancePrefs(context)
            var enabled = prefs.getBoolean(KEY_LIQUID_GLASS_ENABLED, true)
            var style = LiquidGlassStyle.fromCode(
                prefs.getInt(KEY_LIQUID_GLASS_STYLE, LiquidGlassStyle.LIQUID.code),
            )
            // 如果此前仅修改过旧的 KEY_GLASS_STYLE（未存过新版 KEY_LIQUID_GLASS_STYLE），保持迁移兼容
            if (!prefs.contains(KEY_LIQUID_GLASS_STYLE) && prefs.contains(KEY_GLASS_STYLE)) {
                when (prefs.getString(KEY_GLASS_STYLE, null)) {
                    "off" -> enabled = false
                    "subtle" -> {
                        enabled = true
                        style = LiquidGlassStyle.TINTED
                    }
                    "standard" -> {
                        enabled = true
                        style = LiquidGlassStyle.LIQUID
                    }
                    "strong" -> {
                        enabled = true
                        style = LiquidGlassStyle.CLEAR
                    }
                }
            }
            val defaultLens = defaultLensForStyle(style)
            val defaultBlur = defaultBlurForStyle(style)
            _config.value = LiquidGlassConfig(
                enabled = enabled,
                style = style,
                lensStrengthDp = prefs.getFloat(KEY_LIQUID_GLASS_LENS_DP, defaultLens).coerceIn(8f, 36f),
                blurDp = prefs.getFloat(KEY_LIQUID_GLASS_BLUR_DP, defaultBlur).coerceIn(0f, 24f),
                chromaticEnabled = prefs.getBoolean(KEY_LIQUID_GLASS_CHROMATIC, true),
                readabilityGuard = prefs.getBoolean(KEY_LIQUID_GLASS_READABILITY_GUARD, true),
            )
            loaded = true
        }
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        val prefs = getAppearancePrefs(context)
        val style = _config.value.style
        prefs.edit()
            .putBoolean(KEY_LIQUID_GLASS_ENABLED, enabled)
            .putString(KEY_GLASS_STYLE, chatTokenFor(enabled, style))
            .apply()
        _config.value = _config.value.copy(enabled = enabled)
    }

    fun setStyle(context: Context, style: LiquidGlassStyle) {
        ensureLoaded(context)
        val lens = defaultLensForStyle(style)
        val blur = defaultBlurForStyle(style)
        getAppearancePrefs(context).edit()
            .putBoolean(KEY_LIQUID_GLASS_ENABLED, true)
            .putInt(KEY_LIQUID_GLASS_STYLE, style.code)
            .putFloat(KEY_LIQUID_GLASS_LENS_DP, lens)
            .putFloat(KEY_LIQUID_GLASS_BLUR_DP, blur)
            .putString(KEY_GLASS_STYLE, chatTokenFor(true, style))
            .apply()
        _config.value = _config.value.copy(
            enabled = true,
            style = style,
            lensStrengthDp = lens,
            blurDp = blur,
        )
    }

    fun setLensStrengthDp(context: Context, lensDp: Float) {
        ensureLoaded(context)
        val clamped = lensDp.coerceIn(8f, 36f)
        getAppearancePrefs(context).edit()
            .putFloat(KEY_LIQUID_GLASS_LENS_DP, clamped)
            .apply()
        _config.value = _config.value.copy(lensStrengthDp = clamped)
    }

    fun setBlurDp(context: Context, blurDp: Float) {
        ensureLoaded(context)
        val clamped = blurDp.coerceIn(0f, 24f)
        getAppearancePrefs(context).edit()
            .putFloat(KEY_LIQUID_GLASS_BLUR_DP, clamped)
            .apply()
        _config.value = _config.value.copy(blurDp = clamped)
    }

    fun setChromaticEnabled(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        getAppearancePrefs(context).edit()
            .putBoolean(KEY_LIQUID_GLASS_CHROMATIC, enabled)
            .apply()
        _config.value = _config.value.copy(chromaticEnabled = enabled)
    }

    fun setReadabilityGuard(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        getAppearancePrefs(context).edit()
            .putBoolean(KEY_LIQUID_GLASS_READABILITY_GUARD, enabled)
            .apply()
        _config.value = _config.value.copy(readabilityGuard = enabled)
    }

    private fun defaultLensForStyle(style: LiquidGlassStyle): Float = when (style) {
        LiquidGlassStyle.TINTED -> 14f
        LiquidGlassStyle.LIQUID -> 22f
        LiquidGlassStyle.CLEAR -> 28f
    }

    private fun defaultBlurForStyle(style: LiquidGlassStyle): Float = when (style) {
        LiquidGlassStyle.TINTED -> 12f
        LiquidGlassStyle.LIQUID -> 6f
        LiquidGlassStyle.CLEAR -> 2.5f
    }

    private fun chatTokenFor(enabled: Boolean, style: LiquidGlassStyle): String = when {
        !enabled -> "off"
        style == LiquidGlassStyle.TINTED -> "subtle"
        style == LiquidGlassStyle.LIQUID -> "standard"
        else -> "strong"
    }
}

/**
 * 基于 Kyant0/AndroidLiquidGlass 设计语言的全局光学材质修饰器：
 * - 高透流体渐变膜层（随 CLEAR / LIQUID / TINTED 与 ReadabilityGuard 动态调优）
 * - 145° / 325° 双极月牙高光弧边，暗夜保持晶莹水滴边缘而不发灰
 * - 开启色散时附加细腻边缘 RGB 棱镜色散反光弧
 */
@Composable
fun Modifier.ios26LiquidGlass(
    shape: Shape,
    style: LiquidGlassStyle = LiquidGlassStyle.LIQUID,
    elevation: Dp = 8.dp,
    cornerRadiusHint: Dp = 24.dp,
    isDark: Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f,
    chromatic: Boolean? = null,
    readabilityGuard: Boolean? = null,
): Modifier {
    val config = rememberLiquidGlassConfig()
    val useChromatic = chromatic ?: config.chromaticEnabled
    val useGuard = readabilityGuard ?: config.readabilityGuard

    val (topAlpha, midAlpha, botAlpha) = when (style) {
        LiquidGlassStyle.CLEAR -> if (isDark) Triple(0.28f, 0.20f, 0.26f) else Triple(0.36f, 0.24f, 0.34f)
        LiquidGlassStyle.LIQUID -> if (isDark) Triple(0.42f, 0.32f, 0.38f) else Triple(0.50f, 0.38f, 0.48f)
        LiquidGlassStyle.TINTED -> if (isDark) Triple(0.68f, 0.58f, 0.64f) else Triple(0.74f, 0.66f, 0.72f)
    }.let { (t, m, b) ->
        if (useGuard) {
            val floorBoost = if (isDark) 0.06f else 0.06f
            Triple((t + floorBoost).coerceAtMost(0.88f), (m + floorBoost).coerceAtMost(0.84f), (b + floorBoost).coerceAtMost(0.86f))
        } else {
            Triple(t, m, b)
        }
    }

    val surfaceColors = if (isDark) {
        listOf(
            Color(0xFF1D1F25).copy(alpha = topAlpha),
            Color(0xFF14161A).copy(alpha = midAlpha),
            Color(0xFF1A1C22).copy(alpha = botAlpha),
        )
    } else {
        listOf(
            Color(0xFFFFFFFF).copy(alpha = topAlpha),
            Color(0xFFFAF8F3).copy(alpha = midAlpha),
            Color(0xFFF3EFE6).copy(alpha = botAlpha),
        )
    }

    val outerRimBrush = if (isDark) {
        if (useChromatic) {
            Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.52f),
                0.28f to Color(0xFF7DD3FC).copy(alpha = 0.28f),
                0.55f to Color.White.copy(alpha = 0.08f),
                0.82f to Color(0xFFC084FC).copy(alpha = 0.24f),
                1f to Color.White.copy(alpha = 0.36f),
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.44f),
                    Color.White.copy(alpha = 0.10f),
                    Color.White.copy(alpha = 0.30f),
                ),
            )
        }
    } else {
        if (useChromatic) {
            Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.98f),
                0.35f to Color(0xFFE0F2FE).copy(alpha = 0.65f),
                0.52f to Color(0xFF1C1B18).copy(alpha = 0.08f),
                0.85f to Color(0xFFFDE68A).copy(alpha = 0.42f),
                1f to Color.White.copy(alpha = 0.90f),
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.96f),
                    Color(0xFF1C1B18).copy(alpha = 0.08f),
                    Color.White.copy(alpha = 0.88f),
                ),
            )
        }
    }

    val innerTopGlow = if (isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.90f)
    val innerBotGlow = if (isDark) Color.White.copy(alpha = 0.12f) else Color(0xFF1C1B18).copy(alpha = 0.04f)
    val shadowAmbient = if (isDark) Color.Black.copy(alpha = 0.44f) else Color(0xFF1C1B18).copy(alpha = 0.12f)

    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = shadowAmbient,
            spotColor = shadowAmbient,
            clip = false,
        )
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(colors = surfaceColors),
        )
        .border(width = 1.dp, brush = outerRimBrush, shape = shape)
        .drawWithContent {
            drawContent()
            // iOS 26 立体壁厚内阴环 + 双极月牙高光（Liquid Glass Dual-Pole Rim & Bevel Depth）
            val strokePx = 1.dp.toPx()
            val radiusPx = cornerRadiusHint.toPx().coerceAtMost(size.minDimension / 2f)
            val bevelInset = 2.6.dp.toPx()
            val bevelAlpha = if (isDark) 0.22f else 0.07f
            drawRoundRect(
                color = Color.Black.copy(alpha = bevelAlpha),
                topLeft = Offset(bevelInset, bevelInset),
                size = androidx.compose.ui.geometry.Size(
                    (size.width - bevelInset * 2).coerceAtLeast(0f),
                    (size.height - bevelInset * 2).coerceAtLeast(0f),
                ),
                cornerRadius = CornerRadius((radiusPx - bevelInset).coerceAtLeast(0f)),
                style = Stroke(width = 2.dp.toPx()),
            )
            drawRoundRect(
                brush = Brush.linearGradient(
                    0f to innerTopGlow,
                    0.45f to Color.Transparent,
                    0.58f to Color.Transparent,
                    1f to innerBotGlow,
                ),
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(width = strokePx),
            )
        }
}

/**
 * 适用于顶部全宽导航栏的 iOS 26 液态玻璃表面：保留原全宽结构，提供低遮罩流体透射底色与底部光学折射高光边。
 */
@Composable
fun Modifier.ios26LiquidGlassBar(
    style: LiquidGlassStyle = LiquidGlassStyle.LIQUID,
    isDark: Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f,
): Modifier {
    val config = rememberLiquidGlassConfig()
    val useChromatic = config.chromaticEnabled
    val (topAlpha, botAlpha) = when (style) {
        LiquidGlassStyle.CLEAR -> if (isDark) 0.34f to 0.24f else 0.38f to 0.28f
        LiquidGlassStyle.LIQUID -> if (isDark) 0.50f to 0.38f else 0.56f to 0.44f
        LiquidGlassStyle.TINTED -> 0.78f to 0.68f
    }
    val barColors = if (isDark) {
        listOf(
            Color(0xFF12161F).copy(alpha = topAlpha),
            Color(0xFF171B26).copy(alpha = botAlpha),
        )
    } else {
        listOf(
            Color(0xFFFCFBF7).copy(alpha = topAlpha),
            Color(0xFFF4F1E8).copy(alpha = botAlpha),
        )
    }
    val bottomRimBrush = if (useChromatic) {
        Brush.horizontalGradient(
            0f to Color.White.copy(alpha = if (isDark) 0.22f else 0.92f),
            0.35f to Color(0xFF7DD3FC).copy(alpha = if (isDark) 0.24f else 0.55f),
            0.70f to Color(0xFFC084FC).copy(alpha = if (isDark) 0.20f else 0.40f),
            1f to Color.White.copy(alpha = if (isDark) 0.20f else 0.90f),
        )
    } else {
        val c = if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.90f)
        Brush.horizontalGradient(listOf(c, c))
    }
    val shadowAmbient = if (isDark) Color.Black.copy(alpha = 0.34f) else Color(0xFF1C1B18).copy(alpha = 0.08f)

    return this
        .shadow(
            elevation = 6.dp,
            ambientColor = shadowAmbient,
            spotColor = shadowAmbient,
            clip = false,
        )
        .background(brush = Brush.verticalGradient(colors = barColors))
        .drawWithContent {
            drawContent()
            val yPos = size.height - 0.75.dp.toPx()
            drawLine(
                brush = bottomRimBrush,
                start = Offset(0f, yPos),
                end = Offset(size.width, yPos),
                strokeWidth = 1.25.dp.toPx(),
            )
        }
}

@Composable
fun rememberLiquidGlassConfig(): LiquidGlassConfig {
    val context = LocalContext.current
    LaunchedEffect(Unit) { LiquidGlassStore.ensureLoaded(context) }
    val config by LiquidGlassStore.config.collectAsState()
    return config
}

/**
 * 全局统一液态玻璃底部抽屉：
 * - 开启 Liquid Glass 时呈现悬浮 28dp 圆角玻璃卡片 + 光学折射描边 + 透射底色
 * - 关闭时自动回退标准 Material3 底部抽屉样式
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MinisModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    fallbackContainerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    dragHandle: (@Composable () -> Unit)? = { BottomSheetDefaults.DragHandle() },
    content: @Composable ColumnScope.() -> Unit,
) {
    val liquidGlass = rememberLiquidGlassConfig()
    if (liquidGlass.enabled) {
        val glassShape = RoundedCornerShape(28.dp)
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            sheetState = sheetState,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            scrimColor = Color.Black.copy(alpha = 0.22f),
            tonalElevation = 0.dp,
            dragHandle = null,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .ios26LiquidGlass(
                        shape = glassShape,
                        style = liquidGlass.style,
                        elevation = 12.dp,
                        cornerRadiusHint = 28.dp,
                    ),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (dragHandle != null) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = androidx.compose.ui.Alignment.Center,
                        ) {
                            dragHandle()
                        }
                    }
                    content()
                }
            }
        }
    } else {
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            sheetState = sheetState,
            containerColor = fallbackContainerColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            dragHandle = dragHandle,
            content = content,
        )
    }
}
