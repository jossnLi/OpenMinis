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
import com.openminis.app.data.repository.ImportSource
import com.openminis.app.data.repository.ProviderRepository
import com.openminis.app.data.repository.SkillRepository
import com.openminis.app.data.model.LLMMessage
import com.openminis.app.data.model.ThinkingLevel
import com.openminis.app.ui.chat.TitleCandidates
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.ChatColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale

private val ANTHROPIC_SKILLS_API_URLS = listOf(
    "https://api.github.com/repos/anthropics/skills/contents/skills",
)

private val CN_SKILLS_MIRRORS = listOf(
    "https://fastly.jsdelivr.net/gh/shishirui/awesome-claude-skills-zh@main/README.md",
    "https://cdn.jsdelivr.net/gh/shishirui/awesome-claude-skills-zh@main/README.md",
    "https://ghfast.top/https://raw.githubusercontent.com/shishirui/awesome-claude-skills-zh/main/README.md",
    "https://raw.githubusercontent.com/shishirui/awesome-claude-skills-zh/main/README.md",
)

private val CN_SKILLS_EXTRA_MIRRORS = listOf(
    "https://fastly.jsdelivr.net/gh/lingxling/awesome-skills-cn@main/README.md",
    "https://cdn.jsdelivr.net/gh/lingxling/awesome-skills-cn@main/README.md",
    "https://ghfast.top/https://raw.githubusercontent.com/lingxling/awesome-skills-cn/main/README.md",
    "https://raw.githubusercontent.com/lingxling/awesome-skills-cn/main/README.md",
)

private val VOLTAGENT_SKILLS_MIRRORS = listOf(
    "https://fastly.jsdelivr.net/gh/VoltAgent/awesome-agent-skills@main/README.md",
    "https://cdn.jsdelivr.net/gh/VoltAgent/awesome-agent-skills@main/README.md",
    "https://ghfast.top/https://raw.githubusercontent.com/VoltAgent/awesome-agent-skills/main/README.md",
    "https://raw.githubusercontent.com/VoltAgent/awesome-agent-skills/main/README.md",
)

private val CLAUDE_SKILLS_MIRRORS = listOf(
    "https://fastly.jsdelivr.net/gh/travisvn/awesome-claude-skills@main/README.md",
    "https://cdn.jsdelivr.net/gh/travisvn/awesome-claude-skills@main/README.md",
    "https://ghfast.top/https://raw.githubusercontent.com/travisvn/awesome-claude-skills/main/README.md",
    "https://raw.githubusercontent.com/travisvn/awesome-claude-skills/main/README.md",
)

private val JACKYST_SKILLS_MIRRORS = listOf(
    "https://fastly.jsdelivr.net/gh/JackyST0/awesome-agent-skills@main/README.md",
    "https://cdn.jsdelivr.net/gh/JackyST0/awesome-agent-skills@main/README.md",
    "https://ghfast.top/https://raw.githubusercontent.com/JackyST0/awesome-agent-skills/main/README.md",
    "https://raw.githubusercontent.com/JackyST0/awesome-agent-skills/main/README.md",
)

private const val SKILL_PREFS_NAME = "skill_marketplace_cache_v1"
private const val SKILL_I18N_PREFS_NAME = "skill_marketplace_i18n_cache_v1"
private const val KEY_SELECTED_SKILL_SOURCE = "selected_skill_source"
private const val KEY_CACHE_ANTHROPIC = "cache_anthropic_json"
private const val KEY_CACHE_CN = "cache_cn_md"
private const val KEY_CACHE_CN_EXTRA = "cache_cn_extra_md"
private const val KEY_CACHE_VOLTAGENT = "cache_voltagent_md"
private const val KEY_CACHE_CLAUDE = "cache_claude_md"
private const val KEY_CACHE_JACKYST = "cache_jackyst_md"
private const val SKILL_PAGE_SIZE = 50

private val SkillCJKRegex = Regex("[\\u4E00-\\u9FFF]")
private val SkillEmojiStripRegex = Regex(
    """[\uD83C-\uDBFF\uDC00-\uDFFF\u2600-\u27BF\uFE00-\uFE0F\u200D\u20E3]+""",
)
private val SkillBulletRegex = Regex(
    """^\s*[-*]\s+(?:\*\*)?\[([^\]]+)]\(([^)]+)\)(?:\*\*)?(.*)$""",
)
private val SkillBadgeStripRegex = Regex("""\[!\[[^\]]*]\([^)]*\)]\([^)]*\)""")

