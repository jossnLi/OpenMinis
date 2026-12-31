package com.openminis.app.ui.settings

import com.openminis.app.ui.chat.GLASS_BUTTON
import com.openminis.app.ui.chat.GLASS_COMPOSER
import com.openminis.app.ui.chat.GlassDevice
import com.openminis.app.ui.chat.GlassTier
import com.openminis.app.ui.chat.ThinkingShimmerCard
import com.openminis.app.ui.chat.chatBackdropSource
import com.openminis.app.ui.chat.chatGlass
import com.openminis.app.ui.chat.rememberChatBackdrop
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.GlobalWallpaperBackdrop
import com.openminis.app.ui.theme.GlobalWallpaperStore
import com.openminis.app.ui.theme.LiquidGlassConfig
import com.openminis.app.ui.theme.LiquidGlassStore
import com.openminis.app.ui.theme.LiquidGlassStyle
import com.openminis.app.ui.theme.MinisModalBottomSheet
import com.openminis.app.ui.theme.TypingIndicatorStyle
import com.openminis.app.ui.theme.TypingIndicatorStyleStore
import com.openminis.app.ui.theme.WallpaperPreset
import com.openminis.app.ui.theme.WallpaperArtworkLayer
import com.openminis.app.ui.theme.ios26LiquidGlass
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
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
    var showGlassFineTuneSheet by remember { mutableStateOf(false) }
    val agslReady = remember {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && GlassDevice.tier == GlassTier.REFRACTION
    }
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

        // -- 液态玻璃质感控制台 --
        val selectedGlassSegment = if (!liquidGlassConfig.enabled) {
            0
        } else {
            when (liquidGlassConfig.style) {
                LiquidGlassStyle.TINTED -> 1
                LiquidGlassStyle.LIQUID -> 2
                LiquidGlassStyle.CLEAR -> 3
            }
        }
        SettingsSection(
            header = "液态玻璃质感",
            footer = "“通透”与“棱镜”采用 iOS 26 低白膜配方，让顶栏、弹窗、对话框与输入胶囊都呈现真实流体折射。",
        ) {
            LiquidGlassInteractiveStage(
                config = liquidGlassConfig,
                agslReady = agslReady,
            )

            SettingsSwitchRow(
                title = "启用液态玻璃",
                subtitle = "悬浮输入栏、顶栏与弹窗呈现真实水滴折射",
                checked = liquidGlassConfig.enabled,
                onCheckedChange = { LiquidGlassStore.setEnabled(context, it) },
                icon = AppIcons.LiquidGlass,
                iconColor = inkIcon,
                showDivider = true,
            )

            SettingsSegmented(
                items = listOf("关闭", "轻雾", "通透", "棱镜"),
                selectedIndex = selectedGlassSegment,
                onSelect = { idx ->
                    when (idx) {
                        0 -> LiquidGlassStore.setEnabled(context, false)
                        1 -> LiquidGlassStore.setStyle(context, LiquidGlassStyle.TINTED)
                        2 -> LiquidGlassStore.setStyle(context, LiquidGlassStyle.LIQUID)
                        3 -> LiquidGlassStore.setStyle(context, LiquidGlassStyle.CLEAR)
                    }
                },
            )

            if (liquidGlassConfig.enabled) {
                SectionHairline(inset = 16.dp)
                SettingsRow(
                    title = "光学效果微调",
                    subtitle = "折射强度、模糊度与可读性保护",
                    icon = AppIcons.Tune,
                    iconColor = inkIcon,
                    onClick = { showGlassFineTuneSheet = true },
                    showDivider = false,
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "${liquidGlassConfig.lensStrengthDp.roundToInt()}dp · ${if (liquidGlassConfig.chromaticEnabled) "色散" else "晶透"}",
                                fontSize = 12.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            )
                            Icon(
                                imageVector = AppIcons.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.68f))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = if (wallpaperConfig.isActive) "已应用 · ${wallpaperConfig.preset.labelZh}" else "经典纸感 · 未开启壁纸",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (wallpaperConfig.isActive) {
                            Text(
                                text = "恢复默认",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFC85A32),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                                    .clickable { GlobalWallpaperStore.resetDefaults(context) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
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

    if (showGlassFineTuneSheet) {
        LiquidGlassFineTuneSheet(
            config = liquidGlassConfig,
            agslReady = agslReady,
            onDismiss = { showGlassFineTuneSheet = false },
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

private data class GlassStageBase(
    val id: Int,
    val bgTop: Color,
    val bgBottom: Color,
    val accentGlow: Color,
    val dark: Boolean,
)

private val GLASS_STAGE_BASES = listOf(
    GlassStageBase(
        id = 0,
        bgTop = Color(0xFF0E1117),
        bgBottom = Color(0xFF171E2E),
        accentGlow = Color(0xFF28B598),
        dark = true,
    ),
    GlassStageBase(
        id = 1,
        bgTop = Color(0xFFF6F4EE),
        bgBottom = Color(0xFFECE6DA),
        accentGlow = Color(0xFFD97757),
        dark = false,
    ),
    GlassStageBase(
        id = 2,
        bgTop = Color(0xFFEAF3FA),
        bgBottom = Color(0xFFDDEBF7),
        accentGlow = Color(0xFF4D6BFE),
        dark = false,
    ),
    GlassStageBase(
        id = 3,
        bgTop = Color(0xFFFAF0EC),
        bgBottom = Color(0xFFF2DFD6),
        accentGlow = Color(0xFFC85A32),
        dark = false,
    ),
)

/**
 * 统一光学实景舞台：还原 OpenMinis 真实对话气泡与悬浮水晶输入胶囊，
 * 底部高亮参照卡片半穿过玻璃胶囊下沿，直观展现 API 33+ 凹凸凸镜弯折与 RGB 色散；支持拖动微移。
 */
@Composable
private fun LiquidGlassInteractiveStage(
    config: LiquidGlassConfig,
    agslReady: Boolean,
) {
    var baseIdx by remember { mutableIntStateOf(0) }
    val base = GLASS_STAGE_BASES[baseIdx]
    val stageBackdrop = rememberChatBackdrop()
    var dragShiftY by remember { mutableFloatStateOf(0f) }
    val animatedShiftY by animateFloatAsState(
        targetValue = dragShiftY,
        label = "glassStageShift",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
            // 舞台外框：启用液态玻璃时移除周边细灰框线，保持自然无界融合
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.verticalGradient(listOf(base.bgTop, base.bgBottom)))
                    .then(
                        if (!config.enabled) {
                            Modifier.border(
                                width = 0.75.dp,
                                color = if (base.dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(18.dp),
                            )
                        } else {
                            Modifier
                        },
                    )
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { _, dragAmount ->
                        dragShiftY = (dragShiftY + dragAmount * 0.15f).coerceIn(-16f, 16f)
                    }
                },
        ) {
            // 舞台背板层：由 chatBackdropSource 实时采集，供悬浮输入胶囊实时折射
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .chatBackdropSource(stageBackdrop)
                    .background(Brush.verticalGradient(listOf(base.bgTop, base.bgBottom)))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                // 上半部用户气泡与 Minis 简答
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset { IntOffset(0, animatedShiftY.roundToInt()) },
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.End)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (base.dark) Color(0xFF232938) else Color.White)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "帮我整理一份结构设计对比",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (base.dark) Color(0xFFF2EFE7) else Color(0xFF26241F),
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.BrandClaude,
                            contentDescription = null,
                            tint = Color.Unspecified,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Minis",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (base.dark) Color(0xFFEAE6DD) else Color(0xFF1E1C18),
                        )
                    }

                    // 高饱和参照卡片（穿过下方悬浮输入栏产生明显物理弯曲与边缘光弧）
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(74.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (base.dark) Color(0xFF182032) else Color(0xFFE3EAF6))
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(0.42f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF36B397), Color(0xFF4D6BFE), Color(0xFFEC4899)),
                                    ),
                                )
                                .padding(8.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                text = "Claude · UI Spec",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (base.dark) Color(0xFF263046) else Color.White)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = "tint = 0.22f // crystal",
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = if (base.dark) Color(0xFF93C5FD) else Color(0xFF2353B8),
                                maxLines = 1,
                            )
                            Text(
                                text = "lens = ${config.lensStrengthDp.roundToInt()}dp // ${if (agslReady && config.chromaticEnabled) "rgb" else "rim"}",
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = if (base.dark) Color(0xFF6EE7B7) else Color(0xFF059669),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // 前景真实悬浮 iOS 26 液态玻璃输入胶囊（无四格伪导航栏！）
            val composerShape = RoundedCornerShape(28.dp)
            val barModifier = if (config.enabled) {
                if (stageBackdrop != null) {
                    Modifier.chatGlass(
                        backdrop = stageBackdrop,
                        shape = composerShape,
                        style = GLASS_COMPOSER,
                        floor = base.bgBottom,
                        tintColor = Color.White,
                        tintAlpha = if (base.dark) 0.24f else 0.22f,
                    )
                } else {
                    Modifier.ios26LiquidGlass(
                        shape = composerShape,
                        style = config.style,
                        elevation = 8.dp,
                        cornerRadiusHint = 28.dp,
                        isDark = base.dark,
                        chromatic = config.chromaticEnabled,
                        readabilityGuard = false,
                    )
                }
            } else {
                Modifier
                    .clip(composerShape)
                    .background(if (base.dark) Color(0xFF1A1E28) else Color.White)
                    .border(
                        0.75.dp,
                        if (base.dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
                        composerShape,
                    )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .fillMaxWidth()
                    .height(54.dp)
                    .then(barModifier)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                // + 按钮局部柔底托底
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (base.dark) Color(0xFF141822).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.78f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        AppIcons.Add,
                        contentDescription = null,
                        tint = if (base.dark) Color(0xFFF2EFE7) else Color(0xFF1E1C18),
                        modifier = Modifier.size(15.dp),
                    )
                }

                // 模型胶囊局部托底
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (base.dark) Color(0xFF141822).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.84f))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        AppIcons.BrandDeepSeek,
                        contentDescription = null,
                        tint = Color.Unspecified,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "DeepSeek-V4.1",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (base.dark) Color(0xFFF2EFE7) else Color(0xFF1D356A),
                        maxLines = 1,
                    )
                }

                Text(
                    text = "发消息给 Minis...",
                    fontSize = 11.sp,
                    color = if (base.dark) Color.White.copy(alpha = 0.90f) else Color(0xFF111827),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(if (base.dark) Color(0xFF141822).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.78f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        AppIcons.Mic,
                        contentDescription = null,
                        tint = if (base.dark) Color(0xFFF2EFE7) else Color(0xFF1F1D19),
                        modifier = Modifier.size(14.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (base.dark) Color.White else Color(0xFF1B1A16)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        AppIcons.ArrowUpward,
                        contentDescription = null,
                        tint = if (base.dark) Color(0xFF111216) else Color.White,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }

        // 背景基底快速切换行
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "背景基底",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GLASS_STAGE_BASES.forEachIndexed { idx, opt ->
                    val selected = idx == baseIdx
                    Box(
                        modifier = Modifier
                            .size(width = 32.dp, height = 24.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Brush.verticalGradient(listOf(opt.bgTop, opt.bgBottom)))
                            .border(
                                width = if (selected) 2.dp else 0.8.dp,
                                color = if (selected) Color(0xFFC85A32) else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(8.dp),
                            )
                            .clickable { baseIdx = idx },
                    )
                }
            }
        }
    }
}

