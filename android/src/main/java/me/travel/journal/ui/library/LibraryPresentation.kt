package me.travel.journal.ui.library

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.travel.journal.data.AssetStore
import me.travel.journal.objects
import me.travel.journal.ui.components.WarmActionButton
import me.travel.journal.ui.components.WarmCenteredTopBar
import me.travel.journal.ui.components.WarmIcons
import me.travel.journal.ui.components.WarmTopBar
import org.json.JSONObject

internal object LibraryIcons {
    private fun icon(name: String, outline: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(PathParser().parsePathString(outline).toNodes(), fill = null, stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round).build()

    val edit = icon("edit", "m14 5 5 5 M4 20l1.2-5.3L16.7 3.2a1.8 1.8 0 0 1 2.5 0l1.6 1.6a1.8 1.8 0 0 1 0 2.5L9.3 18.8 4 20Z")
    val photo = icon("photo", "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2Z M3 17l5-5 4 4 4-4 5 5 M10 8a1 1 0 1 1-2 0 1 1 0 0 1 2 0Z")
    val share = icon("share", "M12 16V3 M7 8l5-5 5 5 M6 10H4v11h16V10h-2")
    val file = icon("file", "M6 3h8l5 5v11a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2Z M14 3v6h5 M8 13h7 M8 17h7")
    val restore = icon("restore", "M3 4v6h6 M3 10a9 9 0 1 1 1.5 8 M12 7v5l3 2")
    val download = icon("download", "M12 3v12 M7 10l5 5 5-5 M4 16v5h16v-5")
}

@Composable
internal fun LibraryHeader(title: String, onBack: (() -> Unit)?, withDone: Boolean = false, action: @Composable RowScope.() -> Unit = {}) {
    if (onBack == null) WarmTopBar(title, actions = action)
    else WarmCenteredTopBar(title, onBack, endSlotWidth = if (withDone) 88.dp else 48.dp, actions = action)
}

@Composable
private fun NameOutline(modifier: Modifier = Modifier, focused: Boolean = false, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Box(modifier.fillMaxWidth().heightIn(min = 56.dp).drawBehind {
            if (focused) {
                for ((width, alpha) in listOf(5.dp to .08f, 2.dp to .16f)) {
                    val spread = width.toPx()
                    drawRoundRect(colors.primary.copy(alpha = alpha), Offset(-spread / 2, -spread / 2),
                        Size(size.width + spread, size.height + spread), CornerRadius(12.dp.toPx() + spread / 2),
                        style = Stroke(spread))
                }
            }
        }.background(colors.surface, shape)
            .border(if (focused) 2.dp else 1.dp, if (focused) colors.primary else colors.outline, shape)
            .padding(horizontal = 16.dp, vertical = 16.dp), contentAlignment = Alignment.CenterStart) {
            content()
        }
        Text("行程名称", Modifier.offset(x = 11.dp, y = (-9).dp).background(colors.background).padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

@Composable
internal fun NameEntry(name: String, onClick: () -> Unit, enabled: Boolean) {
    NameOutline(Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)) {
        Text(name.ifBlank { "填写名称" }, style = MaterialTheme.typography.bodyLarge,
            color = if (name.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun NameEditor(name: String, onName: (String) -> Unit, onDone: () -> Unit, enabled: Boolean) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var focused by remember { mutableStateOf(false) }
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(name, TextRange(name.length))) }
    BasicTextField(field, { field = it; onName(it.text) },
        Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { focused = it.isFocused }
            .testTag("library-name").semantics { contentDescription = "行程名称" },
        enabled = enabled, singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
            if (enabled && field.text.isNotBlank()) { keyboard?.hide(); onDone() }
        }),
        decorationBox = { input -> NameOutline(focused = focused, content = input) })
    LaunchedEffect(Unit) {
        if (enabled) {
            focus.requestFocus()
            keyboard?.show()
        }
    }
}

@Composable
internal fun CityEntry(city: String, onChange: (String) -> Unit, enabled: Boolean) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(WarmIcons.place, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        BasicTextField(city, onChange, Modifier.weight(1f).semantics { contentDescription = "目的地（可选）" },
            enabled = enabled, singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            decorationBox = { input ->
                Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.TopStart) {
                    if (city.isBlank()) Text("目的地（可选）", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    input()
                }
            })
    }
}

