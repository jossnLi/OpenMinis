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
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.data.repository.SkillRepository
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

/** Quiet single-row filter bar combining a source dropdown pill and category chips. */
@Composable
internal fun <S, C> ExtensionCompactFilterBar(
    sourceLabel: String,
    sources: List<Pair<S, String>>,
    selectedSource: S,
    onSelectSource: (S) -> Unit,
    categories: List<Pair<C, String>>,
    selectedCategory: C,
    onSelectCategory: (C) -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val accent = MaterialTheme.colorScheme.primary
    val primaryBg = MaterialTheme.colorScheme.onSurface
    val primaryFg = MaterialTheme.colorScheme.background

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.12f))
                    .clickable { menuExpanded = true }
                    .padding(horizontal = 11.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = sourceLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    maxLines = 1,
                )
                Spacer(Modifier.width(3.dp))
                Icon(
                    imageVector = AppIcons.KeyboardArrowDown,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp),
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
            ) {
                sources.forEach { (item, label) ->
                    val active = item == selectedSource
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = label,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (active) accent else MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        trailingIcon = if (active) {
                            { Icon(AppIcons.CheckBox, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp)) }
                        } else null,
                        onClick = {
                            menuExpanded = false
                            onSelectSource(item)
                        },
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .width(0.5.dp)
                .height(16.dp)
                .background(MaterialTheme.colorScheme.outlineVariant),
        )

        categories.forEach { (cat, label) ->
            val selected = cat == selectedCategory
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) primaryBg else MaterialTheme.colorScheme.surface)
                    .border(
                        width = 0.5.dp,
                        color = if (selected) primaryBg else MaterialTheme.colorScheme.outlineVariant,
                        shape = CircleShape,
                    )
                    .clickable { onSelectCategory(cat) }
                    .padding(horizontal = 11.dp, vertical = 5.dp),
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) primaryFg else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}
