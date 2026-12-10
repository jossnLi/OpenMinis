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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.shadow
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
import com.openminis.app.data.model.LLMMessage
import com.openminis.app.data.model.ThinkingLevel
import com.openminis.app.data.repository.MCPRepository
import com.openminis.app.data.repository.ProviderRepository
import com.openminis.app.ui.chat.TitleCandidates
import com.openminis.app.ui.components.DialogTextField
import com.openminis.app.ui.components.MinisTextButton
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.ChatColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// 优先使用国内可直连的 Fastly/jsDelivr CDN 与中文 MCP 清单，并保留原始 GitHub 源兜底
private val OFFICIAL_MCP_MIRRORS = listOf(
    "https://fastly.jsdelivr.net/gh/modelcontextprotocol/servers@main/README.md",
    "https://cdn.jsdelivr.net/gh/modelcontextprotocol/servers@main/README.md",
    "https://ghfast.top/https://raw.githubusercontent.com/modelcontextprotocol/servers/main/README.md",
    "https://raw.githubusercontent.com/modelcontextprotocol/servers/main/README.md",
)

private val COMMUNITY_MCP_ZH_MIRRORS = listOf(
    "https://fastly.jsdelivr.net/gh/punkpeye/awesome-mcp-servers@main/README-zh.md",
    "https://fastly.jsdelivr.net/gh/yzfly/awesome-mcp-zh@main/README.md",
    "https://cdn.jsdelivr.net/gh/punkpeye/awesome-mcp-servers@main/README-zh.md",
    "https://ghfast.top/https://raw.githubusercontent.com/punkpeye/awesome-mcp-servers/main/README-zh.md",
    "https://raw.githubusercontent.com/punkpeye/awesome-mcp-servers/main/README-zh.md",
)

private val COMMUNITY_MCP_EN_MIRRORS = listOf(
    "https://fastly.jsdelivr.net/gh/punkpeye/awesome-mcp-servers@main/README.md",
    "https://cdn.jsdelivr.net/gh/punkpeye/awesome-mcp-servers@main/README.md",
    "https://ghfast.top/https://raw.githubusercontent.com/punkpeye/awesome-mcp-servers/main/README.md",
    "https://raw.githubusercontent.com/punkpeye/awesome-mcp-servers/main/README.md",
)

private val AWESOME_ZH_ONLY_MIRRORS = listOf(
    "https://fastly.jsdelivr.net/gh/punkpeye/awesome-mcp-servers@main/README-zh.md",
    "https://cdn.jsdelivr.net/gh/punkpeye/awesome-mcp-servers@main/README-zh.md",
    "https://ghfast.top/https://raw.githubusercontent.com/punkpeye/awesome-mcp-servers/main/README-zh.md",
    "https://raw.githubusercontent.com/punkpeye/awesome-mcp-servers/main/README-zh.md",
)

private val YZFLY_ZH_MIRRORS = listOf(
    "https://fastly.jsdelivr.net/gh/yzfly/awesome-mcp-zh@main/README.md",
    "https://cdn.jsdelivr.net/gh/yzfly/awesome-mcp-zh@main/README.md",
    "https://ghfast.top/https://raw.githubusercontent.com/yzfly/awesome-mcp-zh/main/README.md",
    "https://raw.githubusercontent.com/yzfly/awesome-mcp-zh/main/README.md",
)

private val CJK_CHAR_REGEX = Regex("[\\u4E00-\\u9FFF]")

private const val PREFS_NAME = "mcp_marketplace_cache_v4"
private const val TRANSLATION_PREFS_NAME = "mcp_marketplace_i18n_cache_v2"
private const val KEY_SELECTED_SOURCE = "selected_data_source"
private const val KEY_CACHED_OFFICIAL_MD = "github_official_md"
private const val KEY_CACHED_AWESOME_MD = "github_awesome_md"
private const val KEY_CACHED_AWESOME_ZH_MD = "awesome_zh_md"
private const val KEY_CACHED_YZFLY_ZH_MD = "yzfly_zh_md"
private const val KEY_CACHED_MODELSCOPE_JSON = "modelscope_json"
private const val KEY_CACHED_MCPSO_JSON = "mcpso_json"
private const val KEY_CACHED_AT_PREFIX = "cached_at_"
private const val PAGE_SIZE = 50

private enum class MarketplaceDataSource(
    val label: String,
    val badge: String,
    val desc: String,
) {
    MODELSCOPE("魔搭社区", "ModelScope", "收录上千款中文及云端托管 MCP 服务"),
    BAILIAN("阿里云百炼", "百炼云端", "云端托管 SSE/HTTP 服务与 AutoMCP 网关，免本地依赖"),
    MCPSO("MCP.so", "导航站", "全球与国内开发者常用的 MCP 聚合导航站"),
    AWESOME_ZH("中文清单", "开源仓库", "punkpeye 中文版与 yzfly/awesome-mcp-zh"),
    GITHUB("GitHub 官方", "官方源", "modelcontextprotocol/servers 官方与社区汇总"),
}

private enum class MarketplaceCategory(val label: String) {
    ALL("全部"),
    OFFICIAL("官方/认证"),
    NO_KEY("免Key即用"),
    REMOTE("云端远程"),
}

