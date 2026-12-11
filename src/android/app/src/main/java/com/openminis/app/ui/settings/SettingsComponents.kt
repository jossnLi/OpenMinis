package com.openminis.app.ui.settings

import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.GlobalWallpaperStore
import androidx.compose.foundation.background
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.openminis.app.R
import com.openminis.app.ui.components.SectionDesign
import com.openminis.app.i18n.uppercaseForDisplay

/**
 * Shared primitives for settings pages. Grouped-card layout matching the
 * approved settings mock (`settings-full-final-v7.png`):
 *
 *   top bar   56dp row, 24dp back arrow, 21sp/500 title
 *   section   14dp between groups; header 11.5sp, .6sp tracking, 20dp inset
 *   card      16dp margins, 13dp radius, 0.5dp hairline border, surface fill
 *   row       52dp min height, 9dp/12dp padding, 22dp glyph, 12dp gap,
 *             14.5sp title, 11.5sp subtitle, divider inset 46dp
 *
 * Every settings sub-page renders through these, so the numbers live here once.
 */

// ─── Scaffold ──────────────────────────────────────────────────────────────────

@Composable
fun SettingsScaffold(
    title: String,
    // [T-android-settings-ui-md3] #11 onBack is nullable so an EDIT screen can
    // suppress the back arrow and use an explicit Cancel/Save action pair.
    onBack: (() -> Unit)? = null,
    actions: @Composable (() -> Unit)? = null,
    // [T-android-modeldetail-savecancel-ios-parity] Optional custom navigation
    // slot (e.g. a leading Cancel text action). Falls back to the back arrow.
    navigation: @Composable (() -> Unit)? = null,
    // [T-android-modeldetail-savecancel-ios-parity] Center the title for
    // iOS-modal-style edit screens.
    centerTitle: Boolean = false,
    // [T-android-scaffold-title-slot] Optional rich title (brand mark plus a
    // second line) for entity pages; null keeps the plain 21sp title.
    titleContent: (@Composable () -> Unit)? = null,
    floatingActionButton: @Composable (() -> Unit)? = null,
    scrollable: Boolean = true,
    // [T-android-storage-usage-cache] Optional bottom action bar.
    bottomBar: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) { GlobalWallpaperStore.ensureLoaded(context) }
    val wallpaperConfig by GlobalWallpaperStore.config.collectAsState()
    Scaffold(
        topBar = {
            SettingsTopBar(
                title = title,
                onBack = onBack,
                navigation = navigation,
                actions = actions,
                centerTitle = centerTitle,
                titleContent = titleContent,
            )
        },
        floatingActionButton = { floatingActionButton?.invoke() },
        bottomBar = { bottomBar?.invoke() },
        containerColor = if (wallpaperConfig.isActive) Color.Transparent else MaterialTheme.colorScheme.background,
    ) { padding ->
        // T183: imePadding() shrinks the scroll container by the IME's height
        // while the keyboard is up, so Modifier.bringIntoView() has a meaningful
        // "above the keyboard" rect to scroll a focused TextField into.
        val baseMod = Modifier
            .fillMaxSize()
            .padding(padding)
            .imePadding()
        Column(
            modifier = if (scrollable) baseMod.verticalScroll(rememberScrollState()) else baseMod,
            content = content,
        )
    }
}

/**
 * One-row title bar: back arrow and title on the same 56dp line.
 *
 * Replaces TopAppBar, whose 64dp height and indented title slot matched neither
 * the mock nor the "arrow and title must share a row" requirement. The back box
 * is 40dp for the touch floor; the title is pulled 6dp into the box's empty
 * right half (and lifted 1.4dp, the CJK optical correction the mock applies), so
 * the arrow ink keeps its edge margin while the gap to the title stays ~11dp.
 */
