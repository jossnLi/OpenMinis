package com.openminis.app.ui.settings

import com.openminis.app.ui.theme.AppIcons
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.openminis.app.auth.OpenAIOAuthManager
import com.openminis.app.auth.OpenRouterOAuthManager
import com.openminis.app.data.model.ProviderCredential
import com.openminis.app.data.model.ProviderInstance
import com.openminis.app.data.model.ProviderType
import com.openminis.app.data.repository.ProviderRepository
import com.openminis.app.R
import kotlinx.coroutines.launch
import java.util.UUID
import com.openminis.app.ui.components.MinisButton
import androidx.compose.foundation.border
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.openminis.app.ui.components.MinisTextButton
import com.openminis.app.ui.components.RowLabel
import com.openminis.app.ui.components.SectionTextField

private enum class AddProviderStep {
    CHOOSE_TYPE,
    CHOOSE_CREDENTIAL,
    CONFIGURE,
}

@Composable
fun AddProviderScreen(
    providerRepository: ProviderRepository,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    var step by remember { mutableStateOf(AddProviderStep.CHOOSE_TYPE) }
    var selectedType by remember { mutableStateOf<ProviderType?>(null) }
    var selectedCredential by remember { mutableStateOf<ProviderCredential?>(null) }
    // [T-android-provider-voice] Non-null when the flow was entered from a
    // Voice Chat Provider template row — preseeds type/base URL/label/appendV1
    // on the configure step (mirrors iOS applyVoiceTemplate).
    var selectedVoiceTemplate by remember {
        mutableStateOf<com.openminis.app.data.model.VoiceProviderTemplate?>(null)
    }

    // Unified back handler: reuse each step's onBack so predictive-back gesture
    // and the top-bar arrow behave identically (go back to prior step, not exit).
    val handleBack: () -> Unit = {
        when (step) {
            AddProviderStep.CHOOSE_TYPE -> onBack()
            AddProviderStep.CHOOSE_CREDENTIAL -> {
                step = AddProviderStep.CHOOSE_TYPE
                selectedType = null
            }
            AddProviderStep.CONFIGURE -> {
                // Voice-template entry skipped the credential step entirely —
                // back returns straight to the type/template list.
                if (selectedVoiceTemplate != null) {
                    step = AddProviderStep.CHOOSE_TYPE
                    selectedType = null
                    selectedVoiceTemplate = null
                } else {
                    val creds = availableCredentials(selectedType!!)
                    if (creds.size == 1) {
                        step = AddProviderStep.CHOOSE_TYPE
                        selectedType = null
                    } else {
                        step = AddProviderStep.CHOOSE_CREDENTIAL
                    }
                }
                selectedCredential = null
            }
        }
    }

    // Intercept system back on inner steps; let outer handler pop the route on step 0.
    BackHandler(enabled = step != AddProviderStep.CHOOSE_TYPE) { handleBack() }

    when (step) {
        AddProviderStep.CHOOSE_TYPE -> ChooseProviderScreen(
            onBack = handleBack,
            onSelect = { type ->
                selectedType = type
                val creds = availableCredentials(type)
                if (creds.size == 1) {
                    // Skip credential picker if only one option
                    selectedCredential = creds.first()
                    step = AddProviderStep.CONFIGURE
                } else {
                    step = AddProviderStep.CHOOSE_CREDENTIAL
                }
            },
            onSelectVoiceTemplate = { template ->
                // Mirror iOS applyVoiceTemplate: pick the underlying protocol,
                // force API-key credential, jump straight to configure.
                selectedVoiceTemplate = template
                selectedType = template.providerType
                selectedCredential = ProviderCredential.apiKey
                step = AddProviderStep.CONFIGURE
            },
        )
        AddProviderStep.CHOOSE_CREDENTIAL -> ChooseCredentialScreen(
            providerType = selectedType!!,
            onBack = handleBack,
            onSelect = { credential ->
                selectedCredential = credential
                step = AddProviderStep.CONFIGURE
            },
        )
        AddProviderStep.CONFIGURE -> ConfigureProviderScreen(
            providerType = selectedType!!,
            credentialType = selectedCredential!!,
            providerRepository = providerRepository,
            voiceTemplate = selectedVoiceTemplate,
            onBack = handleBack,
            onSaved = onSaved,
        )
    }
}

/** Display order matching iOS. */
private val providerDisplayOrder = listOf(
    ProviderType.openAI,
    ProviderType.anthropic,
    ProviderType.gemini,
    ProviderType.xAI,
    ProviderType.kimiCode,
    ProviderType.openRouter,
)

// [T-copilot-provider] Copilot is appended to `providerDisplayOrder` at the
// call site, gated on CopilotFeatureFlag. Gating the LIST rather than the enum
// is what makes the kill switch cheap: an instance a user already created keeps
// decoding, rendering and running — flipping the flag off stops new sign-ups
// without stranding anyone mid-conversation or making their saved provider
// un-decodable.

/**
 * Official brand mark per provider type. The marks carry their own brand colour, so the
 * paired Color is [Color.Unspecified] — callers must pass that straight through as the
 * icon tint, otherwise the brand colour would be flattened to the row's content colour.
 */
internal fun providerIcon(type: ProviderType): Pair<ImageVector, Color> = providerBrandMark(type)

/** Returns available credential types per provider. */
private fun voiceKeyGuideRes(templateId: String): Int? = when (templateId) {
    "elevenlabs" -> R.string.voice_key_guide_elevenlabs
    "fishaudio" -> R.string.voice_key_guide_fishaudio
    "deepgram" -> R.string.voice_key_guide_deepgram
    "azure-tts" -> R.string.voice_key_guide_azure_tts
    "minimax" -> R.string.voice_key_guide_minimax
    "alibaba" -> R.string.voice_key_guide_alibaba
    "doubao" -> R.string.voice_key_guide_doubao
    "xunfei" -> R.string.voice_key_guide_xunfei
    "mimo" -> R.string.voice_key_guide_mimo
    "deepseek" -> R.string.voice_key_guide_deepseek
    else -> null
}

@Composable
private fun KeyGuideBlock(guide: String?, url: String?) {
    val context = LocalContext.current
    Column(
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
    ) {
        if (guide != null) {
            Text(
                text = guide,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (url != null) {
            Text(
                text = stringResource(R.string.voice_key_get_api_key),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .clickable {
                        runCatching {
                            context.startActivity(
                                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)),
                            )
                        }
                    },
            )
        }
    }
}

private fun availableCredentials(type: ProviderType): List<ProviderCredential> {
    return when (type) {
        ProviderType.openRouter -> listOf(ProviderCredential.apiKey, ProviderCredential.oauth)
        ProviderType.anthropic,
        ProviderType.openAI -> listOf(ProviderCredential.apiKey, ProviderCredential.oauth)
        ProviderType.gemini -> listOf(ProviderCredential.apiKey)
        // xAI Grok primarily targets SuperGrok / X Premium+ OAuth, but also
        // offers a plain API key path (api.x.ai). Mirror OpenAI's pattern
        // of exposing both so users on tiers without OAuth API access can
        // still configure manually.
        ProviderType.xAI -> listOf(ProviderCredential.oauth, ProviderCredential.apiKey)
        // [T-kimi-oauth] Primary target is the Coding Plan device-code
        // sign-in; a manual Moonshot API key remains available.
        ProviderType.kimiCode -> listOf(ProviderCredential.oauth, ProviderCredential.apiKey)
        // [T-copilot-provider] OAuth ONLY. There is no user-obtainable API key
        // for the Copilot chat endpoint — offering a key field would invite
        // people to paste a GitHub PAT, which the endpoint rejects.
        ProviderType.githubCopilot -> listOf(ProviderCredential.oauth)
        ProviderType.trae, ProviderType.loomy, ProviderType.workbuddy,
        ProviderType.raccoon, ProviderType.kiro, ProviderType.todayAI ->
            listOf(ProviderCredential.oauth)
        ProviderType.localLlama -> listOf(ProviderCredential.apiKey)
        // [T-android-provider-type-parity] Responses API instances authenticate
        // exactly like OpenAI ones (API key, or a Codex OAuth login).
        ProviderType.openAIResponses -> listOf(ProviderCredential.apiKey, ProviderCredential.oauth)
        // Undrivable types: an API key is the only thing worth showing, and the
        // screen never offers them for creation anyway.
        ProviderType.antigravity,
        ProviderType.unsupported -> listOf(ProviderCredential.apiKey)
    }
}

