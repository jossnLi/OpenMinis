package com.openminis.app.ui.settings

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.data.repository.MCPRepository
import com.openminis.app.ui.components.DialogTextField
import com.openminis.app.ui.components.MinisTextButton
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.ChatColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val GITHUB_OFFICIAL_MCP_URL =
    "https://raw.githubusercontent.com/modelcontextprotocol/servers/main/README.md"
private const val GITHUB_AWESOME_MCP_URL =
    "https://raw.githubusercontent.com/punkpeye/awesome-mcp-servers/main/README.md"

private const val PREFS_NAME = "mcp_marketplace_cache_v2"
private const val KEY_CACHED_OFFICIAL_MD = "github_official_md"
private const val KEY_CACHED_AWESOME_MD = "github_awesome_md"
private const val KEY_CACHED_AT = "github_cached_at"
private const val PAGE_SIZE = 50

private enum class MarketplaceCategory(val label: String) {
    ALL("全部"),
    OFFICIAL("官方参考"),
    NO_KEY("免Key即用"),
    COMMUNITY("社区生态"),
}

private data class MarketplaceMCPEntry(
    val id: String,
    val title: String,
    val description: String,
    val isOfficial: Boolean,
    val icon: ImageVector,
    val sourceUrl: String,
    val url: String? = null,
    val command: String? = null,
    val args: List<String> = emptyList(),
    val requiredEnvKey: String? = null,
    val requiredEnvHint: String? = null,
    val requiredArgHint: String? = null,
) {
    val isStdio: Boolean get() = !command.isNullOrBlank()
    val needsConfig: Boolean get() = requiredEnvKey != null || requiredArgHint != null
    val transportSummary: String
        get() = if (isStdio) {
            (listOfNotNull(command) + args).joinToString(" ")
        } else {
            url ?: sourceUrl
        }
}

private data class KnownServerTemplate(
    val id: String,
    val url: String? = null,
    val command: String? = null,
    val args: List<String> = emptyList(),
    val requiredEnvKey: String? = null,
    val requiredEnvHint: String? = null,
    val requiredArgHint: String? = null,
    val icon: ImageVector = AppIcons.Hub,
)

private val KnownTemplates = mapOf(
    "fetch" to KnownServerTemplate(
        id = "fetch",
        command = "uvx",
        args = listOf("mcp-server-fetch"),
        icon = AppIcons.Web,
    ),
    "filesystem" to KnownServerTemplate(
        id = "filesystem",
        command = "npx",
        args = listOf("-y", "@modelcontextprotocol/server-filesystem", "/root"),
        icon = AppIcons.Folder,
    ),
    "git" to KnownServerTemplate(
        id = "git",
        command = "uvx",
        args = listOf("mcp-server-git"),
        icon = AppIcons.Code,
    ),
    "memory" to KnownServerTemplate(
        id = "memory",
        command = "npx",
        args = listOf("-y", "@modelcontextprotocol/server-memory"),
        icon = AppIcons.Hub,
    ),
    "sequentialthinking" to KnownServerTemplate(
        id = "sequential-thinking",
        command = "npx",
        args = listOf("-y", "@modelcontextprotocol/server-sequential-thinking"),
        icon = AppIcons.Workflow,
    ),
    "time" to KnownServerTemplate(
        id = "time",
        command = "uvx",
        args = listOf("mcp-server-time"),
        icon = AppIcons.Schedule,
    ),
    "everything" to KnownServerTemplate(
        id = "everything",
        command = "npx",
        args = listOf("-y", "@modelcontextprotocol/server-everything"),
        icon = AppIcons.Apps,
    ),
    "context7" to KnownServerTemplate(
        id = "context7",
        url = "https://mcp.context7.com/mcp",
        icon = AppIcons.BookOpen,
    ),
    "brave-search" to KnownServerTemplate(
        id = "brave-search",
        command = "npx",
        args = listOf("-y", "@modelcontextprotocol/server-brave-search"),
        requiredEnvKey = "BRAVE_API_KEY",
        requiredEnvHint = "输入 Brave Search API Key（或填 \$\$BRAVE_API_KEY）",
        icon = AppIcons.Search,
    ),
    "github" to KnownServerTemplate(
        id = "github",
        command = "npx",
        args = listOf("-y", "@modelcontextprotocol/server-github"),
        requiredEnvKey = "GITHUB_PERSONAL_ACCESS_TOKEN",
        requiredEnvHint = "输入 GitHub Personal Access Token（或填 \$\$GITHUB_TOKEN）",
        icon = AppIcons.Code,
    ),
    "exa" to KnownServerTemplate(
        id = "exa",
        command = "npx",
        args = listOf("-y", "exa-mcp-server"),
        requiredEnvKey = "EXA_API_KEY",
        requiredEnvHint = "输入 Exa API Key（或填 \$\$EXA_API_KEY）",
        icon = AppIcons.Web,
    ),
    "sqlite" to KnownServerTemplate(
        id = "sqlite",
        command = "uvx",
        args = listOf("mcp-server-sqlite", "--db-path", "/root/data.db"),
        icon = AppIcons.Database,
    ),
    "postgres" to KnownServerTemplate(
        id = "postgres",
        command = "npx",
        args = listOf("-y", "@modelcontextprotocol/server-postgres"),
        requiredArgHint = "postgres://user:password@host:5432/dbname",
        icon = AppIcons.Database,
    ),
)

