package com.openminis.app.ui.sandbox

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.openminis.app.R
import com.openminis.app.sandbox.ContainerDns
import com.openminis.app.sandbox.ContainerDns.DnsMode
import com.openminis.app.sandbox.RootfsManager
import com.openminis.app.ui.components.MinisButton
import com.openminis.app.ui.settings.SettingsChoiceRow
import com.openminis.app.ui.settings.SettingsTextArea
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * [T-container-network-dns] (OpenMinis#396) Settings > Rootfs > Container
 * Network: whether the sandbox's resolv.conf follows the system DNS (Auto,
 * the default) or lists exactly the servers the user enters (Custom).
 *
 * Mode changes apply at once; the server list applies on Save, and only when
 * every entry is a valid IPv4 / IPv6 literal, so a typo can never reach
 * resolv.conf. Custom with no saved server keeps following the system (see
 * ContainerDns.plan) — the footer line always says which one is in effect.
 * Storage is shared with minis-config (`network.dnsMode`,
 * `network.dnsCustomServers`).
 *
 * [net-paper] Two M3 ListItems with RadioButtons and a raw OutlinedTextField
 * became the same primitives as the rest of Settings: choice rows (label +
 * one-line reason + ink check), a labelled text area, and the standard filled
 * button. The radio pair said "one of these" twice — once by the control, once
 * by the label — and the ListItem underneath painted a second container inside
 * the card that already had one.
 */
@Composable
internal fun ContainerNetworkSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var mode by remember { mutableStateOf(ContainerDns.mode(context)) }
    var savedServers by remember { mutableStateOf(ContainerDns.rawServers(context)) }
    var draft by remember { mutableStateOf(savedServers) }
    var effective by remember { mutableStateOf(ContainerDns.plan(context)) }

    val parsed = ContainerDns.parse(draft)
    val savedMsg = stringResource(R.string.rootfs_dns_saved)

    /** Persist, rewrite resolv.conf off the main thread, refresh the footer. */
    fun persist(newMode: DnsMode, servers: String, toast: Boolean) {
        ContainerDns.save(context, newMode, servers)
        mode = newMode
        savedServers = ContainerDns.rawServers(context)
        scope.launch {
            withContext(Dispatchers.IO) { runCatching { RootfsManager.getInstance(context).refreshDns() } }
            effective = ContainerDns.plan(context)
            if (toast) Toast.makeText(context, savedMsg, Toast.LENGTH_SHORT).show()
        }
    }

    Column {
        SettingsChoiceRow(
            title = stringResource(R.string.rootfs_dns_auto),
            subtitle = stringResource(R.string.rootfs_dns_auto_desc),
            selected = mode == DnsMode.AUTO,
            onSelect = { if (mode != DnsMode.AUTO) persist(DnsMode.AUTO, savedServers, toast = false) },
        )
        SettingsChoiceRow(
            title = stringResource(R.string.rootfs_dns_custom),
            subtitle = stringResource(R.string.rootfs_dns_custom_desc),
            selected = mode == DnsMode.CUSTOM,
            onSelect = { if (mode != DnsMode.CUSTOM) persist(DnsMode.CUSTOM, savedServers, toast = false) },
            showDivider = mode == DnsMode.CUSTOM,
        )

        if (mode == DnsMode.CUSTOM) {
            Column(Modifier.padding(vertical = 10.dp)) {
                SettingsTextArea(
                    label = stringResource(R.string.rootfs_dns_servers),
                    value = draft,
                    onValueChange = { draft = it },
                    minLines = 3,
                    isError = !parsed.isValid,
                    placeholder = "223.5.5.5\n2400:3200::1",
                )
                Text(
                    text = when {
                        !parsed.isValid -> stringResource(R.string.rootfs_dns_invalid, parsed.invalid.joinToString(", "))
                        parsed.servers.isEmpty() -> stringResource(R.string.rootfs_dns_empty)
                        parsed.servers.size > ContainerDns.RESOLVER_MAX_SERVERS ->
                            stringResource(R.string.rootfs_dns_too_many, ContainerDns.RESOLVER_MAX_SERVERS)
                        else -> stringResource(R.string.rootfs_dns_servers_hint)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (!parsed.isValid) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                )
                val normalizedDraft = parsed.servers.joinToString("\n")
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MinisButton(
                        onClick = { persist(DnsMode.CUSTOM, draft, toast = true); draft = normalizedDraft },
                        enabled = parsed.isValid && normalizedDraft != savedServers,
                    ) { Text(stringResource(R.string.rootfs_dns_save)) }
                }
            }
        }

        // Which one is in effect right now — Custom with an empty list still
        // follows the system, so the mode alone does not answer it.
        Text(
            when (val p = effective) {
                is ContainerDns.Plan.Custom -> stringResource(R.string.rootfs_dns_effective_custom, p.servers.joinToString(", "))
                ContainerDns.Plan.System -> stringResource(R.string.rootfs_dns_effective_system)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}
