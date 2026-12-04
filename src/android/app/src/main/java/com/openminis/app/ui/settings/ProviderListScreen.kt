package com.openminis.app.ui.settings

import com.openminis.app.ui.theme.AppIcons
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.material3.Surface
import androidx.compose.runtime.key
import sh.calvin.reorderable.ReorderableColumn
import com.openminis.app.data.model.ProviderInstance
import com.openminis.app.data.repository.ProviderRepository
import com.openminis.app.ui.components.MinisAlertDialog
import com.openminis.app.ui.components.SwipeRowAction
import com.openminis.app.ui.components.SwipeRowActions
import com.openminis.app.ui.components.safeLaunchPicker
import com.openminis.app.logging.AppLogger
import com.openminis.app.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProviderListScreen(
    providerRepository: ProviderRepository,
    onBack: () -> Unit,
    onAddProvider: () -> Unit,
    onProviderClick: (String) -> Unit,
    onVoiceServiceClick: (String) -> Unit = {},
) {
    val config by providerRepository.config.collectAsState()
    val instances = config.instances
    val context = LocalContext.current

    var showMenu by remember { mutableStateOf(false) }
    // [T-android-swipe-row-actions] Pending swipe-delete target. Held here
    // rather than per-row so the confirmation survives the row being
    // recomposed/reordered underneath it.
    var instanceToDelete by remember {
        mutableStateOf<com.openminis.app.data.model.ProviderInstance?>(null)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val mime = context.contentResolver.getType(uri).orEmpty()
        val name = ProviderImportZip.queryDisplayName(context, uri).orEmpty()
        val looksLikeZip = mime == "application/zip" ||
            mime == "application/x-zip-compressed" ||
            name.lowercase().endsWith(".zip")
        try {
            if (looksLikeZip) {
                val toastFailed = context.getString(R.string.import_zip_extract_failed)
                val toastNoSupported = context.getString(R.string.import_zip_no_supported)
                ProviderImportZip.importFromZip(
                    context = context,
                    uri = uri,
                    onImportSingle = { jsonStr -> providerRepository.importInstanceJSON(jsonStr) },
                    onExtractFailed = { Toast.makeText(context, toastFailed, Toast.LENGTH_SHORT).show() },
                    onNoSupported = { Toast.makeText(context, toastNoSupported, Toast.LENGTH_SHORT).show() },
                    onSummary = { ok, total ->
                        val msg = context.getString(R.string.import_zip_summary, ok, total)
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    },
                )
            } else {
                val jsonStr = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
                if (jsonStr != null) {
                    val label = providerRepository.importInstanceJSON(jsonStr)
                    if (label != null) {
                        Toast.makeText(context, "Imported provider \"$label\"", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Invalid provider configuration file", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Failed to read file", Toast.LENGTH_SHORT).show()
        }
    }

    SettingsScaffold(
        title = stringResource(R.string.provider_list_providers),
        onBack = onBack,
        actions = {
            IconButton(onClick = { showMenu = true }) {
                Icon(
                    AppIcons.Add,
                    contentDescription = stringResource(R.string.provider_list_add_provider),
                    tint = Color(0xFF2E8BEF),
                )
            }
        },
    ) {
        if (instances.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(start = 16.dp, end = 16.dp, top = 30.dp, bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ProvidersEmptyMark(modifier = Modifier.size(52.dp))
                Text(
                    text = stringResource(R.string.provider_list_no_providers_configured),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.provider_list_add_a_provider_to_get_started),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF171D1C))
                        .clickable(onClick = onAddProvider),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.provider_list_add_provider),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                    )
                }
            }
        } else {
            // [T-provider-list-status-sections] Sections are STATUS, not
            // provider type. Grouping by type meant a router with two OpenAI
            // instances and one Anthropic instance got three cards — one per
            // type — and the only signal that something needed attention was a
            // small coloured dot inside each row. Splitting connected from
            // needs-attention puts every healthy provider in one calm block and
            // every broken one in a short block the user can act on top-down.
            val currentInstanceId = providerRepository.lastUsedVisibleEntry()?.providerInstanceId
            val connectedRows = instances.filter { it.isEnabled && instanceIsConfigured(providerRepository, context, it) }
            val attentionRows = instances.filterNot { it.isEnabled && instanceIsConfigured(providerRepository, context, it) }

            if (connectedRows.isNotEmpty()) {
                ProviderInstanceSection(
                    header = stringResource(R.string.provider_section_connected, connectedRows.size),
                    rows = connectedRows,
                    providerRepository = providerRepository,
                    currentInstanceId = currentInstanceId,
                    onProviderClick = onProviderClick,
                    onDeleteRequest = { instanceToDelete = it },
                )
            }
            if (attentionRows.isNotEmpty()) {
                ProviderInstanceSection(
                    header = stringResource(R.string.provider_section_needs_attention, attentionRows.size),
                    rows = attentionRows,
                    providerRepository = providerRepository,
                    currentInstanceId = currentInstanceId,
                    onProviderClick = onProviderClick,
                    onDeleteRequest = { instanceToDelete = it },
                )
            }
        }

        // [T-android-provider-voice] Voice Services: runtime shadow mirror of
        // every enabled instance that owns audio-modality models (mirrors iOS
        // ProviderInstancesView's Voice Services section). Rows are read-only
        // views onto the underlying instance — no stored entity.
        val shadows = remember(config) { providerRepository.shadowVoiceProviders() }
        if (shadows.isNotEmpty()) {
            SettingsSection(
                header = stringResource(R.string.provider_section_voice, shadows.size),
                footer = if (providerRepository.hasFoldedShadowDuplicates()) {
                    stringResource(R.string.voice_services_duplicate_hint)
                } else {
                    null
                },
            ) {
                shadows.forEachIndexed { index, shadow ->
                    val providerType = instances.firstOrNull { it.id == shadow.instanceId }?.providerType
                    ShadowVoiceRow(
                        shadow = shadow,
                        providerType = providerType,
                        onClick = { onVoiceServiceClick(shadow.instanceId) },
                    )
                    if (index < shadows.size - 1) {
                        val divider = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 50.dp, end = 8.dp)
                                .height(0.5.dp)
                                .background(divider),
                        )
                    }
                }
            }
        }

        // Ghost "add provider" row at the tail of the list: the header "+" does
        // the same thing, but the flow of the page (read providers → add one)
        // deserves a target at the end of the list, where the eye already is.
        // Suppressed while the list is empty: the empty state already offers the
        // same action as a primary button, and two entries stacked on one screen
        // read as a duplicated control.
        if (instances.isNotEmpty()) {
            AddProviderGhostRow(onClick = onAddProvider)
        }

        if (instances.isNotEmpty()) {
            val totalModels = instances.sumOf { providerRepository.visibleEntries(it.id).size }
            Text(
                text = stringResource(R.string.provider_list_summary, instances.size, totalModels),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.padding(start = 22.dp, end = 16.dp, top = 10.dp),
            )
        }
        Spacer(Modifier.height(80.dp))
    }

    if (showMenu) {
        ModalBottomSheet(
            onDismissRequest = { showMenu = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(modifier = Modifier.padding(bottom = 32.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            showMenu = false
                            onAddProvider()
                        }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        AppIcons.Add,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = Color(0xFF2E8BEF),
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(stringResource(R.string.provider_list_add_provider), style = MaterialTheme.typography.bodyLarge)
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            showMenu = false
                            importLauncher.safeLaunchPicker(
                                arrayOf(
                                    "application/json",
                                    "application/zip",
                                    "application/x-zip-compressed",
                                ),
                                context,
                                "ProviderList",
                            )
                        }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        AppIcons.FileDownload,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = Color(0xFF2FB457),
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(stringResource(R.string.provider_list_import_provider), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }

    // [T-android-swipe-row-actions] Same dialog copy and same repository call as
    // ProviderDetailScreen's "Delete Provider" button, so swipe-delete and
    // detail-delete cannot drift apart.
    instanceToDelete?.let { target ->
        MinisAlertDialog(
            onDismissRequest = { instanceToDelete = null },
            title = stringResource(R.string.provider_detail_delete_provider),
            text = stringResource(
                R.string.provider_detail_delete_provider_confirm,
                target.label,
            ),
            confirmText = stringResource(R.string.common_delete),
            isDestructive = true,
            onConfirm = {
                providerRepository.removeInstance(target.id)
                AppLogger.info(
                    "ProviderList",
                    "Deleted provider instance ${target.id} (${target.label}) via swipe",
                )
                instanceToDelete = null
            },
        )
    }
}

/**
 * One status section: a card of draggable provider rows.
 *
 * [T-android-provider-reorder] Long-press a row to drag it within its section
 * (mirrors iOS ProviderInstancesView's .onMove).
 *
 * ReorderableColumn — not the LazyColumn variant used by ModelGroupsScreen —
 * because this screen renders inside SettingsScaffold's verticalScroll Column,
 * and the lazy variant needs a LazyListState. Converting the whole screen to a
 * LazyColumn would churn the empty state and the Voice Services section for no
 * user-visible gain.
 *
 * `localOrder` holds the live order during the drag so the rows follow the
 * finger; it re-syncs whenever the repository emits (keyed on the ids) so an
 * external change — an import, a delete — is not overwritten by a stale copy.
 */
@Composable
private fun ProviderInstanceSection(
    header: String,
    rows: List<ProviderInstance>,
    providerRepository: ProviderRepository,
    currentInstanceId: String?,
    onProviderClick: (String) -> Unit,
    onDeleteRequest: (ProviderInstance) -> Unit,
) {
    val context = LocalContext.current
    SettingsSection(header = header) {
        var localOrder by remember(rows.map { it.id }) {
            mutableStateOf(rows)
        }
        ReorderableColumn(
            list = localOrder,
            onSettle = { fromIndex, toIndex ->
                localOrder = localOrder.toMutableList().apply {
                    add(toIndex, removeAt(fromIndex))
                }
                // Commit only THIS section's ids: reorderInstances keeps every
                // unmentioned instance in its existing relative position, so
                // other sections are untouched.
                providerRepository.reorderInstances(localOrder.map { it.id })
            },
        ) { index, instance, isDragging ->
            key(instance.id) {
                val modelCount = providerRepository.visibleEntries(instance.id).size
                val isConfigured = instanceIsConfigured(providerRepository, context, instance)
                val needsReauth = instanceNeedsReauth(context, instance)
                // Lift the dragged row above its neighbours so it reads as
                // "picked up" (matches ModelGroupsScreen).
                val elevation by animateDpAsState(
                    targetValue = if (isDragging) 4.dp else 0.dp,
                    label = "provider_drag_elevation",
                )
                // [ISS-040b] One Column per row: ReorderableColumn wraps each
                // item in Box(contentAlignment = TopStart) (reorderable 2.4.0,
                // checked in its bytecode), so a divider emitted next to the
                // Surface was stacked ON TOP of the row's first pixel line
                // instead of below it - a line over the card's top edge, and
                // none before the last row. The divider now sits above every
                // row but the first, giving exactly N-1 lines between N rows.
                Column {
                    if (providerRowHasDividerAbove(index)) {
                        val divider = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 50.dp, end = 8.dp)
                                .height(0.5.dp)
                                .background(divider),
                        )
                    }
                    Surface(
                        shadowElevation = elevation,
                        color = Color.Transparent,
                        modifier = Modifier.longPressDraggableHandle(),
                    ) {
                        // [T-android-swipe-row-actions] Swipe left for
                        // Edit / Delete. Edit reuses the same
                        // onProviderClick the tap already uses, and
                        // Delete routes through the SAME confirmation +
                        // removeInstance() the detail screen's "Delete
                        // Provider" button uses — no second delete path.
                        //
                        // Sits INSIDE longPressDraggableHandle, not
                        // around it: the handle needs to stay attached
                        // to the row the user presses, and the two
                        // gestures separate by axis (see SwipeRowActions).
                        SwipeRowActions(
                            actions = listOf(
                                SwipeRowAction(
                                    label = stringResource(R.string.common_edit),
                                    icon = AppIcons.Edit,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    onClick = { onProviderClick(instance.id) },
                                ),
                                SwipeRowAction(
                                    label = stringResource(R.string.common_delete),
                                    icon = AppIcons.Delete,
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    onClick = { onDeleteRequest(instance) },
                                ),
                            ),
                        ) {
                            ProviderInstanceRow(
                                instance = instance,
                                modelCount = modelCount,
                                isConfigured = isConfigured,
                                needsReauth = needsReauth,
                                isCurrent = instance.id == currentInstanceId,
                                onClick = { onProviderClick(instance.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * A provider row: 24dp brand mark, name + a one-line fact, and a right-hand
 * cluster of status chip + chevron.
 *
 * ## Why the API key left the row
 *
 * The row used to read `API Key · sk-proj-…f3a2` on every instance. It cost a
 * third line, it was truncated at every realistic label length, and it told the
 * user nothing they could act on — the key is only ever inspected on the detail
 * screen. The second line now answers the question the list is actually asked:
 * how many models this provider contributes (or, for a custom endpoint, which
 * host it points at), plus the one exception worth surfacing inline.
 *
 * ## Why the chip hugs the chevron
 *
 * The chip used to sit in a fixed-width track so chips of different widths
 * lined up on their LEFT edge — which left a dead gap between a narrow chip
 * ("Disabled") and the chevron. It is now sized to content and flushed right
 * against the chevron, so the whole cluster forms one right-aligned block and
 * every chip's right edge shares a column.
 */
@Composable
private fun ProviderInstanceRow(
    instance: ProviderInstance,
    modelCount: Int,
    isConfigured: Boolean,
    needsReauth: Boolean = false,
    isCurrent: Boolean = false,
    onClick: () -> Unit,
) {
    val subtitle = providerRowSubtitle(
        instance = instance,
        modelCount = modelCount,
        needsReauth = needsReauth,
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .height(58.dp)
            .padding(start = 14.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProviderBrandMark(instance.providerType)

        Spacer(Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = instance.label,
                style = MaterialTheme.typography.bodyLarge,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 11.5.sp,
                color = if (needsReauth) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Right cluster: status chip (only when something is wrong, or when
        // this is the provider the last message used) + chevron. Health is
        // silent otherwise — a healthy provider needs no badge telling the user
        // it is healthy.
        when {
            needsReauth -> {
                ProviderStatusChip(
                    text = stringResource(R.string.provider_list_sign_in_again),
                    container = MaterialTheme.colorScheme.errorContainer,
                    content = MaterialTheme.colorScheme.onErrorContainer,
                )
                Spacer(Modifier.width(6.dp))
            }
            !instance.isEnabled -> {
                ProviderStatusChip(
                    text = stringResource(R.string.provider_list_disabled),
                    container = MaterialTheme.colorScheme.surfaceContainerHigh,
                    content = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(6.dp))
            }
            isCurrent -> {
                ProviderStatusChip(
                    text = stringResource(R.string.provider_list_currently_in_use),
                    container = Color(0xFFE8F1FE),
                    content = Color(0xFF2F6FED),
                )
                Spacer(Modifier.width(6.dp))
            }
        }

        Icon(
            imageVector = AppIcons.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.size(17.dp),
        )
    }
}

/** Small pill used for the one status worth a badge. Sizes to its content. */
@Composable
private fun ProviderStatusChip(text: String, container: Color, content: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        color = content,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(container)
            .padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

/**
 * The row's second line. Priority: an inline warning beats a bare count, and a
 * custom endpoint shows the host it points at instead of a model count — two
 * LiteLLM gateways on one screen are told apart by their URL, not by "12 个模型".
 */
@Composable
private fun providerRowSubtitle(
    instance: ProviderInstance,
    modelCount: Int,
    needsReauth: Boolean,
): String {
    val host = customEndpointHost(instance.customBaseURL)
    val fact = when {
        host != null -> host
        modelCount > 0 -> stringResource(R.string.provider_list_models_count, modelCount)
        else -> ""
    }
    return when {
        needsReauth && fact.isNotEmpty() ->
            fact + " · " + stringResource(R.string.provider_oauth_sign_in_expired)
        needsReauth -> stringResource(R.string.provider_oauth_sign_in_expired)
        else -> fact
    }
}

/** `http://localhost:11434/v1` → `localhost:11434`. Null for stock endpoints. */
private fun customEndpointHost(baseURL: String?): String? {
    val raw = baseURL?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val host = runCatching { java.net.URI(raw).host }.getOrNull()
    return host?.takeIf { it.isNotEmpty() } ?: raw
}

/** Mirrors iOS `isConfigured` on ProviderInstancesView. */
private fun instanceIsConfigured(
    providerRepository: ProviderRepository,
    context: Context,
    instance: ProviderInstance,
): Boolean {
    // For OAuth providers, having a manual bearer token OR a stored OAuth
    // credential counts as "configured" — not just the presence of an API key.
    // Without this, OAuth instances always read as unconfigured even after a
    // successful sign-in or manual token paste.
    return if (instance.credentialType == com.openminis.app.data.model.ProviderCredential.oauth) {
        val mgr = com.openminis.app.auth.OAuthManager.forInstance(context, instance)
        mgr?.isAuthenticated() == true
    } else {
        // [T-empty-key-compat-endpoints] A keyless third-party compatible
        // endpoint is configured-by-definition (mirrors iOS).
        val key = providerRepository.loadApiKey(instance.id)
        !key.isNullOrBlank() || instance.allowsEmptyAPIKey
    }
}

/** [T-oauth-keep-credentials] Refresh rejected: credential kept, row reads red. */
private fun instanceNeedsReauth(context: Context, instance: ProviderInstance): Boolean =
    instance.credentialType == com.openminis.app.data.model.ProviderCredential.oauth &&
        com.openminis.app.auth.OAuthManager.needsReauth(context, instance.id)

/** One shadow Voice Service row: name + ASR/TTS model counts. */
@Composable
private fun ShadowVoiceRow(
    shadow: ProviderRepository.ShadowVoiceProvider,
    providerType: com.openminis.app.data.model.ProviderType?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .height(58.dp)
            .padding(start = 14.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (providerType != null) {
            ProviderBrandMark(providerType)
        } else {
            Icon(
                imageVector = AppIcons.GraphicEq,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = shadow.displayName,
                style = MaterialTheme.typography.bodyLarge,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val parts = buildList {
                if (shadow.inputModels.isNotEmpty()) {
                    add(stringResource(R.string.voice_services_stt_count, shadow.inputModels.size))
                }
                if (shadow.outputModels.isNotEmpty()) {
                    add(stringResource(R.string.voice_services_tts_count, shadow.outputModels.size))
                }
            }
            if (parts.isNotEmpty()) {
                Text(
                    text = parts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = AppIcons.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.size(17.dp),
        )
    }
}

/**
 * Empty-state mark: a hairline card holding three provider slots, each with a
 * dot in a provider's own brand colour. It reads as "the providers you add land
 * here" — a padlock or a generic sparkle says nothing about providers and made
 * the empty screen look like a permissions wall.
 */
@Composable
private fun ProvidersEmptyMark(modifier: Modifier = Modifier) {
    val frame = Color(0xFF2E8BEF)
    val hairline = Color(0xFFD8D8DE)
    val textLine = Color(0xFFC7C7CC)
    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        fun p(v: Float) = v * u

        drawRoundRect(
            color = frame,
            topLeft = Offset(p(4.4f), p(3.6f)),
            size = Size(p(15.2f), p(16.8f)),
            cornerRadius = CornerRadius(p(2.8f)),
            style = Stroke(width = p(1.7f)),
        )
        drawLine(hairline, Offset(p(4.4f), p(9.2f)), Offset(p(19.6f), p(9.2f)), strokeWidth = p(1.4f))
        drawLine(hairline, Offset(p(4.4f), p(14.8f)), Offset(p(19.6f), p(14.8f)), strokeWidth = p(1.4f))

        drawCircle(Color(0xFF10A37F), radius = p(1.15f), center = Offset(p(7.6f), p(6.4f)))
        drawCircle(Color(0xFFD97757), radius = p(1.15f), center = Offset(p(7.6f), p(12f)))
        drawCircle(Color(0xFF9B72CB), radius = p(1.15f), center = Offset(p(7.6f), p(17.6f)))

        listOf(6.4f, 12f, 17.6f).forEach { row ->
            drawLine(
                textLine,
                Offset(p(10.8f), p(row)),
                Offset(p(15.6f), p(row)),
                strokeWidth = p(1.5f),
                cap = StrokeCap.Round,
            )
        }
    }
}

/** Dashed hairline row that appends "add provider" to the end of the list. */
@Composable
private fun AddProviderGhostRow(onClick: () -> Unit) {
    val border = Color(0xFF2E8BEF)
    val accent = Color(0xFF2E8BEF)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 20.dp)
            .drawBehind {
                drawRoundRect(
                    color = border,
                    cornerRadius = CornerRadius(14.dp.toPx()),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(5.dp.toPx(), 4.dp.toPx()),
                        ),
                    ),
                )
            }
            .clickable(onClick = onClick)
            .height(48.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(AppIcons.Add, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        Text(
            text = stringResource(R.string.provider_list_add_provider),
            style = MaterialTheme.typography.bodyMedium,
            color = accent,
        )
    }
}

/**
 * [ISS-040b] Whether a provider row draws the separator above itself: every
 * row but the first, so N rows get exactly N-1 lines, all between rows.
 */
internal fun providerRowHasDividerAbove(index: Int): Boolean = index > 0