// -- Step 1: Choose Provider Type --

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChooseProviderScreen(
    onBack: () -> Unit,
    onSelect: (ProviderType) -> Unit,
    onSelectVoiceTemplate: (com.openminis.app.data.model.VoiceProviderTemplate) -> Unit = {},
) {
    // [T-add-provider-redesign] 两个纯 UI 状态，不进 ViewModel：
    // 搜索词只在这一屏的生命周期内有意义；语音模板是否展开同理。把它们放进
    // ViewModel 会让「退出再进来」记住上次的搜索词，反而像页面坏了。
    var query by remember { mutableStateOf("") }
    var voiceExpanded by remember { mutableStateOf(false) }

    val offeredTypes = providerDisplayOrder + listOf(
        ProviderType.localLlama,
        ProviderType.githubCopilot,
        ProviderType.trae,
        ProviderType.loomy,
        ProviderType.workbuddy,
        ProviderType.raccoon,
        ProviderType.kiro,
        ProviderType.todayAI,
    )
    val templates = com.openminis.app.data.model.VoiceProviderTemplate.all

    // 先把「类型 → 标题 / 副标题」算成一张表：标题是产品名（保持英文，不翻译），
    // 副标题走 stringResource。这一屏要按名称过滤，所以在组合里先算好、后面只做
    // 字符串比对，比在每一行里现算更省，也让「无结果」判断只有一处。
    val rows = offeredTypes.map { type ->
        val title = when (type) {
            ProviderType.openAI -> "OpenAI / Compatible API"
            ProviderType.anthropic -> "Anthropic / Compatible API"
            ProviderType.gemini -> "Google Gemini"
            ProviderType.openRouter -> "OpenRouter"
            ProviderType.xAI -> "xAI (Grok)"
            ProviderType.kimiCode -> "Kimi Code"
            ProviderType.githubCopilot -> "GitHub Copilot"
            ProviderType.trae -> "Trae"
            ProviderType.loomy -> "Loomy"
            ProviderType.workbuddy -> "WorkBuddy"
            ProviderType.raccoon -> "小浣熊"
            ProviderType.kiro -> "Kiro"
            ProviderType.todayAI -> "Today AI"
            ProviderType.localLlama -> "本地大模型 (llama.cpp)"
            // [T-android-provider-type-parity] 未在精选列表里的类型回落到枚举自带的
            // 显示名，避免这里漏一个就编译不过。
            ProviderType.openAIResponses,
            ProviderType.antigravity,
            ProviderType.unsupported -> type.displayName
        }
        val subtitle = when (type) {
            ProviderType.openAI -> stringResource(R.string.add_provider_subtitle_openai)
            ProviderType.anthropic -> stringResource(R.string.add_provider_subtitle_anthropic)
            ProviderType.gemini -> stringResource(R.string.add_provider_subtitle_gemini)
            ProviderType.openRouter -> stringResource(R.string.add_provider_subtitle_openrouter)
            ProviderType.xAI -> stringResource(R.string.add_provider_subtitle_xai)
            ProviderType.kimiCode -> stringResource(R.string.add_provider_subtitle_kimi)
            ProviderType.githubCopilot -> stringResource(R.string.add_provider_subtitle_copilot)
            ProviderType.trae -> "字节 Trae 网页授权登录（支持国内版 / 国际版、额度与每日签到）"
            ProviderType.loomy -> "手机号短信验证码登录，支持点数余额与任务"
            ProviderType.workbuddy -> "腾讯 WorkBuddy（CodeBuddy）设备扫码/网页授权"
            ProviderType.raccoon -> "商汤小浣熊网页授权登录"
            ProviderType.kiro -> "AWS Builder ID 登录或 ksk_ API Key / Token 导入"
            ProviderType.todayAI -> "手机号短信验证码登录（支持国内 / 国际站点）"
            ProviderType.localLlama -> "端侧离线直跑 .gguf 模型，无需联网与 API Key"
            ProviderType.openAIResponses,
            ProviderType.antigravity,
            ProviderType.unsupported -> stringResource(R.string.add_provider_subtitle_openai)
        }
        Triple(type, title, subtitle)
    }

    // 过滤两个字段：名字和副标题。副标题里写着「能接哪几家」（DeepSeek / Groq），
    // 用户常常是拿着厂商名来找的，只比名字会让这些搜索全部落空。
    val visibleRows = if (query.isBlank()) {
        rows
    } else {
        rows.filter {
            it.second.contains(query, ignoreCase = true) || it.third.contains(query, ignoreCase = true)
        }
    }

    SettingsScaffold(
        title = stringResource(R.string.provider_list_add_provider),
        onBack = onBack,
    ) {
        Spacer(Modifier.height(4.dp))
        ProviderSearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = stringResource(R.string.add_provider_search_hint),
        )
        Spacer(Modifier.height(12.dp))

        val coreTypes = offeredTypes.filter { !it.isGatewayBacked }
        val gatewayTypes = offeredTypes.filter { it.isGatewayBacked }
        val coreVisible = visibleRows.filter { it.first in coreTypes }
        val gatewayVisible = visibleRows.filter { it.first in gatewayTypes }

        if (visibleRows.isEmpty()) {
            // 无结果时不留一张空卡片：直接给出「按协议添加」这条真实存在的出口，
            // 因为用户搜不到往往是因为这家没有专属模板，但它的 OpenAI 兼容端点能用。
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        AppIcons.Search,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.add_provider_no_match_title, query),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.add_provider_no_match_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                ProviderType.openAI.let { type ->
                    MinisTextButton(onClick = { onSelect(type) }) {
                        Text(stringResource(R.string.add_provider_use_custom_endpoint))
                    }
                }
            }
        } else {
            @Composable
            fun renderProviderGroupCard(groupRows: List<Triple<ProviderType, String, String>>) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    groupRows.forEachIndexed { index, row ->
                        val (type, title, subtitle) = row
                        val (icon, iconColor) = providerIcon(type)
                        val badge = when (type) {
                            ProviderType.openAI -> stringResource(R.string.add_provider_tag_popular)
                            ProviderType.trae, ProviderType.raccoon -> "网页授权"
                            ProviderType.loomy, ProviderType.todayAI -> "短信登录"
                            ProviderType.workbuddy -> "扫码授权"
                            ProviderType.kiro -> "OAuth / Key"
                            ProviderType.localLlama -> "端侧离线"
                            else -> null
                        }
                        ProviderPickRow(
                            icon = icon,
                            iconTint = iconColor,
                            title = title,
                            tag = badge,
                            subtitle = subtitle,
                            onClick = { onSelect(type) },
                            showDivider = index < groupRows.size - 1,
                            providerType = type,
                        )
                    }
                }
            }

            if (coreVisible.isNotEmpty()) {
                SettingsSection(header = "通用与官方接口") {
                    renderProviderGroupCard(coreVisible)
                }
            }
            if (gatewayVisible.isNotEmpty()) {
                SettingsSection(header = "生态订阅与账号直连") {
                    renderProviderGroupCard(gatewayVisible)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // [T-add-provider-redesign] 语音模板从「一整节」收成「一行入口」。
        //
        // 原来语音服务商与对话服务商各占一节，两节都是 5 行，看起来同等重要；但语音
        // 模板是「按名字选一个、只需补密钥」的轻决策，页面重心应该给上面那张列表。
        // 点开后才展开模板（仍在同一屏，不改导航层级），收起时只是一行。
        if (voiceExpanded) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 14.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(15.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(15.dp),
                    ),
            ) {
                templates.forEachIndexed { index, template ->
                    val capabilityRes = when (template.capability) {
                        com.openminis.app.data.model.VoiceProviderTemplate.Capability.TTS ->
                            R.string.add_provider_voice_capability_tts
                        com.openminis.app.data.model.VoiceProviderTemplate.Capability.ASR ->
                            R.string.add_provider_voice_capability_asr
                        com.openminis.app.data.model.VoiceProviderTemplate.Capability.BOTH ->
                            R.string.add_provider_voice_capability_both
                    }
                    val resolvedBrand = com.openminis.app.ui.theme.ModelBrandIconRegistry.resolveIconWithTint(
                        template.name,
                        template.providerType,
                    )
                    ProviderPickRow(
                        icon = resolvedBrand.icon,
                        iconTint = resolvedBrand.tint,
                        title = template.name,
                        subtitle = stringResource(capabilityRes),
                        onClick = { onSelectVoiceTemplate(template) },
                        showDivider = index < templates.size - 1,
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .padding(horizontal = 14.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(15.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(15.dp),
                    ),
            ) {
                ProviderPickRow(
                    icon = AppIcons.GraphicEq,
                    iconTint = MaterialTheme.colorScheme.onSurface,
                    title = stringResource(R.string.add_provider_voice_chat_providers),
                    subtitle = stringResource(R.string.add_provider_voice_row_meta, templates.size),
                    onClick = { voiceExpanded = true },
                    showDivider = false,
                )
            }
        }

        // 页脚说明：原来是 SettingsSection 的 footer，现在列表是自绘卡片，说明直接
        // 落在列表下方。密钥不上传这句必须保留——它是这一屏唯一的信任承诺。
        Text(
            text = stringResource(R.string.add_provider_you_can_add_multiple_instances_of_the_sa),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp),
        )
        Spacer(Modifier.height(24.dp))
    }
}
// -- Step 2: Choose Credential Type --

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChooseCredentialScreen(
    providerType: ProviderType,
    onBack: () -> Unit,
    onSelect: (ProviderCredential) -> Unit,
) {
    val credentials = availableCredentials(providerType)

    // [T-add-provider-redesign] 选中态 + 底部「继续」，而不是点一下立刻跳走。
    //
    // 为什么改：这一步是整条流程里唯一决定「下一页长什么样」的选择（API Key 页要填
    // 密钥与端点，OAuth 页只要登录），点错要退回来重走两屏。给它一个确认键的代价只是
    // 一次点击，收益是选错时不用回退。
    //
    // 默认选中第一项：只有一个可选项的服务商（GitHub Copilot 仅 OAuth）进来就已经是
    // 选中状态，用户按「继续」即可，不会面对一个需要先点一下的空态。
    var selected by remember(providerType) {
        mutableStateOf(credentials.firstOrNull())
    }

    SettingsScaffold(
        title = stringResource(R.string.add_provider_auth_method),
        onBack = onBack,
        bottomBar = {
            MinisButton(
                onClick = { selected?.let(onSelect) },
                enabled = selected != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(stringResource(R.string.add_provider_continue))
            }
        },
    ) {
        // 顶部一句场景说明，替掉原来那一整段页脚：用户此刻需要知道「这两种方式差在
        // 哪」，而不是「OAuth 走网页、API Key 用密钥」这种把两个选项名重复一遍的话。
        Text(
            text = stringResource(R.string.add_provider_pick_the_auth_method_that_matches_your_a),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 14.dp),
        )

        credentials.forEach { credential ->
            val (title, description, icon) = when (credential) {
                ProviderCredential.apiKey -> Triple(
                    stringResource(R.string.provider_list_api_key),
                    apiKeyDescription(providerType),
                    // [T-add-provider-redesign] 票券而不是钥匙/锁：这里表达的是
                    // 「一串字符换一张通行证」，不是「开锁」也不是「加密中」。
                    AppIcons.Ticket,
                )
                ProviderCredential.oauth -> Triple(
                    "OAuth",
                    oauthDescription(providerType),
                    // 地球：网页登录。和票券恰好构成「一张证 / 一个网页账号」的对照。
                    AppIcons.Public,
                )
            }
            AuthOptionCard(
                title = title,
                description = description,
                icon = icon,
                selected = selected == credential,
                badge = if (credential == ProviderCredential.apiKey && credentials.size > 1) {
                    stringResource(R.string.add_provider_recommended)
                } else {
                    null
                },
                onClick = { selected = credential },
            )
            Spacer(Modifier.height(10.dp))
        }

        Text(
            text = stringResource(R.string.add_provider_choose_authentication),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp),
        )
        Spacer(Modifier.height(24.dp))
    }
}
private fun apiKeyDescription(type: ProviderType): String = when (type) {
    ProviderType.openAI -> "Supports OpenAI official API and compatible third-party endpoints"
    ProviderType.anthropic -> "Use an API key from your Anthropic account"
    ProviderType.gemini -> "Use an API key from your Google Gemini account"
    ProviderType.openRouter -> "Use an API key from your OpenRouter account"
    ProviderType.xAI -> "Use an API key from your xAI Console (api.x.ai)"
    ProviderType.kimiCode -> "Use an API key from your Moonshot account"
    // [T-copilot-provider] Never offered (availableCredentials returns OAuth
    // only); present because this helper is total over the enum.
    ProviderType.githubCopilot -> "GitHub Copilot requires signing in with GitHub"
    ProviderType.openAIResponses -> "Supports the OpenAI Responses API and compatible endpoints"
    else -> "This provider type does not use a standalone API key"
}