@Composable
internal fun GuideTextEntry(guide: String, onChange: (String) -> Unit, enabled: Boolean) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    var focused by remember { mutableStateOf(false) }
    BasicTextField(guide, onChange, Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
        .testTag("library-guide").semantics { contentDescription = "攻略文本" },
        enabled = enabled, minLines = 3, maxLines = 12,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary), decorationBox = { input ->
            Column(Modifier.fillMaxWidth().heightIn(min = 114.dp).background(colors.surface, shape)
                .then(if (focused) Modifier.border(2.dp, colors.primary, shape) else Modifier)
                .padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("攻略文本", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                Box {
                    if (guide.isEmpty()) Text("粘贴或输入攻略文本", style = MaterialTheme.typography.bodyLarge)
                    input()
                }
            }
        })
}

@Composable
internal fun LibraryImportOptions(s: LibraryState, onBack: () -> Unit, onApply: (String, String) -> Unit, modifier: Modifier) {
    var city by rememberSaveable { mutableStateOf(s.city) }
    var model by rememberSaveable { mutableStateOf(s.modelId) }
    LibraryOptionsPage("导入参数", "完成", onBack, { onApply(city, model) }, true, modifier) {
        OptionField("城市（可选）", city, { city = it })
        OptionField("DeepSeek 模型 ID", model, { model = it })
    }
}