/**
 * 渐进披露的「光学效果微调」液态玻璃底部抽屉：
 * 配备定制 4dp 细轨滑块与 18dp 悬浮白圆钮、光谱色散及可读性保护切换。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LiquidGlassFineTuneSheet(
    config: LiquidGlassConfig,
    agslReady: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val cardBg = if (isDark) Color(0xFF1F2430).copy(alpha = 0.88f) else Color.White.copy(alpha = 0.90f)

    MinisModalBottomSheet(
        onDismissRequest = onDismiss,
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.20f)),
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "光学效果微调",
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "恢复推荐",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                        .clickable {
                            LiquidGlassStore.setStyle(context, config.style)
                            LiquidGlassStore.setChromaticEnabled(context, true)
                            LiquidGlassStore.setReadabilityGuard(context, true)
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardBg),
            ) {
                LiquidGlassSlimSliderRow(
                    title = "边缘透镜折射强度",
                    valueText = "${config.lensStrengthDp.roundToInt()} dp",
                    value = config.lensStrengthDp,
                    valueRange = 8f..36f,
                    onValueChange = { LiquidGlassStore.setLensStrengthDp(context, it) },
                )
                SettingsHairline(startInset = 16.dp)
                LiquidGlassSlimSliderRow(
                    title = "玻璃内部透射柔化",
                    valueText = "${config.blurDp.roundToInt()} dp · ${
                        when {
                            config.blurDp <= 4f -> "水晶"
                            config.blurDp <= 10f -> "清透"
                            else -> "柔雾"
                        }
                    }",
                    value = config.blurDp,
                    valueRange = 0f..24f,
                    onValueChange = { LiquidGlassStore.setBlurDp(context, it) },
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardBg),
            ) {
                SettingsSwitchRow(
                    title = "边缘 RGB 光谱色散",
                    subtitle = if (agslReady) "悬浮输入栏、弹窗、顶栏弧边呈现三棱镜色散" else "在弧面边缘呈现双极光谱高光补偿",
                    checked = config.chromaticEnabled,
                    onCheckedChange = { LiquidGlassStore.setChromaticEnabled(context, it) },
                    icon = AppIcons.AutoAwesome,
                    iconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                    showDivider = true,
                )
                SettingsSwitchRow(
                    title = "内嵌控件可读性托底",
                    subtitle = "保持高透晶体外观同时确保按钮与文字清晰",
                    checked = config.readabilityGuard,
                    onCheckedChange = { LiquidGlassStore.setReadabilityGuard(context, it) },
                    icon = AppIcons.Tune,
                    iconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                    showDivider = false,
                )
            }
        }
    }
}

@Composable
private fun LiquidGlassSlimSliderRow(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    var trackWidthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val thumbSize = 18.dp
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    fun dispatchPosition(x: Float) {
        if (trackWidthPx <= 0) return
        val ratio = (x / trackWidthPx).coerceIn(0f, 1f)
        onValueChange(valueRange.start + span * ratio)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = valueText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFC85A32),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .onSizeChanged { trackWidthPx = it.width }
                .pointerInput(valueRange) {
                    detectTapGestures { offset -> dispatchPosition(offset.x) }
                }
                .pointerInput(valueRange) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        dispatchPosition(change.position.x)
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFC85A32)),
                )
            }
            val thumbPx = with(density) { thumbSize.toPx() }
            val offsetX = (fraction * (trackWidthPx - thumbPx).coerceAtLeast(0f)).roundToInt()
            Box(
                modifier = Modifier
                    .offset { IntOffset(offsetX, 0) }
                    .size(thumbSize)
                    .shadow(3.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(0.5.dp, Color.Black.copy(alpha = 0.08f), CircleShape),
            )
        }
    }
}
