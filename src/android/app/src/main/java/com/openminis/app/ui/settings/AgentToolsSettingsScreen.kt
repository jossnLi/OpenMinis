package com.openminis.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import com.openminis.app.ui.components.glass.MinisBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.agent.userask.UserAskSettings
import com.openminis.app.agent.userask.UserAskSettingsSpec
import com.openminis.app.tools.AgentToolSwitch
import com.openminis.app.ui.theme.AppIcons

/**
 * [T-tools-granular-switches] Settings › Agent Runtime › Tools — port of iOS
 * `ToolsSettingsView`.
 *
 * One switch per optional capability. The switches gate the tool SCHEMA, so a
 * disabled tool is not merely refused at call time — the model never sees it
 * and cannot plan around it. The remaining tools (shell, files, memory) are
 * core to the agent and deliberately have no switch.
 *
 * The title stays "Tools" in English to sit alongside Skills and Memory in the
 * Agent Runtime section; locales whose bare "tools" reads as hardware render
 * it as "available tools" instead.
 *
 * [T-paper-tools] Restyled onto the paper language: two cards, each a
 * capability and its caption, nothing else. The wait-length picker used to be
 * an M3 AlertDialog whose body was a bare Column of rows — a white box with a
 * different corner radius on the same screen as the cards — so it is now the
 * same bottom sheet the language picker uses.
 */
@Composable
fun AgentToolsSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var browserEnabled by remember {
        mutableStateOf(AgentToolSwitch.BROWSER.isEnabled(context))
    }
    var userAskEnabled by remember {
        mutableStateOf(UserAskSettings.isEnabled(context))
    }
    var userAskTimeout by remember {
        mutableStateOf(UserAskSettings.timeoutMinutes(context))
    }
    var userAskNotify by remember {
        mutableStateOf(UserAskSettings.notifyInBackground(context))
    }
    var showWaitPicker by remember { mutableStateOf(false) }

    SettingsScaffold(title = stringResource(R.string.settings_agent_tools), onBack = onBack) {
        SettingsSection(footer = stringResource(R.string.agent_tools_browser_footer)) {
            SettingsSwitchRow(
                title = stringResource(R.string.agent_tools_browser),
                // [T-paper-icons] Every row carries a glyph that names what it
                // switches: the page had no icons at all, so a row's only cue
                // was its wording.
                icon = AppIcons.Web,
                checked = browserEnabled,
                onCheckedChange = {
                    browserEnabled = it
                    AgentToolSwitch.BROWSER.setEnabled(context, it)
                },
                showDivider = false,
            )
        }
        // [T-port-user-ask] user_ask: on/off plus how long a question waits
        // (iOS ToolsSettingsView.userAskSections), and whether a question asked
        // while the app is away is posted as a notification.
        SettingsSection(footer = stringResource(R.string.user_ask_setting_footer)) {
            SettingsSwitchRow(
                title = stringResource(R.string.user_ask_setting_title),
                icon = AppIcons.ChatBubble,
                checked = userAskEnabled,
                onCheckedChange = {
                    userAskEnabled = it
                    UserAskSettings.setEnabled(context, it)
                },
                showDivider = userAskEnabled,
            )
            if (userAskEnabled) {
                SettingsValueRow(
                    title = stringResource(R.string.user_ask_setting_wait),
                    value = userAskWaitLabel(userAskTimeout),
                    icon = AppIcons.Timer,
                    onClick = { showWaitPicker = true },
                    showDivider = true,
                )
                SettingsSwitchRow(
                    title = stringResource(R.string.user_ask_setting_notify),
                    icon = AppIcons.Notifications,
                    checked = userAskNotify,
                    onCheckedChange = {
                        userAskNotify = it
                        UserAskSettings.setNotifyInBackground(context, it)
                    },
                    showDivider = false,
                )
            }
        }
        // [T-android-subagent-settings-parity] The agents switch is NOT here.
        //
        // It lives on Settings > Agents > Sub Agents, which is also where the
        // roster is configured — one place to look, and no second copy of the
        // switch to drift out of sync with it. Mirrors iOS, whose
        // ToolsSettingsView likewise only migrates the legacy key and shows no
        // agents row.
    }

    if (showWaitPicker) {
        WaitPickerSheet(
            selectedMinutes = userAskTimeout,
            onDismiss = { showWaitPicker = false },
            onPick = { minutes ->
                userAskTimeout = minutes
                UserAskSettings.setTimeoutMinutes(context, minutes)
                showWaitPicker = false
            },
        )
    }
}

/**
 * How long a question may wait, as the sheet the rest of settings uses: drag
 * handle, 19sp title, 52dp choice rows on the shared hairline. The selected row
 * carries the 82% ink tick — selection is a tone, never a colour.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WaitPickerSheet(
    selectedMinutes: Int,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
) {
    MinisBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 34.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)),
                )
            }
            Text(
                text = stringResource(R.string.user_ask_setting_wait),
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
            )
            // The choice rows carry their own 12dp inset; 4dp here puts the
            // labels on the sheet's 16dp text edge, title included.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, bottom = 12.dp),
            ) {
                UserAskSettingsSpec.TIMEOUT_CHOICES.forEachIndexed { index, minutes ->
                    SettingsChoiceRow(
                        title = userAskWaitLabel(minutes),
                        selected = minutes == selectedMinutes,
                        onSelect = { onPick(minutes) },
                        showDivider = index != UserAskSettingsSpec.TIMEOUT_CHOICES.lastIndex,
                    )
                }
            }
        }
    }
}

/** "5 min", or "Indefinitely" for 0. */
@Composable
private fun userAskWaitLabel(minutes: Int): String =
    if (minutes == 0) stringResource(R.string.user_ask_setting_indefinitely)
    else stringResource(R.string.user_ask_setting_minutes, minutes)
