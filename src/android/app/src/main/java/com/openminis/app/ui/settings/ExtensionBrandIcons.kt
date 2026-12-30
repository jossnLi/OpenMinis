package com.openminis.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.data.repository.SkillRepository
import com.openminis.app.ui.components.GlassOrMaterialMenu
import com.openminis.app.ui.theme.AppIcons

/**
 * Shared official brand icon mapping and Warm Paper UI primitives for
 * Skills, MCP integrations, Connectors, Marketplaces, and In-chat sheets.
 */
data class BrandIconSpec(
    val icon: ImageVector,
    val isMonochrome: Boolean,
)

internal fun isMonochromeBrandIcon(icon: ImageVector): Boolean =
    icon === AppIcons.BrandMCP ||
        icon === AppIcons.BrandGitHub ||
        icon === AppIcons.BrandNotion ||
        icon === AppIcons.BrandOpenAI ||
        icon === AppIcons.BrandGrok ||
        icon === AppIcons.BrandXAI ||
        icon === AppIcons.BrandStepFun ||
        icon === AppIcons.Description ||
        icon === AppIcons.Extension ||
        icon === AppIcons.ChatBubbleOutline ||
        icon === AppIcons.Apps ||
        icon === AppIcons.Hub

/**
 * Resolves the official icon for an MCP server or Marketplace entry.
 * Prefers exact brand artwork before falling back to the official [AppIcons.BrandMCP] mark.
 */
internal fun resolveMcpBrandIcon(
    id: String,
    url: String? = null,
    note: String? = null,
): BrandIconSpec {
    val key = "$id ${url.orEmpty()} ${note.orEmpty()}".lowercase()
    val icon = when {
        key.contains("notion") -> AppIcons.BrandNotion
        key.contains("figma") -> AppIcons.BrandFigma
        key.contains("github") || key.contains("copilot") -> AppIcons.BrandGitHub
        key.contains("linear") -> AppIcons.BrandLinear
        key.contains("cloudflare") -> AppIcons.BrandCloudflare
        key.contains("supabase") -> AppIcons.BrandSupabase
        key.contains("amap") || key.contains("高德") -> AppIcons.BrandAmap
        key.contains("bailian") || key.contains("dashscope") || key.contains("百炼") || key.contains("aliyun") ->
            AppIcons.BrandBailian
        key.contains("context7") -> AppIcons.BrandContext7
        key.contains("exa") -> AppIcons.BrandExa
        key.contains("tavily") -> AppIcons.BrandTavily
        key.contains("firecrawl") -> AppIcons.BrandFirecrawl
        key.contains("gmail") -> AppIcons.BrandGmail
        key.contains("outlook") -> AppIcons.BrandOutlook
        key.contains("dingtalk") || key.contains("钉钉") -> AppIcons.BrandDingTalk
        key.contains("anthropic") -> AppIcons.BrandAnthropic
        key.contains("claude") -> AppIcons.BrandClaude
        key.contains("openai") -> AppIcons.BrandOpenAI
        key.contains("gemini") -> AppIcons.BrandGemini
        else -> AppIcons.BrandMCP
    }
    return BrandIconSpec(icon = icon, isMonochrome = isMonochromeBrandIcon(icon))
}

/** Resolves the official icon for an installed Skill or Skill Marketplace entry. */
internal fun resolveSkillBrandIcon(
    name: String,
    sourceUrl: String? = null,
    importSource: SkillRepository.ImportSource = SkillRepository.ImportSource.URL,
): BrandIconSpec {
    val lowerName = name.lowercase()
    val lowerUrl = sourceUrl.orEmpty().lowercase()
    val icon = when {
        lowerUrl.contains("anthropics/") || lowerUrl.contains("anthropic") -> AppIcons.BrandAnthropic
        lowerUrl.contains("claude") || lowerName.contains("claude") -> AppIcons.BrandClaude
        lowerName.contains("mcp") -> AppIcons.BrandMCP
        lowerName.contains("figma") -> AppIcons.BrandFigma
        lowerName.contains("notion") -> AppIcons.BrandNotion
        lowerUrl.contains("github.com") || lowerUrl.contains("githubusercontent") -> AppIcons.BrandGitHub
        importSource == SkillRepository.ImportSource.URL -> AppIcons.BrandGitHub
        importSource == SkillRepository.ImportSource.FILE -> AppIcons.Description
        importSource == SkillRepository.ImportSource.BUNDLED -> AppIcons.Extension
        importSource == SkillRepository.ImportSource.SESSION -> AppIcons.ChatBubbleOutline
        else -> AppIcons.Extension
    }
    return BrandIconSpec(icon = icon, isMonochrome = isMonochromeBrandIcon(icon))
}

