package com.openminis.app.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.ui.components.AppLauncherMark
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.ChatColors

/**
 * [Plan B - Claude Warm Paper Workbench] Empty-chat welcome block:
 * editorial serif greeting, subtle workspace badge, and 2x2 outlined
 * paper capability cards matching SectionDesign's card language.
 */
@Composable
internal fun ChatEmptyWelcome(
    modifier: Modifier = Modifier,
    onPick: (String) -> Unit,
) {
    data class Starter(
        val labelRes: Int,
        val icon: ImageVector,
        val tint: Color,
    )

    val starters = listOf(
        Starter(R.string.chat_empty_starter_1, AppIcons.Notes, Color(0xFFC96442)),
        Starter(R.string.chat_empty_starter_2, AppIcons.Code, Color(0xFF528AD2)),
        Starter(R.string.chat_empty_starter_3, AppIcons.TableChart, Color(0xFF0E9B78)),
        Starter(R.string.chat_empty_starter_4, AppIcons.Folder, Color(0xFFD9822B)),
    )
    val tileShape = RoundedCornerShape(18.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppLauncherMark(size = 40.dp, cornerRadius = 12.dp)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFC96442).copy(alpha = 0.11f))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFC96442),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.chat_empty_greeting),
            fontFamily = FontFamily.Serif,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.25).sp,
            color = ChatColors.primaryText,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.chat_empty_subtitle),
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
            color = ChatColors.secondaryText,
        )
        Spacer(Modifier.height(24.dp))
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
                            .height(86.dp)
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
                        Icon(
                            imageVector = starter.icon,
                            contentDescription = null,
                            tint = starter.tint,
                            modifier = Modifier.size(20.dp),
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
