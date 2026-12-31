package com.openminis.app.ui.settings

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.openminis.app.ui.theme.AppIcons
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.openminis.app.data.model.ProviderType
import com.openminis.app.data.repository.ProviderRepository
import com.openminis.app.logging.AppLogger
import com.openminis.app.ui.components.MinisAlertDialog
import com.openminis.app.ui.theme.MinisModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.openminis.app.ui.util.bringIntoViewOnFocus
import com.openminis.app.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.openminis.app.ui.components.contextWindowLabel
import com.openminis.app.ui.components.MinisOutlinedButton
import com.openminis.app.ui.components.MinisSmallButton
import com.openminis.app.ui.components.MinisSmallOutlinedButton
import com.openminis.app.ui.components.MinisSmallTextButton
import com.openminis.app.ui.components.SectionTextField

private const val TAG = "ProviderDetail"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ProviderDetailScreen(
    instanceId: String,
    providerRepository: ProviderRepository,
    onBack: () -> Unit,
    onModelEntryClick: (String) -> Unit = {},
    onAddCustomModel: () -> Unit = {},
    onVoiceServiceClick: (String) -> Unit = {},
) {
    val config by providerRepository.config.collectAsState()
    val liveInstance = config.instances.find { it.id == instanceId }
    var cachedInstance by remember(instanceId) { mutableStateOf(liveInstance) }
    if (liveInstance != null) {
        cachedInstance = liveInstance
    }
    var showDeleteDialog by remember { mutableStateOf(false) }
    // T143: long-press → confirm delete on a single model entry.
    // [T-android-hidden-models-group] Offered for every entry, as on iOS: an
    // API-listed model may come back on a later refresh if the provider still
    // lists it, and its confirmation says so.
    var entryToDelete by remember { mutableStateOf<com.openminis.app.data.model.ModelEntry?>(null) }
    // [T-android-model-row-hide-action] Id of the entry whose long-press menu is
    // open. Keyed by id rather than holding the ModelEntry so the menu re-reads
    // the CURRENT entry after a hide toggle — holding a stale copy would leave
    // the item labelled "Hide" right after hiding it.
    var menuEntryId by remember { mutableStateOf<String?>(null) }
    var showExportSheet by remember { mutableStateOf(false) }
    var hiddenSheetOpen by remember(instanceId) { mutableStateOf(false) }
    var hideFeedback by remember(instanceId) { mutableStateOf<Pair<String, String>?>(null) }
    var deleted by remember { mutableStateOf(false) }
    var gwQuotaReloadTick by remember(instanceId) { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(liveInstance == null, deleted) {
        if (liveInstance == null && !deleted && cachedInstance == null) {
            onBack()
        }
    }
    val instance = liveInstance ?: cachedInstance ?: return

    LaunchedEffect(hideFeedback?.first) {
        val hiddenId = hideFeedback?.first ?: return@LaunchedEffect
        delay(4500)
        if (hideFeedback?.first == hiddenId) hideFeedback = null
    }

    var label by remember { mutableStateOf(instance.label) }
    val labelChanged = label != instance.label

    // [T-android-provider-apikey-save-stale] Hold the stored API key in Compose
    // state, NOT as a plain val that re-reads EncryptedSharedPreferences on every
    // recomposition. saveApiKey() writes with .apply() (async); a recomposition
    // right after Save (isEditingKey=false) would re-read prefs before the write
    // flushed and show the OLD key, making Save look like a no-op. Keeping it in
    // remember + updating it synchronously in onSave reflects the just-saved
    // value immediately, independent of the async flush.
    // [T-android-copilot-not-connected] An OAuth credential does not have to
    // live in the API-key store, so `loadApiKey` alone cannot answer for it.
    //
    // Every other OAuth provider here mirrors its token into that store on
    // login (Kimi, Claude, OpenAI, xAI, OpenRouter all call `saveApiKey`), which
    // is why reading it works for them. Copilot deliberately does not: its
    // credential is the two-tier GitHub/session pair under its own keys, and the
    // API-key path is excluded for it on purpose (T-android-copilot-oauth-only).
    // The result was a sign-in that fully succeeded — device flow complete,
    // session token minted, 28 models loaded — and a detail screen that still
    // said "Not connected", because it was asking the one store the credential
    // is never written to.
    //
    // Asked of the OAuth manager instead, which is what iOS does
    // (`CopilotOAuthManager.shared.isAuthenticated(instanceId:)` in
    // ProviderInstancesView). The placeholder below only has to be non-empty —
    // it drives the connected dot and the Sign In/Sign Out branch; the masked
    // display is meaningless for a credential the user never types, and showing
    // a masked GitHub token here would leak it into a screenshot for no reason.
    val detailContext = androidx.compose.ui.platform.LocalContext.current
    // Ask the same question the provider LIST already asks
    // (`OAuthManager.isAuthenticated()`), so the two screens cannot disagree —
    // and so a provider storing its credential elsewhere is handled by its own
    // manager rather than by a special case here.
    val oauthConnected = instance.credentialType == com.openminis.app.data.model.ProviderCredential.oauth &&
        com.openminis.app.auth.OAuthManager.forInstance(detailContext, instance)
            ?.isAuthenticated() == true
    var storedKey by remember(instanceId) {
        mutableStateOf(
            providerRepository.loadApiKey(instanceId)
                ?: if (oauthConnected) OAUTH_CONNECTED_PLACEHOLDER else "",
        )
    }
    var isEditingKey by remember { mutableStateOf(false) }
    var editKeyValue by remember { mutableStateOf("") }
    var keyVisible by remember { mutableStateOf(false) }
    var showKeyPoolSheet by remember { mutableStateOf(false) }

    var isEnabled by remember { mutableStateOf(instance.isEnabled) }
    var customBaseURL by remember { mutableStateOf(instance.customBaseURL ?: "") }
    var appendV1Suffix by remember { mutableStateOf(instance.appendV1Suffix) }
    // [T-provider-custom-user-agent] Per-provider UA override input. Only the
    // OpenAI-/Anthropic-compat custom-base section surfaces it (see gate below).
    var customUserAgent by remember { mutableStateOf(instance.customUserAgent ?: "") }

    val entries = providerRepository.entriesFor(instanceId)
    // [T-android-hidden-models-group] (#462 / #442) Hidden models used to sit
    // in the main list, dimmed, so a provider with many hidden ones buried the
    // models in use. They now live in a collapsible group at the bottom, the
    // same split as iOS ProviderInstanceDetailView.
    val (visibleEntries, hiddenEntries) = entries.partition { !it.isHidden }
    var isRefreshing by remember { mutableStateOf(false) }
    // [T-codex-dynamic-discovery GH#319] Set when the Codex discovery endpoint
    // rejects the stored credential. Shown as a dialog rather than silently
    // leaving the old list on screen, which would read as a successful refresh
    // while the account is signed out.
    var refreshAuthError by remember { mutableStateOf(false) }
    // [T-android-model-refresh-visible] What the last manual refresh did, shown
    // under the Refresh row - a failed refresh used to look like "nothing happened".
    var refreshOutcome by remember { mutableStateOf<com.openminis.app.data.repository.ProviderRepository.ModelRefreshOutcome?>(null) }

    val exportContext = androidx.compose.ui.platform.LocalContext.current

    // [T-provider-detail-fetch-cta] One refresh implementation. It used to be an
    // inline lambda on a row inside the Models card, where the page's single
    // real action read as one more setting between "Thinking Rules" and the
    // model list. It is now the bottom primary button.
    fun refreshModels() {
        if (isRefreshing) return
        isRefreshing = true
        refreshAuthError = false
        refreshOutcome = null
        scope.launch {
            try {
                // [T-codex-dynamic-discovery GH#319] forceRefresh: this is the
                // manual tap, which must bypass the discovery cache — a Refresh
                // that returns a cached list is not one.
                refreshOutcome = providerRepository.refreshModels(instance, forceRefresh = true)
                AppLogger.info(TAG, "Refreshed models for ${instance.id}")
            } catch (e: com.openminis.app.data.repository.CodexDiscoveryAuthException) {
                AppLogger.warning(TAG, "Refresh rejected credential: ${e.message}")
                refreshAuthError = true
            } finally {
                isRefreshing = false
            }
        }
    }

    SettingsScaffold(
        title = instance.label,
        onBack = onBack,
        // [T-topbar-unify] Header is the centred single-line label only. The
        // brand mark and endpoint line moved entirely into the hero card below —
        // the double-line title duplicated the hero's job and put a left-aligned
        // block on a header that every other page centres.
        actions = {
            MinisSmallTextButton(onClick = { showExportSheet = true }) {
                Text(
                    text = stringResource(R.string.provider_detail_export),
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }
        },
    ) {
        // [T-provider-detail-hero] 页面开头的概览块：一个 32dp 品牌标、
        // 一句「12 个模型」大字、一行「兼容 Anthropic 协议 · 3 个分组引用」。
        //
        // 为什么需要它：原来进到这个页面，第一屏是「标签」输入框和密码框，
        // 也就是说最重要的两个事实——这家服务商贡献了多少模型、被多少个分组
        // 引用——要往下翻过三张卡片才拼得出来。概览块把这两件事放在今天最高
        // 的位置，后面所有卡片都是「针对它的设置」。
        //
        // 协议名不是把 providerType 直接打个字：openAIResponses 跑的是同一套
        // OpenAI 协议，只是换了端点，直接显示枚举名会让用户以为它是另一家厂；
        // Antigravity 走的是 Gemini 账号，同理合并。
        val heroProtocol = when (instance.providerType) {
            com.openminis.app.data.model.ProviderType.openAI,
            com.openminis.app.data.model.ProviderType.openAIResponses -> "OpenAI"
            com.openminis.app.data.model.ProviderType.anthropic -> "Anthropic"
            com.openminis.app.data.model.ProviderType.gemini,
            com.openminis.app.data.model.ProviderType.antigravity -> "Gemini"
            else -> instance.providerType.displayName
        }
        // 分组引用数按「这个实例的 entry 有没有被某个分组收进去」算，而不是
        // 按分组数算：一个模型都不在本组里的分组不算引用，否则这个数字会虚高
        // 到「所有分组」。
        val heroGroupRefs = config.modelGroups.count { g ->
            g.memberEntryIds.any { memberId -> entries.any { it.id == memberId } }
        }
        if (instance.providerType.isGatewayBacked) {
            val gwCtx = androidx.compose.ui.platform.LocalContext.current
            val gwScope = rememberCoroutineScope()
            val gwProvider = remember(instance.providerType) {
                com.openminis.app.provider.gateway.GatewayCoreHost.providerFor(gwCtx, instance.providerType)
            }
            val gwAccount = remember(storedKey, instance.providerType) {
                com.openminis.app.provider.gateway.GatewayCoreHost.parseAccount(
                    gwCtx,
                    instance.providerType,
                    storedKey,
                    instance.label,
                )
            }
            var gwActionBusy by remember { mutableStateOf(false) }
            var gwActionMsg by remember { mutableStateOf<String?>(null) }
            var showGwReauthSheet by remember { mutableStateOf(false) }

            LaunchedEffect(gwActionMsg) {
                val msg = gwActionMsg
                if (!msg.isNullOrBlank()) {
                    android.widget.Toast.makeText(gwCtx, msg, android.widget.Toast.LENGTH_LONG).show()
                    gwActionMsg = null
                }
            }

            SettingsSection {
                SettingsCardBlock {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ProviderIcon(
                                type = instance.providerType,
                                customIcon = instance.customIcon,
                                size = 40.dp,
                                labelHint = instance.label,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = instance.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(2.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(androidx.compose.foundation.shape.CircleShape)
                                            .background(
                                                if (gwAccount != null) Color(0xFF10B981)
                                                else MaterialTheme.colorScheme.error,
                                            ),
                                    )
                                    Text(
                                        text = if (gwAccount != null) {
                                            "已连接 · ${gwAccount.nickname.ifBlank { gwAccount.uid }}"
                                        } else {
                                            "未检测到有效账号凭证，请重新登录"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            androidx.compose.material3.Switch(
                                checked = isEnabled,
                                onCheckedChange = {
                                    isEnabled = it
                                    providerRepository.updateInstance(instance.copy(isEnabled = it))
                                    AppLogger.info(TAG, "Set enabled=$it for ${instance.id}")
                                },
                            )
                        }

                        SettingsHairline()

                        val caps = gwProvider?.capabilities.orEmpty()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (gwAccount != null && caps.contains(dev.aigw.core.provider.ProviderCapability.CHECKIN)) {
                                com.openminis.app.ui.components.MinisSmallButton(
                                    onClick = {
                                        gwActionBusy = true
                                        gwActionMsg = null
                                        gwScope.launch {
                                            val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                runCatching {
                                                    com.openminis.app.provider.gateway.GatewayCoreHost.performAction(
                                                        gwCtx,
                                                        instance,
                                                        storedKey,
                                                        dev.aigw.core.provider.ACTION_CHECKIN,
                                                    )
                                                }
                                            }
                                            gwActionBusy = false
                                            gwActionMsg = res.getOrNull()?.message
                                                ?: res.exceptionOrNull()?.message
                                                ?: "签到完成"
                                            gwQuotaReloadTick += 1
                                            com.openminis.app.quota.QuotaStore.refresh(instance.id, forced = true, reason = "gateway_action")
                                        }
                                    },
                                    enabled = !gwActionBusy,
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        contentColor = MaterialTheme.colorScheme.primary,
                                    ),
                                    elevation = null,
                                ) {
                                    Text("每日签到", fontSize = 12.sp)
                                }
                            }
                            if (gwAccount != null && caps.contains(dev.aigw.core.provider.ProviderCapability.TASKS)) {
                                com.openminis.app.ui.components.MinisSmallButton(
                                    onClick = {
                                        gwActionBusy = true
                                        gwActionMsg = null
                                        gwScope.launch {
                                            val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                runCatching {
                                                    com.openminis.app.provider.gateway.GatewayCoreHost.performAction(
                                                        gwCtx,
                                                        instance,
                                                        storedKey,
                                                        dev.aigw.core.provider.ACTION_TASKS,
                                                    )
                                                }
                                            }
                                            gwActionBusy = false
                                            gwActionMsg = res.getOrNull()?.message
                                                ?: res.exceptionOrNull()?.message
                                                ?: "任务执行完成"
                                            gwQuotaReloadTick += 1
                                            com.openminis.app.quota.QuotaStore.refresh(instance.id, forced = true, reason = "gateway_action")
                                        }
                                    },
                                    enabled = !gwActionBusy,
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    elevation = null,
                                ) {
                                    Text("领取任务", fontSize = 12.sp)
                                }
                            }
                            com.openminis.app.ui.components.MinisSmallButton(
                                onClick = { showGwReauthSheet = true },
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                elevation = null,
                            ) {
                                Text("更换账号", fontSize = 12.sp)
                            }
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = if (heroGroupRefs > 0) "${entries.size} 模型 · $heroGroupRefs 引用" else "${entries.size} 个模型",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            if (showGwReauthSheet) {
                val reauthSheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
                androidx.compose.material3.ModalBottomSheet(
                    onDismissRequest = { showGwReauthSheet = false },
                    sheetState = reauthSheetState,
                    containerColor = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 28.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ProviderIcon(instance.providerType, instance.customIcon, size = 28.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "重新授权 ${instance.providerType.displayName}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { showGwReauthSheet = false }) {
                                Icon(AppIcons.Close, contentDescription = "关闭")
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        GatewayProviderAuthSection(
                            providerType = instance.providerType,
                            actionButtonLabel = "重新授权登录",
                            embeddedInSheet = true,
                            onAccountReady = { newAccount ->
                                val encoded = com.openminis.app.provider.gateway.GatewayCoreHost.encodeAccount(newAccount)
                                providerRepository.saveApiKey(instanceId, encoded)
                                storedKey = encoded
                                showGwReauthSheet = false
                                gwActionMsg = "账号凭证已更新"
                                gwQuotaReloadTick += 1
                                gwScope.launch {
                                    runCatching { providerRepository.refreshModels(instance) }
                                    com.openminis.app.quota.QuotaStore.refresh(instance.id, forced = true, reason = "gateway_reauth")
                                }
                            },
                        )
                    }
                }
            }
        } else {
            ProviderDetailHero(
                providerType = instance.providerType,
                customIcon = instance.customIcon,
                labelHint = instance.label,
                modelCount = entries.size,
                protocolLabel = heroProtocol,
                groupRefCount = heroGroupRefs,
            )
            // ─── Label ──────────────────────────────────────────────────
            SettingsSection(
                header = stringResource(R.string.provider_detail_section_name),
                footer = stringResource(R.string.add_provider_the_label_is_shown_in_the_provider_list_),
            ) {
                SettingsCardBlock {
                    var labelFocused by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .background(
                                if (labelFocused) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.026f)
                                } else {
                                    Color.Transparent
                                },
                            )
                            .padding(start = 12.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.provider_detail_label),
                            fontSize = 14.5.sp,
                            fontWeight = if (labelFocused) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (labelFocused) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                            },
                            modifier = Modifier.width(92.dp),
                            maxLines = 1,
                        )
                        BasicTextField(
                            value = label,
                            onValueChange = { label = it },
                            modifier = Modifier
                                .weight(1f)
                                .onFocusChanged { labelFocused = it.isFocused }
                                .bringIntoViewOnFocus(),
                            singleLine = true,
                            textStyle = TextStyle(
                                fontSize = 14.5.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.End,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            decorationBox = { innerTextField ->
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.CenterEnd,
                                ) { innerTextField() }
                            },
                        )
                        if (labelChanged) {
                            Spacer(modifier = Modifier.width(10.dp))
                            MinisSmallButton(onClick = {
                                providerRepository.updateInstance(instance.copy(label = label))
                                AppLogger.info(TAG, "Updated label for ${instance.id}: '$label'")
                            }) {
                                Text(stringResource(R.string.common_save))
                            }
                        }
                    }
                }
            }

            // ─── Icon [T-provider-custom-icon] ──────────────────────────
            SettingsSection(
                header = stringResource(R.string.provider_custom_icon_section),
                footer = stringResource(R.string.provider_custom_icon_section_footer),
            ) {
                ProviderIconSetting(
                    providerType = instance.providerType,
                    token = instance.customIcon,
                    onTokenChange = { token ->
                        providerRepository.updateInstance(instance.copy(customIcon = token))
                    },
                    labelHint = instance.label,
                )
            }
        }

        // ─── Credential / API Key ───────────────────────────────────
        val isOAuthProvider =
            instance.credentialType == com.openminis.app.data.model.ProviderCredential.oauth
        if (instance.providerType == ProviderType.localLlama) {
            LocalLlamaModelsSection(
                instance = instance,
                providerRepository = providerRepository,
            )
        }
        if (!instance.providerType.isGatewayBacked && instance.providerType != ProviderType.localLlama) {
            SettingsSection(
                header = if (isOAuthProvider) stringResource(R.string.add_provider_credential) else stringResource(R.string.provider_list_api_key),
                footer = if (isOAuthProvider) {
                    "OAuth tokens are stored securely in encrypted storage."
                } else {
                    null
                },
            ) {
                SettingsCardBlock {
                    if (isOAuthProvider) {
                    OAuthCredentialBlock(
                        instance = instance,
                        storedKey = storedKey,
                        providerRepository = providerRepository,
                    )
                } else {
                    ApiKeyCredentialBlock(
                        storedKey = storedKey,
                        keyVisible = keyVisible,
                        onToggleVisibility = { keyVisible = !keyVisible },
                        isEditing = isEditingKey,
                        editValue = editKeyValue,
                        onEditValueChange = { editKeyValue = it },
                        onBeginEdit = {
                            isEditingKey = true
                            editKeyValue = storedKey
                        },
                        onCancelEdit = {
                            isEditingKey = false
                            editKeyValue = ""
                            keyVisible = false
                        },
                        onSave = {
                            providerRepository.saveApiKey(instanceId, editKeyValue)
                            // [T-android-provider-apikey-save-stale] Reflect the
                            // just-saved value in UI state immediately rather than
                            // re-reading the async-written prefs on recomposition.
                            storedKey = editKeyValue
                            AppLogger.info(TAG, "Saved API key for ${instance.id}")
                            isEditingKey = false
                            editKeyValue = ""
                            keyVisible = false
                        },
                    )
                    SettingsHairline(startInset = 0.dp)
                    val poolRev by com.openminis.app.provider.ApiKeyPoolStore.revision.collectAsState()
                    val poolEntries = remember(instanceId, storedKey, poolRev) {
                        providerRepository.loadApiKeyPool(instanceId)
                    }
                    val nowMs = System.currentTimeMillis()
                    val activeCount = poolEntries.count { it.enabled && !it.isInCooldown(nowMs) }
                    val coolingCount = poolEntries.count { it.enabled && it.isInCooldown(nowMs) }
                    val poolSummary = when {
                        poolEntries.size <= 1 -> "可添加多把备用 Key，限流/额度耗尽时自动无感轮转"
                        coolingCount > 0 -> "共 ${poolEntries.size} 把密钥 · $activeCount 可用 · $coolingCount 冷却中"
                        else -> "共 ${poolEntries.size} 把密钥 · $activeCount 可用（故障自动轮转）"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showKeyPoolSheet = true }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "备用密钥池",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = poolSummary,
                                fontSize = 12.sp,
                                color = if (coolingCount > 0) Color(0xFFD97706)
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (poolEntries.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(end = 8.dp),
                            ) {
                                poolEntries.take(4).forEach { e ->
                                    val dotC = when {
                                        !e.enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                        e.isInCooldown(nowMs) -> Color(0xFFD97706)
                                        else -> Color(0xFF2E8B57)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(dotC),
                                    )
                                }
                            }
                        }
                        Icon(
                            imageVector = AppIcons.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            }
        }

        if (showKeyPoolSheet && !isOAuthProvider &&
            !instance.providerType.isGatewayBacked &&
            instance.providerType != ProviderType.localLlama
        ) {
            ApiKeyPoolManageSheet(
                instanceId = instanceId,
                providerLabel = instance.label,
                providerRepository = providerRepository,
                onPrimaryKeyChanged = { newPrimary ->
                    storedKey = newPrimary
                },
                onDismiss = { showKeyPoolSheet = false },
            )
        }

        // Manual Bearer Token (OAuth providers only — proxy override)
        //
        // [T-android-copilot-oauth-only] …except Copilot, whose factory branch
        // never looks this token up: it wires `oauthTokenProvider` straight to
        // the session-token minter. A token pasted here was stored, shown as
        // configured, and then ignored on every request — a dead end that looks
        // like a feature. Mirrors iOS ProviderInstanceDetailView.
        if (isOAuthProvider && instance.providerType != ProviderType.githubCopilot && !instance.providerType.isGatewayBacked) {
            SettingsSection(
                header = stringResource(R.string.provider_detail_manual_bearer_token),
                footer = stringResource(R.string.provider_detail_use_a_static_bearer_token_instead_of_the) +
                    "Useful with custom proxy endpoints.",
            ) {
                SettingsCardBlock {
                    ManualBearerTokenSection(
                        instance = instance,
                        context = androidx.compose.ui.platform.LocalContext.current,
                    )
                }
            }
        }

        // ─── Custom Base URL ────────────────────────────────────────
        if (instance.providerType != ProviderType.openRouter &&
            !instance.providerType.isGatewayBacked &&
            instance.providerType != ProviderType.localLlama
        ) {
            SettingsSection(header = stringResource(R.string.provider_detail_custom_api_base)) {
                // [T-settings-field-row] The URL field joins the card's row
                // rhythm: it used to be a separate padded box floating between
                // two hairlines, so the section read as three unrelated pieces.
                // As a label–value row it lines up with the switch row and the
                // save action around it.
                SectionTextField(
                    rowLabel = stringResource(R.string.provider_detail_url_row),
                    value = customBaseURL,
                    onValueChange = { customBaseURL = it },
                    singleLine = true,
                    placeholder = stringResource(R.string.provider_detail_https_api_example_placeholder),
                    fieldModifier = Modifier.bringIntoViewOnFocus(),
                )
                // [T-provider-detail-paper] The card's internal rules are the
                // shared 7.5% ink hairline. `HorizontalDivider(outlineVariant)`
                // drew the darkest line on the screen between two rows of the
                // same paper — outlineVariant is a border colour, not a rule.
                SettingsHairline()
                // [T-provider-detail-paper] The "/v1" toggle is a ROW like every
                // other decision on this page: 52dp tall, 12dp inset, with the
                // card's own hairline underneath. It used to be a hand-built
                // 44dp Row at a 16dp inset, so it sat 4dp right of the URL field
                // above it and drew a separate `outlineVariant` divider (T231
                // fixed the height; this fixes the inset and the rule).
                SettingsSwitchRow(
                    title = stringResource(R.string.provider_detail_auto_append_v1),
                    checked = appendV1Suffix,
                    onCheckedChange = { appendV1Suffix = it },
                    showDivider = true,
                )
                // [T-provider-custom-user-agent] Custom User-Agent input —
                // only for OpenAI-/Anthropic-compat (relay) protocols. Some
                // gateways reject Minis' default UA and only allow official
                // clients (e.g. Claude Code). Blank → default UA. Official
                // direct OpenAI/Anthropic instances still see the field because
                // protocol == openAI/anthropic; it's harmless there (the value
                // is only injected when this instance has a custom base, and on
                // the official path customUserAgent stays at its default null
                // unless the user typed one — applied verbatim if they do).
                val showUserAgentField = instance.providerType == ProviderType.openAI ||
                    instance.providerType == ProviderType.anthropic
                if (showUserAgentField) {
                    SectionTextField(
                        rowLabel = stringResource(R.string.provider_detail_custom_user_agent),
                        value = customUserAgent,
                        onValueChange = { customUserAgent = it },
                        singleLine = true,
                        placeholder = stringResource(R.string.provider_detail_custom_user_agent_placeholder),
                        fieldModifier = Modifier.bringIntoViewOnFocus(),
                    )
                    SettingsHairline()
                }
                // Save action — TextButton presentation so it reads as a list
                // row rather than a floating filled button inside the card.
                MinisSmallTextButton(
                    onClick = {
                        providerRepository.updateInstance(
                            instance.copy(
                                customBaseURL = customBaseURL.ifBlank { null },
                                appendV1Suffix = appendV1Suffix,
                                // [T-provider-custom-user-agent] Blank → null →
                                // default UA. Only the gated providers can edit
                                // this; for others customUserAgent equals the
                                // unchanged instance value, so the copy is inert.
                                customUserAgent = customUserAgent.ifBlank { null },
                            )
                        )
                        AppLogger.info(
                            TAG,
                            "Saved base URL for ${instance.id}: " +
                                "url='${customBaseURL.ifBlank { "<default>" }}', appendV1=$appendV1Suffix, " +
                                "ua='${customUserAgent.ifBlank { "<default>" }}'",
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.provider_detail_save_url_settings))
                }
            }
        }

        // ─── Network route [FEAT-261021-09] Settings > Network ─────────
        // iOS ProviderNetworkRouteSection: the same setting as this
        // provider's row on Settings > Network > Network Routing.
        ProviderNetworkRouteSection(instance.id)

        // ─── API Format (OpenAI API-key only) ───────────────────────
        if (instance.providerType == ProviderType.openAI &&
            instance.credentialType != com.openminis.app.data.model.ProviderCredential.oauth
        ) {
            SettingsSection(
                header = stringResource(R.string.provider_detail_api_format),
                footer = if (instance.useResponsesAPI) {
                    stringResource(R.string.provider_detail_api_format_footer_responses)
                } else {
                    stringResource(R.string.provider_detail_api_format_footer_chat)
                },
            ) {
                // [T-provider-detail-segmented] API format is a MODE, not a list
                // of destinations — the same control as 主题 on the Appearance
                // page. The M3 SegmentedButton row it replaces drew a 1dp
                // outlined trough with its own check icon, which read as a third
                // kind of control next to the page's switches and field rows.
                SettingsSegmented(
                    items = listOf(
                        stringResource(R.string.provider_detail_chat_completions),
                        stringResource(R.string.provider_detail_responses_api),
                    ),
                    selectedIndex = if (instance.useResponsesAPI) 1 else 0,
                    onSelect = { index ->
                        val want = index == 1
                        if (want != instance.useResponsesAPI) {
                            providerRepository.updateInstance(
                                instance.copy(useResponsesAPI = want),
                            )
                        }
                    },
                )
            }
        }

        // ─── Response idle timeout ──────────────────────────────────
        // [T-sse-idle-timeout] OpenAI-compatible API-key instances only (the
        // Codex sign-in path keeps its own budgets). Per device, not synced:
        // see ResponseIdleTimeoutSetting. Mirrors iOS b15ac8aa3.
        if (instance.providerType == ProviderType.openAI &&
            instance.credentialType != com.openminis.app.data.model.ProviderCredential.oauth
        ) {
            ResponseIdleTimeoutSection(instance.id)
        }

        // ─── Azure OpenAI ───────────────────────────────────────────
        // [T-android-azure-openai] Orthogonal to the API Format picker above —
        // Azure changes only the auth header (api-key:) and URL style (the user
        // pastes the full Azure endpoint, incl. ?api-version, into Custom API
        // Base). OpenAI API-key instances only. Ports iOS azureModeSection.
        if (instance.supportsAzureMode) {
            SettingsSection(
                header = stringResource(R.string.provider_detail_azure_openai),
                footer = stringResource(R.string.provider_detail_azure_openai_footer),
            ) {
                SettingsSwitchRow(
                    icon = AppIcons.Cloud,
                    iconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                    title = stringResource(R.string.provider_detail_azure_openai),
                    checked = instance.azureMode,
                    onCheckedChange = { on ->
                        providerRepository.updateInstance(instance.copy(azureMode = on))
                        AppLogger.info(TAG, "Set azureMode=$on for ${instance.id}")
                    },
                    showDivider = false,
                )
            }
        }


        // ─── Image Generation Endpoint ──────────────────────────────
        // [T-android-image-endpoint-mode] OpenAI-compatible providers only.
        // Picks how minis-model-use routes image-output models:
        // auto-probe / forced Images API / forced Chat Completions. Mirrors
        // iOS ProviderInstanceDetailView.imageEndpointSection.
        if (instance.supportsImageEndpointSetting) {
            val mode = instance.imageEndpointMode
            SettingsSection(
                header = "Image Generation",
                footer = when (mode) {
                    com.openminis.app.data.model.ImageEndpointMode.auto ->
                        if (instance.imageEndpointResolved != null) {
                            val resolved = if (instance.imageEndpointResolved ==
                                com.openminis.app.data.model.ImageEndpointMode.imagesGenerations
                            ) "/v1/images/generations" else "/v1/chat/completions"
                            "Auto: tries /v1/images/generations first, falls back to /v1/chat/completions. Last successful endpoint: $resolved."
                        } else {
                            "Auto: tries /v1/images/generations first, falls back to /v1/chat/completions. Caches the working endpoint after the first call."
                        }
                    com.openminis.app.data.model.ImageEndpointMode.imagesGenerations ->
                        "Always use /v1/images/generations."
                    com.openminis.app.data.model.ImageEndpointMode.chatCompletions ->
                        "Always use /v1/chat/completions (multimodal output)."
                },
            ) {
                // Same control as API format / 主题 (see the note there).
                SettingsSegmented(
                    items = listOf("Auto", "Images API", "Chat"),
                    selectedIndex = when (mode) {
                        com.openminis.app.data.model.ImageEndpointMode.auto -> 0
                        com.openminis.app.data.model.ImageEndpointMode.imagesGenerations -> 1
                        com.openminis.app.data.model.ImageEndpointMode.chatCompletions -> 2
                    },
                    onSelect = { index ->
                        val target = when (index) {
                            0 -> com.openminis.app.data.model.ImageEndpointMode.auto
                            1 -> com.openminis.app.data.model.ImageEndpointMode.imagesGenerations
                            else -> com.openminis.app.data.model.ImageEndpointMode.chatCompletions
                        }
                        if (target != mode) {
                            providerRepository.updateInstance(
                                instance.copy(
                                    imageEndpointMode = target,
                                    // User-forced mode supersedes any cached probe result.
                                    imageEndpointResolved = if (target ==
                                        com.openminis.app.data.model.ImageEndpointMode.auto
                                    ) {
                                        instance.imageEndpointResolved
                                    } else {
                                        null
                                    },
                                ),
                            )
                        }
                    },
                )
            }
        }

        // ─── Status ─────────────────────────────────────────────────
        // [T-provider-detail-paper] No header and no glyph: the card holds one
        // switch row, and a check mark beside a switch states the same thing
        // twice — worse, a tick reads as "selected / completed", not "on". The
        // switch alone is the state; the glyphs on this page are here to say
        // WHAT a row is (cloud, timer, voice), never to repeat what it says.
        if (!instance.providerType.isGatewayBacked) {
            SettingsSection {
                SettingsSwitchRow(
                    title = stringResource(R.string.provider_detail_enabled),
                    checked = isEnabled,
                    onCheckedChange = {
                        isEnabled = it
                        providerRepository.updateInstance(instance.copy(isEnabled = it))
                        AppLogger.info(TAG, "Set enabled=$it for ${instance.id}")
                    },
                    showDivider = false,
                )
            }
        }

        // ─── Quota [T-provider-quota] ───────────────────────────────
        if (instance.providerType != ProviderType.localLlama) {
            if (!instance.quotaApiUrl.isNullOrBlank()) {
                CustomQuotaSection(instance = instance, apiKey = storedKey)
            } else if (instance.providerType.isGatewayBacked) {
                GatewayDirectQuotaSection(
                    instance = instance,
                    rawCredential = storedKey,
                    reloadTick = gwQuotaReloadTick,
                    onManualRefresh = { gwQuotaReloadTick += 1 },
                )
            } else {
                com.openminis.app.ui.quota.ProviderQuotaSection(instance = instance)
            }
            if (!instance.providerType.isGatewayBacked) {
                CustomQuotaEditorSection(
                    instance = instance,
                    apiKey = storedKey,
                    onSave = { config ->
                        providerRepository.updateInstance(
                            instance.copy(
                                quotaApiUrl = config.url.trim().ifEmpty { null },
                                quotaApiJsonPath = config.path.trim().ifEmpty { null },
                                quotaApiUnit = config.unit.trim().ifEmpty { null },
                            ),
                        )
                        scope.launch {
                            com.openminis.app.quota.QuotaStore.refresh(
                                instance.id,
                                forced = true,
                                reason = "custom_quota_saved",
                            )
                        }
                    },
                )
            }
        }

        // ─── Voice Service (dual visibility) ────────────────────────
        // [T-android-provider-voice] When this instance owns audio-modality
        // models, link to its shadow Voice Service detail — the only path back
        // to the "Show in Voice Services" toggle once the shadow row is hidden
        // (mirrors iOS ProviderInstanceDetailView's Voice Service link with a
        // "Hidden" badge).
        if (providerRepository.hasVoiceModels(instance.id)) {
            SettingsSection(header = null) {
                SettingsRow(
                    title = stringResource(R.string.voice_services_section),
                    icon = AppIcons.RecordVoiceOver,
                    iconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                    onClick = { onVoiceServiceClick(instance.id) },
                    showDivider = false,
                    trailing = if (providerRepository.isVoiceShadowDisabled(instance.id)) {
                        {
                            Text(
                                text = stringResource(R.string.voice_service_hidden_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        null
                    },
                )
            }
        }

        // ─── Thinking Rules [T-android-thinking-rules-phase2 §3] ─────
        ThinkingRulesSection(instance = instance, providerRepository = providerRepository)

        // ─── Models ─────────────────────────────────────────────────
        SettingsSection(
            header = stringResource(R.string.provider_detail_models_count_header, entries.size),
        ) {
            // The refresh row that used to sit here moved to the bottom primary
            // button (see refreshModels). Keeping both would have made "Refresh"
            // the first and last thing on the page.

            // One row for both lists, so a hidden row behaves exactly like a
            // visible one apart from its dimming and menu label.
            val modelRow: @Composable (com.openminis.app.data.model.ModelEntry, Boolean) -> Unit = { entry, showRowDivider ->
                // Drive both tap and long-press from a Box wrapper so we
                // don't have to expand SettingsRow's signature.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        // [T-android-hidden-model-visual-state] Dim hidden
                        // entries so the list visually distinguishes them from
                        // active models — the " • Hidden" subtitle suffix alone
                        // wasn't enough for users to tell them apart. alpha is
                        // visual-only, so the row stays tappable to re-show the
                        // model from its detail screen.
                        .then(if (entry.isHidden) Modifier.alpha(0.45f) else Modifier)
                        .combinedClickable(
                            onClick = { onModelEntryClick(entry.id) },
                            // [T-android-model-row-hide-action] Long-press now
                            // opens a menu instead of going straight to delete.
                            // Hiding was previously reachable ONLY by opening
                            // the model's detail screen, flipping the
                            // Visibility switch and pressing Save — five steps
                            // for what iOS does with one tap on an eye button
                            // in this very list (ProviderInstanceDetailView).
                            //
                            // A menu rather than a trailing icon button because
                            // the row's trailing slot is a FIXED 72dp capability
                            // -badge area, deliberately sized so the chevron
                            // lands at the same x on every row; adding a button
                            // there would reintroduce the ragged column that
                            // sizing exists to prevent.
                            //
                            // It also fills a dead gesture: long-press used to
                            // be null for built-in entries, so they had no
                            // context action at all.
                            onLongClick = { menuEntryId = entry.id },
                        ),
                ) {
                    // [T-model-capability-text-chips] Capability as WORDS.
                    //
                    // These were 14dp glyphs (eye / waveform / sparkle) whose
                    // meaning only became clear after tapping into the model —
                    // a picture that needs a legend is not a label. The two
                    // words the user actually decides on ("can it see images",
                    // "does it reason") now say so in the row, at 9.5sp, in the
                    // same chips the model picker uses, so the two lists read as
                    // one app.
                    //
                    // Max two labels: the slot is 96dp wide so the chevron keeps
                    // landing at the same x on every row, and a third chip would
                    // either wrap (ragged column) or shrink the text below
                    // legibility.
                    val capabilityLabels = modelCapabilityLabels(entry)
                    SettingsRow(
                        title = entry.model.displayName,
                        // [T-android-hidden-models-group] No " • Hidden"
                        // suffix: a hidden row now sits under the Hidden
                        // models group, which already says so.
                        //
                        // [T-model-row-context-length] The id alone left the
                        // most decision-relevant number on this screen — how
                        // much this model can hold — visible only after opening
                        // it. "400K context" next to the id costs no extra row
                        // (the subtitle already wraps to 3 lines).
                        subtitle = buildString {
                            append(entry.model.id)
                            val ctx = entry.model.contextWindowTokens
                            if (ctx > 0) {
                                append(" · ")
                                append(
                                    stringResource(
                                        R.string.provider_detail_context_length,
                                        contextWindowLabel(ctx),
                                    ),
                                )
                            }
                        },
                        // onClick = null so SettingsRow doesn't add a second
                        // clickable that would swallow the long-press. The
                        // wrapping Box owns both gestures.
                        onClick = null,
                        showChevron = true,
                        showDivider = showRowDivider,
                        // [T-android-settings-ui-md3] #8 two-line row (name + id)
                        // uses the MD3 double-line height (72dp).
                        minHeight = 72.dp,
                        // #9 The capability-icon area has a FIXED width so the
                        // trailing chevron lands at the same x on every row,
                        // regardless of how many badges (0–4) a model has —
                        // previously the chevron slid left/right per row and the
                        // column looked ragged. Icons right-align within the slot.
                        trailing = {
                            // Fixed 96dp (was 72dp for icons): the slot exists to
                            // keep the chevron on one vertical line no matter how
                            // many capabilities a model has, and text chips are
                            // wider than glyphs. Right-aligned inside it, so the
                            // chips hug the chevron exactly like the provider
                            // list's status pills do.
                            Box(
                                modifier = Modifier.width(96.dp),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                if (capabilityLabels.isNotEmpty()) {
                                    ModelCapabilityChips(capabilityLabels)
                                }
                            }
                        },
                    )

                }
            }

            visibleEntries.forEachIndexed { idx, entry ->
                key(entry.id) { modelRow(entry, idx != visibleEntries.lastIndex || hiddenEntries.isNotEmpty()) }
            }

            if (hideFeedback != null) {
                val (feedbackId, feedbackName) = hideFeedback!!
                SettingsRow(
                    title = stringResource(R.string.provider_model_hidden_feedback, feedbackName),
                    showChevron = false,
                    showDivider = hiddenEntries.isNotEmpty(),
                    trailing = {
                        MinisSmallTextButton(onClick = {
                            entries.firstOrNull { it.id == feedbackId }?.let { restored ->
                                providerRepository.updateEntry(restored.copy(isHidden = false))
                            }
                            hideFeedback = null
                        }) {
                            Text(
                                text = stringResource(R.string.provider_model_hidden_undo),
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    },
                )
            }

            // [T-android-hidden-models-group] Hidden entries stay out of the
            // main list and are managed from a dedicated bottom sheet.
            if (hiddenEntries.isNotEmpty()) {
                SettingsRow(
                    title = stringResource(R.string.provider_detail_hidden_models_row),
                    onClick = { hiddenSheetOpen = true },
                    showChevron = true,
                    showDivider = false,
                    trailing = {
                        Text(
                            text = stringResource(R.string.provider_detail_hidden_models_count, hiddenEntries.size),
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                            modifier = Modifier.padding(end = 2.dp),
                        )
                    },
                )
            }
        }

        // ── Actions ─────────────────────────────────────────────────
        // [T-provider-detail-actions] The page's two actions are ROWS in one
        // card now — not a black capsule, a blue text link and a red block
        // stacked on the background. That stack was the only place on the page
        // where a control carried a fill of its own; everything above it is a
        // row on paper, so the bottom read as a different screen glued on, and
        // the solid red slab was the loudest thing in the product.
        //
        // Refresh is still the primary action: it is the first row, the whole
        // row is the target (larger than the old 48dp pill), and it carries its
        // own progress instead of hiding it inside a button label. What the
        // fetch did becomes the card's footer, where every other section on the
        // page already puts its explanation.
        val refreshFooter = refreshOutcome?.let { o ->
            val error = o.vendorError
            when {
                error == null -> stringResource(R.string.provider_refresh_result_ok, o.total, o.added)
                o.source == com.openminis.app.data.repository.ProviderRepository.ModelRefreshSource.KEPT && o.added > 0 ->
                    stringResource(R.string.provider_refresh_result_builtin, error, o.added)
                o.source == com.openminis.app.data.repository.ProviderRepository.ModelRefreshSource.KEPT ->
                    stringResource(R.string.provider_refresh_result_kept, error)
                else -> stringResource(R.string.provider_refresh_result_fallback, error, o.total)
            }
        }
        SettingsSection {
            if (refreshOutcome != null) {
                val o = refreshOutcome!!
                val error = o.vendorError
                val success = error == null
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (success) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF5B8C6E)),
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = if (success) {
                                if (o.added > 0) stringResource(R.string.provider_sync_result_ok, o.added)
                                else stringResource(R.string.provider_sync_result_up_to_date)
                            } else {
                                stringResource(R.string.provider_sync_failed, error.orEmpty())
                            },
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (!success && refreshFooter != null) {
                            Text(
                                text = refreshFooter,
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                            )
                        }
                    }
                    if (!success) {
                        MinisSmallTextButton(onClick = { refreshModels() }) {
                            Text(
                                text = stringResource(R.string.provider_sync_retry),
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
                SettingsHairline(startInset = 12.dp)
            }
            if (isRefreshing) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.provider_sync_in_progress_title),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.66f)
                                .height(2.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                    Text(
                        text = stringResource(R.string.provider_sync_in_progress_hint),
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    )
                }
                SettingsHairline(startInset = 12.dp)
            } else {
                SettingsRow(
                    title = stringResource(R.string.provider_detail_sync_models),
                    onClick = { refreshModels() },
                    showChevron = false,
                    showDivider = true,
                    trailing = {
                        Text(
                            text = stringResource(R.string.provider_action_sync),
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    },
                )
            }
            SettingsRow(
                title = stringResource(R.string.provider_detail_add_custom_model),
                onClick = if (isRefreshing) null else onAddCustomModel,
                showChevron = false,
                showDivider = false,
                titleColor = if (isRefreshing) {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                trailing = {
                    Text(
                        text = stringResource(R.string.provider_action_add),
                        color = if (isRefreshing) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                },
            )
        }

        if (instance.providerType.isGatewayBacked) {
            var showAdvancedGatewaySettings by remember { mutableStateOf(false) }
            SettingsSection {
                SettingsCardBlock {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .clickable { showAdvancedGatewaySettings = !showAdvancedGatewaySettings }
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "高级设置（名称、图标与自定义额度）",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Icon(
                            imageVector = AppIcons.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier
                                .size(18.dp)
                                .rotate(if (showAdvancedGatewaySettings) 180f else 0f),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (showAdvancedGatewaySettings) {
                        SettingsHairline()
                        var labelFocused by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .background(
                                    if (labelFocused) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.026f)
                                    } else {
                                        Color.Transparent
                                    },
                                )
                                .padding(start = 4.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.provider_detail_label),
                                fontSize = 14.5.sp,
                                fontWeight = if (labelFocused) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (labelFocused) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                },
                                modifier = Modifier.width(88.dp),
                                maxLines = 1,
                            )
                            BasicTextField(
                                value = label,
                                onValueChange = { label = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .onFocusChanged { labelFocused = it.isFocused }
                                    .bringIntoViewOnFocus(),
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontSize = 14.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.End,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                decorationBox = { innerTextField ->
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.CenterEnd,
                                    ) { innerTextField() }
                                },
                            )
                            if (labelChanged) {
                                Spacer(modifier = Modifier.width(10.dp))
                                MinisSmallButton(onClick = {
                                    providerRepository.updateInstance(instance.copy(label = label))
                                    AppLogger.info(TAG, "Updated label for ${instance.id}: '$label'")
                                }) {
                                    Text(stringResource(R.string.common_save))
                                }
                            }
                        }
                        SettingsHairline()
                        ProviderIconSetting(
                            providerType = instance.providerType,
                            token = instance.customIcon,
                            onTokenChange = { token ->
                                providerRepository.updateInstance(instance.copy(customIcon = token))
                            },
                            labelHint = instance.label,
                            wrapInCard = false,
                        )
                    }
                }
            }
            if (showAdvancedGatewaySettings) {
                CustomQuotaEditorSection(
                    instance = instance,
                    apiKey = storedKey,
                    onSave = { config ->
                        providerRepository.updateInstance(
                            instance.copy(
                                quotaApiUrl = config.url.trim().ifEmpty { null },
                                quotaApiJsonPath = config.path.trim().ifEmpty { null },
                                quotaApiUnit = config.unit.trim().ifEmpty { null },
                            ),
                        )
                        scope.launch {
                            com.openminis.app.quota.QuotaStore.refresh(
                                instance.id,
                                forced = true,
                                reason = "custom_quota_saved",
                            )
                        }
                    },
                )
            }
        }

        // Destructive action: a centred red LABEL on its own card, the way a
        // settings list states "delete" — not a filled red block. On paper the
        // weight of a row is its ink, and the confirmation dialog is where the
        // danger is actually said out loud.
        SettingsSection {
            SettingsCardBlock {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showDeleteDialog = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.provider_detail_delete_provider),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }

    // [T-codex-dynamic-discovery GH#319] An expired / revoked Codex credential
    // must be named as such. Without this the refresh would quietly fall back
    // to the built-in list and look like it worked.
    if (refreshAuthError) {
        MinisAlertDialog(
            onDismissRequest = { refreshAuthError = false },
            title = stringResource(R.string.provider_refresh_auth_failed_title),
            text = stringResource(R.string.provider_refresh_auth_failed_body),
            // Both buttons dismiss: this is an acknowledgement, not a choice.
            // MinisAlertDialog always renders two, and rather than invent a
            // second action that would only pretend to do something, the real
            // next step ("sign in again") is stated in the body — the sign-in
            // control is the Credential row on this same screen.
            confirmText = stringResource(R.string.ok),
            dismissText = stringResource(R.string.common_close),
            onConfirm = { refreshAuthError = false },
        )
    }

    if (showDeleteDialog) {
        MinisAlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = stringResource(R.string.provider_detail_delete_provider),
            text = stringResource(R.string.provider_detail_delete_provider_confirm, instance.label),
            confirmText = stringResource(R.string.common_delete),
            isDestructive = true,
            onConfirm = {
                deleted = true
                showDeleteDialog = false
                onBack()
                providerRepository.removeInstance(instanceId)
                AppLogger.info(TAG, "Deleted provider instance ${instance.id} (${instance.label})")
            },
        )
    }

    // T143: per-entry delete confirmation. removeEntry also strips the entry
    // from any modelGroups it belongs to (see ProviderRepository L304-306),
    // so the StateFlow update propagates the row removal everywhere.
    entryToDelete?.let { e ->
        ProviderFlatConfirmDialog(
            onDismissRequest = { entryToDelete = null },
            title = stringResource(R.string.provider_delete_model_title_named, e.model.displayName),
            text = if (e.isCustom) {
                stringResource(R.string.provider_detail_delete_model_confirm, e.model.displayName)
            } else {
                stringResource(R.string.provider_delete_api_model_body)
            },
            confirmText = stringResource(R.string.provider_detail_delete_model),
            isDestructive = true,
            onConfirm = {
                providerRepository.removeEntry(e.id)
                AppLogger.info(TAG, "Deleted model entry ${e.id} (${e.model.displayName})")
                entryToDelete = null
            },
        )
    }

    // Model long-press action sheet.
    val actionEntry = menuEntryId?.let { id -> entries.firstOrNull { it.id == id } }
    if (actionEntry != null) {
        MinisModalBottomSheet(onDismissRequest = { menuEntryId = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 4.dp, bottom = 28.dp),
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = actionEntry.model.displayName,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val meta = buildString {
                        append(actionEntry.model.id)
                        val ctx = actionEntry.model.contextWindowTokens
                        if (ctx > 0) {
                            append(" · ")
                            append(
                                stringResource(
                                    R.string.provider_detail_context_length,
                                    contextWindowLabel(ctx),
                                ),
                            )
                        }
                        val caps = modelCapabilityLabels(actionEntry)
                        if (caps.isNotEmpty()) {
                            append(" · ")
                            append(caps.joinToString(" · "))
                        }
                    }
                    Text(
                        text = meta,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    )
                }
                SettingsRow(
                    title = stringResource(
                        if (actionEntry.isHidden) R.string.provider_detail_show_model
                        else R.string.provider_detail_hide_model,
                    ),
                    subtitle = stringResource(
                        if (actionEntry.isHidden) R.string.provider_model_show_subtitle
                        else R.string.provider_model_hide_subtitle,
                    ),
                    icon = if (actionEntry.isHidden) AppIcons.Visibility else AppIcons.VisibilityOff,
                    onClick = {
                        val willHide = !actionEntry.isHidden
                        providerRepository.updateEntry(actionEntry.copy(isHidden = willHide))
                        if (willHide) {
                            hideFeedback = actionEntry.id to actionEntry.model.displayName
                        }
                        AppLogger.info(
                            TAG,
                            "Model entry ${actionEntry.id} (${actionEntry.model.displayName}) " +
                                "isHidden ${actionEntry.isHidden} -> $willHide",
                        )
                        menuEntryId = null
                    },
                    showChevron = true,
                    showDivider = true,
                )
                SettingsRow(
                    title = stringResource(R.string.provider_detail_delete_model),
                    subtitle = stringResource(R.string.provider_model_delete_subtitle),
                    icon = AppIcons.Delete,
                    iconColor = MaterialTheme.colorScheme.error,
                    titleColor = MaterialTheme.colorScheme.error,
                    onClick = {
                        menuEntryId = null
                        entryToDelete = actionEntry
                    },
                    showChevron = true,
                    showDivider = false,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MinisSmallTextButton(onClick = { menuEntryId = null }) {
                        Text(
                            text = stringResource(R.string.cancel),
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }

    // Hidden models management sheet.
    if (hiddenSheetOpen && hiddenEntries.isNotEmpty()) {
        MinisModalBottomSheet(onDismissRequest = { hiddenSheetOpen = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 4.dp, bottom = 28.dp),
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.provider_hidden_models_sheet_title),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.provider_hidden_models_sheet_subtitle),
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    )
                }
                hiddenEntries.forEachIndexed { idx, hidden ->
                    SettingsRow(
                        title = hidden.model.displayName,
                        subtitle = buildString {
                            append(hidden.model.id)
                            val ctx = hidden.model.contextWindowTokens
                            if (ctx > 0) {
                                append(" · ")
                                append(
                                    stringResource(
                                        R.string.provider_detail_context_length,
                                        contextWindowLabel(ctx),
                                    ),
                                )
                            }
                        },
                        showChevron = false,
                        showDivider = idx != hiddenEntries.lastIndex,
                        trailing = {
                            MinisSmallTextButton(onClick = {
                                providerRepository.updateEntry(hidden.copy(isHidden = false))
                                if (hiddenEntries.size == 1) hiddenSheetOpen = false
                            }) {
                                Text(
                                    text = stringResource(R.string.provider_hidden_models_show),
                                    color = MaterialTheme.colorScheme.primary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        },
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MinisSmallTextButton(onClick = { hiddenSheetOpen = false }) {
                        Text(
                            text = stringResource(R.string.provider_hidden_models_done),
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }

    // Export provider sheet.
    if (showExportSheet) {
        val exportSubtitle = stringResource(
            R.string.provider_export_sheet_subtitle,
            instance.label,
            entries.size,
        )
        val copiedMessage = stringResource(R.string.provider_export_copied)
        MinisModalBottomSheet(onDismissRequest = { showExportSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 4.dp, bottom = 28.dp),
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.provider_export_sheet_title),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = exportSubtitle,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.provider_export_info),
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    )
                }
                SettingsRow(
                    title = stringResource(R.string.provider_export_json_title),
                    subtitle = stringResource(R.string.provider_export_json_subtitle),
                    icon = AppIcons.Download,
                    onClick = {
                        showExportSheet = false
                        AppLogger.info(TAG, "Export instance ${instance.id} (${instance.label})")
                        exportProviderInstance(exportContext, providerRepository, instance)
                    },
                    showChevron = true,
                    showDivider = true,
                )
                SettingsRow(
                    title = stringResource(R.string.provider_export_copy_title),
                    subtitle = stringResource(R.string.provider_export_copy_subtitle),
                    icon = AppIcons.ContentCopy,
                    onClick = {
                        val ok = copyProviderConfigToClipboard(exportContext, providerRepository, instance.id)
                        if (ok) {
                            android.widget.Toast.makeText(
                                exportContext,
                                copiedMessage,
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                        }
                        showExportSheet = false
                    },
                    showChevron = true,
                    showDivider = false,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MinisSmallTextButton(onClick = { showExportSheet = false }) {
                        Text(
                            text = stringResource(R.string.cancel),
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderFlatConfirmDialog(
    onDismissRequest: () -> Unit,
    title: String,
    text: String,
    confirmText: String,
    onConfirm: () -> Unit,
    isDestructive: Boolean = false,
    dismissText: String = stringResource(R.string.cancel),
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = true),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shadowElevation = 0.dp,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = title,
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 22.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = text,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    modifier = Modifier.padding(horizontal = 22.dp),
                )
                Spacer(Modifier.height(18.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp)
                        .height(0.5.dp)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.075f)),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onDismissRequest),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = dismissText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onConfirm),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = confirmText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isDestructive) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

// ─── Credential blocks ─────────────────────────────────────────────────────────

/**
 * [T-android-copilot-not-connected] Stands in for a credential that exists but
 * has no displayable form — Copilot's GitHub token, which the user never types
 * and which should not be rendered even masked. Only its non-emptiness is read.
 */
private const val OAUTH_CONNECTED_PLACEHOLDER = "oauth"

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OAuthCredentialBlock(
    instance: com.openminis.app.data.model.ProviderInstance,
    storedKey: String,
    providerRepository: ProviderRepository,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()

    // [T-android-openai-oauth-signout-signin-stuck] Drive the Sign In / Sign Out
    // toggle off LOCAL Compose state instead of the `storedKey` parameter, which
    // is read once per parent composition (a plain val) and never updates after
    // a sign-out/sign-in. Without this the screen kept showing "Sign Out" after a
    // logout (UI never refreshed) AND the Sign In branch was never reached
    // because its gate was the same stale `storedKey.isNotEmpty()` — so a failed
    // sign-out left Sign In dead too. `displayedKey` mirrors the live credential
    // so the masked token / connected dot refresh together. Mirrors iOS
    // ProviderInstanceDetailView's `oauthRefreshTrigger.toggle()`.
    var displayedKey by remember(instance.id) { mutableStateOf(storedKey) }
    var isAuthenticating by remember(instance.id) { mutableStateOf(false) }
    // [T-android-oauth-foreground-exchange] Sign-in progress and failure, made
    // visible. Before, a pending sign-in looked identical to signed-out, and a
    // failure was only written to the log — after authorizing Anthropic in the
    // browser the user came back to an unchanged screen and no explanation.
    var authError by remember(instance.id) { mutableStateOf<String?>(null) }
    val oauthPhase by com.openminis.app.auth.OAuthForegroundGate.phase.collectAsState()
    // [T-kimi-oauth] Device-code dialog state for Kimi re-auth (see
    // AddProviderScreen.OAuthConfigSection for the rationale).
    var kimiDeviceAuth by remember(instance.id) {
        mutableStateOf<com.openminis.app.auth.KimiDeviceFlow.DeviceAuthorization?>(null)
    }
    var kimiLoginJob by remember(instance.id) { mutableStateOf<kotlinx.coroutines.Job?>(null) }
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

    // [T-oauth-keep-credentials] Refresh rejected: the credential is kept (never
    // auto-deleted) but unusable until the user signs in again.
    var needsReauth by remember(instance.id) {
        mutableStateOf(com.openminis.app.auth.OAuthManager.needsReauth(context, instance.id))
    }

    // Shared by the Sign In button and, for a rejected refresh, Sign In Again.
    fun startSignIn() {
        if (isAuthenticating) return
        isAuthenticating = true
        authError = null
        com.openminis.app.auth.OAuthForegroundGate.begin()
        kimiLoginJob = scope.launch {
            try {
                val token = when (instance.providerType) {
                    ProviderType.kimiCode ->
                        com.openminis.app.auth.KimiOAuthManager.login(
                            context, instance.id, providerRepository,
                            onDeviceCode = { auth -> kimiDeviceAuth = auth },
                        ).also { kimiDeviceAuth = null }
                    ProviderType.anthropic ->
                        com.openminis.app.auth.ClaudeOAuthManager.login(
                            context, instance.id, providerRepository,
                        )
                    ProviderType.openAI ->
                        com.openminis.app.auth.OpenAIOAuthManager.login(
                            context, instance.id, providerRepository,
                        )
                    ProviderType.openRouter ->
                        com.openminis.app.auth.OpenRouterOAuthManager.login(
                            context, instance.id, providerRepository,
                        )
                    ProviderType.xAI ->
                        com.openminis.app.auth.XAIOAuthManager.login(
                            context, instance.id, providerRepository,
                        )
                    else -> null
                }
                // login() persists the token via providerRepository.saveApiKey;
                // reflect it locally so the UI flips to the connected state
                // without needing the parent to recompose.
                if (token != null) {
                    displayedKey = providerRepository.loadApiKey(instance.id) ?: token
                    needsReauth = false
                    AppLogger.info(TAG, "OAuth signed in for ${instance.id}")
                    // [T-provider-refresh-outlives-screen] (GH#265) A fresh
                    // sign-in (including Sign In Again after a rejected refresh)
                    // is when the account's real catalog becomes reachable —
                    // reconcile it now instead of waiting for a manual Refresh.
                    // Forced, so a cached discovery result cannot stand in for
                    // the new account's list. Repository scope: the user may
                    // leave this screen straight after signing in.
                    providerRepository.triggerAsyncModelReconcile(instance.id, forceRefresh = true)
                }
            } catch (e: Exception) {
                // A cancelled sign-in (user backed out, screen left) is not
                // an error to show.
                if (e is kotlinx.coroutines.CancellationException) throw e
                AppLogger.warning(TAG, "OAuth sign-in failed for ${instance.id}: ${e.message}")
                authError = if (e is com.openminis.app.auth.OAuthNetworkUnreachableException) {
                    context.getString(R.string.add_provider_oauth_network_unreachable)
                } else {
                    context.getString(
                        R.string.oauth_sign_in_failed,
                        e.message ?: e.javaClass.simpleName,
                    )
                }
            } finally {
                isAuthenticating = false
                kimiDeviceAuth = null
                com.openminis.app.auth.OAuthForegroundGate.end()
            }
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "OAuth",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
        )
        Spacer(modifier = Modifier.width(8.dp))
        if (displayedKey.isNotEmpty()) {
            Text(
                maskedKey(displayedKey),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .size(8.dp)
                    .background(
                        if (needsReauth) MaterialTheme.colorScheme.error else Color(0xFF34C759),
                        CircleShape,
                    ),
            )
        } else {
            Spacer(modifier = Modifier.weight(1f))
            Text(
                if (isAuthenticating) stringResource(R.string.oauth_status_signing_in) else "Not connected",
                color = if (isAuthenticating) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
    Spacer(modifier = Modifier.height(8.dp))
    // Sign Out, shared by the expired row below and the signed-in row.
    val signOutButton: @Composable () -> Unit = {
        MinisSmallButton(
            onClick = {
                // [T-android-openai-oauth-signout-signin-stuck] A real sign-out
                // must clear BOTH credential stores: (1) the persisted OAuth
                // token blob (access + refresh_token + expire_at, plus any manual
                // bearer / account_id) via OAuthManager.logout(), and (2) the
                // apiKey mirror that ProviderFactory.loadApiKey() reads. Before
                // this fix only deleteApiKey() ran, so the refresh_token survived
                // and validAccessToken() silently re-minted an access token —
                // the user stayed effectively logged in. Then flip local state so
                // the UI swaps to the Sign In button immediately.
                com.openminis.app.auth.OAuthManager.forInstance(context, instance)?.logout()
                providerRepository.deleteApiKey(instance.id)
                displayedKey = ""
                needsReauth = false
                AppLogger.info(TAG, "OAuth signed out for ${instance.id} (tokens + apiKey cleared)")
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.error,
            ),
        ) {
            Text(stringResource(R.string.provider_detail_sign_out))
        }
    }
    if (displayedKey.isNotEmpty() && needsReauth) {
        Text(
            stringResource(R.string.provider_oauth_sign_in_expired_detail),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(modifier = Modifier.height(8.dp))
        // [T-oauth-reauth-buttons-one-row] Sign In Again and Sign Out side by
        // side, as iOS ProviderInstanceDetailView lays them out (one HStack).
        // They used to stack on two lines. FlowRow so a narrow screen or a long
        // translation wraps the second button instead of squeezing it.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MinisSmallButton(
                enabled = !isAuthenticating,
                onClick = { startSignIn() },
            ) {
                Text(stringResource(R.string.provider_oauth_sign_in_again))
            }
            signOutButton()
        }
        OAuthProgressLine(isAuthenticating = isAuthenticating, phase = oauthPhase, error = authError)
    } else if (displayedKey.isNotEmpty()) {
        signOutButton()
    } else {
        MinisSmallButton(
            // Disabled while a sign-in runs, rather than silently ignoring taps.
            enabled = !isAuthenticating,
            onClick = { startSignIn() },
        ) {
            Text(stringResource(R.string.provider_detail_sign_in))
        }
        OAuthProgressLine(isAuthenticating = isAuthenticating, phase = oauthPhase, error = authError)
    }
}

/**
 * [T-android-oauth-foreground-exchange] What a sign-in is doing right now, or
 * why it failed. The waiting line is the point: without it, coming back from
 * the browser looked exactly like never having started.
 */
@Composable
private fun OAuthProgressLine(
    isAuthenticating: Boolean,
    phase: com.openminis.app.auth.OAuthForegroundGate.Phase?,
    error: String?,
) {
    if (isAuthenticating) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 8.dp),
        ) {
            androidx.compose.material3.CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                stringResource(
                    if (phase == com.openminis.app.auth.OAuthForegroundGate.Phase.COMPLETING) {
                        R.string.oauth_completing_sign_in
                    } else {
                        R.string.oauth_waiting_for_authorization
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else if (error != null) {
        Text(
            error,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun ApiKeyCredentialBlock(
    storedKey: String,
    keyVisible: Boolean,
    onToggleVisibility: () -> Unit,
    isEditing: Boolean,
    editValue: String,
    onEditValueChange: (String) -> Unit,
    onBeginEdit: () -> Unit,
    onCancelEdit: () -> Unit,
    onSave: () -> Unit,
) {
    if (isEditing) {
        SectionTextField(
            rowLabel = stringResource(R.string.provider_list_api_key),
            value = editValue,
            onValueChange = onEditValueChange,
            singleLine = true,
            visualTransformation = if (keyVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                IconButton(onClick = onToggleVisibility) {
                    Icon(
                        if (keyVisible) AppIcons.VisibilityOff else AppIcons.Visibility,
                        contentDescription = if (keyVisible) "Hide" else "Show",
                    )
                }
            },
            fieldModifier = Modifier.bringIntoViewOnFocus(),
        )
        Row(modifier = Modifier.padding(top = 8.dp)) {
            // [T-android-settings-ui-md3] #4 + #12 Cancel is the SECONDARY action:
            // a neutral outlined pill (onSurfaceVariant content/border), forming
            // the standard MD3 outlined-vs-filled pair with the filled Save below.
            // Previously a primary-teal text button — indistinguishable from Save.
            MinisSmallOutlinedButton(
                onClick = onCancelEdit,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Text(stringResource(R.string.common_cancel))
            }
            Spacer(modifier = Modifier.width(8.dp))
            MinisSmallButton(onClick = onSave, enabled = editValue.isNotBlank()) {
                Text(stringResource(R.string.provider_detail_save_key))
            }
        }
    } else {
        // [T-provider-detail-paper] 52dp and no extra horizontal inset: the row
        // is a row, matching the switches and field rows around it. It used to
        // be a bare Row whose height came from the 48dp IconButton inside it.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (keyVisible) storedKey else maskedKey(storedKey),
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onToggleVisibility) {
                Icon(
                    if (keyVisible) AppIcons.VisibilityOff else AppIcons.Visibility,
                    contentDescription = if (keyVisible) "Hide" else "Show",
                )
            }
            MinisSmallTextButton(onClick = onBeginEdit) {
                Text(stringResource(R.string.common_edit))
            }
        }
    }
}

private fun maskedKey(key: String): String {
    if (key.length <= 10) return key.replace(Regex("."), "•")
    return key.take(6) + "..." + key.takeLast(4)
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ApiKeyPoolManageSheet(
    instanceId: String,
    providerLabel: String,
    providerRepository: ProviderRepository,
    onPrimaryKeyChanged: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val poolRev by com.openminis.app.provider.ApiKeyPoolStore.revision.collectAsState()
    var entries by remember(instanceId, poolRev) {
        mutableStateOf(providerRepository.loadApiKeyPool(instanceId))
    }
    var batchInput by remember { mutableStateOf("") }
    var revealAll by remember { mutableStateOf(false) }
    var testingKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isTestingAll by remember { mutableStateOf(false) }
    var testAllProgress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var probeFeedback by remember { mutableStateOf<String?>(null) }

    fun persist(next: List<com.openminis.app.provider.ApiKeyPoolEntry>) {
        entries = next
        providerRepository.saveApiKeyPool(instanceId, next)
        val nextPrimary = next.firstOrNull { it.enabled }?.key ?: next.firstOrNull()?.key.orEmpty()
        onPrimaryKeyChanged(nextPrimary)
    }

    fun testSingleKey(key: String) {
        if (key in testingKeys) return
        testingKeys = testingKeys + key
        probeFeedback = null
        scope.launch {
            val res = providerRepository.testPoolApiKey(instanceId, key)
            testingKeys = testingKeys - key
            entries = providerRepository.loadApiKeyPool(instanceId)
            probeFeedback = when (res) {
                is ProviderRepository.ApiKeyProbeResult.Valid ->
                    "密钥 ${maskedKey(key)} 可用（延迟 ${res.latencyMs}ms）"
                is ProviderRepository.ApiKeyProbeResult.Invalid ->
                    "密钥 ${maskedKey(key)} 不可用：${res.message}"
            }
        }
    }

    fun testAllEnabledKeys() {
        if (isTestingAll) return
        val targets = entries.filter { it.enabled }.map { it.key }
        if (targets.isEmpty()) return
        isTestingAll = true
        testAllProgress = 0 to targets.size
        probeFeedback = null
        scope.launch {
            var okCount = 0
            targets.forEachIndexed { idx, key ->
                testingKeys = testingKeys + key
                val res = providerRepository.testPoolApiKey(instanceId, key)
                testingKeys = testingKeys - key
                if (res is ProviderRepository.ApiKeyProbeResult.Valid) okCount++
                testAllProgress = (idx + 1) to targets.size
            }
            entries = providerRepository.loadApiKeyPool(instanceId)
            isTestingAll = false
            testAllProgress = null
            probeFeedback = "批量测活完成：$okCount / ${targets.size} 把密钥可用"
        }
    }

    val nowMs = System.currentTimeMillis()
    val coolingCount = entries.count { it.enabled && it.isInCooldown(nowMs) }
    val parsedNewKeys = remember(batchInput, entries) {
        val existing = entries.map { it.key }.toHashSet()
        batchInput
            .split(Regex("[\\r\\n,;\\s]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .filter { it !in existing }
    }

    MinisModalBottomSheet(onDismissRequest = onDismiss) {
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
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$providerLabel · 密钥池",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "遇 401/403/429 或额度耗尽时自动无感切换下一把可用密钥",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (entries.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(enabled = !isTestingAll) { testAllEnabledKeys() },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                if (isTestingAll) {
                                    androidx.compose.material3.CircularProgressIndicator(
                                        modifier = Modifier.size(11.dp),
                                        strokeWidth = 1.6.dp,
                                    )
                                }
                                Text(
                                    text = testAllProgress?.let { (d, t) -> "测活 $d/$t" } ?: "一键测活",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { revealAll = !revealAll },
                        ) {
                            Text(
                                text = if (revealAll) "隐藏" else "明文",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }

            probeFeedback?.let { msg ->
                val isErr = msg.contains("不可用")
                SettingsSection(topGap = 8.dp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (isErr) MaterialTheme.colorScheme.error else Color(0xFF2E8B57)),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = msg,
                            fontSize = 12.sp,
                            color = if (isErr) MaterialTheme.colorScheme.error else Color(0xFF2E8B57),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (coolingCount > 0) {
                SettingsSection(topGap = 8.dp) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = "当前有 $coolingCount 把密钥处于故障冷却期",
                            fontSize = 12.5.sp,
                            color = Color(0xFFD97706),
                            modifier = Modifier.weight(1f),
                        )
                        MinisSmallTextButton(
                            onClick = {
                                providerRepository.resetApiKeyPoolCooldowns(instanceId)
                                entries = providerRepository.loadApiKeyPool(instanceId)
                            },
                        ) {
                            Text("立即恢复全部")
                        }
                    }
                }
            }

            if (entries.isNotEmpty()) {
                SettingsSection(
                    header = "已配置密钥（${entries.size}）",
                    topGap = 10.dp,
                ) {
                    entries.forEachIndexed { index, item ->
                        if (index > 0) SettingsHairline(startInset = 14.dp)
                        val isProbing = item.key in testingKeys
                        val inCooldown = item.isInCooldown(nowMs)
                        val statusColor = when {
                            isProbing -> Color(0xFF2563EB)
                            !item.enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            inCooldown -> Color(0xFFD97706)
                            else -> Color(0xFF2E8B57)
                        }
                        val statusChipText = when {
                            isProbing -> "测活中"
                            !item.enabled -> "已停用"
                            inCooldown -> "冷却 ${((item.cooldownUntilMs - nowMs) / 1000L).coerceAtLeast(1L)}s"
                            item.lastLatencyMs != null -> "可用 · ${item.lastLatencyMs}ms"
                            else -> "可用"
                        }
                        val roleBadge = if (index == 0) "主密钥" else "备用 #$index"

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(statusColor.copy(alpha = 0.14f)),
                            ) {
                                if (isProbing) {
                                    androidx.compose.material3.CircularProgressIndicator(
                                        modifier = Modifier.size(10.dp),
                                        strokeWidth = 1.5.dp,
                                        color = statusColor,
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(statusColor),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = if (revealAll) item.key else maskedKey(item.key),
                                        fontSize = 13.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = if (item.enabled) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ) {
                                        Text(
                                            text = roleBadge,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = statusColor.copy(alpha = 0.12f),
                                    ) {
                                        Text(
                                            text = statusChipText,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = statusColor,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.5.dp),
                                        )
                                    }
                                }
                                if (inCooldown && !item.lastError.isNullOrBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = item.lastError,
                                        fontSize = 11.sp,
                                        color = statusColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(enabled = !isProbing) { testSingleKey(item.key) },
                            ) {
                                Text(
                                    text = "测试",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                            SettingsSwitch(
                                checked = item.enabled,
                                onCheckedChange = { checked ->
                                    persist(
                                        entries.map {
                                            if (it.key == item.key) it.copy(enabled = checked) else it
                                        },
                                    )
                                },
                            )
                            IconButton(
                                onClick = {
                                    persist(entries.filterNot { it.key == item.key })
                                },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(
                                    imageVector = AppIcons.Close,
                                    contentDescription = "移除密钥",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp),
            ) {
                Text(
                    text = "批量添加或导入备用密钥",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MinisSmallTextButton(
                    onClick = {
                        val pasted = clipboard.getText()?.text.orEmpty().trim()
                        if (pasted.isNotEmpty()) {
                            batchInput = if (batchInput.isBlank()) pasted else "$batchInput\n$pasted"
                        }
                    },
                ) {
                    Text("粘贴剪贴板")
                }
            }
            SettingsSection(topGap = 0.dp) {
                SettingsTextArea(
                    label = if (parsedNewKeys.isEmpty()) {
                        "支持每行一把或逗号分隔，重复密钥自动忽略"
                    } else {
                        "已识别 ${parsedNewKeys.size} 把有效新密钥"
                    },
                    value = batchInput,
                    onValueChange = { batchInput = it },
                    placeholder = "sk-...\nsk-...",
                    minLines = 3,
                )
            }

            Spacer(Modifier.height(14.dp))
            ExtensionInkButton(
                text = if (parsedNewKeys.isEmpty()) "加入密钥池并保存" else "加入 ${parsedNewKeys.size} 把密钥并保存",
                enabled = parsedNewKeys.isNotEmpty(),
                modifier = Modifier.padding(horizontal = 16.dp),
                onClick = {
                    if (parsedNewKeys.isNotEmpty()) {
                        val appended = parsedNewKeys.map { com.openminis.app.provider.ApiKeyPoolEntry(key = it) }
                        persist(entries + appended)
                        batchInput = ""
                    }
                },
            )
        }
    }
}

/**
 * Export the provider instance as JSON and hand it to the system share sheet
 * via FileProvider. Mirrors iOS `ProviderShareSheet` — writes a <label>.json
 * file to app-scoped cache and emits ACTION_SEND with a content:// URI.
 */
private fun exportProviderInstance(
    context: android.content.Context,
    providerRepository: ProviderRepository,
    instance: com.openminis.app.data.model.ProviderInstance,
) {
    val json = providerRepository.exportInstanceJSON(instance.id) ?: return
    val safeLabel = instance.label.ifBlank { "provider" }
        .replace(Regex("[^A-Za-z0-9._-]"), "_")
    val dir = java.io.File(context.cacheDir, "shared").apply { mkdirs() }
    val file = java.io.File(dir, "$safeLabel.json")
    runCatching { file.writeText(json) }.onFailure { return }

    val uri = try {
        androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
    } catch (_: Throwable) {
        return
    }

    val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = "application/json"
        putExtra(android.content.Intent.EXTRA_STREAM, uri)
        putExtra(android.content.Intent.EXTRA_SUBJECT, "$safeLabel.json")
        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = android.content.Intent.createChooser(sendIntent, "Export provider").apply {
        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(chooser)
}

private fun copyProviderConfigToClipboard(
    context: android.content.Context,
    providerRepository: ProviderRepository,
    instanceId: String,
): Boolean {
    val json = providerRepository.exportInstanceJSON(instanceId) ?: return false
    val manager = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        ?: return false
    manager.setPrimaryClip(android.content.ClipData.newPlainText("Minis provider config", json))
    return true
}

/**
 * Manual Bearer Token section for OAuth providers. Mirrors iOS
 * `manualOAuthTokenSection` — when set, the static token bypasses the OAuth
 * refresh flow entirely and is sent verbatim as `Authorization: Bearer …`.
 */
@Composable
private fun ManualBearerTokenSection(
    instance: com.openminis.app.data.model.ProviderInstance,
    context: android.content.Context,
) {
    val manager = remember(instance.id) {
        com.openminis.app.auth.OAuthManager.forInstance(context, instance)
    }
    var reloadTick by remember(instance.id) { mutableStateOf(0) }
    val stored = remember(instance.id, reloadTick) { manager?.loadManualBearerToken() }
    val hasToken = !stored.isNullOrEmpty()

    var isEditing by remember(instance.id) { mutableStateOf(false) }
    var draft by remember(instance.id) { mutableStateOf("") }

    if (isEditing) {
        SectionTextField(
            value = draft,
            onValueChange = { draft = it },
            singleLine = false,
            placeholder = stringResource(R.string.provider_detail_paste_bearer_token),
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            fieldModifier = Modifier.bringIntoViewOnFocus(),
        )
        Row(modifier = Modifier.padding(top = 8.dp)) {
            // [T-android-settings-ui-md3] #4 + #12 neutral outlined Cancel (see
            // the API-key edit pair above) paired with the filled Save.
            MinisSmallOutlinedButton(
                onClick = {
                    isEditing = false
                    draft = ""
                },
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Text(stringResource(R.string.common_cancel))
            }
            Spacer(modifier = Modifier.width(8.dp))
            MinisSmallButton(
                onClick = {
                    val cleaned = draft.replace(Regex("\\s+"), "")
                    if (cleaned.isNotEmpty() && manager != null) {
                        manager.saveManualBearerToken(cleaned)
                        AppLogger.info(TAG, "Manual bearer token set for ${instance.id}")
                        draft = ""
                        isEditing = false
                        reloadTick++
                    }
                },
                enabled = draft.isNotBlank(),
            ) {
                Text(stringResource(R.string.provider_detail_save_token))
            }
        }
        return
    }

    if (hasToken) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Configured",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .size(8.dp)
                    .background(Color(0xFF34C759), CircleShape),
            )
        }
        Row(modifier = Modifier.padding(top = 8.dp)) {
            MinisSmallOutlinedButton(onClick = {
                draft = ""
                isEditing = true
            }) {
                Text(stringResource(R.string.common_change))
            }
            Spacer(modifier = Modifier.width(8.dp))
            MinisSmallOutlinedButton(
                onClick = {
                    manager?.deleteManualBearerToken()
                    AppLogger.info(TAG, "Manual bearer token removed for ${instance.id}")
                    reloadTick++
                },
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Text(stringResource(R.string.common_remove))
            }
        }
    } else {
        MinisSmallOutlinedButton(onClick = {
            draft = ""
            isEditing = true
        }) {
            Text(stringResource(R.string.provider_detail_set_manual_bearer_token))
        }
    }
}

/** Input modalities that get a (muted) capability badge in the model list. */
private val modalityIconKeys = setOf("image", "pdf", "audio", "video")

/** Output modalities that get a (tinted, generate-style) badge in the model list. */
private val modalityOutputIconKeys = setOf("image", "audio", "video")

/** [T-sse-idle-timeout] Presets plus a custom value in seconds (30–3600). */
@Composable
private fun ResponseIdleTimeoutSection(instanceId: String) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val setting = com.openminis.app.provider.ResponseIdleTimeoutSetting
    var seconds by remember(instanceId) { mutableStateOf(setting.seconds(context, instanceId)) }
    var menuOpen by remember { mutableStateOf(false) }
    var customOpen by remember { mutableStateOf(false) }
    fun label(s: Int): String = when (s) {
        120 -> context.getString(R.string.response_idle_timeout_2min_default)
        300 -> context.getString(R.string.response_idle_timeout_5min)
        600 -> context.getString(R.string.response_idle_timeout_10min)
        1800 -> context.getString(R.string.response_idle_timeout_30min)
        3600 -> context.getString(R.string.response_idle_timeout_60min)
        else -> context.getString(R.string.response_idle_timeout_seconds, s)
    }
    fun apply(s: Int) {
        setting.set(context, instanceId, s)
        seconds = setting.seconds(context, instanceId)
        AppLogger.info(TAG, "Set responseIdleTimeout=${seconds}s for $instanceId")
    }
    SettingsSection(
        // [T-provider-detail-paper] No header: it would repeat the row's own
        // title one line above it ("响应空闲超时" twice). The glyph + title carry
        // the name, the row's value carries the state.
        footer = stringResource(R.string.provider_detail_response_idle_timeout_footer),
    ) {
        Box {
            SettingsRow(
                title = stringResource(R.string.provider_detail_response_idle_timeout),
                icon = AppIcons.Timer,
                iconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                onClick = { menuOpen = true },
                showChevron = false,
                showDivider = false,
                trailing = {
                    Text(
                        text = label(seconds),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f),
                    )
                },
            )
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                for (preset in setting.PRESETS) {
                    DropdownMenuItem(
                        text = { Text(label(preset)) },
                        onClick = { menuOpen = false; apply(preset) },
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.response_idle_timeout_custom)) },
                    onClick = { menuOpen = false; customOpen = true },
                )
            }
        }
    }
    if (customOpen) {
        var text by remember { mutableStateOf(seconds.toString()) }
        val parsed = text.trim().toIntOrNull()
        val valid = parsed != null && parsed in setting.MIN_SECONDS..setting.MAX_SECONDS
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { customOpen = false },
            title = { Text(stringResource(R.string.provider_detail_response_idle_timeout)) },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = text,
                    onValueChange = { v -> text = v.filter { it.isDigit() }.take(4) },
                    singleLine = true,
                    isError = !valid,
                    label = { Text(stringResource(R.string.response_idle_timeout_seconds_field)) },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                    ),
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    enabled = valid,
                    onClick = { customOpen = false; parsed?.let { apply(it) } },
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { customOpen = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}


/**
 * [T-model-capability-text-chips] The two most decision-relevant capabilities of
 * a model, as words: what it can produce, then what it can see, then whether it
 * reasons.
 *
 * Order is deliberate. Outputs come first because a model that draws or speaks
 * is a different kind of tool, not a better one — that is the fact that changes
 * what you pick it for. Inputs next ("can it read my screenshot"), reasoning
 * last because the reasoner toggle in the chat header already states it while
 * the model is in use.
 *
 * "出图/出音频/出视频" rather than "图像/音频/视频" for outputs: the same word
 * on the input side would leave "image" ambiguous between "accepts images" and
 * "makes images" — the exact confusion the old glyph badges had, where an eye
 * and a sparkle differed only in tint.
 *
 * Capped at two. Anything beyond that is a spec sheet, and the row's job is to
 * be scannable.
 */
private fun modelCapabilityLabels(entry: com.openminis.app.data.model.ModelEntry): List<String> {
    val model = entry.model
    val inputs = model.inputModalities.orEmpty().toSet()
    val outputs = model.outputModalities.orEmpty().toSet()
    return buildList {
        if ("image" in outputs) add("出图")
        if ("audio" in outputs) add("出音频")
        if ("video" in outputs) add("出视频")
        if ("image" in inputs) add("视觉")
        if ("audio" in inputs) add("音频")
        if ("video" in inputs) add("视频")
        if ("pdf" in inputs) add("PDF")
        if (model.supportsReasoning == true) add("推理")
    }.distinct().take(2)
}

/**
 * [T-model-capability-text-chips] The chips themselves: 9.5sp, surfaceContainerHigh,
 * 6dp corners, 5/2dp padding.
 *
 * Smaller than every other label in the row on purpose — a capability tag is
 * metadata about the model, not a control and not a value. Reading it should
 * cost a glance, never a comparison with the model name beside it.
 */
@Composable
private fun ModelCapabilityChips(labels: List<String>) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEach { label ->
            Text(
                text = label,
                fontSize = 9.5.sp,
                lineHeight = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    // [T-provider-detail-paper] An ink wash, not
                    // surfaceContainerHigh: on a paper-coloured card that token
                    // is #FBFAF5, i.e. invisible — the chips used to read as bare
                    // floating words.
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            )
        }
    }
}

/**
 * [T-provider-detail-hero] 服务商详情页顶部的概览块。
 *
 * 三件事按重要性排序：多大（模型数，19sp 加粗）、连的是什么（协议名，弱化成
 * 第二行）、被谁在用（分组引用数）。前两个是「这家服务商是什么」，第三个是
 * 「动它会不会影响别处」——最后这点尤其重要，因为删掉一个被三个分组引用的
 * 服务商，会让那三个分组同时变空，而原来的页面在做这个决定前没有任何提示。
 *
 * 版式上刻意不做成卡片：上面已经有一条顶栏，再来一张灰色卡片会把「页面标题」
 * 和「页面内容」压成同一种重量。这里只留留白，让它读起来像页面的扉页而不是
 * 第一个设置项。
 */
@Composable
private fun ProviderDetailHero(
    providerType: com.openminis.app.data.model.ProviderType,
    customIcon: String?,
    modelCount: Int,
    protocolLabel: String,
    groupRefCount: Int,
    labelHint: String? = null,
) {
    Row(
        modifier = Modifier
            // [T-provider-detail-paper] 20dp — the same left edge as every
            // section header on the page. At 22dp the hero, the headers (20) and
            // the row text (28) made three near-miss columns.
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProviderIcon(providerType, customIcon, size = 32.dp, labelHint = labelHint)
        Spacer(Modifier.width(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                // 复用列表页的「%1$d 个模型」，不新造一条：两处说的是同一个
                // 数，文案一旦分叉，改一处就会漏另一处。
                text = stringResource(R.string.provider_list_models_count, modelCount),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (groupRefCount > 0) {
                    stringResource(
                        R.string.provider_detail_hero_meta_referenced,
                        protocolLabel,
                        groupRefCount,
                    )
                } else {
                    stringResource(R.string.provider_detail_hero_meta, protocolLabel)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GatewayDirectQuotaSection(
    instance: com.openminis.app.data.model.ProviderInstance,
    rawCredential: String,
    reloadTick: Int,
    onManualRefresh: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var loading by remember(instance.id) { mutableStateOf(true) }
    var creditInfo by remember(instance.id) { mutableStateOf<dev.aigw.core.provider.CreditInfo?>(null) }
    var creditPacks by remember(instance.id) { mutableStateOf<List<dev.aigw.core.provider.QuotaPack>>(emptyList()) }
    var fetchError by remember(instance.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(instance.id, rawCredential, reloadTick) {
        if (rawCredential.isBlank()) {
            loading = false
            fetchError = "未检测到账号凭证"
            return@LaunchedEffect
        }
        loading = true
        fetchError = null
        val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val info = com.openminis.app.provider.gateway.GatewayCoreHost.fetchCredits(
                    context = context,
                    instance = instance,
                    rawCredential = rawCredential,
                )
                val packs = com.openminis.app.provider.gateway.GatewayCoreHost.fetchCreditPacks(
                    context = context,
                    instance = instance,
                    rawCredential = rawCredential,
                )
                info to packs
            }
        }
        loading = false
        result.onSuccess { (info, packs) ->
            creditInfo = info
            creditPacks = packs
            if (info == null && packs.isEmpty()) {
                fetchError = "暂未获取到额度或订阅信息"
            }
        }.onFailure { err ->
            fetchError = err.message ?: "查询额度失败"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 3.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "用量与配额",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f),
            )
            if (loading) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 1.8.dp,
                )
            } else {
                Text(
                    text = "刷新",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onManualRefresh() }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }

        SettingsCardBlock {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val info = creditInfo
                if (loading && info == null && creditPacks.isEmpty()) {
                    Text(
                        text = "正在查询额度与订阅余额...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (info != null || creditPacks.isNotEmpty()) {
                    if (info != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            val formattedBalance = when {
                                !info.known -> "—"
                                info.unit == dev.aigw.core.provider.CreditUnit.PERCENT -> "${info.balance}%"
                                else -> dev.aigw.core.provider.CreditUnit.formatUsdQuota(info.balance, info.unit)
                                    ?: "${java.text.NumberFormat.getIntegerInstance().format(info.balance)} 点数"
                            }
                            Text(
                                text = "${instance.providerType.displayName} 余额",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = formattedBalance,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (info.detail.isNotBlank()) {
                                Text(
                                    text = info.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (creditPacks.isNotEmpty()) {
                        if (info != null) SettingsHairline()
                        val dateFmt = remember { java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()) }
                        creditPacks.forEachIndexed { idx, pack ->
                            if (idx > 0) SettingsHairline()
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val title = buildString {
                                        if (pack.group.isNotBlank()) append(pack.group).append(" · ")
                                        append(pack.name)
                                        if (pack.scope.isNotBlank()) append(" (").append(pack.scope).append(")")
                                    }
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    val unitSuffix = if (info?.unit == dev.aigw.core.provider.CreditUnit.PERCENT) "%" else ""
                                    val rightText = if (pack.limit > 0) {
                                        "剩余 ${pack.remain}$unitSuffix / ${pack.limit}$unitSuffix"
                                    } else {
                                        "剩余 ${pack.remain}$unitSuffix"
                                    }
                                    Text(
                                        text = rightText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (pack.limit > 0) {
                                    val ratio = (pack.remain.toFloat() / pack.limit.toFloat()).coerceIn(0f, 1f)
                                    androidx.compose.material3.LinearProgressIndicator(
                                        progress = { ratio },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(3.dp)),
                                    )
                                }
                                if (pack.expireAt > 0) {
                                    val ms = if (pack.expireAt < 10_000_000_000L) pack.expireAt * 1000L else pack.expireAt
                                    Text(
                                        text = "${dateFmt.format(java.util.Date(ms))} 到期",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = fetchError ?: "暂未获取到额度信息",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun LocalLlamaModelsSection(
    instance: com.openminis.app.data.model.ProviderInstance,
    providerRepository: ProviderRepository,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val revision by com.openminis.app.provider.local.LocalModelRegistry.revision.collectAsState()
    val runtimeState by com.openminis.app.provider.local.LocalLlamaRuntime.state.collectAsState()
    val downloadStates by com.openminis.app.provider.local.LocalModelDownloadManager.states.collectAsState()

    androidx.compose.runtime.LaunchedEffect(Unit) {
        com.openminis.app.provider.local.LocalModelDownloadManager.ensureInitialized(context)
    }

    var models by remember(revision) {
        mutableStateOf(com.openminis.app.provider.local.LocalModelRegistry.listModels(context))
    }
    var importProgress by remember { mutableStateOf<Float?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var lastBenchmarkById by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var benchmarkingId by remember { mutableStateOf<String?>(null) }
    var configModelId by remember { mutableStateOf<String?>(null) }
    var showAcquireSheet by remember { mutableStateOf(false) }
    var showOnlineMarket by remember { mutableStateOf(false) }
    var onlineMarketInitialCategory by remember {
        mutableStateOf(com.openminis.app.provider.local.OnlineModelCategory.ALL)
    }
    var pendingRepoFiles by remember {
        mutableStateOf<Pair<String, List<com.openminis.app.provider.local.RepoGgufFile>>?>(null)
    }

    val refreshAfterDownload: () -> Unit = {
        scope.launch(kotlinx.coroutines.Dispatchers.Main) {
            models = com.openminis.app.provider.local.LocalModelRegistry.listModels(context)
            runCatching { providerRepository.refreshModels(instance) }
        }
    }

    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        statusMessage = null
        importProgress = 0f
        scope.launch {
            val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.openminis.app.provider.local.LocalModelRegistry.importFromUri(
                    context = context,
                    uri = uri,
                    onProgress = { p -> importProgress = p },
                )
            }
            importProgress = null
            res.onSuccess { info ->
                models = com.openminis.app.provider.local.LocalModelRegistry.listModels(context)
                scope.launch { runCatching { providerRepository.refreshModels(instance) } }
                statusMessage = "已导入 ${info.name}（${info.formattedSize()}）"
            }.onFailure { err ->
                statusMessage = err.message ?: "模型导入失败"
            }
        }
    }

    fun runBenchmark(target: com.openminis.app.provider.local.LocalModelInfo) {
        if (benchmarkingId != null) return
        benchmarkingId = target.id
        statusMessage = "正在对 ${target.name} 运行端侧测速…"
        scope.launch {
            val t0 = System.currentTimeMillis()
            val outTokens = runCatching {
                com.openminis.app.provider.local.LocalLlamaRuntime.formatAndGenerate(
                    info = target,
                    roles = arrayOf("user"),
                    contents = arrayOf("Reply OK in one word."),
                    maxTokens = 24,
                    temperature = 0.0f,
                    onToken = {},
                )
            }.getOrElse { err ->
                benchmarkingId = null
                statusMessage = err.message ?: "推理测速失败"
                return@launch
            }
            benchmarkingId = null
            val elapsedSec = ((System.currentTimeMillis() - t0) / 1000.0).coerceAtLeast(0.05)
            val tps = outTokens / elapsedSec
            val summary = String.format(
                java.util.Locale.US,
                "%d tokens · 耗时 %.2fs · %.1f tok/s",
                outTokens,
                elapsedSec,
                tps,
            )
            lastBenchmarkById = lastBenchmarkById + (target.id to summary)
            statusMessage = String.format(java.util.Locale.US, "内存常驻 · %.1f tok/s", tps)
        }
    }

    val engineReady = com.openminis.app.provider.local.LlamaNativeBridge.isAvailable
    val activeReady = runtimeState as? com.openminis.app.provider.local.LocalRuntimeState.Ready
    val hasEmbeddingModel = models.any { it.isEmbeddingModel }

    // ─── 1. 端侧运行时遥测仪表 ────────────────────────────────────
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "端侧运行时",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f),
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = if (activeReady != null) "llama.cpp · arm64" else "arm64-v8a",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                )
            }
        }

        val runtimeCardBorder = if (activeReady != null) {
            BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.34f))
        } else {
            BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = runtimeCardBorder,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (activeReady != null) {
                        ProviderIcon(
                            type = instance.providerType,
                            customIcon = instance.customIcon,
                            size = 30.dp,
                            labelHint = instance.label,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeReady.model.name,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = statusMessage
                                    ?: lastBenchmarkById[activeReady.model.id]?.let { "内存常驻 · $it" }
                                    ?: "内存常驻运行中",
                                fontSize = 12.sp,
                                color = Color(0xFF059669),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(enabled = benchmarkingId == null) {
                                    runBenchmark(activeReady.model)
                                },
                        ) {
                            Text(
                                text = if (benchmarkingId == activeReady.model.id) "测速中" else "测速",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    scope.launch {
                                        com.openminis.app.provider.local.LocalLlamaRuntime.unloadChatModel()
                                        statusMessage = null
                                    }
                                },
                        ) {
                            Text(
                                text = "卸载",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    } else {
                        val dotColor = when (runtimeState) {
                            is com.openminis.app.provider.local.LocalRuntimeState.Loading -> Color(0xFF2563EB)
                            is com.openminis.app.provider.local.LocalRuntimeState.Error -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        }
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            val title = when (val st = runtimeState) {
                                is com.openminis.app.provider.local.LocalRuntimeState.Loading ->
                                    "正在加载 ${st.modelName}…"
                                is com.openminis.app.provider.local.LocalRuntimeState.Error ->
                                    "运行时异常"
                                else -> if (engineReady) "引擎已就绪 · 待机" else "需 arm64 真机环境"
                            }
                            val sub = when (val st = runtimeState) {
                                is com.openminis.app.provider.local.LocalRuntimeState.Error -> st.message
                                else -> statusMessage
                                    ?: if (models.isEmpty()) "llama.cpp v1.2.0 尚未挂载任何模型"
                                    else "llama.cpp v1.2.0 待命中 · 点下方「挂载」即可加载"
                            }
                            Text(
                                text = title,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = sub,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (activeReady != null) {
                    SettingsHairline(startInset = 0.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.6f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { configModelId = activeReady.model.id }
                                .padding(vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "${activeReady.model.contextWindow}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "上下文窗口",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(0.5.dp)
                                .height(26.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { configModelId = activeReady.model.id }
                                .padding(vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "${activeReady.model.threads} 线程",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "ARM64 CPU",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(0.5.dp)
                                .height(26.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        )
                        val embeddingModel = models.firstOrNull { it.isEmbeddingModel }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    if (embeddingModel != null) {
                                        configModelId = embeddingModel.id
                                    } else {
                                        onlineMarketInitialCategory =
                                            com.openminis.app.provider.local.OnlineModelCategory.EMBEDDING
                                        showOnlineMarket = true
                                    }
                                }
                                .padding(vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = if (hasEmbeddingModel) "已就绪" else "去配置 ›",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (hasEmbeddingModel) Color(0xFF7C3AED) else MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "离线向量",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                importProgress?.let { prog ->
                    SettingsHairline(startInset = 0.dp)
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(
                            text = "正在校验 GGUF 并导入 ${(prog * 100).toInt()}%…",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(6.dp))
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { prog.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                        )
                    }
                } ?: if (activeReady == null) {
                    SettingsHairline(startInset = 0.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "CPU NEON 加速 · 推荐 1B~4B 参数 · 纯离线运行",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else Unit
            }
        }
    }

    val activeDownloadBanner = remember(downloadStates) {
        downloadStates.entries.firstOrNull { (_, st) ->
            st is com.openminis.app.provider.local.ModelDownloadState.Connecting ||
                st is com.openminis.app.provider.local.ModelDownloadState.Downloading ||
                st is com.openminis.app.provider.local.ModelDownloadState.Paused
        }
    }
    if (activeDownloadBanner != null) {
        val dlState = activeDownloadBanner.value
        val (dlTitle, dlSub) = when (dlState) {
            is com.openminis.app.provider.local.ModelDownloadState.Connecting ->
                "正在连接 ${dlState.title}" to "准备下载通道…"
            is com.openminis.app.provider.local.ModelDownloadState.Downloading -> {
                val pct = (dlState.progress * 100).toInt()
                val eta = if (dlState.etaText.isNotBlank()) " · ${dlState.etaText}" else ""
                "正在拉取 ${dlState.title}" to "$pct% · ${dlState.speedText}$eta"
            }
            is com.openminis.app.provider.local.ModelDownloadState.Paused -> {
                val pct = (dlState.progress * 100).toInt()
                "已暂停 ${dlState.title}" to "$pct% · 点击右侧继续或查看进度"
            }
            else -> "" to ""
        }
        val cleanName = dlTitle.removePrefix("正在连接 ").removePrefix("正在拉取 ").removePrefix("已暂停 ")
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable { showOnlineMarket = true },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                com.openminis.app.ui.theme.ModelVariantIcon(
                    modelIdOrName = cleanName,
                    fallbackProviderType = ProviderType.localLlama,
                    size = 21.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dlTitle,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = dlSub,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "查看",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }

    // ─── 2. 本地 GGUF 模型卡片区 ──────────────────────────────────
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 14.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "本地 GGUF 模型（${models.size}）",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f),
            )
            Text(
                text = "+ 获取模型",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = importProgress == null) { showAcquireSheet = true }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
            if (models.isEmpty()) {
                val quickPick = remember {
                    com.openminis.app.provider.local.LocalModelDownloadManager.CURATED_CATALOG.first()
                }
                val quickPickState = downloadStates[quickPick.id]
                    ?: com.openminis.app.provider.local.ModelDownloadState.Idle
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 24.dp),
                ) {
                    ProviderIcon(
                        type = instance.providerType,
                        customIcon = instance.customIcon,
                        size = 44.dp,
                        labelHint = instance.label,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "尚未导入本地模型",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "在线精选仓库可高速下载 .gguf 权重并自动入库，或从手机存储导入已有文件。",
                        fontSize = 12.5.sp,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(15.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(enabled = importProgress == null) { showOnlineMarket = true },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                imageVector = AppIcons.Download,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "从在线模型库下载",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = importProgress == null) { picker.launch(arrayOf("*/*")) }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "或 ",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "选择本地 .gguf 文件",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                SettingsHairline(startInset = 0.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.42f))
                        .clickable {
                            when (quickPickState) {
                                is com.openminis.app.provider.local.ModelDownloadState.Idle,
                                is com.openminis.app.provider.local.ModelDownloadState.Failed -> {
                                    com.openminis.app.provider.local.LocalModelDownloadManager.startCatalogDownload(
                                        context = context,
                                        item = quickPick,
                                        source = com.openminis.app.provider.local.DownloadMirrorSource.MODELSCOPE,
                                        onImported = refreshAfterDownload,
                                    )
                                }
                                else -> showOnlineMarket = true
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                ) {
                    com.openminis.app.ui.theme.ModelVariantIcon(
                        modelIdOrName = quickPick.displayName,
                        fallbackProviderType = ProviderType.localLlama,
                        size = 22.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "推荐先装 ${quickPick.displayName}",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val recSub = when (quickPickState) {
                            is com.openminis.app.provider.local.ModelDownloadState.Connecting -> "正在连接魔搭下载源…"
                            is com.openminis.app.provider.local.ModelDownloadState.Downloading ->
                                "${(quickPickState.progress * 100).toInt()}% · ${quickPickState.speedText}"
                            is com.openminis.app.provider.local.ModelDownloadState.Paused ->
                                "已暂停 ${(quickPickState.progress * 100).toInt()}% · 点击继续"
                            else -> "${quickPick.formattedSize()} · ${quickPick.quantization} · 魔搭国内直连"
                        }
                        Text(
                            text = recSub,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                    ) {
                        val actionLabel = when (quickPickState) {
                            is com.openminis.app.provider.local.ModelDownloadState.Connecting -> "连接中"
                            is com.openminis.app.provider.local.ModelDownloadState.Downloading -> "查看"
                            is com.openminis.app.provider.local.ModelDownloadState.Paused -> "继续"
                            else -> "下载"
                        }
                        Text(
                            text = actionLabel,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.5.dp),
                        )
                    }
                }
            } else {
                models.forEachIndexed { idx, m ->
                    if (idx > 0) SettingsHairline(startInset = 48.dp)
                    val isLoaded = activeReady?.model?.id == m.id
                    val roleDesc = if (m.isEmbeddingModel) "向量模型" else "Ctx ${m.contextWindow}"
                    val metaText = listOfNotNull(
                        m.formattedSize(),
                        m.source.takeIf { it.isNotBlank() },
                        roleDesc,
                    ).joinToString(" · ")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { configModelId = m.id }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (m.isEmbeddingModel && !m.name.contains("qwen", ignoreCase = true)) {
                            SettingsGlyphView(
                                spec = SettingsGlyphs.Layers,
                                tint = Color(0xFF1E40AF),
                                size = 22.dp,
                            )
                        } else {
                            com.openminis.app.ui.theme.ModelVariantIcon(
                                modelIdOrName = m.name,
                                fallbackProviderType = ProviderType.localLlama,
                                size = 24.dp,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = m.name,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = metaText,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isLoaded) Color(0xFF10B981).copy(alpha = 0.12f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    scope.launch {
                                        statusMessage = null
                                        if (isLoaded) {
                                            com.openminis.app.provider.local.LocalLlamaRuntime.unloadChatModel()
                                        } else {
                                            runCatching {
                                                com.openminis.app.provider.local.LocalLlamaRuntime.ensureChatLoaded(m)
                                            }.onFailure { err ->
                                                statusMessage = err.message ?: "挂载失败"
                                            }
                                        }
                                    }
                                },
                        ) {
                            Text(
                                text = if (isLoaded) "运行中" else "挂载",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isLoaded) Color(0xFF059669) else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        IconButton(
                            onClick = { configModelId = m.id },
                            modifier = Modifier.size(26.dp),
                        ) {
                            Icon(
                                imageVector = AppIcons.MoreHoriz,
                                contentDescription = "模型调参",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
            }
        }
        }
        if (models.isNotEmpty()) {
            Text(
                text = "轻点任意模型条目或右侧「···」，可调节上下文窗口、CPU 线程与测速，或切换嵌入用途。",
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 7.dp),
            )
        }
    }

    val editingModel = models.firstOrNull { it.id == configModelId }
    if (editingModel != null) {
        val isLoaded = activeReady?.model?.id == editingModel.id
        LocalModelConfigSheet(
            model = editingModel,
            isLoaded = isLoaded,
            isBenchmarking = benchmarkingId == editingModel.id,
            benchmarkSummary = lastBenchmarkById[editingModel.id],
            onSelectContextWindow = { nextCtx ->
                com.openminis.app.provider.local.LocalModelRegistry.updateSettings(
                    context = context,
                    id = editingModel.id,
                    contextWindow = nextCtx,
                    threads = editingModel.threads,
                )
                models = com.openminis.app.provider.local.LocalModelRegistry.listModels(context)
                scope.launch { runCatching { providerRepository.refreshModels(instance) } }
            },
            onSelectThreads = { nextThreads ->
                com.openminis.app.provider.local.LocalModelRegistry.updateSettings(
                    context = context,
                    id = editingModel.id,
                    contextWindow = editingModel.contextWindow,
                    threads = nextThreads,
                )
                models = com.openminis.app.provider.local.LocalModelRegistry.listModels(context)
            },
            onToggleEmbedding = { isEmb ->
                com.openminis.app.provider.local.LocalModelRegistry.updateSettings(
                    context = context,
                    id = editingModel.id,
                    contextWindow = editingModel.contextWindow,
                    threads = editingModel.threads,
                    isEmbeddingModel = isEmb,
                )
                models = com.openminis.app.provider.local.LocalModelRegistry.listModels(context)
                scope.launch { runCatching { providerRepository.refreshModels(instance) } }
            },
            onRunBenchmark = { runBenchmark(editingModel) },
            onDelete = {
                configModelId = null
                scope.launch {
                    if (isLoaded) {
                        com.openminis.app.provider.local.LocalLlamaRuntime.unloadChatModel()
                    }
                    com.openminis.app.provider.local.LocalModelRegistry.deleteModel(context, editingModel.id)
                    models = com.openminis.app.provider.local.LocalModelRegistry.listModels(context)
                    runCatching { providerRepository.refreshModels(instance) }
                }
            },
            onDismiss = { configModelId = null },
        )
    }

    if (showAcquireSheet) {
        LocalModelAcquireSheet(
            onOpenOnlineMarket = {
                onlineMarketInitialCategory = com.openminis.app.provider.local.OnlineModelCategory.ALL
                showOnlineMarket = true
            },
            onPickLocalFile = { picker.launch(arrayOf("*/*")) },
            onStartCustomUrl = { url ->
                com.openminis.app.provider.local.LocalModelDownloadManager.startCustomUrlDownload(
                    context = context,
                    rawUrl = url,
                    onImported = refreshAfterDownload,
                )
            },
            onOpenRepoFiles = { files, label ->
                showAcquireSheet = false
                pendingRepoFiles = label to files
            },
            onDismiss = { showAcquireSheet = false },
        )
    }

    if (showOnlineMarket) {
        OnlineModelMarketSheet(
            installedModels = models,
            onModelImported = refreshAfterDownload,
            onDismiss = {
                showOnlineMarket = false
                onlineMarketInitialCategory = com.openminis.app.provider.local.OnlineModelCategory.ALL
            },
            initialCategory = onlineMarketInitialCategory,
        )
    }

    pendingRepoFiles?.let { (repoLabel, files) ->
        RepoFilesPickerSheet(
            repoLabel = repoLabel,
            files = files,
            onPickFile = { file ->
                pendingRepoFiles = null
                com.openminis.app.provider.local.LocalModelDownloadManager.startCustomUrlDownload(
                    context = context,
                    rawUrl = file.downloadUrl,
                    onImported = refreshAfterDownload,
                )
            },
            onDismiss = { pendingRepoFiles = null },
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun LocalModelConfigSheet(
    model: com.openminis.app.provider.local.LocalModelInfo,
    isLoaded: Boolean,
    isBenchmarking: Boolean,
    benchmarkSummary: String?,
    onSelectContextWindow: (Int) -> Unit,
    onSelectThreads: (Int) -> Unit,
    onToggleEmbedding: (Boolean) -> Unit,
    onRunBenchmark: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ctxOptions = listOf(2048, 4096, 8192)
    val threadOptions = listOf(2, 4, 6, 8)
    val roleLabel = if (model.isEmbeddingModel) "离线向量模型" else "对话推理模型"
    val metaSub = listOfNotNull(
        model.formattedSize(),
        model.quantization.takeIf { it.isNotBlank() },
        roleLabel,
    ).joinToString(" · ")

    MinisModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = model.name,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = metaSub,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isLoaded) Color(0xFF10B981).copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = if (isLoaded) "运行中" else "未挂载",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isLoaded) Color(0xFF059669) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            SettingsSection(header = "上下文窗口（TOKENS）", topGap = 12.dp) {
                val selectedIdx = ctxOptions.indexOf(model.contextWindow).let { if (it >= 0) it else 1 }
                SettingsSegmented(
                    items = ctxOptions.map { it.toString() },
                    selectedIndex = selectedIdx,
                    onSelect = { idx -> onSelectContextWindow(ctxOptions[idx]) },
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            SettingsSection(header = "CPU 推理线程数", topGap = 12.dp) {
                val selectedIdx = threadOptions.indexOf(model.threads).let { if (it >= 0) it else 1 }
                SettingsSegmented(
                    items = threadOptions.map { "$it 线程" },
                    selectedIndex = selectedIdx,
                    onSelect = { idx -> onSelectThreads(threadOptions[idx]) },
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            SettingsSection(header = "用途与性能校验", topGap = 14.dp) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    SettingsGlyphView(
                        spec = SettingsGlyphs.Tree,
                        tint = Color(0xFF7C3AED),
                        size = 22.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "作为离线嵌入模型",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "用于知识库 sqlite-vec 与记忆本地检索",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    SettingsSwitch(
                        checked = model.isEmbeddingModel,
                        onCheckedChange = onToggleEmbedding,
                    )
                }

                SettingsHairline(startInset = 48.dp)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    SettingsGlyphView(
                        spec = SettingsGlyphs.SpeedDial,
                        tint = Color(0xFF2563EB),
                        size = 22.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "端侧推理速度测试",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = benchmarkSummary ?: "运行短提示检测真机实时生成速率",
                            fontSize = 11.5.sp,
                            color = if (benchmarkSummary != null) Color(0xFF059669)
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(enabled = !isBenchmarking) { onRunBenchmark() },
                    ) {
                        Text(
                            text = if (isBenchmarking) "测速中" else if (benchmarkSummary != null) "重测" else "测试",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            SettingsSection(topGap = 14.dp) {
                SettingsDestructiveRow(
                    title = "删除本地模型并释放 ${model.formattedSize()}",
                    onClick = onDelete,
                )
            }
        }
    }
}
