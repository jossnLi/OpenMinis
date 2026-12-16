package com.openminis.app.ui.browser

import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.border
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.ui.components.MinisAlertDialog
import com.openminis.app.browser.BrowserTabPool
import com.openminis.app.browser.SiteCookieCleaner
import com.openminis.app.browser.UserAgentProfile
import com.openminis.app.logging.AppLogger
import com.openminis.app.ui.components.MinisTextButton
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.ChatColors
import com.openminis.app.ui.util.bringIntoViewOnFocus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 浏览器设置弹窗（重构版）。
 *
 * 版式：玻璃底部抽屉 + 分组卡片清单。
 * - 顶部：大标题 + 一句话说明 + 右侧「Done」胶囊
 * - 四个分组卡：User Agent / Web Viewport / Idle Tab Timeout / Cookies & Website Data
 * - 卡片内用 0.5dp 发丝分隔线、20dp 圆角、选中行用带描边的圆点指示
 *
 * 所有业务状态与写入路径保持不变，只重排了呈现层。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserSettingsSheet(
    tabPool: BrowserTabPool,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("browser_prefs", android.content.Context.MODE_PRIVATE) }

    var selectedProfile by remember {
        mutableStateOf(
            prefs.getString("user_agent_profile", "MOBILE_CHROME")
                ?.let { try { UserAgentProfile.valueOf(it) } catch (_: Exception) { null } }
                ?: UserAgentProfile.MOBILE_CHROME
        )
    }
    var customUA by remember { mutableStateOf(prefs.getString("custom_user_agent", "") ?: "") }
    var showClearConfirm by remember { mutableStateOf(false) }
    var idleTimeoutText by remember {
        mutableStateOf(
            prefs.getInt(
                BrowserTabPool.PREF_IDLE_TIMEOUT_MINUTES,
                BrowserTabPool.DEFAULT_IDLE_TIMEOUT_MINUTES,
            ).toString()
        )
    }
    val coroutineScope = rememberCoroutineScope()

    // Viewport state — bound to the pool's flows so changes from other surfaces
    // (e.g. the agent calling set_viewport) reflect in this sheet immediately.
    val customWidthFromPool by tabPool.customViewportWidth.collectAsState()
    val customHeightFromPool by tabPool.customViewportHeight.collectAsState()
    var viewportWidthText by remember(customWidthFromPool) {
        mutableStateOf(if (customWidthFromPool > 0) customWidthFromPool.toString() else "")
    }
    var viewportHeightText by remember(customHeightFromPool) {
        mutableStateOf(if (customHeightFromPool > 0) customHeightFromPool.toString() else "")
    }
    val isCustomViewportActive = customWidthFromPool > 0 && customHeightFromPool > 0
    // Bug 1: decouple radio selection from pool state. The selection reflects what
    // the user picked *in the sheet*; Apply (or a preset tap) is what writes to the
    // pool. Without this, tapping Custom with empty width/height fields was a
    // no-op visually because isCustomViewportActive stayed false.
    var viewportMode by remember(isCustomViewportActive) {
        mutableStateOf(if (isCustomViewportActive) ViewportMode.CUSTOM else ViewportMode.DEFAULT)
    }
    var showCustomViewportEditor by remember { mutableStateOf(isCustomViewportActive) }

    // Cookie filter (mirrors iOS `.searchable("Filter by domain")`).
    var cookieFilterText by remember { mutableStateOf("") }

    // [ISS-040] The cookie section is STATE, re-read after every clear. It was
    // a plain `CookieManager.hasCookies()` read during composition: clearing
    // changed no state, so nothing recomposed and the sheet looked as if the
    // tap did nothing. Bumping [cookieRevision] reloads it (off the main
    // thread: the per-site probes are synchronous CookieManager reads).
    var cookieRevision by remember { mutableIntStateOf(0) }
    var cookieDeleteFailed by remember { mutableStateOf<String?>(null) }
    val cookieHistory = remember { com.openminis.app.browser.BrowserHistoryStore.getInstance(context) }
    val cookieSection by produceState<SiteCookieCleaner.SectionState?>(initialValue = null, cookieRevision) {
        value = withContext(Dispatchers.IO) { SiteCookieCleaner.loadSection(cookieHistory.uniqueDomains()) }
    }

    com.openminis.app.ui.theme.MinisModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // [T-android-browser-settings-keyboard-overlap] imePadding
                // shrinks the sheet's content frame when the keyboard
                // opens; verticalScroll lets the user (or the focused-
                // field bring-into-view) scroll the now-shorter content
                // so the focused TextField isn't behind the keyboard.
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp)
                .navigationBarsPadding(),
        ) {
            SheetHeader(
                title = stringResource(R.string.browser_settings_title),
                subtitle = stringResource(R.string.browser_settings_subtitle),
                actionLabel = stringResource(R.string.browser_settings_done),
                onAction = onDismiss,
            )

            Spacer(Modifier.height(20.dp))

            // ── User Agent（紧凑三联分段胶囊 + 折叠自定义区） ──
            SheetSectionTitle(stringResource(R.string.browser_settings_user_agent))
            SettingsCard {
                val notSetPlaceholder = stringResource(R.string.browser_settings_ua_not_set)
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (ChatColors.isDark) Color.White.copy(alpha = 0.06f)
                                else Color(0xFFF2F1EC),
                            )
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        UserAgentProfile.entries.forEach { profile ->
                            val selected = selectedProfile == profile
                            val label = stringResource(
                                when (profile) {
                                    UserAgentProfile.MOBILE_CHROME -> R.string.browser_settings_ua_mobile_chrome
                                    UserAgentProfile.DESKTOP_CHROME -> R.string.browser_settings_ua_desktop_chrome
                                    UserAgentProfile.CUSTOM -> R.string.browser_settings_ua_custom
                                },
                            )
                            val icon = when (profile) {
                                UserAgentProfile.MOBILE_CHROME -> AppIcons.PhoneAndroid
                                UserAgentProfile.DESKTOP_CHROME -> AppIcons.Computer
                                UserAgentProfile.CUSTOM -> AppIcons.Code
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (selected) {
                                            if (ChatColors.isDark) Color.White.copy(alpha = 0.16f) else Color.White
                                        } else {
                                            Color.Transparent
                                        },
                                    )
                                    .clickable {
                                        selectedProfile = profile
                                        prefs.edit().putString("user_agent_profile", profile.name).apply()
                                        tabPool.setUserAgentFromUI(
                                            profile,
                                            if (profile == UserAgentProfile.CUSTOM) customUA else null,
                                        )
                                    }
                                    .padding(horizontal = 6.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else ChatColors.tertiaryText,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = label,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) ChatColors.primaryText else ChatColors.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Text(
                        text = displayUA(selectedProfile, customUA, notSetPlaceholder),
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        fontFamily = FontFamily.Monospace,
                        color = ChatColors.tertiaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (selectedProfile == UserAgentProfile.CUSTOM) {
                        OutlinedTextField(
                            value = customUA,
                            onValueChange = {
                                customUA = it
                                prefs.edit().putString("custom_user_agent", it).apply()
                            },
                            label = { Text(stringResource(R.string.browser_settings_custom_ua_label), fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = false,
                            minLines = 2,
                            shape = RoundedCornerShape(12.dp),
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            GlassPillAction(
                                text = stringResource(R.string.browser_settings_apply),
                                onClick = {
                                    tabPool.setUserAgentFromUI(UserAgentProfile.CUSTOM, customUA)
                                },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // ── Web Viewport (mirrors iOS BrowserManagementView.viewportSection) ──
            SheetSectionTitle(stringResource(R.string.browser_settings_viewport))
            SettingsCard {
                ViewportSection(
                    tabPool = tabPool,
                    selectedProfile = selectedProfile,
                    viewportMode = viewportMode,
                    isCustomActive = isCustomViewportActive,
                    widthText = viewportWidthText,
                    heightText = viewportHeightText,
                    showEditor = showCustomViewportEditor,
                    onWidthChange = { viewportWidthText = it.filter { ch -> ch.isDigit() }.take(5) },
                    onHeightChange = { viewportHeightText = it.filter { ch -> ch.isDigit() }.take(5) },
                    onSelectDefault = {
                        viewportMode = ViewportMode.DEFAULT
                        AppLogger.info("BrowserSettings", "viewportMode → DEFAULT")
                        coroutineScope.launch {
                            tabPool.setGlobalViewport(0, 0)
                            AppLogger.info("BrowserSettings", "viewport set to UA default")
                        }
                        viewportWidthText = ""
                        viewportHeightText = ""
                        showCustomViewportEditor = false
                    },
                    onSelectCustom = {
                        viewportMode = ViewportMode.CUSTOM
                        AppLogger.info("BrowserSettings", "viewportMode → CUSTOM")
                        showCustomViewportEditor = true
                        val w = viewportWidthText.toIntOrNull()
                        val h = viewportHeightText.toIntOrNull()
                        if (w != null && h != null && w > 0 && h > 0) {
                            coroutineScope.launch {
                                tabPool.setGlobalViewport(w.coerceIn(VIEWPORT_MIN, VIEWPORT_MAX), h.coerceIn(VIEWPORT_MIN, VIEWPORT_MAX))
                                AppLogger.info("BrowserSettings", "viewport set to ${w}x$h (custom)")
                            }
                        }
                    },
                    onApply = {
                        val w = viewportWidthText.toIntOrNull()
                        val h = viewportHeightText.toIntOrNull()
                        if (w != null && h != null && w > 0 && h > 0) {
                            val cw = w.coerceIn(VIEWPORT_MIN, VIEWPORT_MAX)
                            val ch = h.coerceIn(VIEWPORT_MIN, VIEWPORT_MAX)
                            viewportWidthText = cw.toString()
                            viewportHeightText = ch.toString()
                            viewportMode = ViewportMode.CUSTOM
                            coroutineScope.launch {
                                tabPool.setGlobalViewport(cw, ch)
                                AppLogger.info("BrowserSettings", "viewport applied ${cw}x$ch")
                            }
                        }
                    },
                    onPreset = { w, h ->
                        viewportWidthText = w.toString()
                        viewportHeightText = h.toString()
                        viewportMode = ViewportMode.CUSTOM
                        coroutineScope.launch {
                            tabPool.setGlobalViewport(w, h)
                            AppLogger.info("BrowserSettings", "viewport preset ${w}x$h")
                        }
                    },
                )
            }

            Spacer(Modifier.height(20.dp))

            // ── Idle Tab Eviction ──
            SheetSectionTitle(stringResource(R.string.browser_settings_idle_timeout))
            SettingsCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        stringResource(R.string.browser_settings_idle_timeout_desc),
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = ChatColors.secondaryText,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(
                            R.string.browser_settings_idle_timeout_range,
                            BrowserTabPool.DEFAULT_IDLE_TIMEOUT_MINUTES,
                            BrowserTabPool.MIN_IDLE_TIMEOUT_MINUTES,
                            BrowserTabPool.MAX_IDLE_TIMEOUT_MINUTES,
                        ),
                        fontSize = 11.sp,
                        color = ChatColors.tertiaryText,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CompactField(
                            value = idleTimeoutText,
                            onValueChange = { new -> idleTimeoutText = new.filter { it.isDigit() }.take(3) },
                            label = stringResource(R.string.browser_settings_minutes_label),
                            // [T-android-browser-settings-keyboard-overlap] this
                            // field sits near the bottom of the sheet — without
                            // scroll-into-view it sits behind the soft keyboard
                            // every time the user taps it.
                            modifier = Modifier
                                .width(120.dp)
                                .bringIntoViewOnFocus(),
                            keyboardType = KeyboardType.Number,
                        )
                        Spacer(Modifier.width(10.dp))
                        GlassPillAction(
                            text = stringResource(R.string.browser_settings_apply),
                            onClick = {
                                val minutes = idleTimeoutText.toIntOrNull()
                                    ?: BrowserTabPool.DEFAULT_IDLE_TIMEOUT_MINUTES
                                tabPool.setIdleTimeoutMinutes(minutes)
                                // Reflect clamping back into the field.
                                idleTimeoutText = tabPool.idleTimeoutMinutes.toString()
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // ── Cookies & Website Data ──
            SheetSectionTitle(stringResource(R.string.browser_settings_cookies_title))
            val hasCookies = cookieSection?.hasCookies ?: false
            val allDomains = cookieSection?.domains ?: emptyList()
            val domains = remember(allDomains, cookieFilterText) {
                if (cookieFilterText.isBlank()) allDomains
                else allDomains.filter { it.contains(cookieFilterText.trim(), ignoreCase = true) }
            }
            SettingsCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    if (allDomains.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CompactField(
                                value = cookieFilterText,
                                onValueChange = { cookieFilterText = it },
                                placeholder = stringResource(R.string.browser_settings_filter_by_domain),
                                leadingIcon = AppIcons.Search,
                                height = 44.dp,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            CountBadge(allDomains.size)
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    when {
                        cookieSection == null -> {
                            // First load still running (a few ms): no text, not a wrong one.
                        }
                        domains.isEmpty() -> {
                            Text(
                                when {
                                    cookieFilterText.isNotBlank() -> stringResource(R.string.browser_settings_no_domains_match, cookieFilterText)
                                    hasCookies -> stringResource(R.string.browser_settings_cookies_stored)
                                    else -> stringResource(R.string.browser_settings_no_cookies)
                                },
                                fontSize = 12.sp,
                                color = ChatColors.secondaryText,
                                modifier = Modifier.padding(vertical = 6.dp),
                            )
                        }
                        else -> {
                            LazyColumn(modifier = Modifier.height((domains.size.coerceAtMost(6) * 46).dp)) {
                                items(domains) { domain ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(46.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            domain,
                                            fontSize = 13.sp,
                                            color = ChatColors.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(
                                            onClick = {
                                                // [ISS-040] Expire this site's cookies (setCookie(domain, "")
                                                // was a no-op), then reload the section. Anything still
                                                // present is reported below, never silently kept.
                                                coroutineScope.launch {
                                                    val result = withContext(Dispatchers.IO) { SiteCookieCleaner.clear(domain) }
                                                    cookieDeleteFailed = if (result.cleared) null else domain
                                                    cookieRevision++
                                                }
                                            },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                AppIcons.Delete,
                                                contentDescription = stringResource(R.string.browser_settings_clear_cookies_for, domain),
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    cookieDeleteFailed?.let { failed ->
                        Text(
                            stringResource(R.string.browser_settings_clear_cookies_for_failed, failed),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }

                CardDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = hasCookies) { showClearConfirm = true }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        AppIcons.DeleteSweep,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error.copy(alpha = if (hasCookies) 1f else 0.35f),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.browser_settings_clear_all_cookies),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.error.copy(alpha = if (hasCookies) 1f else 0.35f),
                    )
                }
            }
        }
    }

    if (showClearConfirm) {
        MinisAlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = stringResource(R.string.browser_settings_clear_all_dialog_title),
            text = stringResource(R.string.browser_settings_clear_all_dialog_message),
            confirmText = stringResource(R.string.browser_settings_clear),
            dismissText = stringResource(R.string.cancel),
            isDestructive = true,
            onConfirm = {
                showClearConfirm = false
                WebStorage.getInstance().deleteAllData()
                CookieManager.getInstance().removeAllCookies { removed ->
                    CookieManager.getInstance().flush()
                    AppLogger.info("BrowserSettings", "removeAllCookies done removed=$removed")
                    coroutineScope.launch(Dispatchers.Main) {
                        cookieDeleteFailed = null
                        cookieRevision++
                    }
                }
            },
        )
    }
}

// ── 视觉基元 ───────────────────────────────────────────────────────────────

private val CardRadius = 18.dp
private val CardShape = RoundedCornerShape(CardRadius)

@Composable
private fun SheetHeader(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 20.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.3).sp,
                color = ChatColors.primaryText,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                subtitle,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = ChatColors.secondaryText,
            )
        }
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                .border(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f), CircleShape)
                .clickable(onClick = onAction)
                .padding(horizontal = 15.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                actionLabel,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun SheetSectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.7.sp,
        fontWeight = FontWeight.SemiBold,
        color = ChatColors.tertiaryText,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = CardShape,
        color = if (ChatColors.isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.74f),
        border = BorderStroke(
            width = 0.5.dp,
            color = if (ChatColors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.05f),
        ),
        shadowElevation = 0.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(content = content)
    }
}

@Composable
private fun CardDivider(startIndent: Dp = 14.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = startIndent),
        thickness = 0.5.dp,
        color = ChatColors.inputBorder.copy(alpha = 0.55f),
    )
}

@Composable
private fun UaOptionRow(
    label: String,
    detail: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else ChatColors.tertiaryText,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                label,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) ChatColors.primaryText else ChatColors.primaryText.copy(alpha = 0.82f),
            )
            Spacer(Modifier.height(3.dp))
            Text(
                detail,
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                fontFamily = FontFamily.Monospace,
                color = ChatColors.secondaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(10.dp))
        SelectionDot(selected = selected, accent = accent)
    }
}

@Composable
private fun SelectionDot(selected: Boolean, accent: Color) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (selected) accent else ChatColors.inputBorder.copy(alpha = 0.35f)),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                AppIcons.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(12.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(if (ChatColors.isDark) ChatColors.inputBg else Color.White),
            )
        }
    }
}

