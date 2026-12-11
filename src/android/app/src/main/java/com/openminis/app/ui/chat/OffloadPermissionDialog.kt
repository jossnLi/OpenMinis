package com.openminis.app.ui.chat

import androidx.compose.ui.graphics.Color
import com.openminis.app.ui.theme.ios26LiquidGlass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.openminis.app.R
import com.openminis.app.offload.OffloadPermissionManager
import com.openminis.app.ui.components.MinisButton
import com.openminis.app.ui.components.MinisOutlinedButton
import com.openminis.app.ui.components.MinisTextButton

/**
 * Dialog shown when an ASK_ONCE tool requests permission.
 *
 * T338: three session-scoped options. None of them ever upgrade the
 * stored PermissionLevel — to make a permanent change the user goes
 * to Settings → Permissions and picks Bypass / Not Allowed there.
 *
 *   • Allow in this session — grant for the remaining session, no
 *     more prompts for this tool until the session ends.
 *   • Allow once            — grant only this call; next call re-prompts.
 *   • Deny in this session  — refuse + remember, so the agent can't
 *     spam the same dialog after the user already said no.
 *
 * Dismissing via tap-outside or system back maps to DENY_SESSION too;
 * a silent dismiss should not invite the agent to keep retrying.
 *
 * [T-chat-paper-dialog] Rebuilt on the app's paper dialog shell instead of a
 * Material `AlertDialog`: 22dp card on `surfaceContainerLow`, ink 17sp title,
 * 13.5sp/62% explanation, and the tool identity in a 10dp inset well (4% ink
 * wash + 0.5dp hairline) so "which tool is asking" is one object, not three
 * loose lines. The three session answers stack full-width, the deny stays the
 * only red.
 */
@Composable
fun OffloadPermissionDialog() {
    val request by OffloadPermissionManager.pendingRequest.collectAsState()
    val req = request ?: return

    val ink = MaterialTheme.colorScheme.onSurface
    val shape = RoundedCornerShape(22.dp)

    Dialog(
        onDismissRequest = {
            OffloadPermissionManager.respondToRequest(OffloadPermissionManager.Response.DENY_SESSION)
        },
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = true),
    ) {
        val liquidGlass = com.openminis.app.ui.theme.rememberLiquidGlassConfig()
        val glassShape = RoundedCornerShape(if (liquidGlass.enabled) 26.dp else 22.dp)
        Surface(
            shape = glassShape,
            color = if (liquidGlass.enabled) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow,
            shadowElevation = if (liquidGlass.enabled) 0.dp else 14.dp,
            modifier = if (liquidGlass.enabled) {
                Modifier.ios26LiquidGlass(
                    shape = glassShape,
                    style = liquidGlass.style,
                    elevation = 14.dp,
                    cornerRadiusHint = 26.dp,
                )
            } else {
                Modifier
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(22.dp)) {
                Text(
                    text = stringResource(R.string.offload_perm_dialog_title),
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ink,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.offload_perm_dialog_intro),
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                )
                Spacer(Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ink.copy(alpha = 0.04f))
                        .border(0.5.dp, ink.copy(alpha = 0.07f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = req.toolTitle,
                        fontSize = 14.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = ink,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = stringResource(R.string.offload_perm_dialog_tool_label, req.toolName),
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = req.description,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    color = ink.copy(alpha = 0.85f),
                )
                Spacer(Modifier.height(18.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Allow in this session — happy path goes first.
                    MinisButton(
                        onClick = { OffloadPermissionManager.respondToRequest(OffloadPermissionManager.Response.ALLOW_SESSION) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.offload_perm_allow_session))
                    }
                    // Allow once — no caching; next call re-prompts.
                    MinisOutlinedButton(
                        onClick = { OffloadPermissionManager.respondToRequest(OffloadPermissionManager.Response.ALLOW_ONCE) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.offload_perm_allow_once))
                    }
                    // Deny in this session — refuse + remember.
                    MinisTextButton(
                        onClick = { OffloadPermissionManager.respondToRequest(OffloadPermissionManager.Response.DENY_SESSION) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                    ) {
                        Text(stringResource(R.string.offload_perm_deny_session))
                    }
                }
            }
        }
    }
}
