package com.openminis.app.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openminis.app.agent.SoulIcon

/** Semantic tint entry aligned 1:1 with [SettingsTints]. */
internal data class SoulTintOption(
    val key: String,
    val label: String,
    val color: Color,
)

/** Role glyph entry aligned 1:1 with [SettingsGlyphs] Duotone craftsmanship. */
internal data class SoulRoleBadge(
    val id: String,
    val label: String,
    val defaultTint: String,
    val spec: SettingsGlyphSpec,
)

/** 12-zodiac minimal geometric ceramic avatar entry. */
internal data class SoulZodiacItem(
    val id: String,
    val label: String,
    val enLabel: String,
    val bgTop: Color,
    val bgBottom: Color,
)

internal object SoulAvatarCatalog {

    val tintOptions: List<SoulTintOption> = listOf(
        SoulTintOption("blue", "海蓝", SettingsTints.blue),
        SoulTintOption("indigo", "靛紫", SettingsTints.indigo),
        SoulTintOption("green", "苔绿", SettingsTints.green),
        SoulTintOption("orange", "暖橙", SettingsTints.orange),
        SoulTintOption("teal", "青瓷", SettingsTints.teal),
        SoulTintOption("gray", "石墨", SettingsTints.gray),
    )

    val roleBadges: List<SoulRoleBadge> = listOf(
        SoulRoleBadge("agentBot", "智能体", "indigo", SettingsGlyphs.AgentBot),
        SoulRoleBadge("terminal", "架构代码", "gray", SettingsGlyphs.Terminal),
        SoulRoleBadge("chatDots", "对话伙伴", "green", SettingsGlyphs.ChatDots),
        SoulRoleBadge("memory", "深度推理", "indigo", SettingsGlyphs.Memory),
        SoulRoleBadge("writerPen", "写作编辑", "orange", SettingsGlyphs.WriterPen),
        SoulRoleBadge("scholarBook", "学者导师", "blue", SettingsGlyphs.ScholarBook),
        SoulRoleBadge("compass", "调研探索", "teal", SettingsGlyphs.Compass),
        SoulRoleBadge("palette", "创意设计", "orange", SettingsGlyphs.Palette),
        SoulRoleBadge("bars", "数据分析", "green", SettingsGlyphs.Bars),
        SoulRoleBadge("planner", "效率管家", "blue", SettingsGlyphs.Planner),
        SoulRoleBadge("shieldLock", "安全顾问", "teal", SettingsGlyphs.ShieldLock),
        SoulRoleBadge("layers", "多维规划", "indigo", SettingsGlyphs.Layers),
    )

    val zodiacItems: List<SoulZodiacItem> = listOf(
        SoulZodiacItem("rat", "子鼠", "Rat", Color(0xFF6F8093), Color(0xFF435263)),
        SoulZodiacItem("ox", "丑牛", "Ox", Color(0xFFA6715E), Color(0xFF6F4437)),
        SoulZodiacItem("tiger", "寅虎", "Tiger", Color(0xFFE69535), Color(0xFFB85F1E)),
        SoulZodiacItem("rabbit", "卯兔", "Rabbit", Color(0xFFD48C86), Color(0xFF9E5653)),
        SoulZodiacItem("dragon", "辰龙", "Dragon", Color(0xFF289F7E), Color(0xFF145F50)),
        SoulZodiacItem("snake", "巳蛇", "Snake", Color(0xFF2994A8), Color(0xFF155769)),
        SoulZodiacItem("horse", "午马", "Horse", Color(0xFFC85D47), Color(0xFF8B3325)),
        SoulZodiacItem("goat", "未羊", "Goat", Color(0xFF8B997F), Color(0xFF56634D)),
        SoulZodiacItem("monkey", "申猴", "Monkey", Color(0xFFD6A43C), Color(0xFF9A6D1B)),
        SoulZodiacItem("rooster", "酉鸡", "Rooster", Color(0xFF4B78C9), Color(0xFF284A8C)),
        SoulZodiacItem("dog", "戌狗", "Dog", Color(0xFFB08963), Color(0xFF78573B)),
        SoulZodiacItem("pig", "亥猪", "Pig", Color(0xFFC97D8E), Color(0xFF8F4C5D)),
    )

