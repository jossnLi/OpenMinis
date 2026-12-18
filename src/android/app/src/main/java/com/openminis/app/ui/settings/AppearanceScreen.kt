package com.openminis.app.ui.settings

import com.openminis.app.ui.chat.ThinkingShimmerCard
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.GlobalWallpaperBackdrop
import com.openminis.app.ui.theme.GlobalWallpaperStore
import com.openminis.app.ui.theme.LiquidGlassStore
import com.openminis.app.ui.theme.LiquidGlassStyle
import com.openminis.app.ui.theme.TypingIndicatorStyle
import com.openminis.app.ui.theme.TypingIndicatorStyleStore
import com.openminis.app.ui.theme.WallpaperPreset
import com.openminis.app.ui.theme.WallpaperArtworkLayer
import com.openminis.app.ui.theme.ios26LiquidGlass
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.openminis.app.R
import com.openminis.app.data.repository.AppIconRepository

import android.content.Context
import android.content.SharedPreferences
import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import kotlin.math.roundToInt

// -- Preference Keys --
const val PREF_APPEARANCE = "appearance_prefs"
const val KEY_THEME_MODE = "theme_mode"            // 0=System, 1=Light, 2=Dark
const val KEY_LAUNCH_SESSION = "launch_session"    // 0=Auto, 1=LastSession, 2=NewChat, 3=Home
// iOS-aligned key names — match `@AppStorage("returnKeyBehavior")` and
// `@AppStorage("keepScreenAwakeDuringTasks")` in ContentView.swift so
// future cross-platform sync (if it ever lands) reads the same values.
const val KEY_RETURN_KEY_BEHAVIOR = "returnKeyBehavior"  // Int 0=Newline (default), 1=Send
const val KEY_KEEP_SCREEN_AWAKE = "keepScreenAwakeDuringTasks"  // Boolean, default false
const val KEY_TOOL_PREVIEW = "tool_preview"        // Boolean, default true
/**
 * [T-port-fold-tools] Fold consecutive tool calls into one row.
 * [PAR-261022-05] Default ON on every platform; a stored choice is kept.
 */
const val KEY_FOLD_TOOLS = "fold_consecutive_tools" // Boolean, default true
const val FOLD_TOOLS_DEFAULT = true
// [T-keyboard-auto-pop default flip] Default ON — most users want the
// composer ready for a follow-up immediately after the model finishes.
// Key name mirrors iOS `@AppStorage("chat.autoFocusAfterReply")` so a
// future cross-platform sync reads the same pref.
const val KEY_AUTO_FOCUS_AFTER_REPLY = "chat.autoFocusAfterReply"  // Boolean, default true
// T-chat-title-pill: shows a sticky session-title pill above the chat list
// while the user scrolls back through history. Cross-platform key name
// (matches iOS @AppStorage("appearance.show_chat_title")) so future config
// sync reads the same value.
const val KEY_SHOW_CHAT_TITLE = "appearance.show_chat_title"  // Boolean, default true
const val KEY_GLASS_STYLE = "appearance.glass_style"
// [T-thinking-auto-expand-toggle] When true (default, historical behavior) a
// NEW streaming thinking block auto-expands while the model reasons; when false
// it stays collapsed until tapped. Key name mirrors iOS
// `@AppStorage("chat.autoExpandThinking")` so future config sync reads the same
// value. Read at block-mount time in ThinkingBlock.
const val KEY_AUTO_EXPAND_THINKING = "chat.autoExpandThinking"  // Boolean, default true
// [T-android-auto-grouping] When a chat's title is first generated, also file
// it into a matching EXISTING group. Rides the title-generation call — no
// second round-trip. Key name matches iOS `autoGroupingEnabled` so a future
// config sync reads the same value.
//
// Default ON (both platforms, per product decision 2026-08-16). iOS originally
// shipped this opt-in on the reasoning that it "moves user data without being
// asked"; that concern is bounded here because the feature only ever files a
// chat into a group the user already created, only when the model is confident,
// only once per chat, and never over a hand-filed session (setFolderIfUnfiled).
const val KEY_AUTO_GROUPING = "autoGroupingEnabled"  // Boolean, default true
const val KEY_SHOW_RECENT_SECTION = "appearance.show_recent_section"  // Boolean, default true
const val KEY_FONT_CHAT_INPUT = "font_chat_input"  // Int scale level -2..3
const val KEY_FONT_MESSAGE = "font_message"        // Int scale level -2..3
const val KEY_FONT_APP_BASE = "font_app_base"      // Int scale level -2..3
// "" = system, else a BCP-47 tag: "en", "zh", "zh-Hant", "ja", "ko", "fr",
// "de", "ru", "es". Region-qualified tags are stored in BCP-47 form so both
// LocaleList.forLanguageTags (API 33+) and LocaleWrap.parseLocale (pre-33)
// resolve them; every value here must also appear in res/xml/locales_config.xml
// or Android will not offer the language in system per-app settings.
const val KEY_LANGUAGE = "app_language"

/** True when Enter (without Shift) should send the message. iOS calls this
 *  `returnKeyBehavior == 1`. Default 0 = Enter inserts a newline (matches
 *  iOS shipping default + most desktop chat clients). */
fun returnKeySendsMessage(context: Context): Boolean =
    getAppearancePrefs(context).getInt(KEY_RETURN_KEY_BEHAVIOR, 0) == 1

fun keepScreenAwakeEnabled(context: Context): Boolean =
    getAppearancePrefs(context).getBoolean(KEY_KEEP_SCREEN_AWAKE, false)

/** [T-android-auto-grouping] Default ON — see [KEY_AUTO_GROUPING]. */
fun autoGroupingEnabled(context: Context): Boolean =
    getAppearancePrefs(context).getBoolean(KEY_AUTO_GROUPING, true)

/** Default ON — pill shows up on scroll for everyone unless explicitly disabled. */
fun showChatTitleEnabled(context: Context): Boolean =
    getAppearancePrefs(context).getBoolean(KEY_SHOW_CHAT_TITLE, true)

