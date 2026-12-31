package com.openminis.app.ui.components

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.openminis.app.R
import com.openminis.app.ui.components.MinisTextButton
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.ios26LiquidGlass
import com.openminis.app.ui.theme.rememberLiquidGlassConfig

/**
 * App-wide confirmation dialog.
 *
 * [T-mainflow-p10] Rebuilt on the newer dialog spec: a 22dp card with a soft
 * shadow instead of Material's flat tonal elevation, a 17sp/SemiBold title, a
 * 13.5sp explanation at 62% and a destructive glyph block above the title.
 *
 * The previous version leaned on `titleLarge` (22sp) and 24dp insets, which
 * read as an oversized Material card next to the rest of the app's 13–17sp
 * type ramp. Button semantics — order, neutral slot, destructive tint — are
 * unchanged, so every existing caller keeps its behaviour.
 */
@Composable
fun MinisAlertDialog(
    onDismissRequest: () -> Unit,
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    text: String? = null,
    dismissText: String = stringResource(R.string.cancel),
    isDestructive: Boolean = false,
    onDismiss: () -> Unit = onDismissRequest,
    /**
     * Optional third action, rendered between dismiss and confirm. When set,
     * the buttons stack vertically instead of sitting in a row: three labels
     * of real length (the pre-send compact prompt's "Compact & Enable
     * Auto-Compact" is 29 chars, and its zh translations are similar) do not
     * fit side by side on a phone, and a Row would either clip them or shrink
     * the text. Callers that pass nothing keep the original two-button row.
     */
    neutralText: String? = null,
    onNeutral: (() -> Unit)? = null,
    /**
     * The neutral action's color; null keeps the confirm button's. Lets a
     * dialog put a safe primary choice beside a destructive confirm
     * ([T-stop-choice]: "Stop Current Tool Only" next to a red "Stop All").
     */
    neutralColor: Color? = null,
    /**
     * Set false for a one-button acknowledgement ("OK"): a result message has
     * nothing to dismiss *from*, and offering both "Cancel" and "OK" on it
     * asked the user to choose between two ways of closing the same box.
     */
    showDismiss: Boolean = true,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = true),
    ) {
        val liquidGlass = rememberLiquidGlassConfig()
        val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
        val dialogView = LocalView.current
        SideEffect {
            val window = (dialogView.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            if (liquidGlass.enabled) {
                window.setDimAmount(0.22f)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    window.attributes = window.attributes.apply {
                        blurBehindRadius = 24
                    }
                }
            } else {
                window.setDimAmount(0.45f)
            }
        }
        val dialogShape = RoundedCornerShape(if (liquidGlass.enabled) 28.dp else 22.dp)
        Surface(
            shape = dialogShape,
            color = if (liquidGlass.enabled) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow,
            shadowElevation = if (liquidGlass.enabled) 0.dp else 14.dp,
            modifier = if (liquidGlass.enabled) {
                Modifier.ios26LiquidGlass(
                    shape = dialogShape,
                    style = liquidGlass.style,
                    elevation = 16.dp,
                    cornerRadiusHint = 28.dp,
                )
            } else {
                Modifier
            },
        ) {
            val innerModifier = if (liquidGlass.enabled) {
                Modifier
                    .fillMaxWidth()
                    .padding(10.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (isDark) Color(0xFF1D2029).copy(alpha = 0.72f)
                        else Color.White.copy(alpha = 0.76f),
                    )
            } else {
                Modifier.fillMaxWidth()
            }
            Column(modifier = innerModifier) {
                if (isDestructive) {
                    // [chats-v2-dialog] The glyph used to sit alone in a 34dp
                    // error-tinted rounded square ABOVE the title, which read as
                    // a detached decoration plus a separate sentence. Inline it
                    // with the title instead: one header block, one reading
                    // start, and the red already carries the warning.
                    Row(
                        modifier = Modifier
                            .padding(start = 22.dp, end = 22.dp, top = 22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(21.dp),
                        )
                        Text(
                            text = title,
                            fontSize = 17.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                } else {
                    Spacer(Modifier.height(22.dp))
                    Text(
                        text = title,
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 22.dp),
                    )
                }
                if (text != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = text,
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                        modifier = Modifier.padding(horizontal = 22.dp),
                    )
                }
                Spacer(Modifier.height(18.dp))
                val confirmColor = if (isDestructive) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                }
                if (neutralText != null && onNeutral != null) {
                    // Stacked layout. Order runs least-committal first
                    // (dismiss) down to the most specific action, so the
                    // primary choice sits closest to the thumb.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        if (showDismiss) {
                            MinisTextButton(onClick = onDismiss) {
                                Text(dismissText)
                            }
                        }
                        MinisTextButton(onClick = onConfirm) {
                            Text(text = confirmText, color = confirmColor)
                        }
                        MinisTextButton(onClick = onNeutral) {
                            Text(
                                text = neutralText,
                                color = neutralColor ?: confirmColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (showDismiss) {
                            MinisTextButton(onClick = onDismiss) {
                                Text(dismissText)
                            }
                            Spacer(Modifier.width(6.dp))
                        }
                        MinisTextButton(onClick = onConfirm) {
                            Text(text = confirmText, color = confirmColor)
                        }
                    }
                }
            }
        }
    }
}
