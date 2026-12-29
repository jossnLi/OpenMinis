package com.openminis.app.ui.settings

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.browser.customtabs.CustomTabsIntent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.openminis.app.data.model.ProviderType
import com.openminis.app.provider.gateway.GatewayCoreHost
import com.openminis.app.provider.gateway.GatewayLoopbackServer
import com.openminis.app.ui.components.MinisButton
import com.openminis.app.ui.components.MinisSmallButton
import com.openminis.app.ui.components.SectionTextField
import com.openminis.app.ui.theme.AppIcons
import dev.aigw.core.provider.AuthKind
import dev.aigw.core.provider.DeviceAuthPoll
import dev.aigw.core.provider.DeviceCodeSupport
import dev.aigw.core.provider.LoopbackOAuthSupport
import dev.aigw.core.provider.ProviderAccount
import dev.aigw.core.provider.RegionAwareSupport
import dev.aigw.core.provider.SmsLoginSupport
import dev.aigw.core.provider.WebLoginSupport
import dev.aigw.core.provider.kiro.KiroProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 嵌入式网关供应商统一授权面板（Trae / Loomy / WorkBuddy / 小浣熊 / Kiro / Today AI）。
 * 严格遵循 OpenMinis 纸质设置卡片（SettingsSection + SettingsCardBlock + SettingsHairline）
 * 与 ModalBottomSheet 交互规范。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ColumnScope.GatewayProviderAuthSection(
    providerType: ProviderType,
    actionButtonLabel: String? = null,
    embeddedInSheet: Boolean = false,
    existingAccountUids: Set<String> = emptySet(),
    onMultipleAccountsReady: ((List<ProviderAccount>) -> Unit)? = null,
    onAccountReady: (ProviderAccount) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val provider = remember(providerType) { GatewayCoreHost.providerFor(context, providerType) }

    if (provider == null) {
        Text(
            "未找到 ${providerType.displayName} 驱动",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
        )
        return
    }

    val regionSupport = provider as? RegionAwareSupport
    val regions = remember(providerType) { regionSupport?.regions().orEmpty() }
    var selectedRegion by remember(providerType) { mutableStateOf(regions.firstOrNull().orEmpty()) }

    var isBusy by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // WebView 回调 / 设备授权弹窗状态
    var webDialogUrl by remember { mutableStateOf<String?>(null) }
    var webCallbackPrefix by remember { mutableStateOf<String?>(null) }
    var webInterceptMode by remember { mutableStateOf(true) }

    // 短信登录状态
    var countryCode by remember { mutableStateOf("86") }
    var phoneNumber by remember { mutableStateOf("") }
    var smsCode by remember { mutableStateOf("") }
    var smsMsgId by remember { mutableStateOf("") }
    var smsCountdown by remember { mutableIntStateOf(0) }

    // Kiro 登录方式切换（0 = 网页授权, 1 = 粘贴密钥/JSON）与多方式授权状态
    var kiroMode by remember { mutableIntStateOf(0) }
    var kiroLoginIdx by remember { mutableIntStateOf(0) }
    var kiroRegion by remember { mutableStateOf("us-east-1") }
    var kiroStartUrl by remember { mutableStateOf("") }
    var kiroSessionId by remember { mutableStateOf<String?>(null) }
    var kiroAuthUrl by remember { mutableStateOf<String?>(null) }
    var kiroManualCallback by remember { mutableStateOf("") }
    var kiroManualCompleted by remember { mutableStateOf(false) }
    var manualPaste by remember { mutableStateOf("") }
    var showManualPaste by remember { mutableStateOf(false) }
    var activeLoopbackServer by remember { mutableStateOf<GatewayLoopbackServer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            activeLoopbackServer?.close()
            activeLoopbackServer = null
            kiroSessionId?.let { sid ->
                (provider as? KiroProvider)?.closeOAuthSession(sid)
            }
        }
    }

    LaunchedEffect(smsCountdown) {
        if (smsCountdown > 0) {
            delay(1000)
            smsCountdown -= 1
        }
    }

    LaunchedEffect(statusText) {
        val msg = statusText
        if (!msg.isNullOrBlank()) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            statusText = null
        }
    }

    LaunchedEffect(errorMessage) {
        val msg = errorMessage
        if (!msg.isNullOrBlank()) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            errorMessage = null
        }
    }

    fun bringAppToFront() {
        var cur: android.content.Context? = context
        while (cur is android.content.ContextWrapper) {
            if (cur is android.app.Activity) {
                runCatching {
                    val intent = Intent(cur, cur::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                    cur.startActivity(intent)
                }
                return
            }
            cur = cur.baseContext
        }
    }

    fun launchExternalBrowser(targetUrl: String) {
        runCatching {
            CustomTabsIntent.Builder().build()
                .launchUrl(context, Uri.parse(targetUrl))
        }.onFailure {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
            }.onFailure { err ->
                errorMessage = err.message ?: "无法打开系统浏览器"
            }
        }
    }

    @Composable
    fun AuthContainer(
        header: String,
        footer: String,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        if (embeddedInSheet) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SettingsCardBlock { content() }
                Text(
                    text = footer,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        } else {
            SettingsSection(header = header, footer = footer) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    content = content,
                )
            }
        }
    }

    @Composable
    fun PaperSegmentedTabs(
        header: String?,
        options: List<String>,
        selectedIndex: Int,
        onSelect: (Int) -> Unit,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (embeddedInSheet) Modifier
                    else Modifier.padding(top = 16.dp, start = 16.dp, end = 16.dp),
                ),
        ) {
            if (!embeddedInSheet && !header.isNullOrBlank()) {
                Text(
                    text = header,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.6.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f),
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 3.dp, bottom = 6.dp),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(99.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                options.forEachIndexed { idx, label ->
                    val selected = idx == selectedIndex
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .clickable { onSelect(idx) },
                        shape = RoundedCornerShape(99.dp),
                        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                        shadowElevation = if (selected) 1.dp else 0.dp,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }

    val buttonHorizontalModifier = if (embeddedInSheet) {
        Modifier.fillMaxWidth()
    } else {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    }

    // ── 区域切换（国内版 / 国际版）──────────────────────────────────────────
    if (regions.size > 1) {
        val regionLabels = regions.map { opt ->
            when (opt.lowercase()) {
                "cn", "trae.cn" -> "国内版"
                "global", "intl", "trae.ai" -> "国际版"
                else -> opt
            }
        }
        val currentRegionIdx = regions.indexOf(selectedRegion).coerceAtLeast(0)
        PaperSegmentedTabs(
            header = "服务区域",
            options = regionLabels,
            selectedIndex = currentRegionIdx,
            onSelect = { idx -> selectedRegion = regions[idx] },
        )
        if (embeddedInSheet) {
            Spacer(Modifier.height(10.dp))
        }
    }

    when (provider.authKind) {
        AuthKind.WEBVIEW_CALLBACK -> {
            val webSupport = provider as WebLoginSupport
            AuthContainer(
                header = "账号授权",
                footer = "凭证仅加密保存在本机。点击下方按钮将打开官方登录页，授权后自动完成接入。",
            ) {
                Text(
                    text = "登录 ${providerType.displayName} 账号后将自动同步可用模型与额度，凭证仅加密保存在本地设备。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
                )
                SettingsHairline()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .clickable { showManualPaste = !showManualPaste }
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (showManualPaste) "手动粘贴回调链接" else "无法自动跳回？",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (showManualPaste) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = if (showManualPaste) "收起" else "手动粘贴回调链接",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Icon(
                            imageVector = AppIcons.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier
                                .size(16.dp)
                                .rotate(if (showManualPaste) 180f else 0f),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                if (showManualPaste) {
                    SettingsHairline()
                    SectionTextField(
                        rowLabel = "回调链接",
                        value = manualPaste,
                        onValueChange = { manualPaste = it },
                        placeholder = "粘贴地址栏 URL",
                        trailingIcon = if (manualPaste.isEmpty()) {
                            {
                                MinisSmallButton(
                                    onClick = {
                                        clipboard.getText()?.text?.let { manualPaste = it.trim() }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        contentColor = MaterialTheme.colorScheme.primary,
                                    ),
                                    elevation = null,
                                ) {
                                    Text("粘贴", fontSize = 12.sp)
                                }
                            }
                        } else {
                            null
                        },
                    )
                    SettingsHairline()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        MinisSmallButton(
                            onClick = {
                                val url = manualPaste.trim()
                                if (url.isEmpty()) return@MinisSmallButton
                                isBusy = true
                                errorMessage = null
                                scope.launch {
                                    val res = withContext(Dispatchers.IO) {
                                        runCatching { webSupport.completeWebLogin(url) }
                                    }
                                    isBusy = false
                                    res.onSuccess { onAccountReady(it) }
                                        .onFailure { errorMessage = it.message ?: "解析回调失败" }
                                }
                            },
                            enabled = !isBusy && manualPaste.isNotBlank(),
                            elevation = null,
                        ) {
                            Text("解析并接入", fontSize = 12.5.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            MinisButton(
                onClick = {
                    errorMessage = null
                    statusText = null
                    isBusy = true
                    scope.launch {
                        val (preferredPort, callbackPath) = when (providerType) {
                            ProviderType.trae -> 51120 to "/authorize"
                            ProviderType.raccoon -> 51122 to "/callback"
                            else -> 8790 to "/auth/callback/${provider.id}"
                        }
                        activeLoopbackServer?.close()
                        val server = GatewayLoopbackServer(
                            port = preferredPort,
                            expectedPath = callbackPath,
                        )
                        val boundRes = withContext(Dispatchers.IO) {
                            runCatching { server.bind() }
                        }
                        val actualPort = boundRes.getOrElse { err ->
                            server.close()
                            isBusy = false
                            errorMessage = "无法启动本地回调监听：${err.message}"
                            return@launch
                        }
                        activeLoopbackServer = server
                        val cb = "http://127.0.0.1:$actualPort$callbackPath"
                        val res = withContext(Dispatchers.IO) {
                            runCatching { webSupport.beginWebLogin(cb, selectedRegion) }
                        }
                        isBusy = false
                        res.onSuccess { ticket ->
                            webCallbackPrefix = ticket.callbackUrl
                            webInterceptMode = true
                            // Trae 授权页对回环路径有 ^http://127.0.0.1:\d+/authorize$ 校验且内置 WebView
                            // 易受页面兼容性与本地代理影响，直接拉起系统浏览器可复用登录态并稳定跳回 /authorize。
                            if (providerType == ProviderType.trae) {
                                launchExternalBrowser(ticket.loginUrl)
                                statusText = "已在浏览器中打开 ${providerType.displayName} 授权页，请完成登录"
                            } else {
                                webDialogUrl = ticket.loginUrl
                            }
                            scope.launch {
                                val cbRes = withContext(Dispatchers.IO) {
                                    runCatching { server.awaitCallbackUrl() }
                                }
                                server.close()
                                if (activeLoopbackServer === server) {
                                    activeLoopbackServer = null
                                }
                                cbRes.onSuccess { cbUrl ->
                                    webDialogUrl = null
                                    isBusy = true
                                    statusText = "正在换取登录凭证..."
                                    val accRes = withContext(Dispatchers.IO) {
                                        runCatching { webSupport.completeWebLogin(cbUrl) }
                                    }
                                    isBusy = false
                                    accRes.onSuccess {
                                        bringAppToFront()
                                        onAccountReady(it)
                                    }.onFailure { errorMessage = it.message ?: "登录凭证换取失败" }
                                }
                            }
                        }.onFailure { err ->
                            server.close()
                            if (activeLoopbackServer === server) {
                                activeLoopbackServer = null
                            }
                            errorMessage = err.message ?: "启动登录页失败"
                        }
                    }
                },
                enabled = !isBusy,
                modifier = buttonHorizontalModifier,
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(actionButtonLabel ?: "前往 ${providerType.displayName} 授权登录")
            }
        }

        AuthKind.DEVICE_CODE -> {
            val deviceSupport = provider as DeviceCodeSupport
            AuthContainer(
                header = "设备扫码 / 网页授权",
                footer = "将跳转系统浏览器打开官方授权页，完成扫码或登录后返回应用自动完成绑定。",
            ) {
                Text(
                    text = "点击下方按钮在浏览器中打开官方授权页扫码或登录，应用将自动轮询完成账号绑定与模型同步。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            MinisButton(
                onClick = {
                    errorMessage = null
                    statusText = "正在获取授权链接..."
                    isBusy = true
                    scope.launch {
                        val ticketRes = withContext(Dispatchers.IO) {
                            runCatching { deviceSupport.startDeviceAuth(selectedRegion) }
                        }
                        ticketRes.onFailure { err ->
                            isBusy = false
                            errorMessage = err.message ?: "发起设备授权失败"
                        }.onSuccess { ticket ->
                            launchExternalBrowser(ticket.loginUrl)
                            statusText = "请在浏览器中完成扫码或登录..."
                            var finished = false
                            var attempts = 0
                            while (!finished && attempts < 120) {
                                delay(1500)
                                attempts += 1
                                val poll = withContext(Dispatchers.IO) {
                                    runCatching { deviceSupport.pollDeviceAuth(ticket.state, selectedRegion) }
                                        .getOrElse { DeviceAuthPoll.Failed(it.message ?: "轮询失败") }
                                }
                                when (poll) {
                                    DeviceAuthPoll.Pending -> Unit
                                    is DeviceAuthPoll.Success -> {
                                        finished = true
                                        isBusy = false
                                        bringAppToFront()
                                        onAccountReady(poll.account)
                                    }
                                    is DeviceAuthPoll.Failed -> {
                                        finished = true
                                        isBusy = false
                                        errorMessage = poll.error
                                    }
                                }
                            }
                            if (!finished) {
                                isBusy = false
                                errorMessage = "授权超时，请重试"
                            }
                        }
                    }
                },
                enabled = !isBusy,
                modifier = buttonHorizontalModifier,
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(actionButtonLabel ?: "前往 ${providerType.displayName} 授权登录")
            }
        }

        AuthKind.SMS_CODE -> {
            val smsSupport = provider as SmsLoginSupport
            val commonDialCodes = remember {
                listOf(
                    Triple("86", "中国 (China)", "+86"),
                    Triple("852", "中国香港 (Hong Kong)", "+852"),
                    Triple("853", "中国澳门 (Macau)", "+853"),
                    Triple("886", "中国台湾 (Taiwan)", "+886"),
                    Triple("1", "美国 / 加拿大 (US / Canada)", "+1"),
                    Triple("81", "日本 (Japan)", "+81"),
                    Triple("82", "韩国 (South Korea)", "+82"),
                    Triple("65", "新加坡 (Singapore)", "+65"),
                    Triple("60", "马来西亚 (Malaysia)", "+60"),
                    Triple("66", "泰国 (Thailand)", "+66"),
                    Triple("84", "越南 (Vietnam)", "+84"),
                    Triple("62", "印度尼西亚 (Indonesia)", "+62"),
                    Triple("63", "菲律宾 (Philippines)", "+63"),
                    Triple("91", "印度 (India)", "+91"),
                    Triple("44", "英国 (United Kingdom)", "+44"),
                    Triple("49", "德国 (Germany)", "+49"),
                    Triple("33", "法国 (France)", "+33"),
                    Triple("39", "意大利 (Italy)", "+39"),
                    Triple("34", "西班牙 (Spain)", "+34"),
                    Triple("31", "荷兰 (Netherlands)", "+31"),
                    Triple("41", "瑞士 (Switzerland)", "+41"),
                    Triple("61", "澳大利亚 (Australia)", "+61"),
                    Triple("64", "新西兰 (New Zealand)", "+64"),
                    Triple("971", "阿联酋 (UAE)", "+971"),
                    Triple("7", "俄罗斯 (Russia)", "+7"),
                )
            }
            var smsStep by remember(providerType) { mutableIntStateOf(0) }
            var showCountrySheet by remember { mutableStateOf(false) }
            var autoSubmittedCode by remember { mutableStateOf("") }

            fun submitSmsLogin(codeOverride: String = smsCode) {
                val trimmedPhone = phoneNumber.trim()
                val trimmedCode = codeOverride.trim()
                if (trimmedPhone.isBlank() || trimmedCode.isBlank()) {
                    errorMessage = "请输入手机号和验证码"
                    return
                }
                errorMessage = null
                isBusy = true
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        runCatching {
                            smsSupport.loginBySmsCode(
                                phone = trimmedPhone,
                                code = trimmedCode,
                                msgid = smsMsgId,
                                ccode = countryCode.ifBlank { "86" },
                            )
                        }
                    }
                    isBusy = false
                    res.onSuccess { onAccountReady(it) }
                        .onFailure { errorMessage = it.message ?: "登录失败" }
                }
            }

            fun requestSmsCode() {
                if (phoneNumber.isBlank()) {
                    errorMessage = "请先输入手机号"
                    return
                }
                errorMessage = null
                isBusy = true
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        runCatching {
                            smsSupport.sendSmsCode(
                                phone = phoneNumber.trim(),
                                ccode = countryCode.ifBlank { "86" },
                            )
                        }
                    }
                    isBusy = false
                    res.onSuccess { msgid ->
                        smsMsgId = msgid
                        smsCountdown = 60
                        smsCode = ""
                        autoSubmittedCode = ""
                        smsStep = 1
                        statusText = "验证码已发送，请注意查收"
                    }.onFailure { err ->
                        errorMessage = err.message ?: "发送验证码失败"
                    }
                }
            }

            if (smsStep == 0) {
                AuthContainer(
                    header = "手机号登录",
                    footer = "将发送 6 位短信验证码，凭证仅加密保存于本地设备。",
                ) {
                    val selectedEntry = commonDialCodes.firstOrNull { it.first == countryCode.ifBlank { "86" } }
                    val dialLabel = selectedEntry?.let { "${it.second} ${it.third}" } ?: "+${countryCode.ifBlank { "86" }}"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable { showCountrySheet = true }
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "国家 / 地区",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                            modifier = Modifier.width(88.dp),
                            maxLines = 1,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = dialLabel,
                            fontSize = 14.5.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = AppIcons.ChevronRight,
                            contentDescription = "选择国家或地区",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        )
                    }
                    SettingsHairline()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "手机号",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                            modifier = Modifier.width(88.dp),
                            maxLines = 1,
                        )
                        BasicTextField(
                            value = phoneNumber,
                            onValueChange = { phoneNumber = it.filter { ch -> ch.isDigit() } },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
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
                                ) {
                                    if (phoneNumber.isEmpty()) {
                                        Text(
                                            text = "请输入手机号",
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                        )
                                    }
                                    innerTextField()
                                }
                            },
                        )
                        if (phoneNumber.isNotEmpty()) {
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable { phoneNumber = "" },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = AppIcons.Close,
                                    contentDescription = "清空",
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                MinisButton(
                    onClick = { requestSmsCode() },
                    enabled = !isBusy && phoneNumber.length >= 6,
                    modifier = buttonHorizontalModifier,
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("获取短信验证码")
                }
            } else {
                val maskedPhone = remember(phoneNumber, countryCode) {
                    val raw = phoneNumber.trim()
                    val display = if (raw.length >= 7) {
                        raw.take(3) + "****" + raw.takeLast(4)
                    } else {
                        raw
                    }
                    "+${countryCode.ifBlank { "86" }} $display"
                }

                LaunchedEffect(smsCode) {
                    if (smsCode.length == 6 && smsCode != autoSubmittedCode && !isBusy) {
                        autoSubmittedCode = smsCode
                        submitSmsLogin(smsCode)
                    }
                }

                AuthContainer(
                    header = "输入 6 位验证码",
                    footer = "填满 6 位验证码后将自动验证并同步模型。",
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "已发送至 $maskedPhone",
                            fontSize = 13.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "更换手机号",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    smsStep = 0
                                    smsCode = ""
                                    autoSubmittedCode = ""
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                    SettingsHairline()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            BasicTextField(
                                value = smsCode,
                                onValueChange = { next ->
                                    smsCode = next.filter { ch -> ch.isDigit() }.take(6)
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
                                cursorBrush = SolidColor(Color.Transparent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                                decorationBox = { innerTextField ->
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        Row(
                                            modifier = Modifier.fillMaxSize(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            repeat(6) { idx ->
                                                val ch = smsCode.getOrNull(idx)
                                                val isActive = idx == smsCode.length.coerceAtMost(5)
                                                val boxShape = RoundedCornerShape(12.dp)
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(50.dp)
                                                        .clip(boxShape)
                                                        .background(
                                                            if (isActive && ch == null) {
                                                                MaterialTheme.colorScheme.surface
                                                            } else {
                                                                MaterialTheme.colorScheme.surfaceContainerLow
                                                            },
                                                        )
                                                        .then(
                                                            if (isActive && ch == null) {
                                                                Modifier.background(MaterialTheme.colorScheme.surface)
                                                            } else {
                                                                Modifier
                                                            },
                                                        ),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Surface(
                                                        modifier = Modifier.fillMaxSize(),
                                                        shape = boxShape,
                                                        color = if (isActive && ch == null) {
                                                            MaterialTheme.colorScheme.surface
                                                        } else {
                                                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
                                                        },
                                                        border = androidx.compose.foundation.BorderStroke(
                                                            width = if (isActive && ch == null) 1.5.dp else 0.8.dp,
                                                            color = if (isActive && ch == null) {
                                                                MaterialTheme.colorScheme.primary
                                                            } else {
                                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                                            },
                                                        ),
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            if (ch != null) {
                                                                Text(
                                                                    text = ch.toString(),
                                                                    fontSize = 20.sp,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = MaterialTheme.colorScheme.onSurface,
                                                                )
                                                            } else if (isActive) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .width(2.dp)
                                                                        .height(20.dp)
                                                                        .background(
                                                                            MaterialTheme.colorScheme.primary,
                                                                            RoundedCornerShape(2.dp),
                                                                        ),
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        Box(modifier = Modifier.matchParentSize()) {
                                            innerTextField()
                                        }
                                    }
                                },
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (smsCountdown > 0) {
                                Text(
                                    text = "${smsCountdown}s 后可重新发送",
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                )
                            } else {
                                Text(
                                    text = "重新发送验证码",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable(enabled = !isBusy) { requestSmsCode() }
                                        .padding(vertical = 2.dp),
                                )
                            }
                            Text(
                                text = "粘贴验证码",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        val pasted = clipboard.getText()?.text
                                            ?.filter { it.isDigit() }
                                            ?.take(6)
                                            .orEmpty()
                                        if (pasted.isNotEmpty()) {
                                            smsCode = pasted
                                        } else {
                                            errorMessage = "剪贴板中未检测到数字验证码"
                                        }
                                    }
                                    .padding(vertical = 2.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                MinisButton(
                    onClick = { submitSmsLogin() },
                    enabled = !isBusy && smsCode.length >= 4,
                    modifier = buttonHorizontalModifier,
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(actionButtonLabel ?: "登录并同步模型")
                }
            }

            if (showCountrySheet) {
                var dialQuery by remember { mutableStateOf("") }
                val filteredDialCodes = remember(dialQuery) {
                    val q = dialQuery.trim()
                    if (q.isEmpty()) commonDialCodes
                    else commonDialCodes.filter { (code, name, plusCode) ->
                        name.contains(q, ignoreCase = true) ||
                            code.contains(q) ||
                            plusCode.contains(q)
                    }
                }
                val sheetScrollGuard = com.openminis.app.ui.components.rememberSheetScrollGuard()
                com.openminis.app.ui.chat.StandardChatSheet(
                    title = "选择国家或地区",
                    onDismiss = { showCountrySheet = false },
                    heightFraction = 0.78f,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .imePadding()
                            .navigationBarsPadding(),
                    ) {
                        SettingsSearchField(
                            value = dialQuery,
                            onValueChange = { dialQuery = it },
                            placeholder = "搜索国家名称或区号…",
                        )
                        Spacer(Modifier.height(6.dp))
                        if (filteredDialCodes.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "未找到匹配的国家或地区",
                                    fontSize = 13.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .nestedScroll(sheetScrollGuard),
                            ) {
                                items(
                                    count = filteredDialCodes.size,
                                    key = { idx -> filteredDialCodes[idx].first },
                                ) { idx ->
                                    val (code, name, plusCode) = filteredDialCodes[idx]
                                    val selected = countryCode.ifBlank { "86" } == code
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        if (idx > 0) {
                                            SettingsHairline(startInset = 16.dp)
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 2.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    if (selected) {
                                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                                    } else {
                                                        Color.Transparent
                                                    },
                                                )
                                                .clickable {
                                                    countryCode = code
                                                    showCountrySheet = false
                                                }
                                                .heightIn(min = 50.dp)
                                                .padding(horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = name,
                                                fontSize = 14.5.sp,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                            )
                                            Text(
                                                text = plusCode,
                                                fontSize = 13.5.sp,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        AuthKind.OAUTH_LOOPBACK -> {
            val oauthSupport = provider as LoopbackOAuthSupport
            val kiro = provider as? KiroProvider
            val kiroModes = listOf("网页授权", "密钥 / JSON 导入")
            PaperSegmentedTabs(
                header = "授权方式",
                options = kiroModes,
                selectedIndex = kiroMode,
                onSelect = { kiroMode = it },
            )
            if (embeddedInSheet) {
                Spacer(Modifier.height(10.dp))
            }

            fun resolveLoginKind(): KiroProvider.LoginKind = when (kiroLoginIdx) {
                0 -> KiroProvider.LoginKind.PORTAL
                1 -> KiroProvider.LoginKind.BUILDER_ID
                else -> KiroProvider.LoginKind.ENTERPRISE
            }

            fun startKiroOAuth(copyOnly: Boolean) {
                val kind = resolveLoginKind()
                if (kind == KiroProvider.LoginKind.ENTERPRISE && kiroStartUrl.isBlank()) {
                    errorMessage = "请输入企业 IAM Identity Center 的 HTTPS Start URL"
                    return
                }
                errorMessage = null
                statusText = if (copyOnly) "正在准备授权链接..." else "正在启动本地授权回调..."
                isBusy = true
                scope.launch {
                    activeLoopbackServer?.close()
                    kiroSessionId?.let { kiro?.closeOAuthSession(it) }
                    kiroManualCompleted = false
                    val candidatePorts = kiro?.callbackPorts ?: listOf(oauthSupport.callbackPort)
                    val server = GatewayLoopbackServer(
                        port = candidatePorts.first(),
                        expectedPath = oauthSupport.callbackPath,
                        extraAcceptedPaths = kiro?.extraCallbackPaths.orEmpty(),
                    )
                    val boundRes = withContext(Dispatchers.IO) {
                        runCatching { server.bind(candidatePorts = candidatePorts) }
                    }
                    val actualPort = boundRes.getOrElse { err ->
                        server.close()
                        isBusy = false
                        errorMessage = "无法启动本地回调监听：${err.message}"
                        return@launch
                    }
                    activeLoopbackServer = server

                    val sessionRes = withContext(Dispatchers.IO) {
                        runCatching {
                            if (kiro != null) {
                                kiro.beginOAuthSession(
                                    port = actualPort,
                                    kind = kind,
                                    region = kiroRegion.ifBlank { "us-east-1" },
                                    startUrl = kiroStartUrl,
                                )
                            } else {
                                "" to oauthSupport.buildAuthUrl()
                            }
                        }
                    }
                    sessionRes.onFailure { err ->
                        server.close()
                        if (activeLoopbackServer === server) activeLoopbackServer = null
                        isBusy = false
                        errorMessage = err.message ?: "生成授权链接失败"
                    }.onSuccess { (sid, authUrl) ->
                        kiroSessionId = sid.ifEmpty { null }
                        kiroAuthUrl = authUrl
                        if (copyOnly) {
                            clipboard.setText(androidx.compose.ui.text.AnnotatedString(authUrl))
                            statusText = "已复制授权链接（监听端口 $actualPort），请到无痕浏览器打开登录"
                        } else {
                            launchExternalBrowser(authUrl)
                            statusText = when (kind) {
                                KiroProvider.LoginKind.PORTAL -> "请在浏览器选择 Google / GitHub / Builder ID 登录..."
                                KiroProvider.LoginKind.BUILDER_ID -> "请在浏览器完成 AWS Builder ID 登录..."
                                KiroProvider.LoginKind.ENTERPRISE -> "请在浏览器完成企业 SSO 登录..."
                            }
                        }

                        var completedAccount: ProviderAccount? = null
                        val cbRes = withContext(Dispatchers.IO) {
                            runCatching {
                                server.awaitCallbackUrl { fullUrl ->
                                    if (kiro == null || sid.isEmpty()) {
                                        completedAccount = oauthSupport.completeCallback(fullUrl)
                                        GatewayLoopbackServer.CallbackDecision.Complete
                                    } else {
                                        when (val step = kiro.handleOAuthCallback(sid, fullUrl)) {
                                            is KiroProvider.OAuthStep.Completed -> {
                                                completedAccount = step.account
                                                GatewayLoopbackServer.CallbackDecision.Complete
                                            }
                                            is KiroProvider.OAuthStep.Redirect ->
                                                GatewayLoopbackServer.CallbackDecision.Redirect302(step.url)
                                            KiroProvider.OAuthStep.Ignore ->
                                                GatewayLoopbackServer.CallbackDecision.Ignore()
                                        }
                                    }
                                }
                            }
                        }
                        server.close()
                        if (activeLoopbackServer === server) activeLoopbackServer = null
                        isBusy = false
                        cbRes.onSuccess {
                            val acc = completedAccount
                            if (acc != null) {
                                kiroSessionId = null
                                bringAppToFront()
                                onAccountReady(acc)
                            } else {
                                errorMessage = "授权未返回账号凭证"
                            }
                        }.onFailure { err ->
                            if (!kiroManualCompleted && activeLoopbackServer == null) {
                                errorMessage = err.message ?: "授权失败"
                            }
                        }
                    }
                }
            }

            if (kiroMode == 0) {
                PaperSegmentedTabs(
                    header = "登录入口（换号推荐用 Kiro 登录页或无痕复制链接）",
                    options = listOf("Kiro 登录页", "Builder ID", "企业 SSO"),
                    selectedIndex = kiroLoginIdx,
                    onSelect = { kiroLoginIdx = it },
                )
                if (embeddedInSheet) {
                    Spacer(Modifier.height(10.dp))
                }

                AuthContainer(
                    header = "授权设置与回调",
                    footer = if (kiroLoginIdx == 0) {
                        "官方登录页支持 Google / GitHub / Builder ID；添加第二个同源账号建议使用无痕浏览器打开复制链接或切其他方式。"
                    } else {
                        "若浏览器保留了上个账号的 AWS 登录态，可展开下方「换号或手动回调」复制链接到无痕窗口登录。"
                    },
                ) {
                    if (kiroLoginIdx == 2) {
                        SectionTextField(
                            rowLabel = "Start URL",
                            value = kiroStartUrl,
                            onValueChange = { kiroStartUrl = it },
                            placeholder = "https://d-xxxxxxxxxx.awsapps.com/start",
                            singleLine = true,
                        )
                        SettingsHairline()
                    }
                    if (kiroLoginIdx != 0) {
                        SectionTextField(
                            rowLabel = "AWS 区域",
                            value = kiroRegion,
                            onValueChange = { kiroRegion = it },
                            placeholder = "us-east-1",
                            singleLine = true,
                        )
                        SettingsHairline()
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showManualPaste = !showManualPaste }
                            .padding(horizontal = 4.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "换号登录或无法自动跳回？",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "无痕链接 / 粘贴回调",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            AppIcons.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(18.dp)
                                .rotate(if (showManualPaste) 180f else 0f),
                        )
                    }
                    if (showManualPaste) {
                        SettingsHairline()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "复制带当前端口的授权链接到无痕浏览器",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            MinisSmallButton(
                                onClick = { startKiroOAuth(copyOnly = true) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                    contentColor = MaterialTheme.colorScheme.primary,
                                ),
                                elevation = null,
                            ) {
                                Text("生成并复制", fontSize = 12.sp)
                            }
                        }
                        SettingsHairline()
                        SectionTextField(
                            rowLabel = "回调链接",
                            value = kiroManualCallback,
                            onValueChange = { kiroManualCallback = it },
                            placeholder = "http://127.0.0.1:.../oauth/callback?code=...",
                            trailingIcon = if (kiroManualCallback.isEmpty()) {
                                {
                                    MinisSmallButton(
                                        onClick = {
                                            clipboard.getText()?.text?.let { kiroManualCallback = it.trim() }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                            contentColor = MaterialTheme.colorScheme.primary,
                                        ),
                                        elevation = null,
                                    ) {
                                        Text("粘贴", fontSize = 12.sp)
                                    }
                                }
                            } else {
                                null
                            },
                        )
                        SettingsHairline()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            MinisSmallButton(
                                onClick = {
                                    val pasted = kiroManualCallback.trim()
                                    if (pasted.isEmpty()) return@MinisSmallButton
                                    isBusy = true
                                    errorMessage = null
                                    scope.launch {
                                        val sid = kiroSessionId
                                        val stepRes = withContext(Dispatchers.IO) {
                                            runCatching {
                                                if (kiro != null && sid != null) {
                                                    kiro.handleOAuthCallback(sid, pasted)
                                                } else {
                                                    KiroProvider.OAuthStep.Completed(oauthSupport.completeCallback(pasted))
                                                }
                                            }
                                        }
                                        isBusy = false
                                        stepRes.onSuccess { step ->
                                            when (step) {
                                                is KiroProvider.OAuthStep.Completed -> {
                                                    kiroManualCompleted = true
                                                    activeLoopbackServer?.close()
                                                    activeLoopbackServer = null
                                                    kiroSessionId = null
                                                    onAccountReady(step.account)
                                                }
                                                is KiroProvider.OAuthStep.Redirect -> {
                                                    kiroManualCallback = ""
                                                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(step.url))
                                                    launchExternalBrowser(step.url)
                                                    statusText = "已继续打开 AWS 验证页，请完成后再自动跳回或粘贴最终链接"
                                                }
                                                KiroProvider.OAuthStep.Ignore -> {
                                                    errorMessage = "该链接不属于当前登录会话，请确认复制完整地址"
                                                }
                                            }
                                        }.onFailure { errorMessage = it.message ?: "解析回调失败" }
                                    }
                                },
                                enabled = kiroManualCallback.isNotBlank(),
                                elevation = null,
                            ) {
                                Text("解析并接入", fontSize = 12.5.sp)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                MinisButton(
                    onClick = { startKiroOAuth(copyOnly = false) },
                    enabled = !isBusy,
                    modifier = buttonHorizontalModifier,
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    val label = actionButtonLabel ?: when (kiroLoginIdx) {
                        0 -> "前往 Kiro 登录页授权"
                        1 -> "打开 AWS Builder ID 授权"
                        else -> "打开 IAM Identity Center 授权"
                    }
                    Text(label)
                }
            } else {
                AuthContainer(
                    header = "导入凭证",
                    footer = "支持粘贴 ksk_ Key、单个 kiro-auth-token.json 或多账号导出 JSON 数组；若包含多个账号将自动跳过已添加账号。",
                ) {
                    SectionTextField(
                        rowLabel = "凭证内容",
                        value = manualPaste,
                        onValueChange = { manualPaste = it },
                        placeholder = "ksk_... 或 kiro-auth-token.json / 多账号 JSON",
                        trailingIcon = if (manualPaste.isEmpty()) {
                            {
                                MinisSmallButton(
                                    onClick = {
                                        clipboard.getText()?.text?.let { manualPaste = it.trim() }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        contentColor = MaterialTheme.colorScheme.primary,
                                    ),
                                    elevation = null,
                                ) {
                                    Text("粘贴", fontSize = 12.sp)
                                }
                            }
                        } else {
                            null
                        },
                    )
                }
                Spacer(Modifier.height(12.dp))
                MinisButton(
                    onClick = {
                        val raw = manualPaste.trim()
                        if (raw.isEmpty()) return@MinisButton
                        isBusy = true
                        errorMessage = null
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                runCatching {
                                    val accounts = kiro?.importAllCredentials(raw)
                                        ?: listOfNotNull(provider.importCredentials(raw))
                                    if (accounts.isEmpty()) {
                                        throw IllegalArgumentException("无法识别 Kiro 凭证格式")
                                    }
                                    accounts
                                }
                            }
                            isBusy = false
                            res.onSuccess { accounts ->
                                val freshOnes = if (existingAccountUids.isNotEmpty()) {
                                    accounts.filter { it.uid !in existingAccountUids }
                                } else {
                                    accounts
                                }
                                when {
                                    freshOnes.size > 1 && onMultipleAccountsReady != null -> {
                                        onMultipleAccountsReady(freshOnes)
                                    }
                                    freshOnes.isNotEmpty() -> {
                                        onAccountReady(freshOnes.first())
                                    }
                                    else -> {
                                        onAccountReady(accounts.first())
                                    }
                                }
                            }.onFailure { errorMessage = it.message ?: "导入凭证失败" }
                        }
                    },
                    enabled = !isBusy && manualPaste.isNotBlank(),
                    modifier = buttonHorizontalModifier,
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("导入凭证并验证")
                }
            }
        }

        AuthKind.NONE -> Unit
    }

    // ── 纸质圆角 BottomSheet 授权浏览器（Trae / 小浣熊）────────────────────
    val activeUrl = webDialogUrl
    if (activeUrl != null) {
        val webSupport = provider as? WebLoginSupport
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var loadProgress by remember { mutableIntStateOf(0) }
        ModalBottomSheet(
            onDismissRequest = {
                webDialogUrl = null
                isBusy = false
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            dragHandle = null,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.92f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${providerType.displayName} 安全授权",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = Uri.parse(activeUrl).host ?: activeUrl,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    MinisSmallButton(
                        onClick = {
                            webDialogUrl = null
                            launchExternalBrowser(activeUrl)
                            statusText = "已在浏览器中打开授权页"
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            contentColor = MaterialTheme.colorScheme.primary,
                        ),
                        elevation = null,
                    ) {
                        Text("浏览器打开", fontSize = 12.sp)
                    }
                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        onClick = {
                            webDialogUrl = null
                            isBusy = false
                        },
                    ) {
                        Icon(AppIcons.Close, contentDescription = "关闭")
                    }
                }
                if (loadProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    SettingsHairline()
                }
                GatewayLoginWebView(
                    url = activeUrl,
                    callbackPrefix = webCallbackPrefix,
                    interceptCallback = webInterceptMode,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    onProgressChanged = { loadProgress = it },
                    onLoadFallbackExternal = { failedUrl ->
                        webDialogUrl = null
                        launchExternalBrowser(failedUrl)
                        statusText = "网页受限，已切换至系统浏览器打开"
                    },
                    onCallbackIntercepted = { cbUrl ->
                        if (webSupport != null) {
                            webDialogUrl = null
                            activeLoopbackServer?.close()
                            activeLoopbackServer = null
                            isBusy = true
                            statusText = "正在换取登录凭证..."
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    runCatching { webSupport.completeWebLogin(cbUrl) }
                                }
                                isBusy = false
                                res.onSuccess { onAccountReady(it) }
                                    .onFailure { errorMessage = it.message ?: "登录凭证换取失败" }
                            }
                        }
                    },
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun GatewayLoginWebView(
    url: String,
    callbackPrefix: String?,
    interceptCallback: Boolean,
    modifier: Modifier = Modifier,
    onProgressChanged: (Int) -> Unit = {},
    onLoadFallbackExternal: (String) -> Unit = {},
    onCallbackIntercepted: (String) -> Unit,
) {
    var handled by remember(url) { mutableStateOf(false) }
    var fallbackTriggered by remember(url) { mutableStateOf(false) }

    fun matchesCallback(target: String?): Boolean {
        if (!interceptCallback || handled || target.isNullOrBlank()) return false
        val prefix = callbackPrefix?.substringBefore("?").orEmpty()
        return (prefix.isNotEmpty() && target.startsWith(prefix)) ||
            target.startsWith("http://127.0.0.1") ||
            target.startsWith("http://localhost")
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val webView = WebView(ctx)
            webView.setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(webView, true)
            }
            webView.apply {
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    @Suppress("DEPRECATION")
                    databaseEnabled = true
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    setSupportMultipleWindows(true)
                    mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    userAgentString =
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        onProgressChanged(newProgress)
                    }

                    override fun onCreateWindow(
                        view: WebView?,
                        isDialog: Boolean,
                        isUserGesture: Boolean,
                        resultMsg: android.os.Message?,
                    ): Boolean {
                        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                        val popup = WebView(ctx)
                        popup.webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                v: WebView?,
                                req: WebResourceRequest?,
                            ): Boolean {
                                val nextUrl = req?.url?.toString()
                                if (!nextUrl.isNullOrBlank()) {
                                    if (matchesCallback(nextUrl)) {
                                        handled = true
                                        onCallbackIntercepted(nextUrl)
                                    } else {
                                        webView.loadUrl(nextUrl)
                                    }
                                    return true
                                }
                                return false
                            }
                        }
                        transport.webView = popup
                        resultMsg.sendToTarget()
                        return true
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): Boolean {
                        val target = request?.url?.toString()
                        if (matchesCallback(target)) {
                            handled = true
                            onCallbackIntercepted(target!!)
                            return true
                        }
                        return false
                    }

                    override fun onPageStarted(
                        view: WebView?,
                        target: String?,
                        favicon: android.graphics.Bitmap?,
                    ) {
                        if (matchesCallback(target)) {
                            handled = true
                            onCallbackIntercepted(target!!)
                        }
                    }

                    override fun onReceivedHttpError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        errorResponse: android.webkit.WebResourceResponse?,
                    ) {
                        val targetUrl = request?.url?.toString()
                        if (request?.isForMainFrame == true && !handled && !fallbackTriggered && !matchesCallback(targetUrl)) {
                            val code = errorResponse?.statusCode ?: 0
                            if (code >= 400) {
                                fallbackTriggered = true
                                onLoadFallbackExternal(targetUrl ?: url)
                            }
                        }
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: android.webkit.WebResourceError?,
                    ) {
                        val targetUrl = request?.url?.toString()
                        if (request?.isForMainFrame == true && !handled && !fallbackTriggered && !matchesCallback(targetUrl)) {
                            fallbackTriggered = true
                            onLoadFallbackExternal(targetUrl ?: url)
                        }
                    }
                }
                loadUrl(url)
            }
        },
    )
}