fun isShowRecentSection(context: Context): Boolean =
    getAppearancePrefs(context).getBoolean(KEY_SHOW_RECENT_SECTION, true)

/** [T-thinking-auto-expand-toggle] Default ON = historical behavior: a new
 *  streaming thinking block opens expanded. Off = it stays collapsed until the
 *  user taps it. */
fun autoExpandThinkingEnabled(context: Context): Boolean =
    getAppearancePrefs(context).getBoolean(KEY_AUTO_EXPAND_THINKING, true)

/** Font scale levels matching iOS: XS(-2) Small(-1) Default(0) Medium(1) Large(2) XL(3) */
/**
 * [T-android-app-icon-tile-max-width] Upper bound for one app-icon preview tile.
 *
 * Matches the 192px the preview bitmap is rasterized at — a launcher icon's
 * native size, and there is no higher-resolution source to draw from — so the
 * artwork is never asked to scale far past its own resolution. Without a cap the
 * weight(1f) tiles reached ~380dp on a tablet and the icons visibly blurred.
 */
private val APP_ICON_TILE_MAX_WIDTH = 192.dp

// [T-eu-locales] Slider labels are resources (they read "Default" in every
// language before); XS and XL are size codes, the same everywhere.
private val fontScaleLabelRes: List<Int?> = listOf(
    null, R.string.appearance_font_scale_small, R.string.common_default,
    R.string.appearance_font_scale_medium, R.string.appearance_font_scale_large, null,
)
private val fontScaleCodes = listOf("XS", "", "", "", "", "XL")
private val fontScaleValues = listOf(-2, -1, 0, 1, 2, 3)
private val fontScaleMultipliers = listOf(0.88f, 0.94f, 1.0f, 1.06f, 1.12f, 1.21f)

private data class LanguageOption(val code: String, val flag: String, val label: String)
// "System" label is resolved at call-site via stringResource so it follows
// the user's chosen UI language. The remaining entries are language self-names
// and stay as literals \u2014 Chinese is always "\u7B80\u4F53\u4E2D\u6587", regardless of UI locale.
private val languageOptions = listOf(
    LanguageOption("", "\uD83C\uDF10", ""),
    LanguageOption("en", "\uD83C\uDDFA\uD83C\uDDF8", "English"),
    LanguageOption("zh", "\uD83C\uDDE8\uD83C\uDDF3", "简体中文"),
    // zh-Hant: values-zh-rTW has carried a Traditional Chinese translation
    // all along, but the picker never listed it and locales_config.xml never
    // declared it, so those users could not select it at all. The tag is
    // BCP-47 on purpose \u2014 LocaleList.forLanguageTags and
    // LocaleWrap.parseLocale both resolve it to the zh-rTW resources,
    // whereas a bare "zh" would land on Simplified.
    // [T-android-zh-hant-flag] Flag is HK (\uD83C\uDDED\uD83C\uDDF0), matching
    // iOS ContentView's own zh-Hant entry.
    //
    // It was TW (\uD83C\uDDF9\uD83C\uDDFC), which rendered as an EMPTY BOX on a
    // Huawei MatePad \u2014 Chinese-market ROMs generally ship fonts with that
    // flag glyph withheld, so the row had no icon at all.
    //
    // HK is the same glyph iOS already uses for this row, so it is the smallest
    // change that also keeps the platforms aligned. If it turns out to be
    // withheld on the same devices, the answer is to drop the flag for this row
    // rather than hunt for a third region \u2014 a script is not a country.
    //
    // A region flag is a poor label for a script in any case (zh-Hant is used
    // in TW, HK and MO alike), but keeping the two platforms on the same glyph
    // beats inventing a third answer here.
    LanguageOption("zh-Hant", "\uD83C\uDDED\uD83C\uDDF0", "\u7E41\u9AD4\u4E2D\u6587"),
    LanguageOption("ja", "\uD83C\uDDEF\uD83C\uDDF5", "日本語"),
    LanguageOption("ko", "\uD83C\uDDF0\uD83C\uDDF7", "한국어"),
    LanguageOption("fr", "\uD83C\uDDEB\uD83C\uDDF7", "Français"),
    LanguageOption("de", "\uD83C\uDDE9\uD83C\uDDEA", "Deutsch"),
    // ru: flag \uD83C\uDDF7\uD83C\uDDFA (RU), self-name \u0420\u0443\u0441\u0441\u043A\u0438\u0439 (Russkiy)
    LanguageOption("ru", "\uD83C\uDDF7\uD83C\uDDFA", "\u0420\u0443\u0441\u0441\u043A\u0438\u0439"),
    // es: flag \uD83C\uDDEA\uD83C\uDDF8 (ES), self-name Espanol
    LanguageOption("es", "\uD83C\uDDEA\uD83C\uDDF8", "Espa\u00F1ol"),
    // id: flag \uD83C\uDDEE\uD83C\uDDE9 (ID), self-name Bahasa Indonesia.
    //
    // The tag is "id", but the resources live in res/values-in. Android's
    // resource resolver normalises Indonesian to the legacy code "in" at every
    // API level \u2014 a values-id directory is never consulted and the app would
    // silently fall back to English. Verified on Android 13 and 17 that "id"
    // resolves to values-in through both code paths this picker feeds:
    // LocaleList.forLanguageTags (API 33+, MainActivity) and new Locale(code)
    // (LocaleWrap, pre-33). Keep the tag modern here and the directory legacy.
    LanguageOption("id", "\uD83C\uDDEE\uD83C\uDDE9", "Bahasa Indonesia"),
    // ms: flag \uD83C\uDDF2\uD83C\uDDFE (MY), self-name Bahasa Melayu. No legacy-code caveat \u2014 the
    // tag and the directory (values-ms) agree, and Indonesian does not resolve
    // to it, so the two stay separate despite the shared vocabulary.
    LanguageOption("ms", "\uD83C\uDDF2\uD83C\uDDFE", "Bahasa Melayu"),
    // fil: flag \uD83C\uDDF5\uD83C\uDDED (PH), self-name Filipino. The tag is "fil", not "tl" \u2014 both
    // resolve to values-fil at runtime, but fil is the standardised national
    // language and the code CLDR and the Play Store use.
    LanguageOption("fil", "\uD83C\uDDF5\uD83C\uDDED", "Filipino"),
    // th: flag \uD83C\uDDF9\uD83C\uDDED (TH), self-name \u0E44\u0E17\u0E22. No naming caveat \u2014 values-th serves
    // both "th" and "th-TH".
    LanguageOption("th", "\uD83C\uDDF9\uD83C\uDDED", "\u0E44\u0E17\u0E22"),
    // tr: flag \uD83C\uDDF9\uD83C\uDDF7 (TR), self-name T\u00FCrk\u00E7e. Note the
    // dotted/dotless i \u2014 see LocaleAwareCase.uppercaseForDisplay for why the
    // section headers must not use a bare .uppercase() in this language.
    LanguageOption("tr", "\uD83C\uDDF9\uD83C\uDDF7", "T\u00FCrk\u00E7e"),
    // pl: flag \uD83C\uDDF5\uD83C\uDDF1 (PL), self-name Polski.
    LanguageOption("pl", "\uD83C\uDDF5\uD83C\uDDF1", "Polski"),
    // ro: flag \uD83C\uDDF7\uD83C\uDDF4 (RO), self-name Rom\u00E2n\u0103.
    LanguageOption("ro", "\uD83C\uDDF7\uD83C\uDDF4", "Rom\u00E2n\u0103"),
    // pt-BR: flag \uD83C\uDDE7\uD83C\uDDF7 (BR), self-name Portugu\u00EAs (Brasil). Region-qualified on
    // purpose \u2014 the resources live in values-pt-rBR and the wording is
    // Brazilian, so the tag should say so rather than claim generic "pt".
    LanguageOption("pt-BR", "\uD83C\uDDE7\uD83C\uDDF7", "Portugu\u00EAs (Brasil)"),
    // hr: flag \uD83C\uDDED\uD83C\uDDF7 (HR), self-name Hrvatski. Three CLDR plural
    // categories (one/few/other) and NO "many" \u2014 unlike Polish, so the
    // counts pl sends to `many` land on `other` here.
    LanguageOption("hr", "\uD83C\uDDED\uD83C\uDDF7", "Hrvatski"),
    // it: flag \uD83C\uDDEE\uD83C\uDDF9 (IT), self-name Italiano.
    LanguageOption("it", "\uD83C\uDDEE\uD83C\uDDF9", "Italiano"),
    // nl: flag \uD83C\uDDF3\uD83C\uDDF1 (NL), self-name Nederlands.
    LanguageOption("nl", "\uD83C\uDDF3\uD83C\uDDF1", "Nederlands"),
    // hu: flag \uD83C\uDDED\uD83C\uDDFA (HU), self-name Magyar.
    LanguageOption("hu", "\uD83C\uDDED\uD83C\uDDFA", "Magyar"),
    // cs: flag \uD83C\uDDE8\uD83C\uDDFF (CZ), self-name \u010Ce\u0161tina.
    LanguageOption("cs", "\uD83C\uDDE8\uD83C\uDDFF", "\u010Ce\u0161tina"),
    // fa: flag \uD83C\uDDEE\uD83C\uDDF7 (IR), self-name \u0641\u0627\u0631\u0633\u06CC (Farsi).
    // The app's only right-to-left language; its text is Persian but the
    // layout stays left-to-right - see LocaleWrap.forceLtr.
    LanguageOption("fa", "\uD83C\uDDEE\uD83C\uDDF7", "\u0641\u0627\u0631\u0633\u06CC"),
)

