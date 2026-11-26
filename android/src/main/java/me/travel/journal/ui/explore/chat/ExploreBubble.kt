package me.travel.journal.ui.explore.chat

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import me.travel.journal.data.ChatBubbleColors
import me.travel.journal.ui.theme.WarmColors

internal fun ChatBubbleColors.background(isUser: Boolean): Color = when {
    isUser -> if (userBlue) Color(0xFFE4EEF4) else Color(0xFFF4E7DF)
    else -> if (assistantGreen) Color(0xFFE5F0E8) else Color.White
}

@Composable
internal fun ExploreBubble(text: String, color: Color, selectable: Boolean = false) {
    Surface(color = color, contentColor = WarmColors.text, shape = RoundedCornerShape(14.dp)) {
        val body: @Composable () -> Unit = {
            Text(text, Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Paragraph))
        }
        if (selectable) SelectionContainer(content = body) else body()
    }
}
