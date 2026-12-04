package com.openminis.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Hairline under every page header; theme-aware so dark mode keeps a visible edge. */
@Composable
private fun topBarHairline(): Color =
    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

/**
 * [T-topbar-unify] The single page header used across the main flow.
 *
 * Every screen used to pick its own header shape: the chat page centred its
 * title with a 40/1fr/40 grid, the provider pages left-aligned a 22sp display
 * title, the session list centred its title but left the start slot empty, and
 * a dozen settings screens still used the Material default. That read as
 * several different apps. This composable fixes the geometry once:
 *
 *  - height 56dp, symmetric 76dp side gutters so the title is centred on the
 *    screen, not on the remaining space
 *  - title 16sp / SemiBold / -0.22sp, single centred line
 *  - bottom hairline 0.5dp, no elevation
 *
 * The parameter list deliberately mirrors Material3 `TopAppBar` (including
 * `colors` and `scrollBehavior`) so a call site only has to swap the function
 * name. `scrollBehavior` is accepted and ignored on purpose: the design keeps
 * the header static at 56dp instead of collapsing to 64dp on scroll.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MinisTopBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    expandedHeight: Dp = 56.dp,
    windowInsets: WindowInsets = TopAppBarDefaults.windowInsets,
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
    @Suppress("UNUSED_PARAMETER") scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.containerColor),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(windowInsets)
                .height(expandedHeight)
                .padding(horizontal = 4.dp),
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompositionLocalProvider(LocalContentColor provides colors.navigationIconContentColor) {
                    navigationIcon()
                }
            }

            // fillMaxWidth + centre keeps the title on the screen's centreline;
            // the 76dp horizontal padding stops a long name from running under
            // the side icons.
            //
            // [T-topbar-title-centre] `align(Center)` is what actually centres it
            // *vertically*: a Box's children default to TopStart, and this one
            // wraps its content, so without the align it was pinned to the top of
            // the 56dp band while only its inner contentAlignment (which centres
            // within the child's own height, i.e. nothing) applied. The nav and
            // action rows did align, so every page showed a title sitting
            // 10–16dp above the icons beside it — on a two-line title (model
            // groups) the first line crowded the status bar.
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 76.dp),
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(LocalContentColor provides colors.titleContentColor) {
                    ProvideTextStyle(
                        value = TextStyle(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.22).sp,
                        ),
                    ) {
                        title()
                    }
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                CompositionLocalProvider(LocalContentColor provides colors.actionIconContentColor) {
                    actions()
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = topBarHairline())
    }
}

/**
 * Convenience overload for the common case: a header whose title is a single
 * already-localised string. Call sites that need richer title content keep using
 * the lambda overload above.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MinisTopBar(
    title: String,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
) {
    MinisTopBar(
        title = { Text(text = title, maxLines = 1) },
        modifier = modifier,
        navigationIcon = navigationIcon,
        actions = actions,
        colors = colors,
    )
}