private fun oauthDescription(type: ProviderType): String = when (type) {
    ProviderType.anthropic -> "Sign in with your Claude account"
    ProviderType.gemini -> "Sign in with Google for Cloud Code Assist"
    ProviderType.openAI -> "Sign in with OpenAI Codex"
    ProviderType.xAI -> "Sign in with xAI (requires SuperGrok or X Premium+)"
    ProviderType.openRouter -> "Sign in with OpenRouter"
    ProviderType.kimiCode -> "Sign in with your Kimi account (Coding Plan)"
    ProviderType.githubCopilot -> "Sign in with GitHub (requires a Copilot subscription)"
    ProviderType.openAIResponses -> "Sign in with OpenAI Codex"
    else -> "Sign in with ${type.displayName}"
}

// -- Step 3: Configure & Save --

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConfigureProviderScreen(
    providerType: ProviderType,
    credentialType: ProviderCredential,
    providerRepository: ProviderRepository,
    voiceTemplate: com.openminis.app.data.model.VoiceProviderTemplate? = null,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    // Compute default label with auto-increment (e.g. "OpenAI", "OpenAI 2", ...)
    // A voice template preseeds its vendor name instead of the protocol name.
    val config by providerRepository.config.collectAsState()
    val defaultLabel = remember(config) {
        val baseName = voiceTemplate?.name ?: providerType.displayName
        val existingLabels = config.instances.map { it.label }.toSet()
        if (baseName !in existingLabels) baseName
        else {
            var n = 2
            while ("$baseName $n" in existingLabels) n++
            "$baseName $n"
        }
    }

    var label by remember { mutableStateOf(defaultLabel) }
    // [T-provider-name-chinese, port iOS 7b283951] Flips true the
    // first time the user types into the label field. While `false`, the
    // LaunchedEffect below keeps `label` glued to the auto-incremented
    // default, so adding a second OpenAI instance picks up "OpenAI 2"
    // automatically. Once the user edits the label (even just to clear
    // it for typing — including non-ASCII like CJK / kana / emoji),
    // the seed is suppressed so further provider-list changes never
    // clobber what they typed. Without this gate the `remember(config)`
    // recomputation, combined with Compose tearing down + recreating
    // ConfigureProviderScreen on step navigation, makes the field
    // appear to reject Chinese — the iOS root cause a user
    // reported, with the same Android equivalent here.
    var labelEdited by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(defaultLabel, labelEdited) {
        if (!labelEdited) label = defaultLabel
    }
    var apiKey by remember { mutableStateOf("") }
    var customBaseURL by remember { mutableStateOf(voiceTemplate?.baseURL ?: "") }
    // [T-provider-custom-icon] Persisted token of a user-picked picture; null =
    // keep the official brand mark.
    var iconToken by remember { mutableStateOf<String?>(null) }
    // [T-provider-custom-quota] Blank url = the built-in probe keeps running.
    var quotaConfig by remember { mutableStateOf(CustomQuotaConfig()) }
    var connectedAccountSummary by remember { mutableStateOf<String?>(null) }
    val configureContext = androidx.compose.ui.platform.LocalContext.current

    SettingsScaffold(
        title = stringResource(R.string.add_provider_configure_provider, providerType.displayName),
        onBack = onBack,
    ) {
        if (providerType.isGatewayBacked || providerType == ProviderType.localLlama) {
            SettingsSection(
                header = stringResource(R.string.add_provider_identity),
                footer = stringResource(R.string.add_provider_the_label_is_shown_in_the_provider_list_),
            ) {
                SettingsCardBlock {
                    SectionTextField(
                        rowLabel = stringResource(R.string.provider_detail_label),
                        value = label,
                        onValueChange = {
                            label = it
                            labelEdited = true
                        },
                        placeholder = providerType.displayName,
                        singleLine = true,
                    )
                    SettingsHairline()
                    ProviderIconSetting(
                        providerType = providerType,
                        token = iconToken,
                        onTokenChange = { iconToken = it },
                        labelHint = label.ifBlank { null },
                        wrapInCard = false,
                    )
                }
            }
        } else {
            // Identity section — Label only. Each provider auto-suggests a
            // unique label so users don't have to type one for the common case.
            SettingsSection(
                header = stringResource(R.string.add_provider_identity),
                footer = stringResource(R.string.add_provider_the_label_is_shown_in_the_provider_list_),
            ) {
                SettingsCardBlock {
                    SectionTextField(
                        rowLabel = stringResource(R.string.provider_detail_label),
                        value = label,
                        onValueChange = {
                            label = it
                            labelEdited = true
                        },
                        placeholder = providerType.displayName,
                        singleLine = true,
                    )
                }
            }

            // [T-provider-custom-icon] Right under the label: the two things that
            // decide how this provider is recognised in the list, name and mark,
            // therefore sit in the same place instead of the mark being a detail
            // nobody finds after saving.
            SettingsSection(
                header = stringResource(R.string.provider_custom_icon_section),
                footer = stringResource(R.string.provider_custom_icon_section_footer),
            ) {
                ProviderIconSetting(
                    providerType = providerType,
                    token = iconToken,
                    onTokenChange = { iconToken = it },
                    labelHint = voiceTemplate?.name ?: label.ifBlank { null },
                )
            }
        }

        when (credentialType) {
            ProviderCredential.apiKey -> if (providerType == ProviderType.localLlama) {
                SettingsSection(
                    header = "端侧运行时规格",
                    footer = "添加后无需配置 API Key 或域名，可在详情页从本地导入 .gguf 权重，实现完全离线的本地对话与记忆向量计算。",
                ) {
                    val specRows = listOf(
                        Triple(SettingsGlyphs.Memory to Color(0xFF2563EB), "推理内核", "llama.cpp v1.2.0" to true),
                        Triple(SettingsGlyphs.BoltAccel to Color(0xFFD97706), "指令集加速", "ARM64 NEON CPU" to false),
                        Triple(SettingsGlyphs.Layers to Color(0xFF7C3AED), "权重格式", ".gguf (Q4~Q8 / F16)" to false),
                        Triple(SettingsGlyphs.ShieldLock to Color(0xFF10B981), "网络与凭证", "免密钥 · 纯离线" to true),
                    )
                    specRows.forEachIndexed { idx, (glyphAndTint, rowTitle, valAndBold) ->
                        if (idx > 0) SettingsHairline(startInset = 48.dp)
                        val (glyphSpec, tint) = glyphAndTint
                        val (valText, highlightVal) = valAndBold
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SettingsGlyphView(
                                spec = glyphSpec,
                                tint = tint,
                                size = 22.dp,
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = rowTitle,
                                fontSize = 14.5.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = valText,
                                fontSize = 13.5.sp,
                                fontWeight = if (highlightVal) FontWeight.SemiBold else FontWeight.Normal,
                                color = when {
                                    rowTitle == "网络与凭证" -> Color(0xFF059669)
                                    highlightVal -> MaterialTheme.colorScheme.onSurface
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
                val saveLocalOnce = rememberSaveOnce()
                val localCtx = LocalContext.current
                MinisButton(
                    onClick = {
                        if (!saveLocalOnce.claim()) return@MinisButton
                        val instance = ProviderInstance(
                            id = UUID.randomUUID().toString(),
                            label = label.ifBlank { providerType.displayName },
                            providerType = providerType,
                            credentialType = ProviderCredential.apiKey,
                            customIcon = iconToken,
                        )
                        providerRepository.addInstance(instance)
                        providerRepository.triggerAsyncModelReconcile(instance.id)
                        android.widget.Toast.makeText(
                            localCtx,
                            "已添加本地大模型供应商，请进入详情导入 .gguf 模型",
                            android.widget.Toast.LENGTH_SHORT,
                        ).show()
                        onSaved()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    Text(stringResource(R.string.provider_list_add_provider))
                }
            } else {
                ApiKeyConfigSection(
                    providerType = providerType,
                    label = label,
                    apiKey = apiKey,
                    onApiKeyChange = { apiKey = it },
                    customBaseURL = customBaseURL,
                    onCustomBaseURLChange = { customBaseURL = it },
                    iconToken = iconToken,
                    quotaConfig = quotaConfig,
                    onQuotaConfigChange = { quotaConfig = it },
                    providerRepository = providerRepository,
                    initialAppendV1 = voiceTemplate?.appendV1,
                    keyGuide = voiceTemplate?.let { voiceKeyGuideRes(it.id) }?.let { stringResource(it) },
                    keyApplyURL = voiceTemplate?.keyApplyURL,
                    onSaved = onSaved,
                )
            }
            ProviderCredential.oauth -> if (providerType.isGatewayBacked) {
                if (connectedAccountSummary != null) {
                    SettingsSection(
                        header = "账号状态",
                        footer = "已添加到服务商列表，正在同步模型与额度。你可以继续调整上方配置或点击左上角返回。",
                    ) {
                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(Color(0xFF10B981)),
                            )
                            Text(
                                text = "已连接 · ${connectedAccountSummary!!}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                } else {
                    val existingGatewayUids = remember(config, providerType) {
                        config.instances
                            .filter { it.providerType == providerType }
                            .mapNotNull { inst ->
                                providerRepository.loadApiKey(inst.id)?.let { raw ->
                                    dev.aigw.core.provider.ProviderAccount.parse(raw)?.uid
                                }
                            }
                            .toSet()
                    }
                    fun persistGatewayAccount(
                        account: dev.aigw.core.provider.ProviderAccount,
                        usedLabels: MutableSet<String>,
                        preferredLabel: String?,
                    ): ProviderInstance {
                        val instanceId = UUID.randomUUID().toString()
                        val rawBase = preferredLabel?.trim().orEmpty().ifEmpty {
                            account.nickname.ifBlank { providerType.displayName }
                        }
                        var effectiveLabel = rawBase
                        if (effectiveLabel in usedLabels) {
                            var n = 2
                            while ("$rawBase $n" in usedLabels) n++
                            effectiveLabel = "$rawBase $n"
                        }
                        usedLabels.add(effectiveLabel)
                        val encoded = com.openminis.app.provider.gateway.GatewayCoreHost.encodeAccount(account)
                        providerRepository.saveApiKey(instanceId, encoded)
                        val newInst = ProviderInstance(
                            id = instanceId,
                            providerType = providerType,
                            label = effectiveLabel,
                            credentialType = ProviderCredential.oauth,
                            customIcon = iconToken,
                        )
                        providerRepository.addInstance(newInst)
                        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                            runCatching { providerRepository.refreshModels(newInst) }
                            com.openminis.app.quota.QuotaStore.refresh(
                                newInst.id,
                                forced = true,
                                reason = "gateway_added",
                            )
                        }
                        return newInst
                    }

                    GatewayProviderAuthSection(
                        providerType = providerType,
                        actionButtonLabel = null,
                        existingAccountUids = existingGatewayUids,
                        onMultipleAccountsReady = { accounts ->
                            val usedLabels = config.instances.map { it.label }.toMutableSet()
                            var firstTitle = ""
                            accounts.forEachIndexed { idx, acc ->
                                val hint = if (idx == 0 && labelEdited) label else acc.nickname.ifBlank { providerType.displayName }
                                val inst = persistGatewayAccount(acc, usedLabels, hint)
                                if (idx == 0) {
                                    firstTitle = acc.nickname.ifBlank { acc.uid.ifBlank { inst.label } }
                                }
                            }
                            connectedAccountSummary = "$firstTitle 等 ${accounts.size} 个账号"
                            android.widget.Toast.makeText(
                                configureContext,
                                "已批量添加 ${accounts.size} 个 ${providerType.displayName} 账号至服务商列表",
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                        },
                        onAccountReady = { account ->
                            val usedLabels = config.instances.map { it.label }.toMutableSet()
                            val preferred = if (labelEdited) label else label.ifBlank { null }
                            val newInst = persistGatewayAccount(account, usedLabels, preferred)
                            val accountTitle = account.nickname.ifBlank { account.uid.ifBlank { newInst.label } }
                            connectedAccountSummary = accountTitle
                            android.widget.Toast.makeText(
                                configureContext,
                                "${providerType.displayName} 授权成功，已添加至服务商列表",
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                        },
                    )
                }
            } else {
                OAuthConfigSection(
                    providerType = providerType,
                    label = label,
                    providerRepository = providerRepository,
                    onSaved = onSaved,
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ColumnScope.ApiKeyConfigSection(
    providerType: ProviderType,
    label: String,
    apiKey: String,
    onApiKeyChange: (String) -> Unit,
    customBaseURL: String,
    onCustomBaseURLChange: (String) -> Unit,
    // [T-provider-custom-icon] / [T-provider-custom-quota] Both are collected by
    // the parent (they own the save action) and only rendered here.
    iconToken: String? = null,
    quotaConfig: CustomQuotaConfig = CustomQuotaConfig(),
    onQuotaConfigChange: (CustomQuotaConfig) -> Unit = {},
    providerRepository: ProviderRepository,
    // [T-android-provider-voice] Voice templates carry their own v1-suffix
    // policy (e.g. MiMo appends /v1, ElevenLabs must not). null = type default.
    initialAppendV1: Boolean? = null,
    keyGuide: String? = null,
    keyApplyURL: String? = null,
    onSaved: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var showApiKeyPlaintext by remember { mutableStateOf(false) }
    var appendV1Suffix by remember {
        mutableStateOf(initialAppendV1 ?: (providerType != ProviderType.gemini))
    }
    // OpenAI API Format: false = Chat Completions, true = Responses API
    var useResponsesAPI by remember { mutableStateOf(false) }

    // ── Credential ──────────────────────────────────────────────────────
    val keyPlaceholder = when (providerType) {
        ProviderType.anthropic -> "sk-ant-..."
        ProviderType.openAI -> "sk-..."
        ProviderType.gemini -> "Gemini API Key..."
        ProviderType.openRouter -> "sk-or-..."
        ProviderType.xAI -> "xai-..."
        ProviderType.kimiCode -> "sk-..."
        // Unreachable for OAuth-only / gateway-backed providers.
        ProviderType.openAIResponses -> "sk-..."
        else -> "API Key..."
    }
    SettingsSection(
        header = stringResource(R.string.add_provider_credential),
        footer = stringResource(R.string.add_provider_your_key_is_stored_securely_in_encrypted),
    ) {
        SettingsCardBlock {
            // [T-add-provider-redesign] 密钥为空时给一个「粘贴」入口。
            //
            // 这个字段的实际操作 90% 是「从密码管理器或服务商后台复制一串 sk-...」，
            // 而手机上的长按 → 选择 → 粘贴在这个窄输入框里很难点准；给一个明确的
            // 按钮，等于把最常走的那一步提到表面。填了之后按钮消失，把位置让回
            // 「显示/隐藏」，两个动作不在同一时刻争同一个角落。
            val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
            SectionTextField(
                rowLabel = stringResource(R.string.provider_list_api_key),
                value = apiKey,
                onValueChange = onApiKeyChange,
                placeholder = keyPlaceholder,
                singleLine = true,
                visualTransformation = if (showApiKeyPlaintext) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (apiKey.isEmpty()) {
                            MinisTextButton(
                                onClick = {
                                    val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                    if (pasted.isNotEmpty()) onApiKeyChange(pasted)
                                },
                            ) {
                                Text(stringResource(R.string.add_provider_paste))
                            }
                        }
                        IconButton(onClick = { showApiKeyPlaintext = !showApiKeyPlaintext }) {
                            Icon(
                                if (showApiKeyPlaintext) AppIcons.VisibilityOff else AppIcons.Visibility,
                                contentDescription = if (showApiKeyPlaintext) "Hide" else "Show",
                            )
                        }
                    }
                },
            )
        }
    }
    if (keyGuide != null || keyApplyURL != null) {
        KeyGuideBlock(keyGuide, keyApplyURL)
    }

    // ── Endpoint (skip for OpenRouter — fixed base URL) ─────────────────
    if (providerType != ProviderType.openRouter) {
        val defaultUrl = when (providerType) {
            ProviderType.gemini -> "https://generativelanguage.googleapis.com/v1beta"
            ProviderType.anthropic -> "https://api.anthropic.com"
            ProviderType.openAI -> "https://api.openai.com"
            else -> "https://api.example.com"
        }
        // T-mimo-anthropic-endpoint-android: Anthropic third-party
        // compatible services (e.g. Mimo) frequently host the Anthropic
        // surface under a path suffix like "/anthropic" rather than at
        // the host root. Users routinely paste just the host
        // (https://token-plan-cn.xiaomimimo.com) and hit 404 because
        // /v1/messages then resolves to the wrong route. Surface a hint
        // on the Anthropic endpoint footer so this can be discovered
        // without scraping issue threads. Default Anthropic + other
        // provider types keep their original footer copy.
        val baseUrlFooter = if (providerType == ProviderType.gemini) {
            stringResource(R.string.add_provider_endpoint_footer_gemini)
        } else if (providerType == ProviderType.anthropic) {
            stringResource(R.string.add_provider_endpoint_anthropic_hint)
        } else if (appendV1Suffix) {
            stringResource(R.string.add_provider_endpoint_footer_default)
        } else {
            stringResource(R.string.add_provider_endpoint_footer_verbatim)
        }
        SettingsSection(
            header = stringResource(R.string.add_provider_endpoint),
            footer = baseUrlFooter,
        ) {
            SettingsCardBlock {
                SectionTextField(
                    rowLabel = stringResource(R.string.add_provider_custom_api_base_optional),
                    value = customBaseURL,
                    onValueChange = onCustomBaseURLChange,
                    placeholder = defaultUrl,
                    singleLine = true,
                )
            }
            // Auto Append "/v1" toggle (not for Gemini — Gemini uses full path)
            if (providerType != ProviderType.gemini) {
                SettingsSwitchRow(
                    title = stringResource(R.string.add_provider_auto_append_v1_quoted),
                    checked = appendV1Suffix,
                    onCheckedChange = { appendV1Suffix = it },
                    showDivider = false,
                )
            }
        }
    }

    // ── API Format (OpenAI only) ────────────────────────────────────────
    if (providerType == ProviderType.openAI) {
        SettingsSection(
            header = stringResource(R.string.provider_detail_api_format),
            footer = if (useResponsesAPI) {
                stringResource(R.string.provider_detail_api_format_footer_responses)
            } else {
                stringResource(R.string.provider_detail_api_format_footer_chat)
            },
        ) {
            // [T-provider-detail-paper] M3 SegmentedButton draws its own 40dp
            // deep track with an outline; on this paper the control read as a
            // hole punched in the page. SettingsSegmented is the same language
            // as the detail page, and carries its own 12dp side padding, so it
            // sits directly in the section rather than inside a card block.
            SettingsSegmented(
                items = listOf(
                    stringResource(R.string.provider_detail_chat_completions),
                    stringResource(R.string.provider_detail_responses_api),
                ),
                selectedIndex = if (useResponsesAPI) 1 else 0,
                onSelect = { useResponsesAPI = it == 1 },
                // SettingsSegmented insets itself 12dp, which is right when it
                // follows a card block but leaves it 4dp wider than the cards
                // here, where it sits directly in the section. Nudge it out to
                // the same 16dp edge as everything above it.
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }

    // ── Balance endpoint (optional, user supplied) ──────────────────────
    // [T-provider-custom-quota] Only meaningful for key-authenticated
    // providers: the endpoint is authorised with the same key, and an OAuth
    // instance has no key to send.
    SettingsSection(
        header = stringResource(R.string.provider_quota_custom_section),
        footer = stringResource(R.string.provider_quota_custom_section_footer),
    ) {
        CustomQuotaConfigCard(
            config = quotaConfig,
            onChange = onQuotaConfigChange,
        )
    }

    // ── Save button (outside any section — terminal action) ────────────
    Spacer(Modifier.height(20.dp))
    val saveOnce = rememberSaveOnce()
    MinisButton(
        onClick = {
            if (!saveOnce.claim()) return@MinisButton
            val trimmedBase = customBaseURL.trim()
            val instance = ProviderInstance(
                id = UUID.randomUUID().toString(),
                label = label.ifBlank { providerType.displayName },
                providerType = providerType,
                credentialType = ProviderCredential.apiKey,
                customBaseURL = trimmedBase.ifEmpty { null },
                appendV1Suffix = appendV1Suffix,
                // Only OpenAI-family providers expose the Responses API toggle.
                useResponsesAPI = providerType == ProviderType.openAI && useResponsesAPI,
                customIcon = iconToken,
                quotaApiUrl = quotaConfig.url.trim().ifEmpty { null },
                quotaApiJsonPath = quotaConfig.path.trim().ifEmpty { null },
                quotaApiUnit = quotaConfig.unit.trim().ifEmpty { null },
            )
            providerRepository.addInstance(instance)
            if (quotaConfig.isConfigured) {
                CustomQuotaExtrasStore.save(
                    context,
                    instance.id,
                    CustomQuotaExtras(quotaConfig.method, quotaConfig.headers, quotaConfig.scale),
                )
            }
            // [T-empty-key-compat-endpoints] Never persist an empty string as
            // the key — usableApiKey() treats absent as the keyless-valid case.
            if (apiKey.isNotBlank()) {
                providerRepository.saveApiKey(instance.id, apiKey.trim())
            }
            // Auto-refresh models (fetches from API or falls back to models.dev).
            // [T-provider-refresh-outlives-screen] (GH#265) On the repository's
            // scope: onSaved() pops this screen on the next line, which cancels
            // rememberCoroutineScope() and used to kill the fetch before it ran.
            providerRepository.triggerAsyncModelReconcile(instance.id)
            onSaved()
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        // [T-empty-key-compat-endpoints] An empty key is a valid input when
        // targeting a third-party OpenAI/Anthropic-compatible endpoint
        // (custom base URL filled in) — ollama / LM Studio / LiteLLM /
        // private relays need no key. Official endpoints and OAuth flows
        // keep requiring a credential. Mirrors iOS AddProviderView.
        enabled = apiKey.isNotBlank() || (
            customBaseURL.isNotBlank() &&
                (providerType == ProviderType.openAI || providerType == ProviderType.anthropic)
        ),
    ) {
        Text(stringResource(R.string.provider_list_add_provider))
    }
}

@Composable
private fun ColumnScope.OAuthConfigSection(
    providerType: ProviderType,
    label: String,
    providerRepository: ProviderRepository,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pendingInstanceId = remember { UUID.randomUUID().toString() }
    var isAuthenticating by remember { mutableStateOf(false) }
    var isAuthenticated by remember { mutableStateOf(false) }
    var maskedToken by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Manual OAuth token entry state
    var manualToken by remember { mutableStateOf("") }
    var customBaseURL by remember { mutableStateOf("") }
    var appendV1Suffix by remember { mutableStateOf(providerType != ProviderType.gemini) }

    val signInLabel = when (providerType) {
        ProviderType.anthropic -> "Sign in with Claude"
        ProviderType.gemini -> "Sign in with Google"
        ProviderType.openAI -> "Sign in with OpenAI"
        ProviderType.openRouter -> "Sign in with OpenRouter"
        ProviderType.xAI -> "Sign in with xAI"
        ProviderType.kimiCode -> "Sign in with Kimi Code"
        ProviderType.githubCopilot -> "Sign in with GitHub"
        ProviderType.openAIResponses -> "Sign in with OpenAI"
        else -> "Sign in"
    }

    // [T-kimi-oauth] Device-code dialog state: non-null while a Kimi login is
    // waiting for the user to authorize on auth.kimi.com. Set by the login
    // coroutine's onDeviceCode callback and RENDERED below — the iOS lesson
    // was a write-only state nobody displayed ("button does nothing").
    var kimiDeviceAuth by remember {
        mutableStateOf<com.openminis.app.auth.KimiDeviceFlow.DeviceAuthorization?>(null)
    }
    var kimiLoginJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    kimiDeviceAuth?.let { auth ->
        KimiDeviceLoginDialog(
            userCode = auth.userCode,
            verificationUrl = auth.openUrl,
            onCancel = {
                kimiLoginJob?.cancel()
                kimiDeviceAuth = null
            },
        )
    }

    // [T-copilot-provider] Same shape, separate state: both dialogs are driven
    // by the login coroutine's onDeviceCode callback, and sharing one variable
    // would make the type ambiguous.
    var copilotDeviceAuth by remember {
        mutableStateOf<com.openminis.app.auth.CopilotDeviceFlow.DeviceAuthorization?>(null)
    }
    // [T-copilot-disclaimer] Gate state for the pre-login notice. Declared
    // before the sign-in section so both the button and the sheet see it.
    var showCopilotDisclaimer by remember { mutableStateOf(false) }

    copilotDeviceAuth?.let { auth ->
        KimiDeviceLoginDialog(
            userCode = auth.userCode,
            verificationUrl = auth.verificationUri,
            onCancel = {
                kimiLoginJob?.cancel()
                copilotDeviceAuth = null
            },
            title = stringResource(R.string.copilot_login_title),
            instructions = stringResource(R.string.copilot_login_instructions),
            // [T-android-copilot-disclaimer-parity] No risk notice here, as on
            // iOS: this screen is reached only THROUGH the consent dialog, which
            // the user has just read and accepted. Restating it a third time on
            // the screen where they are entering a code is noise competing with
            // the instructions that actually matter.
        )
    }

    if (isAuthenticated) {
        // ── Authenticated state — Token + Save ─────────────────────────
        //
        // [T-android-copilot-no-post-signin-reminder] Copilot gets the SAME
        // post-sign-in footer as every other provider.
        //
        // It used to get a separate "unofficial — at your own risk" reminder
        // here. Removed to match iOS, where the equivalent notice was retired
        // with the reasoning that the disclosure now lives entirely in the
        // sign-in consent page: by the time this footer is on screen the user
        // has already read the full notice and pressed accept, so restating a
        // one-line version of it adds nothing they have not just agreed to —
        // and it displaced the genuinely useful line about where the token is
        // stored.
        SettingsSection(
            header = stringResource(R.string.add_provider_authentication),
            footer = stringResource(R.string.add_provider_sign_in_succeeded_the_token_is_stored_in),
        ) {
            SettingsCardBlock {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        AppIcons.CheckBox,
                        contentDescription = null,
                        tint = Color(0xFF34C759),
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.add_provider_authenticated), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                }
                if (maskedToken != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.add_provider_token), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        maskedToken!!,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        val saveOnce = rememberSaveOnce()
        MinisButton(
            onClick = {
                if (!saveOnce.claim()) return@MinisButton
                val instance = ProviderInstance(
                    id = pendingInstanceId,
                    label = label.ifBlank { providerType.displayName },
                    providerType = providerType,
                    credentialType = ProviderCredential.oauth,
                )
                providerRepository.addInstance(instance)
                // Auto-refresh models (fetches from API or falls back to models.dev).
                // [T-provider-refresh-outlives-screen] (GH#265) Not on this
                // screen's scope — onSaved() pops the screen and would cancel it,
                // leaving an OAuth provider on the stale built-in catalog.
                providerRepository.triggerAsyncModelReconcile(instance.id)
                onSaved()
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            Text(stringResource(R.string.add_provider_save_provider))
        }
    } else {
        // ── Sign In ────────────────────────────────────────────────────
        SettingsSection(
            header = stringResource(R.string.provider_detail_sign_in),
            footer = stringResource(R.string.add_provider_opens_the_provider_s_web_sign_in_flow_af),
        ) {
            SettingsCardBlock {
                // [T-copilot-disclaimer] The Copilot sign-in is gated: tapping
                // the button opens the disclaimer instead of starting the
                // flow, and ONLY the sheet's accept action calls this. Written
                // as a named lambda so there is exactly one path that can
                // begin Device Flow — an inline onClick would leave the
                // ungated call site one edit away from coming back.
                val beginSignIn: () -> Unit = {
                    isAuthenticating = true
                    errorMessage = null
                    kimiLoginJob = scope.launch {
                            try {
                                when (providerType) {
                                    ProviderType.kimiCode -> {
                                        // [T-kimi-oauth] Device-code flow: the
                                        // onDeviceCode callback flips the dialog
                                        // state as soon as the code is issued;
                                        // login() keeps polling underneath and
                                        // returns once the user authorizes.
                                        val key = com.openminis.app.auth.KimiOAuthManager.login(
                                            context, pendingInstanceId, providerRepository,
                                            onDeviceCode = { auth -> kimiDeviceAuth = auth },
                                        )
                                        kimiDeviceAuth = null
                                        maskedToken = maskOAuthToken(key)
                                    }
                                    ProviderType.githubCopilot -> {
                                        // [T-copilot-provider] Same device-code
                                        // shape as Kimi. login() also performs
                                        // the first session-token exchange, so
                                        // an account without Copilot access
                                        // fails HERE rather than on first send.
                                        val key = com.openminis.app.auth.CopilotOAuthManager.login(
                                            context, pendingInstanceId,
                                            onDeviceCode = { auth -> copilotDeviceAuth = auth },
                                        )
                                        copilotDeviceAuth = null
                                        maskedToken = maskOAuthToken(key)
                                    }
                                    ProviderType.openRouter -> {
                                        val key = OpenRouterOAuthManager.login(context, pendingInstanceId, providerRepository)
                                        maskedToken = maskOAuthToken(key)
                                    }
                                    ProviderType.anthropic -> {
                                        val key = com.openminis.app.auth.ClaudeOAuthManager.login(context, pendingInstanceId, providerRepository)
                                        maskedToken = maskOAuthToken(key)
                                    }
                                    ProviderType.openAI -> {
                                        val key = OpenAIOAuthManager.login(context, pendingInstanceId, providerRepository)
                                        maskedToken = maskOAuthToken(key)
                                    }
                                    ProviderType.xAI -> {
                                        val key = com.openminis.app.auth.XAIOAuthManager.login(context, pendingInstanceId, providerRepository)
                                        maskedToken = maskOAuthToken(key)
                                    }
                                    else -> {
                                        throw Exception("OAuth not yet implemented for ${providerType.displayName}")
                                    }
                                }
                                isAuthenticated = true
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                // [T-kimi-oauth] User dismissed the device-code
                                // dialog — not an error; just reset the button.
                                kimiDeviceAuth = null
                                copilotDeviceAuth = null
                                throw e
                            } catch (e: Exception) {
                                kimiDeviceAuth = null
                                copilotDeviceAuth = null
                                // T-android-codex-oauth-dns: surface a
                                // localized "check network / proxy" hint
                                // when the OAuth manager flags a DNS /
                                // socket-timeout failure. Other failures
                                // (4xx, token format) keep their raw
                                // message so we don't lose diagnostic
                                // signal.
                                // [T-android-oauth-failure-diagnostics] Log the
                                // exception before reducing it to a string. The
                                // fallback below renders a bare "Authentication
                                // failed" whenever `message` is null, which is
                                // exactly the case that tells the user nothing
                                // AND left no trace to diagnose — a Copilot
                                // sign-in that completed the device flow
                                // reported it with nothing in the log.
                                android.util.Log.e(
                                    "AddProviderOAuth",
                                    "OAuth sign-in failed for $providerType: " +
                                        "${e.javaClass.name}: ${e.message}",
                                    e,
                                )
                                errorMessage = if (e is com.openminis.app.auth.OAuthNetworkUnreachableException) {
                                    context.getString(R.string.add_provider_oauth_network_unreachable)
                                } else {
                                    e.message ?: "${e.javaClass.simpleName}: authentication failed"
                                }
                            } finally {
                                isAuthenticating = false
                            }
                    }
                }

                // [T-copilot-disclaimer] Mounted HERE, inside the section that
                // owns `beginSignIn`, so accept calls it directly. An earlier
                // draft hoisted the dialog and passed the action through a
                // nullable state — that made "accept does nothing" a
                // reachable state, which is exactly the bug this gate exists
                // to prevent the inverse of.
                if (showCopilotDisclaimer) {
                    CopilotDisclaimerDialog(
                        onAccept = {
                            // [T-android-copilot-consent-remembered] Record the
                            // acceptance so the notice is shown once rather than
                            // on every sign-in. A warning that appears every
                            // time is one the reader learns to tap past.
                            com.openminis.app.util.CopilotFeatureFlag.recordConsent(context)
                            showCopilotDisclaimer = false
                            beginSignIn()
                        },
                        onCancel = { showCopilotDisclaimer = false },
                    )
                }

                MinisButton(
                    onClick = {
                        // [T-copilot-disclaimer] Copilot: show the disclaimer
                        // and stop. Nothing reaches the network until the user
                        // taps accept. Every other provider is unchanged.
                        if (providerType == ProviderType.githubCopilot &&
                            !com.openminis.app.util.CopilotFeatureFlag.hasAcceptedConsent(context)
                        ) {
                            showCopilotDisclaimer = true
                        } else {
                            beginSignIn()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isAuthenticating,
                ) {
                    if (isAuthenticating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.add_provider_signing_in))
                    } else {
                        Text(signInLabel)
                    }
                }
                if (errorMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        // ── Or Configure Manually ──────────────────────────────────────
        //
        // [T-android-copilot-oauth-only] Not for Copilot. Both fields in this
        // section are dead ends there: the manual token is saved as an API key
        // that `makeCopilotProvider` never reads (it wires `oauthTokenProvider`
        // to the session-token minter unconditionally), and a custom base URL
        // would break the fixed host the integration depends on — the editor
        // identity headers and the no-/v1 endpoint layout are a contract with
        // api.githubcopilot.com specifically. iOS reports Copilot as
        // `customBaseURLSupported = false` and excludes it from the manual
        // token entry for the same reasons. Showing fields that are stored,
        // displayed as configured, and then ignored is worse than showing none.
        if (providerType != ProviderType.githubCopilot) {
        val defaultUrl = when (providerType) {
            ProviderType.gemini -> "https://generativelanguage.googleapis.com/v1beta"
            ProviderType.anthropic -> "https://api.anthropic.com"
            ProviderType.openAI -> "https://api.openai.com"
            ProviderType.openRouter -> "https://openrouter.ai/api/v1"
            ProviderType.xAI -> "https://api.x.ai/v1"
            // [T-kimi-oauth] /v1 is load-bearing (…/coding/… 404s without it).
            ProviderType.kimiCode -> "https://api.kimi.com/coding/v1"
            // [T-copilot-provider] API root, no /v1 — /chat/completions and
            // /models both hang directly off it.
            ProviderType.githubCopilot -> com.openminis.app.auth.CopilotDeviceFlow.API_BASE
            ProviderType.openAIResponses -> "https://api.openai.com"
            else -> ""
        }
        SettingsSection(
            header = stringResource(R.string.add_provider_or_configure_manually),
            footer = stringResource(R.string.add_provider_for_third_party_coding_plans_e_g_minimax),
        ) {
            SettingsCardBlock {
                SectionTextField(
                    rowLabel = stringResource(R.string.add_provider_custom_api_base_optional),
                    value = customBaseURL,
                    onValueChange = { customBaseURL = it },
                    placeholder = defaultUrl,
                    singleLine = true,
                )
                Spacer(Modifier.height(12.dp))
                SectionTextField(
                    rowLabel = stringResource(R.string.add_provider_bearer_token),
                    value = manualToken,
                    onValueChange = { manualToken = it },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                )
            }
            if (providerType != ProviderType.gemini) {
                SettingsSwitchRow(
                    title = stringResource(R.string.add_provider_auto_append_v1_quoted),
                    checked = appendV1Suffix,
                    onCheckedChange = { appendV1Suffix = it },
                    showDivider = false,
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        val saveOnce = rememberSaveOnce()
        MinisButton(
            onClick = {
                if (!saveOnce.claim()) return@MinisButton
                val trimmedBase = customBaseURL.trim()
                val instance = ProviderInstance(
                    id = UUID.randomUUID().toString(),
                    label = label.ifBlank { providerType.displayName },
                    providerType = providerType,
                    credentialType = ProviderCredential.oauth,
                    customBaseURL = trimmedBase.ifEmpty { null },
                    appendV1Suffix = appendV1Suffix,
                )
                providerRepository.addInstance(instance)
                // Store the manual token as API key — ProviderFactory uses loadApiKey() for all credential types
                providerRepository.saveApiKey(instance.id, manualToken.trim())
                // [T-provider-refresh-outlives-screen] (GH#265) Survives onSaved()'s pop.
                providerRepository.triggerAsyncModelReconcile(instance.id)
                onSaved()
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            enabled = manualToken.isNotBlank(),
        ) {
            Text(stringResource(R.string.provider_list_add_provider))
        }
        }  // end: manual configuration, hidden for Copilot
    }
}

private fun maskOAuthToken(token: String): String {
    if (token.length <= 4) return "*".repeat(token.length)
    val edge = minOf(10, token.length / 3)
    return token.take(edge) + "*".repeat(10) + token.takeLast(edge)
}

/**
 * One save per Add Provider screen. A fast double tap reached the button's
 * onClick twice before the screen popped: each made a new UUID and
 * addInstance'd it (two identical providers), and the second onSaved()
 * popped the provider list as well - several taps popped past it into a
 * blank screen (kilolonion, 10-19). The first tap claims the save; later
 * taps do nothing.
 */
internal class SaveOnce {
    private val claimed = java.util.concurrent.atomic.AtomicBoolean(false)
    fun claim(): Boolean = claimed.compareAndSet(false, true)
}

@Composable
private fun rememberSaveOnce(): SaveOnce = remember { SaveOnce() }

/**
 * [T-provider-custom-icon] The one row that lets a provider wear the user's own
 * picture.
 *
 * Two decisions worth recording. First, this is a row and not a grid of
 * presets: the interesting cases are logos of relays and routers that ship no
 * artwork at all, and no preset grid can guess those — a photo picker can.
 * Second, the preview shown here is the same [ProviderIcon] the list and the
 * detail hero draw, straight from the file that was just written. A picker that
 * previews its own `Image` would happily show an icon the list cannot load, and
 * the mismatch would only surface after saving.
 */
@Composable
internal fun ProviderIconSetting(
    providerType: ProviderType,
    token: String?,
    onTokenChange: (String?) -> Unit,
    labelHint: String? = null,
    wrapInCard: Boolean = true,
) {
    val context = LocalContext.current
    var showBuiltinLibrary by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            val saved = com.openminis.app.data.provider.ProviderIconStore.save(context, uri)
            if (saved != null) {
                // Replacing: drop the previous file so re-picking repeatedly
                // does not leave orphans behind in filesDir.
                com.openminis.app.data.provider.ProviderIconStore.delete(context, token)
                onTokenChange(saved)
            } else {
                // A pick that decodes to nothing used to return silently, which
                // reads as "the button did nothing". Say so instead.
                android.widget.Toast.makeText(
                    context,
                    context.getString(R.string.provider_custom_icon_error),
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    val contentRow: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { picker.launch("image/*") }
                .defaultMinSize(minHeight = 52.dp)
                .padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProviderIcon(providerType, token, size = 30.dp, labelHint = labelHint)
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.provider_custom_icon_row),
                    fontSize = 14.5.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (token == null) {
                        stringResource(R.string.provider_custom_icon_official)
                    } else {
                        stringResource(R.string.provider_custom_icon_custom)
                    },
                    fontSize = 12.5.sp,
                    lineHeight = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MinisTextButton(onClick = { showBuiltinLibrary = true }) {
                Text("图标库")
            }
            MinisTextButton(onClick = { picker.launch("image/*") }) {
                Text(
                    stringResource(
                        if (token == null) {
                            R.string.provider_custom_icon_pick
                        } else {
                            R.string.provider_custom_icon_replace
                        },
                    ),
                )
            }
            // Reset only exists when there is something to reset — the row
            // starts as one button, not two.
            if (token != null) {
                IconButton(
                    onClick = {
                        com.openminis.app.data.provider.ProviderIconStore.delete(context, token)
                        onTokenChange(null)
                    },
                ) {
                    Icon(
                        imageVector = AppIcons.Delete,
                        contentDescription = stringResource(R.string.provider_custom_icon_reset),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }

    if (wrapInCard) {
        SettingsCardBlock { contentRow() }
    } else {
        contentRow()
    }

    if (showBuiltinLibrary) {
        MagpieIconPickerSheet(
            currentToken = token,
            onDismiss = { showBuiltinLibrary = false },
            onSelectToken = { picked ->
                com.openminis.app.data.provider.ProviderIconStore.delete(context, token)
                onTokenChange(picked)
                showBuiltinLibrary = false
            },
        )
    }
}