fun getAppearancePrefs(context: Context): SharedPreferences =
    context.getSharedPreferences(PREF_APPEARANCE, Context.MODE_PRIVATE)

fun getThemeMode(context: Context): Int =
    getAppearancePrefs(context).getInt(KEY_THEME_MODE, 0)

fun getFontScale(context: Context, key: String): Float =
    fontScaleForLevel(getAppearancePrefs(context).getInt(key, 0))

fun fontScaleForLevel(level: Int): Float {
    val idx = fontScaleValues.indexOf(level).coerceIn(0, fontScaleMultipliers.lastIndex)
    return fontScaleMultipliers[idx]
}

private data class LaunchRow(val label: String, val icon: ImageVector)

private data class IconOption(
    val variant: AppIconRepository.Variant,
    val titleRes: Int,
    val mipmapRes: Int,
)

@Composable
fun AppearanceScreen(
    onBack: () -> Unit,
    onThemeChanged: (Int) -> Unit = {},
) {
    val context = LocalContext.current
    val prefs = remember { getAppearancePrefs(context) }
    LaunchedEffect(Unit) {
        LiquidGlassStore.ensureLoaded(context)
        TypingIndicatorStyleStore.ensureLoaded(context)
        GlobalWallpaperStore.ensureLoaded(context)
    }
    val liquidGlassConfig by LiquidGlassStore.config.collectAsState()
    val typingIndicatorStyle by TypingIndicatorStyleStore.style.collectAsState()
    val wallpaperConfig by GlobalWallpaperStore.config.collectAsState()
    val wallpaperScope = rememberCoroutineScope()
    val wallpaperPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            wallpaperScope.launch {
                GlobalWallpaperStore.saveCustomImage(context, uri)
            }
        }
    }

    var themeMode by remember { mutableIntStateOf(prefs.getInt(KEY_THEME_MODE, 0)) }
    var launchSession by remember { mutableIntStateOf(prefs.getInt(KEY_LAUNCH_SESSION, 0)) }
    var returnKeyBehavior by remember { mutableIntStateOf(prefs.getInt(KEY_RETURN_KEY_BEHAVIOR, 0)) }
    var keepScreenAwake by remember { mutableStateOf(prefs.getBoolean(KEY_KEEP_SCREEN_AWAKE, false)) }
    var toolPreview by remember { mutableStateOf(prefs.getBoolean(KEY_TOOL_PREVIEW, true)) }
    var foldTools by remember { mutableStateOf(prefs.getBoolean(KEY_FOLD_TOOLS, FOLD_TOOLS_DEFAULT)) }
    var autoFocusAfterReply by remember { mutableStateOf(prefs.getBoolean(KEY_AUTO_FOCUS_AFTER_REPLY, true)) }
    var confirmBeforeStopping by remember {
        mutableStateOf(prefs.getBoolean(com.openminis.app.ui.chat.StopConfirmPolicy.SETTINGS_KEY, com.openminis.app.ui.chat.StopConfirmPolicy.DEFAULT_ENABLED))
    }
    var autoExpandThinking by remember { mutableStateOf(prefs.getBoolean(KEY_AUTO_EXPAND_THINKING, true)) }
    var showChatTitle by remember { mutableStateOf(prefs.getBoolean(KEY_SHOW_CHAT_TITLE, true)) }
    var autoGrouping by remember { mutableStateOf(prefs.getBoolean(KEY_AUTO_GROUPING, true)) }
    var showRecentSection by remember { mutableStateOf(prefs.getBoolean(KEY_SHOW_RECENT_SECTION, true)) }
    var chatInputLevel by remember { mutableIntStateOf(prefs.getInt(KEY_FONT_CHAT_INPUT, 0)) }
    var messageLevel by remember { mutableIntStateOf(prefs.getInt(KEY_FONT_MESSAGE, 0)) }
    var appBaseLevel by remember { mutableIntStateOf(prefs.getInt(KEY_FONT_APP_BASE, 0)) }
    var selectedLanguage by remember { mutableStateOf(prefs.getString(KEY_LANGUAGE, "") ?: "") }
    var selectedAppIcon by remember { mutableStateOf(AppIconRepository.current(context)) }

    val fontsModified = chatInputLevel != 0 || messageLevel != 0 || appBaseLevel != 0

    // [T-appearance-ink-icons] One ink for every glyph on the page; state is
    // carried by opacity (0.72 idle / 0.82 selected) instead of hue.
    val inkIcon = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)

    var showLanguageSheet by remember { mutableStateOf(false) }
    val currentLanguage = languageOptions.firstOrNull { it.code == selectedLanguage }
    val currentLanguageLabel = if (currentLanguage == null || currentLanguage.code.isEmpty()) {
        stringResource(R.string.appearance_theme_system)
    } else {
        currentLanguage.label
    }

    SettingsScaffold(title = stringResource(R.string.appearance_title), onBack = onBack) {

        // -- Theme + Language --
        // [T-appearance-segmented] Theme is a three-way MODE, not three
        // destinations, so it renders as a segmented control. Language stays a
        // row because it opens a picker sheet.
        SettingsSection(
            header = stringResource(R.string.appearance_section_theme),
            footer = stringResource(R.string.appearance_theme_footer),
        ) {
            SettingsSegmented(
                items = listOf(
                    stringResource(R.string.appearance_theme_system),
                    stringResource(R.string.appearance_theme_light),
                    stringResource(R.string.appearance_theme_dark),
                ),
                selectedIndex = themeMode,
                onSelect = {
                    themeMode = it
                    prefs.edit().putInt(KEY_THEME_MODE, it).apply()
                    onThemeChanged(it)
                },
            )
            SettingsRow(
                title = stringResource(R.string.appearance_language_row),
                icon = AppIcons.Public,
                iconColor = inkIcon,
                onClick = { showLanguageSheet = true },
                showDivider = false,
                trailing = {
                    Text(
                        text = currentLanguageLabel,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f),
                        maxLines = 1,
                    )
                },
            )
        }

        // -- iOS 26 Liquid Glass --
        SettingsSection(
            header = "iOS 26 液态玻璃",
            footer = "开启后将为聊天顶栏悬浮胶囊、输入栏与工具状态条提供光学折射高光边缘与高通透质感。",
        ) {
            // 实时效果预览舞台
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .height(112.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                            ),
                        ),
                    )
                    .border(
                        0.75.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        RoundedCornerShape(16.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 16.dp, top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFD96B43)),
                    )
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF4D6BFE)),
                    )
                    Text(
                        text = "背景透射与高光边缘",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 14.dp, bottom = 12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "对话气泡实时从下方穿过",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val previewShape = RoundedCornerShape(999.dp)
                val previewModifier = if (liquidGlassConfig.enabled) {
                    Modifier
                        .fillMaxWidth(0.86f)
                        .ios26LiquidGlass(
                            shape = previewShape,
                            style = liquidGlassConfig.style,
                            elevation = 8.dp,
                            cornerRadiusHint = 999.dp,
                        )
                } else {
                    Modifier
                        .fillMaxWidth(0.86f)
                        .clip(previewShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, previewShape)
                }
                Row(
                    modifier = previewModifier.padding(horizontal = 16.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Liquid Glass",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (liquidGlassConfig.enabled) "悬浮胶囊 · 边缘光学折射" else "已关闭 · 经典纸感卡片",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFFC85A32).copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = if (liquidGlassConfig.enabled) liquidGlassConfig.style.labelZh else "关闭",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFC85A32),
                        )
                    }
                }
            }

            SettingsSwitchRow(
                title = "开启液态玻璃（Liquid Glass）",
                checked = liquidGlassConfig.enabled,
                onCheckedChange = { LiquidGlassStore.setEnabled(context, it) },
                icon = AppIcons.LiquidGlass,
                iconColor = inkIcon,
                showDivider = liquidGlassConfig.enabled,
            )

            if (liquidGlassConfig.enabled) {
                SettingsSegmented(
                    items = LiquidGlassStyle.entries.map { it.labelZh },
                    selectedIndex = liquidGlassConfig.style.code,
                    onSelect = { idx ->
                        LiquidGlassStore.setStyle(context, LiquidGlassStyle.fromCode(idx))
                    },
                )
            }
        }

        // -- Pending Reply Indicator Style --
        SettingsSection(
            header = "待回复指示样式",
            footer = "${typingIndicatorStyle.labelZh}：${typingIndicatorStyle.subtitleZh}。",
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
                    .border(
                        0.75.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        RoundedCornerShape(16.dp),
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                ThinkingShimmerCard(
                    label = "Thinking...",
                    modelName = "Minis",
                    thinkingPreview = "正在深度梳理需求上下文，并规划最佳执行步骤...",
                    styleOverride = typingIndicatorStyle,
                )
            }

            SettingsSegmented(
                items = TypingIndicatorStyle.entries.map { it.shortLabelZh },
                selectedIndex = typingIndicatorStyle.code,
                onSelect = { idx ->
                    TypingIndicatorStyleStore.setStyle(context, TypingIndicatorStyle.fromCode(idx))
                },
            )
        }

        // -- Chat Wallpaper --
        SettingsSection(
            header = "对话背景壁纸",
            footer = "开启后仅在对话页面生效，并与液态玻璃材质与半透磨砂气泡联动。",
        ) {
            // 实时三层透射预览舞台
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .height(136.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .border(
                        0.75.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        RoundedCornerShape(17.dp),
                    ),
            ) {
                GlobalWallpaperBackdrop(
                    overrideConfig = wallpaperConfig,
                    modifier = Modifier.fillMaxSize(),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.End)
                            .clip(RoundedCornerShape(14.dp, 14.dp, 4.dp, 14.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "帮我整理一份架构对比",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.Start)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.58f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = if (wallpaperConfig.isActive) "已应用 · ${wallpaperConfig.preset.labelZh}" else "经典纸感 · 未开启壁纸",
                            fontSize = 10.5.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    val stageGlassModifier = if (liquidGlassConfig.enabled) {
                        Modifier
                            .fillMaxWidth()
                            .ios26LiquidGlass(
                                shape = RoundedCornerShape(999.dp),
                                style = liquidGlassConfig.style,
                                elevation = 4.dp,
                                cornerRadiusHint = 999.dp,
                            )
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
                    }
                    Row(
                        modifier = stageGlassModifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "液态玻璃悬浮栏透射效果",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                        )
                        Text(
                            text = if (wallpaperConfig.isActive) "恢复默认" else "预览",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFC85A32),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(enabled = wallpaperConfig.isActive) {
                                    GlobalWallpaperStore.resetDefaults(context)
                                }
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                }
            }

            // 5 格紧凑壁纸画廊
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                WallpaperPreset.entries.forEach { preset ->
                    val isSelected = wallpaperConfig.preset == preset
                    val hasCustom = !wallpaperConfig.customImagePath.isNullOrBlank()
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (preset == WallpaperPreset.CUSTOM) {
                                    wallpaperPickerLauncher.launch("image/*")
                                } else {
                                    GlobalWallpaperStore.setPreset(context, preset)
                                }
                            }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) Color(0xFFC85A32)
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(13.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            when (preset) {
                                WallpaperPreset.NONE -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.Cancel,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                WallpaperPreset.CUSTOM -> {
                                    if (hasCustom) {
                                        WallpaperArtworkLayer(
                                            preset = WallpaperPreset.CUSTOM,
                                            customImagePath = wallpaperConfig.customImagePath,
                                            isDark = isDarkTheme,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = AppIcons.AddPhotoAlternate,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    WallpaperArtworkLayer(
                                        preset = preset,
                                        customImagePath = null,
                                        isDark = isDarkTheme,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(4.dp)
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFC85A32)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(10.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = preset.labelZh,
                            fontSize = 10.5.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) Color(0xFFC85A32) else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }

            if (wallpaperConfig.isActive) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "背景模糊度",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${wallpaperConfig.blurDp} dp",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFC85A32),
                        )
                    }
                    Slider(
                        value = wallpaperConfig.blurDp.toFloat(),
                        onValueChange = { GlobalWallpaperStore.setBlurDp(context, it.toInt()) },
                        valueRange = 0f..28f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFFC85A32),
                            activeTrackColor = Color(0xFFC85A32),
                        ),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "可读性遮罩浓度",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${(wallpaperConfig.overlayAlpha * 100).toInt()}%",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFC85A32),
                        )
                    }
                    Slider(
                        value = wallpaperConfig.overlayAlpha,
                        onValueChange = { GlobalWallpaperStore.setOverlayAlpha(context, it) },
                        valueRange = 0f..0.88f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFFC85A32),
                            activeTrackColor = Color(0xFFC85A32),
                        ),
                    )
                }

                SettingsSwitchRow(
                    title = "深色模式自适应压暗",
                    checked = wallpaperConfig.darkDimEnabled,
                    onCheckedChange = { GlobalWallpaperStore.setDarkDimEnabled(context, it) },
                    icon = AppIcons.DarkMode,
                    iconColor = inkIcon,
                    showDivider = false,
                )
            }
        }

        // -- Launch Session --
        // Auto = Psychology (the app decides), Last = History, New = AddComment,
        // Home = Home. Icons are ink; the check mark carries the selection.
        SettingsSection(
            header = stringResource(R.string.appearance_section_launch),
            footer = stringResource(R.string.appearance_launch_footer),
        ) {
            val launchRows = listOf(
                LaunchRow(stringResource(R.string.appearance_launch_auto), AppIcons.Psychology),
                LaunchRow(stringResource(R.string.appearance_launch_last), AppIcons.History),
                LaunchRow(stringResource(R.string.appearance_launch_new), AppIcons.AddComment),
                LaunchRow(stringResource(R.string.appearance_launch_home), AppIcons.Home),
            )
            launchRows.forEachIndexed { idx, row ->
                SettingsChoiceRow(
                    title = row.label,
                    selected = launchSession == idx,
                    onSelect = {
                        launchSession = idx
                        prefs.edit().putInt(KEY_LAUNCH_SESSION, idx).apply()
                    },
                    leading = {
                        Icon(
                            row.icon,
                            contentDescription = null,
                            tint = inkIcon,
                            modifier = Modifier.size(22.dp),
                        )
                    },
                    showDivider = idx < launchRows.lastIndex,
                )
            }
        }

        // -- Input --
        // Return key is a two-way mode (segmented); auto-focus and stop-confirm
        // are behaviours, so they stay switches in the same card.
        SettingsSection(
            header = stringResource(R.string.appearance_section_input),
            footer = stringResource(R.string.appearance_return_key_footer),
        ) {
            SettingsSegmented(
                items = listOf(
                    stringResource(R.string.appearance_return_key_newline),
                    stringResource(R.string.appearance_return_key_send),
                ),
                selectedIndex = returnKeyBehavior,
                onSelect = {
                    returnKeyBehavior = it
                    prefs.edit().putInt(KEY_RETURN_KEY_BEHAVIOR, it).apply()
                },
            )
            SettingsSwitchRow(
                icon = AppIcons.TextFields,
                iconColor = inkIcon,
                title = stringResource(R.string.appearance_auto_focus_after_reply_title),
                subtitle = stringResource(R.string.appearance_auto_focus_after_reply_subtitle_short),
                checked = autoFocusAfterReply,
                onCheckedChange = {
                    autoFocusAfterReply = it
                    prefs.edit().putBoolean(KEY_AUTO_FOCUS_AFTER_REPLY, it).apply()
                },
                showDivider = true,
            )
            SettingsSwitchRow(
                icon = AppIcons.StopCircle,
                iconColor = inkIcon,
                title = stringResource(R.string.appearance_confirm_before_stopping_title),
                subtitle = stringResource(R.string.appearance_confirm_before_stopping_subtitle_short),
                checked = confirmBeforeStopping,
                onCheckedChange = {
                    confirmBeforeStopping = it
                    prefs.edit().putBoolean(com.openminis.app.ui.chat.StopConfirmPolicy.SETTINGS_KEY, it).apply()
                },
                showDivider = false,
            )
        }

        // -- Tools --
        SettingsSection(
            header = stringResource(R.string.appearance_section_tools),
            footer = stringResource(R.string.appearance_tool_group_footer),
        ) {
            SettingsSwitchRow(
                icon = AppIcons.Visibility,
                iconColor = inkIcon,
                title = stringResource(R.string.appearance_tool_preview_title),
                subtitle = stringResource(R.string.appearance_tool_preview_subtitle_short),
                checked = toolPreview,
                onCheckedChange = {
                    toolPreview = it
                    prefs.edit().putBoolean(KEY_TOOL_PREVIEW, it).apply()
                },
                showDivider = true,
            )
            SettingsSwitchRow(
                icon = AppIcons.UnfoldLess,
                iconColor = inkIcon,
                title = stringResource(R.string.tool_fold_setting_title),
                subtitle = stringResource(R.string.tool_fold_setting_subtitle_short),
                checked = foldTools,
                onCheckedChange = {
                    foldTools = it
                    prefs.edit().putBoolean(KEY_FOLD_TOOLS, it).apply()
                },
                showDivider = true,
            )
            SettingsSwitchRow(
                icon = AppIcons.Lightbulb,
                iconColor = inkIcon,
                title = stringResource(R.string.appearance_auto_expand_thinking_title),
                subtitle = stringResource(R.string.appearance_auto_expand_thinking_subtitle_short),
                checked = autoExpandThinking,
                onCheckedChange = {
                    autoExpandThinking = it
                    prefs.edit().putBoolean(KEY_AUTO_EXPAND_THINKING, it).apply()
                },
                showDivider = true,
            )
            // Kept from the old page: it governs tasks, so it belongs with the
            // tool switches rather than as a section of its own.
            SettingsSwitchRow(
                icon = AppIcons.ScreenLockPortrait,
                iconColor = inkIcon,
                title = stringResource(R.string.appearance_keep_awake_title),
                subtitle = stringResource(R.string.appearance_keep_awake_subtitle_short),
                checked = keepScreenAwake,
                onCheckedChange = {
                    keepScreenAwake = it
                    prefs.edit().putBoolean(KEY_KEEP_SCREEN_AWAKE, it).apply()
                },
                showDivider = false,
            )
        }

        // -- Session --
        SettingsSection(
            header = stringResource(R.string.appearance_section_session),
            footer = stringResource(R.string.appearance_session_group_footer),
        ) {
            SettingsSwitchRow(
                icon = AppIcons.PushPin,
                iconColor = inkIcon,
                title = stringResource(R.string.appearance_show_chat_title),
                subtitle = stringResource(R.string.appearance_show_chat_title_subtitle),
                checked = showChatTitle,
                onCheckedChange = {
                    showChatTitle = it
                    prefs.edit().putBoolean(KEY_SHOW_CHAT_TITLE, it).apply()
                },
                showDivider = true,
            )
            SettingsSwitchRow(
                icon = AppIcons.Folder,
                iconColor = inkIcon,
                title = stringResource(R.string.appearance_auto_grouping),
                subtitle = stringResource(R.string.appearance_auto_grouping_subtitle),
                checked = autoGrouping,
                onCheckedChange = {
                    autoGrouping = it
                    prefs.edit().putBoolean(KEY_AUTO_GROUPING, it).apply()
                },
                showDivider = true,
            )
            var hideWidgetContent by remember {
                mutableStateOf(com.openminis.app.widget.WidgetPrefs.hideContent(context))
            }
            SettingsSwitchRow(
                icon = AppIcons.VisibilityOff,
                iconColor = inkIcon,
                title = stringResource(R.string.widget_hide_content_title),
                subtitle = stringResource(R.string.widget_hide_content_footer),
                checked = hideWidgetContent,
                onCheckedChange = {
                    hideWidgetContent = it
                    com.openminis.app.widget.WidgetPrefs.setHideContent(context, it)
                    com.openminis.app.widget.WidgetRefresher.refreshNow(context)
                },
                showDivider = true,
            )
            SettingsSwitchRow(
                icon = AppIcons.Layers,
                iconColor = inkIcon,
                title = stringResource(R.string.floating_settings_title),
                subtitle = stringResource(R.string.floating_settings_desc),
                checked = com.openminis.app.ui.floating.FloatingStore.enabled,
                onCheckedChange = { com.openminis.app.ui.floating.FloatingStore.updateEnabled(it) },
                showDivider = true,
            )
            SettingsSwitchRow(
                icon = AppIcons.Schedule,
                iconColor = inkIcon,
                title = "首页显示最近对话（Recent）",
                subtitle = "在首页顶部展示未读、运行中及 12 小时内活跃的对话（最多 10 条）",
                checked = showRecentSection,
                onCheckedChange = {
                    showRecentSection = it
                    prefs.edit().putBoolean(KEY_SHOW_RECENT_SECTION, it).apply()
                },
                showDivider = false,
            )
        }

        // -- Font Size --
        // [T-appearance-font-preview] A live sample sits above the three rails
        // so the sliders stop being abstract numbers: the bubble re-renders at
        // the message scale on every change.
        SettingsSection(
            header = stringResource(R.string.appearance_section_font_size),
            footer = stringResource(R.string.appearance_font_size_footer),
        ) {
            FontSizePreview(messageLevel = messageLevel)
            SectionHairline(inset = 0.dp)
            FontScaleControl(
                label = stringResource(R.string.appearance_font_chat_input),
                level = chatInputLevel,
                onLevelChange = {
                    chatInputLevel = it
                    prefs.edit().putInt(KEY_FONT_CHAT_INPUT, it).apply()
                },
            )
            SectionHairline(inset = 12.dp)
            FontScaleControl(
                label = stringResource(R.string.appearance_font_message),
                level = messageLevel,
                onLevelChange = {
                    messageLevel = it
                    prefs.edit().putInt(KEY_FONT_MESSAGE, it).apply()
                },
            )
            SectionHairline(inset = 12.dp)
            FontScaleControl(
                label = stringResource(R.string.appearance_font_app_base),
                level = appBaseLevel,
                onLevelChange = {
                    appBaseLevel = it
                    prefs.edit().putInt(KEY_FONT_APP_BASE, it).apply()
                },
            )
            // [appearance-paper] The reset used to be a red text button sitting
            // inside the font card, one hairline under the last slider — the
            // page's only destructive action, hidden in the middle of the card.
            // It is the same centred red line on its own card that every other
            // settings page uses for "start over", and it only exists while
            // something is actually changed.
        }
        if (fontsModified) {
            SettingsSection {
                SettingsDestructiveRow(
                    title = stringResource(R.string.appearance_font_reset),
                    onClick = {
                        chatInputLevel = 0; messageLevel = 0; appBaseLevel = 0
                        prefs.edit()
                            .putInt(KEY_FONT_CHAT_INPUT, 0)
                            .putInt(KEY_FONT_MESSAGE, 0)
                            .putInt(KEY_FONT_APP_BASE, 0)
                            .apply()
                    },
                )
            }
        }

        // -- App Icon (T-android-dynamic-app-icon) --
        // Grid picker; the selected ring is drawn INSIDE the tile so it does not
        // double up with the artwork's own light edge.
        SettingsSection(
            header = stringResource(R.string.appearance_section_app_icon),
            footer = stringResource(R.string.appearance_app_icon_footer),
        ) {
            val iconOptions = listOf(
                IconOption(
                    AppIconRepository.Variant.Auto,
                    R.string.appearance_app_icon_auto,
                    R.mipmap.ic_launcher,
                ),
                IconOption(
                    AppIconRepository.Variant.ClassicLight,
                    R.string.appearance_app_icon_light,
                    R.mipmap.ic_launcher_classic_light,
                ),
                IconOption(
                    AppIconRepository.Variant.ClassicDark,
                    R.string.appearance_app_icon_dark,
                    R.mipmap.ic_launcher_classic_dark,
                ),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(
                    12.dp,
                    Alignment.CenterHorizontally,
                ),
            ) {
                for (option in iconOptions) {
                    val isSelected = selectedAppIcon == option.variant
                    val iconPainter: Painter = remember(option.mipmapRes) {
                        val drawable = ResourcesCompat.getDrawable(
                            context.resources,
                            option.mipmapRes,
                            context.theme,
                        )
                        if (drawable != null) {
                            BitmapPainter(
                                drawable.toBitmap(width = 192, height = 192).asImageBitmap()
                            )
                        } else {
                            BitmapPainter(
                                android.graphics.Bitmap
                                    .createBitmap(1, 1, android.graphics.Bitmap.Config.ARGB_8888)
                                    .asImageBitmap()
                            )
                        }
                    }
                    val tileShape = RoundedCornerShape(18.dp)
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .widthIn(max = APP_ICON_TILE_MAX_WIDTH)
                            .clickable {
                                if (selectedAppIcon != option.variant) {
                                    selectedAppIcon = option.variant
                                    AppIconRepository.apply(context, option.variant)
                                }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(tileShape),
                        ) {
                            Image(
                                painter = iconPainter,
                                contentDescription = null,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(tileShape),
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .border(
                                        width = if (isSelected) 2.dp else 0.5.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f)
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                        shape = tileShape,
                                    ),
                            )
                            if (isSelected) {
                                // [appearance-paper] The check sat on a hard
                                // `Color.White` disc — pure white, a shade no
                                // surface on this page uses, and the one patch
                                // of it that a dark-mode page would still show
                                // as white. It is the card colour now.
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(22.dp)
                                        .background(color = MaterialTheme.colorScheme.surface, shape = CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        AppIcons.CheckBox,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            stringResource(option.titleRes),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f)
                            },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showLanguageSheet) {
        LanguagePickerSheet(
            selectedCode = selectedLanguage,
            onDismiss = { showLanguageSheet = false },
            onPick = { lang ->
                selectedLanguage = lang.code
                prefs.edit().putString(KEY_LANGUAGE, lang.code).apply()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val lm = context.getSystemService(LocaleManager::class.java)
                    lm?.applicationLocales = if (lang.code.isEmpty()) {
                        LocaleList.getEmptyLocaleList()
                    } else {
                        LocaleList.forLanguageTags(lang.code)
                    }
                } else {
                    (context as? android.app.Activity)?.recreate()
                }
                showLanguageSheet = false
            },
        )
    }
}

