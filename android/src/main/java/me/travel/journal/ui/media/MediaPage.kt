package me.travel.journal.ui.media

import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.travel.journal.application.*
import me.travel.journal.data.MutationResult
import me.travel.journal.data.AssetStore
import me.travel.journal.platform.*
import me.travel.journal.ui.components.*
import me.travel.journal.ui.theme.LocalDisplayPreferences

data class MediaPreviewLabels(val title: String, val subtitle: String = "", val assessmentLabel: String? = null)

/** Host saves sessionId/source route. This screen never launches a picker or applies an image on restoration. */
@Composable
fun MediaPage(
    ctx: ComponentActivity,
    actions: MediaActions,
    sessionId: String,
    labels: (MediaRequest) -> MediaPreviewLabels,
    onCancelled: (MediaRequest?) -> Unit,
    onFinished: (MediaApplyResult) -> Unit,
) = key(sessionId) {
    MediaSessionPage(ctx, actions, sessionId, labels, onCancelled, onFinished)
}

@Composable
private fun MediaSessionPage(
    ctx: ComponentActivity,
    actions: MediaActions,
    id: String,
    labels: (MediaRequest) -> MediaPreviewLabels,
    onCancelled: (MediaRequest?) -> Unit,
    onFinished: (MediaApplyResult) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var flow by remember { mutableStateOf<StateFlow<MediaSession?>?>(null) }
    val session = flow?.collectAsStateWithLifecycle()?.value
    var busy by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf("") }
    var cancellationDurable by remember { mutableStateOf(false) }
    var source by remember { mutableStateOf<Bitmap?>(null) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var shownPreviewTransform by remember { mutableStateOf<CropTransform?>(null) }
    val processing = setOf(MediaPhase.Importing, MediaPhase.PreparingPreview, MediaPhase.Applying)
    val locked = busy || session?.phase in processing
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val preferences = LocalDisplayPreferences.current

    fun show(result: MutationResult) { message = result.message }
    fun finish(result: MediaApplyResult) {
        val live = actions.current(id)
        val valid = when (result) {
            is MediaApplyResult.Applied -> live?.phase == MediaPhase.Applied && live.request == result.request && live.resultAssetId == result.assetId
            is MediaApplyResult.Prepared -> live?.phase == MediaPhase.Prepared && live.request == result.request && live.resultAssetId == result.assetId
            is MediaApplyResult.Rejected -> false
        }
        if (valid) onFinished(result) else message = "图片流程已结束，旧结果未带回原流程。"
    }
    suspend fun cancel() {
        val request = withContext(Dispatchers.IO) { actions.current(id)?.request }
        val invalidation = withContext(NonCancellable + Dispatchers.IO) { actions.invalidateSession(id) }
        cancellationDurable = invalidation.durable
        if (invalidation.durable && invalidation.result.accepted) onCancelled(request) else show(invalidation.result)
    }
    fun leave() {
        if (busy || flow?.value?.phase in processing) return
        busy = true
        scope.launch {
            try {
                when (val current = flow?.value) {
                    null -> if (cancellationDurable) onCancelled(null) else cancel()
                    else -> when (current.phase) {
                        MediaPhase.Preview -> show(withContext(Dispatchers.IO) { actions.adjustAgain(id) })
                        MediaPhase.Applied -> current.resultAssetId?.let { finish(MediaApplyResult.Applied(current.request, it, current.message)) }
                        else -> cancel()
                    }
                }
            } finally { busy = false }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        busy = true
        scope.launch {
            try {
                if (uri == null) cancel()
                else show(withContext(NonCancellable + Dispatchers.IO) { actions.acceptPickedPhoto(id, ctx.contentResolver, uri) })
            } catch (_: IOException) { message = "图片流程暂时无法读取，请返回后重新选择。" }
            finally { busy = false }
        }
    }
    LaunchedEffect(id) {
        try { flow = withContext(Dispatchers.IO) { actions.state(id) } }
        catch (_: IOException) { message = "图片草稿无法读取，请返回后重新选择。" }
        finally { busy = false }
    }
    LaunchedEffect(session?.sourceAssetId) {
        if (session?.sourceAssetId != null) {
            try { source = withContext(Dispatchers.IO) { actions.sourceBitmap(id) } }
            catch (_: IOException) { message = "源照片暂时无法读取，请返回后重新选择。" }
        }
    }
    LaunchedEffect(session?.phase, session?.previewTransform) {
        shownPreviewTransform = null
        preview = null
        if (session?.phase == MediaPhase.Preview) {
            val expected = session?.previewTransform
            try {
                preview = withContext(Dispatchers.IO) { actions.previewBitmap(id) }
                shownPreviewTransform = expected
            }
            catch (_: IOException) { message = "预览暂时无法读取，请返回调整后重新预览。" }
        }
    }
    // Displayed bitmaps remain owned by Compose/Android until no render node references them.
    DisposableEffect(lifecycle, id, flow) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && flow != null) actions.saveDraft(id)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    BackHandler { leave() }

    fun persist() { scope.launch { show(withContext(Dispatchers.IO) { actions.saveDraft(id) }) } }
    fun change(transform: CropTransform, save: Boolean = false) {
        show(actions.updateCrop(id, transform))
        if (save) persist()
    }
    val avatar = session?.request?.ratio == CropRatio.Avatar
    val attachment = session?.request?.target is MediaTarget.Attachment
    val title = when (session?.phase) {
        MediaPhase.Preview -> if (avatar) "头像预览" else if (attachment) "照片预览" else "封面预览"
        MediaPhase.Applied -> "图片已应用"
        MediaPhase.Prepared -> "图片已准备好"
        MediaPhase.AwaitingPhoto -> if (avatar) "选择头像" else if (attachment) "选择照片" else "选择封面"
        else -> if (avatar) "裁剪头像" else if (attachment) "裁剪照片" else "裁剪封面"
    }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding()) {
        if (session?.phase in setOf(MediaPhase.Editing, MediaPhase.Review)) {
            Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 8.dp)) {
                WarmIconButton(WarmIcons.back, "返回", ::leave, Modifier.align(Alignment.CenterStart))
                Text(title, Modifier.align(Alignment.Center).padding(horizontal = 80.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                WarmActionButton("重置", {
                    change(CropTransform(), save = true)
                }, Modifier.align(Alignment.CenterEnd), enabled = !locked, style = WarmActionStyle.text)
            }
        } else if (session?.phase == MediaPhase.AwaitingPhoto) WarmCenteredTopBar(title, onBack = ::leave)
        else WarmTopBar(title, onBack = ::leave)
        val fontScale = LocalDensity.current.fontScale * preferences.fontScale
        val viewportHeight = LocalConfiguration.current.screenHeightDp.dp
        val cropHeight = (viewportHeight - (260 + (fontScale - 1f).coerceAtLeast(0f) * 144).dp).coerceIn(220.dp, 420.dp)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp).padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(preferences.verticalGapDp.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val current = session
            when {
                current == null -> {
                    if (busy) CircularProgressIndicator(Modifier.padding(24.dp))
                    else {
                        Text(if (message.isEmpty()) "图片流程已结束，请返回原页面。" else message)
                        WarmActionButton(if (cancellationDurable) "返回原页面" else "重试关闭", ::leave, Modifier.fillMaxWidth())
                    }
                }
                current.phase == MediaPhase.AwaitingPhoto -> {
                    WarmActionButton("从系统选择照片", {
                        if (!busy) {
                            busy = true
                            scope.launch {
                                try {
                                    val result = withContext(Dispatchers.IO) { actions.markPickerLaunched(id) }
                                    if (result.accepted) picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) else show(result)
                                } catch (_: ActivityNotFoundException) { message = "当前设备无法打开照片选择器，请返回后重试。" }
                                finally { busy = false }
                            }
                        }
                    }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !locked)
                }
                current.phase in setOf(MediaPhase.Applied, MediaPhase.Prepared) -> {
                    Text(if (current.phase == MediaPhase.Applied) "图片已应用，可以返回原页面。" else "图片已准备好，确认后带回原流程。")
                    WarmActionButton(if (current.phase == MediaPhase.Applied) "返回原页面" else "使用图片", {
                        current.resultAssetId?.let { asset ->
                            finish(if (current.phase == MediaPhase.Applied) MediaApplyResult.Applied(current.request, asset, current.message)
                                else MediaApplyResult.Prepared(current.request, asset, current.message))
                        }
                    }, Modifier.fillMaxWidth(), enabled = !locked)
                }
                current.phase == MediaPhase.Preview -> {
                    Spacer(Modifier.height(if (avatar || fontScale > 1.3f || viewportHeight < 620.dp) 20.dp else 84.dp))
                    if (shownPreviewTransform == current.previewTransform) preview?.let { CropPreview(it, current.request, labels(current.request)) }
                    Text(if (avatar) "1:1" else "18:7",
                        if (avatar) Modifier else Modifier.align(Alignment.Start).padding(start = 4.dp, top = 13.dp),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                current.sourceAssetId != null -> {
                    source?.let { photo ->
                        PhotoCropCanvas(photo, current, cropHeight, !locked, onGesture = { dx, dy, zoom, rotation, ax, ay ->
                            actions.current(id)?.let { live -> change(live.geometry.gesture(dx, dy, zoom, rotation, ax, ay)) }
                        }, onGestureEnd = ::persist)
                    }
                    Text(if (avatar) "1:1" else "18:7", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (current.phase in setOf(MediaPhase.Editing, MediaPhase.Review)) {
                        AngleRuler(current.transform.fineDegrees.toFloat(), !locked, { fine ->
                            actions.current(id)?.let { live -> change(live.geometry.rotate(fineDegrees = fine.toDouble())) }
                        }, ::persist)
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(preferences.horizontalGapDp.dp)) {
                            WarmActionButton("旋转90°", {
                                actions.current(id)?.let { live -> change(live.geometry.rotate(quarterDelta = -1), save = true) }
                            }, Modifier.weight(.44f).heightIn(min = 48.dp), enabled = !locked, style = WarmActionStyle.tonal)
                            CropZoom(current.transform.zoom.toFloat(), Modifier.weight(.56f), !locked, { zoom ->
                                actions.current(id)?.let { live -> change(live.geometry.zoom(zoom / live.transform.zoom)) }
                            }, ::persist)
                        }
                    }
                }
            }
            if (session?.phase in processing) CircularProgressIndicator(Modifier.padding(16.dp))
            val feedback = message.ifEmpty { session?.message.orEmpty() }
            if (feedback.isNotEmpty() && current != null) Text(feedback, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(8.dp))
        }
        if (session?.phase in setOf(MediaPhase.Editing, MediaPhase.Review, MediaPhase.Preview)) {
            val navigationBottom = ViewCompat.getRootWindowInsets(LocalView.current)
                ?.getInsets(WindowInsetsCompat.Type.navigationBars())?.bottom ?: 0
            val bottomGap = if (viewportHeight >= 620.dp) {
                with(LocalDensity.current) { (28.dp - navigationBottom.toDp()).coerceAtLeast(4.dp) }
            } else 8.dp
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                .padding(bottom = bottomGap),
                verticalArrangement = Arrangement.spacedBy(preferences.verticalGapDp.dp)) {
                if (session?.phase == MediaPhase.Preview) {
                    WarmActionButton("重新调整", ::leave, Modifier.fillMaxWidth(), enabled = !locked, style = WarmActionStyle.tonal)
                    WarmActionButton(if (avatar) "应用头像" else if (session?.request?.target is MediaTarget.DraftCover || session?.request?.target is MediaTarget.Attachment) "使用图片" else "应用封面", {
                        if (!busy) {
                            busy = true
                            scope.launch {
                                try {
                                    when (val applied = withContext(NonCancellable + Dispatchers.IO) { actions.applyCrop(id) }) {
                                        is MediaApplyResult.Rejected -> show(applied.result)
                                        else -> finish(applied)
                                    }
                                } finally { busy = false }
                            }
                        }
                    }, Modifier.fillMaxWidth(), enabled = !locked && preview != null && shownPreviewTransform == session?.previewTransform)
                } else WarmActionButton(if (avatar) "预览头像" else if (attachment) "预览照片" else "预览封面", {
                    if (!busy) {
                        busy = true
                        scope.launch {
                            try { show(withContext(NonCancellable + Dispatchers.IO) { actions.previewCrop(id) }) }
                            finally { busy = false }
                        }
                    }
                }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !locked && source != null)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AngleRuler(degrees: Float, enabled: Boolean, onChange: (Float) -> Unit, onFinished: () -> Unit) {
    val tint = MaterialTheme.colorScheme.primaryContainer
    val tick = MaterialTheme.colorScheme.onSurfaceVariant
    val formatted = String.format(Locale.ROOT, "%.1f", degrees).removeSuffix(".0")
    val angle = if (formatted == "-0") "0" else formatted.replace('-', '−')
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).background(tint, RoundedCornerShape(12.dp))) {
        Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("$angle°", style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"))
            Canvas(Modifier.fillMaxWidth().height(14.dp)) {
                val line = 1.dp.toPx()
                for (index in 0..28) {
                    val x = line / 2 + (size.width - line) * index / 28
                    val length = if (index % 7 == 0) size.height else 8.dp.toPx()
                    drawLine(tick, Offset(x, 0f), Offset(x, length), line)
                }
            }
        }
        Slider(degrees, onChange, Modifier.matchParentSize().padding(horizontal = 14.dp)
            .semantics {
                contentDescription = "微调角度"
                stateDescription = "$angle°"
            },
            enabled = enabled, valueRange = -45f..45f, onValueChangeFinished = onFinished,
            thumb = { Spacer(Modifier.width(1.dp).fillMaxHeight()) },
            track = { Spacer(Modifier.fillMaxWidth()) })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CropZoom(scale: Float, modifier: Modifier, enabled: Boolean, onChange: (Float) -> Unit, onFinished: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Slider(value = scale, onValueChange = onChange, enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp).padding(start = 5.dp, end = 18.dp).semantics { contentDescription = "缩放" },
        valueRange = 1f..8f, onValueChangeFinished = onFinished,
        thumb = {
            Box(Modifier.width(20.dp).height(48.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(20.dp).background(if (enabled) colors.primary else colors.onSurfaceVariant, CircleShape))
            }
        },
        track = { Box(Modifier.fillMaxWidth().height(4.dp).background(colors.outline, CircleShape)) })
}

@Composable
private fun PhotoCropCanvas(photo: Bitmap, session: MediaSession, height: Dp, enabled: Boolean,
    onGesture: (Double, Double, Double, Double, Double, Double) -> Unit, onGestureEnd: () -> Unit) {
    var frame by remember { mutableStateOf(Rect.Zero) }
    val gesture by rememberUpdatedState(onGesture)
    val finished by rememberUpdatedState(onGestureEnd)
    val padding = with(LocalDensity.current) { 12.dp.toPx() }
    Canvas(Modifier.fillMaxWidth().height(height).semantics { contentDescription = "裁剪取景区域" }
        .clip(RoundedCornerShape(14.dp)).background(Color(0xff1f1a17))
        .onSizeChanged { size ->
            val width = minOf(size.width - padding * 2, (size.height - padding * 2) * session.request.ratio.value.toFloat())
            val height = width / session.request.ratio.value.toFloat()
            val center = size.height * if (session.request.ratio == CropRatio.Avatar) .5f else .49f
            frame = Rect((size.width - width) / 2, center - height / 2, (size.width + width) / 2, center + height / 2)
        }.pointerInput(session.request.id, enabled) {
            if (enabled) awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                do {
                    val event = awaitPointerEvent()
                    if (event.changes.any { it.pressed && it.previousPressed } && frame.width > 0 && frame.height > 0) {
                        val pan = event.calculatePan()
                        val zoom = event.calculateZoom()
                        val rotation = event.calculateRotation()
                        val anchor = event.calculateCentroid(useCurrent = false)
                        if (pan != Offset.Zero || zoom != 1f || rotation != 0f) {
                            gesture((pan.x / frame.width).toDouble(), (pan.y / frame.height).toDouble(), zoom.toDouble(),
                                rotation.toDouble(), ((anchor.x - frame.left) / frame.width).toDouble(), ((anchor.y - frame.top) / frame.height).toDouble())
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    }
                } while (event.changes.any { it.pressed })
                finished()
            }
        }) {
        if (frame.width > 0) {
            val canvas = drawContext.canvas.nativeCanvas
            val checkpoint = canvas.save()
            canvas.translate(frame.left, frame.top)
            canvas.drawBitmap(photo, Matrix().apply { setValues(session.geometry.matrix(frame.width.toDouble(), frame.height.toDouble())) }, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restoreToCount(checkpoint)
            val mask = Color.Black.copy(alpha = .45f)
            drawRect(mask, size = Size(size.width, frame.top))
            drawRect(mask, Offset(0f, frame.bottom), Size(size.width, size.height - frame.bottom))
            drawRect(mask, Offset(0f, frame.top), Size(frame.left, frame.height))
            drawRect(mask, Offset(frame.right, frame.top), Size(size.width - frame.right, frame.height))
            drawRect(Color.White, frame.topLeft, frame.size, style = Stroke(1.dp.toPx()))
            for (index in 1..2) {
                val x = frame.left + frame.width * index / 3
                val y = frame.top + frame.height * index / 3
                drawLine(Color.White.copy(alpha = .65f), Offset(x, frame.top), Offset(x, frame.bottom), .5.dp.toPx())
                drawLine(Color.White.copy(alpha = .65f), Offset(frame.left, y), Offset(frame.right, y), .5.dp.toPx())
            }
        }
    }
}

@Composable
private fun CropPreview(bitmap: Bitmap, request: MediaRequest, labels: MediaPreviewLabels) {
    if (request.ratio == CropRatio.Avatar) {
        Image(bitmap.asImageBitmap(), "头像预览", Modifier.fillMaxWidth(.75f).aspectRatio(1f).clip(CircleShape), contentScale = ContentScale.Fit)
        if (labels.title.isNotEmpty()) Text(labels.title, style = MaterialTheme.typography.bodyLarge)
    } else {
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val photoHeight = with(density) { maxWidth.toPx() } / CropRatio.Cover.value
            val textWidth = (constraints.maxWidth - with(density) { 34.dp.roundToPx() }).coerceAtLeast(1)
            val fields = listOf(labels.title.takeIf { it.isNotEmpty() }, labels.subtitle.takeIf { it.isNotEmpty() }, labels.assessmentLabel).filterNotNull()
            var required = with(density) { (22.dp + if (labels.title.isNotEmpty() && labels.subtitle.isNotEmpty()) 3.dp else 0.dp).toPx() }
            if (labels.title.isNotEmpty()) required += measurer.measure(AnnotatedString(labels.title),
                MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold), constraints = Constraints(maxWidth = textWidth)).size.height
            if (labels.subtitle.isNotEmpty()) required += measurer.measure(AnnotatedString(labels.subtitle),
                MaterialTheme.typography.bodySmall, constraints = Constraints(maxWidth = textWidth)).size.height
            labels.assessmentLabel?.let { label ->
                val height = measurer.measure(AnnotatedString(label), MaterialTheme.typography.bodySmall,
                    constraints = Constraints(maxWidth = (textWidth - with(density) { 40.dp.roundToPx() }).coerceAtLeast(1))).size.height
                required += with(density) { 20.dp.toPx() + maxOf(30.dp.toPx(), height + 8.dp.toPx()) }
            }
            val overlayFits = required <= photoHeight
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth().aspectRatio(CropRatio.Cover.value.toFloat()).clip(RoundedCornerShape(14.dp))) {
                    Image(bitmap.asImageBitmap(), if (request.target is MediaTarget.Attachment) "照片预览" else "封面预览",
                        Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    if (overlayFits && fields.isNotEmpty()) {
                        val shade = Color(0xff386175)
                        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(
                            0f to shade, .4f to shade.copy(alpha = .98f), .7f to shade.copy(alpha = 0f))))
                        CoverText(labels, Color.White, Modifier.align(Alignment.TopStart).padding(start = 18.dp, top = 22.dp, end = 16.dp))
                        labels.assessmentLabel?.let {
                            AssessmentPill(it, Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 12.dp, end = 16.dp))
                        }
                    }
                }
                if (!overlayFits) {
                    CoverText(labels, MaterialTheme.colorScheme.onBackground, Modifier.fillMaxWidth())
                    labels.assessmentLabel?.let { AssessmentPill(it) }
                }
            }
        }
    }
}