@Composable
private fun SettingsTopBar(
    title: String,
    onBack: (() -> Unit)?,
    navigation: (@Composable () -> Unit)?,
    actions: (@Composable () -> Unit)?,
    // Kept for source compatibility: every header is centred now, so this flag
    // no longer changes the layout.
    @Suppress("UNUSED_PARAMETER") centerTitle: Boolean,
    titleContent: (@Composable () -> Unit)?,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) { GlobalWallpaperStore.ensureLoaded(ctx) }
    val wpConfig by GlobalWallpaperStore.config.collectAsState()
    Surface(color = if (wpConfig.isActive) Color.Transparent else MaterialTheme.colorScheme.background) {
        Column(Modifier.statusBarsPadding()) {
            // [T-topbar-unify] Same geometry as MinisTopBar: 56dp tall, symmetric
            // side slots, title dead-centre. Settings used to left-align a 21sp
            // title, which made every sub-page read as a different app from the
            // chat page and the session list.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
            ) {
                Row(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .height(48.dp)
                        .padding(start = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when {
                        navigation != null -> navigation()
                        onBack != null -> Box(
                            modifier = Modifier
                                .size(width = 40.dp, height = 40.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onBack),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = AppIcons.ArrowLeft,
                                contentDescription = stringResource(R.string.settings_back),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }

                // [T-topbar-title-centre] `align(Center)`: without it a Box child
                // pins to TopStart, so the title hugged the top of the 56dp band
                // (and of the status-bar inset above it) while the back arrow and
                // actions were centred — the same defect as MinisTopBar.
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(horizontal = 76.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (titleContent != null) {
                        titleContent()
                    } else {
                        Text(
                            text = title,
                            // [T-paper-topbar-scale] 18sp, not 16: at 16 the
                            // 24dp back arrow and the top-bar actions carried
                            // more mass than the title, so the bar read as
                            // "small text, big icons". 18sp puts the label at
                            // the same size class as its two glyphs; the icons
                            // stay 24dp and never grow past it.
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.22).sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .height(48.dp)
                        .padding(end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    actions?.invoke()
                }
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            )
        }
    }
}

// ─── Switch ────────────────────────────────────────────────────────────────────

/**
 * [T-android-switch-row-height] A [Switch] that does not inflate the row it
 * sits in. Compose applies LocalMinimumInteractiveComponentSize (48dp) to
 * Switch, so although it DRAWS at 32dp it MEASURES at 48, making every switch
 * row ~16dp taller than its neighbours. In these rows the whole row is
 * clickable, so waiving the floor grows the effective target rather than
 * shrinking it. Do NOT use this for a standalone switch.
 */
/**
 * [T-paper-switch] The switch as ink on paper.
 *
 * M3's default off state is `surfaceContainerHighest` track with an `outline`
 * thumb. On this theme both of those resolve to #FBFAF5 / #E3DED2, i.e. the
 * card's own tone — an OFF switch all but disappears while an ON one is the
 * only saturated thing on the page. Here the off state is 10% ink with a
 * paper-coloured thumb, so "off" reads as a hole punched in the track and the
 * still-blue "on" stays the single accent.
 */
@Composable
private fun paperSwitchColors(): androidx.compose.material3.SwitchColors {
    val ink = MaterialTheme.colorScheme.onSurface
    return SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = MaterialTheme.colorScheme.primary,
        checkedBorderColor = Color.Transparent,
        uncheckedThumbColor = MaterialTheme.colorScheme.surface,
        uncheckedTrackColor = ink.copy(alpha = 0.10f),
        uncheckedBorderColor = Color.Transparent,
    )
}

@Composable
fun SettingsSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: androidx.compose.material3.SwitchColors = paperSwitchColors(),
) {
    CompositionLocalProvider(
        LocalMinimumInteractiveComponentSize provides Dp.Unspecified,
    ) {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
            colors = colors,
        )
    }
}

// ─── Section ───────────────────────────────────────────────────────────────────

/**
 * A grouped section — optional small-caps header + hairline card + optional
 * footer caption. Children (SettingsRow / SettingsSwitchRow / …) appear inside
 * the card; dividers auto-inset.
 */
