package com.openminis.app.ui.chat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openminis.app.ui.theme.ChatColors

/**
 * 市面主流办公文档、编程语言、配置数据、媒体与工具的官方多色矢量徽标映射。
 * 1:1 还原预览图中的矢量图形与配色规范。
 */
enum class FileIconKind {
    KOTLIN, PYTHON, TYPESCRIPT, JAVASCRIPT, SWIFT, JAVA, GO, RUST, HTML, MERMAID,
    WORD, EXCEL, PPT, PDF, MARKDOWN, TEXT, CODE,
    JSON, YAML, SQL, IMAGE, ARCHIVE, TERMINAL, WEB,
}

fun resolveFileIconKind(fileNameOrPath: String?, toolName: String? = null): FileIconKind {
    when (toolName) {
        "shell_execute" -> return FileIconKind.TERMINAL
        "browser_use" -> return FileIconKind.WEB
        "read_image" -> return FileIconKind.IMAGE
    }
    val lower = fileNameOrPath?.trim()?.lowercase().orEmpty()
    val ext = lower.substringAfterLast('.', "")
    return when (ext) {
        "kt", "kts" -> FileIconKind.KOTLIN
        "py", "pyw" -> FileIconKind.PYTHON
        "ts", "tsx", "mts", "cts" -> FileIconKind.TYPESCRIPT
        "js", "jsx", "mjs", "cjs" -> FileIconKind.JAVASCRIPT
        "swift" -> FileIconKind.SWIFT
        "java" -> FileIconKind.JAVA
        "go" -> FileIconKind.GO
        "rs" -> FileIconKind.RUST
        "html", "htm", "css", "scss", "less", "xml", "svg" -> FileIconKind.HTML
        "mmd", "mermaid" -> FileIconKind.MERMAID
        "doc", "docx", "rtf", "odt" -> FileIconKind.WORD
        "xls", "xlsx", "csv", "tsv", "ods" -> FileIconKind.EXCEL
        "ppt", "pptx", "odp", "key" -> FileIconKind.PPT
        "pdf" -> FileIconKind.PDF
        "md", "mdx", "markdown" -> FileIconKind.MARKDOWN
        "txt", "text", "log", "plaintext" -> FileIconKind.TEXT
        "json", "jsonc", "jsonl" -> FileIconKind.JSON
        "yml", "yaml", "toml", "ini", "conf", "properties", "env" -> FileIconKind.YAML
        "sql", "db", "sqlite", "sqlite3" -> FileIconKind.SQL
        "png", "jpg", "jpeg", "webp", "gif", "bmp", "heic", "mp4", "mov", "mp3", "wav", "m4a" -> FileIconKind.IMAGE
        "zip", "tar", "gz", "xz", "7z", "rar", "aar", "apk" -> FileIconKind.ARCHIVE
        "sh", "bash", "zsh", "ps1", "bat", "cmd" -> FileIconKind.TERMINAL
        else -> FileIconKind.TEXT
    }
}

