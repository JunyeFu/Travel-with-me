package me.travel.journal.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.travel.journal.title
import me.travel.journal.ui.theme.LocalDisplayPreferences
import org.json.JSONObject

private const val CoverAspectRatio = 18f / 7f
private val CoverBlue = Color(0xFF558DA8)
private val CoverShade = Color(0xFF386175)
private val CoverQuantity = Regex("""\d+(?:天|个地点)""")

internal fun tripCoverSubtitle(trip: JSONObject): String {
    val days = trip.getJSONArray("days")
    val count = (0 until days.length()).sumOf { days.getJSONObject(it).getJSONArray("events").length() } +
        trip.getJSONArray("unscheduled").length()
    return listOf(trip.optString("city"), "${days.length()}天", "${count}个地点")
        .filter(String::isNotBlank).joinToString(" · ")
}

@Composable
internal fun TripCover(
    trip: JSONObject,
    coverFile: File?,
    actionLabel: String?,
    modifier: Modifier = Modifier,
    onAction: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val demo = coverFile == null && trip.getString("id") == "demo-trip-bj-may"
    key(coverFile, demo) {
        val photo by produceState<Bitmap?>(null) {
            value = withContext(Dispatchers.IO) {
                when {
                    demo -> context.assets.open("b01-itinerary/temple-photo.png").use { BitmapFactory.decodeStream(it) }
                    coverFile != null -> {
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(coverFile.path, bounds)
                        BitmapFactory.decodeFile(coverFile.path, BitmapFactory.Options().apply {
                            inSampleSize = maxOf(1, bounds.outWidth / 1080, bounds.outHeight / 420)
                        })
                    }
                    else -> null
                }
            }
        }
        TripCover(trip.title(), tripCoverSubtitle(trip), photo, actionLabel, modifier, onAction, demo)
    }
}

/** The preview supplies the cropped bitmap and the same label, with no action to invoke. */
@Composable
internal fun TripCover(
    title: String,
    subtitle: String,
    photo: Bitmap?,
    actionLabel: String?,
    modifier: Modifier = Modifier,
    onAction: (() -> Unit)? = null,
    demo: Boolean = false,
    imageDescription: String = "行程封面",
) {
    val colors = MaterialTheme.colorScheme
    val hasPhoto = photo != null || demo
    val textColor = if (hasPhoto) Color.White else colors.onSurface
    val largeText = LocalDensity.current.fontScale * LocalDisplayPreferences.current.fontScale > 1.3f
    val typography = MaterialTheme.typography
    BoxWithConstraints(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
        .background(if (hasPhoto) CoverShade else colors.surfaceVariant)) {
        val coverWidth = maxWidth
        val coverHeight = coverWidth / CoverAspectRatio
        Layout(content = {
            if (hasPhoto) {
                Box(Modifier.fillMaxWidth().height(coverHeight).background(CoverBlue)) {
                    photo?.let {
                        Image(it.asImageBitmap(), imageDescription, Modifier.align(Alignment.CenterEnd)
                            .fillMaxWidth(if (demo) 7f / 12f else 1f).fillMaxHeight(), contentScale = ContentScale.Crop)
                    }
                    Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0f to CoverShade,
                        .40f to CoverShade.copy(alpha = .98f), .70f to CoverShade.copy(alpha = 0f))))
                }
            }
            Column(Modifier.fillMaxWidth().heightIn(min = coverHeight)
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp),
                verticalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.padding(horizontal = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val titleStyle = if (largeText) typography.titleLarge.copy(lineBreak = LineBreak.Heading)
                        else typography.titleLarge
                    if (title.isNotEmpty()) Text(title, color = textColor, style = titleStyle,
                        maxLines = if (largeText) 2 else 4, overflow = TextOverflow.Ellipsis)
                    if (subtitle.isNotEmpty()) {
                        val visibleSubtitle = if (largeText) {
                            CoverQuantity.replace(subtitle) { it.value.asIterable().joinToString("\u2060") }
                                .replace(" · ", "\u00a0· ")
                        } else subtitle
                        Text(visibleSubtitle,
                            modifier = Modifier.clearAndSetSemantics { text = AnnotatedString(subtitle) },
                            color = textColor, style = typography.bodySmall, maxLines = 2,
                            overflow = TextOverflow.Ellipsis)
                    }
                }
                if (actionLabel != null) {
                    Box(Modifier.padding(top = 4.dp).heightIn(min = 48.dp)
                        .then(if (onAction != null) Modifier.clickable(role = Role.Button, onClick = onAction) else Modifier),
                        contentAlignment = Alignment.CenterStart) {
                        Surface(Modifier.widthIn(min = coverWidth * 5 / 16), color = Color.White,
                            contentColor = colors.onSurface, shape = CircleShape) {
                            Row(Modifier.heightIn(min = 30.dp).padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Icon(WarmIcons.clock, null, Modifier.size(18.dp))
                                Text(actionLabel, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }) { children, constraints ->
            val image = if (hasPhoto) children.first().measure(constraints) else null
            val content = children.last().measure(constraints)
            // Long titles and large text keep the original photo framing and get room below it.
            val contentY = if (image != null && content.height > image.height) image.height else 0
            layout(content.width, constraints.constrainHeight(contentY + content.height)) {
                image?.placeRelative(0, 0)
                content.placeRelative(0, contentY)
            }
        }
    }
}