@Composable
private fun CountBadge(count: Int) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = count.toString(),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun GlassPillAction(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = if (enabled) 0.14f else 0.06f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent.copy(alpha = if (enabled) 1f else 0.4f),
        )
    }
}

/** Flat, glassy segmented control used for Default vs Custom viewport. */
@Composable
private fun SegmentedPair(
    firstLabel: String,
    secondLabel: String,
    firstSelected: Boolean,
    onFirst: () -> Unit,
    onSecond: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (ChatColors.isDark) Color.White.copy(alpha = 0.05f) else ChatColors.secondaryBg.copy(alpha = 0.65f))
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SegmentCell(
            label = firstLabel,
            selected = firstSelected,
            accent = accent,
            onClick = onFirst,
            modifier = Modifier.weight(1f),
        )
        SegmentCell(
            label = secondLabel,
            selected = !firstSelected,
            accent = accent,
            onClick = onSecond,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SegmentCell(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) accent.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) accent else ChatColors.secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ── Viewport ──────────────────────────────────────────────────────────────

/** Local UI state for the viewport segmented control — separate from the pool's
 *  customViewportWidth/Height because the control reflects the user's *intent*
 *  (which option is highlighted), and the pool reflects the *committed*
 *  override. Tapping Custom flips the control immediately even if no width/
 *  height has been entered yet. */
