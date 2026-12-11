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
import androidx.compose.runtime.ReadOnlyComposable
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
import com.openminis.app.ui.settings.getAppearancePrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

const val KEY_LIQUID_GLASS_ENABLED = "appearance.liquid_glass_enabled"
const val KEY_LIQUID_GLASS_STYLE = "appearance.liquid_glass_style"

enum class LiquidGlassStyle(
    val code: Int,
    val labelZh: String,
    val labelEn: String,
) {
    CLEAR(0, "通透", "Clear"),
    LIQUID(1, "标准", "Liquid"),
    TINTED(2, "凝霜", "Tinted");

    companion object {
        fun fromCode(code: Int): LiquidGlassStyle =
            entries.firstOrNull { it.code == code } ?: LIQUID
    }
}

data class LiquidGlassConfig(
    val enabled: Boolean = true,
    val style: LiquidGlassStyle = LiquidGlassStyle.LIQUID,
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
            _config.value = LiquidGlassConfig(
                enabled = prefs.getBoolean(KEY_LIQUID_GLASS_ENABLED, true),
                style = LiquidGlassStyle.fromCode(prefs.getInt(KEY_LIQUID_GLASS_STYLE, LiquidGlassStyle.LIQUID.code)),
            )
            loaded = true
        }
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        getAppearancePrefs(context).edit().putBoolean(KEY_LIQUID_GLASS_ENABLED, enabled).apply()
        _config.value = _config.value.copy(enabled = enabled)
    }

    fun setStyle(context: Context, style: LiquidGlassStyle) {
        ensureLoaded(context)
        getAppearancePrefs(context).edit().putInt(KEY_LIQUID_GLASS_STYLE, style.code).apply()
        _config.value = _config.value.copy(style = style)
    }
}

/**
 * iOS 26 版「Liquid Glass」液态玻璃光学材质修饰器：
 * - 多段流体渐变透射底色（Clear / Liquid / Tinted 三档通透度）
 * - 左上 145° 锐利镜面高光描边 + 底部微弱折射暗边
 * - 柔和悬浮景深投影
 */
@Composable
fun Modifier.ios26LiquidGlass(
    shape: Shape,
    style: LiquidGlassStyle = LiquidGlassStyle.LIQUID,
    elevation: Dp = 8.dp,
    cornerRadiusHint: Dp = 24.dp,
    isDark: Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f,
): Modifier {
    val (topAlpha, midAlpha, botAlpha) = when (style) {
        LiquidGlassStyle.CLEAR -> Triple(0.58f, 0.36f, 0.50f)
        LiquidGlassStyle.LIQUID -> Triple(0.74f, 0.54f, 0.68f)
        LiquidGlassStyle.TINTED -> Triple(0.88f, 0.78f, 0.85f)
    }

    val surfaceColors = if (isDark) {
        listOf(
            Color(0xFF2D2B27).copy(alpha = topAlpha),
            Color(0xFF23211E).copy(alpha = midAlpha),
            Color(0xFF2A2824).copy(alpha = botAlpha),
        )
    } else {
        listOf(
            Color(0xFFFFFFFF).copy(alpha = topAlpha),
            Color(0xFFFAF8F4).copy(alpha = midAlpha),
            Color(0xFFF4F0E8).copy(alpha = botAlpha),
        )
    }

    val outerRimBrush = if (isDark) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.28f),
                Color.White.copy(alpha = 0.08f),
                Color.Black.copy(alpha = 0.25f),
            ),
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.96f),
                Color.White.copy(alpha = 0.62f),
                Color(0xFF1C1B18).copy(alpha = 0.08f),
            ),
        )
    }

    val innerSpecColor = if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.88f)
    val shadowAmbient = if (isDark) Color.Black.copy(alpha = 0.36f) else Color(0xFF1C1B18).copy(alpha = 0.12f)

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
            brush = Brush.verticalGradient(
                colors = surfaceColors,
            ),
        )
        .border(width = 1.dp, brush = outerRimBrush, shape = shape)
        .drawWithContent {
            drawContent()
            // 内部光学折射高光边缘（Liquid Glass Specular Rim）
            val strokePx = 1.dp.toPx()
            val radiusPx = cornerRadiusHint.toPx().coerceAtMost(size.minDimension / 2f)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        innerSpecColor,
                        Color.Transparent,
                        if (isDark) Color.Black.copy(alpha = 0.15f) else Color(0xFF1C1B18).copy(alpha = 0.04f),
                    ),
                ),
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(width = strokePx),
            )
        }
}

/**
 * 适用于顶部全宽导航栏的 iOS 26 液态玻璃表面：保留原全宽结构，提供流体透射底色与底部光学折射高光边。
 */
@Composable
fun Modifier.ios26LiquidGlassBar(
    style: LiquidGlassStyle = LiquidGlassStyle.LIQUID,
    isDark: Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f,
): Modifier {
    val (topAlpha, botAlpha) = when (style) {
        LiquidGlassStyle.CLEAR -> 0.62f to 0.44f
        LiquidGlassStyle.LIQUID -> 0.78f to 0.60f
        LiquidGlassStyle.TINTED -> 0.90f to 0.80f
    }
    val barColors = if (isDark) {
        listOf(
            Color(0xFF282623).copy(alpha = topAlpha),
            Color(0xFF1E1D1B).copy(alpha = botAlpha),
        )
    } else {
        listOf(
            Color(0xFFFAF8F4).copy(alpha = topAlpha),
            Color(0xFFF3EFE6).copy(alpha = botAlpha),
        )
    }
    val bottomRimColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.85f)
    val shadowAmbient = if (isDark) Color.Black.copy(alpha = 0.28f) else Color(0xFF1C1B18).copy(alpha = 0.06f)

    return this
        .shadow(
            elevation = 4.dp,
            ambientColor = shadowAmbient,
            spotColor = shadowAmbient,
            clip = false,
        )
        .background(brush = Brush.verticalGradient(colors = barColors))
        .drawWithContent {
            drawContent()
            drawLine(
                color = bottomRimColor,
                start = Offset(0f, size.height - 0.75.dp.toPx()),
                end = Offset(size.width, size.height - 0.75.dp.toPx()),
                strokeWidth = 1.dp.toPx(),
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
