package com.openminis.app.ui.sessions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image

/**
 * 32 个会话分类的双层精工矢量图标：
 * 采用与 OpenMinis 奶油纸感主题一致的四组大地色系（暖陶土 / 深海靛 / 鼠尾草 / 温润琥珀），
 * 由深墨主轮廓 (#1E1C19) + 主题点缀色 + 半透明微填色构成。
 */
internal data class DuotoneCategorySpec(
    val primaryPath: String,
    val accentPath: String,
    val accentColor: Color,
)

private val Terracotta = Color(0xFFC96442)
private val SlateBlue = Color(0xFF3D639D)
private val SageGreen = Color(0xFF2E8B57)
private val WarmAmber = Color(0xFFB87A28)
private val InkStroke = Color(0xFF1E1C19)
private val BadgeSurface = Color(0xFFFAF8F4)
private val BadgeBorder = Color(0xFFE5DFD3)

private val CategorySpecMap: Map<String, DuotoneCategorySpec> = mapOf(
    // ── 创作与开发：暖陶土 Terracotta ──
    "code" to DuotoneCategorySpec(
        primaryPath = "M8 7L3 12l5 5M16 7l5 5-5 5",
        accentPath = "M13.5 5l-3 14",
        accentColor = Terracotta,
    ),
    "writing" to DuotoneCategorySpec(
        primaryPath = "M6 3h12a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z",
        accentPath = "M8 8h8M8 12h8M8 16h5M16 16l2 2",
        accentColor = Terracotta,
    ),
    "creative" to DuotoneCategorySpec(
        primaryPath = "M12 2a10 10 0 1 0 0 20c1.4 0 2.2-.9 2.2-2 0-.6-.2-1.1-.6-1.5-.4-.4-.6-.9-.6-1.5 0-1.1.9-2 2-2h2.3A4.7 4.7 0 0 0 22 10.3C22 5.7 17.5 2 12 2z",
        accentPath = "M7.5 11a1.2 1.2 0 1 1 0-2.4 1.2 1.2 0 0 1 0 2.4zm4-2.5a1.2 1.2 0 1 1 0-2.4 1.2 1.2 0 0 1 0 2.4zm4.5 2.5a1.2 1.2 0 1 1 0-2.4 1.2 1.2 0 0 1 0 2.4z",
        accentColor = Terracotta,
    ),
    "design" to DuotoneCategorySpec(
        primaryPath = "M4 4h7v7H4zM13 4h7v7h-7zM4 13h7v7H4z",
        accentPath = "M16.5 13a3.5 3.5 0 1 0 0 7 3.5 3.5 0 0 0 0-7z",
        accentColor = Terracotta,
    ),
    "image" to DuotoneCategorySpec(
        primaryPath = "M3 5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5z",
        accentPath = "M8.5 10a1.6 1.6 0 1 0 0-3.2 1.6 1.6 0 0 0 0 3.2zM4 18l5.5-5.5 3.8 3.8 2.7-2.7L20 18z",
        accentColor = Terracotta,
    ),
    "video" to DuotoneCategorySpec(
        primaryPath = "M3 6a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6z",
        accentPath = "M10 8.5l6 3.5-6 3.5z",
        accentColor = Terracotta,
    ),
    "audio" to DuotoneCategorySpec(
        primaryPath = "M12 3v18M8 7v10M16 7v10",
        accentPath = "M4 10v4M20 10v4",
        accentColor = Terracotta,
    ),
    "research" to DuotoneCategorySpec(
        primaryPath = "M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20z",
        accentPath = "M15.5 8.5l-2.3 5.2-5.2 2.3 2.3-5.2z",
        accentColor = Terracotta,
    ),

    // ── 日常与计算：深海靛蓝 Slate Blue ──
    "analysis" to DuotoneCategorySpec(
        primaryPath = "M4 13h4v7H4zM10 5h4v15h-4zM16 9h4v11h-4z",
        accentPath = "M3 20h18",
        accentColor = SlateBlue,
    ),
    "data" to DuotoneCategorySpec(
        primaryPath = "M12 3c4.4 0 8 1.3 8 3v12c0 1.7-3.6 3-8 3s-8-1.3-8-3V6c0-1.7 3.6-3 8-3z",
        accentPath = "M4 10c0 1.7 3.6 3 8 3s8-1.3 8-3M4 14.5c0 1.7 3.6 3 8 3s8-1.3 8-3",
        accentColor = SlateBlue,
    ),
    "chat" to DuotoneCategorySpec(
        primaryPath = "M4 5a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H9l-5 4V5z",
        accentPath = "M8.5 10h.01M12 10h.01M15.5 10h.01",
        accentColor = SlateBlue,
    ),
    "math" to DuotoneCategorySpec(
        primaryPath = "M5 4h14v16H5z",
        accentPath = "M8 8h8M8 12h2M13 12h3M8 16h2M13 16h3",
        accentColor = SlateBlue,
    ),
    "translation" to DuotoneCategorySpec(
        primaryPath = "M4 6h9M8.5 4v2M6 6c0 4 2.5 7 6 8.5M11 6c-.5 3.5-2.5 6.5-5.5 8.5",
        accentPath = "M14 19l3.5-9 3.5 9M15 16.5h5",
        accentColor = SlateBlue,
    ),
    "automation" to DuotoneCategorySpec(
        primaryPath = "M3 6h5v5H3zM16 3h5v5h-5zM16 15h5v5h-5z",
        accentPath = "M8 8.5h4V5.5h4M12 8.5v9h4",
        accentColor = SlateBlue,
    ),
    "education" to DuotoneCategorySpec(
        primaryPath = "M12 5c-2.5-1.5-6-1.5-8.5 0v14c2.5-1.5 6-1.5 8.5 0 2.5-1.5 6-1.5 8.5 0V5c-2.5-1.5-6-1.5-8.5 0z",
        accentPath = "M12 5v14",
        accentColor = SlateBlue,
    ),
    "finance" to DuotoneCategorySpec(
        primaryPath = "M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20z",
        accentPath = "M9 8l3 4 3-4M12 12v6M8.5 13.5h7M8.5 16h7",
        accentColor = SlateBlue,
    ),

    // ── 生活与健康：鼠尾草绿 Sage Green ──
    "legal" to DuotoneCategorySpec(
        primaryPath = "M12 3v18M7 21h10M4 7h16",
        accentPath = "M4 7l-2 6h4l-2-6zm16 0l-2 6h4l-2-6z",
        accentColor = SageGreen,
    ),
    "medical" to DuotoneCategorySpec(
        primaryPath = "M9 3h6v6h6v6h-6v6H9v-6H3V9h6V3z",
        accentPath = "M12 8v8M8 12h8",
        accentColor = SageGreen,
    ),
    "health" to DuotoneCategorySpec(
        primaryPath = "M12 20.5S3.5 15 3.5 9.2A4.7 4.7 0 0 1 12 6.4a4.7 4.7 0 0 1 8.5 2.8C20.5 15 12 20.5 12 20.5z",
        accentPath = "M7.5 12h2l1.5-3 2 5 1.5-2h2",
        accentColor = SageGreen,
    ),
    "travel" to DuotoneCategorySpec(
        primaryPath = "M21 3L10 14M21 3l-7 18-4-7-7-4 18-7z",
        accentPath = "M10 14l-3 3",
        accentColor = SageGreen,
    ),
    "food" to DuotoneCategorySpec(
        primaryPath = "M7 3v7a3 3 0 0 0 6 0V3M10 3v18",
        accentPath = "M17 3v18M17 3a4 4 0 0 1 0 8",
        accentColor = SageGreen,
    ),
    "fitness" to DuotoneCategorySpec(
        primaryPath = "M6 7v10M18 7v10M3 9v6M21 9v6",
        accentPath = "M6 12h12",
        accentColor = SageGreen,
    ),
    "shopping" to DuotoneCategorySpec(
        primaryPath = "M5 7h14l-1.5 13h-11L5 7z",
        accentPath = "M9 7V5a3 3 0 0 1 6 0v2",
        accentColor = SageGreen,
    ),
    "home" to DuotoneCategorySpec(
        primaryPath = "M3 10.5L12 3l9 7.5V20a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1v-9.5z",
        accentPath = "M9 21v-7h6v7",
        accentColor = SageGreen,
    ),

    // ── 工作与效率：温润琥珀 Warm Amber ──
    "pet" to DuotoneCategorySpec(
        primaryPath = "M12 13.5c-2.5 0-4.5 2-4.5 4.2 0 1.3 1 2.3 2.5 2.3h4c1.5 0 2.5-1 2.5-2.3 0-2.2-2-4.2-4.5-4.2z",
        accentPath = "M7.5 10a1.4 1.4 0 1 1 0-2.8 1.4 1.4 0 0 1 0 2.8zm9 0a1.4 1.4 0 1 1 0-2.8 1.4 1.4 0 0 1 0 2.8zM10.5 7.5a1.4 1.4 0 1 1 0-2.8 1.4 1.4 0 0 1 0 2.8zm3 0a1.4 1.4 0 1 1 0-2.8 1.4 1.4 0 0 1 0 2.8z",
        accentColor = WarmAmber,
    ),
    "work" to DuotoneCategorySpec(
        primaryPath = "M3 7a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7z",
        accentPath = "M9 5V4a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v1M3 12h18",
        accentColor = WarmAmber,
    ),
    "mail" to DuotoneCategorySpec(
        primaryPath = "M3 6a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6z",
        accentPath = "M3 6l9 7 9-7",
        accentColor = WarmAmber,
    ),
    "social" to DuotoneCategorySpec(
        primaryPath = "M9 11a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7zm6.5 1a2.8 2.8 0 1 0 0-5.6 2.8 2.8 0 0 0 0 5.6z",
        accentPath = "M3 20a6 6 0 0 1 12 0M15 19a4.5 4.5 0 0 1 6 0",
        accentColor = WarmAmber,
    ),
    "productivity" to DuotoneCategorySpec(
        primaryPath = "M12 3a9 9 0 1 0 9 9",
        accentPath = "M12 7v5l3.5 2M19 3l2 2",
        accentColor = WarmAmber,
    ),
    "support" to DuotoneCategorySpec(
        primaryPath = "M12 3a9 9 0 0 0-9 9v3a3 3 0 0 0 3 3h1v-6H5a7 7 0 0 1 14 0h-2v6h1a3 3 0 0 0 3-3v-3a9 9 0 0 0-9-9z",
        accentPath = "M12 19v2",
        accentColor = WarmAmber,
    ),
    "checklist" to DuotoneCategorySpec(
        primaryPath = "M9 6h11M9 12h11M9 18h11",
        accentPath = "M4 6l1.5 1.5L7.5 5M4 12l1.5 1.5L7.5 11M4 18l1.5 1.5L7.5 17",
        accentColor = WarmAmber,
    ),
    "other" to DuotoneCategorySpec(
        primaryPath = "M12 2l8.5 5v10L12 22l-8.5-5V7L12 2z",
        accentPath = "M12 12l8.5-5M12 12v10M12 12L3.5 7",
        accentColor = Terracotta,
    ),
)