// ─── Font-size block ───────────────────────────────────────────────────────────

/** Hairline used inside a SettingsSection card; [inset] matches the row rhythm
 *  (0 for full-bleed blocks, 12 for rows without a leading icon). */
@Composable
private fun SectionHairline(inset: Dp) = SettingsHairline(startInset = inset)

/**
 * [T-appearance-font-preview] Live sample bubble above the three rails.
 * It renders at the CURRENT message scale, so dragging a slider shows the
 * result instead of asking the user to imagine it.
 */
@Composable
private fun FontSizePreview(messageLevel: Int) {
    val scale = fontScaleForLevel(messageLevel)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.03f))
            .padding(horizontal = 9.dp, vertical = 9.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = stringResource(R.string.appearance_font_preview),
                fontSize = 10.5.sp,
                letterSpacing = 0.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
            Text(
                text = stringResource(R.string.appearance_font_hint),
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            )
        }
        Spacer(Modifier.height(7.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(
                    width = 0.5.dp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f),
                    shape = RoundedCornerShape(13.dp),
                )
                .padding(horizontal = 12.dp, vertical = 9.dp),
        ) {
            Text(
                text = stringResource(R.string.appearance_font_preview_sample),
                fontSize = (14.5f * scale).sp,
                lineHeight = (20f * scale).sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/**
 * One font-scale rail: label + percentage chip on top, then a six-stop track
 * with tick dots. Tapping a tick jumps to that stop (the old Material slider
 * gave no idea how many stops existed); dragging still works and snaps.
 */
@Composable
private fun FontScaleControl(
    label: String,
    level: Int,
    onLevelChange: (Int) -> Unit,
) {
    val idx = fontScaleValues.indexOf(level).coerceIn(0, fontScaleValues.lastIndex)
    val percent = (fontScaleForLevel(fontScaleValues[idx]) * 100).roundToInt()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 11.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                    .padding(horizontal = 6.dp, vertical = 2.5.dp),
            ) {
                Text(
                    text = "$percent%",
                    fontSize = 10.5.sp,
                    letterSpacing = 0.4.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.66f),
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "A",
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.width(18.dp),
            )
            FontScaleRail(
                index = idx,
                onIndexChange = { onLevelChange(fontScaleValues[it]) },
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 9.dp),
            )
            Text(
                text = "A",
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.width(22.dp),
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
private fun FontScaleRail(
    index: Int,
    onIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val stops = fontScaleValues.size
    val last = (stops - 1).coerceAtLeast(1)
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.085f)
    val fillColor = MaterialTheme.colorScheme.onSurface
    val tickColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.26f)
    val thumbFill = MaterialTheme.colorScheme.surfaceContainerHigh
    val thumbStroke = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val animated by animateFloatAsState(targetValue = index.toFloat(), label = "fontScaleRail")

    Box(modifier = modifier.height(28.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val pad = 10.dp.toPx()
                        val usable = (size.width - pad * 2).coerceAtLeast(1f)
                        val t = ((offset.x - pad) / usable).coerceIn(0f, 1f)
                        onIndexChange((t * last).roundToInt().coerceIn(0, last))
                    }
                }
                .pointerInput(Unit) {
                    var emitted = index
                    detectHorizontalDragGestures { change, _ ->
                        val pad = 10.dp.toPx()
                        val usable = (size.width - pad * 2).coerceAtLeast(1f)
                        val t = ((change.position.x - pad) / usable).coerceIn(0f, 1f)
                        val target = (t * last).roundToInt().coerceIn(0, last)
                        if (target != emitted) {
                            emitted = target
                            onIndexChange(target)
                        }
                    }
                },
        ) {
            val pad = 10.dp.toPx()
            val usable = (size.width - pad * 2).coerceAtLeast(1f)
            val cy = size.height / 2f
            val barH = 5.dp.toPx()
            val top = cy - barH / 2f
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(pad, top),
                size = Size(usable, barH),
                cornerRadius = CornerRadius(barH / 2f, barH / 2f),
            )
            val fraction = (animated / last).coerceIn(0f, 1f)
            if (fraction > 0f) {
                drawRoundRect(
                    color = fillColor,
                    topLeft = Offset(pad, top),
                    size = Size(usable * fraction, barH),
                    cornerRadius = CornerRadius(barH / 2f, barH / 2f),
                )
            }
            val dot = 1.5.dp.toPx()
            for (i in 1 until last) {
                drawCircle(
                    color = tickColor,
                    radius = dot,
                    center = Offset(pad + usable * i / last, cy),
                )
            }
            val cx = pad + usable * fraction
            drawCircle(color = thumbFill, radius = 10.dp.toPx(), center = Offset(cx, cy))
            drawCircle(
                color = thumbStroke,
                radius = 10.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 0.5.dp.toPx()),
            )
        }
    }
}

// ─── Language picker ──────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguagePickerSheet(
    selectedCode: String,
    onDismiss: () -> Unit,
    onPick: (LanguageOption) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val systemLabel = stringResource(R.string.appearance_theme_system)
    val filtered = languageOptions.filter { option ->
        if (query.isBlank()) return@filter true
        val name = if (option.code.isEmpty()) systemLabel else option.label
        name.contains(query, ignoreCase = true) || option.code.contains(query, ignoreCase = true)
    }

    com.openminis.app.ui.theme.MinisModalBottomSheet(
        onDismissRequest = onDismiss,
        fallbackContainerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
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
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.appearance_section_language),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.appearance_language_done),
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f))
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    AppIcons.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.appearance_language_search),
                            fontSize = 13.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        textStyle = TextStyle(
                            fontSize = 13.5.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
            ) {
                items(filtered) { option ->
                    val name = if (option.code.isEmpty()) systemLabel else option.label
                    val isSelected = option.code == selectedCode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(option) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = option.flag,
                            fontSize = 20.sp,
                            modifier = Modifier.width(30.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = name,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (isSelected) {
                            Icon(
                                AppIcons.CheckBox,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    SectionHairline(inset = 52.dp)
                }
            }
        }
    }
}
