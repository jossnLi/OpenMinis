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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
    // [UI-1206-starter-chips] One hue per suggestion, as a small gradient chip
    // with the glyph knocked out in white — the ChatGPT-starters reading the
    // user asked for: blue = document, violet = code, amber = weighing options,
    // green = files. The chip is the only container colour on the screen, and
    // the tile itself stays paper (4% wash + hairline), so the page keeps its
    // face while the four entries finally read as four different things.
    data class Starter(
        val labelRes: Int,
        val icon: ImageVector,
        val from: Color,
        val to: Color,
    )

    // [UI-1205-starters] Glyphs picked for the sentence on the tile, not for
    // the noun: a document with text lines (it is *read and summarised*, not
    // annotated, so EditNote's pencil was the wrong verb), angle brackets (the
    // plain "code" mark — Terminal's filled frame carried a console window that
    // read as a desktop app), a two-column table (options laid side by side),
    // and the folder itself.
    val starters = listOf(
        Starter(R.string.chat_empty_starter_1, AppIcons.TextSnippet, Color(0xFF8FB4FF), Color(0xFF3D6FE0)),
        Starter(R.string.chat_empty_starter_2, AppIcons.Code, Color(0xFFB59BFF), Color(0xFF6742E0)),
        Starter(R.string.chat_empty_starter_3, AppIcons.TableChart, Color(0xFFFFC978), Color(0xFFE07B1F)),
        Starter(R.string.chat_empty_starter_4, AppIcons.Folder, Color(0xFF6FE0BE), Color(0xFF0E9B78)),
    )
    val tileShape = RoundedCornerShape(16.dp)
    val chipShape = RoundedCornerShape(9.dp)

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
                        // 28dp chip, 9dp corner: reads as an app-tile mark, not
                        // as a filled row. Diagonal gradient, so the chip has a
                        // light source like every other surface on the page.
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(chipShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(starter.from, starter.to),
                                    ),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = starter.icon,
                                contentDescription = null,
                                tint = Color.White,
                                // 17dp in a 28dp chip keeps the same optical
                                // air as a 22dp icon in a 28dp settings row.
                                modifier = Modifier.size(17.dp),
                            )
                        }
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
