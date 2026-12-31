package com.openminis.app.ui.sessions

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openminis.app.ui.theme.ChatColors

/**
 * Four semantic Morandi groups for the 32 Eta Flat Duotone session category icons.
 * Aligns 1:1 with `previews_session_icons/04_all_32_eta_flat_icons_showcase.png`.
 */
internal enum class SessionCategoryGroup(
    val titleZh: String,
    val shortZh: String,
) {
    CREATE("创作与媒体", "创作"),
    DAILY("日常与思考", "日常"),
    LIFE("生活与健康", "生活"),
    WORK("工作与效率", "工作"),
}

internal data class SessionCategoryPalette(
    val fg: Color,
    val soft: Color,
    val halo: Color,
    val solid: Color,
    val inverted: Color,
)

internal fun sessionCategoryGroupPalette(
    group: SessionCategoryGroup,
    isDark: Boolean,
): SessionCategoryPalette = when (group) {
    SessionCategoryGroup.CREATE -> if (isDark) {
        SessionCategoryPalette(
            fg = Color(0xFFE48A6B),
            soft = Color(0xFFE48A6B).copy(alpha = 0.15f),
            halo = Color(0xFFE48A6B).copy(alpha = 0.12f),
            solid = Color(0xFFDC7D5D),
            inverted = Color(0xFF161512),
        )
    } else {
        SessionCategoryPalette(
            fg = Color(0xFFC66341),
            soft = Color(0xFFC66341).copy(alpha = 0.11f),
            halo = Color(0xFFC66341).copy(alpha = 0.08f),
            solid = Color(0xFFC66341),
            inverted = Color(0xFFFDFBF7),
        )
    }

    SessionCategoryGroup.DAILY -> if (isDark) {
        SessionCategoryPalette(
            fg = Color(0xFF7DA4E0),
            soft = Color(0xFF7DA4E0).copy(alpha = 0.15f),
            halo = Color(0xFF7DA4E0).copy(alpha = 0.12f),
            solid = Color(0xFF6B95D6),
            inverted = Color(0xFF161512),
        )
    } else {
        SessionCategoryPalette(
            fg = Color(0xFF4674B9),
            soft = Color(0xFF4674B9).copy(alpha = 0.11f),
            halo = Color(0xFF4674B9).copy(alpha = 0.08f),
            solid = Color(0xFF4674B9),
            inverted = Color(0xFFFDFBF7),
        )
    }

    SessionCategoryGroup.LIFE -> if (isDark) {
        SessionCategoryPalette(
            fg = Color(0xFF62C295),
            soft = Color(0xFF62C295).copy(alpha = 0.15f),
            halo = Color(0xFF62C295).copy(alpha = 0.12f),
            solid = Color(0xFF52B486),
            inverted = Color(0xFF161512),
        )
    } else {
        SessionCategoryPalette(
            fg = Color(0xFF2F8B62),
            soft = Color(0xFF2F8B62).copy(alpha = 0.11f),
            halo = Color(0xFF2F8B62).copy(alpha = 0.08f),
            solid = Color(0xFF2F8B62),
            inverted = Color(0xFFFDFBF7),
        )
    }

    SessionCategoryGroup.WORK -> if (isDark) {
        SessionCategoryPalette(
            fg = Color(0xFFE5AB58),
            soft = Color(0xFFE5AB58).copy(alpha = 0.15f),
            halo = Color(0xFFE5AB58).copy(alpha = 0.12f),
            solid = Color(0xFFD99C46),
            inverted = Color(0xFF161512),
        )
    } else {
        SessionCategoryPalette(
            fg = Color(0xFFC27E26),
            soft = Color(0xFFC27E26).copy(alpha = 0.11f),
            halo = Color(0xFFC27E26).copy(alpha = 0.08f),
            solid = Color(0xFFC27E26),
            inverted = Color(0xFFFDFBF7),
        )
    }
}

private data class EtaLayer(
    val path: String,
    val fillAlpha: Float = 0f,
    val strokeAlpha: Float = 0f,
    val strokeWidth: Float = 2.0f,
    val useKnockout: Boolean = false,
)

