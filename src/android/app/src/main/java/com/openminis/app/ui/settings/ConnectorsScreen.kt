package com.openminis.app.ui.settings

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.data.connector.ConnectorDirectStore
import com.openminis.app.data.connector.ConnectorOAuthManager
import com.openminis.app.data.repository.MCPRepository
import com.openminis.app.mcp.oauth.MCPOAuthController
import com.openminis.app.ui.components.DialogTextField
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.ChatColors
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
        description = "通过阿里云百炼云端网关接入高德地图，支持地理编码、路线规划与周边检索。",
        capabilityHint = "免本地依赖，填入阿里云百炼 DASHSCOPE_API_KEY 即可云端调用。",
        endpointUrl = "https://{WorkspaceId}.cn-beijing.maas.aliyuncs.com/api/v1/mcps/AmapMaps/mcp",
        authMode = ConnectorAuthMode.TOKEN,
        brandIcon = AppIcons.BrandAmap,
        tokenLabel = "DASHSCOPE_API_KEY",
        tokenPlaceholder = "sk-...",
        bailianWorkspaceSupported = true,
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
    ),
    ConnectorSpec(
        id = ConnectorDirectStore.ID_DINGTALK,
        name = "钉钉",
        category = "团队协作",
        description = "支持钉钉开放平台 OAuth 2.0 个人身份授权，或直接绑定群自定义机器人 Webhook。",
        capabilityHint = "填写钉钉应用 Client ID 与 Client Secret 走 OAuth 授权，或切换输入群机器人 Webhook。",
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
    var dingTalkUseDeviceFlow by remember { mutableStateOf(true) }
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

    SettingsScaffold(
        title = "连接器",
        onBack = onBack,
    ) {
        // 顶部提示语
        Text(
            text = "授权连接常用应用与云端服务，启用后即可在对话中通过 @ 按需调用。",
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            color = ChatColors.secondaryText,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )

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
                        text = "搜索连接器（如 Notion、GitHub、高德）",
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

        // 筛选胶囊
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ConnectorFilter.entries.forEach { filter ->
                val selected = filter == selectedFilter
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) ChatColors.primaryText else ChatColors.inputBg)
                        .border(
                            width = 0.75.dp,
                            color = if (selected) ChatColors.primaryText else ChatColors.inputBorder,
                            shape = CircleShape,
                        )
                        .clickable { selectedFilter = filter }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = filter.label,
                        fontSize = 12.5.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) ChatColors.background else ChatColors.secondaryText,
                    )
                }
            }
        }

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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                filteredConnectors.forEach { spec ->
                    val existing = serverMap[spec.id]
                    val isDirectConnected = remember(directRefreshTick, spec.id) {
                        ConnectorDirectStore.isConnected(context, spec.id)
                    }
                    val isConnected = existing != null || isDirectConnected
                    val isEnabled = existing?.enabled == true || isDirectConnected
                    val cardShape = RoundedCornerShape(18.dp)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(1.5.dp, cardShape, clip = false)
                            .clip(cardShape)
                            .background(ChatColors.inputBg)
                            .border(0.75.dp, ChatColors.inputBorder, cardShape)
                            .clickable {
                                tokenInput = ""
                                accountInput = when {
                                    spec.authMode == ConnectorAuthMode.DIRECT_OAUTH ->
                                        ConnectorDirectStore.getOAuthConfig(context, spec.id)?.clientId.orEmpty()
                                    spec.id == ConnectorDirectStore.ID_DINGTALK ->
                                        ConnectorDirectStore.getDingTalkConfig(context)?.webhookUrl.orEmpty()
                                    else -> ""
                                }
                                if (spec.authMode == ConnectorAuthMode.DIRECT_OAUTH) {
                                    tokenInput = ConnectorDirectStore.getOAuthConfig(context, spec.id)?.clientSecret.orEmpty()
                                    workspaceInput = ConnectorDirectStore.getOAuthConfig(context, spec.id)
                                        ?.redirectUri?.ifBlank { ConnectorOAuthManager.defaultRedirectUri(spec.id) }
                                        ?: ConnectorOAuthManager.defaultRedirectUri(spec.id)
                                } else {
                                    workspaceInput = ""
                                }
                                oauthStatusText = null
                                dingTalkDevicePrompt = null
                                dingTalkAuthCodeInput = ""
                                showFallbackTokenField = false
                                activeSpec = spec
                            }
                            .padding(horizontal = 15.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (spec.brandIcon != null) {
                                Icon(
                                    imageVector = spec.brandIcon,
                                    contentDescription = null,
                                    tint = Color.Unspecified,
                                    modifier = Modifier.size(32.dp),
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_app_launcher),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(9.dp)),
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = spec.name,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ChatColors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${spec.category} · ${spec.authMode.label}",
                                    fontSize = 11.5.sp,
                                    color = ChatColors.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            if (isConnected) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (isEnabled) Color(0xFF2E8B57).copy(alpha = 0.12f)
                                            else Color(0xFFEFECE5),
                                        )
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (isEnabled) Color(0xFF2E8B57) else ChatColors.tertiaryText),
                                    )
                                    Text(
                                        text = if (isEnabled) "已连接" else "已暂停",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (isEnabled) Color(0xFF2E8B57) else ChatColors.secondaryText,
                                    )
                                }
                            } else {
                                Text(
                                    text = "连接",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFC96442),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            if (spec.authMode == ConnectorAuthMode.DIRECT) {
                                                connectDirect(spec)
                                            } else {
                                                tokenInput = ""
                                                workspaceInput = ""
                                                oauthStatusText = null
                                                showFallbackTokenField = false
                                                activeSpec = spec
                                            }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                )
                            }
                        }

                        Text(
                            text = spec.description,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = ChatColors.secondaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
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
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (spec.brandIcon != null) {
                        Icon(
                            imageVector = spec.brandIcon,
                            contentDescription = null,
                            tint = Color.Unspecified,
                            modifier = Modifier.size(38.dp),
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.ic_app_launcher),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = spec.name,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = ChatColors.primaryText,
                        )
                        Text(
                            text = "${spec.category} · ${spec.authMode.label}",
                            fontSize = 12.sp,
                            color = ChatColors.secondaryText,
                        )
                    }
                    if (isConnected) {
                        Switch(
                            checked = isEnabled,
                            onCheckedChange = { checked ->
                                mcpRepository.setEnabled(spec.id, checked)
                            },
                        )
                    }
                }

                Text(
                    text = spec.description,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    color = ChatColors.primaryText.copy(alpha = 0.85f),
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFEFECE5))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = spec.capabilityHint,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = ChatColors.secondaryText,
                    )
                }

                if (oauthStatusText != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFC96442).copy(alpha = 0.1f))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        if (isAuthorizing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFFC96442),
                            )
                        }
                        Text(
                            text = oauthStatusText!!,
                            fontSize = 12.sp,
                            color = Color(0xFFC96442),
                        )
                    }
                }

                if (!isConnected && (spec.authMode == ConnectorAuthMode.TOKEN || spec.authMode == ConnectorAuthMode.CREDENTIAL || spec.authMode == ConnectorAuthMode.DIRECT_OAUTH || showFallbackTokenField)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (spec.authMode == ConnectorAuthMode.DIRECT_OAUTH) {
                            if (spec.id == ConnectorDirectStore.ID_DINGTALK) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(true to "设备授权", false to "授权码兑换").forEach { (isDevice, label) ->
                                        val selected = dingTalkUseDeviceFlow == isDevice
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(if (selected) ChatColors.primaryText else ChatColors.inputBg)
                                                .border(0.75.dp, if (selected) ChatColors.primaryText else ChatColors.inputBorder, CircleShape)
                                                .clickable {
                                                    dingTalkUseDeviceFlow = isDevice
                                                    dingTalkDevicePrompt = null
                                                    oauthStatusText = null
                                                }
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                        ) {
                                            Text(
                                                text = label,
                                                fontSize = 12.sp,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                color = if (selected) ChatColors.background else ChatColors.secondaryText,
                                            )
                                        }
                                    }
                                }
                            }
                            DialogTextField(
                                value = accountInput,
                                onValueChange = { accountInput = it },
                                placeholder = if (spec.id == ConnectorDirectStore.ID_DINGTALK) {
                                    "钉钉 Client ID (AppKey)"
                                } else {
                                    spec.tokenPlaceholder
                                },
                                singleLine = true,
                            )
                            if (spec.id == ConnectorDirectStore.ID_DINGTALK) {
                                DialogTextField(
                                    value = tokenInput,
                                    onValueChange = { tokenInput = it },
                                    placeholder = "钉钉 Client Secret (AppSecret)",
                                    singleLine = true,
                                )
                                if (!dingTalkUseDeviceFlow) {
                                    DialogTextField(
                                        value = dingTalkAuthCodeInput,
                                        onValueChange = { dingTalkAuthCodeInput = it },
                                        placeholder = "粘贴授权码 authCode（留空则拉起浏览器回调）",
                                        singleLine = true,
                                    )
                                }
                                dingTalkDevicePrompt?.let { prompt ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFFEAF1FE))
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "设备验证码：${prompt.userCode}",
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF1F59C8),
                                        )
                                        Text(
                                            text = "请在打开的授权页输入上述验证码并确认（点击下方按钮可再次打开授权页）",
                                            fontSize = 11.5.sp,
                                            color = ChatColors.secondaryText,
                                        )
                                        Text(
                                            text = "打开验证页面 >",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF2B67D9),
                                            modifier = Modifier.clickable {
                                                val intent = android.content.Intent(
                                                    android.content.Intent.ACTION_VIEW,
                                                    android.net.Uri.parse(prompt.verificationUri),
                                                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                context.startActivity(intent)
                                            },
                                        )
                                    }
                                }
                            }
                            if (spec.id != ConnectorDirectStore.ID_DINGTALK || !dingTalkUseDeviceFlow) {
                                DialogTextField(
                                    value = workspaceInput,
                                    onValueChange = { workspaceInput = it },
                                    placeholder = "回调地址（默认 ${ConnectorOAuthManager.defaultRedirectUri(spec.id)}）",
                                    singleLine = true,
                                )
                            }
                        } else {
                            if (spec.authMode == ConnectorAuthMode.CREDENTIAL) {
                                DialogTextField(
                                    value = accountInput,
                                    onValueChange = { accountInput = it },
                                    placeholder = if (spec.id == ConnectorDirectStore.ID_DINGTALK) {
                                        "https://oapi.dingtalk.com/robot/send?access_token=..."
                                    } else {
                                        "邮箱地址（如 name@gmail.com）"
                                    },
                                    singleLine = true,
                                )
                            }
                            if (spec.bailianWorkspaceSupported) {
                                DialogTextField(
                                    value = workspaceInput,
                                    onValueChange = { workspaceInput = it },
                                    placeholder = "百炼 Workspace ID（选填，默认 default）",
                                    singleLine = true,
                                )
                            }
                            DialogTextField(
                                value = tokenInput,
                                onValueChange = { tokenInput = it },
                                placeholder = spec.tokenPlaceholder,
                                singleLine = true,
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = ChatColors.separator)

                if (isConnected) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFEFECE5))
                            .clickable {
                                mcpRepository.delete(spec.id)
                                oauthController.purge(spec.id)
                                ConnectorDirectStore.disconnect(context, spec.id)
                                directRefreshTick++
                                Toast.makeText(context, "已断开 ${spec.name}", Toast.LENGTH_SHORT).show()
                                activeSpec = null
                            },
                    ) {
                        Text(
                            text = "断开连接",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFC96442),
                        )
                    }
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ChatColors.primaryText)
                            .clickable(enabled = !isAuthorizing) {
                                when {
                                    spec.authMode == ConnectorAuthMode.OAUTH && !showFallbackTokenField ->
                                        startOAuthConnect(spec)
                                    spec.authMode == ConnectorAuthMode.DIRECT_OAUTH -> {
                                        if (spec.id == ConnectorDirectStore.ID_DINGTALK &&
                                            accountInput.trim().startsWith("https://oapi.dingtalk.com/", ignoreCase = true)
                                        ) {
                                            ConnectorDirectStore.saveDingTalk(context, accountInput, tokenInput)
                                            directRefreshTick++
                                            Toast.makeText(context, "已连接钉钉机器人", Toast.LENGTH_SHORT).show()
                                            activeSpec = null
                                        } else if (spec.id == ConnectorDirectStore.ID_DINGTALK && dingTalkUseDeviceFlow) {
                                            scope.launch {
                                                isAuthorizing = true
                                                oauthStatusText = "正在向钉钉请求设备授权码…"
                                                val promptRes = ConnectorOAuthManager.requestDingTalkDeviceCode(accountInput)
                                                val prompt = promptRes.getOrElse { err ->
                                                    isAuthorizing = false
                                                    oauthStatusText = err.message ?: "获取设备码失败"
                                                    return@launch
                                                }
                                                dingTalkDevicePrompt = prompt
                                                oauthStatusText = "请在浏览器/钉钉完成验证，正在等待确认…"
                                                runCatching {
                                                    val intent = android.content.Intent(
                                                        android.content.Intent.ACTION_VIEW,
                                                        android.net.Uri.parse(prompt.verificationUri),
                                                    ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    context.startActivity(intent)
                                                }
                                                val tokenRes = ConnectorOAuthManager.pollDingTalkDeviceToken(
                                                    context = context,
                                                    clientId = accountInput,
                                                    clientSecret = tokenInput,
                                                    prompt = prompt,
                                                    onStatus = { s -> oauthStatusText = s },
                                                )
                                                isAuthorizing = false
                                                tokenRes.onSuccess { cfg ->
                                                    directRefreshTick++
                                                    Toast.makeText(context, "已通过设备授权连接 ${cfg.accountLabel.ifBlank { "钉钉" }}", Toast.LENGTH_SHORT).show()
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
                    ) {
                        Text(
                            text = when {
                                isAuthorizing -> "授权连接中…"
                                spec.id == ConnectorDirectStore.ID_DINGTALK && spec.authMode == ConnectorAuthMode.DIRECT_OAUTH && dingTalkUseDeviceFlow -> "获取设备授权码"
                                (spec.authMode == ConnectorAuthMode.OAUTH || spec.authMode == ConnectorAuthMode.DIRECT_OAUTH) && !showFallbackTokenField -> "授权并连接"
                                spec.authMode == ConnectorAuthMode.DIRECT -> "立即连接"
                                else -> "保存并连接"
                            },
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ChatColors.background,
                        )
                    }
                }
            }
        }
    }
}
