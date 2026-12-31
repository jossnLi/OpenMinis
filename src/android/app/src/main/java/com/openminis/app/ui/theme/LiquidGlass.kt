package com.openminis.app.ui.theme

import android.content.Context
import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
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
import androidx.compose.ui.window.DialogWindowProvider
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
        LiquidGlassStyle.CLEAR -> if (isDark) Triple(0.56f, 0.50f, 0.54f) else Triple(0.80f, 0.76f, 0.78f)
        LiquidGlassStyle.LIQUID -> if (isDark) Triple(0.68f, 0.62f, 0.66f) else Triple(0.86f, 0.82f, 0.84f)
        LiquidGlassStyle.TINTED -> if (isDark) Triple(0.80f, 0.76f, 0.78f) else Triple(0.92f, 0.90f, 0.91f)
    }.let { (t, m, b) ->
        if (useGuard) {
            val floorBoost = 0.06f
            Triple((t + floorBoost).coerceAtMost(0.94f), (m + floorBoost).coerceAtMost(0.92f), (b + floorBoost).coerceAtMost(0.93f))
        } else {
            Triple(t, m, b)
        }
    }

    val surfaceColors = if (isDark) {
        listOf(
            Color(0xFF1A1D24).copy(alpha = topAlpha),
            Color(0xFF161920).copy(alpha = midAlpha),
            Color(0xFF181B22).copy(alpha = botAlpha),
        )
    } else {
        listOf(
            Color(0xFFFAF9F5).copy(alpha = topAlpha),
            Color(0xFFF8F6F1).copy(alpha = midAlpha),
            Color(0xFFF6F4EE).copy(alpha = botAlpha),
        )
    }

    val innerTopGlow = if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.65f)
    val shadowAmbient = if (isDark) Color.Black.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.04f)
    val effectiveElevation = if (isDark) elevation.coerceAtMost(8.dp) else 0.dp

    return this
        .then(
            if (effectiveElevation > 0.dp) {
                Modifier.shadow(
                    elevation = effectiveElevation,
                    shape = shape,
                    ambientColor = shadowAmbient,
                    spotColor = shadowAmbient,
                    clip = false,
                )
            } else {
                Modifier
            },
        )
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(colors = surfaceColors),
        )
        .then(
            if (useChromatic && isDark) {
                Modifier.border(
                    width = 0.6.dp,
                    brush = Brush.linearGradient(
                        0f to Color.White.copy(alpha = 0.24f),
                        0.4f to Color(0xFF7DD3FC).copy(alpha = 0.14f),
                        1f to Color.White.copy(alpha = 0.10f),
                    ),
                    shape = shape,
                )
            } else {
                Modifier
            },
        )
        .drawWithContent {
            drawContent()
            // 仅绘制极其柔和的顶部纯白微高光弧线，彻底去除深色描边与灰黑外框
            val strokePx = 0.85.dp.toPx()
            val radiusPx = cornerRadiusHint.toPx().coerceAtMost(size.minDimension / 2f)
            drawRoundRect(
                brush = Brush.linearGradient(
                    0f to innerTopGlow,
                    0.35f to Color.Transparent,
                    1f to Color.Transparent,
                ),
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(width = strokePx),
            )
        }
}

/**
 * 适用于顶部全宽导航栏的 iOS 26 液态玻璃表面：零投影黑线，提供纯净流体透射底色。
 */
@Composable
fun Modifier.ios26LiquidGlassBar(
    style: LiquidGlassStyle = LiquidGlassStyle.LIQUID,
    isDark: Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f,
): Modifier {
    val config = rememberLiquidGlassConfig()
    val useChromatic = config.chromaticEnabled
    val (topAlpha, botAlpha) = when (style) {
        LiquidGlassStyle.CLEAR -> if (isDark) 0.54f to 0.44f else 0.70f to 0.62f
        LiquidGlassStyle.LIQUID -> if (isDark) 0.68f to 0.58f else 0.80f to 0.72f
        LiquidGlassStyle.TINTED -> 0.88f to 0.82f
    }
    val barColors = if (isDark) {
        listOf(
            Color(0xFF12161F).copy(alpha = topAlpha),
            Color(0xFF171B26).copy(alpha = botAlpha),
        )
    } else {
        listOf(
            Color(0xFFFAF9F5).copy(alpha = topAlpha),
            Color(0xFFF6F4EE).copy(alpha = botAlpha),
        )
    }
    val bottomRimBrush = if (useChromatic) {
        Brush.horizontalGradient(
            0f to Color.White.copy(alpha = if (isDark) 0.14f else 0.65f),
            0.35f to Color(0xFF7DD3FC).copy(alpha = if (isDark) 0.14f else 0.25f),
            0.70f to Color(0xFFC084FC).copy(alpha = if (isDark) 0.12f else 0.18f),
            1f to Color.White.copy(alpha = if (isDark) 0.12f else 0.60f),
        )
    } else {
        val c = if (isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.55f)
        Brush.horizontalGradient(listOf(c, c))
    }

    return this
        .background(brush = Brush.verticalGradient(colors = barColors))
        .drawWithContent {
            drawContent()
            val yPos = size.height - 0.5.dp.toPx()
            drawLine(
                brush = bottomRimBrush,
                start = Offset(0f, yPos),
                end = Offset(size.width, yPos),
                strokeWidth = 0.75.dp.toPx(),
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
        val topRoundedShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            sheetState = sheetState,
            shape = topRoundedShape,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            scrimColor = Color.Black.copy(alpha = 0.24f),
            tonalElevation = 0.dp,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
            dragHandle = null,
        ) {
            val sheetView = LocalView.current
            SideEffect {
                runCatching {
                    val window = (sheetView.parent as? DialogWindowProvider)?.window ?: return@SideEffect
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                        window.attributes = window.attributes.apply {
                            blurBehindRadius = 48
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .ios26LiquidGlass(
                        shape = topRoundedShape,
                        style = liquidGlass.style,
                        elevation = 0.dp,
                        cornerRadiusHint = 28.dp,
                    )
                    .navigationBarsPadding(),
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