internal data class SessionCategoryMeta(
    val key: String,
    val group: SessionCategoryGroup,
    val hintZh: String,
    val keywords: String,
)

private data class EtaIconDef(
    val meta: SessionCategoryMeta,
    val layers: List<EtaLayer>,
)

// Helper SVG path generators for crisp rounded rects / circles in 24×24 viewport
private fun rr(x: Float, y: Float, w: Float, h: Float, r: Float): String {
    val rad = r.coerceAtMost(minOf(w, h) / 2f)
    return "M${x + rad} $y H${x + w - rad} A$rad $rad 0 0 1 ${x + w} ${y + rad} " +
        "V${y + h - rad} A$rad $rad 0 0 1 ${x + w - rad} ${y + h} " +
        "H${x + rad} A$rad $rad 0 0 1 $x ${y + h - rad} " +
        "V${y + rad} A$rad $rad 0 0 1 ${x + rad} $y Z"
}

private fun circlePath(cx: Float, cy: Float, r: Float): String =
    "M${cx - r} $cy A$r $r 0 1 0 ${cx + r} $cy A$r $r 0 1 0 ${cx - r} $cy Z"

private fun ellipsePath(cx: Float, cy: Float, rx: Float, ry: Float): String =
    "M${cx - rx} $cy A$rx $ry 0 1 0 ${cx + rx} $cy A$rx $ry 0 1 0 ${cx - rx} $cy Z"