private enum class SkillDataSource(val label: String) {
    ANTHROPIC("Anthropic 官方"),
    CN_CURATED("中文精选"),
    VOLTAGENT("VoltAgent 生态"),
    CLAUDE_ECOSYSTEM("Claude 生态"),
}

private enum class SkillCategory(val label: String) {
    ALL("全部"),
    OFFICIAL("官方/精选"),
    DEV("开发工程"),
    DOCS("文档创作"),
}

private data class MarketplaceSkillEntry(
    val id: String,
    val title: String,
    val description: String,
    val isOfficial: Boolean,
    val icon: ImageVector,
    val sourceUrl: String,
    val sourceLabel: String,
    val rawSkillMdUrl: String? = null,
    val isDev: Boolean = false,
    val isDocs: Boolean = false,
) {
    val repoSummary: String
        get() = sourceUrl
            .removePrefix("https://github.com/")
            .removePrefix("https://")
}

private fun stripSkillEmojis(text: String): String =
    SkillEmojiStripRegex.replace(text, "").replace(Regex("""\s{2,}"""), " ").trim()

private fun resolveSkillIcon(title: String, desc: String, isOfficial: Boolean): ImageVector {
    val text = "$title $desc".lowercase()
    return when {
        text.contains("github") -> AppIcons.BrandGitHub
        text.contains("figma") -> AppIcons.BrandFigma
        text.contains("notion") -> AppIcons.BrandNotion
        text.contains("cloudflare") -> AppIcons.BrandCloudflare
        text.contains("claude") || isOfficial -> AppIcons.BrandClaude
        text.contains("docx") || text.contains("pdf") || text.contains("ppt") ||
            text.contains("文档") || text.contains("写作") || text.contains("周报") -> AppIcons.Description
        text.contains("code") || text.contains("git") || text.contains("debug") ||
            text.contains("tdd") || text.contains("开发") || text.contains("代码") ||
            text.contains("前端") || text.contains("测试") -> AppIcons.Code
        text.contains("data") || text.contains("sql") || text.contains("excel") ||
            text.contains("数据") -> AppIcons.Database
        text.contains("web") || text.contains("browser") || text.contains("search") ||
            text.contains("抓取") || text.contains("网页") -> AppIcons.Web
        else -> AppIcons.Extension
    }
}

private suspend fun fetchSkillUrlText(url: String): String = withContext(Dispatchers.IO) {
    val request = Request.Builder()
        .url(url)
        .header("Cache-Control", "no-cache")
        .header("User-Agent", "OpenMinis-Android")
        .build()
    mcpOAuthHttp.newCall(request).execute().use { response ->
        if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
        response.body?.string()?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Empty response")
    }
}

private suspend fun fetchFirstSkillText(urls: List<String>): String? {
    for (url in urls) {
        val text = runCatching { fetchSkillUrlText(url) }.getOrNull()
        if (!text.isNullOrBlank()) return text
    }
    return null
}

private suspend fun fetchAnthropicSkillsJson(): String? = withContext(Dispatchers.IO) {
    val listingJson = fetchFirstSkillText(ANTHROPIC_SKILLS_API_URLS) ?: return@withContext null
    val dirArray = runCatching { JSONArray(listingJson) }.getOrNull() ?: return@withContext null

    val names = mutableListOf<Pair<String, String>>()
    for (i in 0 until dirArray.length()) {
        val obj = dirArray.optJSONObject(i) ?: continue
        if (obj.optString("type") == "dir") {
            val name = obj.optString("name", "").trim()
            val htmlUrl = obj.optString("html_url", "").trim()
            if (name.isNotEmpty()) names += name to htmlUrl
        }
    }
    if (names.isEmpty()) return@withContext null

    val result = JSONArray()
    coroutineScope {
        names.map { (name, htmlUrl) ->
            async {
                val mdUrls = listOf(
                    "https://fastly.jsdelivr.net/gh/anthropics/skills@main/skills/$name/SKILL.md",
                    "https://cdn.jsdelivr.net/gh/anthropics/skills@main/skills/$name/SKILL.md",
                    "https://raw.githubusercontent.com/anthropics/skills/main/skills/$name/SKILL.md",
                )
                val md = fetchFirstSkillText(mdUrls)
                val parsed = md?.let { SkillRepository.parseSkillMd(it) }
                JSONObject().apply {
                    put("id", name)
                    put("title", parsed?.name?.ifBlank { name } ?: name)
                    put("description", stripSkillEmojis(parsed?.description.orEmpty().ifBlank { "Anthropic 官方参考技能：$name" }))
                    put("sourceUrl", htmlUrl.ifBlank { "https://github.com/anthropics/skills/tree/main/skills/$name" })
                    put("rawSkillMdUrl", mdUrls.first())
                }
            }
        }.awaitAll()
    }.forEach { result.put(it) }

    result.toString()
}