private enum class ViewportMode { DEFAULT, CUSTOM }

/** UA list subtitle: full UA string in monospace, or "Not set" when the
 *  Custom slot is empty. Mirrors the iOS sheet which shows the full UA below
 *  each option so the user can verify exactly what's being sent. */
private fun displayUA(profile: UserAgentProfile, customUA: String, notSetPlaceholder: String): String =
    when (profile) {
        UserAgentProfile.CUSTOM -> customUA.ifBlank { notSetPlaceholder }
        else -> profile.userAgentString.orEmpty()
    }

/** Min / max permitted viewport dimensions. Wider than typical phone screens
 *  but bounded so the user can't accidentally enter `99999` and DOS the
 *  WebView's layout pass. Mirrors a similar implicit clamp on iOS where the
 *  user types into a 72pt-wide field. */
private const val VIEWPORT_MIN = 200
private const val VIEWPORT_MAX = 4096

/** UA-vs-viewport breakpoint copied from iOS BrowserManagementView. Sites
 *  using UA-sniffing will hand back the wrong layout when these cross. */
private const val VIEWPORT_UA_BREAKPOINT = 768

private val viewportPresets = listOf(
    Triple("Phone", 412, 915),
    Triple("Phone Pro", 430, 932),
    Triple("Tablet", 820, 1180),
    Triple("Laptop", 1280, 800),
    Triple("Desktop", 1440, 900),
    Triple("Full HD", 1920, 1080),
)