private data class MarketplaceMCPEntry(
    val id: String,
    val title: String,
    val description: String,
    val isOfficial: Boolean,
    val icon: ImageVector,
    val sourceUrl: String,
    val sourceLabel: String = "社区生态",
    val url: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val command: String? = null,
    val args: List<String> = emptyList(),
    val requiredEnvKey: String? = null,
    val requiredEnvHint: String? = null,
    val requiredArgHint: String? = null,
    val bailianServiceName: String? = null,
) {
    val isStdio: Boolean get() = !command.isNullOrBlank()
    val isRemote: Boolean get() = !url.isNullOrBlank()
    val needsConfig: Boolean get() = requiredEnvKey != null || requiredArgHint != null || bailianServiceName != null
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
        requiredEnvHint = "BRAVE_API_KEY / \$\$BRAVE_API_KEY",
        icon = AppIcons.Search,
    ),
    "github" to KnownServerTemplate(
        id = "github",
        command = "npx",
        args = listOf("-y", "@modelcontextprotocol/server-github"),
        requiredEnvKey = "GITHUB_PERSONAL_ACCESS_TOKEN",
        requiredEnvHint = "GITHUB_PERSONAL_ACCESS_TOKEN / \$\$GITHUB_TOKEN",
        icon = AppIcons.Code,
    ),
    "exa" to KnownServerTemplate(
        id = "exa",
        command = "npx",
        args = listOf("-y", "exa-mcp-server"),
        requiredEnvKey = "EXA_API_KEY",
        requiredEnvHint = "EXA_API_KEY / \$\$EXA_API_KEY",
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

private val FlexBulletRegex = Regex(
    """^\s*[-*]\s+(?:\*\*)?\[([^\]]+)]\(([^)]+)\)(?:\*\*)?(.*)$""",
)

private val EmojiStripRegex = Regex(
    """[\uD83C-\uDBFF\uDC00-\uDFFF\u2600-\u27BF\uFE00-\uFE0F\u200D\u20E3]+""",
)

private fun stripEmojis(text: String): String =
    EmojiStripRegex.replace(text, "").replace(Regex("""\s{2,}"""), " ").trim()

/**
 * Resolves the active app locale tag (e.g. "zh-CN", "ja", "en") from
 * Appearance preferences or Configuration.locales.
 */
private fun resolveAppLanguageTag(context: Context): String {
    val saved = context
        .getSharedPreferences(PREF_APPEARANCE, Context.MODE_PRIVATE)
        .getString(KEY_LANGUAGE, "")
        .orEmpty()
    if (saved.isNotBlank()) return saved
    val sysLocale = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
        context.resources.configuration.locales[0]
    } else {
        @Suppress("DEPRECATION")
        context.resources.configuration.locale
    } ?: Locale.getDefault()
    return sysLocale.toLanguageTag()
}

private fun parseJsonStringArray(raw: String, expectedSize: Int): List<String>? {
    val start = raw.indexOf('[')
    val end = raw.lastIndexOf(']')
    if (start < 0 || end <= start) return null
    val arr = runCatching { JSONArray(raw.substring(start, end + 1)) }.getOrNull() ?: return null
    if (arr.length() != expectedSize) return null
    return List(expectedSize) { i -> stripEmojis(arr.optString(i, "")) }
}

private suspend fun translateBatchViaConfiguredLLM(
    providerRepository: ProviderRepository?,
    context: Context,
    texts: List<String>,
    targetLangTag: String,
): List<String>? {
    if (providerRepository == null || texts.isEmpty()) return null
    val candidates = TitleCandidates.forSession(
        repo = providerRepository,
        sessionId = "mcp-marketplace-i18n",
        primary = null,
        sessionModelId = null,
    )
    if (candidates.isEmpty()) return null

    val inputJson = JSONArray(texts).toString()
    val prompt = buildString {
        append("Translate every string in the JSON array below into language tag '$targetLangTag'. ")
        append("Keep technical terms (e.g. GitHub, SQLite, MCP, STDIO, HTTP) accurate and natural. ")
        append("Do NOT include any emojis. ")
        append("Return ONLY a valid JSON array of strings with the exact same length (${texts.size}).\n\n")
        append(inputJson)
    }

    return TitleCandidates.walk(candidates, origin = "mcp-marketplace-translate") { entry ->
        val provider = TitleCandidates.providerFor(
            repo = providerRepository,
            context = context,
            entry = entry,
            sessionId = "mcp-marketplace-i18n",
        ) ?: return@walk null
        val maxTokens = if (entry.model.supportsReasoning == true) 4096 else 2048
        val response = provider.sendMessage(
            messages = listOf(LLMMessage(role = LLMMessage.Role.USER, content = prompt)),
            systemPrompt = "You are a concise technical translator. Output only a valid JSON array of translated strings.",
            maxTokens = maxTokens,
            temperature = null,
            thinkingLevel = ThinkingLevel.OFF,
        )
        parseJsonStringArray(response.text, texts.size)
    }
}

