package me.travel.journal.ui.components

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.travel.journal.ui.theme.LocalDisplayPreferences
import me.travel.journal.ui.theme.LocalReduceMotion
import me.travel.journal.ui.theme.WarmColors
import kotlinx.coroutines.flow.first
import kotlin.math.ceil
import kotlin.math.sqrt

private fun Modifier.growContent(reduceMotion: Boolean) =
    if (reduceMotion) this else animateContentSize(spring(stiffness = 1200f, dampingRatio = 80f / (2 * sqrt(1200f))))

val WarmPaperCardRadius = 18.dp
private const val ActivityCardOpacity = .65f
private val FieldLabelClearance = 8.dp

fun Modifier.warmPaperCardShadow(
    opacity: Float = 1f,
    blurRadius: Dp = 4.3.dp,
    cornerRadius: Dp = WarmPaperCardRadius,
) = drawWithCache {
    val radius = cornerRadius.toPx()
    val blur = blurRadius.toPx()
    val offset = 1.7.dp.toPx()
    val inset = ceil(blur * 2 + offset).toInt()
    val shadow = Bitmap.createBitmap(ceil(size.width).toInt() + inset * 2,
        ceil(size.height).toInt() + inset * 2, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(shadow)
    val edge = inset.toFloat()
    val bounds = RectF(edge, edge, edge + size.width, edge + size.height)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
    canvas.save()
    canvas.translate(0f, offset)
    paint.color = 0x1730271F
    canvas.drawRoundRect(bounds, radius, radius, paint)
    canvas.restore()
    paint.maskFilter = null
    paint.alpha = 255
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    canvas.drawRoundRect(bounds, radius, radius, paint)
    val image = shadow.asImageBitmap()
    onDrawBehind { drawImage(image, topLeft = Offset(-edge, -edge), alpha = opacity) }
}

@Composable
fun WarmCard(modifier: Modifier = Modifier, maxCardWidth: Dp = 336.dp, content: @Composable ColumnScope.() -> Unit) {
    val preferences = LocalDisplayPreferences.current
    val reduceMotion = LocalReduceMotion.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        Surface(Modifier.width((maxWidth * preferences.cardWidthRatio).coerceAtMost(maxCardWidth))
            .heightIn(min = preferences.cardDensity.minHeightDp.dp)
            .warmPaperCardShadow().growContent(reduceMotion),
            color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(WarmPaperCardRadius)) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = preferences.cardDensity.paddingDp.dp),
                verticalArrangement = Arrangement.spacedBy(preferences.verticalGapDp.dp), content = content)
        }
    }
}

