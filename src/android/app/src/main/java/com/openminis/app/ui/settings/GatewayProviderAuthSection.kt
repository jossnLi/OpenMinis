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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.openminis.app.data.model.ProviderType
import com.openminis.app.provider.gateway.GatewayCoreHost
import com.openminis.app.provider.gateway.GatewayLoopbackServer
import com.openminis.app.ui.components.MinisButton
import com.openminis.app.ui.components.MinisTextButton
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
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ColumnScope.GatewayProviderAuthSection(
    providerType: ProviderType,
    actionButtonLabel: String? = null,
    onAccountReady: (ProviderAccount) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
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

    // Kiro 手动导入 / Web 回调兜底粘贴状态
    var manualPaste by remember { mutableStateOf("") }
    var showManualPaste by remember { mutableStateOf(false) }
    var activeLoopbackServer by remember { mutableStateOf<GatewayLoopbackServer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            activeLoopbackServer?.close()
            activeLoopbackServer = null
        }
    }

    LaunchedEffect(smsCountdown) {
        if (smsCountdown > 0) {
            delay(1000)
            smsCountdown -= 1
        }
    }

    // ── 区域切换（国内版 / 国际版）──────────────────────────────────────────
    if (regions.size > 1) {
        SettingsSection(header = "服务区域") {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                regions.forEachIndexed { idx, opt ->
                    val label = when (opt.lowercase()) {
                        "cn", "trae.cn" -> "国内版"
                        "global", "intl", "trae.ai" -> "国际版"
                        else -> opt
                    }
                    SegmentedButton(
                        selected = selectedRegion == opt,
                        onClick = { selectedRegion = opt },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = regions.size),
                    ) {
                        Text(label)
                    }
                }
            }
        }
    }

    when (provider.authKind) {
        AuthKind.WEBVIEW_CALLBACK -> {
            val webSupport = provider as WebLoginSupport
            SettingsSection(
                header = "${providerType.displayName} 网页授权",
                footer = "点击按钮将打开官方登录页，登录完成后自动获取账号凭证。",
            ) {
                SettingsCardBlock {
                    MinisButton(
                        onClick = {
                            errorMessage = null
                            statusText = null
                            isBusy = true
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val cb = "http://127.0.0.1:8790/auth/callback/${provider.id}"
                                        webSupport.beginWebLogin(cb, selectedRegion)
                                    }
                                }
                                isBusy = false
                                res.onSuccess { ticket ->
                                    webCallbackPrefix = ticket.callbackUrl
                                    webInterceptMode = true
                                    webDialogUrl = ticket.loginUrl
                                }.onFailure { err ->
                                    errorMessage = err.message ?: "启动登录页失败"
                                }
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(actionButtonLabel ?: "前往 ${providerType.displayName} 登录")
                    }

                    MinisTextButton(onClick = { showManualPaste = !showManualPaste }) {
                        Text(if (showManualPaste) "收起手动回调粘贴" else "无法自动跳转？粘贴回调链接")
                    }

                    if (showManualPaste) {
                        SectionTextField(
                            rowLabel = "回调 URL",
                            value = manualPaste,
                            onValueChange = { manualPaste = it },
                            placeholder = "http://127.0.0.1:.../callback?code=...",
                        )
                        Spacer(Modifier.height(8.dp))
                        MinisButton(
                            onClick = {
                                val url = manualPaste.trim()
                                if (url.isEmpty()) return@MinisButton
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
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("完成授权")
                        }
                    }
                }
            }
        }

        AuthKind.DEVICE_CODE -> {
            val deviceSupport = provider as DeviceCodeSupport
            SettingsSection(
                header = "${providerType.displayName} 扫码 / 网页授权",
                footer = "打开授权页面登录或扫码，应用会自动轮询完成凭证绑定。",
            ) {
                SettingsCardBlock {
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
                                    statusText = null
                                    errorMessage = err.message ?: "发起设备授权失败"
                                }.onSuccess { ticket ->
                                    webCallbackPrefix = null
                                    webInterceptMode = false
                                    webDialogUrl = ticket.loginUrl
                                    statusText = "等待完成登录授权..."
                                    // 轮询设备授权结果
                                    var finished = false
                                    while (!finished && webDialogUrl != null) {
                                        delay(1500)
                                        val poll = withContext(Dispatchers.IO) {
                                            runCatching { deviceSupport.pollDeviceAuth(ticket.state, selectedRegion) }
                                                .getOrElse { DeviceAuthPoll.Failed(it.message ?: "轮询失败") }
                                        }
                                        when (poll) {
                                            DeviceAuthPoll.Pending -> Unit
                                            is DeviceAuthPoll.Success -> {
                                                finished = true
                                                webDialogUrl = null
                                                isBusy = false
                                                statusText = null
                                                onAccountReady(poll.account)
                                            }
                                            is DeviceAuthPoll.Failed -> {
                                                finished = true
                                                webDialogUrl = null
                                                isBusy = false
                                                statusText = null
                                                errorMessage = poll.error
                                            }
                                        }
                                    }
                                    isBusy = false
                                }
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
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
            }
        }

        AuthKind.SMS_CODE -> {
            val smsSupport = provider as SmsLoginSupport
            SettingsSection(
                header = "${providerType.displayName} 手机号登录",
                footer = "输入手机号获取短信验证码完成登录，凭证仅加密保存在本地。",
            ) {
                SettingsCardBlock {
                    SectionTextField(
                        rowLabel = "国家码",
                        value = countryCode,
                        onValueChange = { countryCode = it.filter { ch -> ch.isDigit() } },
                        placeholder = "86",
                    )
                    SectionTextField(
                        rowLabel = "手机号",
                        value = phoneNumber,
                        onValueChange = { phoneNumber = it.trim() },
                        placeholder = "请输入手机号",
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            SectionTextField(
                                rowLabel = "验证码",
                                value = smsCode,
                                onValueChange = { smsCode = it.trim() },
                                placeholder = "6 位验证码",
                            )
                        }
                        MinisTextButton(
                            onClick = {
                                if (phoneNumber.isBlank()) {
                                    errorMessage = "请先输入手机号"
                                    return@MinisTextButton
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
                                        statusText = "验证码已发送"
                                    }.onFailure { err ->
                                        errorMessage = err.message ?: "发送验证码失败"
                                    }
                                }
                            },
                            enabled = !isBusy && smsCountdown == 0,
                        ) {
                            Text(if (smsCountdown > 0) "${smsCountdown}s" else "获取验证码")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    MinisButton(
                        onClick = {
                            if (phoneNumber.isBlank() || smsCode.isBlank()) {
                                errorMessage = "请输入手机号和验证码"
                                return@MinisButton
                            }
                            errorMessage = null
                            isBusy = true
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        smsSupport.loginBySmsCode(
                                            phone = phoneNumber.trim(),
                                            code = smsCode.trim(),
                                            msgid = smsMsgId,
                                            ccode = countryCode.ifBlank { "86" },
                                        )
                                    }
                                }
                                isBusy = false
                                res.onSuccess { onAccountReady(it) }
                                    .onFailure { errorMessage = it.message ?: "登录失败" }
                            }
                        },
                        enabled = !isBusy && phoneNumber.isNotBlank() && smsCode.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(actionButtonLabel ?: "登录并保存")
                    }
                }
            }
        }

        AuthKind.OAUTH_LOOPBACK -> {
            val oauthSupport = provider as LoopbackOAuthSupport
            SettingsSection(
                header = "${providerType.displayName} 账号授权",
                footer = "支持通过 AWS Builder ID 浏览器授权，或直接粘贴 ksk_... API Key / kiro-auth-token.json。",
            ) {
                SettingsCardBlock {
                    MinisButton(
                        onClick = {
                            errorMessage = null
                            statusText = "正在启动本地授权回调..."
                            isBusy = true
                            scope.launch {
                                val server = GatewayLoopbackServer(
                                    port = oauthSupport.callbackPort,
                                    expectedPath = oauthSupport.callbackPath,
                                )
                                activeLoopbackServer?.close()
                                activeLoopbackServer = server

                                val authUrlRes = withContext(Dispatchers.IO) {
                                    runCatching { oauthSupport.buildAuthUrl() }
                                }
                                authUrlRes.onFailure { err ->
                                    server.close()
                                    activeLoopbackServer = null
                                    isBusy = false
                                    statusText = null
                                    errorMessage = err.message ?: "生成授权链接失败"
                                }.onSuccess { authUrl ->
                                    runCatching {
                                        CustomTabsIntent.Builder().build()
                                            .launchUrl(context, Uri.parse(authUrl))
                                    }.onFailure {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(authUrl)),
                                            )
                                        }
                                    }
                                    statusText = "请在浏览器中完成 AWS Builder ID 登录..."
                                    val accountRes = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val cbUrl = server.awaitCallbackUrl()
                                            oauthSupport.completeCallback(cbUrl)
                                        }
                                    }
                                    server.close()
                                    activeLoopbackServer = null
                                    isBusy = false
                                    statusText = null
                                    accountRes.onSuccess { onAccountReady(it) }
                                        .onFailure { errorMessage = it.message ?: "授权失败" }
                                }
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(actionButtonLabel ?: "通过 AWS Builder ID 登录")
                    }

                    Spacer(Modifier.height(10.dp))
                    SectionTextField(
                        rowLabel = "Key / JSON",
                        value = manualPaste,
                        onValueChange = { manualPaste = it },
                        placeholder = "ksk_... 或粘贴 kiro-auth-token.json",
                    )
                    Spacer(Modifier.height(8.dp))
                    MinisButton(
                        onClick = {
                            val raw = manualPaste.trim()
                            if (raw.isEmpty()) return@MinisButton
                            isBusy = true
                            errorMessage = null
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val kiro = provider as KiroProvider
                                        kiro.importCredentials(raw)
                                            ?: throw IllegalArgumentException("无法识别 Kiro 凭证格式")
                                    }
                                }
                                isBusy = false
                                res.onSuccess { onAccountReady(it) }
                                    .onFailure { errorMessage = it.message ?: "导入凭证失败" }
                            }
                        },
                        enabled = !isBusy && manualPaste.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("导入凭证并保存")
                    }
                }
            }
        }

        AuthKind.NONE -> Unit
    }

    if (statusText != null) {
        Spacer(Modifier.height(6.dp))
        Text(
            statusText!!,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    if (errorMessage != null) {
        Spacer(Modifier.height(6.dp))
        Text(
            errorMessage!!,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }

    // ── 内嵌 WebView 登录弹窗（Trae / 小浣熊 / WorkBuddy）────────────────────
    val activeUrl = webDialogUrl
    if (activeUrl != null) {
        val webSupport = provider as? WebLoginSupport
        Dialog(
            onDismissRequest = {
                webDialogUrl = null
                isBusy = false
                statusText = null
            },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("${providerType.displayName} 登录") },
                        navigationIcon = {
                            IconButton(
                                onClick = {
                                    webDialogUrl = null
                                    isBusy = false
                                    statusText = null
                                },
                            ) {
                                Icon(AppIcons.Close, contentDescription = "关闭")
                            }
                        },
                    )
                },
            ) { padding ->
                GatewayLoginWebView(
                    url = activeUrl,
                    callbackPrefix = webCallbackPrefix,
                    interceptCallback = webInterceptMode,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    onCallbackIntercepted = { cbUrl ->
                        if (webSupport != null) {
                            webDialogUrl = null
                            isBusy = true
                            statusText = "正在换取登录凭证..."
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    runCatching { webSupport.completeWebLogin(cbUrl) }
                                }
                                isBusy = false
                                statusText = null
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
    onCallbackIntercepted: (String) -> Unit,
) {
    var handled by remember(url) { mutableStateOf(false) }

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
            CookieManager.getInstance().setAcceptCookie(true)
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                webChromeClient = WebChromeClient()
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
                }
                loadUrl(url)
            }
        },
    )
}
