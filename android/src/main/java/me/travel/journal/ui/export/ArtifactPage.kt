package me.travel.journal.ui.export

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.ViewModelProvider
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.travel.journal.application.*
import me.travel.journal.data.MutationResult
import me.travel.journal.platform.*
import me.travel.journal.ui.components.*

/** Complete manual consumer. Agent callers use the same ArtifactActions and return an explicit UI request. */
@Composable
fun ArtifactPage(ctx: ComponentActivity, actions: ArtifactActions, entryId: String, tripId: String?, initialDayId: String? = null, close: () -> Unit) {
    val model = remember(ctx) { ViewModelProvider(ctx)[ArtifactUiModel::class.java] }
    key(entryId) {
        ArtifactEntry(ctx, model, entryId, "完成", close) {
            model.open(actions, entryId, tripId, initialDayId)
        }
    }
}

@Composable
internal fun ExistingArtifactPreviewPage(ctx: ComponentActivity, entryId: String, artifact: ArtifactRef, onBack: () -> Unit,
    saveOnOpen: Boolean = false, recordSave: ((ArtifactSystemStatus) -> MutationResult)? = null) {
    val model = remember(ctx) { ViewModelProvider(ctx)[ArtifactUiModel::class.java] }
    key(entryId) {
        ArtifactEntry(ctx, model, entryId, "返回会话", onBack, saveOnOpen, recordSave) { model.openPreview(entryId, artifact, recordSave) }
    }
}

fun invalidateArtifactEntry(ctx: ComponentActivity, entryId: String) {
    ViewModelProvider(ctx)[ArtifactUiModel::class.java].invalidate(entryId)
}

@Composable private fun ArtifactEntry(ctx: ComponentActivity, model: ArtifactUiModel,
    entryId: String, doneLabel: String, close: () -> Unit, saveOnOpen: Boolean = false,
    recordSave: ((ArtifactSystemStatus) -> MutationResult)? = null, open: () -> Unit) {
    val state = model.state
    var explainPermission by rememberSaveable { mutableStateOf(false) }
    fun saveAlbum() {
        if (ArtifactFiles.needsAlbumPermission(ctx)) {
            if (model.isEntry(entryId) && !model.locked()) explainPermission = true
        } else model.saveAlbum(ctx, entryId, recorder = recordSave)
    }
    LaunchedEffect(model, entryId) {
        val firstOpen = !model.isEntry(entryId)
        open()
        if (firstOpen && saveOnOpen) saveAlbum()
    }
    val ready = state.entryId == entryId
    fun finish() { if (model.close(entryId)) close() }
    fun leave() {
        if (saveOnOpen && state.stage == ArtifactPageStage.saved) finish()
        else if (model.back(entryId)) close()
    }
    val request = model.systemRequest(entryId)
    val file = state.artifact
    val recorder by rememberUpdatedState(recordSave)
    if (request != null && file != null) {
        DisposableEffect(ctx, request) {
            val registry = ctx.activityResultRegistry
            val launcher = when (request.operation) {
                ArtifactSystemOperation.document -> registry.register(request.ticket,
                    ActivityResultContracts.CreateDocument(file.mimeType)) {
                    model.documentResult(ctx, entryId, it, request.ticket, recorder)
                }
                ArtifactSystemOperation.permission -> registry.register(request.ticket,
                    ActivityResultContracts.RequestPermission()) {
                    model.permissionResult(ctx, entryId, it, request.ticket, recorder)
                }
            }
            if (model.claimLaunch(request)) {
                val input = if (request.operation == ArtifactSystemOperation.document) file.displayName else Manifest.permission.WRITE_EXTERNAL_STORAGE
                try { launcher.launch(input) }
                catch (_: ActivityNotFoundException) { model.systemLaunchFailed(entryId) }
                catch (_: SecurityException) { model.systemLaunchFailed(entryId) }
            }
            onDispose { launcher.unregister() }
        }
    }
    fun share() {
        if (!model.isEntry(entryId)) return
        val artifact = state.artifact ?: return
        try { ctx.startActivity(ArtifactFiles.shareIntent(artifact)); model.shareLaunched(entryId) }
        catch (_: ActivityNotFoundException) { model.systemLaunchFailed(entryId) }
        catch (_: SecurityException) { model.systemLaunchFailed(entryId) }
    }
    Dialog(onDismissRequest = ::leave, properties = DialogProperties(usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false, dismissOnBackPress = ready && !model.locked(), dismissOnClickOutside = false)) {
        val directSavePending = saveOnOpen && (!ready || state.busy)
        val directReceipt = saveOnOpen && ready && (state.stage == ArtifactPageStage.saved || state.stage == ArtifactPageStage.share)
        if (saveOnOpen) {
            val window = (LocalView.current.parent as DialogWindowProvider).window
            SideEffect { window.setDimAmount(if (directSavePending) .28f else 0f) }
        }
        if (directSavePending || directReceipt) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (directSavePending) CircularProgressIndicator()
            }
        } else Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (!ready) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else if (state.stage == ArtifactPageStage.options) {
                ArtifactOptions(state, model, entryId, ::leave, Modifier.systemBarsPadding())
            } else {
                state.artifact?.let { artifact ->
                    ArtifactPreviewPage(ctx, artifact, state.busy, !model.locked(),
                        state.message.takeIf { state.stage == ArtifactPageStage.preview }.orEmpty(),
                        ::leave, ::saveAlbum, { model.beginSystem(entryId) }, model::showShare, Modifier.systemBarsPadding())
                }
            }
        }
        val artifact = state.artifact
        val saved = model.savedResult
        if (ready && artifact != null && saved != null && state.stage == ArtifactPageStage.saved) {
            ArtifactSavedSheet(artifact, saved, doneLabel, state.savedDisplayName,
                onBack = ::leave, onDone = ::finish, onShare = model::showShare,
                receiptMessage = state.message.takeIf { it != saved.message }.orEmpty())
        }
        if (ready && artifact != null && state.stage == ArtifactPageStage.share) {
            ArtifactShareSheet(ctx, artifact, state.message, ::leave, ::share)
        }
    }
    if (explainPermission) AlertDialog(
        onDismissRequest = { explainPermission = false; model.cancelSystem(entryId) },
        title = { Text("保存到相册") }, text = { Text("允许写入照片，才能把这张长图保存到相册。也可以取消，改存到文件位置。") },
        confirmButton = { TextButton(onClick = {
            explainPermission = false
            model.beginSystem(entryId, ArtifactSystemOperation.permission)
        }) { Text("授权并保存") } },
        dismissButton = { TextButton(onClick = { explainPermission = false; model.cancelSystem(entryId) }) { Text("取消") } },
    )
}