    fun tintColor(key: String): Color =
        tintOptions.firstOrNull { it.key == key }?.color ?: SettingsTints.indigo

    fun roleById(id: String): SoulRoleBadge? =
        roleBadges.firstOrNull { it.id == id }

    fun zodiacById(id: String): SoulZodiacItem? =
        zodiacItems.firstOrNull { it.id == id }

    /** Human-readable description for icon tokens (used in approval sheets and summaries). */
    fun describeIcon(icon: String): String {
        if (icon.isBlank()) return "官方图标"
        SoulIcon.parseRoleToken(icon)?.let { (id, _) ->
            val role = roleById(id)
            return if (role != null) "${role.label}徽标" else "角色徽标"
        }
        SoulIcon.parseZodiacToken(icon)?.let { id ->
            val zodiac = zodiacById(id)
            return if (zodiac != null) "十二生肖·${zodiac.label}" else "生肖头像"
        }
        if (SoulIcon.isDataUri(icon) || SoulIcon.isSidecarRef(icon)) return "自定义图片"
        return icon
    }
}

/**
 * Renders a built-in Duotone role badge (`role:<id>:<tint>`) or 12-zodiac minimal geometric
 * ceramic avatar (`zodiac:<id>`). Returns true when handled.
 */
@Composable
internal fun SoulBuiltinIconView(
    icon: String,
    sizeDp: Dp,
    knockoutColor: Color = MaterialTheme.colorScheme.surface,
    circular: Boolean = false,
) {
    SoulIcon.parseRoleToken(icon)?.let { (id, tintKey) ->
        val badge = SoulAvatarCatalog.roleById(id) ?: SoulAvatarCatalog.roleBadges.first()
        val tint = SoulAvatarCatalog.tintColor(tintKey)
        Box(
            modifier = Modifier
                .size(sizeDp)
                .then(
                    if (circular) Modifier
                        .clip(CircleShape)
                        .background(tint.copy(alpha = 0.12f))
                    else Modifier,
                ),
            contentAlignment = Alignment.Center,
        ) {
            SettingsGlyphView(
                spec = badge.spec,
                tint = tint,
                size = if (circular) sizeDp * 0.58f else sizeDp,
                knockoutColor = knockoutColor,
            )
        }
        return
    }
    SoulIcon.parseZodiacToken(icon)?.let { id ->
        val item = SoulAvatarCatalog.zodiacById(id) ?: SoulAvatarCatalog.zodiacItems.first()
        ZodiacAvatarView(item = item, sizeDp = sizeDp, circular = circular)
    }
}

/**
 * Modern minimal geometric 12-zodiac avatar drawn cleanly in Compose Canvas (64×64 logical viewport).
 * Matches `previews_final/03b_zodiac_avatars_showcase.png` 1:1.
 */
@Composable
internal fun ZodiacAvatarView(
    item: SoulZodiacItem,
    sizeDp: Dp,
    modifier: Modifier = Modifier,
    circular: Boolean = false,
) {
    val shape = if (circular) CircleShape else RoundedCornerShape(sizeDp * SoulIcon.CORNER_RADIUS_FRACTION)
    Canvas(
        modifier = modifier
            .size(sizeDp)
            .clip(shape)
            .then(
                if (circular) Modifier
                else Modifier.border(0.5.dp, Color.Black.copy(alpha = 0.08f), shape),
            ),
    ) {
        // Warm ceramic subtle diagonal gradient background
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(item.bgTop, item.bgBottom),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            ),
        )
        val scaleFactor = size.width / 64f
        scale(scaleX = scaleFactor, scaleY = scaleFactor, pivot = Offset.Zero) {
            drawZodiacSilhouette(item.id)
        }
    }
}

private val ZODIAC_IVORY = Color(0xFFF7F4EC)

