package com.openminis.app.ui.chat

import android.annotation.SuppressLint
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.openminis.app.ui.chat.search.ChatSearchCurrentBackground
import com.openminis.app.ui.chat.search.ChatSearchUnits
import com.openminis.app.ui.chat.search.chatSearchFieldIsCurrent
import kotlinx.coroutines.delay

/**
 * 增强型对话代码块卡片（v6 精雕细琢版）：
 * - 顶栏：官方多色语言矢量徽标 + 语言名 + 行数统计 + 行号(#) / 折行(↩) 切换 + 「已复制」柔绿胶囊 + Mermaid/HTML 分段预览
 * - 正文：双色系词法高亮 + 等宽行号与微分割线 + 搜词边框 + 长代码限高渐隐与「展开全部」胶囊
 */
@Composable
fun EnhancedCodeBlockCard(
    code: String,
    language: String,
    codeBg: Color,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    modifier: Modifier = Modifier,
) {
    val codeSearchCurrent = chatSearchFieldIsCurrent(
        LocalChatSearchPath.current?.let { ChatSearchUnits.markdown(it) },
    )
    val clipboardManager = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    var showLineNumbers by remember { mutableStateOf(true) }
    var expanded by remember { mutableStateOf(false) }
    var showPreview by remember { mutableStateOf(false) }

    val lines = remember(code) { code.lines() }
    val isLongCode = lines.size > 18
    val (displayLang, iconKind) = remember(language, code) {
        resolveCodeBlockLabelAndIcon(language, code)
    }
    var autoWrap by remember(language, iconKind) {
        mutableStateOf(iconKind == FileIconKind.TEXT || iconKind == FileIconKind.MARKDOWN)
    }
    val normLang = remember(language) { language.trim().lowercase() }
    val isPreviewable = normLang == "mermaid" || normLang == "html" || normLang == "htm"

    if (copied) {
        LaunchedEffect(Unit) {
            delay(1500)
            copied = false
        }
    }

    val cardShape = RoundedCornerShape(12.dp)
    val headerBg = Color.White.copy(alpha = 0.032f)
    val subtleBorder = Color.White.copy(alpha = 0.08f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .then(
                if (codeSearchCurrent) {
                    Modifier.border(1.5.dp, ChatSearchCurrentBackground, cardShape)
                } else {
                    Modifier.border(0.75.dp, subtleBorder, cardShape)
                },
            )
            .clip(cardShape)
            .background(codeBg),
    ) {
        // 极简顶栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerBg)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                OfficialFileTypeIcon(kind = iconKind, size = 14.dp)
                Text(
                    text = displayLang,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFFD8D3C8),
                )
                if (lines.size >= 10) {
                    Text(
                        text = "${lines.size} 行",
                        fontSize = 10.sp,
                        color = Color(0xFF7C786E),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (isPreviewable) {
                    CodeSegmentedPreviewPill(
                        showPreview = showPreview,
                        onSelect = { showPreview = it },
                    )
                } else {
                    CodeHeaderIconChip(
                        label = "#",
                        active = showLineNumbers,
                        onClick = { showLineNumbers = !showLineNumbers },
                    )
                    CodeHeaderIconChip(
                        label = "↩",
                        active = autoWrap,
                        onClick = { autoWrap = !autoWrap },
                    )
                }

                if (copied) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF4ADE80).copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "已复制",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF4ADE80),
                        )
                    }
                } else {
                    CodeHeaderIconChip(
                        label = "❐",
                        active = false,
                        onClick = {
                            clipboardManager.setText(AnnotatedString(code))
                            copied = true
                        },
                    )
                }
            }
        }

        // 正文或内嵌预览
        if (isPreviewable && showPreview) {
            CodeInlinePreviewBox(
                code = code,
                isMermaid = normLang == "mermaid",
            )
        } else {
            val vScroll = rememberScrollState()
            val containerModifier = if (expanded || !isLongCode) {
                Modifier.fillMaxWidth()
            } else {
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(vScroll)
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = containerModifier) {
                    HighlightedCodeLinesBlock(
                        lines = lines,
                        language = language,
                        darkTheme = true,
                        showLineNumbers = showLineNumbers,
                        autoWrap = autoWrap,
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                        bottomExtraPadding = if (isLongCode && !expanded) 38.dp else 8.dp,
                    )
                }

                if (isLongCode && !expanded) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(44.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        codeBg.copy(alpha = 0f),
                                        codeBg.copy(alpha = 0.92f),
                                        codeBg,
                                    ),
                                ),
                            )
                            .padding(bottom = 6.dp),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.09f))
                                .border(0.5.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                .clickable { expanded = true }
                                .padding(horizontal = 12.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "展开全部 (${lines.size} 行) ⌄",
                                fontSize = 10.sp,
                                color = Color(0xFFD5D0C5),
                            )
                        }
                    }
                } else if (isLongCode && expanded) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.07f))
                                .clickable { expanded = false }
                                .padding(horizontal = 12.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "收起 ⌃",
                                fontSize = 10.sp,
                                color = Color(0xFFA6A196),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 公共逐行语法高亮视图，供对话代码块（深色）与 Minis Computer 编辑器（浅色/深色自适应）共用。
 */
@Composable
fun HighlightedCodeLinesBlock(
    lines: List<String>,
    language: String,
    darkTheme: Boolean,
    showLineNumbers: Boolean,
    autoWrap: Boolean,
    fontSize: TextUnit = 12.sp,
    lineHeight: TextUnit = 18.sp,
    bottomExtraPadding: Dp = 8.dp,
    modifier: Modifier = Modifier,
) {
    val lineNumColor = if (darkTheme) Color(0xFF5C584F) else Color(0xFFA19C90)
    val dividerColor = if (darkTheme) Color.White.copy(alpha = 0.055f) else Color.Black.copy(alpha = 0.07f)
    val gutterWidth = remember(lines.size) {
        when {
            lines.size >= 1000 -> 38.dp
            lines.size >= 100 -> 32.dp
            else -> 26.dp
        }
    }

    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .then(if (autoWrap) Modifier.fillMaxWidth() else Modifier)
                .padding(top = 8.dp, bottom = bottomExtraPadding, end = 12.dp),
        ) {
            lines.forEachIndexed { idx, rawLine ->
                val highlighted = remember(rawLine, language, darkTheme) {
                    CodeSyntaxHighlighter.highlightLine(rawLine, language, darkTheme)
                }
                Row(
                    modifier = Modifier
                        .then(if (autoWrap) Modifier.fillMaxWidth() else Modifier)
                        .height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.Top,
                ) {
                    if (showLineNumbers) {
                        Box(
                            modifier = Modifier
                                .width(gutterWidth)
                                .fillMaxHeight()
                                .padding(end = 7.dp),
                            contentAlignment = Alignment.TopEnd,
                        ) {
                            Text(
                                text = (idx + 1).toString(),
                                fontSize = fontSize * 0.9f,
                                lineHeight = lineHeight,
                                fontFamily = FontFamily.Monospace,
                                color = lineNumColor,
                                textAlign = TextAlign.End,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(0.75.dp)
                                .fillMaxHeight()
                                .background(dividerColor),
                        )
                        Spacer(modifier = Modifier.width(9.dp))
                    } else {
                        Spacer(modifier = Modifier.width(12.dp))
                    }

                    // Under horizontalScroll (autoWrap=false), maxWidth is Infinity;
                    // Modifier.weight(1f) would collapse Text to 0px width, so only
                    // apply weight when wrapping inside bounded viewport width.
                    Text(
                        text = highlighted,
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                        fontFamily = FontFamily.Monospace,
                        softWrap = autoWrap,
                        modifier = if (autoWrap) Modifier.weight(1f) else Modifier,
                    )
                }
            }
        }
    }

    if (autoWrap) {
        Box(modifier = modifier.fillMaxWidth()) {
            content()
        }
    } else {
        val hScroll = rememberScrollState()
        Box(
            modifier = modifier
                .fillMaxWidth()
                .horizontalScroll(hScroll),
        ) {
            content()
        }
    }
}