@Composable
private fun ArtifactOptions(state: ArtifactUiState, model: ArtifactUiModel, entryId: String, back: () -> Unit, modifier: Modifier) {
    val enabled = !model.locked()
    Column(modifier.fillMaxSize()) {
        WarmCenteredTopBar("导出行程", back)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(state.choices.tripTitle.ifBlank { "当前工作区" }, style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!state.json, { model.format(false) }, { Text("长图") }, Modifier.heightIn(min = 48.dp), enabled)
                FilterChip(state.json, { model.format(true) }, { Text("JSON · 全部行程") }, Modifier.heightIn(min = 48.dp), enabled)
            }
            if (state.json) {
                Text("JSON 可重新导入。封面和图片请使用完整备份。", style = MaterialTheme.typography.bodySmall)
            } else {
                if (state.choices.days.isEmpty()) Text("当前没有可导出的行程，可以先保存 JSON。")
                val scopes = listOf(null to "整条行程") + state.choices.days + listOf("" to "仅未排期")
                scopes.forEach { (id, title) ->
                    FilterChip(state.options.dayId == id, { model.options(state.options.copy(dayId = id)) },
                        { Text(title) }, Modifier.heightIn(min = 48.dp), enabled)
                }
                ArtifactToggle("包含备注", state.options.notes, enabled) { model.options(state.options.copy(notes = it)) }
                ArtifactToggle("包含交通", state.options.transport, enabled) { model.options(state.options.copy(transport = it)) }
                if (state.options.dayId != "") {
                    ArtifactToggle("包含未排期", state.options.unscheduled, enabled) { model.options(state.options.copy(unscheduled = it)) }
                }
            }
        }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ArtifactMessage(state.message)
            WarmActionButton(if (state.generating) "正在生成…" else "生成文件", { model.generate(entryId) },
                Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = enabled && (state.json || state.choices.days.isNotEmpty()))
            if (state.generating) {
                WarmActionButton("取消生成", { model.cancelGeneration(entryId) },
                    Modifier.fillMaxWidth().heightIn(min = 48.dp), style = WarmActionStyle.text)
            }
        }
    }
}