private fun parseAnthropicSkillsCache(rawJson: String?): List<MarketplaceSkillEntry> {
    if (rawJson.isNullOrBlank()) return emptyList()
    val arr = runCatching { JSONArray(rawJson) }.getOrNull() ?: return emptyList()
    val entries = mutableListOf<MarketplaceSkillEntry>()
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val id = obj.optString("id", "").trim()
        if (id.isEmpty()) continue
        val title = obj.optString("title", id).trim().ifEmpty { id }
        val desc = obj.optString("description", "").trim().ifBlank { "Anthropic 官方参考技能" }
        val sourceUrl = obj.optString("sourceUrl", "")
        val rawSkillMdUrl = obj.optString("rawSkillMdUrl", "").takeIf { it.isNotBlank() }
        val text = "$title $desc".lowercase()
        entries += MarketplaceSkillEntry(
            id = id,
            title = title,
            description = desc,
            isOfficial = true,
            icon = resolveSkillIcon(title, desc, isOfficial = true),
            sourceUrl = sourceUrl,
            sourceLabel = "Anthropic · 官方技能",
            rawSkillMdUrl = rawSkillMdUrl,
            isDev = text.contains("code") || text.contains("api") || text.contains("frontend") || text.contains("test"),
            isDocs = text.contains("doc") || text.contains("pdf") || text.contains("pptx") || text.contains("xlsx") || text.contains("brand"),
        )
    }
    return entries
}

