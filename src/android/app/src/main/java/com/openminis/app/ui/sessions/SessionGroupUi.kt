package com.openminis.app.ui.sessions

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.openminis.app.R
import com.openminis.app.data.model.ModelGroup
import com.openminis.app.ui.theme.AppIcons
import com.openminis.app.ui.theme.ChatColors
import com.openminis.app.ui.theme.MinisModalBottomSheet

// ── Approved session-list colour tokens (light / dark) ──────────────────────

@Composable
internal fun groupContainerFill(): Color =
    if (ChatColors.isDark) Color(0xFF14120E) else Color(0xFFFBFAF5)

@Composable
internal fun groupHairline(): Color =
    if (ChatColors.isDark) Color(0xFF2A261D) else Color(0xFFE3DED2)

@Composable
internal fun groupTileFill(): Color =
    if (ChatColors.isDark) Color(0xFF1F1C16) else Color(0xFFEFEAE0)

@Composable
internal fun groupAlertFill(): Color =
    if (ChatColors.isDark) Color(0xFF1B1813) else Color(0xFFFBFAF5)

@Composable
internal fun groupDanger(): Color =
    if (ChatColors.isDark) Color(0xFFE07A70) else Color(0xFFC94B43)

/** 1.6px monochrome line icons used by the session-group surfaces. */
internal object GroupLineIcons {
    private fun line(name: String, vararg pathData: String): ImageVector {
        val builder = ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        )
        pathData.forEach { d ->
            builder.addPath(
                pathData = addPathNodes(d),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return builder.build()
    }

    val Folder: ImageVector by lazy {
        line("GroupFolderLine", "M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z")
    }

    val Chat: ImageVector by lazy {
        line("GroupChatLine", "M22 17a2 2 0 0 1-2 2H6.828a2 2 0 0 0-1.414.586l-2.202 2.202A.71.71 0 0 1 2 21.286V5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2z")
    }
}

// ── Reusable sheet / dialog chrome ──────────────────────────────────────────

/** Sheet header matching SessionEditSheet: title left, 28dp close circle right. */
@Composable
internal fun GroupEditSheetHeader(
    title: String,
    onClose: () -> Unit,
    bottomPadding: Dp = 16.dp,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 16.dp, top = 0.dp, bottom = bottomPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.2).sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                AppIcons.Close,
                contentDescription = stringResource(R.string.common_close),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
internal fun GroupSheetDragHandle() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(36.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(groupHairline()),
        )
    }
}

@Composable
internal fun GroupSheetTopBar(
    title: String,
    leftText: String? = null,
    onLeft: (() -> Unit)? = null,
    rightText: String? = null,
    onRight: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (leftText != null && onLeft != null) {
            Text(
                text = leftText,
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .clickable(onClick = onLeft)
                    .padding(vertical = 10.dp),
            )
        }
        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 64.dp),
        )
        if (rightText != null && onRight != null) {
            Text(
                text = rightText,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .clickable(onClick = onRight)
                    .padding(vertical = 10.dp),
            )
        }
    }
}

@Composable
internal fun GroupSheetContainer(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(13.dp)
    val hairline = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(0.5.dp, hairline, shape),
        content = content,
    )
}

@Composable
internal fun GroupSheetDivider(startInset: Dp = 0.dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startInset)
            .height(0.5.dp)
            .background(groupHairline()),
    )
}

@Composable
internal fun GroupCenteredActionRow(
    text: String,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontWeight: FontWeight = FontWeight.Normal,
    height: Dp = 52.dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 16.sp,
            fontWeight = fontWeight,
            color = color,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun GroupSelectRow(
    title: String,
    subtitle: String? = null,
    selected: Boolean = false,
    showArrow: Boolean = false,
    height: Dp = if (subtitle != null) 56.dp else 52.dp,
    onClick: () -> Unit,
) {
    val rowShape = RoundedCornerShape(10.dp)
    val rowFill by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.09f)
        else Color.Transparent,
        label = "groupSelectRowFill",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 3.dp)
            .height(height)
            .clip(rowShape)
            .background(rowFill)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.5.sp,
                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        when {
            selected -> Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AppIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
            }
            showArrow -> Icon(
                imageVector = AppIcons.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
internal fun GroupInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    autoFocus: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(13.dp)
    val focusRequester = remember { FocusRequester() }
    val hairline = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
    if (autoFocus) {
        LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        textStyle = TextStyle(
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = modifier
            .fillMaxWidth()
            .height(if (singleLine) 56.dp else 84.dp)
            .focusRequester(focusRequester),
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(0.5.dp, hairline, shape)
                    .padding(horizontal = 14.dp, vertical = if (singleLine) 0.dp else 10.dp),
                verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                            maxLines = 1,
                        )
                    }
                    Box(Modifier.fillMaxWidth()) { inner() }
                }
                if (trailing != null) {
                    Spacer(Modifier.width(8.dp))
                    trailing()
                }
            }
        },
    )
}

/**
 * Centered iOS-style alert matching the approved previews: 20dp radius warm
 * surface, 0.5dp hairline, centered title/message, split text buttons.
 */
@Composable
internal fun GroupAlertDialog(
    title: String,
    message: String? = null,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    destructive: Boolean = false,
    dismissText: String = stringResource(R.string.common_cancel),
) {
    GroupAlertFrame(
        title = title,
        message = message,
        onDismiss = onDismiss,
    ) {
        GroupAlertButtons(
            dismissText = dismissText,
            confirmText = confirmText,
            confirmEnabled = true,
            destructive = destructive,
            onDismiss = onDismiss,
            onConfirm = onConfirm,
        )
    }
}

