package me.travel.journal.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import me.travel.journal.data.ChatBubbleColors
import me.travel.journal.ui.components.WarmActionButton
import me.travel.journal.ui.components.WarmActionStyle
import me.travel.journal.ui.components.WarmIcons
import me.travel.journal.ui.explore.chat.ExploreBubble
import me.travel.journal.ui.explore.chat.background
import me.travel.journal.ui.theme.WarmColors

@Composable
internal fun ChatBubbleSettings(colors: ChatBubbleColors, enabled: Boolean, onUser: (Boolean) -> Unit,
    onAssistant: (Boolean) -> Unit, onReset: () -> Unit) {
    BubbleColorOptions("我的气泡颜色", "暖杏", "浅蓝", ChatBubbleColors().background(true),
        ChatBubbleColors(userBlue = true).background(true), colors.userBlue, enabled, onUser)
    BubbleColorOptions("助手气泡颜色", "白色", "浅绿", ChatBubbleColors().background(false),
        ChatBubbleColors(assistantGreen = true).background(false), colors.assistantGreen, enabled, onAssistant)
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("气泡预览", style = MaterialTheme.typography.labelLarge)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            ExploreBubble(AnnotatedString("我们先去天坛。"), colors.background(true))
        }
        ExploreBubble(AnnotatedString("我来安排路线。"), colors.background(false))
    }
    WarmActionButton("恢复默认颜色", onReset, enabled = enabled, style = WarmActionStyle.text)
}

@Composable
private fun BubbleColorOptions(title: String, first: String, second: String, firstColor: Color, secondColor: Color,
    secondSelected: Boolean, enabled: Boolean, onChoose: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surface, shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BubbleColorOption(first, firstColor, !secondSelected, enabled, Modifier.weight(1f)) { onChoose(false) }
                BubbleColorOption(second, secondColor, secondSelected, enabled, Modifier.weight(1f)) { onChoose(true) }
            }
        }
    }
}

@Composable
private fun BubbleColorOption(label: String, color: Color, selected: Boolean, enabled: Boolean, modifier: Modifier, onChoose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier, color = color, contentColor = WarmColors.text, shape = RoundedCornerShape(12.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.primary else Color(0xFF9B8A7A))) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onChoose)
            .padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            if (selected) Icon(WarmIcons.check, null, Modifier.size(18.dp), tint = colors.primary)
        }
    }
}
