package me.travel.journal.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.LineBreak

@Composable
internal fun WarmFileName(name: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    val extensionStart = name.lastIndexOf('.')
    val suffix = name.substring(extensionStart.coerceAtLeast(0))
    // Allow a wrap before the extension, and keep the original name for accessibility and file operations.
    val display = if (extensionStart > 0 && suffix.lowercase() in setOf(".png", ".json", ".zip")) {
        name.substring(0, extensionStart) + "\u200B" + suffix.toList().joinToString("\u2060")
    } else name
    Text(display, modifier.clearAndSetSemantics { text = AnnotatedString(name) }, color = color,
        style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Paragraph))
}