// Matches both:
//   - **[Fetch](src/fetch)** - Description
//   - [owner/repo](https://github.com/owner/repo) [![badge](...)](...) - Description
private val FlexBulletRegex = Regex(
    """^\s*[-*]\s+(?:\*\*)?\[([^\]]+)]\(([^)]+)\)(?:\*\*)?(.*)$""",
)

private val EmojiStripRegex = Regex(
    """[\uD83C-\uDBFF\uDC00-\uDFFF\u2600-\u27BF\uFE00-\uFE0F\u200D\u20E3]+""",
)

private fun stripEmojis(text: String): String =
    EmojiStripRegex.replace(text, "").replace(Regex("""\s{2,}"""), " ").trim()

private val CuratedChineseDescriptions = mapOf(
    "fetch" to "官方网页抓取与格式转换服务，将网页转为干净文本供大模型分析。",
    "filesystem" to "沙盒本地文件系统读写服务，支持精细的目录访问权限控制。",
    "git" to "本地 Git 仓库读取、检索与版本历史操作工具。",
    "memory" to "基于本地知识图谱的持久化记忆服务，支持跨会话记住实体关系。",
    "sequential-thinking" to "官方结构化分步推理工具，适合复杂问题拆解与深度推演。",
    "time" to "精准获取当前时间并支持全球 IANA 时区自动换算。",
    "everything" to "官方全功能测试与参考服务，完整演示提示词、资源与工具能力。",
    "context7" to "实时检索主流开发框架与开源库的最新官方文档与代码示例。",
    "brave-search" to "基于 Brave Search 的实时联网搜索服务，支持网页与新闻检索。",
    "exa" to "面向 AI Agent 的高精度语义网页检索与全文内容提取工具。",
    "github" to "GitHub 仓库管理、代码搜索、Issue 与 Pull Request 协作工具。",
    "sqlite" to "本地 SQLite 数据库连接服务，支持表结构查看与 SQL 查询分析。",
    "postgres" to "PostgreSQL 数据库集成，支持只读模式检查与结构化 SQL 查询。",
    "puppeteer" to "基于无头浏览器的网页自动化、截图与页面交互工具。",
    "playwright" to "基于 Playwright 的跨浏览器自动化测试与网页操作服务。",
    "slack" to "连接 Slack 工作区，支持频道消息读取、检索与自动回复。",
    "notion" to "接入 Notion 工作区，支持页面检索、知识库读写与内容整理。",
    "docker" to "管理本地 Docker 容器、镜像与服务运行状态。",
    "kubernetes" to "连接 Kubernetes 集群，支持 Pod 状态排查与资源查询。",
    "linear" to "接入 Linear 项目管理系统，支持议题追踪与任务流转。",
    "sentry" to "拉取 Sentry 错误堆栈与异常监控详情，辅助定位线上故障。",
    "supabase" to "连接 Supabase 后端，支持数据库管理、鉴权与边缘函数调试。",
    "cloudflare" to "管理 Cloudflare Workers、KV 存储与边缘网络资源。",
    "redis" to "连接 Redis 缓存数据库，支持键值检索与状态排查。",
    "mysql" to "连接 MySQL 数据库，支持库表元数据查看与安全查询。",
    "mongodb" to "接入 MongoDB 文档数据库，支持集合检索与聚合分析。",
    "obsidian" to "读取与检索本地 Obsidian 笔记库，辅助个人知识管理。",
    "arxiv" to "检索 ArXiv 学术论文摘要与前沿研究文献。",
    "youtube" to "提取 YouTube 视频字幕、元数据与内容摘要。",
)