@Composable
private fun ViewportSection(
    tabPool: BrowserTabPool,
    selectedProfile: UserAgentProfile,
    viewportMode: ViewportMode,
    isCustomActive: Boolean,
    widthText: String,
    heightText: String,
    showEditor: Boolean,
    onWidthChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onSelectDefault: () -> Unit,
    onSelectCustom: () -> Unit,
    onApply: () -> Unit,
    onPreset: (Int, Int) -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val (uaW, uaH) = selectedProfile.viewportSize
    Column(modifier = Modifier.padding(14.dp)) {
        SegmentedPair(
            firstLabel = stringResource(R.string.browser_settings_viewport_default, "$uaW × $uaH"),
            secondLabel = if (isCustomActive && widthText.isNotBlank() && heightText.isNotBlank()) {
                stringResource(R.string.browser_settings_viewport_custom_active, widthText, heightText)
            } else {
                stringResource(R.string.browser_settings_viewport_custom)
            },
            firstSelected = viewportMode == ViewportMode.DEFAULT,
            onFirst = onSelectDefault,
            onSecond = onSelectCustom,
        )

        if (showEditor) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                NumberField(
                    value = widthText,
                    label = stringResource(R.string.browser_settings_viewport_width),
                    onChange = onWidthChange,
                    modifier = Modifier.weight(1f).bringIntoViewOnFocus(),
                )
                Text(
                    "×",
                    fontSize = 13.sp,
                    color = ChatColors.tertiaryText,
                    modifier = Modifier.padding(horizontal = 10.dp),
                )
                NumberField(
                    value = heightText,
                    label = stringResource(R.string.browser_settings_viewport_height),
                    onChange = onHeightChange,
                    modifier = Modifier.weight(1f).bringIntoViewOnFocus(),
                )
                Spacer(Modifier.width(10.dp))
                GlassPillAction(text = stringResource(R.string.browser_settings_apply), onClick = onApply)
            }

            // UA mismatch banner — same 768px breakpoint as iOS.
            uaMismatchWarning(selectedProfile, widthText)?.let { warning ->
                Spacer(Modifier.height(10.dp))
                UaMismatchBanner(warning)
            }

            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(R.string.browser_settings_viewport_quick_set),
                fontSize = 11.sp,
                letterSpacing = 0.4.sp,
                fontWeight = FontWeight.Medium,
                color = ChatColors.tertiaryText,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for ((label, w, h) in viewportPresets) {
                    val active = widthText.toIntOrNull() == w && heightText.toIntOrNull() == h
                    PresetChip(
                        label = label,
                        size = "$w×$h",
                        active = active,
                        accent = accent,
                        onClick = { onPreset(w, h) },
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        val (resW, resH) = tabPool.resolvedViewportSize()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (isCustomActive) AppIcons.Fullscreen else AppIcons.PhoneAndroid,
                contentDescription = null,
                tint = if (isCustomActive) accent else ChatColors.tertiaryText,
                modifier = Modifier.size(13.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                if (isCustomActive) {
                    stringResource(R.string.browser_settings_viewport_active_custom, resW, resH)
                } else {
                    stringResource(R.string.browser_settings_viewport_active_default, resW, resH)
                },
                fontSize = 11.sp,
                color = ChatColors.tertiaryText,
            )
        }
    }
}

