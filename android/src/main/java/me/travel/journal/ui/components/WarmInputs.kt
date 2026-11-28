package me.travel.journal.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val FieldOutline = Color(0xFF9B8A7A)
private val FieldRadius = 13.dp
private val FieldShape = RoundedCornerShape(FieldRadius)

private fun Modifier.fieldFocusRing(active: Boolean, color: Color, radius: Dp, topInset: Dp = 0.dp): Modifier =
    if (!active) this else drawBehind {
        val top = topInset.roundToPx().toFloat()
        for ((width, alpha) in listOf(5.dp to .08f, 2.dp to .16f)) {
            val spread = width.toPx()
            drawRoundRect(color.copy(alpha = alpha), Offset(-spread / 2, top - spread / 2),
                Size(size.width + spread, size.height - top + spread), CornerRadius(radius.toPx() + spread / 2),
                style = Stroke(spread))
        }
    }

@Composable
internal fun Modifier.warmFieldFrame(
    focused: Boolean, enabled: Boolean, radius: Dp = FieldRadius,
    tinted: Boolean = false,
): Modifier {
    val colors = MaterialTheme.colorScheme
    val active = focused && enabled
    val shape = RoundedCornerShape(radius)
    return fieldFocusRing(active, colors.primary, radius)
        .background(if (tinted || !enabled) colors.primaryContainer else colors.surface, shape)
        .border(if (active) 2.dp else 1.dp, if (active) colors.primary else FieldOutline, shape)
}

@Composable
fun WarmInput(
    value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier,
    singleLine: Boolean = false, minLines: Int = 1, maxLines: Int = Int.MAX_VALUE,
    enabled: Boolean = true, isError: Boolean = false,
    supportingText: String? = null, keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    onOpen: (() -> Unit)? = null,
    minHeight: Dp = 68.dp,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    val focusColor = if (isError) colors.error else colors.primary
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box {
            val fieldSemantics = if (onOpen == null) Modifier else Modifier.clearAndSetSemantics { }
            OutlinedTextField(value, onValueChange, Modifier.fillMaxWidth().heightIn(min = minHeight)
                .onFocusChanged { focused = it.isFocused }.fieldFocusRing(focused && enabled, focusColor, FieldRadius, 8.dp)
                .then(fieldSemantics),
                enabled = enabled, readOnly = onOpen != null, textStyle = MaterialTheme.typography.bodyLarge,
                label = { Text(label, style = MaterialTheme.typography.bodySmall) },
                isError = isError, singleLine = singleLine, minLines = minLines, maxLines = maxLines,
                keyboardOptions = keyboardOptions, keyboardActions = keyboardActions,
                visualTransformation = visualTransformation, trailingIcon = trailingIcon, shape = FieldShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.primary, unfocusedBorderColor = FieldOutline,
                    disabledBorderColor = FieldOutline, errorBorderColor = colors.error,
                    focusedContainerColor = colors.surface, unfocusedContainerColor = colors.surface,
                    errorContainerColor = colors.surface, disabledContainerColor = colors.primaryContainer,
                    disabledTextColor = colors.onSurface, disabledLabelColor = colors.onSurfaceVariant,
                    focusedLabelColor = colors.onSurfaceVariant, cursorColor = colors.primary))
            if (onOpen != null) Box(Modifier.matchParentSize()
                .semantics { contentDescription = "$label，$value" }
                .clickable(enabled = enabled, role = Role.Button, onClick = onOpen))
        }
        if (supportingText != null) Text(supportingText, Modifier.padding(horizontal = 12.dp),
            style = MaterialTheme.typography.bodySmall, color = if (isError) colors.error else colors.onSurfaceVariant)
    }
}

/** A visible inside label for forms that retain their label and placeholder together. */
@Composable
internal fun WarmInlineInput(
    value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier,
    placeholder: String = "", enabled: Boolean = true, singleLine: Boolean = false,
    minLines: Int = 1, maxLines: Int = Int.MAX_VALUE, minHeight: Dp = 56.dp,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    transformation: VisualTransformation = VisualTransformation.None,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    BasicTextField(value, onChange, modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
        .semantics { contentDescription = label },
        enabled = enabled, singleLine = singleLine, minLines = minLines, maxLines = maxLines,
        keyboardOptions = keyboardOptions, visualTransformation = transformation,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary), decorationBox = { editor ->
            Row(Modifier.fillMaxWidth().heightIn(min = minHeight).warmFieldFrame(focused, enabled)
                .padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                leadingIcon?.invoke()
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(label, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    Box {
                        if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder,
                            style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                        editor()
                    }
                }
            }
        })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WarmSearchInput(
    query: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier,
    inputModifier: Modifier = Modifier, enabled: Boolean = true, placeholder: String = label,
    onClear: () -> Unit = { onChange("") }, onSearch: (() -> Unit)? = null, searchButtonLabel: String? = "搜索",
    cornerRadius: Dp = 12.dp,
) {
    var focused by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(cornerRadius)
    SearchBar(inputField = {
        SearchBarDefaults.InputField(query, onChange, onSearch = { onSearch?.invoke() },
            expanded = false, onExpandedChange = {}, enabled = enabled,
            modifier = inputModifier.fillMaxWidth().onFocusChanged { focused = it.hasFocus }
                .semantics { contentDescription = label },
            placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant) },
            leadingIcon = {
                if (onSearch != null && searchButtonLabel != null) IconButton(onSearch, enabled = enabled && query.isNotBlank()) {
                    Icon(WarmIcons.search, searchButtonLabel, Modifier.size(24.dp))
                } else Icon(WarmIcons.search, null, Modifier.size(24.dp))
            },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClear, enabled = enabled) {
                    Icon(WarmIcons.close, "清除", Modifier.size(24.dp))
                }
            },
            colors = SearchBarDefaults.inputFieldColors(cursorColor = colors.primary))
    }, expanded = false, onExpandedChange = {}, modifier = modifier.fillMaxWidth().warmFieldFrame(focused, enabled, cornerRadius, tinted = true),
        shape = shape, colors = SearchBarDefaults.colors(containerColor = Color.Transparent),
        tonalElevation = 0.dp, shadowElevation = 0.dp, windowInsets = WindowInsets(0, 0, 0, 0)) {}
}