@Composable
internal fun ArtifactPreviewPage(context: Context, artifact: ArtifactRef, busy: Boolean, enabled: Boolean, message: String,
    onBack: () -> Unit, onSaveAlbum: () -> Unit, onSaveFile: () -> Unit, onShare: () -> Unit, modifier: Modifier = Modifier) {
    val png = artifact.mimeType == "image/png"
    var fileMenu by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        WarmCenteredTopBar(if (png) "长图预览" else "文件已生成", onBack) {
            if (png && enabled) {
                Box {
                    WarmIconButton(WarmIcons.more, "更多文件操作", { fileMenu = true })
                    DropdownMenu(expanded = fileMenu, onDismissRequest = { fileMenu = false }) {
                        DropdownMenuItem(text = { Text("保存到文件位置") }, onClick = {
                            fileMenu = false
                            onSaveFile()
                        })
                    }
                }
            }
        }
        Column(Modifier.weight(1f).widthIn(max = 360.dp).fillMaxWidth().padding(horizontal = 12.dp).padding(top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            if (png) {
                Surface(Modifier.weight(1f, fill = false).heightIn(max = 620.dp).fillMaxWidth().fillMaxHeight(),
                    color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(14.dp)) {
                    ArtifactPngPreview(context, artifact, Modifier.fillMaxSize())
                }
            } else WarmCard {
                ArtifactFileRow(artifact.displayName)
                Text("JSON 行程文件", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(Modifier.widthIn(max = 360.dp).fillMaxWidth().padding(horizontal = 12.dp).padding(top = 16.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            ArtifactMessage(message)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WarmActionButton(if (png) "保存图片" else "保存到文件位置", if (png) onSaveAlbum else onSaveFile,
                    Modifier.weight(1f).heightIn(min = 48.dp), enabled = enabled)
                WarmActionButton("分享", onShare, Modifier.weight(1f).heightIn(min = 48.dp), enabled = enabled, style = WarmActionStyle.tonal)
            }
        }
    }
}

@Composable
internal fun ArtifactSavedSheet(artifact: ArtifactRef, result: ArtifactSystemResult, doneLabel: String, savedName: String?,
    onBack: () -> Unit, onDone: () -> Unit, onShare: (() -> Unit)? = null, receiptMessage: String = "") {
    val colors = MaterialTheme.colorScheme
    WarmSheet(onBack) {
        Box(Modifier.fillMaxWidth().padding(12.dp)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(WarmIcons.check, null, Modifier.size(32.dp), tint = colors.tertiary)
                Text(result.message, Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold, lineBreak = LineBreak.Heading),
                    textAlign = TextAlign.Center)
                ArtifactFileRow(savedName ?: artifact.displayName)
                ArtifactMessage(receiptMessage)
                WarmActionButton(doneLabel, onDone, Modifier.fillMaxWidth().heightIn(min = 48.dp))
            }
            onShare?.let { WarmIconButton(ArtifactIcons.share, "分享", it, Modifier.align(Alignment.TopStart).offset(y = (-8).dp)) }
            ArtifactSheetClose(onBack, Modifier.align(Alignment.TopEnd))
        }
    }
}

@Composable
internal fun ArtifactShareSheet(context: Context, artifact: ArtifactRef, message: String, onBack: () -> Unit, onSystemShare: () -> Unit) {
    var copyEvent by remember(artifact.localId) { mutableIntStateOf(0) }
    var copyError by remember(artifact.localId) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    WarmSheet(onBack) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Column(Modifier.padding(end = 48.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("分享行程", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                    Text(artifact.displayName, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                }
                ArtifactSheetClose(onBack, Modifier.align(Alignment.TopEnd))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) {
                    try {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard.setPrimaryClip(ClipData.newPlainText("行程文件", "${artifact.displayName} · 随行手账"))
                        copyError = false
                        copyEvent++
                    } catch (_: SecurityException) {
                        copyEvent = 0
                        copyError = true
                    }
                }.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(ArtifactIcons.link, null, Modifier.size(24.dp).clipToBounds(), tint = colors.onSurface)
                    Text("复制分享信息", style = MaterialTheme.typography.labelLarge)
                }
                WarmIconButton(ArtifactIcons.share, "打开系统分享", onSystemShare)
            }
            HorizontalDivider(color = colors.outlineVariant)
            WarmActionButton("完成", onBack, Modifier.fillMaxWidth().heightIn(min = 48.dp), style = WarmActionStyle.text)
            if (copyError) ArtifactMessage("无法复制分享信息，请重试")
            ArtifactMessage(message)
            WarmSuccessFeedback("已复制分享信息", copyEvent)
        }
    }
}

