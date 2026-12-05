package com.openminis.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Single source of truth for Settings section-card visual rhythm.
 * Mirror of iOS SwiftUI Form / List grouped style; the values below are
 * derived from the iOS reference screenshot and its pixel measurements.
 *
 * All Settings screens (ProviderDetail / MountedFolders / MountDetail /
 * ModelGroups / EnvironmentVariables / etc.) MUST consume from this
 * object rather than hard-coding values inline. When a value changes
 * here every screen updates atomically.
 */
object SectionDesign {
    /** Outer column padding from screen edge. iOS UIKit insets.left/.right = 16. */
    val ScreenHorizontalPadding = 16.dp

    /** Card corner radius. [SettingsSection] now reads this same token instead
     *  of hard-coding its own, so a settings list page and the group pages can
     *  never drift apart on the one number that defines the card silhouette. */
    val CardShape = RoundedCornerShape(13.dp)

    /** Hairline around a card. Same 0.5dp @ α.4 outline [SettingsSection] paints:
     *  without it a white card on the warm paper background has no edge and the
     *  page reads flatter than the rest of Settings. */
    val CardBorderWidth = 0.5.dp

    /** Distance from screen top → first section header. */
    val FirstSectionTopGap = 16.dp

    /** Distance from previous section's footer → next section header. */
    val SectionTopGap = 16.dp

    /** Distance from a section header → its card. */
    val HeaderToCardGap = 6.dp

    /** Distance from card → its footer caption. */
    val CardToFooterGap = 8.dp

    /** Distance between adjacent rows / cards inside the same section
     *  (e.g. mount list rows). iOS uses no gap with internal dividers
     *  but Android's surfaceContainer color contrast is weaker so keep
     *  a tight 8dp visual break. */
    val InterRowGap = 8.dp

    /** Standard row height inside a card. iOS row ≈ 44pt. */
    val RowMinHeight = 44.dp

    /** [T-android-settings-ui-md3] #3 Single-line text-field min height. MD3
     *  text fields are 56dp; the section rows were normalized to the same 56dp
     *  so an input field lines up with the toggle/value rows around it instead
     *  of reading as the old ~44/24dp mix. Kept separate from [RowMinHeight] so
     *  dropdowns / plain rows that intentionally sit tighter are unaffected. */
    val TextFieldMinHeight = 56.dp

    /** Horizontal padding inside the card (from card-inner-edge to row content). */
    val RowHorizontalPadding = 16.dp

    /** Vertical padding inside a row (top + bottom each). */
    val RowVerticalPadding = 10.dp

    /** Vertical padding wrapping the inner Column of a [SectionCard], so the
     *  first/last row don't hug the card's top/bottom edge. iOS Settings
     *  reserves a small gap here even though row dividers stay flush. */
    val CardInnerVerticalPadding = 6.dp

    /** Inner-card divider thickness. */
    val DividerThickness = 0.5.dp

    /** Inner-card divider left inset (so it tucks under content text rather
     *  than touching the card edge — matches iOS). */
    val DividerStartInset = 16.dp

    /** Card background — the same paper tone as the page, not a brighter panel.
     *
     *  This mirrors what the Settings root page actually paints
     *  (`SettingsScreen.SettingsGroupCard` uses `colorScheme.surface`, which the
     *  theme maps to the warm grouped background) and what the phone shows: a
     *  card is an outlined region of the paper, separated from its surroundings
     *  by [CardBorderWidth] and its dividers — not a whiter, glossier block.
     *  Filling it with `surfaceContainerLow` (#FFFFFF) made the group pages read
     *  as a different material next to Settings. */
    @Composable
    @ReadOnlyComposable
    fun cardColor(): Color = MaterialTheme.colorScheme.surface

    /** Section background (the gray behind the cards) — match iOS systemGroupedBackground.
     *  Pairs with [cardColor]: this token is the dimmer page-level surface
     *  (`background` = light gray / near-black), so cards painted in
     *  `surfaceContainerLow` stand out against it. */
    @Composable
    @ReadOnlyComposable
    fun screenBackgroundColor(): Color = MaterialTheme.colorScheme.background

