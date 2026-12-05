package com.openminis.app.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.data.repository.MemoryRepository
import com.openminis.app.i18n.uppercaseForDisplay
import com.openminis.app.ui.components.MinisAlertDialog

/**
 * Stateless detail body composables used by [SessionMemorySheet] when a row
 * is tapped. The sheet swaps these in for the list view, swaps the header's
 * leading slot to a back-arrow, and puts Edit / Save / Revoke in the header's
 * trailing slot.
 *
 * All editing state lives in the parent (the sheet) so a single Save button
 * in the header can read the latest buffer without passing references around.
 *
 * [T-chat-paper-sheet] Both read bodies now sit in a paper card on the sheet's
 * 16dp edge, and their section headings use the same 11.5sp/76% label as the
 * list — the detail page used to be raw monospace poured straight onto the
 * page background with its own 11sp heading style, so opening a row looked
 * like leaving the app's design language.
 */

/** The one section heading used by these pages: 11.5sp, .6 tracking, 76% ink. */
@Composable
private fun MemorySectionLabel(text: String) {
    Text(
        text = text.uppercaseForDisplay(),
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.6.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f),
        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
    )
}

/** Paper card: page fill, 0.5dp ink edge, 16dp corners, 14dp insets. */
@Composable
private fun PaperTextCard(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(0.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        content = content,
    )
}

/** Monospace body text, the one style every memory body uses. */
@Composable
private fun MemoryBodyText(text: String, secondary: Boolean = false) {
    SelectionContainer {
        Text(
            text = text,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            lineHeight = 18.sp,
            color = if (secondary) {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f)
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

/**
 * Read-only / editable viewer for an auto-injected memory file (GLOBAL.md or
 * a daily log). Mirrors iOS `MemoryContentView`.
 *
 * When [isEditing] is true, [editedContent] is the current text and
 * [onEditedContentChange] is invoked on every keystroke. The parent owns
 * the buffer and renders the Save button.
 */
@Composable
fun MemoryFileViewerBody(
    initialContent: String,
    isEditing: Boolean,
    editedContent: String,
    onEditedContentChange: (String) -> Unit,
    showSavedToast: Boolean,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (isEditing) {
            // [T-android-editor-keyboard-overlap] The caret stays above the
            // keyboard; see DocumentEditorField.
            com.openminis.app.ui.components.DocumentEditorField(
                value = editedContent,
                onValueChange = onEditedContentChange,
                modifier = Modifier.fillMaxSize(),
                textStyle = LocalTextStyle.current.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                PaperTextCard {
                    MemoryBodyText(initialContent.ifEmpty { stringResource(R.string.memory_file_empty) })
                }
            }
        }

        if (showSavedToast) SavedToast(modifier = Modifier.align(Alignment.BottomCenter))
    }
}

/** Paper pill rather than the iOS dark toast: page fill, hairline, 11.5sp ink. */
@Composable
private fun SavedToast(modifier: Modifier = Modifier) {
    val pill = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .padding(bottom = 12.dp)
            .clip(pill)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(0.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), pill)
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text(
            text = stringResource(R.string.memory_save_toast),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

/**
 * Detail body for a memory_write op-log entry. Shows the original written
 * content plus the tool result in read mode; in edit mode swaps to a
 * BasicTextField over the written content. Mirrors iOS
 * `MemoryWriteDetailView`. Toolbar (Edit / Save / Revoke) is rendered by the
 * parent sheet.
 */
@Composable
fun MemoryWriteDetailBody(
    record: MemoryToolRecord,
    isEditing: Boolean,
    editedContent: String,
    onEditedContentChange: (String) -> Unit,
    showSavedToast: Boolean,
) {
    val written = record.writtenContent ?: ""

    Box(modifier = Modifier.fillMaxSize()) {
        if (isEditing) {
            // [T-android-editor-keyboard-overlap] The caret stays above the
            // keyboard; see DocumentEditorField.
            com.openminis.app.ui.components.DocumentEditorField(
                value = editedContent,
                onValueChange = onEditedContentChange,
                modifier = Modifier.fillMaxSize(),
                textStyle = LocalTextStyle.current.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (written.isNotEmpty()) {
                    Column {
                        MemorySectionLabel(stringResource(R.string.memory_section_written_content))
                        PaperTextCard { MemoryBodyText(written) }
                    }
                }

                Column {
                    MemorySectionLabel(stringResource(R.string.memory_section_tool_result))
                    PaperTextCard { MemoryBodyText(record.output, secondary = true) }
                }
            }
        }

        if (showSavedToast) SavedToast(modifier = Modifier.align(Alignment.BottomCenter))
    }
}

/**
 * Detail body for a memory_get op-log entry. Mirrors iOS `MemoryGetDetailView`.
 */
@Composable
fun MemoryGetDetailBody(record: MemoryToolRecord) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val keywords = record.keywords
        if (!keywords.isNullOrEmpty()) {
            Column {
                MemorySectionLabel(stringResource(R.string.memory_section_keywords))
                PaperTextCard { MemoryBodyText(keywords) }
            }
        }
        Column {
            MemorySectionLabel(stringResource(R.string.memory_section_tool_result))
            PaperTextCard { MemoryBodyText(record.output) }
        }
    }
}

/**
 * Confirmation dialog for revoking a memory_write entry. Wording matches iOS
 * `MemoryWriteDetailView` so users on both platforms see the same prompt.
 */
@Composable
fun RevokeConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    MinisAlertDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.memory_revoke_dialog_title),
        text = stringResource(R.string.memory_revoke_dialog_message),
        confirmText = stringResource(R.string.memory_action_revoke),
        onConfirm = onConfirm,
        isDestructive = true,
        dismissText = stringResource(R.string.cancel),
    )
}

/**
 * Result-of-mutation dialog: shows the success/not-found/I-O-error message
 * from [MemoryRepository.EntryMutationResult].
 *
 * One button, because an acknowledgement has nothing to choose between.
 */
@Composable
fun MutationResultDialog(
    result: MemoryRepository.EntryMutationResult,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val msg = when (result) {
        is MemoryRepository.EntryMutationResult.Success ->
            ctx.getString(R.string.memory_revoke_result_removed, result.dateStr)
        is MemoryRepository.EntryMutationResult.NotFound ->
            ctx.getString(R.string.memory_revoke_result_not_found)
        is MemoryRepository.EntryMutationResult.IOError ->
            ctx.getString(R.string.memory_revoke_result_io_error, result.message)
    }
    MinisAlertDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.memory_mutation_result_title),
        text = msg,
        confirmText = stringResource(R.string.common_ok),
        onConfirm = onDismiss,
        showDismiss = false,
    )
}
