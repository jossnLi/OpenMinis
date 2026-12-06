package com.openminis.app.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.ui.components.MinisButton

/**
 * [T-picker-confirm-bar] The one way a multi-select picker leaves the screen.
 *
 * These pickers used to keep the confirm action in the top bar, next to a
 * "取消" that the back arrow already did: a text button and a disabled
 * count-pill wedged into the right end of a 56dp header. It put the screen's
 * only action where the thumb isn't, made the header read as a form toolbar,
 * and the pill had to shrink its own label to fit beside 取消 — so the button
 * that adds models was the smallest text on a page of model names.
 *
 * A fixed bar at the bottom keeps the action in reach and gives the count a
 * full-width button to be written in. It is a footer, not a floating card: a
 * hairline separates it from the list, and the button is the ink one — enabled
 * is warm ink on paper, disabled is 8% ink wash so an empty selection looks
 * like "not yet" instead of a greyed-out primary blue.
 *
 * @param count how many rows are selected.
 * @param countLabel formatted with [count] when something is selected, e.g.
 *        "添加 %d 个模型".
 * @param idleLabel shown while nothing is selected, naming the action rather
 *        than reporting a zero count.
 */
@Composable
internal fun SettingsConfirmBar(
    count: Int,
    @StringRes countLabel: Int,
    @StringRes idleLabel: Int,
    onClick: () -> Unit,
) {
    val enabled = count > 0
    Surface(color = MaterialTheme.colorScheme.background) {
        Column {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            )
            MinisButton(
                onClick = onClick,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                shape = RoundedCornerShape(12.dp),
                colors = if (enabled) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.onSurface,
                        contentColor = MaterialTheme.colorScheme.surface,
                    )
                } else {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    )
                },
                elevation = null,
            ) {
                Text(
                    text = if (enabled) {
                        stringResource(countLabel, count)
                    } else {
                        stringResource(idleLabel)
                    },
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}
