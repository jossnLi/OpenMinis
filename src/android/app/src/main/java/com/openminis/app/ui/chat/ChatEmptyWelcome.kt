package com.openminis.app.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.agent.SoulUserProfileStore
import com.openminis.app.ui.settings.SettingsGlyphSpec
import com.openminis.app.ui.settings.SettingsGlyphView
import com.openminis.app.ui.settings.SettingsGlyphs
import com.openminis.app.ui.settings.SettingsTints
import com.openminis.app.ui.theme.ChatColors

/**
 * Empty-chat welcome block aligned with OpenMinis Paper & Ink + Settings Duotone glyphs
 * (Scene 07 Left).
 */
@Composable
internal fun ChatEmptyWelcome(
    modifier: Modifier = Modifier,
    onPick: (String) -> Unit,
) {
    data class Starter(
        val labelRes: Int,
        val glyph: SettingsGlyphSpec,
        val tint: Color,
    )

    val context = LocalContext.current
    val userProfile = remember(context) { SoulUserProfileStore.load(context) }
    val preferredCall = userProfile.callMe.ifBlank { userProfile.displayName }.trim()
    val greeting = if (preferredCall.isNotEmpty()) {
        "你好，$preferredCall"
    } else {
        stringResource(R.string.chat_empty_greeting)
    }

    val starters = listOf(
        Starter(R.string.chat_empty_starter_1, SettingsGlyphs.Planner, SettingsTints.orange),
        Starter(R.string.chat_empty_starter_2, SettingsGlyphs.Terminal, SettingsTints.blue),
        Starter(R.string.chat_empty_starter_3, SettingsGlyphs.Bars, SettingsTints.green),
        Starter(R.string.chat_empty_starter_4, SettingsGlyphs.FolderShare, SettingsTints.teal),
    )
    val tileShape = RoundedCornerShape(16.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            text = greeting,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.25).sp,
            color = ChatColors.primaryText,
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = stringResource(R.string.chat_empty_subtitle),
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
            color = ChatColors.secondaryText,
        )
        Spacer(Modifier.height(20.dp))
        starters.chunked(2).forEachIndexed { index, pair ->
            if (index > 0) Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pair.forEach { starter ->
                    val label = stringResource(starter.labelRes)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(82.dp)
                            .clip(tileShape)
                            .background(ChatColors.toolBg)
                            .border(
                                width = 0.75.dp,
                                color = ChatColors.toolBorder,
                                shape = tileShape,
                            )
                            .clickable { onPick(label) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        SettingsGlyphView(
                            spec = starter.glyph,
                            tint = starter.tint,
                            size = 21.dp,
                            knockoutColor = ChatColors.toolBg,
                        )
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.Medium,
                            color = ChatColors.primaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
