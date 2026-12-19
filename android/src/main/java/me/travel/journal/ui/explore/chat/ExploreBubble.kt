package me.travel.journal.ui.explore.chat

import android.icu.text.BreakIterator
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import me.travel.journal.data.ChatBubbleColors
import me.travel.journal.ui.theme.LocalReduceMotion
import me.travel.journal.ui.theme.WarmColors

internal fun ChatBubbleColors.background(isUser: Boolean): Color = when {
    isUser -> if (userBlue) Color(0xFFE4EEF4) else Color(0xFFF4E7DF)
    else -> if (assistantGreen) Color(0xFFE5F0E8) else Color.White
}

@Composable
internal fun ExploreBubble(text: String, color: Color, selectable: Boolean = false, revealed: AnnotatedString? = null) {
    Surface(color = color, contentColor = WarmColors.text, shape = RoundedCornerShape(14.dp)) {
        val body: @Composable () -> Unit = {
            Text(revealed ?: AnnotatedString(text), Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Paragraph))
        }
        if (selectable) SelectionContainer(content = body) else body()
    }
}

@Composable
internal fun revealExploreStream(text: String): AnnotatedString {
    val reduceMotion = LocalReduceMotion.current
    val reveal = remember { ExploreStreamReveal() }
    val ends = remember(text) {
        val iterator = BreakIterator.getCharacterInstance().apply { setText(text) }
        buildList {
            iterator.first()
            var end = iterator.next()
            while (end != BreakIterator.DONE) {
                add(end)
                end = iterator.next()
            }
        }
    }
    var rendered by remember { mutableStateOf(AnnotatedString("")) }
    LaunchedEffect(text, reduceMotion) {
        if (reduceMotion) {
            reveal.acceptAll(text, ends.size)
            rendered = AnnotatedString(text)
        } else {
            do {
                withFrameNanos { now -> rendered = reveal.frame(text, ends, now) }
            } while (reveal.hasPending(ends.size))
        }
    }
    return if (reduceMotion) AnnotatedString(text) else rendered
}

/** Reveal state stays in the conversation while LazyColumn recycles offscreen rows. */
internal class ExploreStreamReveal {
    private data class Glyph(val start: Int, val end: Int, val beganAt: Long)

    private var source = ""
    private var revealed = 0
    private var nextGlyphAt = 0L
    private val transitioning = ArrayDeque<Glyph>()

    fun acceptAll(text: String, count: Int) {
        source = text
        revealed = count
        transitioning.clear()
        nextGlyphAt = 0L
    }

    fun hasPending(count: Int): Boolean = revealed < count || transitioning.isNotEmpty()

    fun frame(text: String, ends: List<Int>, now: Long): AnnotatedString {
        if (!text.startsWith(source)) acceptAll("", 0)
        source = text
        while (transitioning.firstOrNull()?.let { now - it.beganAt >= GlyphTransitionNanos } == true) {
            transitioning.removeFirst()
        }
        if (revealed < ends.size && now >= nextGlyphAt) {
            val start = if (revealed == 0) 0 else ends[revealed - 1]
            transitioning.addLast(Glyph(start, ends[revealed], now))
            revealed++
            nextGlyphAt = now + GlyphIntervalNanos
        }
        val end = if (revealed == 0) 0 else ends[revealed - 1]
        return buildAnnotatedString {
            append(text.substring(0, end))
            transitioning.forEach { glyph ->
                val clarity = ((now - glyph.beganAt).toFloat() / GlyphTransitionNanos).coerceIn(0f, 1f)
                addStyle(SpanStyle(color = WarmColors.text.copy(alpha = clarity.coerceAtLeast(.08f)),
                    shadow = Shadow(color = WarmColors.text.copy(alpha = (1f - clarity) * .65f),
                        blurRadius = 6f * (1f - clarity))), glyph.start, glyph.end)
            }
        }
    }

    private companion object {
        const val GlyphIntervalNanos = 30_000_000L
        const val GlyphTransitionNanos = 90_000_000L
    }
}