private val EtaDefList: List<EtaIconDef> = listOf(
    // ── 创作与媒体 (Terracotta) ────────────────────────────────────────────────
    EtaIconDef(
        SessionCategoryMeta("code", SessionCategoryGroup.CREATE, "编程、架构、调试与代码评审", "code programming dev bug kotlin swift python 代码 编程 开发 调试"),
        listOf(
            EtaLayer(rr(2.5f, 4f, 19f, 16f, 4.5f), fillAlpha = 0.22f),
            EtaLayer("M9.2 9.2L6.2 12l3 2.8M14.8 9.2l3 2.8-3 2.8", strokeAlpha = 1f, strokeWidth = 2.15f),
            EtaLayer("M12.8 8.6l-1.6 6.8", strokeAlpha = 0.78f, strokeWidth = 2.0f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("writing", SessionCategoryGroup.CREATE, "文章、文案、润色与文档撰写", "writing article essay doc 写作 文案 文章 润色 文档"),
        listOf(
            EtaLayer(rr(4f, 3f, 14f, 18f, 3.5f), fillAlpha = 0.24f),
            EtaLayer(rr(7.5f, 7.5f, 7f, 2f, 1f), fillAlpha = 1f),
            EtaLayer(rr(7.5f, 11.5f, 5.2f, 2f, 1f), fillAlpha = 0.72f),
            EtaLayer("M14.2 18.6l5.4-5.4a1.5 1.5 0 0 1 2.1 2.1l-5.4 5.4-2.8.7.7-2.8z", fillAlpha = 1f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("creative", SessionCategoryGroup.CREATE, "灵感发散、故事、企划与脑暴", "creative idea brainstorm art 创意 灵感 脑暴 故事 策划"),
        listOf(
            EtaLayer("M12 3a9 9 0 1 0 0 18c1.3 0 2.1-.8 2.1-1.9 0-.5-.2-1-.5-1.4-.3-.3-.5-.8-.5-1.3 0-1 .8-1.8 1.9-1.8h2.2A3.8 3.8 0 0 0 21 10.8C21 6.4 17 3 12 3z", fillAlpha = 0.28f),
            EtaLayer(circlePath(8.2f, 11.2f, 1.55f), fillAlpha = 1f),
            EtaLayer(circlePath(11.6f, 7.8f, 1.55f), fillAlpha = 1f),
            EtaLayer(circlePath(15.8f, 10.2f, 1.55f), fillAlpha = 1f),
            EtaLayer(circlePath(9.2f, 15.6f, 1.45f), fillAlpha = 0.78f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("design", SessionCategoryGroup.CREATE, "UI/UX、界面规范、视觉与配色", "design ui ux layout figma 设计 界面 交互 配色 布局"),
        listOf(
            EtaLayer(rr(3.8f, 3.8f, 7.2f, 7.2f, 2.2f), fillAlpha = 1f),
            EtaLayer(rr(13f, 3.8f, 7.2f, 7.2f, 2.2f), fillAlpha = 0.34f),
            EtaLayer(rr(3.8f, 13f, 7.2f, 7.2f, 2.2f), fillAlpha = 0.34f),
            EtaLayer(circlePath(16.6f, 16.6f, 3.7f), fillAlpha = 1f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("image", SessionCategoryGroup.CREATE, "绘画、图片识别、修图与摄影", "image photo picture draw 图像 图片 照片 摄影 绘画"),
        listOf(
            EtaLayer(rr(3f, 4f, 18f, 16f, 4f), fillAlpha = 0.25f),
            EtaLayer(circlePath(8.8f, 9.2f, 2.1f), fillAlpha = 1f),
            EtaLayer("M4.2 18.2l5-5.2a1.4 1.4 0 0 1 2 0l2.2 2.2 1.8-1.8a1.4 1.4 0 0 1 2 0l2.6 2.8v1.2a2.6 2.6 0 0 1-2.6 2.6H6.8a2.6 2.6 0 0 1-2.6-1.8z", fillAlpha = 1f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("video", SessionCategoryGroup.CREATE, "剪辑、分镜、影视与短视频", "video film movie clip 视频 剪辑 影视 分镜 电影"),
        listOf(
            EtaLayer(rr(3f, 4.5f, 18f, 15f, 4f), fillAlpha = 0.26f),
            EtaLayer("M10.2 9.1c0-.8.9-1.3 1.6-.9l4.8 2.9c.7.4.7 1.4 0 1.8l-4.8 2.9c-.7.4-1.6-.1-1.6-.9V9.1z", fillAlpha = 1f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("audio", SessionCategoryGroup.CREATE, "播客、语音转写、音乐与配音", "audio music voice podcast 音频 音乐 语音 播客 声音"),
        listOf(
            EtaLayer(rr(10.6f, 3.6f, 2.8f, 16.8f, 1.4f), fillAlpha = 1f),
            EtaLayer(rr(6.4f, 6.8f, 2.7f, 10.4f, 1.35f), fillAlpha = 0.76f),
            EtaLayer(rr(14.9f, 6.8f, 2.7f, 10.4f, 1.35f), fillAlpha = 0.76f),
            EtaLayer(rr(2.4f, 9.4f, 2.6f, 5.2f, 1.3f), fillAlpha = 0.38f),
            EtaLayer(rr(19f, 9.4f, 2.6f, 5.2f, 1.3f), fillAlpha = 0.38f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("research", SessionCategoryGroup.CREATE, "资料调研、深度搜索与文献综述", "research search explore web 检索 调研 搜索 文献 探索"),
        listOf(
            EtaLayer(circlePath(12f, 12f, 9f), fillAlpha = 0.25f),
            EtaLayer("M15.8 8.2l-2.1 5.5-5.5 2.1 2.1-5.5 5.5-2.1z", fillAlpha = 1f),
            EtaLayer(circlePath(12f, 12f, 1.4f), fillAlpha = 1f, useKnockout = true),
        ),
    ),

    // ── 日常与思考 (Slate Blue) ───────────────────────────────────────────────
    EtaIconDef(
        SessionCategoryMeta("analysis", SessionCategoryGroup.DAILY, "指标统计、图表、趋势与数据洞察", "analysis chart stats report 分析 指标 统计 图表 数据 复盘"),
        listOf(
            EtaLayer(rr(3.5f, 12.5f, 4.2f, 8f, 1.6f), fillAlpha = 0.38f),
            EtaLayer(rr(9.9f, 4.5f, 4.2f, 16f, 1.6f), fillAlpha = 1f),
            EtaLayer(rr(16.3f, 8.5f, 4.2f, 12f, 1.6f), fillAlpha = 0.70f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("data", SessionCategoryGroup.DAILY, "数据库、SQL、表格与结构化整理", "data database sql table json 数据 数据库 表格 结构化"),
        listOf(
            EtaLayer("M4.5 7.2c0 1.8 3.4 3.2 7.5 3.2s7.5-1.4 7.5-3.2V16.8c0 1.8-3.4 3.2-7.5 3.2s-7.5-1.4-7.5-3.2V7.2z", fillAlpha = 0.28f),
            EtaLayer(ellipsePath(12f, 7.2f, 7.5f, 3.2f), fillAlpha = 1f),
            EtaLayer("M4.5 12c0 1.8 3.4 3.2 7.5 3.2s7.5-1.4 7.5-3.2", strokeAlpha = 0.78f, strokeWidth = 1.8f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("chat", SessionCategoryGroup.DAILY, "日常问答、随口聊天与通用对话", "chat talk qa general 闲聊 聊天 对话 问答 日常"),
        listOf(
            EtaLayer("M4 6.5A3.5 3.5 0 0 1 7.5 3h9A3.5 3.5 0 0 1 20 6.5v7A3.5 3.5 0 0 1 16.5 17H9.6l-4.2 3.3a.8.8 0 0 1-1.4-.6V6.5z", fillAlpha = 0.28f),
            EtaLayer(circlePath(8.6f, 10.2f, 1.5f), fillAlpha = 1f),
            EtaLayer(circlePath(12f, 10.2f, 1.5f), fillAlpha = 1f),
            EtaLayer(circlePath(15.4f, 10.2f, 1.5f), fillAlpha = 1f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("math", SessionCategoryGroup.DAILY, "公式推演、数学与数据估算", "math calc formula number 计算 数学 公式 估算 数据"),
        listOf(
            EtaLayer(rr(4.5f, 3f, 15f, 18f, 3.8f), fillAlpha = 0.25f),
            EtaLayer(rr(7.5f, 6.2f, 9f, 3.4f, 1.4f), fillAlpha = 1f),
            EtaLayer(circlePath(8.8f, 13f, 1.35f), fillAlpha = 1f),
            EtaLayer(circlePath(12f, 13f, 1.35f), fillAlpha = 1f),
            EtaLayer(circlePath(15.2f, 13f, 1.35f), fillAlpha = 1f),
            EtaLayer(circlePath(8.8f, 16.8f, 1.35f), fillAlpha = 1f),
            EtaLayer(rr(11f, 15.5f, 5.5f, 2.6f, 1.3f), fillAlpha = 1f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("translation", SessionCategoryGroup.DAILY, "中英互译、多语种润色与外语表达", "translation translate language english 翻译 外语 英语 双语"),
        listOf(
            EtaLayer(rr(3f, 3.5f, 11.2f, 11.2f, 3.2f), fillAlpha = 0.28f),
            EtaLayer(rr(9.8f, 9.3f, 11.2f, 11.2f, 3.2f), fillAlpha = 1f),
            EtaLayer("M5.6 7.4h6M8.6 5.9v1.5M6.8 7.4c.4 2 1.6 3.5 3.5 4.2M10.4 7.4c-.4 1.9-1.6 3.4-3.6 4.2", strokeAlpha = 1f, strokeWidth = 1.65f),
            EtaLayer("M13.2 17.8l2.2-5.6 2.2 5.6M14 16h2.8", strokeAlpha = 1f, strokeWidth = 1.8f, useKnockout = true),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("automation", SessionCategoryGroup.DAILY, "工作流、定时任务、脚本与批量处理", "automation workflow agent script cron 自动化 工作流 脚本 流程"),
        listOf(
            EtaLayer("M8.5 12h3.5V7h3.5M12 12v5h3.5", strokeAlpha = 0.48f, strokeWidth = 2.0f),
            EtaLayer(rr(3f, 9f, 6f, 6f, 2f), fillAlpha = 1f),
            EtaLayer(rr(15f, 4f, 6f, 6f, 2f), fillAlpha = 1f),
            EtaLayer(rr(15f, 14f, 6f, 6f, 2f), fillAlpha = 0.72f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("education", SessionCategoryGroup.DAILY, "阅读笔记、知识拆解、备考与教程", "education study learn book course 学习 阅读 笔记 知识 教程"),
        listOf(
            EtaLayer("M12 6.2c-2.6-1.6-6-1.6-8.5 0v12.2c2.5-1.5 5.9-1.5 8.5 0V6.2z", fillAlpha = 1f),
            EtaLayer("M12 6.2c2.6-1.6 6-1.6 8.5 0v12.2c-2.5-1.5-5.9-1.5-8.5 0V6.2z", fillAlpha = 0.34f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("finance", SessionCategoryGroup.DAILY, "预算、理财、报销与财报数据", "finance money budget invest tax 财务 预算 理财 报销 财报 数据"),
        listOf(
            EtaLayer(circlePath(12f, 12f, 9f), fillAlpha = 0.25f),
            EtaLayer("M8.8 7.5L12 11.6l3.2-4.1M12 11.6v5.2M9 12.6h6M9 15.1h6", strokeAlpha = 1f, strokeWidth = 2.0f),
        ),
    ),

    // ── 生活与健康 (Sage Green) ───────────────────────────────────────────────
    EtaIconDef(
        SessionCategoryMeta("legal", SessionCategoryGroup.LIFE, "合同审查、条款合规与法律咨询", "legal law contract compliance 法律 合同 法规 条款 维权"),
        listOf(
            EtaLayer(rr(11f, 4f, 2f, 15f, 1f), fillAlpha = 1f),
            EtaLayer(rr(7f, 18.2f, 10f, 2.3f, 1.15f), fillAlpha = 1f),
            EtaLayer(rr(5f, 6.8f, 14f, 2f, 1f), fillAlpha = 0.58f),
            EtaLayer("M6.2 8.8l-2.6 5.2a2.8 2.8 0 0 0 5.2 0L6.2 8.8zM17.8 8.8l-2.6 5.2a2.8 2.8 0 0 0 5.2 0l-2.6-5.2z", fillAlpha = 0.38f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("medical", SessionCategoryGroup.LIFE, "就医指南、化验单解读与用药参考", "medical doctor hospital medicine 医疗 就医 化验 药品 问诊"),
        listOf(
            EtaLayer(rr(3.5f, 3.5f, 17f, 17f, 4.8f), fillAlpha = 0.25f),
            EtaLayer(rr(10.4f, 7f, 3.2f, 10f, 1.3f), fillAlpha = 1f),
            EtaLayer(rr(7f, 10.4f, 10f, 3.2f, 1.3f), fillAlpha = 1f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("health", SessionCategoryGroup.LIFE, "睡眠、营养、情绪管理与身心养生", "health wellness sleep heart 健康 睡眠 养生 体检 心理"),
        listOf(
            EtaLayer("M12 20.4S3.5 14.8 3.5 9.3A4.7 4.7 0 0 1 12 6.5a4.7 4.7 0 0 1 8.5 2.8c0 5.5-8.5 11.1-8.5 11.1z", fillAlpha = 0.28f),
            EtaLayer("M7.2 12.2h2.2l1.4-2.8 2.1 4.6 1.4-1.8h2.5", strokeAlpha = 1f, strokeWidth = 2.0f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("travel", SessionCategoryGroup.LIFE, "行程规划、机酒攻略与自驾路线", "travel trip flight hotel route 出行 旅行 旅游 攻略 自驾 行程"),
        listOf(
            EtaLayer("M20.4 3.6L3.8 10.4c-.9.4-.8 1.6.1 1.9l5.9 1.9 1.9 5.9c.3.9 1.5 1 1.9.1l6.8-16.6z", fillAlpha = 0.28f),
            EtaLayer("M20.4 3.6L9.8 14.2l1.9 5.9c.3.9 1.5 1 1.9.1l6.8-16.6z", fillAlpha = 1f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("food", SessionCategoryGroup.LIFE, "食谱做法、探店推荐与营养搭配", "food recipe cook restaurant 饮食 美食 食谱 做饭 探店 营养"),
        listOf(
            EtaLayer("M6.5 4v5.5a3 3 0 0 0 6 0V4", strokeAlpha = 1f, strokeWidth = 2.0f),
            EtaLayer(rr(8.5f, 4f, 2f, 16.5f, 1f), fillAlpha = 1f),
            EtaLayer("M15.8 4h1.6a3.2 3.2 0 0 1 0 6.4h-1.6V4z", fillAlpha = 0.34f),
            EtaLayer(rr(15.8f, 4f, 2.2f, 16.5f, 1.1f), fillAlpha = 1f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("fitness", SessionCategoryGroup.LIFE, "力量训练、跑步减脂与康复拉伸", "fitness gym workout run sport 运动 健身 跑步 训练 减脂"),
        listOf(
            EtaLayer(rr(7f, 10.6f, 10f, 2.8f, 1.4f), fillAlpha = 0.46f),
            EtaLayer(rr(5f, 6.2f, 3.3f, 11.6f, 1.65f), fillAlpha = 1f),
            EtaLayer(rr(15.7f, 6.2f, 3.3f, 11.6f, 1.65f), fillAlpha = 1f),
            EtaLayer(rr(2.2f, 8.4f, 2.4f, 7.2f, 1.2f), fillAlpha = 0.65f),
            EtaLayer(rr(19.4f, 8.4f, 2.4f, 7.2f, 1.2f), fillAlpha = 0.65f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("shopping", SessionCategoryGroup.LIFE, "数码选购、参数对比与消费决策", "shopping buy product compare 购物 选购 对比 种草 消费"),
        listOf(
            EtaLayer("M8.5 8V6.6a3.5 3.5 0 0 1 7 0V8", strokeAlpha = 1f, strokeWidth = 2.1f),
            EtaLayer("M5.2 8h13.6a1.4 1.4 0 0 1 1.4 1.5l-1.1 9.4A2.5 2.5 0 0 1 16.6 21H7.4a2.5 2.5 0 0 1-2.5-2.1L3.8 9.5A1.4 1.4 0 0 1 5.2 8z", fillAlpha = 0.28f),
            EtaLayer(circlePath(9.2f, 11.8f, 1.25f), fillAlpha = 1f),
            EtaLayer(circlePath(14.8f, 11.8f, 1.25f), fillAlpha = 1f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("home", SessionCategoryGroup.LIFE, "装修布置、智能家居与生活收纳", "home house interior smart 家居 装修 收纳 家电 租房"),
        listOf(
            EtaLayer("M4.2 10.6L12 4l7.8 6.6v8.6a1.8 1.8 0 0 1-1.8 1.8H6a1.8 1.8 0 0 1-1.8-1.8v-8.6z", fillAlpha = 0.26f),
            EtaLayer("M3.2 11L12 3.5 20.8 11", strokeAlpha = 1f, strokeWidth = 2.1f),
            EtaLayer(rr(9.6f, 13.5f, 4.8f, 7.5f, 1.4f), fillAlpha = 1f),
        ),
    ),

    // ── 工作与效率 (Warm Amber) ───────────────────────────────────────────────
    EtaIconDef(
        SessionCategoryMeta("pet", SessionCategoryGroup.WORK, "猫狗养护、行为训练与宠物健康", "pet cat dog animal 宠物 猫 狗 养宠"),
        listOf(
            EtaLayer("M12 12.6c-2.6 0-4.8 2-4.8 4.2 0 1.4 1.1 2.4 2.7 2.4h4.2c1.6 0 2.7-1 2.7-2.4 0-2.2-2.2-4.2-4.8-4.2z", fillAlpha = 1f),
            EtaLayer(circlePath(7.2f, 10.2f, 1.9f), fillAlpha = 0.52f),
            EtaLayer(circlePath(16.8f, 10.2f, 1.9f), fillAlpha = 0.52f),
            EtaLayer(circlePath(10.1f, 7.2f, 1.9f), fillAlpha = 0.78f),
            EtaLayer(circlePath(13.9f, 7.2f, 1.9f), fillAlpha = 0.78f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("work", SessionCategoryGroup.WORK, "项目推进、面试简历与汇报述职", "work career job resume office 职场 工作 汇报 面试 简历 项目"),
        listOf(
            EtaLayer("M9 7V5.6A1.6 1.6 0 0 1 10.6 4h2.8A1.6 1.6 0 0 1 15 5.6V7", strokeAlpha = 1f, strokeWidth = 2.0f),
            EtaLayer(rr(3f, 7f, 18f, 13f, 3.6f), fillAlpha = 0.26f),
            EtaLayer("M3 11.8h18v1.2a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-1.2z", fillAlpha = 0.32f),
            EtaLayer(rr(10.3f, 10.8f, 3.4f, 3.2f, 1.1f), fillAlpha = 1f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("mail", SessionCategoryGroup.WORK, "商务邮件、回复草拟与正式通告", "mail email message letter 邮件 信件 商务 回复 通知"),
        listOf(
            EtaLayer(rr(3f, 5f, 18f, 14f, 3.6f), fillAlpha = 0.26f),
            EtaLayer("M4.6 7l7.4 5.6L19.4 7", strokeAlpha = 1f, strokeWidth = 2.1f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("social", SessionCategoryGroup.WORK, "人际沟通、关系心理与团队协作", "social people team relation 社交 人际 沟通 团队 关系 心理"),
        listOf(
            EtaLayer(circlePath(9.2f, 8.4f, 3.4f), fillAlpha = 1f),
            EtaLayer("M3.5 19.2c0-3 2.5-5.2 5.7-5.2s5.7 2.2 5.7 5.2a1 1 0 0 1-1 1H4.5a1 1 0 0 1-1-1z", fillAlpha = 0.32f),
            EtaLayer(circlePath(16.4f, 9.6f, 2.6f), fillAlpha = 0.68f),
            EtaLayer("M15.2 14.5c2.6.2 4.8 1.9 5.2 4.6a.9.9 0 0 1-.9 1.1h-3.6", fillAlpha = 0.26f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("productivity", SessionCategoryGroup.WORK, "日程排期、专注方法与时间管理", "productivity time focus schedule 效率 时间 日程 专注 计划"),
        listOf(
            EtaLayer(circlePath(12f, 12f, 9f), fillAlpha = 0.25f),
            EtaLayer("M12 7.2v5l3.6 2.1", strokeAlpha = 1f, strokeWidth = 2.2f),
            EtaLayer(circlePath(12f, 12f, 1.4f), fillAlpha = 1f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("support", SessionCategoryGroup.WORK, "故障排查、客服工单与技术支持", "support help service ticket 支持 客服 排查 售后 帮助"),
        listOf(
            EtaLayer("M5 13v-1a7 7 0 0 1 14 0v1", strokeAlpha = 1f, strokeWidth = 2.1f),
            EtaLayer(rr(3.5f, 11.5f, 3.8f, 6.8f, 1.9f), fillAlpha = 1f),
            EtaLayer(rr(16.7f, 11.5f, 3.8f, 6.8f, 1.9f), fillAlpha = 1f),
            EtaLayer("M18.6 18.2c0 1.8-1.6 2.6-4.2 2.6H12", strokeAlpha = 0.65f, strokeWidth = 1.9f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("checklist", SessionCategoryGroup.WORK, "待办事项、核对表与任务拆解", "checklist todo task list 清单 待办 任务 核对 步骤"),
        listOf(
            EtaLayer(rr(10.2f, 5.6f, 10f, 2.4f, 1.2f), fillAlpha = 0.34f),
            EtaLayer(rr(10.2f, 10.8f, 10f, 2.4f, 1.2f), fillAlpha = 0.34f),
            EtaLayer(rr(10.2f, 16f, 7.2f, 2.4f, 1.2f), fillAlpha = 0.34f),
            EtaLayer("M4.2 6.8l1.6 1.6 2.8-3M4.2 12l1.6 1.6 2.8-3M4.2 17.2l1.6 1.6 2.8-3", strokeAlpha = 1f, strokeWidth = 2.0f),
        ),
    ),
    EtaIconDef(
        SessionCategoryMeta("other", SessionCategoryGroup.WORK, "综合话题、杂项备忘与未分类", "other misc box general 其他 杂项 通用 备忘 未分类"),
        listOf(
            EtaLayer("M12 2.8L20 7.4v9.2L12 21.2 4 16.6V7.4L12 2.8z", fillAlpha = 0.24f),
            EtaLayer("M12 12l8-4.6v9.2L12 21.2V12z", fillAlpha = 0.46f),
            EtaLayer("M12 2.8L20 7.4 12 12 4 7.4 12 2.8z", fillAlpha = 1f),
        ),
    ),
)

private val EtaDefByKey: Map<String, EtaIconDef> = EtaDefList.associateBy { it.meta.key }

internal val allSessionCategoryMetas: List<SessionCategoryMeta> = EtaDefList.map { it.meta }

internal fun sessionCategoryMeta(category: String?): SessionCategoryMeta =
    EtaDefByKey[category?.lowercase()]?.meta ?: EtaDefByKey.getValue("chat").meta

internal fun sessionCategoryPalette(category: String?, isDark: Boolean): SessionCategoryPalette =
    sessionCategoryGroupPalette(sessionCategoryMeta(category).group, isDark)

internal fun sessionCategoryAccentColor(category: String?, isDark: Boolean = false): Color =
    sessionCategoryPalette(category, isDark).fg

private val VectorCache = mutableMapOf<String, ImageVector>()

/**
 * Returns the Eta Flat Duotone [ImageVector] for [category].
 * Keeps default parameter compatibility with `WidgetIconRenderer` and existing callers.
 */
internal fun sessionCategoryDuotoneVector(
    category: String?,
    isDark: Boolean = false,
    inverted: Boolean = false,
): ImageVector {
    val key = category?.lowercase().orEmpty().ifEmpty { "chat" }
    val def = EtaDefByKey[key] ?: EtaDefByKey.getValue("chat")
    val cacheKey = "${def.meta.key}|$isDark|$inverted"
    return VectorCache.getOrPut(cacheKey) {
        val pal = sessionCategoryGroupPalette(def.meta.group, isDark)
        val mainColor = if (inverted) pal.inverted else pal.fg
        val koColor = if (inverted) pal.solid else (if (isDark) Color(0xFF161512) else Color(0xFFFDFBF7))
        ImageVector.Builder(
            name = "EtaCat_${def.meta.key}_${if (inverted) "lit" else "reg"}",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            for (layer in def.layers) {
                val baseColor = if (layer.useKnockout) koColor else mainColor
                addPath(
                    pathData = addPathNodes(layer.path),
                    pathFillType = PathFillType.NonZero,
                    fill = if (layer.fillAlpha > 0f) SolidColor(baseColor.copy(alpha = layer.fillAlpha)) else null,
                    stroke = if (layer.strokeAlpha > 0f) SolidColor(baseColor.copy(alpha = layer.strokeAlpha)) else null,
                    strokeLineWidth = layer.strokeWidth,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()
    }
}

/**
 * Refined Eta Flat rounded icon tile:
 *  - `lit = false`: soft Morandi wash background + crisp duotone glyph
 *  - `lit = true`: saturated Morandi solid tile + warm ivory / charcoal inverted duotone glyph
 *    with subtle elevation (zero double-box nesting, zero harsh stroke).
 */
@Composable
internal fun SessionCategoryBadge(
    category: String?,
    boxSize: Dp = 38.dp,
    iconSize: Dp = 21.dp,
    cornerRadius: Dp = boxSize * 0.30f,
    modifier: Modifier = Modifier,
    lit: Boolean = false,
) {
    val isDark = ChatColors.isDark
    val pal = sessionCategoryPalette(category, isDark)
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(boxSize)
            .then(
                if (lit) {
                    Modifier.shadow(
                        elevation = 6.dp,
                        shape = shape,
                        ambientColor = pal.solid.copy(alpha = 0.35f),
                        spotColor = pal.solid.copy(alpha = 0.35f),
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(if (lit) pal.solid else pal.soft),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            imageVector = sessionCategoryDuotoneVector(
                category = category,
                isDark = isDark,
                inverted = lit,
            ),
            contentDescription = null,
            modifier = Modifier.size(iconSize),
        )
    }
}
