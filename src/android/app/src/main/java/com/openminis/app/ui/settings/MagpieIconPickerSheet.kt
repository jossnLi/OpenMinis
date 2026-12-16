package com.openminis.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.data.provider.ProviderIconStore
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.MinisModalBottomSheet

internal enum class MagpieIconCategory(val label: String) {
    ALL("全部"),
    MODELS("热门模型"),
    CN("国内厂商"),
    CLOUD("云与网关"),
    TOOLS("本地与工具"),
}

internal data class MagpieIconEntry(
    val id: String,
    val label: String,
    val category: MagpieIconCategory,
    val keywords: String = "",
)

internal object MagpieIconCatalog {
    val entries: List<MagpieIconEntry> = listOf(
        // 热门模型
        MagpieIconEntry("openai", "OpenAI", MagpieIconCategory.MODELS, "gpt codex chatgpt o1 o3 o4"),
        MagpieIconEntry("claude", "Claude", MagpieIconCategory.MODELS, "anthropic sonnet opus haiku"),
        MagpieIconEntry("anthropic", "Anthropic", MagpieIconCategory.MODELS, "claude"),
        MagpieIconEntry("gemini", "Gemini", MagpieIconCategory.MODELS, "google"),
        MagpieIconEntry("gemma", "Gemma", MagpieIconCategory.MODELS, "google"),
        MagpieIconEntry("deepseek", "DeepSeek", MagpieIconCategory.MODELS, "深度求索 r1 v3"),
        MagpieIconEntry("xai", "xAI", MagpieIconCategory.MODELS, "grok"),
        MagpieIconEntry("grok", "Grok", MagpieIconCategory.MODELS, "xai"),
        MagpieIconEntry("mistral", "Mistral", MagpieIconCategory.MODELS, "codestral devstral"),
        MagpieIconEntry("meta", "Meta", MagpieIconCategory.MODELS, "llama"),
        MagpieIconEntry("cohere", "Cohere", MagpieIconCategory.MODELS, "command"),
        MagpieIconEntry("perplexity", "Perplexity", MagpieIconCategory.MODELS, "sonar"),

        // 国内厂商
        MagpieIconEntry("qwen", "通义千问", MagpieIconCategory.CN, "qwen qwq 阿里"),
        MagpieIconEntry("zhipu", "智谱 AI", MagpieIconCategory.CN, "zhipu glm"),
        MagpieIconEntry("chatglm", "ChatGLM", MagpieIconCategory.CN, "zhipu glm 智谱"),
        MagpieIconEntry("kimi", "Kimi", MagpieIconCategory.CN, "moonshot 月之暗面"),
        MagpieIconEntry("moonshot", "Moonshot", MagpieIconCategory.CN, "kimi 月之暗面"),
        MagpieIconEntry("minimax", "MiniMax", MagpieIconCategory.CN, "abab 海螺"),
        MagpieIconEntry("doubao", "豆包", MagpieIconCategory.CN, "doubao 字节 bytedance"),
        MagpieIconEntry("stepfun", "阶跃星辰", MagpieIconCategory.CN, "stepfun step"),
        MagpieIconEntry("hunyuan", "腾讯混元", MagpieIconCategory.CN, "hunyuan tencent"),
        MagpieIconEntry("yuanbao", "腾讯元宝", MagpieIconCategory.CN, "yuanbao tencent"),
        MagpieIconEntry("spark", "讯飞星火", MagpieIconCategory.CN, "spark iflytek"),
        MagpieIconEntry("wenxin", "文心一言", MagpieIconCategory.CN, "wenxin ernie 百度"),
        MagpieIconEntry("yi", "零一万物", MagpieIconCategory.CN, "yi 01ai"),
        MagpieIconEntry("baichuan", "百川智能", MagpieIconCategory.CN, "baichuan"),
        MagpieIconEntry("internlm", "书生浦语", MagpieIconCategory.CN, "internlm"),
        MagpieIconEntry("sensenova", "商汤日日新", MagpieIconCategory.CN, "sensenova"),
        MagpieIconEntry("xiaomimimo", "Xiaomi MiMo", MagpieIconCategory.CN, "xiaomi mimo 小米"),

        // 云与网关
        MagpieIconEntry("openrouter", "OpenRouter", MagpieIconCategory.CLOUD, "router"),
        MagpieIconEntry("siliconcloud", "硅基流动", MagpieIconCategory.CLOUD, "siliconflow siliconcloud"),
        MagpieIconEntry("volcengine", "火山引擎", MagpieIconCategory.CLOUD, "volcengine ark 方舟"),
        MagpieIconEntry("bailian", "阿里云百炼", MagpieIconCategory.CLOUD, "bailian dashscope"),
        MagpieIconEntry("alibabacloud", "阿里云", MagpieIconCategory.CLOUD, "aliyun alibabacloud"),
        MagpieIconEntry("modelscope", "魔搭社区", MagpieIconCategory.CLOUD, "modelscope"),
        MagpieIconEntry("tencentcloud", "腾讯云", MagpieIconCategory.CLOUD, "tencentcloud"),
        MagpieIconEntry("huaweicloud", "华为云", MagpieIconCategory.CLOUD, "huaweicloud"),
        MagpieIconEntry("baiducloud", "百度智能云", MagpieIconCategory.CLOUD, "baiducloud qianfan 千帆"),
        MagpieIconEntry("azure", "Azure", MagpieIconCategory.CLOUD, "microsoft azure"),
        MagpieIconEntry("bedrock", "AWS Bedrock", MagpieIconCategory.CLOUD, "aws bedrock"),
        MagpieIconEntry("vertexai", "Vertex AI", MagpieIconCategory.CLOUD, "google vertex"),
        MagpieIconEntry("cloudflare", "Cloudflare", MagpieIconCategory.CLOUD, "workers ai"),
        MagpieIconEntry("groq", "Groq", MagpieIconCategory.CLOUD, "lpu"),
        MagpieIconEntry("together", "Together AI", MagpieIconCategory.CLOUD, "together"),
        MagpieIconEntry("fireworks", "Fireworks", MagpieIconCategory.CLOUD, "fireworks"),
        MagpieIconEntry("deepinfra", "DeepInfra", MagpieIconCategory.CLOUD, "deepinfra"),
        MagpieIconEntry("novita", "Novita AI", MagpieIconCategory.CLOUD, "novita"),
        MagpieIconEntry("cerebras", "Cerebras", MagpieIconCategory.CLOUD, "cerebras"),
        MagpieIconEntry("sambanova", "SambaNova", MagpieIconCategory.CLOUD, "sambanova"),
        MagpieIconEntry("nvidia", "NVIDIA NIM", MagpieIconCategory.CLOUD, "nvidia"),
        MagpieIconEntry("huggingface", "HuggingFace", MagpieIconCategory.CLOUD, "hf"),
        MagpieIconEntry("newapi", "New API", MagpieIconCategory.CLOUD, "oneapi newapi 聚合"),
        MagpieIconEntry("aihubmix", "AIHubMix", MagpieIconCategory.CLOUD, "aihubmix"),
        MagpieIconEntry("vercel", "Vercel AI", MagpieIconCategory.CLOUD, "vercel"),

        // 本地与工具
        MagpieIconEntry("ollama", "Ollama", MagpieIconCategory.TOOLS, "local"),
        MagpieIconEntry("lmstudio", "LM Studio", MagpieIconCategory.TOOLS, "local"),
        MagpieIconEntry("vllm", "vLLM", MagpieIconCategory.TOOLS, "local"),
        MagpieIconEntry("github", "GitHub", MagpieIconCategory.TOOLS, "models"),
        MagpieIconEntry("githubcopilot", "Copilot", MagpieIconCategory.TOOLS, "github copilot"),
        MagpieIconEntry("cherrystudio", "Cherry Studio", MagpieIconCategory.TOOLS, "cherry"),
        MagpieIconEntry("antigravity", "Antigravity", MagpieIconCategory.TOOLS, "google agy"),
        MagpieIconEntry("trae", "Trae", MagpieIconCategory.TOOLS, "trae bytedance"),
        MagpieIconEntry("kiro", "Kiro", MagpieIconCategory.TOOLS, "kiro aws"),
        MagpieIconEntry("cursor", "Cursor", MagpieIconCategory.TOOLS, "cursor"),
    )
}