private val PhraseReplacements = listOf(
    "A Model Context Protocol server for" to "用于",
    "A Model Context Protocol server that" to "支持",
    "An MCP server for" to "用于",
    "An MCP server that" to "支持",
    "Model Context Protocol server for" to "用于",
    "Model Context Protocol server" to "MCP 服务",
    "MCP server for" to "用于",
    "MCP server that" to "支持",
    "MCP server" to "MCP 服务",
    "Official" to "官方",
    "Integration with" to "集成",
    "Interact with" to "交互与操作",
    "Connect to" to "连接",
    "Provides access to" to "提供访问能力：",
    "Enables AI assistants to" to "支持 AI 助手",
    "Allow AI agents to" to "允许智能体",
    "Allows LLMs to" to "支持大模型",
    "Secure file operations" to "安全文件操作",
    "Web content fetching and conversion" to "网页内容抓取与转换",
    "Knowledge graph-based persistent memory" to "基于知识图谱的持久化记忆",
    "Repository management" to "代码仓库管理",
    "web search" to "网页搜索",
    "semantic search" to "语义搜索",
    "full-text search" to "全文检索",
    "browser automation" to "浏览器自动化",
    "database" to "数据库",
    "databases" to "数据库",
    "documentation" to "开发文档",
    "file operations" to "文件操作",
    "filesystem" to "文件系统",
    "issue tracking" to "议题追踪",
    "project management" to "项目管理",
    "workflow automation" to "工作流自动化",
    "real-time" to "实时",
    "analytics" to "数据分析",
    "monitoring" to "监控",
    "deployment" to "部署",
    "management" to "管理",
    "integration" to "集成",
    "search" to "检索",
    "query" to "查询",
    "tools" to "工具",
    "API" to "接口",
)

private fun localizeMcpDescription(id: String, rawDesc: String): String {
    CuratedChineseDescriptions[id]?.let { return it }
    if (rawDesc.any { it in '\u4E00'..'\u9FFF' }) return rawDesc

    var text = rawDesc.trim()
    for ((en, zh) in PhraseReplacements) {
        text = text.replace(Regex(Regex.escape(en), RegexOption.IGNORE_CASE), zh)
    }

    // 如果仍以纯英文单词为主，构建清晰的结构化中文能力描述
    val chineseChars = text.count { it in '\u4E00'..'\u9FFF' }
    val latinChars = text.count { it in 'a'..'z' || it in 'A'..'Z' }
    if (chineseChars == 0 || latinChars > chineseChars * 3) {
        val lower = rawDesc.lowercase()
        val domainHints = buildList {
            if (lower.contains("search") || lower.contains("google") || lower.contains("bing")) add("联网检索")
            if (lower.contains("web") || lower.contains("scrape") || lower.contains("crawl") || lower.contains("fetch")) add("网页抓取")
            if (lower.contains("browser") || lower.contains("playwright") || lower.contains("puppeteer")) add("浏览器自动化")
            if (lower.contains("sql") || lower.contains("postgres") || lower.contains("mysql") || lower.contains("mongo") || lower.contains("redis") || lower.contains("database")) add("数据库查询")
            if (lower.contains("git") || lower.contains("code") || lower.contains("lint") || lower.contains("test")) add("代码与开发辅助")
            if (lower.contains("file") || lower.contains("drive") || lower.contains("storage") || lower.contains("s3")) add("文件与存储管理")
            if (lower.contains("doc") || lower.contains("wiki") || lower.contains("notion") || lower.contains("note")) add("文档与知识库")
            if (lower.contains("slack") || lower.contains("discord") || lower.contains("mail") || lower.contains("chat")) add("消息与沟通协作")
            if (lower.contains("cloud") || lower.contains("aws") || lower.contains("docker") || lower.contains("k8s") || lower.contains("kubernetes")) add("云服务与运维")
            if (lower.contains("image") || lower.contains("video") || lower.contains("audio") || lower.contains("media")) add("多媒体处理")
            if (lower.contains("finance") || lower.contains("stock") || lower.contains("crypto") || lower.contains("pay")) add("金融与数据查询")
        }
        val capability = if (domainHints.isNotEmpty()) domainHints.distinct().joinToString("、") else "外部工具与接口调用"
        return "提供「$id」相关的${capability}能力，接入后可在对话中直接调用。"
    }

    return text.replace(Regex("""\s{2,}"""), " ").trim()
}