private fun DrawScope.drawZodiacSilhouette(id: String) {
    when (id) {
        "rat" -> drawRat()
        "ox" -> drawOx()
        "tiger" -> drawTiger()
        "rabbit" -> drawRabbit()
        "dragon" -> drawDragon()
        "snake" -> drawSnake()
        "horse" -> drawHorse()
        "goat" -> drawGoat()
        "monkey" -> drawMonkey()
        "rooster" -> drawRooster()
        "dog" -> drawDog()
        "pig" -> drawPig()
        else -> drawDragon()
    }
}

private fun DrawScope.drawRat() {
    drawCircle(ZODIAC_IVORY, 10.5f, Offset(19f, 22f))
    drawCircle(ZODIAC_IVORY, 10.5f, Offset(45f, 22f))
    drawCircle(Color(0xFF5A6B7D).copy(alpha = 0.45f), 5.5f, Offset(19f, 22f))
    drawCircle(Color(0xFF5A6B7D).copy(alpha = 0.45f), 5.5f, Offset(45f, 22f))
    val head = Path().apply {
        moveTo(17f, 31f)
        cubicTo(17f, 22f, 47f, 22f, 47f, 31f)
        cubicTo(47f, 41f, 37f, 49f, 32f, 51f)
        cubicTo(27f, 49f, 17f, 41f, 17f, 31f)
        close()
    }
    drawPath(head, ZODIAC_IVORY)
    val ink = Color(0xFF2A3440)
    drawCircle(ink, 2.2f, Offset(25.5f, 34f))
    drawCircle(ink, 2.2f, Offset(38.5f, 34f))
    drawOval(ink, topLeft = Offset(28.6f, 41.1f), size = Size(6.8f, 4.8f))
    val whisker = ZODIAC_IVORY.copy(alpha = 0.72f)
    drawLine(whisker, Offset(13f, 38f), Offset(21f, 39.5f), 1.8f, StrokeCap.Round)
    drawLine(whisker, Offset(14f, 43f), Offset(21.5f, 42.5f), 1.8f, StrokeCap.Round)
    drawLine(whisker, Offset(51f, 38f), Offset(43f, 39.5f), 1.8f, StrokeCap.Round)
    drawLine(whisker, Offset(50f, 43f), Offset(42.5f, 42.5f), 1.8f, StrokeCap.Round)
}

private fun DrawScope.drawOx() {
    val hornStroke = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val leftHorn = Path().apply {
        moveTo(15f, 24f)
        cubicTo(10f, 17f, 13f, 11f, 19f, 12f)
        cubicTo(17f, 16f, 19f, 19f, 23f, 20f)
    }
    val rightHorn = Path().apply {
        moveTo(49f, 24f)
        cubicTo(54f, 17f, 51f, 11f, 45f, 12f)
        cubicTo(47f, 16f, 45f, 19f, 41f, 20f)
    }
    drawPath(leftHorn, ZODIAC_IVORY, style = hornStroke)
    drawPath(rightHorn, ZODIAC_IVORY, style = hornStroke)
    rotate(-18f, Offset(14.5f, 27.5f)) {
        drawOval(ZODIAC_IVORY.copy(alpha = 0.82f), Offset(9.5f, 24.3f), Size(10f, 6.4f))
    }
    rotate(18f, Offset(49.5f, 27.5f)) {
        drawOval(ZODIAC_IVORY.copy(alpha = 0.82f), Offset(44.5f, 24.3f), Size(10f, 6.4f))
    }
    drawRoundRect(ZODIAC_IVORY, Offset(17f, 20f), Size(30f, 27f), CornerRadius(12f, 12f))
    drawRoundRect(Color(0xFFDFC3B5), Offset(19f, 34.5f), Size(26f, 14.5f), CornerRadius(7.2f, 7.2f))
    drawCircle(Color(0xFF3D241C), 2.1f, Offset(25.5f, 30f))
    drawCircle(Color(0xFF3D241C), 2.1f, Offset(38.5f, 30f))
    drawOval(Color(0xFF5A362B), Offset(24.7f, 39.7f), Size(4.6f, 3.6f))
    drawOval(Color(0xFF5A362B), Offset(34.7f, 39.7f), Size(4.6f, 3.6f))
}