private suspend fun translateBatchViaOnlineFallback(
    texts: List<String>,
    targetLangTag: String,
): List<String>? = withContext(Dispatchers.IO) {
    if (texts.isEmpty()) return@withContext emptyList()
    runCatching {
        val joined = texts.joinToString("\n") { it.replace("\n", " ") }
        val encoded = URLEncoder.encode(joined, "UTF-8")
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=en&tl=$targetLangTag&dt=t&q=$encoded"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0")
            .build()
        mcpOAuthHttp.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val body = resp.body?.string() ?: return@runCatching null
            val root = JSONArray(body)
            val segments = root.optJSONArray(0) ?: return@runCatching null
            val sb = StringBuilder()
            for (i in 0 until segments.length()) {
                val seg = segments.optJSONArray(i) ?: continue
                sb.append(seg.optString(0, ""))
            }
            val lines = sb.toString().split("\n")
            if (lines.size == texts.size) lines.map { stripEmojis(it) } else null
        }
    }.getOrNull()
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

            val lowerName = (finalId + " " + rawTitle).lowercase()
            val icon = when {
                lowerName.contains("github") -> AppIcons.BrandGitHub
                lowerName.contains("figma") -> AppIcons.BrandFigma
                lowerName.contains("notion") -> AppIcons.BrandNotion
                lowerName.contains("cloudflare") -> AppIcons.BrandCloudflare
                lowerName.contains("exa") -> AppIcons.BrandExa
                lowerName.contains("tavily") -> AppIcons.BrandTavily
                lowerName.contains("firecrawl") -> AppIcons.BrandFirecrawl
                isOfficialSource || link.startsWith("src/") -> AppIcons.BrandMCP
                else -> template?.icon ?: when {
                    desc.contains("database", ignoreCase = true) ||
                        desc.contains("sql", ignoreCase = true) ||
                        desc.contains("数据库") -> AppIcons.Database
                    desc.contains("search", ignoreCase = true) ||
                        desc.contains("web", ignoreCase = true) ||
                        desc.contains("browser", ignoreCase = true) ||
                        desc.contains("搜索") ||
                        desc.contains("网页") ||
                        desc.contains("抓取") -> AppIcons.Web
                    desc.contains("git", ignoreCase = true) ||
                        desc.contains("code", ignoreCase = true) ||
                        desc.contains("代码") ||
                        desc.contains("仓库") -> AppIcons.Code
                    desc.contains("file", ignoreCase = true) ||
                        desc.contains("文件") ||
                        desc.contains("目录") -> AppIcons.Folder
                    else -> AppIcons.BrandMCP
                }
            }

            entries += MarketplaceMCPEntry(
                id = finalId,
                title = rawTitle,
                description = desc,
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

private suspend fun fetchFirstAvailableText(urls: List<String>): String? {
    for (url in urls) {
        val text = runCatching { fetchUrlText(url) }.getOrNull()
        if (!text.isNullOrBlank()) return text
    }
    return null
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

private fun resolveMarketplaceIcon(
    name: String,
    desc: String,
    isOfficial: Boolean,
    fallback: ImageVector? = null,
): ImageVector {
    val lowerName = name.lowercase()
    return when {
        lowerName.contains("github") -> AppIcons.BrandGitHub
        lowerName.contains("figma") -> AppIcons.BrandFigma
        lowerName.contains("notion") -> AppIcons.BrandNotion
        lowerName.contains("cloudflare") -> AppIcons.BrandCloudflare
        lowerName.contains("exa") -> AppIcons.BrandExa
        lowerName.contains("tavily") -> AppIcons.BrandTavily
        lowerName.contains("firecrawl") -> AppIcons.BrandFirecrawl
        isOfficial -> AppIcons.BrandMCP
        fallback != null -> fallback
        desc.contains("database", ignoreCase = true) ||
            desc.contains("sql", ignoreCase = true) ||
            desc.contains("数据库") -> AppIcons.Database
        desc.contains("search", ignoreCase = true) ||
            desc.contains("web", ignoreCase = true) ||
            desc.contains("browser", ignoreCase = true) ||
            desc.contains("搜索") ||
            desc.contains("网页") ||
            desc.contains("抓取") -> AppIcons.Web
        desc.contains("git", ignoreCase = true) ||
            desc.contains("code", ignoreCase = true) ||
            desc.contains("代码") ||
            desc.contains("仓库") -> AppIcons.Code
        desc.contains("file", ignoreCase = true) ||
            desc.contains("文件") ||
            desc.contains("目录") -> AppIcons.Folder
        else -> AppIcons.BrandMCP
    }
}

private suspend fun fetchModelScopeJson(
    query: String = "",
    pageSize: Int = 60,
    pageNumber: Int = 1,
): String? = withContext(Dispatchers.IO) {
    runCatching {
        val payload = JSONObject().apply {
            put("PageSize", pageSize)
            put("PageNumber", pageNumber)
            put("Query", query)
            put("Criterion", JSONArray())
        }.toString()
        val body = payload.toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url("https://www.modelscope.cn/api/v1/dolphin/mcpServers")
            .put(body)
            .header("Accept", "application/json, text/plain, */*")
            .header("x-modelscope-accept-language", "zh_CN")
            .build()
        mcpOAuthHttp.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            resp.body?.string()?.takeIf { it.isNotBlank() }
        }
    }.getOrNull()
}

private fun parseModelScopeCatalog(rawJson: String?): List<MarketplaceMCPEntry> {
    if (rawJson.isNullOrBlank()) return emptyList()
    val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
    val arr = root.optJSONObject("Data")
        ?.optJSONObject("McpServer")
        ?.optJSONArray("McpServers")
        ?: return emptyList()

    val entries = mutableListOf<MarketplaceMCPEntry>()
    val seenIds = mutableSetOf<String>()

    for (i in 0 until arr.length()) {
        val item = arr.optJSONObject(i) ?: continue
        val rawName = stripEmojis(item.optString("Name", "")).trim()
        val cnName = stripEmojis(item.optString("ChineseName", "")).trim()
        val path = item.optString("Path", "").trim()
        val title = cnName.ifEmpty { rawName }.ifEmpty { continue }

        val slug = (rawName.ifEmpty { title })
            .lowercase()
            .replace(Regex("""[^a-z0-9]+"""), "-")
            .trim('-')
            .ifEmpty { "ms-${item.optLong("Id", i.toLong())}" }
        if (!seenIds.add(slug)) continue

        val desc = stripEmojis(
            item.optString("AbstractCN", "")
                .ifBlank { item.optString("TranslatedAbstract", "") }
                .ifBlank { item.optString("Abstract", "") }
                .ifBlank { item.optString("OriginalAbstract", "") },
        ).ifBlank { "魔搭社区收录的 MCP 服务" }

        val deployedUrl = item.optString("DeployedUrl", "").trim().takeIf { it.startsWith("http") }
        val isHosted = item.optBoolean("Hosted", false)
        val isVerified = item.optBoolean("Verifed", false) || item.optBoolean("PlatformCollected", false)
        val fromSiteUrl = item.optString("FromSiteUrl", "").trim()
        val detailPageUrl = if (path.isNotEmpty() && rawName.isNotEmpty()) {
            "https://www.modelscope.cn/mcp/servers/$path/$rawName"
        } else {
            "https://www.modelscope.cn/mcp"
        }

        var parsedUrl: String? = deployedUrl
        var parsedCommand: String? = null
        var parsedArgs: List<String> = emptyList()
        var envKey: String? = null
        var envHint: String? = null

        val serverConfigArr = item.optJSONArray("ServerConfig")
        if (serverConfigArr != null && serverConfigArr.length() > 0) {
            val firstCfg = serverConfigArr.optJSONObject(0)?.optJSONObject("mcpServers")
            val firstKey = firstCfg?.keys()?.let { if (it.hasNext()) it.next() else null }
            val srvObj = firstKey?.let { firstCfg.optJSONObject(it) }
            if (srvObj != null) {
                val cfgUrl = srvObj.optString("url", "").trim().takeIf { it.startsWith("http") }
                if (cfgUrl != null && parsedUrl == null) parsedUrl = cfgUrl
                val cfgCmd = srvObj.optString("command", "").trim().takeIf { it.isNotEmpty() }
                if (cfgCmd != null) {
                    parsedCommand = cfgCmd
                    val argsArr = srvObj.optJSONArray("args")
                    if (argsArr != null) {
                        parsedArgs = List(argsArr.length()) { idx -> argsArr.optString(idx, "") }
                            .filter { it.isNotEmpty() }
                    }
                }
                val envObj = srvObj.optJSONObject("env")
                if (envObj != null && envObj.length() > 0) {
                    val k = envObj.keys().next()
                    envKey = k
                    envHint = "$k / ${envObj.optString(k, "API Key")}"
                }
            }
        }

        if (parsedUrl == null && parsedCommand == null) {
            if (isHosted) {
                parsedUrl = detailPageUrl
            } else {
                parsedCommand = "uvx"
                parsedArgs = listOf(rawName.ifEmpty { slug })
            }
        }

        val sourceLabel = when {
            isHosted -> "魔搭云托管"
            isVerified -> "魔搭认证"
            else -> "魔搭社区"
        }

        entries += MarketplaceMCPEntry(
            id = slug,
            title = title,
            description = desc,
            isOfficial = isVerified,
            icon = resolveMarketplaceIcon("$slug $rawName $title", desc, isVerified),
            sourceUrl = fromSiteUrl.ifBlank { detailPageUrl },
            sourceLabel = sourceLabel,
            url = parsedUrl,
            command = parsedCommand,
            args = parsedArgs,
            requiredEnvKey = envKey,
            requiredEnvHint = envHint,
        )
    }
    return entries
}

private data class BailianBuiltinSpec(
    val serviceName: String,
    val title: String,
    val description: String,
    val isOfficial: Boolean = true,
)

private val BAILIAN_BUILTIN_SERVICES = listOf(
    BailianBuiltinSpec(
        serviceName = "BailianAutoMcp",
        title = "百炼 AutoMCP 聚合网关",
        description = "阿里云百炼官方 AutoMCP 网关，自动路由与调度百炼空间内已开通的云端 MCP 工具，免本地 npx/uvx 依赖。",
    ),
    BailianBuiltinSpec(
        serviceName = "AmapMaps",
        title = "高德地图 Amap Maps",
        description = "阿里云百炼官方托管高德地图 MCP 服务，提供地理编码、路径规划、周边 POI 检索与天气查询能力。",
    ),
    BailianBuiltinSpec(
        serviceName = "WebFetch",
        title = "WebFetch 网页解析",
        description = "阿里云百炼官方托管网页内容抓取与正文解析服务，直接返回结构化 Markdown 文本。",
    ),
    BailianBuiltinSpec(
        serviceName = "IQSWebSearch",
        title = "通义信息检索 IQS",
        description = "阿里云信息检索服务（IQS）云端 MCP，提供实时全网搜索、新闻资讯与网页摘要能力。",
    ),
    BailianBuiltinSpec(
        serviceName = "WanxImage",
        title = "通义万相图像生成",
        description = "调用阿里云百炼托管的通义万相文生图、图像编辑与风格迁移云端工具。",
    ),
    BailianBuiltinSpec(
        serviceName = "EdgeOnePages",
        title = "EdgeOne Pages 部署",
        description = "一键将 HTML/静态页面托管发布至边缘节点并生成可访问的公网预览链接。",
        isOfficial = false,
    ),
    BailianBuiltinSpec(
        serviceName = "WuyingAgentBay",
        title = "无影云电脑 AgentBay",
        description = "阿里云无影云端沙箱环境 MCP 服务，支持在云端安全执行桌面与浏览器自动化任务。",
    ),
)

private fun buildBailianCatalog(modelScopeBailianJson: String? = null): List<MarketplaceMCPEntry> {
    val entries = mutableListOf<MarketplaceMCPEntry>()
    val seen = mutableSetOf<String>()

    BAILIAN_BUILTIN_SERVICES.forEach { spec ->
        val id = "bailian-${spec.serviceName.lowercase()}"
        seen.add(id)
        entries += MarketplaceMCPEntry(
            id = id,
            title = spec.title,
            description = spec.description,
            isOfficial = spec.isOfficial,
            icon = resolveMarketplaceIcon(spec.serviceName + " " + spec.title, spec.description, spec.isOfficial),
            sourceUrl = "https://bailian.console.aliyun.com/",
            sourceLabel = "阿里云百炼 · Streamable HTTP",
            url = "https://{WorkspaceId}.cn-beijing.maas.aliyuncs.com/api/v1/mcps/${spec.serviceName}/mcp",
            requiredEnvKey = "DASHSCOPE_API_KEY",
            requiredEnvHint = "输入百炼 DASHSCOPE_API_KEY（将自动注入 Bearer 鉴权头）",
            bailianServiceName = spec.serviceName,
        )
    }

    parseModelScopeCatalog(modelScopeBailianJson).forEach { msEntry ->
        if (seen.add(msEntry.id)) {
            entries += msEntry.copy(sourceLabel = "百炼 / 魔搭云端")
        }
    }
    return entries
}

private val McpSoSlugRegex = Regex(
    """slug:"([^"]+)",name:"((?:[^"\\]|\\.)*)",tagline:"((?:[^"\\]|\\.)*)".*?authorName:"((?:[^"\\]|\\.)*)".*?verified:(!0|!1|true|false).*?isRemote:(!0|!1|true|false)""",
)

private fun unescapeJsString(raw: String): String =
    raw.replace("\\\"", "\"")
        .replace("\\n", " ")
        .replace("\\/", "/")
        .replace("\\\\", "\\")
        .trim()

private suspend fun fetchMcpSoCatalogJson(): String? = withContext(Dispatchers.IO) {
    runCatching {
        val pages = coroutineScope {
            (1..2).map { page ->
                async {
                    runCatching { fetchUrlText("https://mcp.so/zh/servers?page=$page") }.getOrNull()
                }
            }.mapNotNull { it.await() }
        }
        val arr = JSONArray()
        val seenSlugs = mutableSetOf<String>()
        pages.forEach { html ->
            McpSoSlugRegex.findAll(html).forEach { m ->
                val slug = m.groupValues[1].trim()
                if (slug.isEmpty() || !seenSlugs.add(slug)) return@forEach
                val obj = JSONObject().apply {
                    put("slug", slug)
                    put("name", stripEmojis(unescapeJsString(m.groupValues[2])))
                    put("tagline", stripEmojis(unescapeJsString(m.groupValues[3])))
                    put("authorName", stripEmojis(unescapeJsString(m.groupValues[4])))
                    put("verified", m.groupValues[5] == "!0" || m.groupValues[5] == "true")
                    put("isRemote", m.groupValues[6] == "!0" || m.groupValues[6] == "true")
                }
                arr.put(obj)
            }
        }
        if (arr.length() > 0) arr.toString() else null
    }.getOrNull()
}

private fun parseMcpSoCatalog(rawJson: String?): List<MarketplaceMCPEntry> {
    if (rawJson.isNullOrBlank()) return emptyList()
    val arr = runCatching { JSONArray(rawJson) }.getOrNull() ?: return emptyList()
    val entries = mutableListOf<MarketplaceMCPEntry>()
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val slug = obj.optString("slug", "").trim().ifEmpty { continue }
        val name = obj.optString("name", slug).trim().ifEmpty { slug }
        val desc = obj.optString("tagline", "").trim().ifBlank { "MCP.so 收录的开源 MCP 服务" }
        val author = obj.optString("authorName", "").trim()
        val isVerified = obj.optBoolean("verified", false)
        val isRemote = obj.optBoolean("isRemote", false)
        val template = KnownTemplates[slug] ?: KnownTemplates[slug.replace("-", "")]
        val label = buildString {
            append("MCP.so")
            if (author.isNotEmpty()) append(" · $author")
        }

        entries += MarketplaceMCPEntry(
            id = template?.id ?: slug,
            title = name,
            description = desc,
            isOfficial = isVerified,
            icon = resolveMarketplaceIcon("$slug $name", desc, isVerified, template?.icon),
            sourceUrl = "https://mcp.so/servers/$slug",
            sourceLabel = label,
            url = template?.url ?: if (isRemote) "https://mcp.so/servers/$slug" else null,
            command = template?.command ?: if (!isRemote) "npx" else null,
            args = template?.args ?: if (!isRemote) listOf("-y", slug) else emptyList(),
            requiredEnvKey = template?.requiredEnvKey,
            requiredEnvHint = template?.requiredEnvHint,
            requiredArgHint = template?.requiredArgHint,
        )
    }
    return entries
}