private val VectorCache = mutableMapOf<String, ImageVector>()

internal fun sessionCategoryAccentColor(category: String?): Color =
    CategorySpecMap[category?.lowercase()]?.accentColor ?: Terracotta

internal fun sessionCategoryDuotoneVector(category: String?): ImageVector {
    val key = category?.lowercase().orEmpty().ifEmpty { "chat" }
    return VectorCache.getOrPut(key) {
        val spec = CategorySpecMap[key] ?: CategorySpecMap.getValue("chat")
        ImageVector.Builder(
            name = "SessionCat_$key",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = addPathNodes(spec.primaryPath),
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(spec.accentColor.copy(alpha = 0.16f)),
                stroke = SolidColor(InkStroke),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            if (spec.accentPath.isNotEmpty()) {
                addPath(
                    pathData = addPathNodes(spec.accentPath),
                    pathFillType = PathFillType.NonZero,
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(spec.accentColor),
                    strokeLineWidth = 2.0f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()
    }
}

@Composable
internal fun SessionCategoryBadge(
    category: String?,
    boxSize: Dp = 36.dp,
    iconSize: Dp = 20.dp,
    cornerRadius: Dp = 11.dp,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(boxSize)
            .clip(shape)
            .background(BadgeSurface)
            .border(0.75.dp, BadgeBorder, shape),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            imageVector = sessionCategoryDuotoneVector(category),
            contentDescription = null,
            modifier = Modifier.size(iconSize),
        )
    }
}
