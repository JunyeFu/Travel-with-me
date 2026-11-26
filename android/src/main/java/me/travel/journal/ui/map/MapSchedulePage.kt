package me.travel.journal.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import me.travel.journal.R
import me.travel.journal.application.MapPlace
import me.travel.journal.data.CardDensity
import me.travel.journal.ui.components.warmPaperCardShadow
import me.travel.journal.ui.theme.LocalDisplayPreferences

@Composable
internal fun MapScheduleButton(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.clickable(role = Role.Button, onClick = onClick)
        .semantics { contentDescription = "日程，${count}项活动" }) {
        Box(Modifier.size(48.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.map_schedule_backpack), null, Modifier.size(24.dp), tint = Color.Unspecified)
        }
        Box(Modifier.padding(start = 33.dp).sizeIn(minWidth = 24.dp, minHeight = 24.dp)
            .background(Color(0xFFB3261E), CircleShape).padding(horizontal = 4.dp)
            .clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
            Text(count.toString(), style = MaterialTheme.typography.labelMedium, color = Color.White, softWrap = false)
        }
    }
}

/** The full-screen surface owns Back while the caller's MapView and camera stay mounted. */
@Composable
internal fun MapSchedulePage(dateLabel: String, places: List<MapPlace>, onBack: () -> Unit,
    onSelect: (MapPlace) -> Unit) {
    val preferences = LocalDisplayPreferences.current
    val radius = 14.dp
    val minimumCardHeight = (52 + preferences.cardDensity.minHeightDp - CardDensity.compact.minHeightDp).dp
    Dialog(onDismissRequest = onBack, properties = DialogProperties(
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false,
    )) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onBack, Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                        Icon(painterResource(R.drawable.map_schedule_back), "返回", Modifier.size(24.dp), tint = Color.Unspecified)
                    }
                    Text("日程", Modifier.padding(start = 9.dp, top = 8.dp, bottom = 8.dp),
                        style = MaterialTheme.typography.titleLarge)
                }
                Text(dateLabel, Modifier.padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 12.dp),
                    style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy((preferences.verticalGapDp + 3).dp)) {
                    if (places.isEmpty()) {
                        item {
                            Text("当天没有活动", style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    items(places, key = { it.ref.eventId }) { place ->
                        Surface(Modifier.fillMaxWidth(preferences.cardWidthRatio)
                            .heightIn(min = minimumCardHeight)
                            .warmPaperCardShadow(blurRadius = 2.2.dp, cornerRadius = radius)
                            .clickable(role = Role.Button, onClick = { onSelect(place) }),
                            shape = RoundedCornerShape(radius), color = MaterialTheme.colorScheme.surface) {
                            Box(Modifier.padding(horizontal = 13.dp, vertical = preferences.cardDensity.paddingDp.dp),
                                contentAlignment = Alignment.CenterStart) {
                                Text(place.title, style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
