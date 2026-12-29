package com.openminis.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.openminis.app.R
import com.openminis.app.data.model.ProviderType
import com.openminis.app.i18n.LocaleWrap
import com.openminis.app.quota.QuotaFormat
import com.openminis.app.quota.QuotaStore
import com.openminis.app.ui.quota.QuotaResourceStrings
import com.openminis.app.ui.quota.QuotaText
import com.openminis.app.ui.sessions.SessionCategoryBadge
import com.openminis.app.ui.settings.ProviderIcon
import com.openminis.app.ui.settings.SettingsHairline
import com.openminis.app.ui.settings.SettingsRow
import com.openminis.app.ui.settings.SettingsSection
import com.openminis.app.ui.settings.SettingsSwitchRow
import com.openminis.app.ui.settings.getThemeMode
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.ChatColors
import com.openminis.app.ui.theme.MinisTheme
import com.openminis.app.usage.UsageDisplay
import com.openminis.app.widget.WidgetPrefs.QuickAction
import java.math.BigDecimal
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * [FEAT-WIDGET-V1-ANDROID] Redesigned widget configuration screen with a live
 * preview card, segmented selectors, anchored dropdown scope menu, official
 * provider icons, and ringed check indicators.
 */
class WidgetConfigActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleWrap.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)

        val appWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val provider = AppWidgetManager.getInstance(this)?.getAppWidgetInfo(appWidgetId)?.provider?.className
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID || provider == null) {
            finish()
            return
        }
        val kind = when (provider) {
            QuickWidgetProvider::class.java.name -> Kind.QUICK
            UsageWidgetProvider::class.java.name -> Kind.USAGE
            else -> Kind.CHATS
        }
        val providers = WidgetUsageStore.providers(this)
        val quota = QuotaStore.state.value
        val now = System.currentTimeMillis()
        val withBalance = providers.filter { WidgetUsageData.balance(quota, it.id, now) != null }.map { it.id }.toSet()

        setContent {
            var folders by remember { mutableStateOf(emptyList<Pair<String, String>>()) }
            var usageSnapshot by remember { mutableStateOf(WidgetUsageStore.snapshot) }
            if (kind == Kind.CHATS) {
                LaunchedEffect(Unit) {
                    folders = runCatching {
                        withContext(Dispatchers.IO) {
                            com.openminis.app.data.db.AppDatabase.getInstance(applicationContext).chatDao()
                                .foldersForWidget().map { it.id to it.name }
                        }
                    }.getOrDefault(emptyList())
                }
            } else if (kind == Kind.USAGE) {
                LaunchedEffect(Unit) {
                    usageSnapshot = withContext(Dispatchers.IO) {
                        WidgetUsageStore.reload(applicationContext)
                    }
                }
            }

            val darkTheme = when (getThemeMode(this)) {
                1 -> false
                2 -> true
                // Follow system only in this theme-resolution entry point (see InAppThemeSourceGuardTest).
                else -> (LocalConfiguration.current.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
            }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
            MinisTheme(darkTheme = darkTheme) {
                var chats by remember { mutableStateOf(WidgetPrefs.chatsConfig(this, appWidgetId)) }
                var actions by remember { mutableStateOf(WidgetPrefs.quickActions(this, appWidgetId).toSet()) }
                var usage by remember { mutableStateOf(WidgetPrefs.usageConfig(this, appWidgetId)) }
                val canSave = kind != Kind.USAGE || !usage.balance || usage.instanceId in withBalance

                var previewRows by remember { mutableStateOf<List<WidgetChatsData.Row>>(emptyList()) }
                if (kind == Kind.CHATS) {
                    LaunchedEffect(chats.content, chats.folderId) {
                        previewRows = runCatching {
                            withContext(Dispatchers.IO) {
                                WidgetChatsData.load(applicationContext, chats).take(2)
                            }
                        }.getOrDefault(emptyList())
                    }
                }

                Column(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .safeDrawingPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp),
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 8.dp, top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(
                                when (kind) {
                                    Kind.QUICK -> R.string.widget_quick_name
                                    Kind.USAGE -> R.string.widget_usage_name
                                    Kind.CHATS -> R.string.widget_chats_name
                                },
                            ),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { finish() }) { Text(stringResource(R.string.cancel)) }
                        TextButton(
                            enabled = canSave,
                            onClick = {
                                val activity = this@WidgetConfigActivity
                                when (kind) {
                                    Kind.QUICK -> WidgetPrefs.setQuickActions(activity, appWidgetId, actions)
                                    Kind.USAGE -> WidgetPrefs.setUsageConfig(activity, appWidgetId, usage)
                                    Kind.CHATS -> WidgetPrefs.setChatsConfig(activity, appWidgetId, chats)
                                }
                                WidgetRefresher.refreshNow(activity)
                                setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
                                finish()
                            },
                        ) { Text(stringResource(R.string.save), fontWeight = FontWeight.SemiBold) }
                    }

                    LivePreviewSection {
                        when (kind) {
                            Kind.CHATS -> ChatsWidgetLivePreview(
                                config = chats,
                                folders = folders,
                                rows = previewRows,
                            )
                            Kind.QUICK -> QuickWidgetLivePreview(actions = actions)
                            Kind.USAGE -> UsageWidgetLivePreview(
                                config = usage,
                                providers = providers,
                                snapshot = usageSnapshot,
                            )
                        }
                    }

                    when (kind) {
                        Kind.QUICK -> QuickOptions(actions = actions, onChange = { actions = it })
                        Kind.CHATS -> ChatsOptions(config = chats, folders = folders, onChange = { chats = it })
                        Kind.USAGE -> UsageOptions(
                            config = usage,
                            providers = providers,
                            withBalance = withBalance,
                            onChange = { usage = it },
                            itemsOf = { instanceId ->
                                val words = QuotaResourceStrings(this@WidgetConfigActivity)
                                WidgetUsageData.poolLines(quota, instanceId, now).take(WidgetUsageData.MAX_ITEMS).map {
                                    WidgetUsageData.itemId(it) to WidgetUpdater.lineName(this@WidgetConfigActivity, it, words)
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    private enum class Kind { CHATS, QUICK, USAGE }
}

@Composable
private fun cfgText(zh: String, en: String): String {
    val lang = LocalConfiguration.current.locales[0]?.language.orEmpty()
    return if (lang.startsWith("zh", ignoreCase = true)) zh else en
}

/** Ringed check indicator (`AppIcons.CheckBox` renders a clean circle outline + tick). */
@Composable
private fun RingCheckMark(selected: Boolean, enabled: Boolean = true) {
    if (!selected) return
    val tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    Icon(
        imageVector = AppIcons.CheckBox,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(20.dp),
    )
}

@Composable
private fun <T> SegmentedControl(
    header: String? = null,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    val isDark = ChatColors.isDark
    val trackColor = if (isDark) Color(0xFF23262E) else Color(0xFFECEAE4)
    val thumbColor = if (isDark) Color(0xFF323642) else Color.White

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
    ) {
        if (header != null) {
            Text(
                text = header,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.4.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f),
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 3.dp, bottom = 6.dp),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(trackColor)
                .border(0.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            options.forEach { (value, label) ->
                val isSelected = value == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .then(
                            if (isSelected) {
                                Modifier
                                    .shadow(1.5.dp, RoundedCornerShape(11.dp), clip = false)
                                    .background(thumbColor)
                            } else {
                                Modifier
                            },
                        )
                        .clickable { onSelect(value) }
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun LivePreviewSection(content: @Composable () -> Unit) {
    val isDark = ChatColors.isDark
    val trayBg = if (isDark) Color(0xFF1D1F25) else Color(0xFFEBE8E0)
    val widgetBg = if (isDark) Color(0xFF16181D) else Color(0xFFF3F1EC)
    val border = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFDDD8CC)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    ) {
        Text(
            text = cfgText("实时预览", "Live Preview"),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            modifier = Modifier.padding(start = 20.dp, bottom = 6.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(trayBg)
                .border(0.5.dp, border, RoundedCornerShape(22.dp))
                .padding(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(widgetBg)
                    .border(0.5.dp, border, RoundedCornerShape(18.dp))
                    .padding(12.dp),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun ChatsWidgetLivePreview(
    config: WidgetPrefs.ChatsConfig,
    folders: List<Pair<String, String>>,
    rows: List<WidgetChatsData.Row>,
) {
    val isDark = ChatColors.isDark
    val cardBg = if (isDark) Color(0xFF22252D) else Color.White
    val pillBg = if (isDark) Color(0xFF2A2E38) else Color.White
    val chipBg = if (isDark) Color(0x287AA7E8) else Color(0x163D6FB4)
    val accent = MaterialTheme.colorScheme.primary
    val textPrimary = if (isDark) Color(0xFFF3F4F6) else Color(0xFF1F2329)
    val textSecondary = if (isDark) Color(0xFFA0A6B2) else Color(0xFF6B7280)
    val divider = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFE7E2D8)

    val scopeChip = when (config.content) {
        WidgetChatsData.Content.UNFINISHED -> stringResource(R.string.widget_unfinished)
        WidgetChatsData.Content.PINNED -> stringResource(R.string.sessionlist_section_pinned)
        WidgetChatsData.Content.RECENT -> config.folderId?.let { id -> folders.firstOrNull { it.first == id }?.second }
            ?: cfgText("最近", "Recent")
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_app_launcher),
                contentDescription = null,
                modifier = Modifier
                    .size(18.dp)
                    .clip(RoundedCornerShape(5.dp)),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.app_name),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
            )
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(chipBg)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(
                    text = scopeChip,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.weight(1f))
            if (!config.barShown) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .border(0.5.dp, divider, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AppIcons.Add, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(cardBg)
                .border(0.5.dp, divider, RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            if (rows.isEmpty()) {
                val emptyRes = when (config.content) {
                    WidgetChatsData.Content.RECENT -> R.string.widget_empty
                    WidgetChatsData.Content.UNFINISHED -> R.string.widget_unfinished_empty
                    WidgetChatsData.Content.PINNED -> R.string.widget_pinned_empty
                }
                Text(
                    text = stringResource(emptyRes),
                    fontSize = 12.sp,
                    color = textSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                )
            } else {
                rows.forEachIndexed { idx, row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SessionCategoryBadge(
                            category = row.session.category,
                            boxSize = 30.dp,
                            iconSize = 17.dp,
                            cornerRadius = 9.dp,
                        )
                        Spacer(Modifier.width(9.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = row.session.title?.takeIf { it.isNotBlank() }
                                        ?: stringResource(R.string.new_chat),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                val tag = when {
                                    row.reason == WidgetChatsData.Reason.PENDING_ASK -> cfgText("待确认", "Waiting")
                                    row.reason == WidgetChatsData.Reason.INTERRUPTED ->
                                        stringResource(R.string.helper_status_interrupted)
                                    row.running -> cfgText("运行中", "Running")
                                    else -> null
                                }
                                if (tag != null) {
                                    Spacer(Modifier.width(6.dp))
                                    val tagColor = if (row.reason == WidgetChatsData.Reason.INTERRUPTED) {
                                        Color(0xFFD93025)
                                    } else {
                                        accent
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(tagColor.copy(alpha = 0.14f))
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                    ) {
                                        Text(tag, fontSize = 9.5.sp, color = tagColor, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                            val sub = row.session.lastMessage
                            if (!sub.isNullOrBlank()) {
                                Text(
                                    text = sub,
                                    fontSize = 11.sp,
                                    color = textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    if (idx != rows.lastIndex) {
                        HorizontalDivider(thickness = 0.5.dp, color = divider)
                    }
                }
            }
        }

        if (config.barShown) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .border(0.5.dp, divider, CircleShape)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(AppIcons.Add, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = cfgText("向 Minis 提问…", "Ask Minis…"),
                        fontSize = 11.5.sp,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                CircleActionBadge(icon = AppIcons.Mic, bg = pillBg, tint = textPrimary, border = divider)
                CircleActionBadge(icon = AppIcons.CameraAlt, bg = pillBg, tint = textPrimary, border = divider)
            }
        }
    }
}

@Composable
private fun QuickWidgetLivePreview(actions: Set<QuickAction>) {
    val isDark = ChatColors.isDark
    val pillBg = if (isDark) Color(0xFF2A2E38) else Color.White
    val textPrimary = if (isDark) Color(0xFFF3F4F6) else Color(0xFF1F2329)
    val textSecondary = if (isDark) Color(0xFFA0A6B2) else Color(0xFF6B7280)
    val divider = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFE7E2D8)

    if (QuickAction.NEW_CHAT in actions) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(pillBg)
                    .border(0.5.dp, divider, CircleShape)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_app_launcher),
                    contentDescription = null,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(6.dp)),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = cfgText("向 Minis 提问…", "Ask Minis…"),
                    fontSize = 12.5.sp,
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (QuickAction.VOICE in actions) {
                CircleActionBadge(icon = AppIcons.Mic, bg = pillBg, tint = textPrimary, border = divider, size = 40.dp)
            }
            if (QuickAction.CAMERA in actions) {
                CircleActionBadge(icon = AppIcons.CameraAlt, bg = pillBg, tint = textPrimary, border = divider, size = 40.dp)
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (QuickAction.VOICE in actions) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .border(0.5.dp, divider, CircleShape),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(AppIcons.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.widget_voice), fontSize = 12.5.sp, color = textPrimary, fontWeight = FontWeight.Medium)
                }
            }
            if (QuickAction.CAMERA in actions) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .border(0.5.dp, divider, CircleShape),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(AppIcons.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.widget_camera), fontSize = 12.5.sp, color = textPrimary, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun UsageWidgetLivePreview(
    config: WidgetPrefs.UsageConfig,
    providers: List<WidgetUsageStore.Provider>,
    snapshot: WidgetUsageStore.Snapshot?,
) {
    val context = LocalContext.current
    val isDark = ChatColors.isDark
    val cardBg = if (isDark) Color(0xFF22252D) else Color.White
    val neutralChipBg = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFE7E2D8)
    val accent = MaterialTheme.colorScheme.primary
    val trackColor = if (isDark) Color.White.copy(alpha = 0.12f) else accent.copy(alpha = 0.14f)
    val textPrimary = if (isDark) Color(0xFFF3F4F6) else Color(0xFF1F2329)
    val textSecondary = if (isDark) Color(0xFFA0A6B2) else Color(0xFF6B7280)
    val divider = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFE7E2D8)

    val provider = providers.firstOrNull { it.id == config.instanceId }

    if (!config.balance) {
        val figures = snapshot?.figures(config.instanceId) ?: WidgetUsageData.Figures.EMPTY
        val value = UsageDisplay.tokens(figures.of(config.period))
        val periodLabel = stringResource(
            when (config.period) {
                WidgetUsageData.Period.TODAY -> R.string.usage_range_today
                WidgetUsageData.Period.WEEK -> R.string.usage_range_7d
                WidgetUsageData.Period.MONTH -> R.string.usage_range_30d
            },
        )
        val deltaText = (figures.change(config.period) as? WidgetUsageData.Change.Value)?.let { v ->
            val arrow = when (v.direction) {
                WidgetUsageData.Direction.UP -> "↑"
                WidgetUsageData.Direction.DOWN -> "↓"
                WidgetUsageData.Direction.SAME -> "→"
            }
            val pct = if (v.capped) ">${WidgetUsageData.MAX_PERCENT}%" else "${v.percent}%"
            "$arrow $pct"
        } ?: "—"

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1.1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (provider != null) {
                        ProviderIcon(
                            type = provider.providerType ?: ProviderType.unsupported,
                            customIcon = provider.officialIconToken(),
                            size = 18.dp,
                            labelHint = provider.name,
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = provider?.name ?: stringResource(R.string.settings_token_usage),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(neutralChipBg)
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text(periodLabel, fontSize = 9.5.sp, color = textSecondary)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(value, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = textPrimary)
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(deltaText, fontSize = 10.sp, fontWeight = FontWeight.Medium, color = accent)
                }
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .weight(0.9f)
                    .height(78.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(cardBg)
                    .border(0.5.dp, divider, RoundedCornerShape(12.dp))
                    .padding(10.dp),
            ) {
                val buckets = figures.buckets7d.ifEmpty { List(7) { 0L } }
                val peak = max(buckets.maxOrNull() ?: 1L, 1L).toFloat()
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val count = buckets.size.coerceAtLeast(1)
                    val gap = size.width * 0.06f
                    val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(4f)
                    val corner = CornerRadius(barW * 0.32f, barW * 0.32f)
                    buckets.forEachIndexed { idx, v ->
                        val left = idx * (barW + gap)
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(left, 0f),
                            size = Size(barW, size.height),
                            cornerRadius = corner,
                        )
                        val barH = max(size.height * 0.12f, size.height * (v.coerceAtLeast(0L) / peak))
                        val barColor = if (idx == count - 1) accent else accent.copy(alpha = 0.42f)
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, size.height - barH),
                            size = Size(barW, barH),
                            cornerRadius = corner,
                        )
                    }
                }
            }
        }
    } else {
        val balance = config.instanceId?.let { snapshot?.balance(it) }
        val lines = config.instanceId?.let { snapshot?.poolLines(it) }.orEmpty()
        val chosen = WidgetUsageData.chosenLines(lines, config.items)
        val pick = chosen.firstOrNull()
        val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
        val words = remember(context) { QuotaResourceStrings(context) }

        fun levelColor(level: WidgetUsageData.BalanceLevel): Color = when (level) {
            WidgetUsageData.BalanceLevel.DANGER -> Color(0xFFD93025)
            WidgetUsageData.BalanceLevel.WARNING -> Color(0xFFD97706)
            WidgetUsageData.BalanceLevel.NORMAL -> accent
        }

        val figurePool = pick?.pool ?: balance?.pool
        val remainingText = if (balance != null && figurePool != null) {
            val rem: BigDecimal? = if (pick != null) pick.remaining else WidgetUsageData.remaining(balance)
            rem?.let { QuotaFormat.amount(it, figurePool.unit, locale, words) }
        } else {
            null
        }
        val fraction = if (pick != null) pick.fractionUsed else balance?.fractionUsed
        val valueText = remainingText ?: fraction?.let { "${(it * 100).roundToInt()}%" } ?: "—"
        val level = pick?.level ?: balance?.level ?: WidgetUsageData.BalanceLevel.NORMAL
        val chipText = pick?.let { WidgetUpdater.lineName(context, it, words) } ?: balance?.planName

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (provider != null) {
                    ProviderIcon(
                        type = provider.providerType ?: ProviderType.unsupported,
                        customIcon = provider.officialIconToken(),
                        size = 18.dp,
                        labelHint = provider.name,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = provider?.name ?: stringResource(R.string.quota_pool_balance),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (!chipText.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(neutralChipBg)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(chipText, fontSize = 9.5.sp, color = textSecondary, maxLines = 1)
                    }
                }
            }
            if (balance == null) {
                Text(
                    text = cfgText("请在下方选择已加载额度的服务商", "Choose a provider with balance below"),
                    fontSize = 12.sp,
                    color = textSecondary,
                )
            } else {
                val others = if (pick != null) chosen.drop(1) else lines.filterNot { WidgetUsageData.isHeadline(it, balance) }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = valueText,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (level == WidgetUsageData.BalanceLevel.NORMAL) textPrimary else levelColor(level),
                        )
                        val resets = (pick?.resetsAt ?: balance.resetsAt)?.let {
                            stringResource(R.string.quota_resets, QuotaText.relative(context, it))
                        }
                        if (resets != null) {
                            Text(resets, fontSize = 10.5.sp, color = textSecondary)
                        }
                    }
                    if (others.isNotEmpty()) {
                        Spacer(Modifier.width(10.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(cardBg)
                                .border(0.5.dp, divider, RoundedCornerShape(12.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            others.take(2).forEach { line ->
                                val f = line.fractionUsed
                                val fig = f?.let { "${(it * 100).roundToInt()}%" } ?: "—"
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = WidgetUpdater.lineName(context, line, words),
                                        fontSize = 10.sp,
                                        color = textSecondary,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = fig,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = levelColor(line.level),
                                    )
                                }
                                if (f != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.5.dp)
                                            .clip(CircleShape)
                                            .background(trackColor),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(f.toFloat().coerceIn(0.04f, 1f))
                                                .fillMaxHeight()
                                                .clip(CircleShape)
                                                .background(levelColor(line.level)),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (fraction != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(trackColor),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction.toFloat().coerceIn(0.03f, 1f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(levelColor(level)),
                        )
                    }
                }
            }
        }
    }
}

private fun WidgetUsageStore.Provider.officialIconToken(): String? =
    customIcon ?: WidgetProviderIcons.officialBuiltinToken(vendor, providerType)

@Composable
private fun CircleActionBadge(
    icon: ImageVector,
    bg: Color,
    tint: Color,
    border: Color,
    size: androidx.compose.ui.unit.Dp = 34.dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(0.5.dp, border, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun QuickOptions(
    actions: Set<QuickAction>,
    onChange: (Set<QuickAction>) -> Unit,
) {
    SettingsSection(
        header = cfgText("操作按钮（至少保留 1 项）", "Action Buttons (keep at least 1)"),
        footer = cfgText(
            "开启「提问胶囊」且带其它功能时，主入口自动呈圆润胶囊条，副功能呈紧凑圆形按钮；关闭提问胶囊后仅留 1~2 项时按钮均分展开。",
            "With Ask Pill enabled alongside other buttons, the main entry forms an Ask pill paired with circular buttons.",
        ),
    ) {
        QuickAction.entries.forEachIndexed { index, action ->
            val (title, icon) = when (action) {
                QuickAction.NEW_CHAT -> cfgText("提问胶囊（新对话）", stringResource(R.string.new_chat)) to AppIcons.ChatBubbleOutline
                QuickAction.VOICE -> stringResource(R.string.widget_voice) to AppIcons.Mic
                QuickAction.CAMERA -> stringResource(R.string.widget_camera) to AppIcons.CameraAlt
            }
            SettingsSwitchRow(
                title = title,
                icon = icon,
                checked = action in actions,
                enabled = !(action in actions && actions.size == 1),
                onCheckedChange = { on -> onChange(if (on) actions + action else actions - action) },
                showDivider = index != QuickAction.entries.lastIndex,
            )
        }
    }
}

@Composable
private fun ChoiceRow(
    title: String,
    selected: Boolean,
    showDivider: Boolean,
    enabled: Boolean = true,
    subtitle: String? = null,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    SettingsRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        iconColor = if (enabled) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
        onClick = if (enabled) onClick else null,
        showChevron = false,
        showDivider = showDivider,
        titleColor = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        trailing = { RingCheckMark(selected = selected, enabled = enabled) },
    )
}

@Composable
private fun ProviderChoiceRow(
    provider: WidgetUsageStore.Provider,
    selected: Boolean,
    showDivider: Boolean,
    enabled: Boolean = true,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                ProviderIcon(
                    type = provider.providerType ?: ProviderType.unsupported,
                    customIcon = provider.officialIconToken(),
                    size = 24.dp,
                    labelHint = provider.name,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = provider.name,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            RingCheckMark(selected = selected, enabled = enabled)
        }
        if (showDivider) {
            SettingsHairline(startInset = 48.dp)
        }
    }
}

/**
 * [FEAT-WIDGET-V2-ANDROID] Chats: segmented content selector + compact scope dropdown pill & bar switch.
 */
@Composable
private fun ChatsOptions(
    config: WidgetPrefs.ChatsConfig,
    folders: List<Pair<String, String>>,
    onChange: (WidgetPrefs.ChatsConfig) -> Unit,
) {
    SegmentedControl(
        header = cfgText("内容筛选", "Content"),
        options = listOf(
            WidgetChatsData.Content.RECENT to stringResource(R.string.recent_section_title),
            WidgetChatsData.Content.UNFINISHED to stringResource(R.string.widget_unfinished),
            WidgetChatsData.Content.PINNED to stringResource(R.string.sessionlist_section_pinned),
        ),
        selected = config.content,
        onSelect = { content ->
            onChange(config.copy(content = content, folderId = config.folderId.takeIf { content == WidgetChatsData.Content.RECENT }))
        },
    )

    val showScope = config.content == WidgetChatsData.Content.RECENT && folders.isNotEmpty()
    val currentFolderId = config.folderId?.takeIf { id -> folders.any { it.first == id } }
    val currentScopeLabel = currentFolderId?.let { id -> folders.firstOrNull { it.first == id }?.second }
        ?: stringResource(R.string.widget_all_chats)

    SettingsSection(
        header = cfgText("范围与工具栏", "Scope & Toolbar"),
        footer = if (folders.isNotEmpty()) {
            cfgText(
                "支持按全部或特定分组筛选最近对话；切到「未完成 / 置顶」时自动隐藏范围行。",
                "Filter recent chats by group, or keep All Chats. Hidden for Unfinished and Pinned.",
            )
        } else {
            null
        },
    ) {
        if (showScope) {
            var scopeMenuExpanded by remember { mutableStateOf(false) }
            val accent = MaterialTheme.colorScheme.primary
            val pillColor = accent.copy(alpha = 0.12f)

            SettingsRow(
                title = cfgText("对话范围", "Chat Scope"),
                icon = AppIcons.Folder,
                onClick = { scopeMenuExpanded = true },
                showChevron = false,
                showDivider = true,
                trailing = {
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(pillColor)
                                .clickable { scopeMenuExpanded = true }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = currentScopeLabel,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 140.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = if (scopeMenuExpanded) AppIcons.KeyboardArrowUp else AppIcons.KeyboardArrowDown,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(15.dp),
                            )
                        }

                        DropdownMenu(
                            expanded = scopeMenuExpanded,
                            onDismissRequest = { scopeMenuExpanded = false },
                            modifier = Modifier.widthIn(min = 210.dp),
                        ) {
                            ScopeDropdownItem(
                                label = stringResource(R.string.widget_all_chats),
                                selected = currentFolderId == null,
                                categoryIcon = null,
                                onClick = {
                                    scopeMenuExpanded = false
                                    onChange(config.copy(folderId = null))
                                },
                            )
                            SettingsHairline(startInset = 12.dp)
                            folders.forEachIndexed { idx, (id, name) ->
                                val cat = when {
                                    name.contains("开发") || name.contains("代码") || name.contains("code", true) -> "code"
                                    name.contains("总结") || name.contains("笔记") || name.contains("note", true) -> "note"
                                    name.contains("翻译") || name.contains("translate", true) -> "translate"
                                    else -> when (idx % 3) {
                                        0 -> "code"
                                        1 -> "chat"
                                        else -> "note"
                                    }
                                }
                                ScopeDropdownItem(
                                    label = name,
                                    selected = currentFolderId == id,
                                    categoryIcon = cat,
                                    onClick = {
                                        scopeMenuExpanded = false
                                        onChange(config.copy(folderId = id))
                                    },
                                )
                            }
                        }
                    }
                },
            )
        }

        SettingsSwitchRow(
            title = cfgText("底部提问栏", stringResource(R.string.widget_quick_name)),
            icon = AppIcons.AddComment,
            checked = config.barShown,
            onCheckedChange = { onChange(config.copy(barShown = it)) },
            showDivider = false,
        )
    }
}