@Composable
private fun CodeHeaderIconChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) Color.White.copy(alpha = 0.09f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = if (active) Color(0xFFF2EFE7) else Color(0xFFA6A196),
        )
    }
}

@Composable
private fun CodeSegmentedPreviewPill(
    showPreview: Boolean,
    onSelect: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.05f))
            .border(0.5.dp, Color.White.copy(alpha = 0.08f), CircleShape)
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf("源码" to false, "预览" to true).forEach { (title, isPrev) ->
            val selected = showPreview == isPrev
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) Color(0xFF7CC4FA).copy(alpha = 0.2f) else Color.Transparent)
                    .clickable { onSelect(isPrev) }
                    .padding(horizontal = 8.dp, vertical = 1.5.dp),
            ) {
                Text(
                    text = title,
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) Color(0xFF93D3FD) else Color(0xFF9E998E),
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun CodeInlinePreviewBox(
    code: String,
    isMermaid: Boolean,
) {
    val htmlContent = remember(code, isMermaid) {
        if (isMermaid) buildOfflineMermaidHtml(code) else code
    }
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                setBackgroundColor(android.graphics.Color.parseColor("#1B1A15"))
                loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
            }
        },
        update = { webView ->
            webView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 140.dp, max = 320.dp)
            .background(Color(0xFF1B1A15)),
    )
}

