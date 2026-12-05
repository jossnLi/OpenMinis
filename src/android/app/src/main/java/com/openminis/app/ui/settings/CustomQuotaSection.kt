package com.openminis.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.data.model.ProviderInstance
import com.openminis.app.ui.components.MinisTextButton
import com.openminis.app.ui.components.SectionTextField
import com.openminis.app.ui.theme.AppIcons
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/**
 * [T-provider-custom-quota] A balance endpoint the USER supplies, for the long
 * tail of relays that are not OpenRouter / Sub2API / NewAPI shaped.
 *
 * The built-in quota machine ([com.openminis.app.quota.QuotaStore]) is a closed
 * set of per-vendor adapters; teaching it a new vendor shape for every relay is
 * not viable. This is the escape hatch, deliberately tiny: one GET, one dotted
 * JSON path, one unit label. It does not touch that machine at all — no subject,
 * no capability record, no refresh gate — because it must never be able to
 * break quota for the providers that do have a real adapter.
 */
data class CustomQuotaConfig(
    val url: String = "",
    val path: String = "",
    val unit: String = "",
) {
    val isConfigured: Boolean get() = url.isNotBlank()

    companion object {
        fun from(instance: ProviderInstance) = CustomQuotaConfig(
            url = instance.quotaApiUrl.orEmpty(),
            path = instance.quotaApiJsonPath.orEmpty(),
            unit = instance.quotaApiUnit.orEmpty(),
        )
    }
}

object CustomQuotaApi {
    /** One fetch outcome. [error] is user-facing; [value] is the resolved field. */
    data class Snapshot(val value: String?, val unit: String?, val error: String?)

    suspend fun fetch(config: CustomQuotaConfig, bearer: String?): Snapshot =
        withContext(Dispatchers.IO) {
            val url = config.url.trim()
            if (url.isBlank()) return@withContext Snapshot(null, config.unit, null)
            runCatching {
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.requestMethod = "GET"
                conn.connectTimeout = 10_000
                conn.readTimeout = 15_000
                conn.setRequestProperty("Accept", "application/json")
                // The relay's own balance endpoint is normally authorised by the
                // same key the chat requests use, so we do not ask for a second
                // secret that would then have to be stored and rotated.
                if (!bearer.isNullOrBlank()) {
                    conn.setRequestProperty("Authorization", "Bearer ${bearer.trim()}")
                }
                try {
                    val code = conn.responseCode
                    val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                    val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    if (code !in 200..299) {
                        Snapshot(null, config.unit, "HTTP $code")
                    } else {
                        val value = extract(body, config.path)
                        Snapshot(
                            value = value,
                            unit = config.unit,
                            error = if (value == null) "未找到字段" else null,
                        )
                    }
                } finally {
                    conn.disconnect()
                }
            }.getOrElse { Snapshot(null, config.unit, it.message ?: "请求失败") }
        }

    /**
     * Walks a dotted path (`data.balance`, `data.0.remain`) through whatever the
     * endpoint returned. A blank path means the body IS the number, which is
     * what most hand-rolled `return {"balance": 12}`-less endpoints do.
     */
    fun extract(body: String, path: String): String? {
        val root: Any = runCatching { JSONTokener(body).nextValue() }.getOrNull() ?: return null
        var node: Any? = root
        if (path.isNotBlank()) {
            for (segment in path.split('.')) {
                node = when (val current = node) {
                    is JSONObject -> {
                        if (!current.has(segment) || current.isNull(segment)) return null
                        current.get(segment)
                    }
                    is JSONArray -> {
                        val index = segment.toIntOrNull() ?: return null
                        current.opt(index) ?: return null
                    }
                    else -> return null
                }
            }
        }
        return when (val value = node) {
            null, JSONObject.NULL -> null
            is String -> value
            is Number, is Boolean -> value.toString()
            else -> null
        }
    }
}

/**
 * The three fields that define a custom balance endpoint. Shared by the
 * add-provider flow and the provider detail page so the two can never drift.
 */