@Composable
private fun ScopeDropdownItem(
    label: String,
    selected: Boolean,
    categoryIcon: String?,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val bg = if (selected) accent.copy(alpha = 0.12f) else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (categoryIcon == null) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(AppIcons.List, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
            }
        } else {
            SessionCategoryBadge(
                category = categoryIcon,
                boxSize = 26.dp,
                iconSize = 15.dp,
                cornerRadius = 8.dp,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(8.dp))
        RingCheckMark(selected = selected)
    }
}

/**
 * [FEAT-WIDGET-V1.5-ANDROID] Usage & Balance: segmented mode selector + official provider icons.
 */
@Composable
private fun UsageOptions(
    config: WidgetPrefs.UsageConfig,
    providers: List<WidgetUsageStore.Provider>,
    withBalance: Set<String>,
    onChange: (WidgetPrefs.UsageConfig) -> Unit,
    itemsOf: (instanceId: String) -> List<Pair<String, String>> = { emptyList() },
) {
    SegmentedControl(
        header = cfgText("展示内容", "Display Mode"),
        options = listOf(
            false to stringResource(R.string.settings_token_usage),
            true to stringResource(R.string.quota_pool_balance),
        ),
        selected = config.balance,
        onSelect = { balance ->
            if (!balance) {
                onChange(config.copy(balance = false))
            } else {
                onChange(config.copy(balance = true, instanceId = config.instanceId?.takeIf { it in withBalance }))
            }
        },
    )

    if (!config.balance) {
        SegmentedControl(
            header = cfgText("统计周期", "Time Period"),
            options = listOf(
                WidgetUsageData.Period.TODAY to stringResource(R.string.usage_range_today),
                WidgetUsageData.Period.WEEK to stringResource(R.string.usage_range_7d),
                WidgetUsageData.Period.MONTH to stringResource(R.string.usage_range_30d),
            ),
            selected = config.period,
            onSelect = { onChange(config.copy(period = it)) },
        )

        SettingsSection(header = stringResource(R.string.model_entry_provider)) {
            ChoiceRow(
                title = stringResource(R.string.widget_usage_all_providers),
                selected = config.instanceId == null,
                showDivider = providers.isNotEmpty(),
                icon = AppIcons.Apps,
            ) { onChange(config.copy(instanceId = null)) }
            providers.forEachIndexed { index, p ->
                ProviderChoiceRow(
                    provider = p,
                    selected = config.instanceId == p.id,
                    showDivider = index != providers.lastIndex,
                ) { onChange(config.copy(instanceId = p.id)) }
            }
        }
    } else {
        SettingsSection(
            header = stringResource(R.string.model_entry_provider),
            footer = stringResource(R.string.widget_usage_no_balance_hint),
        ) {
            val ordered = providers.sortedBy { it.id !in withBalance }
            if (ordered.isEmpty()) {
                ChoiceRow(
                    title = stringResource(R.string.widget_usage_no_balance),
                    selected = false,
                    showDivider = false,
                    enabled = false,
                ) {}
            }
            ordered.forEachIndexed { index, p ->
                val has = p.id in withBalance
                ProviderChoiceRow(
                    provider = p,
                    subtitle = if (has) null else stringResource(R.string.widget_usage_no_balance),
                    selected = has && config.instanceId == p.id,
                    showDivider = index != ordered.lastIndex,
                    enabled = has,
                ) {
                    onChange(config.copy(instanceId = p.id, items = if (p.id == config.instanceId) config.items else emptyList()))
                }
            }
        }
        val items = config.instanceId?.takeIf { it in withBalance }?.let(itemsOf).orEmpty()
        if (items.size > 1) {
            SettingsSection(
                header = stringResource(R.string.widget_usage_items),
                footer = stringResource(R.string.widget_usage_items_hint),
            ) {
                items.forEachIndexed { index, (id, name) ->
                    val place = config.items.indexOf(id)
                    SettingsSwitchRow(
                        title = if (place >= 0) "${place + 1}. $name" else name,
                        checked = place >= 0,
                        onCheckedChange = { onChange(config.copy(items = WidgetUsageData.toggledItem(config.items, id))) },
                        showDivider = index != items.lastIndex,
                    )
                }
            }
        }
    }
}