@Composable
fun SettingsSection(
    header: String? = null,
    footer: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val wallpaperActive = com.openminis.app.ui.theme.rememberGlobalWallpaperActive()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
    ) {
        if (header != null) {
            if (wallpaperActive) {
                Box(
                    modifier = Modifier
                        .padding(start = 18.dp, end = 18.dp, top = 3.dp, bottom = 6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.82f))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = header.uppercaseForDisplay(),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                    )
                }
            } else {
                Text(
                    text = header.uppercaseForDisplay(),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.6.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f),
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 3.dp, bottom = 6.dp),
                )
            }
        }

        val shape = SectionDesign.CardShape
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(shape)
                .background(
                    if (wallpaperActive) MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                    else MaterialTheme.colorScheme.surface,
                )
                .border(
                    width = 0.5.dp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                    shape = shape,
                ),
            content = content,
        )

        if (footer != null) {
            if (wallpaperActive) {
                Box(
                    modifier = Modifier
                        .padding(start = 16.dp, end = 16.dp, top = 6.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.78f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = footer,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f),
                    )
                }
            } else {
                Text(
                    text = footer,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    lineHeight = 16.sp,
                )
            }
        }
    }
}

// ─── Row primitives ────────────────────────────────────────────────────────────

/**
 * [T-appearance-paper-card] The one hairline used inside a card.
 *
 * 0.5dp of ink at 7.5% — the same weight as the card's own border, so a
 * separator reads as a crease in the paper rather than a drawn rule. It starts
 * at [startInset] because every other line on the page starts at the text edge:
 * 12dp for a plain row, 46dp for a row whose glyph indents the text, 0 for a
 * block that spans the card.
 *
 * `HorizontalDivider(outlineVariant)` is what this replaces: outlineVariant is
 * a *border* colour, so using it at full opacity inside a card drew the darkest
 * line on the screen between the lightest surfaces.
 */
@Composable
fun SettingsHairline(
    startInset: Dp = 12.dp,
    color: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.075f),
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startInset)
            .height(0.5.dp)
            .background(color),
    )
}

/**
 * Generic row: left icon + title/subtitle + trailing slot + optional chevron.
 * Pass `showDivider = false` on the last row of a section.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SettingsRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    // [T-appearance-ink-icons] One ink for every glyph; state is carried by
    // opacity, not hue. Callers that own a brand colour pass it explicitly.
    iconColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
    onClick: (() -> Unit)? = null,
    showChevron: Boolean = onClick != null,
    showDivider: Boolean = true,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    // [perm-paper] A subtitle can carry state ("still restricted" / "not
    // supported on this device"); colour is opt-in so the default stays the
    // quiet grey every other row uses.
    subtitleColor: Color = Color.Unspecified,
    trailing: (@Composable () -> Unit)? = null,
    // Callers with two-line content (name + id) pass 72dp; the default is the
    // mock's 52dp row.
    minHeight: Dp = 52.dp,
    onLongClick: (() -> Unit)? = null,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .then(
                    when {
                        onClick != null && onLongClick != null ->
                            Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                        onClick != null -> Modifier.clickable(onClick = onClick)
                        else -> Modifier
                    },
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                // [T-android-gpt-icons] No coloured container: the glyph sits on
                // the row itself. Providers pass Color.Unspecified so their brand
                // mark keeps its own colour; everything else uses `iconColor`.
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(12.dp))
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 18.sp,
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        color = if (subtitleColor == Color.Unspecified) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
                        } else {
                            subtitleColor
                        },
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (trailing != null) {
                Spacer(Modifier.width(4.dp))
                trailing()
            }

            if (showChevron) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = AppIcons.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f),
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        if (showDivider) {
            val insetStart = if (icon != null) 46.dp else 12.dp
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = insetStart)
                    .height(0.5.dp)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.075f)),
            )
        }
    }
}

/** Title + Switch row. */
@Composable
fun SettingsSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
    iconColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
    enabled: Boolean = true,
    showDivider: Boolean = true,
    // [sched-paper] A row can carry a switch AND open something (a scheduled
    // task: the switch enables it, the row edits it). Without this the only
    // way in was a long-press menu nobody discovers.
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    SettingsRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        iconColor = iconColor,
        onClick = when {
            onClick != null -> onClick
            enabled -> ({ onCheckedChange(!checked) })
            else -> null
        },
        showChevron = false,
        showDivider = showDivider,
        onLongClick = onLongClick,
        trailing = {
            SettingsSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
            )
        },
    )
}