    /** Inner-card divider color — match iOS systemFill α 0.3. */
    @Composable
    @ReadOnlyComposable
    fun dividerColor(): Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)

    /** Hairline stroke around a card — same tone as [SettingsSection]. */
    @Composable
    @ReadOnlyComposable
    fun cardBorderColor(): Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)

    /** Footer caption color (gray text below cards). */
    @Composable
    @ReadOnlyComposable
    fun footerColor(): Color = MaterialTheme.colorScheme.onSurfaceVariant
}

/**
 * Section title above a card. iOS reference uses 17pt SemiBold sentence-case
 * onSurface — bigger and more present than Material's labelMedium ALL CAPS
 * onSurfaceVariant which fades into the background.
 */
@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.padding(
            start = SectionDesign.ScreenHorizontalPadding,
            end = SectionDesign.ScreenHorizontalPadding,
            bottom = SectionDesign.HeaderToCardGap,
        ),
    )
}

/**
 * Footer caption below a card. iOS reference uses 13pt secondary onSurfaceVariant.
 */
@Composable
fun SectionFooter(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = SectionDesign.footerColor(),
        modifier = modifier.padding(
            start = SectionDesign.ScreenHorizontalPadding,
            end = SectionDesign.ScreenHorizontalPadding,
            top = SectionDesign.CardToFooterGap,
        ),
    )
}

/**
 * Container for one or more rows in a settings section. Replaces ad-hoc
 * Surface(surfaceContainerLow, RoundedCornerShape(12.dp)) call sites that
 * each pick their own color / shape / padding. Pass child rows; they get
 * the card background + corner clipping and divide themselves with
 * [SectionDivider] when stacked.
 */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        color = SectionDesign.cardColor(),
        shape = SectionDesign.CardShape,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SectionDesign.ScreenHorizontalPadding)
            .border(
                width = SectionDesign.CardBorderWidth,
                color = SectionDesign.cardBorderColor(),
                shape = SectionDesign.CardShape,
            ),
    ) {
        Column(
            modifier = Modifier.padding(vertical = SectionDesign.CardInnerVerticalPadding),
            content = content,
        )
    }
}

/** Divider between rows inside a [SectionCard]. */
@Composable
fun SectionDivider(startInset: Dp = SectionDesign.DividerStartInset) {
    HorizontalDivider(
        modifier = Modifier.padding(start = startInset),
        thickness = SectionDesign.DividerThickness,
        color = SectionDesign.dividerColor(),
    )
}

/**
 * Inline label placed directly above a [SectionTextField] (or
 * [SectionDropdown]) when several labelled fields share a section but
 * each row needs its own short caption — too small a scope for a full
 * [SectionHeader]. Used by ModelEntryDetail / AddCustomModel /
 * AddProvider for fields like "Model ID" / "Display Name" / "Context Window".
 *
 * The previous `label =` slot on [SectionTextField] used Material3's
 * floating-label DecorationBox, but the row's tight `RowVerticalPadding`
 * (10dp) leaves no headroom — input glyphs overlap the floating label.
 * iOS Form puts every label outside its cell, so we follow the same
 * pattern: render the caption with this composable, then drop the
 * field below it.
 *
 * Horizontal padding is 0: callsites place this inside [SettingsCardBlock]
 * (or a manually padded Column) which already adds the 16dp inset. Adding
 * our own 16dp on top would double-indent the label relative to sibling
 * SectionHeader / description text / radio rows — see T353. Mirrors
 * SectionTextField's contentPadding=0 from T352.
 */
/**
 * Paints the [SectionCard] visual on a per-row basis, for sections whose rows
 * must stay top-level LazyColumn items so a reorder library can see them
 * (Model Groups' group list, the group detail's member list).
 *
 * [SectionCard] is Column-scoped and cannot wrap lazy rows, so the card is
 * reconstructed from the same tokens: outer inset, surface fill, and corner
 * clipping applied only to the first/last row of the run.
 */
