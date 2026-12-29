package com.openminis.app.ui.browser

import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.browser.BrowserHistoryStore
import com.openminis.app.browser.BrowserTabPool
import com.openminis.app.browser.UserAgentProfile
import kotlinx.coroutines.launch
import com.openminis.app.ui.components.DecorativeSpinner
import com.openminis.app.ui.components.rememberDecorativeTick
import com.openminis.app.ui.components.decorativePhase
import com.openminis.app.ui.components.decorativePingPong
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Bottom sheet presenting the browser tab pool with tab bar, URL bar,
 * WebView, and navigation controls. Mirrors iOS BrowserSheetView.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserSheet(
    tabPool: BrowserTabPool,
    onDismiss: () -> Unit,
) {
    val tabs by tabPool.tabs.collectAsState()
    val selectedTabId by tabPool.selectedTabId.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val selectedTab = tabs.find { it.id == selectedTabId }
    val currentURL = selectedTab?.manager?.currentURL?.collectAsState()?.value ?: ""
    val pageTitle = selectedTab?.manager?.pageTitle?.collectAsState()?.value ?: ""
    val isLoading = selectedTab?.manager?.isLoading?.collectAsState()?.value ?: false
    val canGoBack = selectedTab?.manager?.canGoBack?.collectAsState()?.value ?: false
    val canGoForward = selectedTab?.manager?.canGoForward?.collectAsState()?.value ?: false
    val isAgentBusy = tabPool.isAgentBusy
    // [ISS-033] The selected tab's own mode (set_user_agent can make it differ
    // from the default); the default only when no tab is open.
    val defaultProfile = tabPool.currentUserAgentProfile.collectAsState().value
    val userAgentProfile = selectedTab?.manager?.profileFlow?.collectAsState()?.value ?: defaultProfile

    var urlInput by remember(currentURL) { mutableStateOf(currentURL) }
    var showHistory by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showTabSwitcher by remember { mutableStateOf(false) }
    // [T-android-browser-download-ux] Downloads panel + badge state.
    var showDownloads by remember { mutableStateOf(false) }
    var longPressTarget by remember { mutableStateOf<com.openminis.app.browser.BrowserUseManager.LongPressTarget?>(null) }
    val downloadEntries by tabPool.downloads.collectAsState()
    val userTakeover by tabPool.userTakeover.collectAsState()
    var isFullScreen by remember { mutableStateOf(false) }

    DisposableEffect(selectedTab?.id) {
        val manager = selectedTab?.manager
        manager?.onLongPressTarget = { target -> longPressTarget = target }
        onDispose {
            if (manager?.onLongPressTarget != null) {
                manager.onLongPressTarget = null
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { tabPool.setUserTakeover(false) }
    }

    val accent = MaterialTheme.colorScheme.primary
    val secondaryBg = MaterialTheme.colorScheme.surfaceContainer
    val tertiaryBg = MaterialTheme.colorScheme.surfaceContainerHigh

    // Mirror iOS onAppear: ensure at least one tab exists when the sheet opens.
    // Callers should also call `ensureTabForUI()` before flipping the sheet
    // visible so the first composition sees a non-empty tab list; this is a
    // defensive fallback.
    LaunchedEffect(Unit) {
        if (tabs.isEmpty()) tabPool.ensureTabForUI()
    }

    LaunchedEffect(selectedTab?.id, isAgentBusy) {
        val tab = selectedTab ?: return@LaunchedEffect
        if (!isAgentBusy && tab.manager.currentURL.value.isEmpty() && !tab.manager.isLoading.value) {
            tab.manager.loadURL("https://www.bing.com")
        }
    }

    // Prevent the bottom sheet from swallowing WebView scroll gestures.
    // Returning the full delta as "consumed" on pre-scroll keeps the sheet's
    // nested-scroll dispatcher from dragging the sheet down when the user
    // scrolls inside a webpage.
    val webViewScrollGuard = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset = available
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val configuration = LocalConfiguration.current
    val sheetHeight = if (isFullScreen) configuration.screenHeightDp.dp else (configuration.screenHeightDp * 0.9f).dp
    val isDesktopUa = userAgentProfile == UserAgentProfile.DESKTOP_CHROME

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(sheetHeight),
        ) {
            // ── 极简拖拽手柄 ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 34.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)),
                )
            }

            // ── 轻量化紧凑顶栏：左(仅手机/电脑切换图标) + 中(精简标题) + 右(关闭) ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        val nextProfile = if (isDesktopUa) {
                            UserAgentProfile.MOBILE_CHROME
                        } else {
                            UserAgentProfile.DESKTOP_CHROME
                        }
                        context.getSharedPreferences("browser_prefs", android.content.Context.MODE_PRIVATE)
                            .edit()
                            .putString("user_agent_profile", nextProfile.name)
                            .apply()
                        tabPool.setUserAgentFromUI(nextProfile)
                    },
                    enabled = !isAgentBusy,
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        imageVector = if (isDesktopUa) AppIcons.Computer else AppIcons.PhoneAndroid,
                        contentDescription = stringResource(R.string.browser_settings_title),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = pageTitle.ifEmpty { stringResource(R.string.browser_title) },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp),
                )
                IconButton(
                    onClick = { isFullScreen = !isFullScreen },
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        imageVector = if (isFullScreen) AppIcons.FullscreenExit else AppIcons.Fullscreen,
                        contentDescription = if (isFullScreen) "退出全屏" else "全屏显示",
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = stringResource(R.string.standard_sheet_close),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // ── 顶部单行悬浮地址胶囊 + 接管控制按钮 ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                    shadowElevation = 2.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BrowserAddressBarIcon(isLoading = isLoading, accent = accent)
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            androidx.compose.foundation.text.BasicTextField(
                                value = urlInput,
                                onValueChange = { urlInput = it },
                                singleLine = true,
                                enabled = !isAgentBusy || userTakeover,
                                textStyle = LocalTextStyle.current.copy(
                                    fontSize = 13.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = androidx.compose.ui.graphics.SolidColor(accent),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                keyboardActions = KeyboardActions(onGo = {
                                    val trimmed = urlInput.trim()
                                    if (trimmed.isNotEmpty()) {
                                        val normalized = normalizeURLInput(trimmed)
                                        selectedTab?.manager?.loadURL(normalized)
                                        urlInput = normalized
                                    }
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                }),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (urlInput.isEmpty()) {
                                Text(
                                    stringResource(R.string.browser_search_placeholder),
                                    fontSize = 13.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (isLoading) {
                            IconButton(
                                onClick = { selectedTab?.manager?.stopLoading() },
                                modifier = Modifier.size(26.dp),
                            ) {
                                Icon(
                                    AppIcons.Close,
                                    contentDescription = stringResource(R.string.browser_stop),
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        } else if (urlInput.isNotEmpty() && (!isAgentBusy || userTakeover)) {
                            IconButton(
                                onClick = { urlInput = "" },
                                modifier = Modifier.size(26.dp),
                            ) {
                                Icon(
                                    AppIcons.Close,
                                    contentDescription = "清空",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (userTakeover) {
                        accent.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                    },
                    border = BorderStroke(
                        0.75.dp,
                        if (userTakeover) accent.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                    ),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { tabPool.setUserTakeover(!userTakeover) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.TouchApp,
                            contentDescription = null,
                            tint = if (userTakeover) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = if (userTakeover) "交还" else "接管",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (userTakeover) accent else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }

            if (isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                )
            }

            // ── WebView + 精致起始页 + 底部悬浮液态玻璃胶囊栏 ──
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .nestedScroll(webViewScrollGuard),
            ) {
                if (selectedTab != null && currentURL.isNotEmpty()) {
                    BrowserWebView(
                        webView = selectedTab.manager.webView,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Surface(
                            modifier = Modifier.size(56.dp),
                            shape = RoundedCornerShape(18.dp),
                            color = accent.copy(alpha = 0.10f),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = AppIcons.Search,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = if (selectedTab == null) {
                                stringResource(R.string.browser_no_tab_open)
                            } else {
                                stringResource(R.string.browser_enter_url_hint)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (selectedTab != null) {
                            Spacer(Modifier.height(16.dp))
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(
                                    "GitHub" to "https://github.com",
                                    "Bing" to "https://www.bing.com",
                                    "Google" to "https://www.google.com",
                                    "Wikipedia" to "https://zh.wikipedia.org",
                                ).forEach { (name, quickUrl) ->
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                        modifier = Modifier.clickable(enabled = !isAgentBusy) {
                                            selectedTab.manager.loadURL(quickUrl)
                                            urlInput = quickUrl
                                        },
                                    ) {
                                        Text(
                                            text = name,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isAgentBusy) {
                    AgentBrowsingOverlay(
                        accent = accent,
                        onTakeover = { tabPool.releaseAllTabsToUser() },
                    )
                }

                // ── 下载进度悬浮条 ──
                val activeDownload by tabPool.activeDownload.collectAsState()
                activeDownload?.let { dl ->
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(start = 16.dp, end = 16.dp, bottom = 108.dp)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        shadowElevation = 4.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(AppIcons.Download, contentDescription = null, modifier = Modifier.size(16.dp), tint = accent)
                            Text(
                                dl.filename,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (dl.progress >= 0f) {
                                LinearProgressIndicator(progress = { dl.progress }, modifier = Modifier.weight(1f).height(3.dp))
                            } else {
                                LinearProgressIndicator(modifier = Modifier.weight(1f).height(3.dp))
                            }
                        }
                    }
                }

                // ── 底部一体式悬浮液态玻璃控制胶囊（上排：标签管理与历史；下排：导航与设置） ──
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                    shadowElevation = 6.dp,
                    tonalElevation = 2.dp,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // 上排：新建标签 + 标签胶囊列表 + 计数 + 历史记录
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 10.dp, top = 7.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .size(28.dp)
                                    .clickable(enabled = tabs.size < 3 && !isAgentBusy) {
                                        scope.launch { tabPool.newTabFromUI() }
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        AppIcons.Add,
                                        contentDescription = stringResource(R.string.browser_new_tab),
                                        tint = if (tabs.size < 3 && !isAgentBusy) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                        },
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                            val visibleTabs = remember(tabs, selectedTabId) {
                                if (tabs.size <= 2) {
                                    tabs
                                } else {
                                    val selectedIndex = tabs.indexOfFirst { it.id == selectedTabId }
                                    if (selectedIndex >= 2) {
                                        listOf(tabs.first(), tabs[selectedIndex])
                                    } else {
                                        tabs.take(2)
                                    }
                                }
                            }
                            val overflowCount = (tabs.size - 2).coerceAtLeast(0)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                visibleTabs.forEach { tab ->
                                    val title = tab.manager.pageTitle.collectAsState().value
                                    val domain = tab.manager.currentURL.collectAsState().value
                                        .let { url -> try { java.net.URI(url).host } catch (_: Exception) { null } }
                                    val displayTitle = title.ifEmpty { domain ?: "Tab ${tab.id}" }
                                    val isSelected = tab.id == selectedTabId

                                    Box(modifier = Modifier.weight(1f, fill = false)) {
                                        TabChip(
                                            title = displayTitle,
                                            isSelected = isSelected,
                                            showClose = !isAgentBusy,
                                            accent = accent,
                                            onClick = { tabPool.selectTab(tab.id) },
                                            onClose = { scope.launch { tabPool.closeTabFromUI(tab.id) } },
                                        )
                                    }
                                }
                                if (overflowCount > 0) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
                                        modifier = Modifier
                                            .clickable(enabled = !isAgentBusy) { showTabSwitcher = true },
                                    ) {
                                        Text(
                                            text = "+$overflowCount",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .size(28.dp)
                                    .clickable(enabled = !isAgentBusy) { showHistory = true },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        AppIcons.History,
                                        contentDescription = stringResource(R.string.browser_history_action),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }

                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        )

                        // 下排：后退 / 前进 / 页面视窗 / (下载) / 刷新 / 设置
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ToolbarIcon(
                                icon = AppIcons.ArrowLeft,
                                contentDesc = stringResource(R.string.browser_nav_back),
                                enabled = canGoBack && !isAgentBusy,
                                onClick = { selectedTab?.manager?.goBack() },
                            )
                            ToolbarIcon(
                                icon = AppIcons.ArrowForward,
                                contentDesc = stringResource(R.string.browser_nav_forward),
                                enabled = canGoForward && !isAgentBusy,
                                onClick = { selectedTab?.manager?.goForward() },
                            )
                            TabSwitcherButton(
                                count = tabs.size,
                                enabled = !isAgentBusy || userTakeover,
                                accent = accent,
                                onClick = { showTabSwitcher = true },
                            )
                            if (downloadEntries.isNotEmpty()) {
                                val badgeCount = tabPool.downloadBadgeCount(downloadEntries)
                                androidx.compose.material3.BadgedBox(
                                    badge = {
                                        if (badgeCount > 0) {
                                            androidx.compose.material3.Badge { Text("$badgeCount") }
                                        }
                                    },
                                ) {
                                    ToolbarIcon(
                                        icon = AppIcons.Download,
                                        contentDesc = stringResource(R.string.browser_downloads_title),
                                        enabled = true,
                                        tint = accent,
                                        onClick = { showDownloads = true },
                                    )
                                }
                            }
                            if (isLoading) {
                                ToolbarIcon(
                                    icon = AppIcons.Close,
                                    contentDesc = stringResource(R.string.browser_stop),
                                    enabled = !isAgentBusy || userTakeover,
                                    tint = accent,
                                    onClick = { selectedTab?.manager?.stopLoading() },
                                )
                            } else {
                                ToolbarIcon(
                                    icon = AppIcons.Refresh,
                                    contentDesc = stringResource(R.string.browser_reload),
                                    enabled = !isAgentBusy || userTakeover,
                                    tint = accent,
                                    onClick = { selectedTab?.manager?.reload() },
                                )
                            }
                            ToolbarIcon(
                                icon = AppIcons.Settings,
                                contentDesc = stringResource(R.string.browser_settings_title),
                                enabled = !isAgentBusy || userTakeover,
                                onClick = { showSettings = true },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDownloads) {
        BrowserDownloadsSheet(
            tabPool = tabPool,
            onDismiss = { showDownloads = false },
        )
    }

    longPressTarget?.let { target ->
        val primaryUrl = target.imageUrl ?: target.linkUrl.orEmpty()
        com.openminis.app.ui.theme.MinisModalBottomSheet(
            onDismissRequest = { longPressTarget = null },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (primaryUrl.isNotEmpty()) {
                    Text(
                        text = primaryUrl,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                if (target.imageUrl != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedTab?.manager?.triggerDownloadUrl(target.imageUrl)
                                android.widget.Toast.makeText(context, "开始下载图片…", android.widget.Toast.LENGTH_SHORT).show()
                                longPressTarget = null
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(AppIcons.Download, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                            Text("保存图片", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                if (target.linkUrl != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                val link = target.linkUrl
                                longPressTarget = null
                                scope.launch {
                                    val tab = tabPool.newTabFromUI()
                                    tab?.manager?.loadURL(link)
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(AppIcons.OpenInNew, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                            Text("在新标签页中打开", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedTab?.manager?.triggerDownloadUrl(target.linkUrl)
                                android.widget.Toast.makeText(context, "开始下载链接…", android.widget.Toast.LENGTH_SHORT).show()
                                longPressTarget = null
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(AppIcons.Download, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                            Text("下载链接内容", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                if (primaryUrl.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                cm?.setPrimaryClip(android.content.ClipData.newPlainText("url", primaryUrl))
                                android.widget.Toast.makeText(context, "已复制链接", android.widget.Toast.LENGTH_SHORT).show()
                                longPressTarget = null
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(AppIcons.ContentCopy, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                            Text("复制地址", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }

    if (showHistory) {
        BrowserHistorySheet(
            historyStore = BrowserHistoryStore.getInstance(context),
            // [T-android-browser-history-no-tab] C1: with no tabs open,
            // selectedTab is null and the old safe-call silently dropped the
            // navigation. Create a tab first (same path as the "+" button);
            // if the pool refuses (MAX_TABS), just dismiss the sheet.
            onNavigate = { url ->
                scope.launch {
                    val tab = selectedTab ?: tabPool.newTabFromUI()
                    tab?.manager?.loadURL(url)
                    showHistory = false
                }
            },
            onDismiss = { showHistory = false },
        )
    }

    if (showSettings) {
        BrowserSettingsSheet(
            tabPool = tabPool,
            onDismiss = { showSettings = false },
        )
    }

    if (showTabSwitcher) {
        BrowserTabSwitcherSheet(
            tabs = tabs,
            selectedTabId = selectedTabId,
            isAgentBusy = isAgentBusy,
            accent = accent,
            onSelectTab = { tabId ->
                tabPool.selectTab(tabId)
                showTabSwitcher = false
            },
            onCloseTab = { tabId ->
                scope.launch { tabPool.closeTabFromUI(tabId) }
            },
            onNewTab = {
                scope.launch {
                    tabPool.newTabFromUI()
                    showTabSwitcher = false
                }
            },
            onDismiss = { showTabSwitcher = false },
        )
    }
}

@Composable
private fun TabChip(
    title: String,
    isSelected: Boolean,
    showClose: Boolean,
    accent: Color,
    onClick: () -> Unit,
    onClose: () -> Unit,
) {
    val bg = if (isSelected) accent.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceContainerHighest
    val borderColor = if (isSelected) accent.copy(alpha = 0.4f) else Color.Transparent
    val textColor = if (isSelected) accent else MaterialTheme.colorScheme.onSurface

    Row(
        modifier = Modifier
            .background(bg, CircleShape)
            .border(1.dp, borderColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = if (showClose) 6.dp else 10.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (showClose) {
            Spacer(Modifier.width(4.dp))
            IconButton(
                onClick = onClose,
                modifier = Modifier.size(16.dp),
            ) {
                Icon(
                    AppIcons.Close,
                    contentDescription = stringResource(R.string.browser_close_tab),
                    modifier = Modifier.size(10.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TabSwitcherButton(
    count: Int,
    enabled: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val tint = if (!enabled) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
    } else if (count > 0) {
        MaterialTheme.colorScheme.onSurface
    } else {
        accent
    }
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(38.dp),
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .border(1.6.dp, tint, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = count.toString(),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = tint,
                lineHeight = 11.sp,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowserTabSwitcherSheet(
    tabs: List<BrowserTabPool.Tab>,
    selectedTabId: Int?,
    isAgentBusy: Boolean,
    accent: Color,
    onSelectTab: (Int) -> Unit,
    onCloseTab: (Int) -> Unit,
    onNewTab: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 20.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 34.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "已打开页面 (${tabs.size}/3)",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = if (tabs.size < 3 && !isAgentBusy) 0.12f else 0.05f),
                    modifier = Modifier.clickable(enabled = tabs.size < 3 && !isAgentBusy, onClick = onNewTab),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            AppIcons.Add,
                            contentDescription = stringResource(R.string.browser_new_tab),
                            tint = accent.copy(alpha = if (tabs.size < 3 && !isAgentBusy) 1f else 0.4f),
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "新建",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accent.copy(alpha = if (tabs.size < 3 && !isAgentBusy) 1f else 0.4f),
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        AppIcons.Close,
                        contentDescription = stringResource(R.string.standard_sheet_close),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (tabs.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.browser_no_tab_open),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    tabs.forEach { tab ->
                        val title = tab.manager.pageTitle.collectAsState().value
                        val url = tab.manager.currentURL.collectAsState().value
                        val uaProfile = tab.manager.profileFlow.collectAsState().value
                        val isSelected = tab.id == selectedTabId
                        val domain = try { java.net.URI(url).host } catch (_: Exception) { null }
                        val displayTitle = title.ifEmpty { domain ?: "Tab ${tab.id}" }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectTab(tab.id) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) {
                                accent.copy(alpha = 0.08f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.2.dp else 0.75.dp,
                                color = if (isSelected) {
                                    accent.copy(alpha = 0.5f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                },
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isSelected) accent.copy(alpha = 0.14f)
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (uaProfile == UserAgentProfile.DESKTOP_CHROME) {
                                            AppIcons.Computer
                                        } else {
                                            AppIcons.PhoneAndroid
                                        },
                                        contentDescription = null,
                                        tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = displayTitle,
                                            fontSize = 14.sp,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (isSelected) {
                                            Spacer(Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = accent.copy(alpha = 0.16f),
                                            ) {
                                                Text(
                                                    text = "当前",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = accent,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                    if (url.isNotEmpty()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = url,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (!isAgentBusy) {
                                    Spacer(Modifier.width(6.dp))
                                    IconButton(
                                        onClick = { onCloseTab(tab.id) },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            AppIcons.Close,
                                            contentDescription = stringResource(R.string.browser_close_tab),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp),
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
}

@Composable
private fun ToolbarIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDesc: String,
    enabled: Boolean,
    onClick: () -> Unit,
    tint: Color? = null,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(38.dp),
    ) {
        Icon(
            icon,
            contentDescription = contentDesc,
            modifier = Modifier.size(20.dp),
            tint = if (!enabled) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                else tint ?: MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Globe icon with a spinning arc border when loading. */
@Composable
private fun BrowserAddressBarIcon(isLoading: Boolean, accent: Color) {
    // [T-android-decorative-anim-perf] Clock only while loading (nothing to
    // spin otherwise), and the rotation moves to the layer lambda below —
    // `.rotate(angle)` read the value in composition, recomposing the icon
    // every frame on top of the spinner's own animation.
    Box(
        modifier = Modifier.size(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            AppIcons.Language,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = if (isLoading) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (isLoading) {
            // [T-android-decorative-anim-perf] DecorativeSpinner, not Material's:
            // rotating Material's indicator from our clock still left its OWN
            // InfiniteTransition asking for every frame, which is the whole
            // reason the chat spinners were swapped. A page load during agent
            // browsing is long-lived, so this one matters.
            DecorativeSpinner(
                color = accent,
                modifier = Modifier.size(22.dp),
                strokeWidth = 1.5.dp,
                periodMs = 1000,
            )
        }
    }
}

/** Breathing-light overlay shown when the agent is controlling the browser. */
@Composable
private fun AgentBrowsingOverlay(accent: Color, onTakeover: () -> Unit) {
    // [T-android-decorative-anim-perf] The breathing dot used to rebuild
    // `accent.copy(alpha = …)` in composition every frame; now the alpha is
    // a layer property read from the shared tick and the background colour
    // is constant.
    val tick = rememberDecorativeTick()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .background(Color.Black.copy(alpha = 0.7f), CircleShape)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .graphicsLayer {
                        alpha = 0.3f + 0.7f * decorativePingPong(decorativePhase(tick.value, 3000))
                    }
                    .background(accent, CircleShape),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                stringResource(R.string.browser_minis_browsing),
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(14.dp)
                    .background(Color.White.copy(alpha = 0.3f)),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                stringResource(R.string.browser_takeover),
                color = accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable(onClick = onTakeover),
            )
        }
    }
}

/** Normalize URL input: search terms → Google search, bare domains → https:// prefix. */
private fun normalizeURLInput(input: String): String {
    val trimmed = input.trim()
    if (trimmed.contains("://")) return trimmed
    if (trimmed.contains(' ') || !trimmed.contains('.')) {
        return "https://www.google.com/search?q=${java.net.URLEncoder.encode(trimmed, "UTF-8")}"
    }
    return "https://$trimmed"
}