@Composable
private fun CoverText(labels: MediaPreviewLabels, color: Color, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        if (labels.title.isNotEmpty()) Text(labels.title, color = color, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
        if (labels.subtitle.isNotEmpty()) Text(labels.subtitle, color = color, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun AssessmentPill(label: String, modifier: Modifier = Modifier) {
    Surface(modifier, color = Color.White, shape = CircleShape) {
        Row(Modifier.heightIn(min = 30.dp).padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            val color = MaterialTheme.colorScheme.onBackground
            Icon(WarmIcons.clock, null, Modifier.size(18.dp), tint = color)
            Text(label, color = color, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Passive photo for home/assessment/profile consumers; no click or upload hotspot is added. */
@Composable
fun AssetPhoto(assets: AssetStore, assetId: String?, description: String, modifier: Modifier = Modifier) {
    if (assetId == null) return
    key(assetId) {
        var photo by remember { mutableStateOf<Bitmap?>(null) }
        var failed by remember { mutableStateOf(false) }
        LaunchedEffect(assetId) {
            try { photo = withContext(Dispatchers.IO) { PhotoRaster.decode(assets.file(assetId)) } }
            catch (_: IOException) { failed = true }
        }
        val image = photo
        if (image != null) Image(image.asImageBitmap(), description, modifier, contentScale = ContentScale.Crop)
        else Box(modifier, contentAlignment = Alignment.Center) {
            if (failed) Text("图片暂时无法读取", style = MaterialTheme.typography.bodySmall)
        }
    }
}