/**
 * 内置供应商/模型图标库挑选弹窗（基于 yetone/magpie 官方图标集，共 64 个）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MagpieIconPickerSheet(
    currentToken: String?,
    onDismiss: () -> Unit,
    onSelectToken: (String) -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(MagpieIconCategory.ALL) }

    val filtered = remember(query, selectedCategory) {
        val q = query.trim().lowercase()
        MagpieIconCatalog.entries.filter { entry ->
            val catOk = selectedCategory == MagpieIconCategory.ALL || entry.category == selectedCategory
            val qOk = q.isEmpty() ||
                entry.id.contains(q) ||
                entry.label.lowercase().contains(q) ||
                entry.keywords.lowercase().contains(q)
            catOk && qOk
        }
    }

    MinisModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "内置供应商图标库",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "共 ${filtered.size} 个",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // 搜索框
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Icon(
                    imageVector = AppIcons.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.size(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "搜索厂商或模型（如 deepseek、硅基、火山）",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // 分类胶囊
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MagpieIconCategory.entries.forEach { cat ->
                    val selected = cat == selectedCategory
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            )
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = cat.label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // 4 列网格
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp, max = 380.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it.id }) { item ->
                    val token = ProviderIconStore.builtinToken(item.id)
                    val isSelected = currentToken == token
                    val bitmap = remember(token) { ProviderIconStore.bitmap(context, token) }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectToken(token) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        },
                        border = if (isSelected) {
                            BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        },
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                modifier = Modifier.size(34.dp),
                                shape = RoundedCornerShape(9.dp),
                                color = Color.White,
                                border = BorderStroke(0.5.dp, Color.Black.copy(alpha = 0.08f)),
                            ) {
                                Box(
                                    modifier = Modifier.padding(4.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (bitmap != null) {
                                        Image(
                                            bitmap = bitmap.asImageBitmap(),
                                            contentDescription = item.label,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = item.label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}