@Composable
private fun ArtifactSheetClose(onClick: () -> Unit, modifier: Modifier) {
    IconButton(onClick, modifier.offset(y = (-8).dp).size(48.dp)) {
        Icon(WarmIcons.close, "关闭", Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ArtifactFileRow(name: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 26.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(ArtifactIcons.file, null, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Heading))
    }
}

@Composable
private fun ArtifactMessage(message: String) {
    if (message.isNotBlank()) Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private object ArtifactIcons {
    val file = outline("file", "M14 2H5V22H19V7L14 2ZM14 2V8H19M8 13H16M8 17H16")
    val link = outline("link", "M9 15L15 9M8 16L6 18C4.343 19.657 1.657 19.657 0 18C-1.657 16.343 -1.657 13.657 0 12L4 8C5.657 6.343 8.343 6.343 10 8M16 8L18 6C19.657 4.343 22.343 4.343 24 6C25.657 7.657 25.657 10.343 24 12L20 16C18.343 17.657 15.657 17.657 14 16")
    val share = outline("share", "M8.6 10.5L15.4 6.5M8.6 13.5L15.4 17.5M9 12A3 3 0 1 1 3 12A3 3 0 1 1 9 12ZM21 5A3 3 0 1 1 15 5A3 3 0 1 1 21 5ZM21 19A3 3 0 1 1 15 19A3 3 0 1 1 21 19Z")

    private fun outline(name: String, path: String): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(PathParser().parsePathString(path).toNodes(), stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.7f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        .build()
}

@Composable private fun ArtifactToggle(label: String, checked: Boolean, enabled: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f).padding(vertical = 8.dp))
        Switch(checked, change, enabled = enabled)
    }
}

/** Lazy PNG regions avoid uploading a many-thousand-pixel bitmap as a single GPU texture. */
@Composable internal fun ArtifactPngPreview(context: Context, artifact: ArtifactRef, modifier: Modifier) {
    var dimensions by remember(artifact.localId) { mutableStateOf<Pair<Int, Int>?>(null) }
    var error by remember(artifact.localId) { mutableStateOf(false) }
    LaunchedEffect(artifact.localId) {
        try {
            dimensions = withContext(Dispatchers.IO) {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(Uri.parse(artifact.contentUri)).use { BitmapFactory.decodeStream(it, null, options) }
                if (options.outWidth <= 0 || options.outHeight <= 0) throw IOException("图片无法打开")
                options.outWidth to options.outHeight
            }
        } catch (_: IOException) { error = true }
          catch (_: SecurityException) { error = true }
    }
    val size = dimensions
    if (error) Text("预览暂时无法打开，请重新生成", modifier)
    else if (size == null) Box(modifier) { CircularProgressIndicator() }
    else LazyColumn(modifier) {
        items((0 until size.second step 1600).toList(), key = { it }) { top ->
            val height = minOf(1600, size.second - top)
            var tile by remember(artifact.localId, top) { mutableStateOf<Bitmap?>(null) }
            var failed by remember(artifact.localId, top) { mutableStateOf(false) }
            LaunchedEffect(artifact.localId, top) {
                try {
                    tile = withContext(Dispatchers.IO) {
                        val input = context.contentResolver.openInputStream(Uri.parse(artifact.contentUri)) ?: throw IOException("图片无法打开")
                        input.use {
                            val decoder = BitmapRegionDecoder.newInstance(it, false) ?: throw IOException("图片无法解码")
                            try { decoder.decodeRegion(Rect(0, top, size.first, top + height), BitmapFactory.Options().apply {
                                inSampleSize = 1; inPreferredConfig = Bitmap.Config.RGB_565
                            }) ?: throw IOException("图片区域无法解码") } finally { decoder.recycle() }
                        }
                    }
                } catch (_: IOException) { failed = true }
                  catch (_: SecurityException) { failed = true }
            }
            val image = tile
            if (image != null) Image(image.asImageBitmap(), "行程长图第${top / 1600 + 1}部分", Modifier.fillMaxWidth().aspectRatio(size.first.toFloat() / height))
            else Box(Modifier.fillMaxWidth().aspectRatio(size.first.toFloat() / height)) { Text(if (failed) "此处预览无法读取" else "正在读取预览…") }
        }
    }
}