private fun parseAwesomeZhCatalog(
    awesomeZhMd: String?,
    yzflyZhMd: String?,
): List<MarketplaceMCPEntry> {
    val first = parseCombinedGitHubCatalog(officialMd = null, awesomeMd = awesomeZhMd)
        .map { it.copy(sourceLabel = "awesome-mcp-servers 中文版") }
    val second = parseCombinedGitHubCatalog(officialMd = null, awesomeMd = yzflyZhMd)
        .map { it.copy(sourceLabel = "yzfly/awesome-mcp-zh") }
    val seen = first.map { it.id }.toMutableSet()
    return first + second.filter { seen.add(it.id) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MCPMarketplaceScreen(
    mcpRepository: MCPRepository,
    providerRepository: ProviderRepository? = null,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    val translationPrefs = remember {
        context.getSharedPreferences(TRANSLATION_PREFS_NAME, Context.MODE_PRIVATE)
    }

    val targetLangTag = remember { resolveAppLanguageTag(context) }
    val needsTranslation = remember(targetLangTag) {
        !targetLangTag.startsWith("en", ignoreCase = true)
    }

    val existingServers by mcpRepository.servers.collectAsState()
    val installedIds = remember(existingServers) { existingServers.map { it.id }.toSet() }

    var selectedSource by remember {
        val savedName = prefs.getString(KEY_SELECTED_SOURCE, null)
        val initial = MarketplaceDataSource.entries.firstOrNull { it.name == savedName }
            ?: MarketplaceDataSource.MODELSCOPE
        mutableStateOf(initial)
    }

    fun readCachedCatalog(source: MarketplaceDataSource): List<MarketplaceMCPEntry> = when (source) {
        MarketplaceDataSource.MODELSCOPE ->
            parseModelScopeCatalog(prefs.getString(KEY_CACHED_MODELSCOPE_JSON, null))
        MarketplaceDataSource.BAILIAN ->
            buildBailianCatalog(prefs.getString(KEY_CACHED_MODELSCOPE_JSON, null))
        MarketplaceDataSource.MCPSO ->
            parseMcpSoCatalog(prefs.getString(KEY_CACHED_MCPSO_JSON, null))
        MarketplaceDataSource.AWESOME_ZH ->
            parseAwesomeZhCatalog(
                prefs.getString(KEY_CACHED_AWESOME_ZH_MD, null),
                prefs.getString(KEY_CACHED_YZFLY_ZH_MD, null),
            )
        MarketplaceDataSource.GITHUB ->
            parseCombinedGitHubCatalog(
                prefs.getString(KEY_CACHED_OFFICIAL_MD, null),
                prefs.getString(KEY_CACHED_AWESOME_MD, null),
            )
    }

    var catalog by remember { mutableStateOf(readCachedCatalog(selectedSource)) }
    var lastUpdatedAt by remember {
        mutableStateOf(prefs.getLong("${KEY_CACHED_AT_PREFIX}${selectedSource.name}", 0L))
    }
    var isLoading by remember { mutableStateOf(false) }
    var isTranslating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(MarketplaceCategory.ALL) }
    var visibleCount by remember(searchQuery, selectedCategory, selectedSource) { mutableIntStateOf(PAGE_SIZE) }
    var detailEntry by remember { mutableStateOf<MarketplaceMCPEntry?>(null) }
    var configValue by remember { mutableStateOf("") }
    var workspaceIdValue by remember { mutableStateOf("") }
    var translatedDescriptions by remember(targetLangTag) { mutableStateOf<Map<String, String>>(emptyMap()) }

    LaunchedEffect(selectedSource, refreshTrigger) {
        catalog = readCachedCatalog(selectedSource)
        lastUpdatedAt = prefs.getLong("${KEY_CACHED_AT_PREFIX}${selectedSource.name}", 0L)
        isLoading = true
        errorMessage = null
        try {
            val now = System.currentTimeMillis()
            val parsed: List<MarketplaceMCPEntry> = when (selectedSource) {
                MarketplaceDataSource.MODELSCOPE -> {
                    val json = fetchModelScopeJson(query = "", pageSize = 60, pageNumber = 1)
                    if (!json.isNullOrBlank()) {
                        prefs.edit()
                            .putString(KEY_CACHED_MODELSCOPE_JSON, json)
                            .putLong("${KEY_CACHED_AT_PREFIX}${selectedSource.name}", now)
                            .apply()
                        parseModelScopeCatalog(json)
                    } else {
                        catalog
                    }
                }
                MarketplaceDataSource.BAILIAN -> {
                    val json = fetchModelScopeJson(query = "百炼", pageSize = 30, pageNumber = 1)
                    if (!json.isNullOrBlank()) {
                        prefs.edit()
                            .putLong("${KEY_CACHED_AT_PREFIX}${selectedSource.name}", now)
                            .apply()
                    }
                    buildBailianCatalog(json)
                }
                MarketplaceDataSource.MCPSO -> {
                    val json = fetchMcpSoCatalogJson()
                    if (!json.isNullOrBlank()) {
                        prefs.edit()
                            .putString(KEY_CACHED_MCPSO_JSON, json)
                            .putLong("${KEY_CACHED_AT_PREFIX}${selectedSource.name}", now)
                            .apply()
                        parseMcpSoCatalog(json)
                    } else {
                        catalog
                    }
                }
                MarketplaceDataSource.AWESOME_ZH -> {
                    val (zhMd, yzflyMd) = coroutineScope {
                        val j1 = async { fetchFirstAvailableText(AWESOME_ZH_ONLY_MIRRORS) }
                        val j2 = async { fetchFirstAvailableText(YZFLY_ZH_MIRRORS) }
                        j1.await() to j2.await()
                    }
                    val list = parseAwesomeZhCatalog(zhMd, yzflyMd)
                    if (list.isNotEmpty()) {
                        prefs.edit().apply {
                            if (zhMd != null) putString(KEY_CACHED_AWESOME_ZH_MD, zhMd)
                            if (yzflyMd != null) putString(KEY_CACHED_YZFLY_ZH_MD, yzflyMd)
                            putLong("${KEY_CACHED_AT_PREFIX}${selectedSource.name}", now)
                        }.apply()
                        list
                    } else {
                        catalog
                    }
                }
                MarketplaceDataSource.GITHUB -> {
                    val communityMirrors = if (targetLangTag.startsWith("zh", ignoreCase = true)) {
                        COMMUNITY_MCP_ZH_MIRRORS + COMMUNITY_MCP_EN_MIRRORS
                    } else {
                        COMMUNITY_MCP_EN_MIRRORS
                    }
                    val (officialMd, awesomeMd) = coroutineScope {
                        val offJob = async { fetchFirstAvailableText(OFFICIAL_MCP_MIRRORS) }
                        val aweJob = async { fetchFirstAvailableText(communityMirrors) }
                        offJob.await() to aweJob.await()
                    }
                    val list = parseCombinedGitHubCatalog(officialMd, awesomeMd)
                    if (list.isNotEmpty()) {
                        prefs.edit().apply {
                            if (officialMd != null) putString(KEY_CACHED_OFFICIAL_MD, officialMd)
                            if (awesomeMd != null) putString(KEY_CACHED_AWESOME_MD, awesomeMd)
                            putLong("${KEY_CACHED_AT_PREFIX}${selectedSource.name}", now)
                        }.apply()
                        list
                    } else {
                        catalog
                    }
                }
            }
            if (parsed.isNotEmpty()) {
                catalog = parsed
                lastUpdatedAt = now
            } else {
                errorMessage = "${selectedSource.label} 同步失败，请检查网络或切换其他数据源"
            }
        } catch (e: Exception) {
            errorMessage = "${selectedSource.label} 同步失败：${e.message ?: "网络异常"}"
        } finally {
            isLoading = false
        }
    }

    // 魔搭社区支持在线关键词检索（本地已加载的条目之外自动补充）
    LaunchedEffect(selectedSource, searchQuery) {
        val q = searchQuery.trim()
        if (selectedSource != MarketplaceDataSource.MODELSCOPE || q.length < 2) return@LaunchedEffect
        delay(450)
        val remoteJson = fetchModelScopeJson(query = q, pageSize = 40, pageNumber = 1)
        val remoteEntries = parseModelScopeCatalog(remoteJson)
        if (remoteEntries.isNotEmpty()) {
            val existing = catalog.map { it.id }.toSet()
            val merged = catalog + remoteEntries.filter { it.id !in existing }
            if (merged.size > catalog.size) catalog = merged
        }
    }

    val filteredCatalog = remember(catalog, searchQuery, selectedCategory) {
        catalog.filter { entry ->
            val matchesCat = when (selectedCategory) {
                MarketplaceCategory.ALL -> true
                MarketplaceCategory.OFFICIAL -> entry.isOfficial
                MarketplaceCategory.NO_KEY -> !entry.needsConfig
                MarketplaceCategory.REMOTE -> entry.isRemote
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

    // Optimal adaptive translation pipeline:
    // 1. Local cache per (targetLangTag, id)
    // 2. Active configured LLM model batch translation (China-direct, high technical accuracy)
    // 3. Lightweight online fallback when no LLM is configured yet
    LaunchedEffect(displayedItems, targetLangTag, needsTranslation) {
        if (!needsTranslation || displayedItems.isEmpty()) return@LaunchedEffect

        val cachedUpdates = mutableMapOf<String, String>()
        val missing = mutableListOf<MarketplaceMCPEntry>()
        displayedItems.forEach { entry ->
            if (translatedDescriptions.containsKey(entry.id)) return@forEach
            if (targetLangTag.startsWith("zh", ignoreCase = true) &&
                CJK_CHAR_REGEX.containsMatchIn(entry.description)
            ) {
                return@forEach
            }
            val cacheKey = "${targetLangTag}_${entry.id}"
            val cached = translationPrefs.getString(cacheKey, null)
            if (!cached.isNullOrBlank()) {
                cachedUpdates[entry.id] = cached
            } else {
                missing += entry
            }
        }
        if (cachedUpdates.isNotEmpty()) {
            translatedDescriptions = translatedDescriptions + cachedUpdates
        }
        if (missing.isEmpty()) return@LaunchedEffect

        isTranslating = true
        try {
            missing.chunked(20).forEach { batch ->
                val texts = batch.map { it.description }
                val outs = translateBatchViaConfiguredLLM(
                    providerRepository = providerRepository,
                    context = context,
                    texts = texts,
                    targetLangTag = targetLangTag,
                ) ?: translateBatchViaOnlineFallback(texts, targetLangTag)

                if (outs != null && outs.size == batch.size) {
                    val newlyTranslated = mutableMapOf<String, String>()
                    val editor = translationPrefs.edit()
                    batch.forEachIndexed { idx, entry ->
                        val out = outs[idx]
                        if (out.isNotBlank()) {
                            newlyTranslated[entry.id] = out
                            editor.putString("${targetLangTag}_${entry.id}", out)
                        }
                    }
                    editor.apply()
                    if (newlyTranslated.isNotEmpty()) {
                        translatedDescriptions = translatedDescriptions + newlyTranslated
                    }
                }
            }
        } finally {
            isTranslating = false
        }
    }

    fun installEntry(
        entry: MarketplaceMCPEntry,
        extraValue: String? = null,
        workspaceId: String? = null,
    ) {
        val finalUrl = if (entry.bailianServiceName != null && entry.url != null) {
            val ws = workspaceId?.trim()?.takeIf { it.isNotEmpty() } ?: "default"
            entry.url.replace("{WorkspaceId}", ws)
        } else {
            entry.url
        }
        val finalHeaders = if (entry.bailianServiceName != null && !extraValue.isNullOrBlank()) {
            entry.headers + ("Authorization" to "Bearer ${extraValue.trim()}")
        } else {
            entry.headers
        }
        val finalArgs = if (entry.requiredArgHint != null && !extraValue.isNullOrBlank()) {
            entry.args + extraValue.trim()
        } else {
            entry.args
        }
        val finalEnv = if (
            entry.bailianServiceName == null &&
            entry.requiredEnvKey != null &&
            !extraValue.isNullOrBlank()
        ) {
            mapOf(entry.requiredEnvKey to extraValue.trim())
        } else {
            emptyMap()
        }
        val localizedDesc = translatedDescriptions[entry.id] ?: entry.description
        val config = MCPRepository.MCPServerConfig(
            id = entry.id,
            note = localizedDesc,
            enabled = true,
            url = finalUrl,
            headers = finalHeaders,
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
    ) {
        // 数据源切换胶囊栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MarketplaceDataSource.entries.forEach { source ->
                val active = source == selectedSource
                val shape = RoundedCornerShape(12.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(shape)
                        .background(
                            if (active) Color(0xFFC96442) else ChatColors.inputBg,
                        )
                        .border(
                            width = 0.75.dp,
                            color = if (active) Color(0xFFC96442) else ChatColors.inputBorder,
                            shape = shape,
                        )
                        .clickable {
                            if (selectedSource != source) {
                                selectedSource = source
                                prefs.edit().putString(KEY_SELECTED_SOURCE, source.name).apply()
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = source.label,
                        fontSize = 12.5.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) Color.White else ChatColors.primaryText,
                    )
                }
            }
        }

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clip(CircleShape)
                    .background(Color(0xFFEFECE5))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (isLoading) Color(0xFFC96442) else Color(0xFF2E8B57)),
                )
                Text(
                    text = buildString {
                        append("${selectedSource.label} · ${catalog.size} 项")
                        if (isLoading) append(" · 同步中")
                        else if (needsTranslation && isTranslating) append(" · 翻译中")
                    },
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = ChatColors.primaryText.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (timeLabel != null) {
                Text(
                    text = "$timeLabel 更新",
                    fontSize = 11.sp,
                    color = ChatColors.tertiaryText,
                )
            }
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
                .clip(RoundedCornerShape(16.dp))
                .background(ChatColors.inputBg)
                .border(0.75.dp, ChatColors.inputBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 11.dp),
        ) {
            Icon(
                AppIcons.Search,
                contentDescription = null,
                tint = ChatColors.tertiaryText,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(9.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = "搜索 ${catalog.size} 个 MCP 服务（如 fetch、高德、memory）",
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
            if (searchQuery.isNotEmpty()) {
                Icon(
                    AppIcons.Close,
                    contentDescription = "清空搜索",
                    tint = ChatColors.tertiaryText,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable { searchQuery = "" },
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
                val shape = androidx.compose.foundation.shape.CircleShape
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(
                            if (selected) ChatColors.primaryText else ChatColors.inputBg,
                        )
                        .border(
                            width = 0.75.dp,
                            color = if (selected) ChatColors.primaryText else ChatColors.inputBorder,
                            shape = shape,
                        )
                        .clickable { selectedCategory = cat }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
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
                    text = "正在同步 ${selectedSource.label} MCP 服务…",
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
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                displayedItems.forEach { entry ->
                    val isInstalled = entry.id in installedIds
                    val shownDesc = translatedDescriptions[entry.id] ?: entry.description
                    val cardShape = RoundedCornerShape(18.dp)
                    val isOfficialArtwork = isOfficialBrandArtwork(entry.icon)
                    val (iconTint, iconBg) = if (isOfficialArtwork) {
                        Color.Unspecified to Color.White
                    } else {
                        marketplaceIconStyle(entry.icon)
                    }
                    val subtitleText = buildString {
                        append(entry.sourceLabel)
                        if (entry.needsConfig) append(" · 需配置密钥")
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(1.5.dp, cardShape, clip = false)
                            .clip(cardShape)
                            .background(ChatColors.inputBg)
                            .border(0.75.dp, ChatColors.inputBorder, cardShape)
                            .clickable {
                                configValue = ""
                                workspaceIdValue = ""
                                detailEntry = entry
                            }
                            .padding(horizontal = 15.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .shadow(if (isOfficialArtwork) 2.dp else 0.dp, RoundedCornerShape(13.dp), clip = false)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(iconBg)
                                    .border(0.75.dp, Color(0xFFEAE4D8), RoundedCornerShape(13.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = entry.icon,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = entry.title,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ChatColors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = subtitleText,
                                    fontSize = 11.5.sp,
                                    color = if (entry.needsConfig) Color(0xFFC96442) else ChatColors.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Text(
                                text = if (isInstalled) "已添加" else "添加",
                                fontSize = if (isInstalled) 12.5.sp else 13.5.sp,
                                fontWeight = if (isInstalled) FontWeight.Medium else FontWeight.SemiBold,
                                color = if (isInstalled) Color(0xFF2E8B57) else Color(0xFFC96442),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (isInstalled || entry.needsConfig) {
                                            configValue = ""
                                            workspaceIdValue = ""
                                            detailEntry = entry
                                        } else {
                                            installEntry(entry)
                                        }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                            )
                        }

                        Text(
                            text = shownDesc,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = ChatColors.secondaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )

                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = Color(0xFFF0ECE3),
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            MarketplaceBadge(
                                label = if (entry.isStdio) "STDIO" else "HTTP",
                                tint = ChatColors.secondaryText,
                                bg = Color(0xFFF2EEE5),
                            )
                            Text(
                                text = entry.transportSummary,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = ChatColors.tertiaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "详情",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = ChatColors.secondaryText,
                                )
                                Icon(
                                    imageVector = AppIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = ChatColors.tertiaryText,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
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

    detailEntry?.let { entry ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val isInstalled = entry.id in installedIds
        val shownDesc = translatedDescriptions[entry.id] ?: entry.description
        val isOfficialArtwork = isOfficialBrandArtwork(entry.icon)
        val (iconTint, iconBg) = if (isOfficialArtwork) {
            Color.Unspecified to Color.White
        } else {
            marketplaceIconStyle(entry.icon)
        }
        ModalBottomSheet(
            onDismissRequest = { detailEntry = null },
            sheetState = sheetState,
            containerColor = ChatColors.background,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .shadow(2.dp, RoundedCornerShape(15.dp), clip = false)
                            .clip(RoundedCornerShape(15.dp))
                            .background(iconBg)
                            .border(0.75.dp, Color(0xFFEAE4D8), RoundedCornerShape(15.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = entry.icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.title,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = ChatColors.primaryText,
                        )
                        Text(
                            text = entry.sourceLabel,
                            fontSize = 12.sp,
                            color = ChatColors.secondaryText,
                        )
                    }
                }

                Text(
                    text = shownDesc,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    color = ChatColors.primaryText.copy(alpha = 0.85f),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFEFECE5))
                        .clickable {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                as android.content.ClipboardManager
                            cb.setPrimaryClip(
                                android.content.ClipData.newPlainText("mcp_cmd", entry.transportSummary),
                            )
                            Toast.makeText(context, "已复制接入命令", Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = if (entry.isStdio) AppIcons.Code else AppIcons.Link,
                        contentDescription = null,
                        tint = ChatColors.secondaryText,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = entry.transportSummary,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = ChatColors.primaryText,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "复制",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFC96442),
                    )
                }

                if (!isInstalled && entry.needsConfig) {
                    val label = entry.requiredEnvKey ?: "连接参数"
                    val hint = entry.requiredEnvHint ?: entry.requiredArgHint.orEmpty()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (entry.bailianServiceName != null) {
                            DialogTextField(
                                value = workspaceIdValue,
                                onValueChange = { workspaceIdValue = it },
                                placeholder = "百炼 Workspace ID（选填，默认 default）",
                                singleLine = true,
                            )
                        }
                        Text(
                            text = hint,
                            fontSize = 12.sp,
                            color = ChatColors.secondaryText,
                        )
                        DialogTextField(
                            value = configValue,
                            onValueChange = { configValue = it },
                            placeholder = label,
                            singleLine = true,
                        )
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isInstalled) Color(0xFFEFECE5) else ChatColors.primaryText,
                        )
                        .clickable {
                            if (isInstalled) {
                                mcpRepository.delete(entry.id)
                                Toast.makeText(context, "已从 MCP 集成中移除 ${entry.id}", Toast.LENGTH_SHORT).show()
                                detailEntry = null
                            } else {
                                installEntry(
                                    entry = entry,
                                    extraValue = configValue.takeIf { entry.needsConfig },
                                    workspaceId = workspaceIdValue.takeIf { entry.bailianServiceName != null },
                                )
                                detailEntry = null
                            }
                        },
                ) {
                    Text(
                        text = if (isInstalled) "已添加 · 点击移出集成" else "添加到 MCP 集成",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isInstalled) ChatColors.secondaryText else ChatColors.background,
                    )
                }
            }
        }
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

private fun isOfficialBrandArtwork(icon: ImageVector): Boolean =
    icon === AppIcons.BrandMCP ||
        icon === AppIcons.BrandGitHub ||
        icon === AppIcons.BrandFigma ||
        icon === AppIcons.BrandNotion ||
        icon === AppIcons.BrandCloudflare ||
        icon === AppIcons.BrandExa ||
        icon === AppIcons.BrandTavily ||
        icon === AppIcons.BrandFirecrawl

private fun marketplaceIconStyle(icon: ImageVector): Pair<Color, Color> = when (icon) {
    AppIcons.Web -> Color(0xFF2B7DE9) to Color(0xFF2B7DE9).copy(alpha = 0.12f)
    AppIcons.Folder, AppIcons.Description -> Color(0xFFD9822B) to Color(0xFFD9822B).copy(alpha = 0.12f)
    AppIcons.Code -> Color(0xFF5E5CE6) to Color(0xFF5E5CE6).copy(alpha = 0.12f)
    AppIcons.Database -> Color(0xFF1E8E6E) to Color(0xFF1E8E6E).copy(alpha = 0.12f)
    else -> Color(0xFFC96442) to Color(0xFFC96442).copy(alpha = 0.12f)
}
