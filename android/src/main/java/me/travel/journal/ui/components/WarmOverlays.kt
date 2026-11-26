package me.travel.journal.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.travel.journal.ui.theme.LocalReduceMotion
import kotlin.math.sqrt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WarmSheet(
    onDismissRequest: () -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.background,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismissRequest,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(22.dp), containerColor = containerColor,
        tonalElevation = 0.dp, scrimColor = Color.Black.copy(alpha = .28f), dragHandle = null,
        content = content)
}

@Composable
fun WarmSheetAction(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ListItem(modifier = modifier.clickable(onClick = onClick),
        headlineContent = { Text(label, style = MaterialTheme.typography.bodyLarge) },
        leadingContent = { Icon(icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurface) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent))
}

/** Render only explicitly reported success events. A new event with the same text restarts its own display. */
@Composable
fun WarmSuccessFeedback(message: String, event: Int, modifier: Modifier = Modifier) {
    if (event == 0) return
    val reduceMotion = LocalReduceMotion.current
    val alpha = remember(event) { Animatable(1f) }
    val iconScale = remember(event) { Animatable(.9f) }
    var visible by remember(event) { mutableStateOf(true) }
    LaunchedEffect(event) {
        if (!reduceMotion) launch {
            iconScale.animateTo(1f, spring(stiffness = 380f, dampingRatio = 18f / (2 * sqrt(380f))))
        }
        delay(2500)
        if (!reduceMotion) alpha.animateTo(0f, tween(180))
        visible = false
    }
    if (visible) {
        Row(modifier.graphicsLayer { this.alpha = alpha.value }.semantics { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(WarmIcons.check, null, Modifier.size(18.dp).graphicsLayer {
                val scale = if (reduceMotion) 1f else iconScale.value
                scaleX = scale
                scaleY = scale
            }, tint = MaterialTheme.colorScheme.tertiary)
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
        }
    }
}
