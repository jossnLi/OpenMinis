package com.openminis.app.ui.settings

import com.openminis.app.ui.theme.AppIcons
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.material3.Surface
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyListState
import com.openminis.app.data.model.ProviderInstance
import com.openminis.app.data.repository.ProviderRepository
import com.openminis.app.i18n.uppercaseForDisplay
import com.openminis.app.ui.components.MinisAlertDialog
import com.openminis.app.ui.components.SectionDesign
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

    val currentInstanceId = providerRepository.lastUsedVisibleEntry()?.providerInstanceId
    val connectedRows = instances.filter { it.isEnabled && instanceIsConfigured(providerRepository, context, it) }
    val attentionRows = instances.filterNot { it.isEnabled && instanceIsConfigured(providerRepository, context, it) }
    val connectedIds = connectedRows.map { it.id }
    val attentionIds = attentionRows.map { it.id }
    var orderedConnectedIds by remember(connectedIds) { mutableStateOf(connectedIds) }
    var orderedAttentionIds by remember(attentionIds) { mutableStateOf(attentionIds) }
    val connectedById = connectedRows.associateBy { it.id }
    val attentionById = attentionRows.associateBy { it.id }
    val visibleConnected = orderedConnectedIds.mapNotNull { connectedById[it] }
    val visibleAttention = orderedAttentionIds.mapNotNull { attentionById[it] }

    val lazyListState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(lazyListState) { from, to ->
        val fromKey = from.key as? String ?: return@rememberReorderableLazyListState
        val toKey = to.key as? String ?: return@rememberReorderableLazyListState
        when {
            fromKey.startsWith("connected:") && toKey.startsWith("connected:") -> {
                val fromId = fromKey.removePrefix("connected:")
                val toId = toKey.removePrefix("connected:")
                val fromIdx = orderedConnectedIds.indexOf(fromId)
                val toIdx = orderedConnectedIds.indexOf(toId)
                if (fromIdx < 0 || toIdx < 0 || fromIdx == toIdx) return@rememberReorderableLazyListState
                val next = orderedConnectedIds.toMutableList().apply { add(toIdx, removeAt(fromIdx)) }
                orderedConnectedIds = next
                providerRepository.reorderInstances(next)
            }
            fromKey.startsWith("attention:") && toKey.startsWith("attention:") -> {
                val fromId = fromKey.removePrefix("attention:")
                val toId = toKey.removePrefix("attention:")
                val fromIdx = orderedAttentionIds.indexOf(fromId)
                val toIdx = orderedAttentionIds.indexOf(toId)
                if (fromIdx < 0 || toIdx < 0 || fromIdx == toIdx) return@rememberReorderableLazyListState
                val next = orderedAttentionIds.toMutableList().apply { add(toIdx, removeAt(fromIdx)) }
                orderedAttentionIds = next
                providerRepository.reorderInstances(next)
            }
        }
    }

    SettingsScaffold(
        title = stringResource(R.string.provider_list_providers),
        onBack = onBack,
        scrollable = false,
        actions = {
            SettingsTopBarTextAction(
                text = stringResource(R.string.common_add),
                onClick = { showMenu = true },
            )
        },
    ) {
        val shadows = remember(config) { providerRepository.shadowVoiceProviders() }
        val totalModels = instances.sumOf { providerRepository.visibleEntries(it.id).size }
        val connectedHeader = stringResource(R.string.provider_section_connected, visibleConnected.size)
        val attentionHeader = stringResource(R.string.provider_section_needs_attention, visibleAttention.size)

        LazyColumn(
            state = lazyListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 80.dp),
        ) {
            if (instances.isEmpty()) {
                item("empty_state") {
                    // [T-provider-list-paper] Same paper card as every other surface:
                    // page colour, one 0.5dp hairline, 16dp radius. It used to be a
                    // white 14dp card, which floated above the page and was the only
                    // white block in settings.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(
                                width = 0.5.dp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(16.dp),
                            )
                            .padding(start = 16.dp, end = 16.dp, top = 32.dp, bottom = 34.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // Knockouts are painted in the card colour, so it has to be the
                        // card's own — which is now the page colour, not white.
                        SettingsProviderGlyph(
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                            cardColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.size(42.dp),
                        )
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
                if (visibleConnected.isNotEmpty()) {
                    providerInstanceSectionItems(
                        keyPrefix = "connected",
                        header = connectedHeader,
                        rows = visibleConnected,
                        reorderState = reorderState,
                        providerRepository = providerRepository,
                        context = context,
                        currentInstanceId = currentInstanceId,
                        onProviderClick = onProviderClick,
                        onDeleteRequest = { instanceToDelete = it },
                    )
                }
                if (visibleAttention.isNotEmpty()) {
                    providerInstanceSectionItems(
                        keyPrefix = "attention",
                        header = attentionHeader,
                        rows = visibleAttention,
                        reorderState = reorderState,
                        providerRepository = providerRepository,
                        context = context,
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
            if (shadows.isNotEmpty()) {
                item("voice_services") {
                    SettingsSection(
                        header = stringResource(R.string.provider_section_voice, shadows.size),
                        footer = if (providerRepository.hasFoldedShadowDuplicates()) {
                            stringResource(R.string.voice_services_duplicate_hint)
                        } else {
                            null
                        },
                    ) {
                        shadows.forEachIndexed { index, shadow ->
                            val instance = instances.firstOrNull { it.id == shadow.instanceId }
                            ShadowVoiceRow(
                                shadow = shadow,
                                instance = instance,
                                onClick = { onVoiceServiceClick(shadow.instanceId) },
                            )
                            if (index < shadows.size - 1) {
                                SettingsHairline(startInset = 48.dp)
                            }
                        }
                    }
                }
            }

            if (instances.isNotEmpty()) {
                item("summary") {
                    Text(
                        text = stringResource(R.string.provider_list_summary, instances.size, totalModels),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 10.dp),
                    )
                }
            }
        }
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
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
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
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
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
 * One status section emitted as keyed top-level LazyColumn items so deleting or
 * reordering instances tracks items by stable key rather than raw list index.
 */
private fun LazyListScope.providerInstanceSectionItems(
    keyPrefix: String,
    header: String,
    rows: List<ProviderInstance>,
    reorderState: ReorderableLazyListState,
    providerRepository: ProviderRepository,
    context: Context,
    currentInstanceId: String?,
    onProviderClick: (String) -> Unit,
    onDeleteRequest: (ProviderInstance) -> Unit,
) {
    item(key = "${keyPrefix}_header") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
        ) {
            Text(
                text = header.uppercaseForDisplay(),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f),
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 3.dp, bottom = 6.dp),
            )
        }
    }

    itemsIndexed(
        items = rows,
        key = { _, instance -> "$keyPrefix:${instance.id}" },
    ) { index, instance ->
        ReorderableItem(
            state = reorderState,
            key = "$keyPrefix:${instance.id}",
        ) { isDragging ->
            val modelCount = providerRepository.visibleEntries(instance.id).size
            val isConfigured = instanceIsConfigured(providerRepository, context, instance)
            val needsReauth = instanceNeedsReauth(context, instance)
            val elevation by animateDpAsState(
                targetValue = if (isDragging) 4.dp else 0.dp,
                label = "provider_drag_elevation",
            )
            Box(
                modifier = Modifier.providerSectionCardSlice(
                    isFirst = index == 0,
                    isLast = index == rows.lastIndex,
                ),
            ) {
                Column {
                    if (providerRowHasDividerAbove(index)) {
                        SettingsHairline(startInset = 48.dp)
                    }
                    Surface(
                        shadowElevation = elevation,
                        color = Color.Transparent,
                        modifier = Modifier.longPressDraggableHandle(),
                    ) {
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

@Composable
private fun Modifier.providerSectionCardSlice(isFirst: Boolean, isLast: Boolean): Modifier {
    val shape = when {
        isFirst && isLast -> SectionDesign.CardShape
        isFirst -> RoundedCornerShape(topStart = 13.dp, topEnd = 13.dp)
        isLast -> RoundedCornerShape(bottomStart = 13.dp, bottomEnd = 13.dp)
        else -> RectangleShape
    }
    val borderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val base = this
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .clip(shape)
        .background(MaterialTheme.colorScheme.surface)
    return if (isFirst && isLast) {
        base.border(width = 0.5.dp, color = borderColor, shape = shape)
    } else {
        base.drawWithContent {
            drawContent()
            val stroke = 0.5.dp.toPx()
            val half = stroke / 2f
            drawLine(borderColor, Offset(half, 0f), Offset(half, size.height), stroke)
            drawLine(borderColor, Offset(size.width - half, 0f), Offset(size.width - half, size.height), stroke)
            if (isFirst) {
                drawLine(borderColor, Offset(0f, half), Offset(size.width, half), stroke)
            }
            if (isLast) {
                drawLine(borderColor, Offset(0f, size.height - half), Offset(size.width, size.height - half), stroke)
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
            // [T-provider-list-paper] 12/10 instead of 14/8, so the 24dp mark
            // lands on the same 12dp gutter as every SettingsRow and the text
            // starts at 48dp — the same column as the hairline above.
            .padding(start = 12.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProviderIcon(
            type = instance.providerType,
            customIcon = instance.customIcon,
            size = 26.dp,
            labelHint = "${instance.label} ${instance.customBaseURL.orEmpty()}",
        )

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
        // [T-provider-list-paper] Every chip is now an ink wash plus ink text.
        // The three cases still read differently — red is still red — but none
        // of them paints a pastel container with its own colour scheme, which
        // is what made the right-hand cluster look like it came from a
        // different design.
        when {
            needsReauth -> {
                ProviderStatusChip(
                    text = stringResource(R.string.provider_list_sign_in_again),
                    container = MaterialTheme.colorScheme.error.copy(alpha = 0.10f),
                    content = MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.width(6.dp))
            }
            !instance.isEnabled -> {
                ProviderStatusChip(
                    text = stringResource(R.string.provider_list_disabled),
                    container = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                    content = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                )
                Spacer(Modifier.width(6.dp))
            }
            isCurrent -> {
                ProviderStatusChip(
                    text = stringResource(R.string.provider_list_currently_in_use),
                    container = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                    content = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(6.dp))
            }
        }

        Icon(
            imageVector = AppIcons.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f),
            modifier = Modifier.size(18.dp),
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
    instance: com.openminis.app.data.model.ProviderInstance?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .height(58.dp)
            .padding(start = 12.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (instance != null) {
            ProviderIcon(
                type = instance.providerType,
                customIcon = instance.customIcon,
                size = 24.dp,
                labelHint = instance.label.ifBlank { shadow.displayName },
            )
        } else {
            Icon(
                imageVector = AppIcons.GraphicEq,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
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
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f),
            modifier = Modifier.size(18.dp),
        )
    }
}

/**
 * [ISS-040b] Whether a provider row draws the separator above itself: every
 * row but the first, so N rows get exactly N-1 lines, all between rows.
 */
internal fun providerRowHasDividerAbove(index: Int): Boolean = index > 0