@Composable
internal fun LibraryDraftOptions(draft: JSONObject, selected: JSONObject?, onBack: () -> Unit,
    onApply: (String, Int, String?, Int) -> Unit, modifier: Modifier) {
    val days = objects(draft.getJSONArray("days"))
    val eventId = selected?.getString("id")
    val currentDay = days.indexOfFirst { day -> objects(day.getJSONArray("events")).any { it.getString("id") == eventId } } + 1
    var name by rememberSaveable { mutableStateOf(draft.getString("title")) }
    var daysInput by rememberSaveable { mutableStateOf(days.size.toString()) }
    var target by rememberSaveable { mutableIntStateOf(currentDay) }
    val validCount = daysInput.toIntOrNull()?.takeIf { it in 1..30 }
    val available = validCount ?: days.size
    val targetDay = target.takeIf { it <= available } ?: 0
    LibraryOptionsPage("草稿设置", "保存草稿设置", onBack, {
        onApply(name, requireNotNull(validCount), eventId, targetDay)
    }, name.isNotBlank() && validCount != null, modifier) {
        OptionField("草稿名称", name, { name = it })
        OptionField("行程天数", daysInput, {
            if (it.length <= 2 && it.all { char -> char in '0'..'9' }) daysInput = it
        }, numeric = true)
        if (selected != null) {
            Text("移动当前活动", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelLarge)
            val location = draft.getJSONObject("locations").getJSONObject(selected.getString("locationId"))
            Text(location.getString("name"), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            var targetOpen by rememberSaveable { mutableStateOf(false) }
            Box {
                OptionTile("目标日期", if (targetDay == 0) "未排期" else "Day $targetDay", { targetOpen = true })
                DropdownMenu(targetOpen, { targetOpen = false }, Modifier.heightIn(max = 320.dp)) {
                    DropdownMenuItem({ Text("未排期") }, { target = 0; targetOpen = false })
                    (1..available).forEach { number ->
                        DropdownMenuItem({ Text("Day $number") }, { target = number; targetOpen = false })
                    }
                }
            }
            val columns = if (LocalDensity.current.fontScale > 1.3f) 2 else 5
            val quickTargets = (1..available.coerceAtMost(4)).toList() + 0
            quickTargets.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { number ->
                        FilledTonalButton({ target = number }, Modifier.weight(1f).heightIn(min = 44.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(contentColor = MaterialTheme.colorScheme.primary)) {
                            Text(if (number == 0) "未排期" else "Day $number", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryOptionsPage(title: String, action: String, onBack: () -> Unit, onApply: () -> Unit,
    enabled: Boolean, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val footerInset = if (maxHeight > 620.dp) 82.dp else 12.dp
        Column(Modifier.fillMaxSize()) {
            LibraryHeader(title, onBack)
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 12.dp, end = 12.dp, top = 18.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
            WarmActionButton(action, onApply, Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = footerInset), enabled = enabled)
        }
    }
}

@Composable
private fun OptionField(label: String, value: String, onChange: (String) -> Unit, numeric: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    BasicTextField(value, onChange, Modifier.fillMaxWidth().semantics { contentDescription = label },
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface), cursorBrush = SolidColor(colors.primary),
        singleLine = true, keyboardOptions = if (numeric) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
        decorationBox = { editor -> OptionTile(label, content = editor) })
}

@Composable
private fun OptionTile(label: String, value: String, onClick: () -> Unit) {
    OptionTile(label, Modifier.clickable(role = Role.Button, onClick = onClick)) {
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun OptionTile(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Column(modifier.fillMaxWidth().heightIn(min = 60.dp).background(colors.surface, shape).border(1.dp, colors.outline, shape)
        .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        content()
    }
}

@Composable
internal fun LibraryTonalButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    FilledTonalButton(onClick, modifier.heightIn(min = 46.dp), enabled,
        colors = ButtonDefaults.filledTonalButtonColors(contentColor = MaterialTheme.colorScheme.primary)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
internal fun TripDeletion(title: String, onCancel: () -> Unit, onDelete: () -> Unit, enabled: Boolean) {
    Dialog(onDismissRequest = { if (enabled) onCancel() },
        properties = DialogProperties(dismissOnBackPress = enabled, dismissOnClickOutside = enabled, usePlatformDefaultWidth = false)) {
        val window = (LocalView.current.parent as DialogWindowProvider).window
        SideEffect { window.setDimAmount(.38f) }
        Surface(Modifier.fillMaxWidth().padding(horizontal = 12.dp), shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("删除行程？", style = MaterialTheme.typography.labelLarge)
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text("删除后无法撤销。", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    LibraryTonalButton("取消", onCancel, Modifier.weight(1f), enabled)
                    Button(onDelete, Modifier.weight(1f).heightIn(min = 46.dp), enabled) {
                        Text("删除", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
internal fun LibraryActionRow(label: String, icon: ImageVector, onClick: () -> Unit, enabled: Boolean,
    sheet: Boolean = false, showChevron: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .drawBehind {
            if (!sheet) {
                val inset = if (showChevron) 0f else 6.dp.toPx()
                drawRoundRect(colors.surface, Offset(0f, inset), Size(size.width, size.height - 2 * inset), CornerRadius(14.dp.toPx()))
            }
        }
        .clickable(enabled, role = Role.Button, onClick = onClick).padding(horizontal = 18.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(24.dp), tint = colors.onSurface)
        Text(label, Modifier.weight(1f), style = if (showChevron) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleSmall,
            color = if (enabled) colors.onSurface else colors.onSurfaceVariant)
        if (showChevron) Icon(WarmIcons.chevron, null, Modifier.size(20.dp), tint = colors.onSurface)
    }
}

@Composable
internal fun RestPreference(selected: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape).background(colors.secondaryContainer)
        .then(if (selected) Modifier.border(1.dp, colors.primary, shape) else Modifier)
        .toggleable(selected, enabled = enabled, role = Role.Checkbox, onValueChange = onChange)
        .padding(start = 48.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text("留出更多休息时间", style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
internal fun libraryArtwork(file: String): ImageBitmap? {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(null, file) {
        value = withContext(Dispatchers.IO) {
            context.assets.open("b02-library/$file").use { BitmapFactory.decodeStream(it).asImageBitmap() }
        }
    }.value
}

@Composable
internal fun DraftHero(assetId: String?, assets: AssetStore, example: Boolean, onCover: () -> Unit, enabled: Boolean) {
    val custom by produceState<ImageBitmap?>(null, assetId) {
        value = assetId?.let { withContext(Dispatchers.IO) { BitmapFactory.decodeFile(assets.file(it).path)?.asImageBitmap() } }
    }
    val art = if (assetId == null && example) libraryArtwork("temple-cover.png") else custom
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().aspectRatio(18f / 7f).clip(RoundedCornerShape(14.dp)).background(colors.secondaryContainer)) {
        if (art != null) Image(art, "草稿封面", Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        IconButton(onCover, Modifier.align(Alignment.BottomEnd).padding(bottom = 5.dp), enabled = enabled) {
            Icon(LibraryIcons.photo, "更换草稿封面", Modifier.size(24.dp), tint = if (art == null) colors.onSurface else colors.onPrimary)
        }
    }
}