@Composable
fun CustomQuotaConfigCard(
    config: CustomQuotaConfig,
    onChange: (CustomQuotaConfig) -> Unit,
) {
    SettingsCardBlock {
        SectionTextField(
            rowLabel = stringResource(R.string.provider_quota_custom_url),
            value = config.url,
            onValueChange = { onChange(config.copy(url = it)) },
            placeholder = "https://api.example.com/user/quota",
            singleLine = true,
        )
        SettingsHairline()
        SectionTextField(
            rowLabel = stringResource(R.string.provider_quota_custom_path),
            value = config.path,
            onValueChange = { onChange(config.copy(path = it)) },
            placeholder = "data.balance",
            singleLine = true,
        )
        SettingsHairline()
        SectionTextField(
            rowLabel = stringResource(R.string.provider_quota_custom_unit),
            value = config.unit,
            onValueChange = { onChange(config.copy(unit = it)) },
            placeholder = "USD",
            singleLine = true,
        )
    }
}

/**
 * The quota card for an instance with a custom endpoint. Deliberately the same
 * shape as the built-in card: one row, value on the right, tap to refresh.
 */
@Composable
fun CustomQuotaSection(
    instance: ProviderInstance,
    apiKey: String?,
    modifier: Modifier = Modifier,
) {
    val config = remember(instance.quotaApiUrl, instance.quotaApiJsonPath, instance.quotaApiUnit) {
        CustomQuotaConfig.from(instance)
    }
    if (!config.isConfigured) return

    var snapshot by remember(instance.id) { mutableStateOf<CustomQuotaApi.Snapshot?>(null) }
    var busy by remember(instance.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun refresh() {
        if (busy) return
        busy = true
        scope.launch {
            snapshot = CustomQuotaApi.fetch(config, apiKey)
            busy = false
        }
    }

    LaunchedEffect(instance.id, config.url) { refresh() }

    val unit = config.unit.ifBlank { stringResource(R.string.provider_quota_custom_value) }
    SettingsSection(
        header = stringResource(R.string.provider_quota_custom_title),
        footer = snapshot?.error ?: config.url,
        modifier = modifier,
    ) {
        SettingsRow(
            title = unit,
            icon = AppIcons.Payments,
            iconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
            onClick = { refresh() },
            showChevron = false,
            showDivider = false,
            trailing = {
                when {
                    busy -> CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                    snapshot?.value != null -> Text(
                        text = snapshot?.value.orEmpty(),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f),
                    )
                    snapshot?.error != null -> Text(
                        text = stringResource(R.string.provider_quota_custom_failed),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.error,
                    )
                    else -> Text(
                        text = stringResource(R.string.provider_quota_custom_tap_to_load),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                }
            },
        )
    }
}

/**
 * [T-provider-custom-quota] Configuring the endpoint after the provider exists.
 *
 * Read mode is one row, the same weight as every other value row on the page —
 * the endpoint is a detail, not a headline. Editing is explicit (tap, three
 * fields, 保存) rather than live-typed: calling updateInstance per keystroke
 * rewrites the entire provider config on every character, which is a disk write
 * storm plus a recomposition of every screen reading that StateFlow.
 */
@Composable
fun CustomQuotaEditorSection(
    instance: ProviderInstance,
    onSave: (CustomQuotaConfig) -> Unit,
) {
    var editing by remember(instance.id) { mutableStateOf(false) }
    var draft by remember(instance.id) { mutableStateOf(CustomQuotaConfig.from(instance)) }
    val configured = draft.isConfigured

    SettingsSection(
        header = stringResource(R.string.provider_quota_custom_section),
        footer = stringResource(R.string.provider_quota_custom_section_footer),
    ) {
        if (!editing) {
            SettingsRow(
                title = stringResource(R.string.provider_quota_custom_url),
                subtitle = if (configured) draft.url else stringResource(R.string.provider_quota_custom_not_set),
                icon = AppIcons.Payments,
                iconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                onClick = { editing = true },
                showDivider = false,
            )
        } else {
            CustomQuotaConfigCard(config = draft, onChange = { draft = it })
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                MinisTextButton(onClick = {
                    draft = CustomQuotaConfig.from(instance)
                    editing = false
                }) {
                    Text(stringResource(R.string.provider_quota_custom_cancel))
                }
                MinisTextButton(onClick = {
                    onSave(draft)
                    editing = false
                }) {
                    Text(
                        text = stringResource(R.string.provider_quota_custom_save),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