private fun parseSkillMarkdownList(
    markdown: String?,
    sourceLabel: String,
    isOfficialSource: Boolean = false,
): List<MarketplaceSkillEntry> {
    if (markdown.isNullOrBlank()) return emptyList()
    val entries = mutableListOf<MarketplaceSkillEntry>()
    val seenIds = mutableSetOf<String>()
    var inIgnoredSection = false

    markdown.lineSequence().forEach { rawLine ->
        val line = rawLine.trim()
        if (line.startsWith("#")) {
            val lower = line.lowercase()
            inIgnoredSection = lower.contains("contributing") ||
                lower.contains("license") ||
                lower.contains("contents") ||
                lower.contains("table of contents") ||
                lower.contains("目录") ||
                lower.contains("star history")
            return@forEach
        }
        if (inIgnoredSection) return@forEach

        // 1) Bullet item: - **[Name](url)** - desc
        val bullet = SkillBulletRegex.find(line)
        if (bullet != null) {
            val rawTitle = stripSkillEmojis(bullet.groupValues[1])
            val link = bullet.groupValues[2].trim()
            var tail = SkillBadgeStripRegex.replace(bullet.groupValues[3], "")
            tail = tail.replace(Regex("""\s*\(\[[^\]]*]\([^)]*\)\)"""), "")
            if (!link.startsWith("http")) return@forEach
            if (rawTitle.isEmpty() || link.startsWith("#")) return@forEach

            val sepIdx = tail.indexOf(" - ").takeIf { it >= 0 }
                ?: tail.indexOf(" — ").takeIf { it >= 0 }
                ?: tail.indexOf(" – ").takeIf { it >= 0 }
                ?: tail.indexOf("：").takeIf { it >= 0 }
                ?: tail.indexOf(": ").takeIf { it >= 0 }
                ?: return@forEach
            val sepLen = if (tail.substring(sepIdx).startsWith("：")) 1 else 3
            val desc = stripSkillEmojis(
                tail.substring(sepIdx + sepLen)
                    .replace(Regex("""\[([^\]]+)]\([^)]+\)"""), "$1"),
            )
            if (desc.length < 4) return@forEach

            val slug = rawTitle.substringAfterLast('/').lowercase()
                .replace(Regex("""[^a-z0-9\u4e00-\u9fff]+"""), "-")
                .trim('-')
                .ifEmpty { return@forEach }
            if (!seenIds.add(slug)) return@forEach

            val lowerText = "$rawTitle $desc".lowercase()
            entries += MarketplaceSkillEntry(
                id = slug,
                title = rawTitle,
                description = desc,
                isOfficial = isOfficialSource || lowerText.contains("anthropic") || lowerText.contains("官方"),
                icon = resolveSkillIcon(rawTitle, desc, isOfficialSource),
                sourceUrl = link,
                sourceLabel = sourceLabel,
                isDev = lowerText.contains("code") || lowerText.contains("git") || lowerText.contains("tdd") ||
                    lowerText.contains("开发") || lowerText.contains("调试") || lowerText.contains("测试"),
                isDocs = lowerText.contains("doc") || lowerText.contains("pdf") || lowerText.contains("write") ||
                    lowerText.contains("文档") || lowerText.contains("写作") || lowerText.contains("周报") || lowerText.contains("prd"),
            )
            return@forEach
        }

        // 2) Markdown table row: | Name | Type | Description | ... | [GitHub](url) |
        if (line.startsWith("|") && !line.startsWith("| ---") && !line.startsWith("|---")) {
            val cols = line.split("|").map { it.trim() }.filter { it.isNotEmpty() }
            if (cols.size >= 4) {
                val urlMatch = Regex("""\((https://github\.com/[^)]+)\)""").find(line) ?: return@forEach
                val link = urlMatch.groupValues[1].trim()
                val rawTitle = stripSkillEmojis(cols[0].replace(Regex("""\[([^\]]+)]\([^)]+\)"""), "$1"))
                val desc = stripSkillEmojis(
                    cols.getOrNull(2).orEmpty().replace(Regex("""\[([^\]]+)]\([^)]+\)"""), "$1"),
                )
                if (rawTitle.equals("Name", ignoreCase = true) || rawTitle.isEmpty() || desc.length < 4) return@forEach
                val slug = rawTitle.lowercase().replace(Regex("""[^a-z0-9]+"""), "-").trim('-').ifEmpty { return@forEach }
                if (!seenIds.add(slug)) return@forEach
                val lowerText = "$rawTitle $desc".lowercase()
                entries += MarketplaceSkillEntry(
                    id = slug,
                    title = rawTitle,
                    description = desc,
                    isOfficial = isOfficialSource,
                    icon = resolveSkillIcon(rawTitle, desc, isOfficialSource),
                    sourceUrl = link,
                    sourceLabel = sourceLabel,
                    isDev = lowerText.contains("code") || lowerText.contains("dev") || lowerText.contains("test") || lowerText.contains("debug"),
                    isDocs = lowerText.contains("doc") || lowerText.contains("write") || lowerText.contains("pdf"),
                )
            }
        }
    }
    return entries
}

