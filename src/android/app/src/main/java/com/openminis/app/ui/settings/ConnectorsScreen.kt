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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import com.openminis.app.data.connector.ConnectorDirectStore
import com.openminis.app.data.connector.ConnectorOAuthManager
import com.openminis.app.data.repository.MCPRepository
import com.openminis.app.mcp.oauth.MCPOAuthController
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.ChatColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ConnectorAuthMode(val label: String) {
    OAUTH("OAuth 一键授权"),
    TOKEN("密钥授权"),
    DIRECT("免密直连"),
    CREDENTIAL("账号 / Webhook 直连"),
    DIRECT_OAUTH("OAuth 2.0 授权"),
}

private enum class ConnectorFilter(val label: String) {
    ALL("全部"),
    CONNECTED("已连接"),
    OAUTH("OAuth 授权"),
    CLOUD("云端密钥"),
}

private data class ConnectorSpec(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val capabilityHint: String,
    val endpointUrl: String,
    val authMode: ConnectorAuthMode,
    val brandIcon: ImageVector? = null,
    val tokenLabel: String = "API Key / Access Token",
    val tokenPlaceholder: String = "粘贴密钥后自动注入 Bearer 鉴权",
    val bailianWorkspaceSupported: Boolean = false,
    val urlTokenTemplate: String? = null,
    val guideLabel: String? = null,
    val guideUrl: String? = null,
)

