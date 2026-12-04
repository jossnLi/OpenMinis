package com.openminis.app.ui.settings

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.openminis.app.data.model.ProviderType
import com.openminis.app.ui.theme.AppIcons

/**
 * [T-provider-brand-mark] Official brand mark per provider type, shared by every
 * screen that lists a provider (the list rows, the "add provider" picker).
 *
 * The marks carry their own brand colour, so the paired Color is
 * [Color.Unspecified] — callers must pass that straight through as the icon
 * tint, otherwise the brand colour would be flattened to the row's content
 * colour. Types with no brand mark fall back to a neutral mono glyph and DO get
 * a theme tint, so the fallback stays legible in dark mode.
 */
internal fun providerBrandMark(type: ProviderType): Pair<ImageVector, Color> = when (type) {
    ProviderType.openAI -> AppIcons.BrandOpenAI to Color.Unspecified
    ProviderType.anthropic -> AppIcons.BrandAnthropic to Color.Unspecified
    ProviderType.gemini -> AppIcons.BrandGemini to Color.Unspecified
    ProviderType.openRouter -> AppIcons.BrandOpenRouter to Color.Unspecified
    ProviderType.xAI -> AppIcons.BrandXAI to Color.Unspecified
    ProviderType.kimiCode -> AppIcons.BrandKimi to Color.Unspecified
    ProviderType.githubCopilot -> AppIcons.BrandCopilot to Color.Unspecified
    // [T-android-provider-type-parity] Types that arrive only from an iOS
    // package / newer build; never offered in addableProviderTypes, but this
    // helper also renders an already-restored instance.
    ProviderType.openAIResponses -> AppIcons.BrandOpenAI to Color.Unspecified
    // Google's Antigravity rides on the Gemini account, so it wears the same mark.
    ProviderType.antigravity -> AppIcons.BrandGemini to Color.Unspecified
    ProviderType.unsupported -> AppIcons.Cloud to Color.Unspecified
}

/**
 * A provider's brand mark at [size] (default 24dp). Replaces the 8dp status dot
 * that used to lead every provider row: the dot encoded "configured or not" in
 * colour alone, while the mark says WHICH provider it is at a glance and leaves
 * the health signal to the row's own text.
 */
@Composable
internal fun ProviderBrandMark(
    type: ProviderType,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
) {
    val (icon, tint) = providerBrandMark(type)
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (tint == Color.Unspecified && icon === AppIcons.Cloud) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            tint
        },
        modifier = modifier.size(size),
    )
}
