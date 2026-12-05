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
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.ui.components.AppLauncherMark
import com.openminis.app.ui.theme.AppIcons

/**
 * [T-mainflow-p3] The empty-chat welcome block: brand mark, greeting, and four
 * starter cards. Shown only while a session has no rows yet, as an overlay
 * inside the message area's Box (the LazyColumn stays mounted underneath so
 * streaming can take over on the first send without a layout swap).
 *
 * A starter does not send anything by itself — it seeds the composer with the
 * text and leaves the cursor at the end, so the tap is a shortcut for typing,
 * not a commitment to a prompt the user has not read.
 */
@Composable
internal fun ChatEmptyWelcome(
    modifier: Modifier = Modifier,
    onPick: (String) -> Unit,
) {
    // [UI-1208-solid-starters] Same rule as the provider brand marks in
    // Settings: a filled silhouette, ONE flat hue, no container, no gradient.
    // The previous version wrapped a white stroke glyph in a gradient chip,
    // which is the app-icon idiom — next to Settings' solid vendor marks it
    // read as a screenshot from another app. Flattened here: the hue lives in
    // the shape itself, the tile stays paper.
    data class Starter(
        val labelRes: Int,
        val icon: ImageVector,
        val tint: Color,
    )

    // [UI-1205-starters] Glyphs picked for the sentence on the tile, not for
    // the noun: a sheet whose last bar is cut short (summarised, not annotated),
    // angle brackets (the plain "code" mark), a two-column table (options side
    // by side), and the folder itself.
    val starters = listOf(
        Starter(R.string.chat_empty_starter_1, AppIcons.SolidSummary, Color(0xFF3B7BE8)),
        Starter(R.string.chat_empty_starter_2, AppIcons.SolidCode, Color(0xFF6C4FE0)),
        Starter(R.string.chat_empty_starter_3, AppIcons.SolidTable, Color(0xFFD9822B)),
        Starter(R.string.chat_empty_starter_4, AppIcons.SolidFolder, Color(0xFF0E9B78)),
    )
    val tileShape = RoundedCornerShape(16.dp)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // [T-brand-mark-is-the-launcher-icon] The app's own icon, not a
        // hand-drawn gradient tile with a Material glyph in it.
        AppLauncherMark(size = 56.dp, cornerRadius = 18.dp)
        Spacer(Modifier.height(18.dp))
        Text(
            text = stringResource(R.string.chat_empty_greeting),
            fontSize = 21.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.2).sp,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.chat_empty_subtitle),
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        )
        Spacer(Modifier.height(22.dp))
        starters.chunked(2).forEachIndexed { index, pair ->
            if (index > 0) Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pair.forEach { starter ->
                    val label = stringResource(starter.labelRes)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                            .clip(tileShape)
                            // Wash + hairline, the same two-layer surface as the
                            // settings search field: the 4% fill alone is almost
                            // invisible on this paper background, so the 0.5dp
                            // edge is what makes the tile read as a card.
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f))
                            .border(
                                width = 0.5.dp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                shape = tileShape,
                            )
                            .clickable { onPick(label) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // 24dp, the size the provider brand marks use in
                        // Settings, and the glyph carries the hue itself.
                        Icon(
                            imageVector = starter.icon,
                            contentDescription = null,
                            tint = starter.tint,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.size(10.dp))
                        Text(
                            text = label,
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
