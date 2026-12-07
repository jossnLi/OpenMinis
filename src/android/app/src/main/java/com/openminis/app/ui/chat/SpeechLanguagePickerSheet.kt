package com.openminis.app.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.openminis.app.ui.components.glass.MinisBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.speech.SpeechRecognitionManager
import com.openminis.app.ui.settings.SettingsHairline
import com.openminis.app.ui.theme.AppIcons
import java.util.Locale

/**
 * Modal sheet listing the active recognizer's supported languages. Tapping a
 * row selects the locale (which, if called during an active session, cancels
 * and restarts recognition in the new language — see
 * [SpeechRecognitionManager.selectLocale]).
 *
 * Locales are sorted so anything matching the device's system preferences
 * floats to the top, then the remainder alphabetically by display name.
 *
 * [T-chat-paper-sheet] Rebuilt as the settings picker sheet: paper container,
 * 34×4 handle, 19sp title, 52dp rows on the 16dp-inset hairline. The two-letter
 * badge and the blue tick are gone — selection is an ink tone here, and the row
 * already names the language, so the badge only repeated it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeechLanguagePickerSheet(
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState()
    val supported by SpeechRecognitionManager.supportedLocales.collectAsState()
    val current by SpeechRecognitionManager.locale.collectAsState()

    val ordered = remember(supported) {
        val systemLang = Locale.getDefault().language
        supported.sortedWith(
            compareByDescending<Locale> { it.language == systemLang }
                .thenBy { it.getDisplayName(Locale.getDefault()) }
        )
    }

    MinisBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
                text = stringResource(R.string.speech_lang_picker_title),
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
            )
            if (ordered.isEmpty()) {
                Text(
                    text = stringResource(R.string.speech_lang_picker_empty),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(ordered, key = { it.toLanguageTag() }) { locale ->
                        val selected = locale.toLanguageTag() == current.toLanguageTag()
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clickable {
                                        SpeechRecognitionManager.selectLocale(locale)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = locale.getDisplayName(locale).ifEmpty { locale.toLanguageTag() },
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        lineHeight = 18.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = locale.toLanguageTag(),
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                    )
                                }
                                if (selected) {
                                    Spacer(Modifier.width(12.dp))
                                    Icon(
                                        imageVector = AppIcons.CheckBox,
                                        contentDescription = stringResource(R.string.speech_lang_picker_selected),
                                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            SettingsHairline(startInset = 16.dp)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