private fun parseCombinedGitHubCatalog(
    officialMd: String?,
    awesomeMd: String?,
): List<MarketplaceMCPEntry> {
    val entries = mutableListOf<MarketplaceMCPEntry>()
    val seenIds = mutableSetOf<String>()

    fun parseMarkdown(markdown: String, isOfficialSource: Boolean) {
        var inSdkSection = false
        var inServerSection = !isOfficialSource

        markdown.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.startsWith("#")) {
                val lower = line.lowercase()
                inSdkSection = lower.contains("sdk") ||
                    lower.contains("client") ||
                    lower.contains("framework") ||
                    lower.contains("legend") ||
                    lower.contains("contributing") ||
                    lower.contains("getting started") ||
                    lower.contains("sponsors") ||
                    lower.contains("star history")
                if (isOfficialSource) {
                    inServerSection = !inSdkSection && (
                        lower.contains("reference servers") ||
                            lower.contains("archived") ||
                            lower.contains("official") ||
                            lower.contains("community")
                        )
                } else {
                    inServerSection = !inSdkSection
                }
                return@forEach
            }

            if (!inServerSection || inSdkSection) return@forEach

            val match = FlexBulletRegex.find(line) ?: return@forEach
            val rawTitle = stripEmojis(match.groupValues[1])
            val link = match.groupValues[2].trim()
            val tail = match.groupValues[3]

            if (rawTitle.isEmpty() || rawTitle.contains("SDK", ignoreCase = true)) return@forEach
            if (!link.startsWith("src/") && !link.startsWith("http")) return@forEach

            // Extract description after the separator " - " / " – " / ": "
            val sepIdx = tail.indexOf(" - ").takeIf { it >= 0 }
                ?: tail.indexOf(" – ").takeIf { it >= 0 }
                ?: tail.indexOf(" — ").takeIf { it >= 0 }
                ?: tail.indexOf(": ").takeIf { it >= 0 }
                ?: return@forEach
            val metaPrefix = tail.substring(0, sepIdx)
            val desc = stripEmojis(
                tail.substring(sepIdx + 3)
                    .replace(Regex("""\[([^\]]+)]\([^)]+\)"""), "$1"),
            )
            if (desc.isEmpty()) return@forEach

            val shortName = rawTitle.substringAfterLast('/').trim()
            val slug = shortName.lowercase()
                .replace(Regex("""[^a-z0-9]+"""), "-")
                .trim('-')
                .ifEmpty { return@forEach }

            val templateKey = slug.replace("-", "")
            val template = KnownTemplates[slug] ?: KnownTemplates[templateKey]
            val finalId = template?.id ?: slug
            if (!seenIds.add(finalId)) return@forEach

            val isPython = metaPrefix.contains("\uD83D\uDC0D")
            val inferredCommand: String?
            val inferredArgs: List<String>
            val inferredUrl: String?
            if (template != null) {
                inferredCommand = template.command
                inferredArgs = template.args
                inferredUrl = template.url
            } else if (link.startsWith("src/")) {
                val folderName = link.removePrefix("src/").substringBefore("/")
                inferredCommand = "npx"
                inferredArgs = listOf("-y", "@modelcontextprotocol/server-$folderName")
                inferredUrl = null
            } else if (link.startsWith("https://github.com/")) {
                val repoName = link.removePrefix("https://github.com/").trimEnd('/').substringAfterLast('/')
                if (isPython) {
                    inferredCommand = "uvx"
                    inferredArgs = listOf(repoName)
                } else {
                    inferredCommand = "npx"
                    inferredArgs = listOf("-y", repoName)
                }
                inferredUrl = null
            } else {
                inferredCommand = null
                inferredArgs = emptyList()
                inferredUrl = link
            }

            val icon = template?.icon ?: when {
                desc.contains("database", ignoreCase = true) ||
                    desc.contains("sql", ignoreCase = true) -> AppIcons.Database
                desc.contains("search", ignoreCase = true) ||
                    desc.contains("web", ignoreCase = true) ||
                    desc.contains("browser", ignoreCase = true) -> AppIcons.Web
                desc.contains("git", ignoreCase = true) ||
                    desc.contains("code", ignoreCase = true) ||
                    desc.contains("github", ignoreCase = true) -> AppIcons.Code
                desc.contains("file", ignoreCase = true) -> AppIcons.Folder
                else -> AppIcons.Hub
            }

            entries += MarketplaceMCPEntry(
                id = finalId,
                title = rawTitle,
                description = localizeMcpDescription(finalId, desc),
                isOfficial = isOfficialSource || link.startsWith("src/"),
                icon = icon,
                sourceUrl = if (link.startsWith("src/")) {
                    "https://github.com/modelcontextprotocol/servers/tree/main/$link"
                } else {
                    link
                },
                url = inferredUrl,
                command = inferredCommand,
                args = inferredArgs,
                requiredEnvKey = template?.requiredEnvKey,
                requiredEnvHint = template?.requiredEnvHint,
                requiredArgHint = template?.requiredArgHint,
            )
        }
    }

    if (!officialMd.isNullOrBlank()) parseMarkdown(officialMd, isOfficialSource = true)
    if (!awesomeMd.isNullOrBlank()) parseMarkdown(awesomeMd, isOfficialSource = false)
    return entries
}