@Composable
fun WarmIconButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick, modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
        Icon(icon, label, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun ActivityIcon(icon: ImageVector) {
    Box(Modifier.size(28.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(18.6.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun WarmActivityCard(
    startTime: String,
    endTime: String?,
    title: String,
    place: String,
    onClick: (() -> Unit)? = null,
    onMore: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    icon: ImageVector = WarmIcons.place,
    note: String? = null,
    timeRail: Dp = 0.dp,
) {
    val preferences = LocalDisplayPreferences.current
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val timeStyle = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
    val bodyStyle = MaterialTheme.typography.bodyLarge
    val timeWidth = with(density) {
        maxOf(measurer.measure(startTime, timeStyle, softWrap = false).size.width,
            endTime?.let { measurer.measure(it, timeStyle, softWrap = false).size.width } ?: 0).toDp()
    }.plus(4.dp).coerceAtLeast(56.dp)
    val fourCharacters = with(density) { measurer.measure("活动地点", bodyStyle, softWrap = false).size.width.toDp() }
    val gap = preferences.horizontalGapDp.dp
    val timeGap = gap + timeRail
    val reduceMotion = LocalReduceMotion.current
    @Composable fun time() {
        Column(Modifier.width(timeWidth), horizontalAlignment = Alignment.End) {
            Text(startTime, style = timeStyle, softWrap = false, color = MaterialTheme.colorScheme.onSurface)
            if (endTime != null) Text(endTime, style = timeStyle, softWrap = false, color = MaterialTheme.colorScheme.onSurface)
        }
    }
    @Composable fun card(width: Dp) {
        Surface(modifier = Modifier.width(width)
            .heightIn(min = preferences.cardDensity.minHeightDp.dp).warmPaperCardShadow(ActivityCardOpacity).growContent(reduceMotion)
            .then(if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)),
            color = MaterialTheme.colorScheme.surface.copy(alpha = ActivityCardOpacity),
            contentColor = MaterialTheme.colorScheme.onSurface, shape = RoundedCornerShape(WarmPaperCardRadius)) {
            val actionWidth = if (onMore != null) 48.dp + gap else 0.dp
            val stacked = width < fourCharacters + 28.dp + actionWidth + gap + 16.dp
            @Composable fun heading(modifier: Modifier = Modifier) {
                Text(title, modifier, style = MaterialTheme.typography.titleSmall.copy(lineBreak = LineBreak.Heading))
            }
            @Composable fun description() {
                Text(place, style = MaterialTheme.typography.bodySmall.copy(lineBreak = LineBreak.Heading),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!note.isNullOrBlank()) Text(note, style = MaterialTheme.typography.bodySmall)
            }
            if (stacked) {
                Column(Modifier.padding(horizontal = 8.dp, vertical = preferences.cardDensity.paddingDp.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        ActivityIcon(icon)
                        Spacer(Modifier.weight(1f))
                        if (onMore != null) WarmIconButton(WarmIcons.more, "$title，更多", onMore)
                    }
                    heading()
                    description()
                }
            } else {
                Row(Modifier.padding(start = 8.dp, end = 8.dp, top = preferences.cardDensity.paddingDp.dp,
                    bottom = preferences.cardDensity.paddingDp.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(gap)) {
                    ActivityIcon(icon)
                    Box(Modifier.weight(1f)) {
                        Column(Modifier.fillMaxWidth()) {
                            heading(Modifier.padding(end = if (onMore == null) 0.dp else 48.dp))
                            description()
                        }
                        if (onMore != null) {
                            Box(Modifier.align(Alignment.TopEnd).size(48.dp)
                                .clickable(role = Role.Button, onClick = onMore),
                                contentAlignment = Alignment.TopCenter) {
                                Icon(WarmIcons.more, "$title，更多", Modifier.size(24.dp),
                                    tint = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
        }
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val availableWidth = maxWidth
        val besideWidth = ((availableWidth - timeWidth - timeGap) * preferences.cardWidthRatio).coerceAtMost(260.dp)
        if (besideWidth >= (fourCharacters + 24.dp).coerceAtLeast(160.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(timeGap), verticalAlignment = Alignment.CenterVertically) {
                time()
                card(besideWidth)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(preferences.verticalGapDp.dp)) {
                time()
                card((availableWidth * preferences.cardWidthRatio).coerceAtMost(260.dp))
            }
        }
    }
}

@Composable
fun WarmInfoRow(label: String, value: String, modifier: Modifier = Modifier,
    icon: ImageVector? = null, onClick: (() -> Unit)? = null) {
    val preferences = LocalDisplayPreferences.current
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(vertical = preferences.cardDensity.paddingDp.dp),
        horizontalArrangement = Arrangement.spacedBy(preferences.horizontalGapDp.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Box(Modifier.size(32.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val labelStyle = MaterialTheme.typography.bodySmall
        val valueStyle = MaterialTheme.typography.bodyLarge
        val secondary = MaterialTheme.colorScheme.onSurfaceVariant
        BoxWithConstraints(Modifier.weight(1f)) {
            if (value.isBlank()) Text(label, style = valueStyle)
            else if (icon != null && maxWidth >= 144.dp && preferences.fontScale <= 1.15f && LocalDensity.current.fontScale <= 1.15f) {
                Row(horizontalArrangement = Arrangement.spacedBy(preferences.horizontalGapDp.dp)) {
                    Text(label, Modifier.width(64.dp).alignByBaseline(), style = labelStyle, color = secondary)
                    Text(value, Modifier.weight(1f).alignByBaseline(), style = valueStyle)
                }
            } else Column {
                Text(label, style = labelStyle, color = secondary)
                Text(value, style = valueStyle)
            }
        }
        if (onClick != null) Icon(WarmIcons.chevron, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun WarmInput(
    value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier,
    singleLine: Boolean = false, minLines: Int = 1, maxLines: Int = Int.MAX_VALUE,
    enabled: Boolean = true, isError: Boolean = false,
    supportingText: String? = null, keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val focusColor = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value, onValueChange,
        Modifier.fillMaxWidth().heightIn(min = 60.dp + FieldLabelClearance).onFocusChanged { focused = it.isFocused }.drawBehind {
            if (focused) {
                // Material3 places its visual outline below the space reserved for the floating label.
                val outlineTop = FieldLabelClearance.roundToPx().toFloat()
                for ((spread, alpha) in listOf(5.dp to .08f, 2.dp to .16f)) {
                    val radius = spread.toPx()
                    drawRoundRect(focusColor.copy(alpha = alpha), Offset(-radius / 2, outlineTop - radius / 2),
                        Size(size.width + radius, size.height - outlineTop + radius),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx() + radius / 2),
                        style = Stroke(radius))
                }
            }
        },
        enabled = enabled, textStyle = MaterialTheme.typography.bodyLarge,
        label = { Text(label, style = MaterialTheme.typography.bodySmall) },
        isError = isError, singleLine = singleLine, minLines = minLines, maxLines = maxLines, keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions, visualTransformation = visualTransformation, trailingIcon = trailingIcon,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MaterialTheme.colorScheme.primary,
            focusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant, cursorColor = MaterialTheme.colorScheme.primary,
            focusedContainerColor = MaterialTheme.colorScheme.surface, unfocusedContainerColor = MaterialTheme.colorScheme.surface))
        if (supportingText != null) Text(supportingText, Modifier.padding(horizontal = 12.dp),
            style = MaterialTheme.typography.bodySmall,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun WarmTrafficSlot(text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    icon: ImageVector = WarmIcons.transport) {
    val preferences = LocalDisplayPreferences.current
    val textStyle = MaterialTheme.typography.bodySmall
    val belowBaseline = with(LocalDensity.current) { (textStyle.fontSize.toPx() * .125f).toInt() }
    Row(modifier.fillMaxWidth().heightIn(min = preferences.trafficSlotDp.dp).clickable(onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(preferences.horizontalGapDp.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(20.dp).alignBy { it.measuredHeight - belowBaseline },
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, Modifier.alignByBaseline(), style = textStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

enum class WarmActionStyle { primary, tonal, text, destructive }

@Composable
fun WarmActionButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, style: WarmActionStyle = WarmActionStyle.primary) {
    val padding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
    val content: @Composable RowScope.() -> Unit = { Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
    when (style) {
        WarmActionStyle.primary -> Button(onClick, modifier, enabled, contentPadding = padding, content = content)
        WarmActionStyle.tonal -> FilledTonalButton(onClick, modifier, enabled, contentPadding = padding, content = content,
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary))
        WarmActionStyle.text -> TextButton(onClick, modifier, enabled, contentPadding = padding, content = content)
        WarmActionStyle.destructive -> Button(onClick, modifier, enabled,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error), contentPadding = padding, content = content)
    }
}

@Composable
fun WarmTopBar(title: String, modifier: Modifier = Modifier, onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) WarmIconButton(WarmIcons.back, "返回", onBack)
        Text(title, Modifier.weight(1f).padding(vertical = 8.dp), style = MaterialTheme.typography.titleLarge)
        actions()
    }
}

/** The centered search/title layout reserves both side slots even when there is no end action. */
@Composable
fun WarmCenteredTopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier,
    endSlotWidth: Dp = 48.dp, actions: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        WarmIconButton(WarmIcons.back, "返回", onBack)
        Text(title, Modifier.weight(1f).padding(vertical = 8.dp), style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center)
        Row(Modifier.widthIn(min = endSlotWidth), horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

@Composable
fun WarmSelectionPill(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: Role = Role.RadioButton,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.heightIn(min = 48.dp).selectable(selected, enabled, role, onSelect),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, Modifier.background(if (selected) colors.primary else Color.Transparent,
            RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 5.dp),
            color = if (selected) colors.onPrimary else colors.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium, softWrap = false)
    }
}

/** Dates use the same selected pill and minimum touch height across itinerary, map and assessment. */
@Composable
fun WarmDateStrip(
    dates: List<Pair<String?, String>>,
    selected: String?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onSelect: (String?) -> Unit,
) {
    val density = LocalDensity.current
    val labelStyle = MaterialTheme.typography.labelMedium
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val minWidth = dates.maxOf { (_, label) ->
            with(density) { measurer.measure(label, labelStyle, softWrap = false).size.width.toDp() }
        } + 24.dp
        val tabWidth = maxOf(maxWidth / dates.size, minWidth, 56.dp)
        val tabPx = with(density) { tabWidth.roundToPx() }
        val viewportPx = with(density) { maxWidth.roundToPx() }
        val index = dates.indexOfFirst { it.first == selected }
        val start = index * tabPx
        val end = start + tabPx
        val scroll = rememberScrollState()
        if (index >= 0 && tabPx * dates.size > viewportPx) {
            LaunchedEffect(index, tabPx, viewportPx) {
                val viewport = snapshotFlow { scroll.viewportSize }.first { it > 0 }
                when {
                    start < scroll.value -> scroll.scrollTo(start)
                    end > scroll.value + viewport -> scroll.scrollTo(end - viewport)
                }
            }
        }
        Row(Modifier.horizontalScroll(scroll).selectableGroup()) {
            dates.forEach { (id, label) ->
                WarmSelectionPill(label, id == selected, { if (id != selected) onSelect(id) },
                    modifier = Modifier.width(tabWidth), enabled = enabled, role = Role.Tab)
            }
        }
    }
}

enum class WarmRootDestination(val label: String, val icon: ImageVector) {
    trip("行程", WarmIcons.trip), map("地图", WarmIcons.map), explore("探索", WarmIcons.explore), library("行程库", WarmIcons.library)
}

@Composable
fun WarmRootBar(selected: WarmRootDestination, onSelect: (WarmRootDestination) -> Unit, modifier: Modifier = Modifier) {
    val destinations = WarmRootDestination.entries
    val labelStyle = MaterialTheme.typography.labelMedium
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val tabPadding = 4.dp
    val iconWidth = 56.dp
    Surface(color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            val minimumWidths = destinations.map { destination ->
                val labelWidth = with(density) {
                    textMeasurer.measure(destination.label, labelStyle, softWrap = false).size.width.toDp()
                }
                maxOf(48.dp, iconWidth * .8f, labelWidth) + tabPadding * 2
            }
            val visualWidth = maxWidth * .8f
            val requiredWidth = minimumWidths.fold(0.dp) { total, width -> total + width }
            val rowWidth = maxOf(visualWidth, requiredWidth).coerceAtMost(maxWidth)
            val equalWidth = rowWidth / destinations.size
            val fitsEqualTabs = minimumWidths.all { it <= equalWidth }
            val extraPerTab = (rowWidth - requiredWidth).coerceAtLeast(0.dp) / destinations.size

            Row(Modifier.width(rowWidth).align(Alignment.Center).selectableGroup()) {
                destinations.forEachIndexed { index, destination ->
                    val active = destination == selected
                    val weight = if (fitsEqualTabs) 1f else (minimumWidths[index] + extraPerTab).value
                    val color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    Column(
                        Modifier.weight(weight).heightIn(min = 72.dp)
                            .selectable(active, onClick = { onSelect(destination) }, role = Role.Tab)
                            .padding(horizontal = tabPadding, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                    ) {
                        Box(
                            Modifier.width(iconWidth * .8f).height(32.dp)
                                .background(if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                    RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(destination.icon, null, Modifier.size(24.dp), tint = color)
                        }
                        Text(destination.label, style = labelStyle, textAlign = TextAlign.Center, color = color,
                            maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

/** Shared form shell keeps its actions outside the scrolling content and above the real IME. */
@Composable
fun WarmFormPage(title: String, modifier: Modifier = Modifier, onBack: (() -> Unit)? = null,
    topActions: @Composable RowScope.() -> Unit = {}, bottomBar: @Composable () -> Unit = {},
    actions: @Composable () -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    val focusManager = LocalFocusManager.current
    val preferences = LocalDisplayPreferences.current
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
        .windowInsetsPadding(WindowInsets.systemBars).imePadding()
        .pointerInput(focusManager) { detectTapGestures { focusManager.clearFocus() } }) {
        WarmTopBar(title, onBack = onBack, actions = topActions)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(preferences.verticalGapDp.dp), content = content)
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) { actions() }
        bottomBar()
    }
}