private fun resolveSkillLanguageTag(context: Context): String {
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

private suspend fun translateSkillBatchViaLLM(
    providerRepository: ProviderRepository?,
    context: Context,
    texts: List<String>,
    targetLangTag: String,
): List<String>? {
    if (providerRepository == null || texts.isEmpty()) return null
    val candidates = TitleCandidates.forSession(
        repo = providerRepository,
        sessionId = "skill-marketplace-i18n",
        primary = null,
        sessionModelId = null,
    )
    if (candidates.isEmpty()) return null
    val inputJson = JSONArray(texts).toString()
    val prompt = "Translate every string in the JSON array below into '$targetLangTag'. " +
        "Keep technical terms accurate. Do NOT include any emojis. " +
        "Return ONLY a valid JSON array of strings with length ${texts.size}.\n\n$inputJson"
    return TitleCandidates.walk(candidates, origin = "skill-marketplace-translate") { entry ->
        val provider = TitleCandidates.providerFor(
            repo = providerRepository,
            context = context,
            entry = entry,
            sessionId = "skill-marketplace-i18n",
        ) ?: return@walk null
        val response = provider.sendMessage(
            messages = listOf(LLMMessage(role = LLMMessage.Role.USER, content = prompt)),
            systemPrompt = "You are a concise technical translator. Output only a valid JSON array of translated strings.",
            maxTokens = if (entry.model.supportsReasoning == true) 4096 else 2048,
            temperature = null,
            thinkingLevel = ThinkingLevel.OFF,
        )
        val raw = response.text
        val s = raw.indexOf('[')
        val e = raw.lastIndexOf(']')
        if (s < 0 || e <= s) return@walk null
        val arr = runCatching { JSONArray(raw.substring(s, e + 1)) }.getOrNull() ?: return@walk null
        if (arr.length() != texts.size) return@walk null
        List(texts.size) { idx -> stripSkillEmojis(arr.optString(idx, "")) }
    }
}

private suspend fun translateSkillBatchFallback(
    texts: List<String>,
    targetLangTag: String,
): List<String>? = withContext(Dispatchers.IO) {
    if (texts.isEmpty()) return@withContext emptyList()
    runCatching {
        val joined = texts.joinToString("\n") { it.replace("\n", " ") }
        val encoded = URLEncoder.encode(joined, "UTF-8")
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=en&tl=$targetLangTag&dt=t&q=$encoded"
        val req = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()
        mcpOAuthHttp.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            val body = resp.body?.string() ?: return@runCatching null
            val segments = JSONArray(body).optJSONArray(0) ?: return@runCatching null
            val sb = StringBuilder()
            for (i in 0 until segments.length()) {
                sb.append(segments.optJSONArray(i)?.optString(0, "").orEmpty())
            }
            val lines = sb.toString().split("\n")
            if (lines.size == texts.size) lines.map { stripSkillEmojis(it) } else null
        }
    }.getOrNull()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkillMarketplaceScreen(
    skillRepository: SkillRepository,
    providerRepository: ProviderRepository? = null,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences(SKILL_PREFS_NAME, Context.MODE_PRIVATE) }
    val translationPrefs = remember {
        context.getSharedPreferences(SKILL_I18N_PREFS_NAME, Context.MODE_PRIVATE)
    }

    val targetLangTag = remember { resolveSkillLanguageTag(context) }
    val needsTranslation = remember(targetLangTag) {
        !targetLangTag.startsWith("en", ignoreCase = true)
    }

    val existingSkills by skillRepository.skills.collectAsState()
    val installedIds = remember(existingSkills) {
        existingSkills.flatMap { listOf(it.id.lowercase(), it.name.lowercase()) }.toSet()
    }

    var selectedSource by remember {
        val saved = prefs.getString(KEY_SELECTED_SKILL_SOURCE, null)
        val initial = SkillDataSource.entries.firstOrNull { it.name == saved }
            ?: SkillDataSource.ANTHROPIC
        mutableStateOf(initial)
    }

    fun readCachedSkills(source: SkillDataSource): List<MarketplaceSkillEntry> = when (source) {
        SkillDataSource.ANTHROPIC ->
            parseAnthropicSkillsCache(prefs.getString(KEY_CACHE_ANTHROPIC, null))
        SkillDataSource.CN_CURATED -> {
            val a = parseSkillMarkdownList(prefs.getString(KEY_CACHE_CN, null), "awesome-claude-skills-zh")
            val b = parseSkillMarkdownList(prefs.getString(KEY_CACHE_CN_EXTRA, null), "awesome-skills-cn")
            val seen = a.map { it.id }.toMutableSet()
            a + b.filter { seen.add(it.id) }
        }
        SkillDataSource.VOLTAGENT ->
            parseSkillMarkdownList(prefs.getString(KEY_CACHE_VOLTAGENT, null), "VoltAgent/awesome-agent-skills")
        SkillDataSource.CLAUDE_ECOSYSTEM -> {
            val a = parseSkillMarkdownList(prefs.getString(KEY_CACHE_CLAUDE, null), "awesome-claude-skills")
            val b = parseSkillMarkdownList(prefs.getString(KEY_CACHE_JACKYST, null), "JackyST0/awesome-agent-skills")
            val seen = a.map { it.id }.toMutableSet()
            a + b.filter { seen.add(it.id) }
        }
    }

    var catalog by remember { mutableStateOf(readCachedSkills(selectedSource)) }
    var isLoading by remember { mutableStateOf(false) }
    var installingId by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(SkillCategory.ALL) }
    var visibleCount by remember(searchQuery, selectedCategory, selectedSource) {
        mutableIntStateOf(SKILL_PAGE_SIZE)
    }
    var detailEntry by remember { mutableStateOf<MarketplaceSkillEntry?>(null) }
    var translatedDescriptions by remember(targetLangTag) { mutableStateOf<Map<String, String>>(emptyMap()) }

    LaunchedEffect(selectedSource, refreshTrigger) {
        catalog = readCachedSkills(selectedSource)
        isLoading = true
        errorMessage = null
        try {
            val parsed: List<MarketplaceSkillEntry> = when (selectedSource) {
                SkillDataSource.ANTHROPIC -> {
                    val json = fetchAnthropicSkillsJson()
                    if (!json.isNullOrBlank()) {
                        prefs.edit().putString(KEY_CACHE_ANTHROPIC, json).apply()
                        parseAnthropicSkillsCache(json)
                    } else {
                        catalog
                    }
                }
                SkillDataSource.CN_CURATED -> {
                    val (md1, md2) = coroutineScope {
                        val j1 = async { fetchFirstSkillText(CN_SKILLS_MIRRORS) }
                        val j2 = async { fetchFirstSkillText(CN_SKILLS_EXTRA_MIRRORS) }
                        j1.await() to j2.await()
                    }
                    prefs.edit().apply {
                        if (md1 != null) putString(KEY_CACHE_CN, md1)
                        if (md2 != null) putString(KEY_CACHE_CN_EXTRA, md2)
                    }.apply()
                    val a = parseSkillMarkdownList(md1, "awesome-claude-skills-zh")
                    val b = parseSkillMarkdownList(md2, "awesome-skills-cn")
                    val seen = a.map { it.id }.toMutableSet()
                    val merged = a + b.filter { seen.add(it.id) }
                    merged.ifEmpty { catalog }
                }
                SkillDataSource.VOLTAGENT -> {
                    val md = fetchFirstSkillText(VOLTAGENT_SKILLS_MIRRORS)
                    if (!md.isNullOrBlank()) {
                        prefs.edit().putString(KEY_CACHE_VOLTAGENT, md).apply()
                        parseSkillMarkdownList(md, "VoltAgent/awesome-agent-skills")
                    } else {
                        catalog
                    }
                }
                SkillDataSource.CLAUDE_ECOSYSTEM -> {
                    val (md1, md2) = coroutineScope {
                        val j1 = async { fetchFirstSkillText(CLAUDE_SKILLS_MIRRORS) }
                        val j2 = async { fetchFirstSkillText(JACKYST_SKILLS_MIRRORS) }
                        j1.await() to j2.await()
                    }
                    prefs.edit().apply {
                        if (md1 != null) putString(KEY_CACHE_CLAUDE, md1)
                        if (md2 != null) putString(KEY_CACHE_JACKYST, md2)
                    }.apply()
                    val a = parseSkillMarkdownList(md1, "awesome-claude-skills")
                    val b = parseSkillMarkdownList(md2, "JackyST0/awesome-agent-skills")
                    val seen = a.map { it.id }.toMutableSet()
                    val merged = a + b.filter { seen.add(it.id) }
                    merged.ifEmpty { catalog }
                }
            }
            if (parsed.isNotEmpty()) {
                catalog = parsed
            } else {
                errorMessage = "${selectedSource.label} 同步失败，请检查网络或切换其他数据源"
            }
        } catch (e: Exception) {
            errorMessage = "${selectedSource.label} 同步失败：${e.message ?: "网络异常"}"
        } finally {
            isLoading = false
        }
    }

    val filteredCatalog = remember(catalog, searchQuery, selectedCategory) {
        catalog.filter { entry ->
            val matchesCat = when (selectedCategory) {
                SkillCategory.ALL -> true
                SkillCategory.OFFICIAL -> entry.isOfficial
                SkillCategory.DEV -> entry.isDev
                SkillCategory.DOCS -> entry.isDocs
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

    LaunchedEffect(displayedItems, targetLangTag, needsTranslation) {
        if (!needsTranslation || displayedItems.isEmpty()) return@LaunchedEffect
        val cachedUpdates = mutableMapOf<String, String>()
        val missing = mutableListOf<MarketplaceSkillEntry>()
        displayedItems.forEach { entry ->
            if (translatedDescriptions.containsKey(entry.id)) return@forEach
            if (targetLangTag.startsWith("zh", ignoreCase = true) &&
                SkillCJKRegex.containsMatchIn(entry.description)
            ) {
                return@forEach
            }
            val cached = translationPrefs.getString("${targetLangTag}_${entry.id}", null)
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

        missing.chunked(20).forEach { batch ->
            val texts = batch.map { it.description }
            val outs = translateSkillBatchViaLLM(providerRepository, context, texts, targetLangTag)
                ?: translateSkillBatchFallback(texts, targetLangTag)
            if (outs != null && outs.size == batch.size) {
                val newly = mutableMapOf<String, String>()
                val editor = translationPrefs.edit()
                batch.forEachIndexed { idx, entry ->
                    val out = outs[idx]
                    if (out.isNotBlank()) {
                        newly[entry.id] = out
                        editor.putString("${targetLangTag}_${entry.id}", out)
                    }
                }
                editor.apply()
                if (newly.isNotEmpty()) {
                    translatedDescriptions = translatedDescriptions + newly
                }
            }
        }
    }

    fun installSkill(entry: MarketplaceSkillEntry) {
        if (installingId != null) return
        scope.launch {
            installingId = entry.id
            try {
                val localizedDesc = translatedDescriptions[entry.id] ?: entry.description
                var installed = false
                if (!entry.rawSkillMdUrl.isNullOrBlank()) {
                    val mdText = runCatching { fetchSkillUrlText(entry.rawSkillMdUrl) }.getOrNull()
                    if (!mdText.isNullOrBlank()) {
                        installed = skillRepository.importFromContent(
                            content = mdText,
                            source = ImportSource.GITHUB,
                            sourceURL = entry.sourceUrl,
                        ) != null
                    }
                }
                if (!installed && entry.sourceUrl.contains("/tree/")) {
                    installed = runCatching {
                        skillRepository.importFromGitHub(entry.sourceUrl) != null
                    }.getOrDefault(false)
                }
                if (!installed) {
                    val body = buildString {
                        appendLine("# ${entry.title}")
                        appendLine()
                        appendLine(localizedDesc)
                        appendLine()
                        appendLine("## 来源与参考")
                        appendLine("- 数据源：${entry.sourceLabel}")
                        appendLine("- 仓库地址：${entry.sourceUrl}")
                    }
                    skillRepository.add(
                        name = entry.id,
                        description = localizedDesc,
                        body = body,
                        source = ImportSource.GITHUB,
                        sourceURL = entry.sourceUrl,
                    )
                    installed = true
                }
                val msg = if (installed) "已添加技能 ${entry.title}" else "添加失败，请重试"
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            } finally {
                installingId = null
            }
        }
    }

    SettingsScaffold(
        title = "技能广场",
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
            SkillDataSource.entries.forEach { source ->
                val active = source == selectedSource
                val shape = RoundedCornerShape(12.dp)
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(if (active) Color(0xFFC96442) else ChatColors.inputBg)
                        .border(
                            width = 0.75.dp,
                            color = if (active) Color(0xFFC96442) else ChatColors.inputBorder,
                            shape = shape,
                        )
                        .clickable {
                            if (selectedSource != source) {
                                selectedSource = source
                                prefs.edit().putString(KEY_SELECTED_SKILL_SOURCE, source.name).apply()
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
                        .clickable { refreshTrigger++ }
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
                        text = "搜索 ${catalog.size} 个技能（如 pdf、前端、周报）",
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
                    textStyle = TextStyle(fontSize = 13.5.sp, color = ChatColors.primaryText),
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
            SkillCategory.entries.forEach { cat ->
                val selected = cat == selectedCategory
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) ChatColors.primaryText else ChatColors.inputBg)
                        .border(
                            width = 0.75.dp,
                            color = if (selected) ChatColors.primaryText else ChatColors.inputBorder,
                            shape = CircleShape,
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
                    text = "正在同步 ${selectedSource.label} 技能列表…",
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
                    AppIcons.Extension,
                    contentDescription = null,
                    tint = ChatColors.tertiaryText,
                    modifier = Modifier.size(32.dp),
                )
                Text(
                    text = if (catalog.isEmpty()) "暂未获取到技能数据，请点击重试" else "没有匹配的技能",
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
                    val isInstalled = entry.id.lowercase() in installedIds ||
                        entry.title.lowercase() in installedIds
                    val isBusy = installingId == entry.id
                    val shownDesc = translatedDescriptions[entry.id] ?: entry.description
                    val cardShape = RoundedCornerShape(18.dp)
                    val isBrandIcon = entry.icon === AppIcons.BrandClaude ||
                        entry.icon === AppIcons.BrandGitHub ||
                        entry.icon === AppIcons.BrandFigma ||
                        entry.icon === AppIcons.BrandNotion ||
                        entry.icon === AppIcons.BrandCloudflare
                    val (iconTint, iconBg) = if (isBrandIcon) {
                        Color.Unspecified to Color.White
                    } else {
                        Color(0xFFC96442) to Color(0xFFC96442).copy(alpha = 0.12f)
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(1.5.dp, cardShape, clip = false)
                            .clip(cardShape)
                            .background(ChatColors.inputBg)
                            .border(0.75.dp, ChatColors.inputBorder, cardShape)
                            .clickable { detailEntry = entry }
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
                                    .shadow(if (isBrandIcon) 2.dp else 0.dp, RoundedCornerShape(13.dp), clip = false)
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
                                    text = entry.sourceLabel,
                                    fontSize = 11.5.sp,
                                    color = ChatColors.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = when {
                                    isBusy -> "添加中"
                                    isInstalled -> "已添加"
                                    else -> "添加"
                                },
                                fontSize = if (isInstalled) 12.5.sp else 13.5.sp,
                                fontWeight = if (isInstalled) FontWeight.Medium else FontWeight.SemiBold,
                                color = if (isInstalled) Color(0xFF2E8B57) else Color(0xFFC96442),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = !isBusy) {
                                        if (isInstalled) {
                                            detailEntry = entry
                                        } else {
                                            installSkill(entry)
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

                        HorizontalDivider(thickness = 0.5.dp, color = Color(0xFFF0ECE3))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFF2EEE5))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "SKILL.md",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = ChatColors.secondaryText,
                                )
                            }
                            Text(
                                text = entry.repoSummary,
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
                            .clickable { visibleCount += SKILL_PAGE_SIZE }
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
        val matchedLocal = existingSkills.firstOrNull {
            it.id.equals(entry.id, ignoreCase = true) ||
                it.name.equals(entry.title, ignoreCase = true) ||
                it.name.equals(entry.id, ignoreCase = true)
        }
        val isInstalled = matchedLocal != null
        val shownDesc = translatedDescriptions[entry.id] ?: entry.description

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
                            cb.setPrimaryClip(android.content.ClipData.newPlainText("skill_url", entry.sourceUrl))
                            Toast.makeText(context, "已复制仓库地址", Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Link,
                        contentDescription = null,
                        tint = ChatColors.secondaryText,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = entry.sourceUrl,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = ChatColors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "复制",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFC96442),
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isInstalled) Color(0xFFEFECE5) else ChatColors.primaryText)
                        .clickable {
                            if (matchedLocal != null) {
                                skillRepository.delete(matchedLocal.id)
                                Toast.makeText(context, "已移出技能 ${entry.title}", Toast.LENGTH_SHORT).show()
                                detailEntry = null
                            } else {
                                installSkill(entry)
                                detailEntry = null
                            }
                        },
                ) {
                    Text(
                        text = if (isInstalled) "已添加 · 点击移出技能" else "添加到本地技能",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isInstalled) ChatColors.secondaryText else ChatColors.background,
                    )
                }
            }
        }
    }
}