private fun DrawScope.drawTiger() {
    drawCircle(ZODIAC_IVORY, 7f, Offset(18.5f, 19.5f))
    drawCircle(ZODIAC_IVORY, 7f, Offset(45.5f, 19.5f))
    drawCircle(Color(0xFFC46B22).copy(alpha = 0.55f), 3.4f, Offset(18.5f, 19.5f))
    drawCircle(Color(0xFFC46B22).copy(alpha = 0.55f), 3.4f, Offset(45.5f, 19.5f))
    drawRoundRect(ZODIAC_IVORY, Offset(14.5f, 18.5f), Size(35f, 31.5f), CornerRadius(15f, 15f))
    val stripe = Color(0xFFB85F1E)
    drawLine(stripe, Offset(25.5f, 23.2f), Offset(38.5f, 23.2f), 2.0f, StrokeCap.Round)
    drawLine(stripe, Offset(27.5f, 26.8f), Offset(36.5f, 26.8f), 2.0f, StrokeCap.Round)
    drawLine(stripe, Offset(25.8f, 30.4f), Offset(38.2f, 30.4f), 2.0f, StrokeCap.Round)
    drawLine(stripe, Offset(32f, 23.2f), Offset(32f, 30.4f), 2.0f, StrokeCap.Round)
    drawLine(stripe, Offset(15f, 34.5f), Offset(19.5f, 34.5f), 2.1f, StrokeCap.Round)
    drawLine(stripe, Offset(15.8f, 39f), Offset(19.5f, 39f), 2.1f, StrokeCap.Round)
    drawLine(stripe, Offset(49f, 34.5f), Offset(44.5f, 34.5f), 2.1f, StrokeCap.Round)
    drawLine(stripe, Offset(48.2f, 39f), Offset(44.5f, 39f), 2.1f, StrokeCap.Round)
    val ink = Color(0xFF2A1D12)
    drawCircle(ink, 2.1f, Offset(24.8f, 36.2f))
    drawCircle(ink, 2.1f, Offset(39.2f, 36.2f))
    val nose = Path().apply {
        moveTo(29.4f, 41.2f)
        lineTo(34.6f, 41.2f)
        lineTo(32f, 44.2f)
        close()
    }
    drawPath(nose, ink)
    val mouth = Path().apply {
        moveTo(28.2f, 46.2f)
        quadraticTo(32f, 48.4f, 35.8f, 46.2f)
    }
    drawPath(mouth, ink, style = Stroke(1.8f, cap = StrokeCap.Round))
}

private fun DrawScope.drawRabbit() {
    rotate(-7f, Offset(24f, 20f)) {
        drawRoundRect(ZODIAC_IVORY, Offset(20f, 9f), Size(8.5f, 23f), CornerRadius(4.25f, 4.25f))
        drawRoundRect(Color(0xFFC67873).copy(alpha = 0.45f), Offset(22.3f, 12.5f), Size(3.8f, 14f), CornerRadius(1.9f, 1.9f))
    }
    rotate(7f, Offset(40f, 20f)) {
        drawRoundRect(ZODIAC_IVORY, Offset(35.5f, 9f), Size(8.5f, 23f), CornerRadius(4.25f, 4.25f))
        drawRoundRect(Color(0xFFC67873).copy(alpha = 0.45f), Offset(37.9f, 12.5f), Size(3.8f, 14f), CornerRadius(1.9f, 1.9f))
    }
    drawOval(ZODIAC_IVORY, Offset(15.5f, 27f), Size(33f, 27f))
    val ink = Color(0xFF3D2220)
    drawCircle(ink, 2.1f, Offset(25.5f, 39f))
    drawCircle(ink, 2.1f, Offset(38.5f, 39f))
    drawOval(Color(0xFFB56561), Offset(29.6f, 41.5f), Size(4.8f, 3.4f))
    val mouth = Path().apply {
        moveTo(29.2f, 46.5f)
        quadraticTo(32f, 48.6f, 34.8f, 46.5f)
    }
    drawPath(mouth, ink, style = Stroke(1.6f, cap = StrokeCap.Round))
}