/** Title + right-aligned value text (tap opens picker/detail). */
@Composable
fun SettingsValueRow(
    title: String,
    value: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
    valueColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: (() -> Unit)? = null,
    showDivider: Boolean = true,
    // [sched-paper] A picked value can be un-picked ("App default"). The
    // editor used to hide a ✕ inside a disabled OutlinedTextField's trailing
    // icon; on paper it is a quiet glyph before the value.
    onClear: (() -> Unit)? = null,
) {
    SettingsRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        iconColor = iconColor,
        onClick = onClick,
        showChevron = onClick != null,
        showDivider = showDivider,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onClear != null) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .clickable(onClick = onClear),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            AppIcons.Close,
                            contentDescription = stringResource(R.string.settings_clear),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    value,
                    fontSize = 13.sp,
                    color = valueColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    )
}

/** Single-choice row (tap to select; shows check on selected). */
@Composable
fun SettingsChoiceRow(
    title: String,
    selected: Boolean,
    onSelect: () -> Unit,
    leading: (@Composable () -> Unit)? = null,
    showDivider: Boolean = true,
    // [paper-choice-subtitle] Modes that differ for a reason the title cannot
    // carry ("follow the system" vs "only these servers") say it under the
    // label, in the same secondary tone SettingsRow uses.
    subtitle: String? = null,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(onClick = onSelect)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(12.dp))
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    title,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (subtitle != null) {
                    Text(
                        subtitle,
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    )
                }
            }
            if (selected) {
                Icon(
                    AppIcons.CheckBox,
                    contentDescription = "Selected",
                    // [T-appearance-ink-icons] Selection is ink at a higher
                    // opacity, not a blue tick — one colour for the whole page.
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = if (leading != null) 46.dp else 12.dp)
                    .height(0.5.dp)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.075f)),
            )
        }
    }
}

/**
 * Container for non-row content (sliders, segmented pickers, custom composables)
 * that still wants the grouped-card background.
 */
@Composable
fun SettingsCardBlock(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .fillMaxWidth(),
        content = content,
    )
}

// ─── Text area & destructive action ───────────────────────────────────────────

// ─── Search field ─────────────────────────────────────────────────────────────

/**
 * [T-paper-search] The list-search field: a 4% ink wash, one hairline, the
 * search glyph and 13.5sp text — the same anatomy as a card row rather than an
 * M3 outlined pill floating above the cards.
 */
@Composable
fun SettingsSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f))
            .border(0.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), shape)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            AppIcons.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 13.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontSize = 13.5.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * [T-paper-textarea] A multi-line field on paper.
 *
 * `OutlinedTextField` draws an M3 outline: a 1dp 32%-ink rounded border with a
 * floating label that bites a notch out of it. Inside a paper card it reads as
 * a different control family from [SectionTextField]'s label-above-field rows,
 * and its border is five times the weight of the card's own hairline. This is
 * the same anatomy as the rest of the page: an 11.5sp label, then a 0.5dp
 * hairline box on a 4% ink wash.
 */