@Composable
fun Modifier.cardRow(isFirst: Boolean, isLast: Boolean): Modifier {
    val shape = when {
        isFirst && isLast -> SectionDesign.CardShape
        isFirst -> RoundedCornerShape(topStart = 13.dp, topEnd = 13.dp)
        isLast -> RoundedCornerShape(bottomStart = 13.dp, bottomEnd = 13.dp)
        else -> RectangleShape
    }
    val borderColor = SectionDesign.cardBorderColor()
    // Match SectionCard's inner Column vertical padding so first/last rows get
    // the same breathing room from the card edge as Column-scoped sections.
    return this
        .padding(horizontal = SectionDesign.ScreenHorizontalPadding)
        .clip(shape)
        .background(SectionDesign.cardColor())
        // The lazy-row card never exists as one composable, so each row paints
        // its slice of the card outline: side edges on every row, top edge on the
        // first, bottom edge on the last. The surrounding `clip` rounds the ends,
        // which is why the stroke reads as one continuous hairline card.
        .drawWithContent {
            drawContent()
            val stroke = SectionDesign.CardBorderWidth.toPx()
            val half = stroke / 2f
            drawLine(borderColor, Offset(half, 0f), Offset(half, size.height), stroke)
            drawLine(
                borderColor,
                Offset(size.width - half, 0f),
                Offset(size.width - half, size.height),
                stroke,
            )
            if (isFirst) {
                drawLine(borderColor, Offset(0f, half), Offset(size.width, half), stroke)
            }
            if (isLast) {
                drawLine(
                    borderColor,
                    Offset(0f, size.height - half),
                    Offset(size.width, size.height - half),
                    stroke,
                )
            }
        }
        .padding(
            top = if (isFirst) SectionDesign.CardInnerVerticalPadding else 0.dp,
            bottom = if (isLast) SectionDesign.CardInnerVerticalPadding else 0.dp,
        )
}

/** Divider between two [cardRow] rows, painted on the same surface fill so it
 *  reads as a divider inside the card panel, not a line on the page. */
@Composable
fun SectionDividerInsetCard(startInset: Dp = SectionDesign.DividerStartInset) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SectionDesign.ScreenHorizontalPadding)
            .background(SectionDesign.cardColor()),
    ) {
        HorizontalDivider(
            modifier = Modifier.padding(start = startInset),
            thickness = SectionDesign.DividerThickness,
            color = SectionDesign.dividerColor(),
        )
    }
}

/**
 * Section caption used by the list-style settings screens (Model Groups and
 * the group detail behind it). 12.5sp label + optional right-aligned count,
 * instead of [SectionHeader]'s 17sp title: three stacked 17sp titles make one
 * page read as three, and the only number the user needs at this level is how
 * many things the section holds.
 */
@Composable
fun SectionLabel(
    text: String,
    trailing: String? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = SectionDesign.ScreenHorizontalPadding,
                end = SectionDesign.ScreenHorizontalPadding,
                top = 3.dp,
                bottom = SectionDesign.HeaderToCardGap,
            ),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = text,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.6.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f),
        )
        if (trailing != null) {
            Spacer(Modifier.weight(1f))
            Text(
                text = trailing,
                fontSize = 11.sp,
                letterSpacing = 0.2.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            )
        }
    }
}

/**
 * One-line caption under a card. Kept to a single sentence: anything longer
 * belongs inside the row it explains, or on the screen that owns the setting.
 */
@Composable
fun SectionNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
        modifier = modifier.padding(
            start = SectionDesign.ScreenHorizontalPadding + 4.dp,
            end = SectionDesign.ScreenHorizontalPadding + 4.dp,
            top = SectionDesign.CardToFooterGap,
        ),
    )
}

/**
 * Inline label placed directly above a [SectionTextField] (or [SectionDropdown])
 * when several labelled fields share a section but each row needs its own short
 * caption — too small a scope for a full [SectionHeader].
 *
 * Horizontal padding is 0: callsites place this inside [SettingsCardBlock] (or
 * a manually padded Column) which already adds the 16dp inset. Adding our own
 * 16dp on top would double-indent the label relative to sibling SectionHeader /
 * description text — see T353. Mirrors SectionTextField's contentPadding=0.
 */
@Composable
fun RowLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(bottom = 6.dp),
    )
}