private fun DrawScope.drawDragon() {
    val horn = Path().apply {
        moveTo(35f, 20f)
        cubicTo(39f, 14f, 46f, 11f, 51f, 12f)
    }
    drawPath(horn, ZODIAC_IVORY.copy(alpha = 0.9f), style = Stroke(3.2f, cap = StrokeCap.Round))
    drawLine(ZODIAC_IVORY.copy(alpha = 0.9f), Offset(42f, 15f), Offset(45f, 19f), 3.2f, StrokeCap.Round)
    val mane = Path().apply {
        moveTo(38f, 24f)
        cubicTo(47f, 25f, 51f, 33f, 47f, 42f)
        cubicTo(45f, 47f, 40f, 50f, 34f, 51f)
        lineTo(34f, 36f)
        close()
    }
    drawPath(mane, ZODIAC_IVORY.copy(alpha = 0.42f))
    val head = Path().apply {
        moveTo(24f, 51f)
        lineTo(26f, 37f)
        lineTo(15f, 35.5f)
        cubicTo(12.5f, 35f, 12f, 31.5f, 14f, 29.5f)
        lineTo(20f, 25f)
        cubicTo(22f, 21f, 27f, 18.5f, 33f, 19.5f)
        cubicTo(39f, 20.5f, 42f, 26f, 40.5f, 34f)
        lineTo(38f, 51f)
        close()
    }
    drawPath(head, ZODIAC_IVORY)
    val deep = Color(0xFF145F50)
    drawLine(deep, Offset(24.5f, 26.5f), Offset(30f, 28f), 2.1f, StrokeCap.Round)
    drawCircle(deep, 2.0f, Offset(26.5f, 29.5f))
    val w1 = Path().apply {
        moveTo(16.5f, 35f)
        cubicTo(12f, 39f, 12f, 45f, 17f, 47.5f)
    }
    val w2 = Path().apply {
        moveTo(20.5f, 36.5f)
        cubicTo(17.5f, 41f, 18.5f, 45.5f, 22f, 47f)
    }
    drawPath(w1, ZODIAC_IVORY.copy(alpha = 0.88f), style = Stroke(2.1f, cap = StrokeCap.Round))
    drawPath(w2, ZODIAC_IVORY.copy(alpha = 0.65f), style = Stroke(1.7f, cap = StrokeCap.Round))
}