@Composable
fun SettingsTextArea(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    minLines: Int = 2,
    maxLength: Int? = null,
    isError: Boolean = false,
    // [T-paper-name-field] Single-line form: same anatomy as the multi-line
    // box, but one 40dp row with the caret starting at the LEFT edge. A
    // right-aligned label row was the wrong control for a field the user is
    // asked to fill in — an empty one showed nothing but a caret parked
    // against the right border, which read as a broken input.
    singleLine: Boolean = false,
    /** Shown at the caret while [value] is empty. */
    placeholder: String? = null,
) {
    val shape = RoundedCornerShape(10.dp)
    Column(modifier = modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            lineHeight = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
        )
        Spacer(Modifier.height(6.dp))
        BasicTextField(
            value = value,
            onValueChange = { next -> onValueChange(if (maxLength != null) next.take(maxLength) else next) },
            minLines = if (singleLine) 1 else minLines,
            maxLines = if (singleLine) 1 else Int.MAX_VALUE,
            singleLine = singleLine,
            textStyle = androidx.compose.ui.text.TextStyle(
                fontSize = 14.sp,
                lineHeight = if (singleLine) 18.sp else 20.sp,
                color = MaterialTheme.colorScheme.onSurface,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            // One decoration lambda, not an if-expression choosing between two:
            // a composable lambda built inside a branch is easy to get wrong,
            // and the placeholder branch costs nothing when it is unused.
            decorationBox = { inner ->
                Box {
                    if (placeholder != null && value.isEmpty()) {
                        Text(
                            text = placeholder,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                            maxLines = 1,
                        )
                    }
                    inner()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f))
                .border(
                    width = 0.5.dp,
                    color = if (isError) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
                    },
                    shape = shape,
                )
                // Single line: 18sp line box + 11dp top/bottom = a 40dp field,
                // tall enough to look tappable next to the multi-line boxes.
                .padding(horizontal = 10.dp, vertical = if (singleLine) 11.dp else 8.dp),
        )
    }
}

/**
 * [T-paper-destructive-row] A destructive action as one centred line on its own
 * card: the delete affordance is the only thing in the block, so a mis-tap
 * cannot land on a neighbouring setting.
 */
@Composable
fun SettingsDestructiveRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

// ─── Segmented control ─────────────────────────────────────────────────────────

/**
 * [T-appearance-segmented] Three-up (or N-up) segmented picker used by the
 * Appearance page for 主题 and 回车键 — the two settings that are a *choice of
 * mode* rather than a list of destinations.
 *
 * iOS uses the same control (`Picker(.segmented)`), and rendering them as rows
 * with check marks made those two groups read like navigation while the rest of
 * the page was switches. The pill sits on a 4% ink track so it still separates
 * from the card, which — after [SettingsSection] became paper-on-paper — no
 * longer has a fill of its own to sit on.
 */
@Composable
fun SettingsSegmented(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    horizontalInset: Dp = 16.dp,
) {
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.055f)
    val pill = MaterialTheme.colorScheme.surfaceContainerHigh
    // [sched-repeat-gutter] The track used to be inset 12dp, so on a 13dp-radius
    // card its own 10dp corner sat almost on the card's corner and the control
    // read as bleeding to the edge. 16dp puts it on the same gutter as every
    // [SettingsRow] on the page; 12dp of vertical air keeps it off the card top
    // when it is the first thing in a section.
    //
    // [sched-seg-inner] Inside the track the pill was 3dp from the frame and the
    // label 7dp from the pill edge, which is why the row read as a flat strip
    // rather than a control: 4dp of frame, a 32dp segment and a 8dp pill corner
    // give the label 10dp of air above and below, and lift the tap target off
    // the 28dp floor it used to sit on.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalInset, vertical = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(track)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .then(
                        if (selected) {
                            Modifier
                                .background(pill)
                                .border(
                                    width = 0.5.dp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                                    shape = RoundedCornerShape(8.dp),
                                )
                        } else {
                            Modifier
                        },
                    )
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.95f)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    // A long label ("Weekdays") used to end within a few dp of
                    // the neighbouring pill; 6dp on each side keeps the words off
                    // the frame even at 4-up.
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }
        }
    }
}