@Composable
internal fun ExtensionBrandGlyph(
    icon: ImageVector,
    isMonochrome: Boolean = isMonochromeBrandIcon(icon),
    size: Dp = 20.dp,
    alpha: Float = 1f,
) {
    val tint = if (isMonochrome) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f * alpha)
    } else {
        Color.Unspecified
    }
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size),
        )
    }
}

/**
 * Dual-zone trailing separator (`chevron | 0.5dp divider | switch`) so row taps
 * and switch toggles read as two clear interactive targets.
 */
@Composable
internal fun ExtensionDualSwitchTrailing(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    showChevron: Boolean = true,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (showChevron) {
            Icon(
                imageVector = AppIcons.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f),
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .width(0.5.dp)
                    .height(22.dp)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
            )
            Spacer(Modifier.width(10.dp))
        }
        SettingsSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

/** High-contrast paper primary action button (`#15140F` in light, `#F5F1E7` in dark). */
@Composable
internal fun ExtensionInkButton(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.32f)
    val fg = MaterialTheme.colorScheme.background
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Pure-paper search bar (16dp outer margin, 13dp radius, 0.5dp border) aligned
 * flush with [SettingsSection] cards below, with an optional inline trailing switcher.
 */
@Composable
internal fun ExtensionPaperSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    trailingSlot: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(13.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(42.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = 0.5.dp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.095f),
                shape = shape,
            )
            .padding(start = 12.dp, end = if (trailingSlot != null) 6.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = AppIcons.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f),
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 13.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 13.5.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onValueChange("") }
                    .padding(4.dp),
            ) {
                Icon(
                    imageVector = AppIcons.Close,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        if (trailingSlot != null) {
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .width(0.5.dp)
                    .height(18.dp)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
            )
            Spacer(Modifier.width(4.dp))
            trailingSlot()
        }
    }
}

/** Inline source dropdown trigger designed to sit inside [ExtensionPaperSearchBar]. */
@Composable
internal fun <S> ExtensionInlineSourceDropdown(
    sourceLabel: String,
    sources: List<Pair<S, String>>,
    selectedSource: S,
    onSelectSource: (S) -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val accent = MaterialTheme.colorScheme.primary
    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(accent.copy(alpha = if (menuExpanded) 0.14f else 0.08f))
                .clickable { menuExpanded = true }
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = sourceLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1,
            )
            Spacer(Modifier.width(2.dp))
            Icon(
                imageVector = if (menuExpanded) AppIcons.KeyboardArrowUp else AppIcons.KeyboardArrowDown,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp),
            )
        }
        GlassOrMaterialMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            sources.forEach { (item, label) ->
                val active = item == selectedSource
                DropdownMenuItem(
                    text = {
                        Text(
                            text = label,
                            fontSize = 13.5.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (active) accent else MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    trailingIcon = if (active) {
                        { Icon(AppIcons.Check, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp)) }
                    } else null,
                    onClick = {
                        menuExpanded = false
                        onSelectSource(item)
                    },
                )
            }
        }
    }
}

/** Soft borderless category tabs with gentle blue pill highlight on the selected tab. */
@Composable
internal fun <C> ExtensionSoftCategoryTabs(
    categories: List<Pair<C, String>>,
    selectedCategory: C,
    onSelectCategory: (C) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        categories.forEach { (cat, label) ->
            val selected = cat == selectedCategory
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .then(
                        if (selected) Modifier.background(accent.copy(alpha = 0.12f))
                        else Modifier,
                    )
                    .clickable { onSelectCategory(cat) }
                    .padding(horizontal = 11.dp, vertical = 5.dp),
            ) {
                Text(
                    text = label,
                    fontSize = 12.5.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}
