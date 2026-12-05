package com.openminis.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.ui.util.bringIntoViewOnFocus

/**
 * A settings field rendered as a label–value ROW instead of a boxed input.
 *
 * This is the pattern the provider "Name" field landed on (T-provider-label-row)
 * and the one every other settings page now shares: a fixed-width field name on
 * the left, the value right-aligned on the same line, no border and no container
 * of its own. Focus is signalled twice, both cheaply — the name turns primary and
 * semi-bold, and the row takes a 2.6% primary wash. Nothing draws a box, because
 * a box was exactly what made these fields read as foreign elements pasted onto
 * a card of plain rows.
 *
 * An optional [trailing] slot hosts an inline action (typically a Save button)
 * that appears only while the value differs from what is stored, so a settled
 * field looks identical to a read-only row.
 *
 * The [TextFieldValue] overload is used deliberately, not the simpler String
 * one: with the String overload every recomposition rebuilds the internal value
 * and snaps the caret to the end, which makes a long model id or Base URL
 * impossible to edit in the middle (T-android-model-id-input-no-hscroll).
 */
@Composable
fun SectionLabelFieldRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    labelWidth: Dp = 92.dp,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    placeholder: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    textAlign: TextAlign = TextAlign.End,
    isError: Boolean = false,
    fieldModifier: Modifier = Modifier,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    var fieldValue by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    // External value changed (parent assigned a fresh string): re-seed with the
    // caret at the end, matching the legacy String overload's behaviour.
    if (fieldValue.text != value) {
        fieldValue = TextFieldValue(value, TextRange(value.length))
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(
                if (focused) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.026f)
                } else {
                    Color.Transparent
                },
            )
            .padding(start = 12.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 14.5.sp,
            fontWeight = if (focused || isError) FontWeight.SemiBold else FontWeight.Medium,
            color = when {
                isError -> MaterialTheme.colorScheme.error
                focused -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
            },
            modifier = Modifier.width(labelWidth),
            maxLines = 1,
        )
        // [T-add-provider-quota-endpoint] 12dp of air between the name and the
        // value. Without it a long value (a balance URL is 26+ characters) ran
        // flush into the label and the row read as one broken string —
        // "接口地址https://…". The gutter also gives the ellipsis somewhere to
        // start from, so a clipped value looks clipped instead of squashed.
        Spacer(modifier = Modifier.width(12.dp))
        BasicTextField(
            value = fieldValue,
            onValueChange = { newValue ->
                fieldValue = newValue
                if (newValue.text != value) onValueChange(newValue.text)
            },
            modifier = Modifier
                .weight(1f)
                .then(fieldModifier)
                .onFocusChanged { focused = it.isFocused }
                .bringIntoViewOnFocus(),
            enabled = enabled,
            readOnly = readOnly,
            singleLine = true,
            keyboardOptions = keyboardOptions,
            visualTransformation = visualTransformation,
            interactionSource = interactionSource,
            textStyle = TextStyle(
                fontSize = 14.5.sp,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = textAlign,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (textAlign == TextAlign.End) {
                        Alignment.CenterEnd
                    } else {
                        Alignment.CenterStart
                    },
                ) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(
                            text = placeholder,
                            fontSize = 14.5.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                            maxLines = 1,
                        )
                    }
                    innerTextField()
                }
            },
        )
        if (trailing != null) {
            Spacer(modifier = Modifier.width(10.dp))
            trailing()
        }
    }
}
