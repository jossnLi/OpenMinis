package com.openminis.app.ui.settings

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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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

private enum class MarketplaceCategory(val label: String) {
    ALL("全部"),
    NO_KEY("免Key即用"),
    WEB("搜索网页"),
    DEV("开发文档"),
    PRODUCTIVITY("效率记忆"),
    DATA("数据库"),
}

private data class MarketplaceMCPEntry(
    val id: String,
    val title: String,
    val description: String,
    val category: MarketplaceCategory,
    val icon: ImageVector,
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
            url.orEmpty()
        }
}

private val CuratedMCPCatalog = listOf(
    MarketplaceMCPEntry(
        id = "context7",
        title = "Context7 文档查询",
        description = "实时检索最新主流开发框架与库的官方文档及代码示例。",
        category = MarketplaceCategory.DEV,
        icon = AppIcons.BookOpen,
        url = "https://mcp.context7.com/mcp",
    ),
    MarketplaceMCPEntry(
        id = "fetch",
        title = "Fetch 网页抓取",
        description = "官方网页抓取工具，将 HTML 网页内容转为干净的 Markdown 供分析。",
        category = MarketplaceCategory.WEB,
        icon = AppIcons.Web,
        command = "uvx",
        args = listOf("mcp-server-fetch"),
    ),
    MarketplaceMCPEntry(
        id = "sequential-thinking",
        title = "Sequential Thinking",
        description = "官方结构化分步推理工具，适合复杂规划、架构设计与多步排错。",
        category = MarketplaceCategory.DEV,
        icon = AppIcons.Workflow,
        command = "npx",
        args = listOf("-y", "@modelcontextprotocol/server-sequential-thinking"),
    ),
    MarketplaceMCPEntry(
        id = "filesystem",
        title = "Filesystem 沙盒文件",
        description = "授权读写沙盒内指定目录文件（默认挂载 /root 目录）。",
        category = MarketplaceCategory.PRODUCTIVITY,
        icon = AppIcons.Folder,
        command = "npx",
        args = listOf("-y", "@modelcontextprotocol/server-filesystem", "/root"),
    ),
    MarketplaceMCPEntry(
        id = "memory",
        title = "Memory 知识图谱",
        description = "基于本地知识图谱的持久化记忆服务，跨会话保留实体与关系。",
        category = MarketplaceCategory.PRODUCTIVITY,
        icon = AppIcons.Hub,
        command = "npx",
        args = listOf("-y", "@modelcontextprotocol/server-memory"),
    ),
    MarketplaceMCPEntry(
        id = "time",
        title = "Time 时区转换",
        description = "获取当前精准时间并支持全球 IANA 时区换算。",
        category = MarketplaceCategory.PRODUCTIVITY,
        icon = AppIcons.Schedule,
        command = "uvx",
        args = listOf("mcp-server-time"),
    ),
    MarketplaceMCPEntry(
        id = "git",
        title = "Git 仓库工具",
        description = "读取本地 Git 提交历史、diff、分支状态与文件内容。",
        category = MarketplaceCategory.DEV,
        icon = AppIcons.Code,
        command = "uvx",
        args = listOf("mcp-server-git"),
    ),
    MarketplaceMCPEntry(
        id = "sqlite",
        title = "SQLite 本地数据库",
        description = "连接沙盒内 SQLite 数据库，支持表结构探索与只读/读写 SQL 查询。",
        category = MarketplaceCategory.DATA,
        icon = AppIcons.Database,
        command = "uvx",
        args = listOf("mcp-server-sqlite", "--db-path", "/root/data.db"),
    ),
    MarketplaceMCPEntry(
        id = "brave-search",
        title = "Brave Search 网页搜索",
        description = "实时联网检索网页与新闻资讯，适合替代或增强搜索能力。",
        category = MarketplaceCategory.WEB,
        icon = AppIcons.Search,
        command = "npx",
        args = listOf("-y", "@modelcontextprotocol/server-brave-search"),
        requiredEnvKey = "BRAVE_API_KEY",
        requiredEnvHint = "输入 Brave Search API Key（或填 \$\$BRAVE_API_KEY 引用环境变量）",
    ),
    MarketplaceMCPEntry(
        id = "exa",
        title = "Exa AI 语义搜索",
        description = "面向 AI Agent 的高精度语义网页检索与全文提取。",
        category = MarketplaceCategory.WEB,
        icon = AppIcons.Web,
        command = "npx",
        args = listOf("-y", "exa-mcp-server"),
        requiredEnvKey = "EXA_API_KEY",
        requiredEnvHint = "输入 Exa API Key（或填 \$\$EXA_API_KEY）",
    ),
    MarketplaceMCPEntry(
        id = "github",
        title = "GitHub 仓库集成",
        description = "搜索代码、管理 Issue / PR、读取仓库文件与提交记录。",
        category = MarketplaceCategory.DEV,
        icon = AppIcons.Code,
        command = "npx",
        args = listOf("-y", "@modelcontextprotocol/server-github"),
        requiredEnvKey = "GITHUB_PERSONAL_ACCESS_TOKEN",
        requiredEnvHint = "输入 GitHub Personal Access Token（或填 \$\$GITHUB_TOKEN）",
    ),
    MarketplaceMCPEntry(
        id = "postgres",
        title = "PostgreSQL 数据库",
        description = "连接远程 PostgreSQL 实例进行模式检查与只读 SQL 查询。",
        category = MarketplaceCategory.DATA,
        icon = AppIcons.Database,
        command = "npx",
        args = listOf("-y", "@modelcontextprotocol/server-postgres"),
        requiredArgHint = "postgres://user:password@host:5432/dbname",
    ),
)

@Composable
fun MCPMarketplaceScreen(
    mcpRepository: MCPRepository,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val existingServers by mcpRepository.servers.collectAsState()
    val installedIds = remember(existingServers) { existingServers.map { it.id }.toSet() }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(MarketplaceCategory.ALL) }
    var pendingConfigEntry by remember { mutableStateOf<MarketplaceMCPEntry?>(null) }
    var configValue by remember { mutableStateOf("") }

    val filteredCatalog = remember(searchQuery, selectedCategory) {
        CuratedMCPCatalog.filter { entry ->
            val matchesCat = when (selectedCategory) {
                MarketplaceCategory.ALL -> true
                MarketplaceCategory.NO_KEY -> !entry.needsConfig
                else -> entry.category == selectedCategory
            }
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                entry.id.lowercase().contains(q) ||
                entry.title.lowercase().contains(q) ||
                entry.description.lowercase().contains(q)
            matchesCat && matchesQuery
        }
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
    ) {
        // 搜索栏
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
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
                        text = "搜索 MCP 服务（如 fetch、context7、github）",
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
                .padding(horizontal = 16.dp, vertical = 10.dp),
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

        if (filteredCatalog.isEmpty()) {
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
                    text = "没有匹配的 MCP 服务",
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
                filteredCatalog.forEach { entry ->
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = entry.title,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ChatColors.primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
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
                                        label = if (entry.needsConfig) "需填参数" else "免Key即用",
                                        tint = if (entry.needsConfig) Color(0xFFC96442) else Color(0xFF0E9B78),
                                        bg = if (entry.needsConfig) {
                                            Color(0xFFC96442).copy(alpha = 0.11f)
                                        } else {
                                            Color(0xFF0E9B78).copy(alpha = 0.11f)
                                        },
                                    )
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