@Composable
internal fun GroupInputAlertDialog(
    title: String,
    message: String? = null,
    initialValue: String = "",
    placeholder: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    dismissText: String = stringResource(R.string.common_cancel),
) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }
    val trimmed = value.trim()
    GroupAlertFrame(
        title = title,
        message = message,
        onDismiss = onDismiss,
    ) {
        Spacer(Modifier.height(16.dp))
        GroupInputField(
            value = value,
            onValueChange = { value = it },
            placeholder = placeholder,
            autoFocus = true,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        GroupAlertButtons(
            dismissText = dismissText,
            confirmText = confirmText,
            confirmEnabled = trimmed.isNotEmpty(),
            destructive = false,
            onDismiss = onDismiss,
            onConfirm = { onConfirm(trimmed) },
        )
    }
}

@Composable
private fun GroupAlertFrame(
    title: String,
    message: String?,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 340.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = groupAlertFill(),
                border = BorderStroke(0.5.dp, groupHairline()),
                shadowElevation = 8.dp,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = title,
                            fontSize = 17.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        if (message != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = message,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    content()
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.GroupAlertButtons(
    dismissText: String,
    confirmText: String,
    confirmEnabled: Boolean,
    destructive: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    Spacer(Modifier.height(18.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 0.dp)
            .height(0.5.dp)
            .background(groupHairline()),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = dismissText,
                fontSize = 17.sp,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Box(
            modifier = Modifier
                .width(0.5.dp)
                .fillMaxHeight()
                .background(groupHairline()),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(enabled = confirmEnabled, onClick = onConfirm),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = confirmText,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = when {
                    destructive -> groupDanger()
                    confirmEnabled -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                },
            )
        }
    }
}

// ── Group long-press action sheet ───────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FolderActionSheet(
    block: FolderGroupBlock,
    onDismiss: () -> Unit,
    onNewChatInGroup: () -> Unit,
    onTogglePin: () -> Unit,
    onRename: () -> Unit,
    onDissolve: () -> Unit,
    onDeleteWithSessions: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val danger = groupDanger()
    MinisModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        fallbackContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 14.dp),
        ) {
            GroupEditSheetHeader(
                title = block.folder.name,
                onClose = onDismiss,
                bottomPadding = 4.dp,
            )
            Text(
                text = stringResource(R.string.group_n_chats, block.totalCount),
                fontSize = 13.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
            )
            GroupSheetContainer(Modifier.padding(horizontal = 16.dp)) {
                GroupCenteredActionRow(
                    text = stringResource(R.string.group_new_chat_here),
                    onClick = { onDismiss(); onNewChatInGroup() },
                )
                GroupSheetDivider()
                GroupCenteredActionRow(
                    text = stringResource(
                        if (block.folder.isPinned) R.string.sessionlist_unpin
                        else R.string.sessionlist_pin,
                    ),
                    onClick = { onDismiss(); onTogglePin() },
                )
                GroupSheetDivider()
                GroupCenteredActionRow(
                    text = stringResource(R.string.group_rename),
                    onClick = { onDismiss(); onRename() },
                )
            }
            Spacer(Modifier.height(8.dp))
            GroupSheetContainer(Modifier.padding(horizontal = 16.dp)) {
                GroupCenteredActionRow(
                    text = stringResource(R.string.group_dissolve_keep_sessions),
                    color = danger,
                    onClick = { onDismiss(); onDissolve() },
                )
            }
            Spacer(Modifier.height(8.dp))
            GroupSheetContainer(Modifier.padding(horizontal = 16.dp)) {
                GroupCenteredActionRow(
                    text = stringResource(R.string.group_delete_with_sessions, block.totalCount),
                    color = danger,
                    onClick = { onDismiss(); onDeleteWithSessions() },
                )
            }
            Spacer(Modifier.height(8.dp))
            GroupSheetContainer(Modifier.padding(horizontal = 16.dp)) {
                GroupCenteredActionRow(
                    text = stringResource(R.string.cancel),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    onClick = onDismiss,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

// ── New-chat long-press: choose a model group for this session only ─────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewChatModelGroupSheet(
    modelGroups: List<ModelGroup>,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    MinisModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        fallbackContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 14.dp),
        ) {
            GroupEditSheetHeader(
                title = stringResource(R.string.group_select_model_title),
                onClose = onDismiss,
                bottomPadding = 4.dp,
            )
            Text(
                text = stringResource(R.string.group_select_model_subtitle),
                fontSize = 13.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
            )
            GroupSheetContainer(Modifier.padding(horizontal = 20.dp)) {
                GroupSelectRow(
                    title = stringResource(R.string.group_model_default),
                    subtitle = stringResource(R.string.group_model_default_subtitle),
                    selected = true,
                    onClick = { onDismiss(); onSelect(null) },
                )
                modelGroups.forEach { group ->
                    GroupSheetDivider()
                    val count = group.memberEntryIds.size
                    GroupSelectRow(
                        title = group.name,
                        subtitle = stringResource(R.string.group_model_count_meta, count),
                        showArrow = true,
                        onClick = { onDismiss(); onSelect(group.id) },
                    )
                }
            }
        }
    }
}