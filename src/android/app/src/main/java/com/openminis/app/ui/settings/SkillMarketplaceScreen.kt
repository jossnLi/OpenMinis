package com.openminis.app.ui.settings

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    SettingsScaffold(
        title = "技能广场",
        onBack = onBack,
    ) {
        SkillMarketplaceContent(
            skillRepository = skillRepository,
            providerRepository = providerRepository,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkillMarketplaceContent(
    skillRepository: SkillRepository,
    providerRepository: ProviderRepository? = null,
    modifier: Modifier = Modifier,
) {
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
    val installedIndex = remember(existingSkills) {
        buildInstalledSkillIndex(existingSkills)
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
                            source = SkillRepository.ImportSource.URL,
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
                        source = SkillRepository.ImportSource.URL,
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

    Column(modifier = modifier.fillMaxWidth()) {
        if (errorMessage != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.08f))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Text(
                    text = errorMessage!!,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "重试",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clickable { refreshTrigger++ }
                        .padding(start = 10.dp),
                )
            }
        }

        ExtensionPaperSearchBar(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = "搜索 ${catalog.size} 个生态技能（如 pdf、前端）",
            modifier = Modifier.padding(top = 8.dp),
            trailingSlot = {
                ExtensionInlineSourceDropdown(
                    sourceLabel = selectedSource.label,
                    sources = SkillDataSource.entries.map { it to it.label },
                    selectedSource = selectedSource,
                    onSelectSource = { source ->
                        if (selectedSource != source) {
                            selectedSource = source
                            prefs.edit().putString(KEY_SELECTED_SKILL_SOURCE, source.name).apply()
                        }
                    },
                )
            },
        )

        ExtensionSoftCategoryTabs(
            categories = SkillCategory.entries.map { it to it.label },
            selectedCategory = selectedCategory,
            onSelectCategory = { selectedCategory = it },
            modifier = Modifier.padding(top = 4.dp),
        )

        if (isLoading && catalog.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 56.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "正在同步 ${selectedSource.label} 技能列表…",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else if (filteredCatalog.isEmpty()) {
            SettingsSection {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        AppIcons.Extension,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f),
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = if (catalog.isEmpty()) "暂未获取到技能数据，请点击重试" else "没有匹配的技能",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        } else {
            SettingsSection(header = "精选列表 · ${filteredCatalog.size} 项") {
                displayedItems.forEachIndexed { index, entry ->
                    val isInstalled = remember(entry, installedIndex) {
                        installedIndex.findMatch(entry) != null
                    }
                    val isBusy = installingId == entry.id
                    val shownDesc = translatedDescriptions[entry.id] ?: entry.description
                    val brand = resolveSkillBrandIcon(
                        name = entry.title,
                        sourceUrl = entry.sourceUrl,
                        importSource = SkillRepository.ImportSource.URL,
                    )

                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { detailEntry = entry }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ExtensionBrandGlyph(
                                icon = brand.icon,
                                isMonochrome = brand.isMonochrome,
                                size = 20.dp,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = shownDesc,
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = when {
                                    isBusy -> "添加中"
                                    isInstalled -> "已添加"
                                    else -> "添加"
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isInstalled) {
                                    Color(0xFF2F7D57)
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = !isBusy) {
                                        if (isInstalled) detailEntry = entry else installSkill(entry)
                                    }
                                    .padding(horizontal = 6.dp, vertical = 5.dp),
                            )
                        }
                        if (index < displayedItems.lastIndex) {
                            SettingsHairline(startInset = 44.dp)
                        }
                    }
                }
            }

            if (displayedItems.size < filteredCatalog.size) {
                val remaining = filteredCatalog.size - displayedItems.size
                SettingsSection {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { visibleCount += SKILL_PAGE_SIZE }
                            .padding(vertical = 13.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "加载更多（剩余 $remaining 项）",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    detailEntry?.let { entry ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val matchedLocal = remember(entry, installedIndex) {
            installedIndex.findMatch(entry)
        }
        val isInstalled = matchedLocal != null
        val shownDesc = translatedDescriptions[entry.id] ?: entry.description
        val brand = resolveSkillBrandIcon(
            name = entry.title,
            sourceUrl = entry.sourceUrl,
            importSource = SkillRepository.ImportSource.URL,
        )

        ModalBottomSheet(
            onDismissRequest = { detailEntry = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ExtensionBrandGlyph(
                        icon = brand.icon,
                        isMonochrome = brand.isMonochrome,
                        size = 28.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.title,
                            fontSize = 17.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = entry.sourceLabel,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                SettingsSection {
                    Text(
                        text = shownDesc,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp),
                    )
                    SettingsHairline(startInset = 12.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                    as android.content.ClipboardManager
                                cb.setPrimaryClip(android.content.ClipData.newPlainText("skill_url", entry.sourceUrl))
                                Toast.makeText(context, "已复制仓库地址", Toast.LENGTH_SHORT).show()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "仓库来源",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = entry.repoSummary,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "复制",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                if (isInstalled) {
                    SettingsSection(topGap = 0.dp) {
                        SettingsDestructiveRow(
                            title = "已添加 · 移出本地技能",
                            onClick = {
                                matchedLocal?.let { skillRepository.delete(it.id) }
                                Toast.makeText(context, "已移出技能 ${entry.title}", Toast.LENGTH_SHORT).show()
                                detailEntry = null
                            },
                        )
                    }
                } else {
                    ExtensionInkButton(
                        text = "添加到本地技能",
                        onClick = {
                            installSkill(entry)
                            detailEntry = null
                        },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
    }
}

private class InstalledSkillIndex(
    private val exactKeys: Map<String, SkillRepository.Skill>,
    private val foldedKeys: Map<String, SkillRepository.Skill>,
    private val normalizedUrls: Map<String, SkillRepository.Skill>,
) {
    fun findMatch(entry: MarketplaceSkillEntry): SkillRepository.Skill? {
        normalizeSkillSourceUrl(entry.sourceUrl)?.let { u ->
            normalizedUrls[u]?.let { return it }
        }
        normalizeSkillSourceUrl(entry.rawSkillMdUrl)?.let { u ->
            normalizedUrls[u]?.let { return it }
        }
        val candidates = listOfNotNull(
            entry.id.trim().takeIf { it.isNotEmpty() },
            entry.title.trim().takeIf { it.isNotEmpty() },
            extractGithubPathSlug(entry.sourceUrl),
        )
        for (raw in candidates) {
            val lower = raw.lowercase()
            exactKeys[lower]?.let { return it }
            val folded = normalizeSkillFoldedKey(raw)
            if (folded.length >= 3) {
                foldedKeys[folded]?.let { return it }
            }
        }
        return null
    }
}

private fun buildInstalledSkillIndex(
    skills: List<SkillRepository.Skill>,
): InstalledSkillIndex {
    val exact = LinkedHashMap<String, SkillRepository.Skill>()
    val folded = LinkedHashMap<String, SkillRepository.Skill>()
    val urls = LinkedHashMap<String, SkillRepository.Skill>()
    for (skill in skills) {
        for (raw in listOf(skill.id, skill.name)) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) continue
            exact.putIfAbsent(trimmed.lowercase(), skill)
            val fk = normalizeSkillFoldedKey(trimmed)
            if (fk.length >= 3) {
                folded.putIfAbsent(fk, skill)
            }
        }
        normalizeSkillSourceUrl(skill.sourceURL)?.let { u ->
            urls.putIfAbsent(u, skill)
        }
    }
    return InstalledSkillIndex(
        exactKeys = exact,
        foldedKeys = folded,
        normalizedUrls = urls,
    )
}

private fun normalizeSkillFoldedKey(raw: String): String =
    raw.lowercase().replace(Regex("""[^a-z0-9\u4e00-\u9fff]"""), "")

private fun normalizeSkillSourceUrl(raw: String?): String? {
    val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return trimmed
        .substringBefore('#')
        .substringBefore('?')
        .trimEnd('/')
        .removeSuffix(".git")
        .replace(Regex("""/(?:SKILL|skill)\.md$"""), "")
        .trimEnd('/')
        .lowercase()
        .takeIf { it.isNotEmpty() }
}

private fun extractGithubPathSlug(url: String?): String? {
    val clean = normalizeSkillSourceUrl(url) ?: return null
    val tail = clean.substringAfterLast('/', "").trim()
    if (tail.isEmpty() || tail in setOf("main", "master", "skills", "skill", "github.com")) {
        return null
    }
    return tail
}