/**
 * [T-android-browser-settings-compact-field] 46dp 紧凑输入框：标题在上、值在下，
 * 复刻 Material OutlinedTextField 的"浮动标签"但更矮、更贴玻璃卡片的气质。
 * 只在浏览器设置里用，不改动 app 其它输入框。
 */
@Composable
private fun CompactField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    height: Dp = 46.dp,
    textStyle: TextStyle = MaterialTheme.typography.bodySmall,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (ChatColors.isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.55f),
            )
            .border(0.5.dp, ChatColors.inputBorder.copy(alpha = 0.9f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            if (leadingIcon != null) {
                Icon(
                    leadingIcon,
                    contentDescription = null,
                    tint = ChatColors.tertiaryText,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                if (label != null) {
                    Text(
                        label,
                        fontSize = 10.5.sp,
                        lineHeight = 12.sp,
                        color = ChatColors.tertiaryText,
                    )
                }
                Box {
                    if (value.isEmpty() && placeholder != null) {
                        Text(placeholder, fontSize = 12.sp, color = ChatColors.tertiaryText)
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        textStyle = textStyle.copy(color = ChatColors.primaryText),
                        cursorBrush = SolidColor(accent),
                        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun NumberField(
    value: String,
    label: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    CompactField(
        value = value,
        onValueChange = onChange,
        label = label,
        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        keyboardType = KeyboardType.Number,
        modifier = modifier,
    )
}

@Composable
private fun PresetChip(
    label: String,
    size: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = if (active) accent.copy(alpha = 0.14f)
        else if (ChatColors.isDark) Color.White.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.62f),
        border = BorderStroke(
            width = 0.5.dp,
            color = if (active) accent.copy(alpha = 0.42f) else ChatColors.inputBorder.copy(alpha = 0.55f),
        ),
        modifier = Modifier.clip(RoundedCornerShape(13.dp)),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = if (active) accent else ChatColors.primaryText.copy(alpha = 0.85f),
                maxLines = 1,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                size,
                fontSize = 9.5.sp,
                fontFamily = FontFamily.Monospace,
                color = if (active) accent.copy(alpha = 0.85f) else ChatColors.tertiaryText,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun uaMismatchWarning(profile: UserAgentProfile, widthText: String): String? {
    val width = widthText.toIntOrNull() ?: return null
    if (width <= 0) return null
    return when (profile) {
        UserAgentProfile.MOBILE_CHROME, UserAgentProfile.CUSTOM -> {
            if (width >= VIEWPORT_UA_BREAKPOINT) {
                stringResource(R.string.browser_settings_viewport_warning_wide, VIEWPORT_UA_BREAKPOINT)
            } else null
        }
        UserAgentProfile.DESKTOP_CHROME -> {
            if (width < VIEWPORT_UA_BREAKPOINT) {
                stringResource(R.string.browser_settings_viewport_warning_narrow, VIEWPORT_UA_BREAKPOINT)
            } else null
        }
    }
}

@Composable
private fun UaMismatchBanner(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.42f))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            AppIcons.Warning,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = MaterialTheme.colorScheme.tertiary,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            message,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            color = ChatColors.primaryText.copy(alpha = 0.86f),
        )
    }
}