private val CURATED_CONNECTORS = listOf(
    ConnectorSpec(
        id = "notion",
        name = "Notion",
        category = "文档与知识库",
        description = "连接 Notion 工作区，在对话中检索页面、读取数据库并协作更新笔记。",
        capabilityHint = "支持在浏览器中一键登录并授权工作区访问权限。",
        endpointUrl = "https://mcp.notion.com/mcp",
        authMode = ConnectorAuthMode.OAUTH,
        brandIcon = AppIcons.BrandNotion,
    ),
    ConnectorSpec(
        id = "figma",
        name = "Figma",
        category = "设计与原型",
        description = "直接读取 Figma 设计稿图层结构、样式变量与组件规范，辅助还原前端页面。",
        capabilityHint = "通过 Figma 官方 OAuth 授权访问指定设计文件。",
        endpointUrl = "https://mcp.figma.com/mcp",
        authMode = ConnectorAuthMode.OAUTH,
        brandIcon = AppIcons.BrandFigma,
    ),
    ConnectorSpec(
        id = "github",
        name = "GitHub",
        category = "代码仓库",
        description = "连接 GitHub 仓库、Issue、Pull Request 与代码检索，无需配置本地运行环境。",
        capabilityHint = "使用 GitHub Personal Access Token 远程直连官方 Copilot MCP 端点。",
        endpointUrl = "https://api.githubcopilot.com/mcp/",
        authMode = ConnectorAuthMode.TOKEN,
        brandIcon = AppIcons.BrandGitHub,
        tokenLabel = "GitHub Personal Access Token",
        tokenPlaceholder = "ghp_... 或 github_pat_...",
        guideLabel = "一键生成预填权限 Token",
        guideUrl = "https://github.com/settings/personal-access-tokens/new?name=OpenMinis&description=OpenMinis+MCP+Connector&expires_in=366&contents=write&issues=write&pull_requests=write&actions=read",
    ),
    ConnectorSpec(
        id = "linear",
        name = "Linear",
        category = "研发协作",
        description = "查询、创建与更新 Linear 任务、项目里程碑和缺陷状态。",
        capabilityHint = "通过 Linear 官方 MCP OAuth 浏览器授权快速连接。",
        endpointUrl = "https://mcp.linear.app/mcp",
        authMode = ConnectorAuthMode.OAUTH,
        brandIcon = AppIcons.BrandLinear,
    ),
    ConnectorSpec(
        id = "cloudflare",
        name = "Cloudflare",
        category = "云服务与边缘计算",
        description = "连接 Cloudflare 文档与边缘基础设施能力，快速排查 Workers 与配置问题。",
        capabilityHint = "通过 Cloudflare 官方 OAuth 完成账号授权。",
        endpointUrl = "https://docs.mcp.cloudflare.com/mcp",
        authMode = ConnectorAuthMode.OAUTH,
        brandIcon = AppIcons.BrandCloudflare,
    ),
    ConnectorSpec(
        id = "supabase",
        name = "Supabase",
        category = "数据库与后端",
        description = "连接 Supabase 项目，执行只读表结构查询、SQL 分析与日志检查。",
        capabilityHint = "通过 Supabase 官方 MCP OAuth 浏览器授权连接。",
        endpointUrl = "https://mcp.supabase.com/mcp",
        authMode = ConnectorAuthMode.OAUTH,
        brandIcon = AppIcons.BrandSupabase,
    ),
    ConnectorSpec(
        id = "amap-maps",
        name = "高德地图",
        category = "国内生活与出行",
        description = "直连高德地图官方托管 MCP 服务，支持地理编码、天气查询、路线规划与周边检索。",
        capabilityHint = "填入高德开放平台 Web 服务 API Key，免网关直连云端 MCP 服务。",
        endpointUrl = "https://mcp.amap.com/mcp?key={TOKEN}",
        authMode = ConnectorAuthMode.TOKEN,
        brandIcon = AppIcons.BrandAmap,
        tokenLabel = "高德 Web Service Key",
        tokenPlaceholder = "粘贴高德开放平台 Web 服务 API Key",
        urlTokenTemplate = "https://mcp.amap.com/mcp?key={TOKEN}",
        guideLabel = "前往高德控制台申请 Key",
        guideUrl = "https://console.amap.com/dev/key/app",
    ),
    ConnectorSpec(
        id = "bailian-automcp",
        name = "阿里云百炼 AutoMCP",
        category = "国内云端聚合",
        description = "一次接入阿里云百炼 AutoMCP 网关，自动调度百炼空间内已开通的云端工具。",
        capabilityHint = "云端托管 Streamable HTTP 网关，适合手机端稳定运行。",
        endpointUrl = "https://{WorkspaceId}.cn-beijing.maas.aliyuncs.com/api/v1/mcps/BailianAutoMcp/mcp",
        authMode = ConnectorAuthMode.TOKEN,
        brandIcon = AppIcons.BrandBailian,
        tokenLabel = "DASHSCOPE_API_KEY",
        tokenPlaceholder = "sk-...",
        bailianWorkspaceSupported = true,
        guideLabel = "前往阿里云百炼获取 Key",
        guideUrl = "https://bailian.console.aliyun.com/",
    ),
    ConnectorSpec(
        id = "context7",
        name = "Context7 文档库",
        category = "开发文档",
        description = "实时查询主流开源框架与 SDK 的最新官方文档和代码示例，减少模型幻觉。",
        capabilityHint = "免密钥免授权，点击即可一键连接并用于所有对话。",
        endpointUrl = "https://mcp.context7.com/mcp",
        authMode = ConnectorAuthMode.DIRECT,
        brandIcon = AppIcons.BrandContext7,
    ),
    ConnectorSpec(
        id = "exa",
        name = "Exa 全网检索",
        category = "实时搜索",
        description = "面向 AI 的高质量全网语义搜索与网页正文提取连接器。",
        capabilityHint = "支持直接连接基础服务或填入 EXA_API_KEY 解锁高配额。",
        endpointUrl = "https://mcp.exa.ai/mcp",
        authMode = ConnectorAuthMode.DIRECT,
        brandIcon = AppIcons.BrandExa,
    ),
    ConnectorSpec(
        id = "tavily",
        name = "Tavily 搜索",
        category = "实时搜索",
        description = "为 AI Agent 优化的实时联网搜索与答案聚合连接器。",
        capabilityHint = "填入 Tavily API Key 后即可在对话中实时联网检索。",
        endpointUrl = "https://mcp.tavily.com/mcp/?tavilyApiKey={TOKEN}",
        authMode = ConnectorAuthMode.TOKEN,
        brandIcon = AppIcons.BrandTavily,
        tokenLabel = "Tavily API Key",
        tokenPlaceholder = "tvly-...",
        urlTokenTemplate = "https://mcp.tavily.com/mcp/?tavilyApiKey={TOKEN}",
        guideLabel = "获取 Tavily API Key",
        guideUrl = "https://app.tavily.com/home",
    ),
    ConnectorSpec(
        id = "firecrawl",
        name = "Firecrawl 网页抓取",
        category = "网页解析",
        description = "将任意网页或整站内容深度抓取并转换为结构化 Markdown 文档。",
        capabilityHint = "填入 Firecrawl API Key 即可云端抓取动态渲染页面。",
        endpointUrl = "https://mcp.firecrawl.dev/{TOKEN}/v2/mcp",
        authMode = ConnectorAuthMode.TOKEN,
        brandIcon = AppIcons.BrandFirecrawl,
        tokenLabel = "Firecrawl API Key",
        tokenPlaceholder = "fc-...",
        urlTokenTemplate = "https://mcp.firecrawl.dev/{TOKEN}/v2/mcp",
        guideLabel = "获取 Firecrawl API Key",
        guideUrl = "https://www.firecrawl.dev/app/api-keys",
    ),
    ConnectorSpec(
        id = ConnectorDirectStore.ID_GMAIL,
        name = "Gmail",
        category = "邮件与办公",
        description = "通过 Google OAuth 2.0 (PKCE) 登录授权，在对话中直接读取收件箱邮件与发送邮件。",
        capabilityHint = "填入 Google Cloud 桌面应用 Client ID，点击授权即可在浏览器中完成登录并自动刷新令牌。",
        endpointUrl = "",
        authMode = ConnectorAuthMode.DIRECT_OAUTH,
        brandIcon = AppIcons.BrandGmail,
        tokenLabel = "Google OAuth Client ID",
        tokenPlaceholder = "xxxxxx.apps.googleusercontent.com",
        guideLabel = "前往 Google Cloud 创建凭证",
        guideUrl = "https://console.cloud.google.com/apis/credentials",
    ),
    ConnectorSpec(
        id = ConnectorDirectStore.ID_OUTLOOK,
        name = "Outlook",
        category = "邮件与办公",
        description = "通过 Microsoft OAuth 2.0 (PKCE) 授权接入 Microsoft Graph API，读写 Outlook 邮件。",
        capabilityHint = "填入 Azure 公共客户端（Public Client）Application (client) ID，浏览器授权后自动连接。",
        endpointUrl = "",
        authMode = ConnectorAuthMode.DIRECT_OAUTH,
        brandIcon = AppIcons.BrandOutlook,
        tokenLabel = "Azure Application (client) ID",
        tokenPlaceholder = "Azure 应用 Client ID (UUID)",
        guideLabel = "前往 Azure 注册应用",
        guideUrl = "https://portal.azure.com/#view/Microsoft_AAD_RegisteredApps/ApplicationsListBlade",
    ),
    ConnectorSpec(
        id = ConnectorDirectStore.ID_DINGTALK,
        name = "钉钉",
        category = "团队协作",
        description = "默认通过钉钉官方公共客户端设备码零配置一键连接，也支持企业自建应用或群机器人 Webhook。",
        capabilityHint = "无需填写 AppKey / AppSecret，直接发起一键授权后在钉钉中确认即可。",
        endpointUrl = "",
        authMode = ConnectorAuthMode.DIRECT_OAUTH,
        brandIcon = AppIcons.BrandDingTalk,
        tokenLabel = "钉钉 Client Secret (AppSecret)",
        tokenPlaceholder = "填写钉钉 AppSecret",
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectorsScreen(
    mcpRepository: MCPRepository,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val oauthController = remember { MCPOAuthController(context, http = mcpOAuthHttp) }
    val servers by mcpRepository.servers.collectAsState()

    LaunchedEffect(Unit) {
        mcpRepository.reloadFromDisk()
    }

    val serverMap = remember(servers) { servers.associateBy { it.id } }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(ConnectorFilter.ALL) }
    var activeSpec by remember { mutableStateOf<ConnectorSpec?>(null) }
    var tokenInput by remember { mutableStateOf("") }
    var accountInput by remember { mutableStateOf("") }
    var workspaceInput by remember { mutableStateOf("") }
    var directRefreshTick by remember { mutableStateOf(0) }
    var dingTalkMode by remember { mutableStateOf(0) } // 0: 官方一键授权(0输入), 1: 群机器人 Webhook, 2: 自建应用 OAuth
    var dingTalkShowAdvancedModes by remember { mutableStateOf(false) }
    var showAdvancedOptions by remember { mutableStateOf(false) }
    var dingTalkAuthCodeInput by remember { mutableStateOf("") }
    var dingTalkDevicePrompt by remember { mutableStateOf<ConnectorOAuthManager.DingTalkDevicePrompt?>(null) }
    var oauthStatusText by remember { mutableStateOf<String?>(null) }
    var isAuthorizing by remember { mutableStateOf(false) }
    var showFallbackTokenField by remember { mutableStateOf(false) }

    val filteredConnectors = remember(serverMap, searchQuery, selectedFilter, directRefreshTick) {
        CURATED_CONNECTORS.filter { spec ->
            val connected = serverMap.containsKey(spec.id) || ConnectorDirectStore.isConnected(context, spec.id)
            val matchesFilter = when (selectedFilter) {
                ConnectorFilter.ALL -> true
                ConnectorFilter.CONNECTED -> connected
                ConnectorFilter.OAUTH -> spec.authMode == ConnectorAuthMode.OAUTH || spec.authMode == ConnectorAuthMode.DIRECT_OAUTH
                ConnectorFilter.CLOUD -> spec.authMode == ConnectorAuthMode.TOKEN || spec.authMode == ConnectorAuthMode.DIRECT
            }
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                spec.name.lowercase().contains(q) ||
                spec.category.lowercase().contains(q) ||
                spec.description.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    fun connectDirect(spec: ConnectorSpec) {
        val config = MCPRepository.MCPServerConfig(
            id = spec.id,
            note = spec.description,
            enabled = true,
            url = spec.endpointUrl,
        )
        val ok = mcpRepository.add(config) || mcpRepository.update(config)
        if (ok) {
            Toast.makeText(context, "已连接 ${spec.name}，可在对话中通过 @ 调用", Toast.LENGTH_SHORT).show()
        }
    }

    fun connectWithToken(spec: ConnectorSpec, rawToken: String, rawWorkspace: String) {
        val token = rawToken.trim()
        if (token.isEmpty()) {
            Toast.makeText(context, "请先输入 ${spec.tokenLabel}", Toast.LENGTH_SHORT).show()
            return
        }
        val ws = rawWorkspace.trim().ifEmpty { "default" }
        val finalUrl = when {
            spec.urlTokenTemplate != null -> spec.urlTokenTemplate.replace("{TOKEN}", token)
            spec.bailianWorkspaceSupported -> spec.endpointUrl.replace("{WorkspaceId}", ws)
            else -> spec.endpointUrl
        }
        val headers = if (spec.urlTokenTemplate == null) {
            mapOf("Authorization" to "Bearer $token")
        } else {
            emptyMap()
        }
        val config = MCPRepository.MCPServerConfig(
            id = spec.id,
            note = spec.description,
            enabled = true,
            url = finalUrl,
            headers = headers,
        )
        val ok = mcpRepository.add(config) || mcpRepository.update(config)
        if (ok) {
            Toast.makeText(context, "已连接 ${spec.name}", Toast.LENGTH_SHORT).show()
            activeSpec = null
        }
    }

    fun startOAuthConnect(spec: ConnectorSpec) {
        if (isAuthorizing) return
        scope.launch {
            isAuthorizing = true
            oauthStatusText = "正在发现 ${spec.name} 授权服务…"
            showFallbackTokenField = false
            try {
                val outcome = oauthController.signIn(
                    server = spec.id,
                    serverUrl = spec.endpointUrl,
                    persist = { oauthCfg ->
                        val config = MCPRepository.MCPServerConfig(
                            id = spec.id,
                            note = spec.description,
                            enabled = true,
                            url = spec.endpointUrl,
                            oauth = oauthCfg,
                        )
                        if (!mcpRepository.add(config)) {
                            mcpRepository.update(config)
                        }
                    },
                    progress = { phase ->
                        oauthStatusText = when (phase) {
                            MCPOAuthController.SignInPhase.DISCOVERING -> "正在发现授权端点…"
                            MCPOAuthController.SignInPhase.REGISTERING_AGAIN -> "正在注册授权客户端…"
                            MCPOAuthController.SignInPhase.WAITING_FOR_BROWSER -> "请在浏览器中完成授权…"
                            MCPOAuthController.SignInPhase.FINISHING -> "正在保存凭证并启用连接器…"
                        }
                    },
                )
                when (outcome) {
                    is MCPOAuthController.SignInOutcome.SignedIn -> {
                        oauthStatusText = null
                        Toast.makeText(context, "已完成 ${spec.name} 授权并连接", Toast.LENGTH_SHORT).show()
                        activeSpec = null
                    }
                    is MCPOAuthController.SignInOutcome.DiscoveryFailed -> {
                        oauthStatusText = "该服务暂不支持自动 OAuth 注册，可改为填入个人 Token 连接"
                        showFallbackTokenField = true
                    }
                    is MCPOAuthController.SignInOutcome.NotSignedIn -> {
                        oauthStatusText = when (outcome.result) {
                            MCPOAuthController.Result.Cancelled -> "已取消授权"
                            MCPOAuthController.Result.Denied -> "授权被拒绝"
                            MCPOAuthController.Result.TimedOut -> "授权等待超时，请重试"
                            is MCPOAuthController.Result.Failed -> outcome.result.message
                            else -> "未完成授权，请重试或改用 Token 连接"
                        }
                    }
                }
            } finally {
                isAuthorizing = false
            }
        }
    }

    val devCollabIds = remember {
        setOf("notion", "figma", "github", "linear", "cloudflare", "supabase")
    }

    SettingsScaffold(
        title = "连接器",
        onBack = onBack,
    ) {
        ExtensionPaperSearchBar(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = "搜索连接器（如 Notion、GitHub、高德）",
            modifier = Modifier.padding(top = 6.dp),
        )

        val filterOptions = ConnectorFilter.entries
        SettingsSegmented(
            items = filterOptions.map { it.label },
            selectedIndex = filterOptions.indexOf(selectedFilter).coerceAtLeast(0),
            onSelect = { idx -> selectedFilter = filterOptions[idx] },
        )

        if (filteredConnectors.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    AppIcons.Link,
                    contentDescription = null,
                    tint = ChatColors.tertiaryText,
                    modifier = Modifier.size(30.dp),
                )
                Text(
                    text = if (selectedFilter == ConnectorFilter.CONNECTED) "暂未连接任何应用" else "没有匹配的连接器",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = ChatColors.primaryText,
                )
            }
        } else {
            val devCollabGroup = filteredConnectors.filter { it.id in devCollabIds }
            val cloudMailGroup = filteredConnectors.filter { it.id !in devCollabIds }

            listOf(
                "效率与开发协作" to devCollabGroup,
                "国内云端、搜索与邮箱" to cloudMailGroup,
            ).forEachIndexed { groupIdx, (groupHeader, groupItems) ->
                if (groupItems.isNotEmpty()) {
                    SettingsSection(
                        header = groupHeader,
                        topGap = if (groupIdx == 0) 4.dp else 12.dp,
                    ) {
                        groupItems.forEachIndexed { index, spec ->
                            if (index > 0) SettingsHairline(startInset = 48.dp)
                            val existing = serverMap[spec.id]
                            val isDirectConnected = remember(directRefreshTick, spec.id) {
                                ConnectorDirectStore.isConnected(context, spec.id)
                            }
                            val isConnected = existing != null || isDirectConnected
                            val isEnabled = existing?.enabled == true || isDirectConnected
                            val openDetail: () -> Unit = {
                                val savedDingWebhook = if (spec.id == ConnectorDirectStore.ID_DINGTALK) {
                                    ConnectorDirectStore.getDingTalkConfig(context)?.webhookUrl.orEmpty()
                                } else ""
                                val savedOAuth = if (spec.authMode == ConnectorAuthMode.DIRECT_OAUTH) {
                                    ConnectorDirectStore.getOAuthConfig(context, spec.id)
                                } else null

                                tokenInput = ""
                                accountInput = when {
                                    spec.id == ConnectorDirectStore.ID_DINGTALK && savedDingWebhook.isNotEmpty() -> savedDingWebhook
                                    spec.authMode == ConnectorAuthMode.DIRECT_OAUTH -> savedOAuth?.clientId.orEmpty()
                                    else -> ""
                                }
                                if (spec.authMode == ConnectorAuthMode.DIRECT_OAUTH) {
                                    tokenInput = savedOAuth?.clientSecret.orEmpty()
                                    workspaceInput = savedOAuth?.redirectUri
                                        ?.ifBlank { ConnectorOAuthManager.defaultRedirectUri(spec.id) }
                                        ?: ConnectorOAuthManager.defaultRedirectUri(spec.id)
                                } else {
                                    workspaceInput = ""
                                }
                                dingTalkMode = if (spec.id == ConnectorDirectStore.ID_DINGTALK && savedDingWebhook.isNotEmpty()) 1 else 0
                                dingTalkShowAdvancedModes = (spec.id == ConnectorDirectStore.ID_DINGTALK && dingTalkMode != 0)
                                showAdvancedOptions = false
                                oauthStatusText = null
                                dingTalkDevicePrompt = null
                                dingTalkAuthCodeInput = ""
                                showFallbackTokenField = false
                                activeSpec = spec
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = openDetail)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                val iconVector = spec.brandIcon ?: AppIcons.Link
                                ExtensionBrandGlyph(
                                    icon = iconVector,
                                    isMonochrome = isMonochromeBrandIcon(iconVector),
                                    size = 24.dp,
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = spec.name,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = ChatColors.primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = spec.description,
                                        fontSize = 12.sp,
                                        color = ChatColors.secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                // 注意：已连接与未连接文字严格保持右侧边缘对齐，已连接后不显示右箭头
                                if (isConnected) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isEnabled) Color(0xFF2E8B57)
                                                    else ChatColors.tertiaryText,
                                                ),
                                        )
                                        Text(
                                            text = if (isEnabled) "已连接" else "已暂停",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isEnabled) Color(0xFF2E8B57)
                                            else ChatColors.secondaryText,
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "连接",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable {
                                                if (spec.authMode == ConnectorAuthMode.DIRECT) {
                                                    connectDirect(spec)
                                                } else {
                                                    openDetail()
                                                }
                                            }
                                            .padding(horizontal = 4.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    activeSpec?.let { spec ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val existing = serverMap[spec.id]
        val isDirectConnected = remember(directRefreshTick, spec.id) {
            ConnectorDirectStore.isConnected(context, spec.id)
        }
        val isConnected = existing != null || isDirectConnected
        val isEnabled = existing?.enabled == true || isDirectConnected

        ModalBottomSheet(
            onDismissRequest = {
                if (!isAuthorizing) activeSpec = null
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(bottom = 28.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                ) {
                    val iconVector = spec.brandIcon ?: AppIcons.Link
                    ExtensionBrandGlyph(
                        icon = iconVector,
                        isMonochrome = isMonochromeBrandIcon(iconVector),
                        size = 38.dp,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = spec.name,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ChatColors.primaryText,
                        )
                        Text(
                            text = "${spec.category} · ${spec.authMode.label}",
                            fontSize = 12.5.sp,
                            color = ChatColors.secondaryText,
                        )
                    }
                    if (isConnected) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (isEnabled) Color(0xFF2E8B57) else ChatColors.tertiaryText),
                            )
                            Text(
                                text = if (isEnabled) "已连接" else "已暂停",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isEnabled) Color(0xFF2E8B57) else ChatColors.secondaryText,
                            )
                        }
                    }
                }

                SettingsSection(
                    topGap = 8.dp,
                    footer = "启用后可在对话中直接调用，密钥与令牌均加密存储在本地设备。",
                ) {
                    Text(
                        text = spec.description,
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp,
                        color = ChatColors.primaryText,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                    SettingsHairline()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "适用能力",
                            fontSize = 11.5.sp,
                            color = ChatColors.tertiaryText,
                        )
                        Text(
                            text = spec.capabilityHint,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            color = ChatColors.secondaryText,
                        )
                    }
                    if (spec.endpointUrl.isNotBlank()) {
                        SettingsHairline()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                        as android.content.ClipboardManager
                                    cb.setPrimaryClip(
                                        android.content.ClipData.newPlainText("connector_url", spec.endpointUrl),
                                    )
                                    Toast.makeText(context, "已复制端点地址", Toast.LENGTH_SHORT).show()
                                }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                        ) {
                            Text(
                                text = spec.endpointUrl,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                color = ChatColors.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "复制",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                if (oauthStatusText != null) {
                    SettingsSection(topGap = 10.dp) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                        ) {
                            if (isAuthorizing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(15.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            } else {
                                Icon(
                                    imageVector = AppIcons.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Text(
                                text = oauthStatusText!!,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                                color = ChatColors.primaryText,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                if (isConnected) {
                    SettingsSection(
                        header = "连接控制",
                        topGap = 12.dp,
                    ) {
                        if (existing != null) {
                            SettingsRow(
                                title = "启用 ${spec.name}",
                                subtitle = "关闭后将暂时禁止在对话中自动调用此连接器",
                                showChevron = false,
                                showDivider = false,
                                trailing = {
                                    SettingsSwitch(
                                        checked = isEnabled,
                                        onCheckedChange = { checked ->
                                            mcpRepository.setEnabled(spec.id, checked)
                                        },
                                    )
                                },
                            )
                        } else {
                            SettingsRow(
                                title = "本地直连凭证有效",
                                subtitle = "已通过 ${spec.authMode.label} 接入，Agent 可直接调用",
                                showChevron = false,
                                showDivider = false,
                                trailing = {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF2E8B57)),
                                    )
                                },
                            )
                        }
                    }

                    SettingsSection(topGap = 14.dp) {
                        SettingsDestructiveRow(
                            title = "断开连接并清除凭证",
                            onClick = {
                                mcpRepository.delete(spec.id)
                                oauthController.purge(spec.id)
                                ConnectorDirectStore.disconnect(context, spec.id)
                                directRefreshTick++
                                Toast.makeText(context, "已断开 ${spec.name}", Toast.LENGTH_SHORT).show()
                                activeSpec = null
                            },
                        )
                    }
                } else {
                    if (spec.authMode == ConnectorAuthMode.TOKEN ||
                        spec.authMode == ConnectorAuthMode.CREDENTIAL ||
                        spec.authMode == ConnectorAuthMode.DIRECT_OAUTH ||
                        showFallbackTokenField
                    ) {
                        val isDingTalk = spec.authMode == ConnectorAuthMode.DIRECT_OAUTH && spec.id == ConnectorDirectStore.ID_DINGTALK
                        if (isDingTalk && dingTalkShowAdvancedModes) {
                            SettingsSegmented(
                                items = listOf("官方一键", "群机器人", "自建应用"),
                                selectedIndex = dingTalkMode,
                                onSelect = { idx ->
                                    dingTalkMode = idx
                                    dingTalkDevicePrompt = null
                                    oauthStatusText = null
                                    showAdvancedOptions = false
                                },
                            )
                        }

                        if (!isDingTalk || dingTalkMode != 0) {
                            SettingsSection(
                                header = "授权凭证",
                                topGap = 10.dp,
                            ) {
                                if (isDingTalk && dingTalkMode == 1) {
                                    SettingsTextArea(
                                        label = "钉钉机器人 Webhook 地址",
                                        value = accountInput,
                                        onValueChange = { accountInput = it },
                                        placeholder = "https://oapi.dingtalk.com/robot/send?access_token=...",
                                        singleLine = true,
                                    )
                                    SettingsHairline()
                                    SettingsTextArea(
                                        label = "加签密钥 Secret（选填）",
                                        value = tokenInput,
                                        onValueChange = { tokenInput = it },
                                        placeholder = "SEC...（未开启加签可留空）",
                                        singleLine = true,
                                    )
                                } else if (spec.authMode == ConnectorAuthMode.DIRECT_OAUTH) {
                                    SettingsTextArea(
                                        label = if (isDingTalk) "钉钉 Client ID (AppKey)" else "Client ID",
                                        value = accountInput,
                                        onValueChange = { accountInput = it },
                                        placeholder = if (isDingTalk) "请输入钉钉 AppKey" else spec.tokenPlaceholder,
                                        singleLine = true,
                                    )
                                    if (isDingTalk) {
                                        SettingsHairline()
                                        SettingsTextArea(
                                            label = "钉钉 Client Secret (AppSecret)",
                                            value = tokenInput,
                                            onValueChange = { tokenInput = it },
                                            placeholder = "请输入钉钉 AppSecret",
                                            singleLine = true,
                                        )
                                    }
                                    SettingsHairline()
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { showAdvancedOptions = !showAdvancedOptions }
                                            .padding(horizontal = 14.dp, vertical = 11.dp),
                                    ) {
                                        Text(
                                            text = if (showAdvancedOptions) "收起高级选项" else "高级选项（自定义回调地址等）",
                                            fontSize = 12.5.sp,
                                            color = ChatColors.secondaryText,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = if (showAdvancedOptions) "收起" else "展开",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    if (showAdvancedOptions) {
                                        if (isDingTalk) {
                                            SettingsHairline()
                                            SettingsTextArea(
                                                label = "授权码 authCode（选填）",
                                                value = dingTalkAuthCodeInput,
                                                onValueChange = { dingTalkAuthCodeInput = it },
                                                placeholder = "留空则使用设备码或浏览器授权",
                                                singleLine = true,
                                            )
                                        }
                                        SettingsHairline()
                                        SettingsTextArea(
                                            label = "OAuth 回调地址",
                                            value = workspaceInput,
                                            onValueChange = { workspaceInput = it },
                                            placeholder = ConnectorOAuthManager.defaultRedirectUri(spec.id),
                                            singleLine = true,
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    val uri = workspaceInput.trim().ifEmpty { ConnectorOAuthManager.defaultRedirectUri(spec.id) }
                                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                                        as android.content.ClipboardManager
                                                    cb.setPrimaryClip(
                                                        android.content.ClipData.newPlainText("oauth_redirect_uri", uri),
                                                    )
                                                    Toast.makeText(context, "已复制回调地址", Toast.LENGTH_SHORT).show()
                                                }
                                                .padding(horizontal = 14.dp, vertical = 8.dp),
                                        ) {
                                            Text(
                                                text = "点击复制此回调地址至开放平台白名单",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                } else {
                                    var needDivider = false
                                    if (spec.authMode == ConnectorAuthMode.CREDENTIAL) {
                                        SettingsTextArea(
                                            label = "邮箱账号",
                                            value = accountInput,
                                            onValueChange = { accountInput = it },
                                            placeholder = "name@example.com",
                                            singleLine = true,
                                        )
                                        needDivider = true
                                    }
                                    if (needDivider) SettingsHairline()
                                    SettingsTextArea(
                                        label = spec.tokenLabel,
                                        value = tokenInput,
                                        onValueChange = { tokenInput = it },
                                        placeholder = spec.tokenPlaceholder,
                                        singleLine = true,
                                    )
                                    if (spec.bailianWorkspaceSupported) {
                                        SettingsHairline()
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { showAdvancedOptions = !showAdvancedOptions }
                                                .padding(horizontal = 14.dp, vertical = 11.dp),
                                        ) {
                                            Text(
                                                text = if (showAdvancedOptions) "收起高级选项" else "高级选项（百炼 Workspace ID，默认 default）",
                                                fontSize = 12.5.sp,
                                                color = ChatColors.secondaryText,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text(
                                                text = if (showAdvancedOptions) "收起" else "展开",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        if (showAdvancedOptions) {
                                            SettingsHairline()
                                            SettingsTextArea(
                                                label = "百炼 Workspace ID（选填）",
                                                value = workspaceInput,
                                                onValueChange = { workspaceInput = it },
                                                placeholder = "默认 default",
                                                singleLine = true,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (!spec.guideUrl.isNullOrBlank() && !spec.guideLabel.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 8.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        val intent = android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse(spec.guideUrl),
                                        ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(intent)
                                    }
                                    .padding(vertical = 4.dp),
                            ) {
                                Text(
                                    text = "${spec.guideLabel} >",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        if (isDingTalk) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 8.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (dingTalkShowAdvancedModes) {
                                            dingTalkShowAdvancedModes = false
                                            dingTalkMode = 0
                                        } else {
                                            dingTalkShowAdvancedModes = true
                                            if (dingTalkMode == 0) {
                                                dingTalkMode = 1
                                            }
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                            ) {
                                Text(
                                    text = if (dingTalkShowAdvancedModes) "返回官方免密一键授权 <" else "使用企业自建应用或群机器人 Webhook >",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        if (spec.id == ConnectorDirectStore.ID_DINGTALK) {
                            dingTalkDevicePrompt?.let { prompt ->
                                var remainingSec by remember(prompt.deviceCode) {
                                    mutableLongStateOf(prompt.expiresInSec.coerceAtLeast(1L))
                                }
                                LaunchedEffect(prompt.deviceCode) {
                                    while (remainingSec > 0L) {
                                        delay(1000L)
                                        remainingSec = (remainingSec - 1L).coerceAtLeast(0L)
                                    }
                                }
                                val progress = (remainingSec.toFloat() / prompt.expiresInSec.coerceAtLeast(1L)).coerceIn(0f, 1f)

                                SettingsSection(
                                    header = "设备验证码（等待确认）",
                                    topGap = 12.dp,
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = prompt.userCode,
                                                fontSize = 22.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                                                    .clickable {
                                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                                            as android.content.ClipboardManager
                                                        cb.setPrimaryClip(
                                                            android.content.ClipData.newPlainText("dingtalk_device_code", prompt.userCode),
                                                        )
                                                        Toast.makeText(context, "已复制设备码 ${prompt.userCode}", Toast.LENGTH_SHORT).show()
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                            ) {
                                                Text(
                                                    text = "复制设备码",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                        LinearProgressIndicator(
                                            progress = { progress },
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(CircleShape),
                                        )
                                        Text(
                                            text = "剩余 ${remainingSec}s · 请在验证页输入上方设备码并确认授权",
                                            fontSize = 12.sp,
                                            color = ChatColors.secondaryText,
                                        )
                                    }
                                    SettingsHairline()
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                val intent = android.content.Intent(
                                                    android.content.Intent.ACTION_VIEW,
                                                    android.net.Uri.parse(prompt.verificationUri),
                                                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                context.startActivity(intent)
                                            }
                                            .padding(vertical = 12.dp),
                                    ) {
                                        Text(
                                            text = "打开钉钉验证页面 >",
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    ExtensionInkButton(
                        text = when {
                            isAuthorizing -> "授权连接中…"
                            spec.id == ConnectorDirectStore.ID_DINGTALK && spec.authMode == ConnectorAuthMode.DIRECT_OAUTH && dingTalkMode == 0 -> "一键获取设备授权码"
                            spec.id == ConnectorDirectStore.ID_DINGTALK && spec.authMode == ConnectorAuthMode.DIRECT_OAUTH && dingTalkMode == 1 -> "保存并连接群机器人"
                            (spec.authMode == ConnectorAuthMode.OAUTH || spec.authMode == ConnectorAuthMode.DIRECT_OAUTH) && !showFallbackTokenField -> "授权并连接"
                            spec.authMode == ConnectorAuthMode.DIRECT -> "立即连接"
                            else -> "保存并连接"
                        },
                        enabled = !isAuthorizing,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        onClick = {
                            when {
                                spec.authMode == ConnectorAuthMode.OAUTH && !showFallbackTokenField ->
                                    startOAuthConnect(spec)
                                spec.authMode == ConnectorAuthMode.DIRECT_OAUTH -> {
                                    if (spec.id == ConnectorDirectStore.ID_DINGTALK &&
                                        (dingTalkMode == 1 || accountInput.trim().startsWith("https://oapi.dingtalk.com/", ignoreCase = true))
                                    ) {
                                        if (accountInput.isBlank()) {
                                            Toast.makeText(context, "请填写钉钉机器人 Webhook 地址", Toast.LENGTH_SHORT).show()
                                            return@ExtensionInkButton
                                        }
                                        ConnectorDirectStore.saveDingTalk(context, accountInput, tokenInput)
                                        directRefreshTick++
                                        Toast.makeText(context, "已连接钉钉机器人", Toast.LENGTH_SHORT).show()
                                        activeSpec = null
                                    } else if (spec.id == ConnectorDirectStore.ID_DINGTALK && dingTalkMode == 0) {
                                        scope.launch {
                                            isAuthorizing = true
                                            oauthStatusText = "正在获取钉钉官方设备授权码…"
                                            val promptRes = ConnectorOAuthManager.requestDingTalkDeviceCode()
                                            val prompt = promptRes.getOrElse { err ->
                                                isAuthorizing = false
                                                oauthStatusText = err.message ?: "获取设备码失败"
                                                return@launch
                                            }
                                            dingTalkDevicePrompt = prompt
                                            oauthStatusText = "请在浏览器/钉钉完成确认，正在等待授权…"
                                            runCatching {
                                                val intent = android.content.Intent(
                                                    android.content.Intent.ACTION_VIEW,
                                                    android.net.Uri.parse(prompt.verificationUri),
                                                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                context.startActivity(intent)
                                            }
                                            val tokenRes = ConnectorOAuthManager.pollDingTalkDeviceToken(
                                                context = context,
                                                clientId = prompt.clientId,
                                                clientSecret = "",
                                                prompt = prompt,
                                                onStatus = { s -> oauthStatusText = s },
                                            )
                                            isAuthorizing = false
                                            tokenRes.onSuccess { cfg ->
                                                directRefreshTick++
                                                Toast.makeText(context, "已连接 ${cfg.accountLabel.ifBlank { "钉钉" }}", Toast.LENGTH_SHORT).show()
                                                oauthStatusText = null
                                                dingTalkDevicePrompt = null
                                                activeSpec = null
                                            }.onFailure { err ->
                                                oauthStatusText = err.message ?: "设备授权失败"
                                            }
                                        }
                                    } else if (spec.id == ConnectorDirectStore.ID_DINGTALK && dingTalkAuthCodeInput.isNotBlank()) {
                                        scope.launch {
                                            isAuthorizing = true
                                            oauthStatusText = "正在通过授权码兑换钉钉令牌…"
                                            val res = ConnectorOAuthManager.exchangeDingTalkAuthCode(
                                                context = context,
                                                clientId = accountInput,
                                                clientSecret = tokenInput,
                                                authCode = dingTalkAuthCodeInput,
                                            )
                                            isAuthorizing = false
                                            res.onSuccess { cfg ->
                                                directRefreshTick++
                                                Toast.makeText(context, "已连接 ${cfg.accountLabel.ifBlank { "钉钉" }}", Toast.LENGTH_SHORT).show()
                                                oauthStatusText = null
                                                activeSpec = null
                                            }.onFailure { err ->
                                                oauthStatusText = err.message ?: "授权码兑换失败"
                                            }
                                        }
                                    } else {
                                        scope.launch {
                                            isAuthorizing = true
                                            oauthStatusText = "准备发起 ${spec.name} OAuth 授权…"
                                            val res = ConnectorOAuthManager.authorize(
                                                context = context,
                                                providerId = spec.id,
                                                clientId = accountInput,
                                                clientSecret = tokenInput,
                                                customRedirectUri = workspaceInput,
                                                onStatus = { status -> oauthStatusText = status },
                                            )
                                            isAuthorizing = false
                                            res.onSuccess { cfg ->
                                                directRefreshTick++
                                                val label = cfg.accountLabel.ifBlank { spec.name }
                                                Toast.makeText(context, "已通过 OAuth 连接 $label", Toast.LENGTH_SHORT).show()
                                                oauthStatusText = null
                                                activeSpec = null
                                            }.onFailure { err ->
                                                oauthStatusText = err.message ?: "OAuth 授权失败"
                                            }
                                        }
                                    }
                                }
                                spec.authMode == ConnectorAuthMode.DIRECT -> {
                                    connectDirect(spec)
                                    activeSpec = null
                                }
                                spec.authMode == ConnectorAuthMode.CREDENTIAL -> {
                                    if (spec.id == ConnectorDirectStore.ID_DINGTALK) {
                                        if (accountInput.isBlank()) {
                                            Toast.makeText(context, "请填写钉钉机器人 Webhook 地址", Toast.LENGTH_SHORT).show()
                                        } else {
                                            ConnectorDirectStore.saveDingTalk(context, accountInput, tokenInput)
                                            directRefreshTick++
                                            Toast.makeText(context, "已连接钉钉机器人", Toast.LENGTH_SHORT).show()
                                            activeSpec = null
                                        }
                                    } else {
                                        if (accountInput.isBlank() || tokenInput.isBlank()) {
                                            Toast.makeText(context, "请填写邮箱地址与授权密码", Toast.LENGTH_SHORT).show()
                                        } else {
                                            ConnectorDirectStore.saveMail(context, spec.id, accountInput, tokenInput)
                                            directRefreshTick++
                                            Toast.makeText(context, "已连接 ${spec.name}", Toast.LENGTH_SHORT).show()
                                            activeSpec = null
                                        }
                                    }
                                }
                                else ->
                                    connectWithToken(spec, tokenInput, workspaceInput)
                            }
                        },
                    )
                }
            }
        }
    }
}