private fun DrawScope.drawSnake() {
    val body = Path().apply {
        moveTo(22f, 48f)
        lineTo(42f, 48f)
        cubicTo(48f, 48f, 48f, 39f, 41f, 39f)
        lineTo(23f, 39f)
        cubicTo(16f, 39f, 16f, 30f, 23f, 30f)
        lineTo(34f, 30f)
        cubicTo(39f, 30f, 41f, 25f, 38f, 20f)
    }
    drawPath(body, ZODIAC_IVORY.copy(alpha = 0.88f), style = Stroke(6.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawOval(ZODIAC_IVORY, Offset(23.5f, 12.3f), Size(19f, 14.4f))
    drawCircle(Color(0xFF155769), 1.9f, Offset(30f, 18.5f))
    val tongue = ZODIAC_IVORY.copy(alpha = 0.85f)
    drawLine(tongue, Offset(23.5f, 19.5f), Offset(18.5f, 19.5f), 1.6f, StrokeCap.Round)
    drawLine(tongue, Offset(18.5f, 19.5f), Offset(16f, 17.2f), 1.6f, StrokeCap.Round)
    drawLine(tongue, Offset(18.5f, 19.5f), Offset(16f, 21.8f), 1.6f, StrokeCap.Round)
}

private fun DrawScope.drawHorse() {
    val mane = Path().apply {
        moveTo(35f, 16f)
        cubicTo(44f, 18f, 49f, 27f, 48f, 40f)
        cubicTo(48f, 44f, 45f, 47f, 41f, 48f)
        lineTo(36f, 32f)
        close()
    }
    drawPath(mane, ZODIAC_IVORY.copy(alpha = 0.45f))
    val head = Path().apply {
        moveTo(28f, 13f)
        lineTo(33f, 20f)
        cubicTo(39f, 22f, 43f, 29f, 42f, 40f)
        lineTo(41f, 51f)
        lineTo(27f, 51f)
        lineTo(27f, 36f)
        lineTo(17f, 39f)
        cubicTo(14f, 39.8f, 12.5f, 36.8f, 14f, 34f)
        lineTo(21f, 21f)
        lineTo(23f, 13f)
        cubicTo(24f, 11f, 27f, 11f, 28f, 13f)
        close()
    }
    drawPath(head, ZODIAC_IVORY)
    val ink = Color(0xFF632218)
    drawCircle(ink, 2.1f, Offset(26.5f, 25.5f))
    drawCircle(ink.copy(alpha = 0.65f), 1.4f, Offset(17.5f, 34.8f))
}

private fun DrawScope.drawGoat() {
    val hornStroke = Stroke(4f, cap = StrokeCap.Round)
    val lh = Path().apply {
        moveTo(23f, 22f)
        cubicTo(16f, 14f, 9f, 18f, 11f, 26f)
        cubicTo(12.2f, 30f, 16f, 30f, 17f, 27f)
    }
    val rh = Path().apply {
        moveTo(41f, 22f)
        cubicTo(48f, 14f, 55f, 18f, 53f, 26f)
        cubicTo(51.8f, 30f, 48f, 30f, 47f, 27f)
    }
    drawPath(lh, ZODIAC_IVORY, style = hornStroke)
    drawPath(rh, ZODIAC_IVORY, style = hornStroke)
    val face = Path().apply {
        moveTo(20f, 26f)
        cubicTo(20f, 19f, 44f, 19f, 44f, 26f)
        lineTo(41f, 42f)
        cubicTo(40f, 46.5f, 36f, 49f, 32f, 49f)
        cubicTo(28f, 49f, 24f, 46.5f, 23f, 42f)
        close()
    }
    drawPath(face, ZODIAC_IVORY)
    val beard = Path().apply {
        moveTo(29f, 48f)
        lineTo(32f, 53f)
        lineTo(35f, 48f)
        close()
    }
    drawPath(beard, ZODIAC_IVORY.copy(alpha = 0.8f))
    val ink = Color(0xFF3B4534)
    drawCircle(ink, 2.1f, Offset(26.5f, 33f))
    drawCircle(ink, 2.1f, Offset(37.5f, 33f))
    val nose = Path().apply {
        moveTo(29.5f, 41.5f)
        lineTo(32f, 43.8f)
        lineTo(34.5f, 41.5f)
    }
    drawPath(nose, ink, style = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawMonkey() {
    drawCircle(ZODIAC_IVORY, 6.5f, Offset(14.5f, 32f))
    drawCircle(ZODIAC_IVORY, 6.5f, Offset(49.5f, 32f))
    drawCircle(Color(0xFFB58324).copy(alpha = 0.5f), 3.2f, Offset(14.5f, 32f))
    drawCircle(Color(0xFFB58324).copy(alpha = 0.5f), 3.2f, Offset(49.5f, 32f))
    drawCircle(ZODIAC_IVORY, 16.5f, Offset(32f, 32.5f))
    val heartFace = Path().apply {
        moveTo(25.5f, 23.5f)
        cubicTo(21f, 23.5f, 19f, 27.5f, 20.5f, 31.5f)
        cubicTo(19.5f, 36.5f, 24f, 44.5f, 32f, 44.5f)
        cubicTo(40f, 44.5f, 44.5f, 36.5f, 43.5f, 31.5f)
        cubicTo(45f, 27.5f, 43f, 23.5f, 38.5f, 23.5f)
        cubicTo(35.5f, 23.5f, 33.4f, 25.4f, 32f, 27.2f)
        cubicTo(30.6f, 25.4f, 28.5f, 23.5f, 25.5f, 23.5f)
        close()
    }
    drawPath(heartFace, Color(0xFFEFE0C2))
    val ink = Color(0xFF4A320A)
    drawCircle(ink, 2.2f, Offset(26.5f, 31.5f))
    drawCircle(ink, 2.2f, Offset(37.5f, 31.5f))
    val smile = Path().apply {
        moveTo(28f, 38.8f)
        quadraticTo(32f, 41.6f, 36f, 38.8f)
    }
    drawPath(smile, ink, style = Stroke(1.9f, cap = StrokeCap.Round))
}

private fun DrawScope.drawRooster() {
    val comb = Path().apply {
        moveTo(24f, 22f)
        cubicTo(22f, 15f, 27f, 12f, 30f, 16f)
        cubicTo(31.5f, 11f, 38f, 11f, 38.5f, 17f)
        cubicTo(42f, 15f, 46f, 19f, 42f, 24f)
        close()
    }
    drawPath(comb, Color(0xFFF08A4B))
    val beak = Path().apply {
        moveTo(19f, 31f)
        lineTo(11.5f, 34.5f)
        lineTo(19f, 38f)
        close()
    }
    drawPath(beak, Color(0xFFF2C14E))
    drawCircle(ZODIAC_IVORY, 14.5f, Offset(33f, 34f))
    val wattle = Path().apply {
        moveTo(24f, 44f)
        cubicTo(24f, 49f, 30f, 51f, 32f, 46f)
        close()
    }
    drawPath(wattle, Color(0xFFF08A4B).copy(alpha = 0.9f))
    drawCircle(Color(0xFF1E3563), 2.3f, Offset(27.5f, 32f))
    drawArc(
        color = Color(0xFF4B78C9).copy(alpha = 0.45f),
        startAngle = -90f,
        sweepAngle = 90f,
        useCenter = false,
        topLeft = Offset(29f, 32f),
        size = Size(12f, 12f),
        style = Stroke(2.2f, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawDog() {
    rotate(14f, Offset(17f, 31f)) {
        drawRoundRect(Color(0xFFE6D8C3), Offset(12f, 21f), Size(10.5f, 21f), CornerRadius(5.2f, 5.2f))
    }
    rotate(-14f, Offset(47f, 31f)) {
        drawRoundRect(Color(0xFFE6D8C3), Offset(41.5f, 21f), Size(10.5f, 21f), CornerRadius(5.2f, 5.2f))
    }
    drawRoundRect(ZODIAC_IVORY, Offset(17.5f, 18.5f), Size(29f, 30.5f), CornerRadius(13.5f, 13.5f))
    val ink = Color(0xFF3B291A)
    drawCircle(ink, 2.2f, Offset(26f, 31.5f))
    drawCircle(ink, 2.2f, Offset(38f, 31.5f))
    drawOval(ink, Offset(27.8f, 35.2f), Size(8.4f, 6f))
    val mouth = Path().apply {
        moveTo(27.5f, 43.2f)
        quadraticTo(32f, 45.8f, 36.5f, 43.2f)
    }
    drawPath(mouth, ink, style = Stroke(1.8f, cap = StrokeCap.Round))
}

private fun DrawScope.drawPig() {
    val le = Path().apply {
        moveTo(15f, 26f)
        cubicTo(12f, 17f, 19f, 13f, 25f, 18f)
        close()
    }
    val re = Path().apply {
        moveTo(49f, 26f)
        cubicTo(52f, 17f, 45f, 13f, 39f, 18f)
        close()
    }
    drawPath(le, ZODIAC_IVORY)
    drawPath(re, ZODIAC_IVORY)
    drawOval(ZODIAC_IVORY, Offset(15f, 19.8f), Size(34f, 30.4f))
    drawCircle(Color(0xFF47222B), 2.1f, Offset(24.5f, 30.5f))
    drawCircle(Color(0xFF47222B), 2.1f, Offset(39.5f, 30.5f))
    drawOval(Color(0xFFE8BDC7), Offset(23.8f, 33.4f), Size(16.4f, 11.6f))
    drawOval(Color(0xFF6E3543), Offset(27.3f, 36.8f), Size(3.4f, 4.8f))
    drawOval(Color(0xFF6E3543), Offset(33.3f, 36.8f), Size(3.4f, 4.8f))
}