private suspend fun fetchUrlText(url: String): String = withContext(Dispatchers.IO) {
    val request = Request.Builder()
        .url(url)
        .header("Cache-Control", "no-cache")
        .build()
    mcpOAuthHttp.newCall(request).execute().use { response ->
        if (!response.isSuccessful) {
            throw IllegalStateException("HTTP ${response.code}")
        }
        response.body?.string()?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Empty response")
    }
}

@Composable
fun MCPMarketplaceScreen(
    mcpRepository: MCPRepository,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    val existingServers by mcpRepository.servers.collectAsState()
    val installedIds = remember(existingServers) { existingServers.map { it.id }.toSet() }

    var catalog by remember {
        val officialCached = prefs.getString(KEY_CACHED_OFFICIAL_MD, null)
        val awesomeCached = prefs.getString(KEY_CACHED_AWESOME_MD, null)
        mutableStateOf(
            if (!officialCached.isNullOrBlank() || !awesomeCached.isNullOrBlank()) {
                parseCombinedGitHubCatalog(officialCached, awesomeCached)
            } else {
                emptyList()
            },
        )
    }
    var lastUpdatedAt by remember {
        mutableStateOf(prefs.getLong(KEY_CACHED_AT, 0L))
    }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(MarketplaceCategory.ALL) }
    var visibleCount by remember(searchQuery, selectedCategory) { mutableIntStateOf(PAGE_SIZE) }
    var pendingConfigEntry by remember { mutableStateOf<MarketplaceMCPEntry?>(null) }
    var configValue by remember { mutableStateOf("") }

    LaunchedEffect(refreshTrigger) {
        isLoading = true
        errorMessage = null
        try {
            val (officialMd, awesomeMd) = coroutineScope {
                val offJob = async { runCatching { fetchUrlText(GITHUB_OFFICIAL_MCP_URL) }.getOrNull() }
                val aweJob = async { runCatching { fetchUrlText(GITHUB_AWESOME_MCP_URL) }.getOrNull() }
                offJob.await() to aweJob.await()
            }
            val parsed = parseCombinedGitHubCatalog(officialMd, awesomeMd)
            if (parsed.isNotEmpty()) {
                val now = System.currentTimeMillis()
                prefs.edit().apply {
                    if (officialMd != null) putString(KEY_CACHED_OFFICIAL_MD, officialMd)
                    if (awesomeMd != null) putString(KEY_CACHED_AWESOME_MD, awesomeMd)
                    putLong(KEY_CACHED_AT, now)
                }.apply()
                catalog = parsed
                lastUpdatedAt = now
            } else {
                errorMessage = "GitHub 同步失败，请检查网络后重试"
            }
        } catch (e: Exception) {
            errorMessage = "GitHub 同步失败：${e.message ?: "网络异常"}"
        } finally {
            isLoading = false
        }
    }

    val filteredCatalog = remember(catalog, searchQuery, selectedCategory) {
        catalog.filter { entry ->
            val matchesCat = when (selectedCategory) {
                MarketplaceCategory.ALL -> true
                MarketplaceCategory.OFFICIAL -> entry.isOfficial
                MarketplaceCategory.NO_KEY -> !entry.needsConfig
                MarketplaceCategory.COMMUNITY -> !entry.isOfficial
            }
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                entry.id.lowercase().contains(q) ||
                entry.title.lowercase().contains(q) ||
                entry.description.lowercase().contains(q)
            matchesCat && matchesQuery
        }
    }
    val displayedItems = remember(filteredCatalog, visibleCount) {
        filteredCatalog.take(visibleCount)
    }

    fun installEntry(entry: MarketplaceMCPEntry, extraValue: String? = null) {
        val finalArgs = if (entry.requiredArgHint != null && !extraValue.isNullOrBlank()) {
            entry.args + extraValue.trim()
        } else {
            entry.args
        }
        val finalEnv = if (entry.requiredEnvKey != null && !extraValue.isNullOrBlank()) {
            mapOf(entry.requiredEnvKey to extraValue.trim())
        } else {
            emptyMap()
        }
        val config = MCPRepository.MCPServerConfig(
            id = entry.id,
            note = entry.description,
            enabled = true,
            url = entry.url,
            command = entry.command,
            args = finalArgs,
            env = finalEnv,
        )
        val ok = mcpRepository.add(config)
        val msg = if (ok) "已一键添加 ${entry.id} 到 MCP 集成" else "${entry.id} 已存在于 MCP 集成中"
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    SettingsScaffold(
        title = "MCP 广场",
        onBack = onBack,
        actions = {
            IconButton(
                onClick = { if (!isLoading) refreshTrigger++ },
                enabled = !isLoading,
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                } else {
                    Icon(
                        AppIcons.Autorenew,
                        contentDescription = "刷新 GitHub 源",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            val timeLabel = remember(lastUpdatedAt) {
                if (lastUpdatedAt > 0L) {
                    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(lastUpdatedAt))
                } else {
                    null
                }
            }
            Text(
                text = buildString {
                    append("GitHub 实时源 · 共 ${catalog.size} 个服务")
                    if (timeLabel != null) append(" · $timeLabel")
                },
                fontSize = 11.5.sp,
                color = ChatColors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        if (errorMessage != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFC96442).copy(alpha = 0.1f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = errorMessage!!,
                    fontSize = 12.sp,
                    color = Color(0xFFC96442),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "重试",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFC96442),
                    modifier = Modifier
                        .clickable { scope.launch { refreshTrigger++ } }
                        .padding(start = 10.dp),
                )
            }
        }

        // 搜索栏
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(ChatColors.toolBg)
                .border(0.75.dp, ChatColors.toolBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Icon(
                AppIcons.Search,
                contentDescription = null,
                tint = ChatColors.tertiaryText,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = "搜索 ${catalog.size} 个 GitHub MCP 服务...",
                        fontSize = 13.5.sp,
                        color = ChatColors.tertiaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 13.5.sp,
                        color = ChatColors.primaryText,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // 分类筛选胶囊
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MarketplaceCategory.entries.forEach { cat ->
                val selected = cat == selectedCategory
                val shape = RoundedCornerShape(12.dp)
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(
                            if (selected) ChatColors.primaryText else ChatColors.toolBg,
                        )
                        .border(
                            width = 0.75.dp,
                            color = if (selected) ChatColors.primaryText else ChatColors.toolBorder,
                            shape = shape,
                        )
                        .clickable { selectedCategory = cat }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = cat.label,
                        fontSize = 12.5.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) ChatColors.background else ChatColors.secondaryText,
                    )
                }
            }
        }

        if (isLoading && catalog.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 56.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 2.5.dp,
                    color = ChatColors.primaryText,
                )
                Text(
                    text = "正在从 GitHub 同步海量 MCP 列表…",
                    fontSize = 13.5.sp,
                    color = ChatColors.secondaryText,
                )
            }
        } else if (filteredCatalog.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    AppIcons.Hub,
                    contentDescription = null,
                    tint = ChatColors.tertiaryText,
                    modifier = Modifier.size(32.dp),
                )
                Text(
                    text = if (catalog.isEmpty()) "暂未获取到 MCP 数据，请点击重试" else "没有匹配的 MCP 服务",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = ChatColors.primaryText,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                displayedItems.forEach { entry ->
                    val isInstalled = entry.id in installedIds
                    val cardShape = RoundedCornerShape(16.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(ChatColors.toolBg)
                            .border(0.75.dp, ChatColors.toolBorder, cardShape)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ChatColors.toolCapsuleBg),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = entry.icon,
                                    contentDescription = null,
                                    tint = ChatColors.primaryText,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ChatColors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(top = 2.dp),
                                ) {
                                    MarketplaceBadge(
                                        label = if (entry.isStdio) "STDIO" else "HTTP",
                                        tint = ChatColors.secondaryText,
                                        bg = ChatColors.toolCapsuleBg,
                                    )
                                    MarketplaceBadge(
                                        label = if (entry.isOfficial) "官方" else "社区",
                                        tint = if (entry.isOfficial) Color(0xFF528AD2) else ChatColors.secondaryText,
                                        bg = if (entry.isOfficial) {
                                            Color(0xFF528AD2).copy(alpha = 0.11f)
                                        } else {
                                            ChatColors.toolCapsuleBg
                                        },
                                    )
                                    if (entry.needsConfig) {
                                        MarketplaceBadge(
                                            label = "需填参数",
                                            tint = Color(0xFFC96442),
                                            bg = Color(0xFFC96442).copy(alpha = 0.11f),
                                        )
                                    }
                                }
                            }

                            val btnShape = RoundedCornerShape(10.dp)
                            Box(
                                modifier = Modifier
                                    .clip(btnShape)
                                    .background(
                                        if (isInstalled) ChatColors.toolCapsuleBg else ChatColors.primaryText,
                                    )
                                    .clickable(enabled = !isInstalled) {
                                        if (entry.needsConfig) {
                                            configValue = ""
                                            pendingConfigEntry = entry
                                        } else {
                                            installEntry(entry)
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = if (isInstalled) AppIcons.Check else AppIcons.Add,
                                        contentDescription = null,
                                        tint = if (isInstalled) ChatColors.secondaryText else ChatColors.background,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = if (isInstalled) "已添加" else "一键添加",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isInstalled) ChatColors.secondaryText else ChatColors.background,
                                    )
                                }
                            }
                        }

                        Text(
                            text = entry.description,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            color = ChatColors.secondaryText,
                        )

                        Text(
                            text = entry.transportSummary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = ChatColors.tertiaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (displayedItems.size < filteredCatalog.size) {
                    val remaining = filteredCatalog.size - displayedItems.size
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ChatColors.toolBg)
                            .border(0.75.dp, ChatColors.toolBorder, RoundedCornerShape(14.dp))
                            .clickable { visibleCount += PAGE_SIZE }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "加载更多（剩余 $remaining 个）",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ChatColors.primaryText,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    pendingConfigEntry?.let { entry ->
        val label = entry.requiredEnvKey ?: "连接参数"
        val hint = entry.requiredEnvHint ?: entry.requiredArgHint.orEmpty()
        AlertDialog(
            onDismissRequest = { pendingConfigEntry = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            title = {
                Text(
                    text = "配置 ${entry.title}",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = hint,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = ChatColors.secondaryText,
                    )
                    DialogTextField(
                        value = configValue,
                        onValueChange = { configValue = it },
                        placeholder = label,
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                MinisTextButton(
                    onClick = {
                        installEntry(entry, configValue)
                        pendingConfigEntry = null
                    },
                ) {
                    Text("确认添加")
                }
            },
            dismissButton = {
                MinisTextButton(onClick = { pendingConfigEntry = null }) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun MarketplaceBadge(
    label: String,
    tint: Color,
    bg: Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = tint,
        )
    }
}