private fun buildOfflineMermaidHtml(mermaidSource: String): String {
    // 提取简单节点与边用于离线高保真流程图渲染，不依赖外网 CDN
    val edgeRegex = Regex("""([A-Za-z0-9_\u4e00-\u9fa5]+)(?:\[([^\]]+)\])?\s*--+>\|?([^|]*)\|?\s*([A-Za-z0-9_\u4e00-\u9fa5]+)(?:\[([^\]]+)\])?""")
    val nodes = linkedMapOf<String, String>()
    val edges = mutableListOf<Triple<String, String, String>>()
    mermaidSource.lines().forEach { line ->
        val m = edgeRegex.find(line.trim()) ?: return@forEach
        val fromId = m.groupValues[1]
        val fromLabel = m.groupValues[2].ifBlank { nodes[fromId] ?: fromId }
        val edgeLabel = m.groupValues[3].trim()
        val toId = m.groupValues[4]
        val toLabel = m.groupValues[5].ifBlank { nodes[toId] ?: toId }
        nodes[fromId] = fromLabel
        nodes[toId] = toLabel
        edges.add(Triple(fromLabel, edgeLabel, toLabel))
    }

    val bodyHtml = if (edges.isNotEmpty()) {
        val uniqueFlow = linkedSetOf<String>()
        edges.forEach { (a, _, b) ->
            uniqueFlow.add(a)
            uniqueFlow.add(b)
        }
        val flowList = uniqueFlow.toList()
        buildString {
            flowList.forEachIndexed { idx, label ->
                val cls = if (idx == flowList.lastIndex) "node ok" else "node"
                append("""<div class="$cls">${escapeHtml(label)}</div>""")
                if (idx < flowList.lastIndex) {
                    append("""<svg width="12" height="16" viewBox="0 0 12 16"><path d="M6 0v13M2.5 10L6 14l3.5-4" fill="none" stroke="#7E7A70" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"/></svg>""")
                }
            }
        }
    } else {
        """<pre style="color:#D8D3C8;font-size:11px;white-space:pre-wrap;margin:0;">${escapeHtml(mermaidSource)}</pre>"""
    }

    return """
<!DOCTYPE html>
<html>
<head>
<meta name="viewport" content="width=device-width,initial-scale=1"/>
<style>
  body{margin:0;padding:16px 12px;background:#1B1A15;font-family:-apple-system,sans-serif;display:flex;flex-direction:column;align-items:center;gap:2px;}
  .node{padding:7px 16px;border-radius:9px;font-size:12px;font-weight:600;border:1px solid rgba(124,196,250,0.4);background:rgba(124,196,250,0.12);color:#E2F1FE;text-align:center;}
  .node.ok{border-color:rgba(94,211,183,0.45);background:rgba(94,211,183,0.14);color:#D1FAF0;}
</style>
</head>
<body>$bodyHtml</body>
</html>
""".trimIndent()
}

private fun escapeHtml(s: String): String = s
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