@Composable
fun OfficialFileTypeIcon(
    kind: FileIconKind,
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
) {
    val isDark = ChatColors.isDark
    val neutralInk = if (isDark) Color(0xFFA1A1AA) else Color(0xFF52525B)
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val u = w / 24f

        when (kind) {
            FileIconKind.KOTLIN -> {
                // Antigravity 同款紫粉渐变双折线空心线性 K 标
                val ktBrush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF7F52FF),
                        Color(0xFFA855F7),
                        Color(0xFFD946EF),
                    ),
                    start = Offset(4f * u, 20f * u),
                    end = Offset(20f * u, 4f * u),
                )
                drawPath(
                    Path().apply {
                        moveTo(4.5f * u, 4.5f * u)
                        lineTo(19.5f * u, 4.5f * u)
                        lineTo(12f * u, 12f * u)
                        lineTo(19.5f * u, 19.5f * u)
                        lineTo(4.5f * u, 19.5f * u)
                        close()
                    },
                    brush = ktBrush,
                    style = Stroke(width = 1.95f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawLine(
                    brush = ktBrush,
                    start = Offset(4.5f * u, 19.5f * u),
                    end = Offset(12f * u, 12f * u),
                    strokeWidth = 1.75f * u,
                    cap = StrokeCap.Round,
                )
            }

            FileIconKind.PYTHON -> {
                drawRoundRect(
                    color = Color(0xFF3776AB),
                    topLeft = Offset(4.5f * u, 3f * u),
                    size = Size(11f * u, 8.5f * u),
                    cornerRadius = CornerRadius(3.5f * u, 3.5f * u),
                    style = Stroke(width = 1.75f * u),
                )
                drawRoundRect(
                    color = Color(0xFFEAB308),
                    topLeft = Offset(8.5f * u, 12.5f * u),
                    size = Size(11f * u, 8.5f * u),
                    cornerRadius = CornerRadius(3.5f * u, 3.5f * u),
                    style = Stroke(width = 1.75f * u),
                )
                drawCircle(Color(0xFF3776AB), radius = 1.15f * u, center = Offset(8f * u, 6f * u))
                drawCircle(Color(0xFFEAB308), radius = 1.15f * u, center = Offset(16f * u, 18f * u))
            }

            FileIconKind.TYPESCRIPT -> {
                drawRoundRect(
                    color = Color(0xFF3178C6),
                    topLeft = Offset(2f * u, 2f * u),
                    size = Size(20f * u, 20f * u),
                    cornerRadius = CornerRadius(3.5f * u, 3.5f * u),
                )
                // T
                drawLine(Color.White, Offset(6f * u, 11.5f * u), Offset(12f * u, 11.5f * u), strokeWidth = 2.2f * u)
                drawLine(Color.White, Offset(9f * u, 11.5f * u), Offset(9f * u, 18.5f * u), strokeWidth = 2.2f * u)
                // S glyph
                drawPath(
                    Path().apply {
                        moveTo(18f * u, 12f * u); lineTo(14.5f * u, 12f * u); lineTo(14.5f * u, 15f * u)
                        lineTo(18f * u, 15f * u); lineTo(18f * u, 18.2f * u); lineTo(14f * u, 18.2f * u)
                    },
                    color = Color.White,
                    style = Stroke(width = 1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            FileIconKind.JAVASCRIPT -> {
                drawRoundRect(
                    color = Color(0xFFF7DF1E),
                    topLeft = Offset(2f * u, 2f * u),
                    size = Size(20f * u, 20f * u),
                    cornerRadius = CornerRadius(3.5f * u, 3.5f * u),
                )
                // J
                drawPath(
                    Path().apply {
                        moveTo(10f * u, 11f * u); lineTo(10f * u, 17.5f * u); lineTo(7f * u, 17.5f * u)
                    },
                    color = Color(0xFF1E1E1E),
                    style = Stroke(width = 2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                // S
                drawPath(
                    Path().apply {
                        moveTo(18f * u, 11.8f * u); lineTo(14f * u, 11.8f * u); lineTo(14f * u, 14.8f * u)
                        lineTo(18f * u, 14.8f * u); lineTo(18f * u, 17.8f * u); lineTo(13.8f * u, 17.8f * u)
                    },
                    color = Color(0xFF1E1E1E),
                    style = Stroke(width = 1.9f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            FileIconKind.SWIFT -> {
                drawRoundRect(
                    color = Color(0xFFF05138),
                    topLeft = Offset(2f * u, 2f * u),
                    size = Size(20f * u, 20f * u),
                    cornerRadius = CornerRadius(5f * u, 5f * u),
                )
                drawPath(
                    Path().apply {
                        moveTo(6f * u, 15.5f * u)
                        quadraticTo(12f * u, 18.5f * u, 18f * u, 16.5f * u)
                        quadraticTo(15.5f * u, 11f * u, 13.5f * u, 6.5f * u)
                        quadraticTo(13f * u, 12f * u, 7.5f * u, 9f * u)
                        quadraticTo(10.5f * u, 13.5f * u, 6f * u, 15.5f * u)
                        close()
                    },
                    color = Color.White,
                )
            }

            FileIconKind.JAVA -> {
                drawRoundRect(
                    color = Color(0xFF5382A1),
                    topLeft = Offset(6f * u, 11f * u),
                    size = Size(11f * u, 7.5f * u),
                    cornerRadius = CornerRadius(2.5f * u, 2.5f * u),
                )
                drawLine(Color(0xFFE76F00), Offset(10f * u, 4f * u), Offset(10f * u, 9f * u), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
                drawLine(Color(0xFFE76F00), Offset(14f * u, 4.5f * u), Offset(14f * u, 9f * u), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
                drawLine(Color(0xFF5382A1), Offset(5f * u, 20.5f * u), Offset(18.5f * u, 20.5f * u), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
            }

            FileIconKind.GO -> {
                drawRoundRect(
                    color = Color(0xFF00ADD8),
                    topLeft = Offset(2f * u, 5.5f * u),
                    size = Size(20f * u, 13f * u),
                    cornerRadius = CornerRadius(6.5f * u, 6.5f * u),
                )
                drawCircle(Color.White, radius = 3f * u, center = Offset(8.5f * u, 12f * u), style = Stroke(1.8f * u))
                drawCircle(Color.White, radius = 3f * u, center = Offset(15.5f * u, 12f * u), style = Stroke(1.8f * u))
            }

            FileIconKind.RUST -> {
                drawCircle(Color(0xFF1F1E1C), radius = 9.5f * u, center = Offset(12f * u, 12f * u))
                drawCircle(Color.White, radius = 6.2f * u, center = Offset(12f * u, 12f * u), style = Stroke(1.6f * u))
                drawCircle(Color.White, radius = 2.2f * u, center = Offset(12f * u, 12f * u))
            }

            FileIconKind.HTML -> {
                drawPath(
                    Path().apply {
                        moveTo(4f * u, 3f * u); lineTo(20f * u, 3f * u); lineTo(18.5f * u, 19f * u)
                        lineTo(12f * u, 21f * u); lineTo(5.5f * u, 19f * u); close()
                    },
                    color = Color(0xFFE34F26),
                )
                drawLine(Color.White, Offset(8f * u, 8.5f * u), Offset(16f * u, 8.5f * u), strokeWidth = 2f * u)
                drawLine(Color.White, Offset(8.5f * u, 12.5f * u), Offset(15.5f * u, 12.5f * u), strokeWidth = 2f * u)
                drawLine(Color.White, Offset(9f * u, 16f * u), Offset(15f * u, 16f * u), strokeWidth = 2f * u)
            }

            FileIconKind.WORD -> {
                drawRoundRect(Color(0xFF185ABD), Offset(5f * u, 2.5f * u), Size(15.5f * u, 19f * u), CornerRadius(2.5f * u, 2.5f * u))
                drawRoundRect(Color(0xFF103F91), Offset(2f * u, 6.5f * u), Size(11f * u, 11f * u), CornerRadius(2.2f * u, 2.2f * u))
                drawPath(
                    Path().apply {
                        moveTo(4.5f * u, 9.5f * u); lineTo(6f * u, 14.5f * u); lineTo(7.5f * u, 10.5f * u)
                        lineTo(9f * u, 14.5f * u); lineTo(10.5f * u, 9.5f * u)
                    },
                    color = Color.White,
                    style = Stroke(width = 1.5f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            FileIconKind.EXCEL -> {
                drawRoundRect(Color(0xFF107C41), Offset(5f * u, 2.5f * u), Size(15.5f * u, 19f * u), CornerRadius(2.5f * u, 2.5f * u))
                drawRoundRect(Color(0xFF0B5A2F), Offset(2f * u, 6.5f * u), Size(11f * u, 11f * u), CornerRadius(2.2f * u, 2.2f * u))
                drawLine(Color.White, Offset(5f * u, 9.5f * u), Offset(10f * u, 14.5f * u), strokeWidth = 1.7f * u, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(10f * u, 9.5f * u), Offset(5f * u, 14.5f * u), strokeWidth = 1.7f * u, cap = StrokeCap.Round)
            }

            FileIconKind.PPT -> {
                drawRoundRect(Color(0xFFC43E1C), Offset(5f * u, 2.5f * u), Size(15.5f * u, 19f * u), CornerRadius(2.5f * u, 2.5f * u))
                drawRoundRect(Color(0xFF9A2D11), Offset(2f * u, 6.5f * u), Size(11f * u, 11f * u), CornerRadius(2.2f * u, 2.2f * u))
                drawLine(Color.White, Offset(5.5f * u, 9.2f * u), Offset(5.5f * u, 15f * u), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
                drawCircle(Color.White, radius = 2.1f * u, center = Offset(7.6f * u, 11.2f * u), style = Stroke(1.6f * u))
            }

            FileIconKind.PDF -> {
                drawRoundRect(Color(0xFFE5252A), Offset(4f * u, 2.5f * u), Size(16f * u, 19f * u), CornerRadius(2.5f * u, 2.5f * u))
                drawRoundRect(Color.White, Offset(6f * u, 12.5f * u), Size(12f * u, 5.5f * u), CornerRadius(1.2f * u, 1.2f * u))
                drawLine(Color(0xFFD92026), Offset(8f * u, 15.2f * u), Offset(16f * u, 15.2f * u), strokeWidth = 2f * u, cap = StrokeCap.Round)
            }

            FileIconKind.MARKDOWN -> {
                val mdBlue = Color(0xFF3B82F6)
                drawPath(
                    Path().apply {
                        moveTo(14f * u, 2.8f * u)
                        lineTo(6.5f * u, 2.8f * u)
                        lineTo(4.5f * u, 4.8f * u)
                        lineTo(4.5f * u, 19.2f * u)
                        lineTo(6.5f * u, 21.2f * u)
                        lineTo(17.5f * u, 21.2f * u)
                        lineTo(19.5f * u, 19.2f * u)
                        lineTo(19.5f * u, 8.2f * u)
                        close()
                    },
                    color = mdBlue,
                    style = Stroke(width = 1.75f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawPath(
                    Path().apply {
                        moveTo(14f * u, 2.8f * u); lineTo(14f * u, 8.2f * u); lineTo(19.5f * u, 8.2f * u)
                    },
                    color = mdBlue,
                    style = Stroke(width = 1.75f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawPath(
                    Path().apply {
                        moveTo(8.5f * u, 15.5f * u); lineTo(8.5f * u, 11.7f * u); lineTo(10.3f * u, 13.6f * u)
                        lineTo(12.1f * u, 11.7f * u); lineTo(12.1f * u, 15.5f * u)
                    },
                    color = mdBlue,
                    style = Stroke(width = 1.65f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawPath(
                    Path().apply {
                        moveTo(15.8f * u, 11.7f * u); lineTo(15.8f * u, 15.5f * u)
                        moveTo(14.4f * u, 14.1f * u); lineTo(15.8f * u, 15.5f * u); lineTo(17.2f * u, 14.1f * u)
                    },
                    color = mdBlue,
                    style = Stroke(width = 1.65f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            FileIconKind.JSON -> {
                drawRoundRect(Color(0xFFF59E0B), Offset(2.5f * u, 2.5f * u), Size(19f * u, 19f * u), CornerRadius(4f * u, 4f * u))
                drawPath(
                    Path().apply {
                        moveTo(9.5f * u, 7.5f * u); lineTo(7.5f * u, 7.5f * u); lineTo(7.5f * u, 11.5f * u)
                        lineTo(6f * u, 12f * u); lineTo(7.5f * u, 12.5f * u); lineTo(7.5f * u, 16.5f * u); lineTo(9.5f * u, 16.5f * u)
                    },
                    color = Color.White,
                    style = Stroke(width = 1.6f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawPath(
                    Path().apply {
                        moveTo(14.5f * u, 7.5f * u); lineTo(16.5f * u, 7.5f * u); lineTo(16.5f * u, 11.5f * u)
                        lineTo(18f * u, 12f * u); lineTo(16.5f * u, 12.5f * u); lineTo(16.5f * u, 16.5f * u); lineTo(14.5f * u, 16.5f * u)
                    },
                    color = Color.White,
                    style = Stroke(width = 1.6f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            FileIconKind.YAML -> {
                drawRoundRect(Color(0xFFCB171E), Offset(2.5f * u, 2.5f * u), Size(19f * u, 19f * u), CornerRadius(4f * u, 4f * u))
                drawLine(Color.White, Offset(7.5f * u, 8.5f * u), Offset(16.5f * u, 8.5f * u), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(10f * u, 12f * u), Offset(16.5f * u, 12f * u), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(10f * u, 15.5f * u), Offset(16.5f * u, 15.5f * u), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
            }

            FileIconKind.SQL -> {
                drawOval(Color(0xFF0284C7), Offset(4.5f * u, 3.5f * u), Size(15f * u, 5.5f * u))
                drawRoundRect(Color(0xFF0369A1), Offset(4.5f * u, 6.5f * u), Size(15f * u, 13.5f * u), CornerRadius(3f * u, 3f * u))
                drawLine(Color(0xFF7DD3FC), Offset(6f * u, 12f * u), Offset(18f * u, 12f * u), strokeWidth = 1.2f * u)
                drawLine(Color(0xFF7DD3FC), Offset(6f * u, 16f * u), Offset(18f * u, 16f * u), strokeWidth = 1.2f * u)
            }

            FileIconKind.IMAGE -> {
                val imgGreen = Color(0xFF10B981)
                drawRoundRect(
                    color = imgGreen,
                    topLeft = Offset(3.5f * u, 3.5f * u),
                    size = Size(17f * u, 17f * u),
                    cornerRadius = CornerRadius(3.2f * u, 3.2f * u),
                    style = Stroke(width = 1.8f * u),
                )
                drawCircle(imgGreen, radius = 1.45f * u, center = Offset(8.8f * u, 8.8f * u))
                drawPath(
                    Path().apply {
                        moveTo(20f * u, 15.2f * u); lineTo(15.6f * u, 11f * u); lineTo(7f * u, 20f * u)
                    },
                    color = imgGreen,
                    style = Stroke(width = 1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            FileIconKind.ARCHIVE -> {
                drawRoundRect(
                    Color(0xFFD97706),
                    Offset(3.5f * u, 2.5f * u),
                    Size(17f * u, 19f * u),
                    CornerRadius(3.2f * u, 3.2f * u),
                    style = Stroke(width = 1.75f * u),
                )
                drawRect(Color(0xFFD97706), Offset(10.5f * u, 5f * u), Size(3f * u, 2f * u))
                drawRect(Color(0xFFD97706), Offset(10.5f * u, 8.5f * u), Size(3f * u, 2f * u))
                drawRoundRect(
                    Color(0xFFD97706),
                    Offset(9.5f * u, 12.5f * u),
                    Size(5f * u, 5.5f * u),
                    CornerRadius(1.2f * u, 1.2f * u),
                    style = Stroke(width = 1.4f * u),
                )
            }

            FileIconKind.TERMINAL -> {
                drawRoundRect(
                    neutralInk,
                    Offset(3.5f * u, 4.5f * u),
                    Size(17f * u, 15f * u),
                    CornerRadius(2.8f * u, 2.8f * u),
                    style = Stroke(width = 1.75f * u),
                )
                drawPath(
                    Path().apply {
                        moveTo(7.5f * u, 9.5f * u); lineTo(10.3f * u, 12f * u); lineTo(7.5f * u, 14.5f * u)
                    },
                    color = neutralInk,
                    style = Stroke(width = 1.75f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawLine(neutralInk, Offset(12.5f * u, 14.5f * u), Offset(16.5f * u, 14.5f * u), strokeWidth = 1.75f * u, cap = StrokeCap.Round)
            }

            FileIconKind.WEB -> {
                val webBlue = Color(0xFF3B82F6)
                drawCircle(webBlue, radius = 9.2f * u, center = Offset(12f * u, 12f * u), style = Stroke(1.75f * u))
                drawOval(webBlue, Offset(7.8f * u, 3f * u), Size(8.4f * u, 18f * u), style = Stroke(1.35f * u))
                drawLine(webBlue, Offset(3.2f * u, 12f * u), Offset(20.8f * u, 12f * u), strokeWidth = 1.35f * u)
            }

            FileIconKind.TEXT -> {
                val docInk = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
                val sheetPath = Path().apply {
                    moveTo(5f * u, 3f * u)
                    lineTo(14.5f * u, 3f * u)
                    lineTo(19f * u, 7.5f * u)
                    lineTo(19f * u, 20.5f * u)
                    lineTo(5f * u, 20.5f * u)
                    close()
                }
                drawPath(sheetPath, color = docInk, style = Stroke(width = 1.65f * u, join = StrokeJoin.Round))
                drawPath(
                    Path().apply {
                        moveTo(14.5f * u, 3f * u); lineTo(14.5f * u, 7.5f * u); lineTo(19f * u, 7.5f * u)
                    },
                    color = docInk,
                    style = Stroke(width = 1.55f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawLine(Color(0xFF3B82F6), Offset(8f * u, 11.2f * u), Offset(16f * u, 11.2f * u), strokeWidth = 1.65f * u, cap = StrokeCap.Round)
                drawLine(docInk, Offset(8f * u, 14.5f * u), Offset(16f * u, 14.5f * u), strokeWidth = 1.5f * u, cap = StrokeCap.Round)
                drawLine(docInk, Offset(8f * u, 17.6f * u), Offset(13f * u, 17.6f * u), strokeWidth = 1.5f * u, cap = StrokeCap.Round)
            }

            FileIconKind.CODE -> {
                drawRoundRect(
                    color = Color(0xFF2563EB),
                    topLeft = Offset(2.5f * u, 3.5f * u),
                    size = Size(19f * u, 17f * u),
                    cornerRadius = CornerRadius(3.8f * u, 3.8f * u),
                )
                // <
                drawPath(
                    Path().apply {
                        moveTo(9f * u, 9f * u); lineTo(5.8f * u, 12f * u); lineTo(9f * u, 15f * u)
                    },
                    color = Color.White,
                    style = Stroke(width = 1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                // >
                drawPath(
                    Path().apply {
                        moveTo(15f * u, 9f * u); lineTo(18.2f * u, 12f * u); lineTo(15f * u, 15f * u)
                    },
                    color = Color.White,
                    style = Stroke(width = 1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                // /
                drawLine(Color(0xFF93C5FD), Offset(13f * u, 8.2f * u), Offset(11f * u, 15.8f * u), strokeWidth = 1.7f * u, cap = StrokeCap.Round)
            }

            FileIconKind.MERMAID -> {
                drawRoundRect(Color(0xFFFF3670).copy(alpha = 0.18f), Offset(2f * u, 2f * u), Size(20f * u, 20f * u), CornerRadius(4.5f * u, 4.5f * u))
                drawLine(Color(0xFFCFCAC0), Offset(8f * u, 8.5f * u), Offset(12f * u, 16f * u), strokeWidth = 1.4f * u, cap = StrokeCap.Round)
                drawLine(Color(0xFFCFCAC0), Offset(16f * u, 8.5f * u), Offset(12f * u, 16f * u), strokeWidth = 1.4f * u, cap = StrokeCap.Round)
                drawCircle(Color(0xFFFF5C8D), radius = 2.3f * u, center = Offset(8f * u, 8f * u))
                drawCircle(Color(0xFFFF5C8D), radius = 2.3f * u, center = Offset(16f * u, 8f * u))
                drawCircle(Color(0xFF5ED3B7), radius = 2.3f * u, center = Offset(12f * u, 16.5f * u))
            }
        }
    }
}

fun resolveCodeLanguageIconKind(language: String?): FileIconKind {
    return when (language?.trim()?.lowercase().orEmpty()) {
        "kt", "kotlin", "kts" -> FileIconKind.KOTLIN
        "py", "python" -> FileIconKind.PYTHON
        "ts", "tsx", "typescript" -> FileIconKind.TYPESCRIPT
        "js", "jsx", "mjs", "cjs", "javascript" -> FileIconKind.JAVASCRIPT
        "swift" -> FileIconKind.SWIFT
        "java" -> FileIconKind.JAVA
        "go", "golang" -> FileIconKind.GO
        "rs", "rust" -> FileIconKind.RUST
        "html", "htm", "css", "scss", "xml", "svg" -> FileIconKind.HTML
        "mermaid", "mmd" -> FileIconKind.MERMAID
        "json", "jsonc", "jsonl" -> FileIconKind.JSON
        "yaml", "yml", "toml", "ini", "env" -> FileIconKind.YAML
        "sql", "sqlite", "postgres", "mysql" -> FileIconKind.SQL
        "md", "markdown", "mdx" -> FileIconKind.MARKDOWN
        "txt", "text", "plaintext", "log" -> FileIconKind.TEXT
        "sh", "bash", "zsh", "shell", "ash", "ps1", "powershell", "cmd", "bat" -> FileIconKind.TERMINAL
        "code", "cpp", "c", "h", "hpp", "cs", "php", "rb", "ruby" -> FileIconKind.CODE
        else -> FileIconKind.TEXT
    }
}

/**
 * Determine both display label and official vector icon for a fenced code block.
 * When the model omits a language tag, infer whether the block is plain text,
 * markdown, or generic code so plain questionnaires/prompts wear the TXT/text badge
 * instead of a misleading `code` label.
 */
fun resolveCodeBlockLabelAndIcon(language: String?, code: String): Pair<String, FileIconKind> {
    val cleanLang = language?.trim().orEmpty()
    if (cleanLang.isNotEmpty()) {
        val lower = cleanLang.lowercase()
        val label = when (lower) {
            "txt", "plaintext" -> "text"
            else -> cleanLang
        }
        return label to resolveCodeLanguageIconKind(lower)
    }

    val sample = code.take(1200)
    val looksLikeCode = Regex(
        """(^\s*(import|package|def|class|fun|function|const|let|var|public|private|select|create|#!/)\b|=>|;\s*$|\{\s*$)""",
        setOf(RegexOption.MULTILINE, RegexOption.IGNORE_CASE),
    ).containsMatchIn(sample)
    if (looksLikeCode) {
        return "code" to FileIconKind.CODE
    }

    val mdSignals = Regex("""(^\s{0,3}#{1,6}\s+\S|^\s*[-*]\s+\*\*|\*\*[^*]+\*\*)""", RegexOption.MULTILINE)
        .findAll(sample).take(3).count()
    if (mdSignals >= 2) {
        return "markdown" to FileIconKind.MARKDOWN
    }

    return "text" to FileIconKind.TEXT
}
