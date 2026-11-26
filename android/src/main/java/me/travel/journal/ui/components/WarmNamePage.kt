package me.travel.journal.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
private fun NameOutline(label: String, modifier: Modifier = Modifier, focused: Boolean = false, enabled: Boolean, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val labelStyle = MaterialTheme.typography.bodySmall
    val labelHalfHeight = with(LocalDensity.current) { labelStyle.lineHeight.toDp() / 2 }
    val topPadding = maxOf(16.dp, labelHalfHeight + 4.dp)
    Box(Modifier.fillMaxWidth().padding(top = maxOf(10.dp, labelHalfHeight))) {
        Box(modifier.fillMaxWidth().heightIn(min = 56.dp).warmFieldFrame(focused, enabled, 12.dp)
            .padding(start = 16.dp, end = 16.dp, top = topPadding, bottom = 16.dp), contentAlignment = Alignment.CenterStart) {
            content()
        }
        Text(label, Modifier.offset(x = 11.dp, y = -labelHalfHeight).background(colors.background).padding(horizontal = 4.dp),
            style = labelStyle, color = colors.onSurfaceVariant)
    }
}

@Composable
internal fun WarmNameEntry(label: String, name: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    NameOutline(label, modifier.semantics { contentDescription = label }
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick), enabled = enabled) {
        Text(name.ifBlank { "填写名称" }, style = MaterialTheme.typography.bodyLarge,
            color = if (name.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun WarmNamePage(
    label: String, name: String, onName: (String) -> Unit, onDone: () -> Unit, onBack: () -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true, errorMessage: String = "",
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var focused by remember { mutableStateOf(false) }
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(name, TextRange(name.length))) }
    val canSubmit = enabled && name.isNotBlank()
    fun submit() {
        if (!canSubmit) return
        keyboard?.hide()
        onDone()
    }
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
        .windowInsetsPadding(WindowInsets.systemBars).imePadding().testTag("name-editor")) {
        WarmCenteredTopBar("编辑名称", onBack = { keyboard?.hide(); onBack() }, endSlotWidth = 64.dp) {
            WarmActionButton("完成", ::submit, enabled = canSubmit, style = WarmActionStyle.text)
        }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp)) {
            if (errorMessage.isNotBlank()) Text(errorMessage, Modifier.padding(bottom = 4.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            BasicTextField(field, { field = it; onName(it.text) },
                Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { focused = it.isFocused }
                    .testTag("name-value").semantics { contentDescription = label },
                enabled = enabled, singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                decorationBox = { input -> NameOutline(label, focused = focused, enabled = enabled, content = input) })
        }
    }
    LaunchedEffect(Unit) {
        if (enabled) {
            focus.requestFocus()
            withFrameNanos { }
            keyboard?.show()
        }
    }
}
