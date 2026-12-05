package com.openminis.app.ui.settings

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.openminis.app.MinisApp
import com.openminis.app.R
import com.openminis.app.power.PowerOptimizationManager
import com.openminis.app.ui.theme.AppIcons

/**
 * T50 settings screen — surfaces the two pieces of background-keep-alive
 * state the user can fix from the OS but the app cannot:
 *
 *   1. Battery-optimisation exemption (`isIgnoringBatteryOptimizations`).
 *   2. OEM-specific autostart permission (Xiaomi/Huawei/OPPO/Vivo/Samsung).
 *
 * Both rows just deep-link to the right system settings page; the app
 * has no privileged way to flip these directly. The state for (1) is
 * polled on resume — when the user comes back from the system settings
 * dialog, the row updates to "already allowed".
 *
 * [perm-paper] Rewritten onto the settings primitives. Every row here used to
 * be its own white `surfaceContainerHigh` card holding a 28dp tinted icon
 * square — blue, purple, green, orange — under a local 12sp section label and a
 * local footer. That is four hues for four toggles that all answer the same
 * question ("what does Minis show while it works in the background?"), and it
 * was the last screen in Settings still not built from [SettingsSection].
 */
@Composable
fun BackgroundSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? Activity

    // T180-bg-notif: pull the BackgroundSettingsRepository off the
    // Application instance — keeps AppNavigation parameters unchanged
    // (no plumbing churn through the nav graph). MinisApp.onCreate is
    // guaranteed to have run before any composable composes.
    val app = context.applicationContext as MinisApp
    val backgroundRepo = app.backgroundSettingsRepository
    val taskNotificationsEnabled by backgroundRepo.taskNotificationsEnabled.collectAsState()
    val backgroundOverlayEnabled by backgroundRepo.backgroundOverlayEnabled.collectAsState()
    // [T-android-dynamic-island] Live-Updates toggle + device capability.
    val dynamicIslandEnabled by backgroundRepo.dynamicIslandEnabled.collectAsState()
    val scheduledCountdownLead by backgroundRepo.scheduledCountdownLead.collectAsState()

    var ignoringOptimizations by remember {
        mutableStateOf(PowerOptimizationManager.isIgnoringBatteryOptimizations(context))
    }
    var canDrawOverlays by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
                Settings.canDrawOverlays(context),
        )
    }
    // [T-android-dynamic-island] Re-probed on ON_RESUME (spec §3) so a
    // Live-Updates grant the user toggled in system settings is picked up
    // without an app restart.
    var dynamicIslandCapable by remember {
        mutableStateOf(
            com.openminis.app.service.DynamicIslandSupport.isDynamicIslandCapable(context),
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffectOnResume(lifecycleOwner) {
        ignoringOptimizations =
            PowerOptimizationManager.isIgnoringBatteryOptimizations(context)
        canDrawOverlays =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
                Settings.canDrawOverlays(context)
        // [T-android-island-capability-ttl] The user may have just
        // flipped Live Updates in system settings: drop the cached
        // answer so this re-probe really asks the platform.
        com.openminis.app.service.DynamicIslandSupport.invalidateCapabilityCache()
        dynamicIslandCapable =
            com.openminis.app.service.DynamicIslandSupport.isDynamicIslandCapable(context)
    }

    val vendor = remember { PowerOptimizationManager.Vendor.current() }
    val needsOemGuidance = remember { PowerOptimizationManager.needsOemAutostartGuidance() }

    SettingsScaffold(
        title = stringResource(R.string.bg_section_header),
        onBack = onBack,
    ) {
        // T180-bg-notif: Task Notifications toggle. Mirrors iOS
        // EnhancedBackgroundSettingsView's first section (the toggle
        // ships ON to match iOS default — see
        // BackgroundSettingsRepository.DEFAULT_TASK_NOTIFICATIONS).
        //
        // T-bg-overlay phase 2: floating tool-status overlay. Tapping ON
        // without SYSTEM_ALERT_WINDOW deep-links to "Display over other apps";
        // canDrawOverlays is re-polled on ON_RESUME.
        //
        // [T-android-dynamic-island] Live Updates. Only interactive when the
        // device is capable (Android 16+ with the per-app Live-Updates grant);
        // when ON it REPLACES the floating overlay.
        //
        // [FIX-261025-03] Countdown lead for a waiting scheduled task.
        SettingsSection(
            header = stringResource(R.string.settings_section_notifications),
            footer = stringResource(R.string.bg_notifications_footer),
        ) {
            SettingsSwitchRow(
                icon = AppIcons.NotificationsActive,
                title = stringResource(R.string.settings_task_notifications),
                checked = taskNotificationsEnabled,
                onCheckedChange = { backgroundRepo.setTaskNotificationsEnabled(it) },
            )

            // [T-android-overlay-toggle-reflects-intent] The switch reflects the
            // user's PERSISTED intent, not the derived ready-state: a user who
            // tapped ON but never granted SYSTEM_ALERT_WINDOW came back to a
            // switch that read OFF, concluded it "wouldn't stay on", and never
            // connected that to the missing permission. With the intent kept ON,
            // the subtitle below is the actionable signal instead.
            SettingsSwitchRow(
                icon = AppIcons.Layers,
                title = stringResource(R.string.settings_bg_overlay),
                subtitle = if (!canDrawOverlays && backgroundOverlayEnabled) {
                    stringResource(R.string.settings_bg_overlay_permission_needed)
                } else {
                    null
                },
                checked = backgroundOverlayEnabled,
                onCheckedChange = { wanted ->
                    if (wanted && !canDrawOverlays) {
                        try {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + context.packageName),
                            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                            context.startActivity(intent)
                        } catch (_: Throwable) {
                            // Fallback: open generic overlay settings screen.
                            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                                .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                            try { context.startActivity(intent) } catch (_: Throwable) {}
                        }
                        // Persist the user's intent so when they return
                        // with the grant in place, the overlay turns on
                        // immediately (canDrawOverlays re-polls on
                        // ON_RESUME — see the effect above).
                        backgroundRepo.setBackgroundOverlayEnabled(true)
                    } else {
                        backgroundRepo.setBackgroundOverlayEnabled(wanted)
                    }
                },
            )

            // The unsupported case used to be a footer paragraph under a row
            // that could not move; as a subtitle it sits on the dead switch it
            // is explaining.
            // [perm-icons] Was Fullscreen (four expand arrows), which reads as
            // "make it bigger"; the feature is the pill at the top of the
            // screen, so the glyph is now a phone with that pill.
            SettingsSwitchRow(
                icon = AppIcons.DynamicIsland,
                title = stringResource(R.string.settings_dynamic_island),
                subtitle = if (!dynamicIslandCapable) {
                    stringResource(R.string.settings_dynamic_island_unsupported)
                } else {
                    null
                },
                checked = dynamicIslandEnabled && dynamicIslandCapable,
                enabled = dynamicIslandCapable,
                onCheckedChange = { backgroundRepo.setDynamicIslandEnabled(it) },
            )

            val countdownLabels = listOf(
                stringResource(R.string.settings_scheduled_countdown_off),
                pluralStringResource(R.plurals.settings_scheduled_countdown_minutes, 1, 1),
                pluralStringResource(R.plurals.settings_scheduled_countdown_minutes, 5, 5),
                pluralStringResource(R.plurals.settings_scheduled_countdown_minutes, 15, 15),
                stringResource(R.string.settings_scheduled_countdown_always),
            )
            var countdownMenu by remember { mutableStateOf(false) }
            Box {
                SettingsValueRow(
                    icon = AppIcons.Timer,
                    title = stringResource(R.string.settings_scheduled_countdown),
                    value = countdownLabels.getOrNull(scheduledCountdownLead).orEmpty(),
                    onClick = { countdownMenu = true },
                    showDivider = false,
                )
                DropdownMenu(
                    expanded = countdownMenu,
                    onDismissRequest = { countdownMenu = false },
                ) {
                    countdownLabels.forEachIndexed { i, label ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            trailingIcon = {
                                if (i == scheduledCountdownLead) {
                                    Icon(AppIcons.CheckBox, contentDescription = null)
                                }
                            },
                            onClick = {
                                countdownMenu = false
                                backgroundRepo.setScheduledCountdownLead(i)
                            },
                        )
                    }
                }
            }
        }

        SettingsSection(
            header = stringResource(R.string.battery_opt_section_title),
            footer = stringResource(R.string.battery_opt_section_footer),
        ) {
            SettingsRow(
                icon = AppIcons.BatteryFull,
                title = stringResource(R.string.battery_opt_row_title),
                subtitle = if (ignoringOptimizations) {
                    stringResource(R.string.battery_opt_already_exempt)
                } else {
                    stringResource(R.string.battery_opt_request_subtitle)
                },
                // Exempt is the healthy state and reads as plain ink; "still
                // restricted" is the one thing on this page that needs acting on.
                subtitleColor = if (ignoringOptimizations) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.error
                },
                onClick = {
                    if (!ignoringOptimizations && activity != null) {
                        PowerOptimizationManager.requestBatteryOptimizationExemption(activity)
                    }
                },
                showDivider = false,
            )
        }

        if (needsOemGuidance) {
            SettingsSection(
                header = stringResource(R.string.rom_autostart_section_title),
                footer = stringResource(R.string.rom_autostart_section_footer, vendor.displayName),
            ) {
                SettingsRow(
                    // [perm-icons] PhoneAndroid said "a phone", which is also
                    // what the Shizuku device row says; autostart is about
                    // coming back after a reboot.
                    icon = AppIcons.RestartAlt,
                    title = stringResource(R.string.rom_autostart_row_title),
                    subtitle = stringResource(
                        R.string.rom_autostart_row_subtitle,
                        vendor.displayName,
                    ),
                    onClick = {
                        if (activity != null) {
                            val ok = PowerOptimizationManager.openOemAutostartSettings(activity)
                            if (!ok) PowerOptimizationManager.openAppDetailsSettings(activity)
                        }
                    },
                    showDivider = false,
                )
            }
        }
    }
}

/**
 * [perm-paper] The ON_RESUME re-poll, extracted so the screen body reads as
 * sections instead of a lifecycle observer wrapped around them.
 */
@Composable
private fun LaunchedEffectOnResume(owner: androidx.lifecycle.LifecycleOwner, block: () -> Unit) {
    androidx.compose.runtime.LaunchedEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) block()
        }
        owner.lifecycle.addObserver(observer)
    }
}
