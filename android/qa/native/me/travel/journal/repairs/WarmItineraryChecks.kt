package me.travel.journal.repairs

import android.app.Instrumentation
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.InputDevice
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import me.travel.journal.*
import me.travel.journal.application.WorkspaceActions
import me.travel.journal.data.*
import me.travel.journal.services.*
import me.travel.journal.ui.components.*
import me.travel.journal.ui.itinerary.*
import me.travel.journal.ui.theme.WarmTheme
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject

/** New feature tests use private synthetic data and an intercepted provider, never user keys. */
object WarmItineraryChecks {
    private class Fixture(val dir: File, val places: AmapClient, longSecondDay: Boolean = false, reference: JSONObject? = null) {
        val trip = reference ?: trip("B01合成行程", "北京")
        val tripId = trip.getString("id")
        val first = trip.getJSONArray("days").getJSONObject(if (reference != null) 2 else 0)
        val second = if (reference != null) trip.getJSONArray("days").getJSONObject(1) else day("第二天")
        val firstId = first.getString("id")
        val secondId = second.getString("id")
        val firstEvent = if (reference != null) "d3-e1" else uid()
        val handle = SavedStateHandle()
        val owners = ViewModelStore()
        val presentation: PresentationStore
        val store: WorkspaceStore
        val actions: WorkspaceActions
        val model: ItineraryViewModel
        init {
            dir.mkdirs()
            if (reference == null) {
                trip.getJSONArray("days").put(second)
                listOf("北海公园", "玉渊潭公园", "颐和园").forEachIndexed { index, name ->
                    val eventId = if (index == 0) firstEvent else uid()
                    val placeId = "place-$index"
                    trip.getJSONObject("locations").put(placeId, obj("name" to name, "resolved" to false))
                    first.getJSONArray("events").put(obj("id" to eventId, "title" to name, "locationId" to placeId, "icon" to "place",
                        "fixedStart" to (540 + index * 90), "visit" to obj("min" to 30, "max" to 30)))
                }
                second.getJSONArray("events").put(obj("id" to uid(), "title" to "第二天原活动"))
                if (longSecondDay) repeat(8) { index -> second.getJSONArray("events").put(obj("id" to uid(),
                    "title" to if (index == 7) "滚动回归末项" else "滚动回归活动${index + 1}")) }
            }
            val seed = export(obj("trips" to JSONArray().put(trip), "activeTripId" to tripId))
            val file = File(dir, "workspace.json"); writeAtomic(file, seed)
            store = WorkspaceStore(file, File(dir, "restore.json")) { seed }
            presentation = PresentationStore(dir, AssetStore(dir))
            actions = WorkspaceActions(store, presentation)
            model = ItineraryViewModel(handle, actions, presentation, places)
            owners.put("model", model)
        }
    }

    private fun referenceTrip(context: Context): JSONObject {
        val seed = context.assets.open("beijing.json").bufferedReader().use { parse(it.readText()) }
        val trip = seed.getJSONArray("trips").getJSONObject(0)
        val days = trip.getJSONArray("days")
        val third = days.getJSONObject(2)
        val show = objects(third.getJSONArray("events"))
        show[0].put("fixedStart", 510)
        show[1].put("fixedStart", 555).put("visit", obj("min" to 90, "max" to 90))
        show[2].put("fixedStart", 660).put("visit", obj("min" to 60, "max" to 60))
        third.put("events", JSONArray(show.take(3)))
        val other = days.getJSONObject(3).getJSONArray("events")
        show.drop(3).forEach { other.put(it) }
        third.put("plan", obj("legs" to JSONArray().put(obj("from" to "d3-e0", "to" to "d3-e1", "mode" to "driving",
            "estimate" to obj("status" to "real", "seconds" to 2100))).put(obj("from" to "d3-e1", "to" to "d3-e2", "mode" to "walking",
            "estimate" to obj("status" to "real", "seconds" to 720)))))
        return trip
    }

    private fun referencePlaces(): AmapClient {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val collection = if (chain.request().url.encodedPath.endsWith("/detail")) "pois" else "tips"
            val body = """{"status":"1","$collection":[{"id":"b01-reference","name":"亮马河国际风情水岸","address":"朝阳公园路6号蓝色港湾","location":"116.4788,39.949254"}]}"""
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("Synthetic reference response")
                .body(body.toResponseBody("application/json".toMediaType())).build()
        }.build()
        return AmapClient({ "fixture-only" }, client)
    }
    private fun <T> main(instrumentation: Instrumentation, action: () -> T): T {
        val result = AtomicReference<T>()
        instrumentation.runOnMainSync { result.set(action()) }
        return result.get()
    }
    private fun await(deadline: Long = SystemClock.uptimeMillis() + 5_000, condition: () -> Boolean) {
        while (true) {
            kotlin.check(SystemClock.uptimeMillis() < deadline) { "B01 state did not become ready" }
            if (condition()) {
                kotlin.check(SystemClock.uptimeMillis() < deadline) { "B01 state did not become ready" }
                return
            }
            SystemClock.sleep(25)
        }
    }
    /** Integration owns device/font settings. This mounts only synthetic B01 data, never the user's workspace. */
    @JvmStatic fun runUi(instrumentation: Instrumentation): JSONArray = ui(instrumentation, false)
    @JvmStatic fun runLargeUi(instrumentation: Instrumentation): JSONArray = ui(instrumentation, true)
    @JvmStatic fun runScrollUi(instrumentation: Instrumentation): JSONArray = ui(instrumentation, false, scrollOnly = true)
    @JvmStatic fun runFigmaUi(instrumentation: Instrumentation): JSONArray = ui(instrumentation, false, figma = true)

    private fun ui(instrumentation: Instrumentation, large: Boolean, scrollOnly: Boolean = false, figma: Boolean = false): JSONArray {
        val context = instrumentation.targetContext
        val automation = instrumentation.uiAutomation
        val originalFlags = automation.serviceInfo.flags
        automation.serviceInfo = automation.serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
        }
        val results = JSONArray()
        val mode = when { figma -> "figma"; scrollOnly -> "scroll-return"; large -> "large"; else -> "default" }
        val evidence = File(context.filesDir, "qa-itinerary/ui").apply { mkdirs() }
        val f = main(instrumentation) {
            Fixture(File(context.filesDir, "qa-itinerary/ui-$mode-${uid()}"),
                if (figma) referencePlaces() else AmapClient({ null }), scrollOnly, if (figma) referenceTrip(context) else null)
        }
        val model = f.model
        val activity = instrumentation.startActivitySync(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as ComponentActivity
        val returned = AtomicReference<DetailOrigin?>()
        val density = AtomicReference(1f)
        val systemScale = AtomicReference(1f)
        val seenPages = linkedSetOf<String>()
        val renderedPage = AtomicReference<ItineraryPage?>()
        val renderedDay = AtomicReference<String?>()
        var shot = "$mode-h01"
        var completed = false
        var lastTarget = ""
        var lookupFailure: JSONObject? = null
        var lastScroll: JSONObject? = null
        var lastTap: JSONObject? = null
        var writeTarget: JSONObject? = null
        fun bounds(node: AccessibilityNodeInfo) = Rect().also(node::getBoundsInScreen)
        fun nodes(): List<AccessibilityNodeInfo> {
            val list = mutableListOf<AccessibilityNodeInfo>()
            fun visit(node: AccessibilityNodeInfo) {
                if (!node.refresh()) return
                list.add(node)
                for (index in 0 until node.childCount) node.getChild(index)?.let(::visit)
            }
            automation.windows.mapNotNull { it.root }.filter { it.packageName?.toString() == context.packageName }
                .forEach { if (it.refresh()) visit(it) }
            return list
        }
        fun matches(node: AccessibilityNodeInfo, text: String) =
            node.text?.toString() == text || node.contentDescription?.toString() == text || node.hintText?.toString() == text
        fun find(text: String) = nodes().firstOrNull { matches(it, text) && it.refresh() && it.isVisibleToUser && matches(it, text) }
        fun tap(node: AccessibilityNodeInfo, expectedBox: Rect? = null): Rect {
            kotlin.check(node.refresh()) { "B01 target expired" }
            val box = bounds(node)
            kotlin.check(expectedBox == null || expectedBox == box) { "B01 target moved before tap" }
            if (expectedBox == null) lastTap = obj("target" to lastTarget, "bounds" to box.toShortString(), "raw" to true)
            val start = SystemClock.uptimeMillis()
            var accepted = true
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, box.exactCenterX(), box.exactCenterY(), 0)
                accepted = automation.injectInputEvent(event, true) && accepted; event.recycle()
            }
            lastTap?.put("injected", accepted)
            instrumentation.waitForIdleSync()
            val refreshed = node.refresh()
            lastTap?.put("afterRefresh", refreshed)?.put("focusedAfter", refreshed && node.isFocused)
                ?.put("boundsAfter", if (refreshed) bounds(node).toShortString() else JSONObject.NULL)
            kotlin.check(accepted) { "B01 native input injection rejected" }
            return box
        }
        fun scrollForward() {
            val scroll = nodes().firstOrNull { it.isScrollable && it.refresh() && it.isVisibleToUser &&
                it.actionList.any { action -> action.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN.id } }
            if (scroll == null) {
                SystemClock.sleep(50)
                return
            }
            lastScroll = obj("bounds" to bounds(scroll).toShortString(), "forwardAccepted" to scroll.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD))
            instrumentation.waitForIdleSync()
        }
        fun controlAncestor(initial: AccessibilityNodeInfo, editable: Boolean = false): AccessibilityNodeInfo? {
            var node: AccessibilityNodeInfo? = initial
            while (node != null) {
                if (!node.refresh()) return null
                if (if (editable) node.isEditable else node.isClickable) return node
                node = node.parent
            }
            return null
        }
        fun visibleFrame() = main(instrumentation) { Rect().also(activity.window.decorView::getWindowVisibleDisplayFrame) }
        fun viewport(node: AccessibilityNodeInfo): Pair<Rect, Boolean>? {
            val frame = visibleFrame()
            var parent = node.parent
            while (parent != null) {
                if (!parent.refresh()) return null
                if (parent.isScrollable && parent.actionList.any { it.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN.id ||
                    it.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP.id }) {
                    val box = bounds(parent)
                    return box.takeIf { it.intersect(frame) }?.let { it to true }
                }
                parent = parent.parent
            }
            return frame to false
        }
        fun currentTarget(text: String, clickable: Boolean, editable: Boolean): AccessibilityNodeInfo? {
            val initial = find(text) ?: return null
            val target = if (clickable || editable) controlAncestor(initial, editable) ?: return null else initial
            if (clickable && !editable && model.page == ItineraryPage.E04) {
                val (view, scroll) = viewport(target) ?: return null
                val box = bounds(target)
                if (!view.contains(box) || scroll && (box.top <= view.top || box.bottom >= view.bottom)) return null
            }
            if (editable) {
                val view = viewport(target)?.first ?: return null
                val visible = bounds(target)
                if (!visible.intersect(view) || visible.width() < 48 * density.get() - 1 ||
                    visible.height() < 48 * density.get() - 1) return null
            }
            return target
        }
        fun settleScroll(deadline: Long) {
            val remaining = deadline - SystemClock.uptimeMillis()
            kotlin.check(remaining > 0) { "B01 reveal exceeded action deadline" }
            automation.waitForIdle(50, remaining)
        }
        fun revealEdge(box: Rect, view: Rect, top: Boolean, deadline: Long) {
            val distance = minOf(maxOf(box.height(), (48 * density.get()).toInt()), view.height() / 4).toFloat()
            val direction = if (top) 1 else -1
            val startY = view.exactCenterY() - direction * distance / 2
            val endY = view.exactCenterY() + direction * distance / 2
            val start = SystemClock.uptimeMillis()
            var currentY = startY
            var accepted = true
            fun inject(action: Int) {
                val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, view.exactCenterX(), currentY, 0)
                    .apply { source = InputDevice.SOURCE_TOUCHSCREEN }
                try {
                    accepted = automation.injectInputEvent(event, true) && accepted
                    lastScroll?.put("injected", accepted)
                    kotlin.check(accepted) { "B01 native edge drag rejected" }
                } finally { event.recycle() }
            }
            lastScroll = obj("bounds" to view.toShortString(), "targetBounds" to box.toShortString(),
                "direction" to if (top) "toward-top" else "toward-bottom", "distancePx" to distance)
            kotlin.check(SystemClock.uptimeMillis() + 200 < deadline) { "B01 edge drag has insufficient action budget" }
            try {
                inject(MotionEvent.ACTION_DOWN)
                repeat(8) { step ->
                    kotlin.check(SystemClock.uptimeMillis() + 25 < deadline) { "B01 edge drag exceeded action deadline" }
                    SystemClock.sleep(25)
                    currentY = if (step < 4) startY + (endY - startY) * (step + 1) / 4 else endY
                    inject(MotionEvent.ACTION_MOVE)
                }
            } finally { inject(MotionEvent.ACTION_UP) }
            lastScroll?.put("injected", accepted)
            kotlin.check(accepted) { "B01 native edge drag rejected" }
            settleScroll(deadline)
        }
        fun reveal(text: String, clickable: Boolean = false, editable: Boolean = false,
                   deadline: Long = SystemClock.uptimeMillis() + 5_000): AccessibilityNodeInfo {
            lastTarget = text
            repeat(14) {
                kotlin.check(SystemClock.uptimeMillis() < deadline) { "B01 reveal exceeded action deadline" }
                currentTarget(text, clickable, editable)?.let { return it }
                if (clickable && !editable && model.page == ItineraryPage.E04) {
                    val clipped = find(text)?.let { controlAncestor(it) }
                    val region = clipped?.let(::viewport)
                    if (clipped != null && region?.second == true) {
                        clipped.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.id)
                        settleScroll(deadline)
                        currentTarget(text, clickable, editable)?.let { return it }
                        val target = find(text)?.let { controlAncestor(it) }
                        val currentRegion = target?.let(::viewport)
                        if (target != null && currentRegion?.second == true) {
                            val box = bounds(target)
                            val view = currentRegion.first
                            if (box.top <= view.top || box.bottom >= view.bottom) {
                                revealEdge(box, view, box.top <= view.top, deadline)
                                return@repeat
                            }
                        }
                    }
                }
                nodes().firstOrNull { node -> node.text?.toString() == text || node.hintText?.toString() == text }
                    ?.takeIf { it.refresh() }?.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.id)
                instrumentation.waitForIdleSync()
                currentTarget(text, clickable, editable)?.let { return it }
                scrollForward()
            }
            val current = nodes()
            lookupFailure = obj("target" to text, "page" to model.page.name, "renderedPage" to renderedPage.get()?.name,
                "customDraftPresent" to (model.custom != null), "lastScroll" to lastScroll, "nodeCount" to current.size,
                "nodes" to JSONArray(current.filter { node -> node.isEditable || node.isScrollable ||
                    node.text?.toString()?.contains(text) == true || node.contentDescription?.toString()?.contains(text) == true ||
                    node.hintText?.toString()?.contains(text) == true }.map { node ->
                    obj("class" to node.className?.toString(), "editable" to node.isEditable, "password" to node.isPassword,
                        "focused" to node.isFocused, "visible" to node.isVisibleToUser, "clickable" to node.isClickable,
                        "scrollable" to node.isScrollable, "bounds" to bounds(node).toShortString(), "exactTarget" to matches(node, text),
                        "textContainsTarget" to (!node.isPassword && node.text?.toString()?.contains(text) == true),
                        "hintContainsTarget" to (node.hintText?.toString()?.contains(text) == true),
                        "actions" to JSONArray(node.actionList.map { it.id }))
                }), "window" to main(instrumentation) {
                    val insets = ViewCompat.getRootWindowInsets(activity.window.decorView)
                    obj("imeVisible" to insets?.isVisible(WindowInsetsCompat.Type.ime()),
                        "imeBottomPx" to insets?.getInsets(WindowInsetsCompat.Type.ime())?.bottom,
                        "visibleFrame" to Rect().also(activity.window.decorView::getWindowVisibleDisplayFrame).toShortString())
                })
            File(evidence, "$mode-results.json").writeText(obj("checks" to results, "complete" to false, "lookupFailure" to lookupFailure).toString(2))
            error("B01 control not visible: $text")
        }
        fun control(text: String, deadline: Long = SystemClock.uptimeMillis() + 5_000) = reveal(text, clickable = true, deadline = deadline)
        fun imeShown() = main(instrumentation) {
            ViewCompat.getRootWindowInsets(activity.window.decorView)?.isVisible(WindowInsetsCompat.Type.ime()) == true
        }
        fun readyTap(node: AccessibilityNodeInfo, deadline: Long, completeRow: Boolean = false): Rect {
            val shown = node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.id)
            val frames = AtomicInteger()
            fun nextFrame() { main(instrumentation) { activity.window.decorView.postOnAnimation { frames.incrementAndGet() } } }
            var sampled = 0
            var previous: Pair<Rect, Rect>? = null
            var ready: Rect? = null
            nextFrame()
            await(deadline) {
                val frame = frames.get()
                if (frame == sampled) false else {
                    sampled = frame
                    val fresh = node.refresh()
                    val box = if (fresh) bounds(node) else Rect()
                    val region = if (fresh) viewport(node) else null
                    val view = region?.first
                    val valid = fresh && node.isVisibleToUser && view?.contains(box) == true &&
                        (!completeRow || !region.second || box.top > view.top && box.bottom < view.bottom) &&
                        box.width() >= 48 * density.get() - 1 && box.height() >= 48 * density.get() - 1
                    val geometry = view?.let { box to it }
                    val stable = valid && geometry == previous
                    lastTap = obj("target" to lastTarget, "bounds" to box.toShortString(), "viewport" to view?.toShortString(),
                        "shown" to shown, "stable" to stable, "frame" to frame, "imeVisible" to imeShown(),
                        "scrollViewport" to region?.second, "completeRow" to completeRow)
                    previous = if (valid) geometry else null
                    if (stable) ready = box else nextFrame()
                    stable
                }
            }
            kotlin.check(SystemClock.uptimeMillis() < deadline) { "B01 tap preparation exceeded action deadline" }
            return tap(node, checkNotNull(ready))
        }
        fun page(expected: ItineraryPage, deadline: Long = SystemClock.uptimeMillis() + 5_000) {
            await(deadline) { main(instrumentation) { model.page == expected } && renderedPage.get() == expected }; seenPages.add(expected.name)
        }
        fun click(text: String, expectedPage: ItineraryPage? = null): Rect {
            val deadline = SystemClock.uptimeMillis() + 5_000
            val box = readyTap(control(text, deadline), deadline, completeRow = model.page == ItineraryPage.E04)
            expectedPage?.let { page(it, deadline) }
            return box
        }
        fun input(label: String, text: String) {
            val deadline = SystemClock.uptimeMillis() + 5_000
            val field = reveal(label, editable = true, deadline = deadline)
            readyTap(field, deadline)
            await(deadline) { imeShown() }
            fun draftSnapshot() = main(instrumentation) {
                obj("page" to model.page.name, "custom" to model.custom?.let { obj("id" to it.id, "name" to it.name, "value" to it.value) })
            }
            fun nodeSnapshot(node: AccessibilityNodeInfo?) = node?.let {
                obj("windowId" to it.windowId, "bounds" to bounds(it).toShortString(), "enabled" to it.isEnabled,
                    "editable" to it.isEditable, "visible" to it.isVisibleToUser, "focused" to it.isFocused,
                    "actions" to JSONArray(it.actionList.map { action -> action.id }), "sameAsTapped" to (it == field))
            }
            writeTarget = obj("target" to label, "tapWindowId" to field.windowId, "phase" to "after-ime",
                "state" to draftSnapshot(), "visibleFrame" to visibleFrame().toShortString())
            reveal(label, editable = true, deadline = deadline)
            var writable: AccessibilityNodeInfo? = null
            await(deadline) {
                val current = currentTarget(label, clickable = false, editable = true)
                val ready = current != null && current.windowId == field.windowId && current.isEnabled && current.isEditable &&
                    current.isVisibleToUser && current.isFocused && current.actionList.any { it.id == AccessibilityNodeInfo.ACTION_SET_TEXT }
                writeTarget?.put("phase", "current-editable")?.put("node", nodeSnapshot(current))?.put("ready", ready)
                if (ready) writable = current
                ready
            }
            val current = checkNotNull(writable)
            val accepted = current.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            })
            writeTarget?.put("accepted", accepted)
            if (!accepted) {
                val fresh = find(label)?.let { controlAncestor(it, editable = true) }
                writeTarget?.put("rejectedState", draftSnapshot())?.put("freshNode", nodeSnapshot(fresh))
                    ?.put("sameAsWriteNode", fresh == current)?.put("tappedNodeRefresh", field.refresh())
                    ?.put("tappedNodeAfter", nodeSnapshot(field))
            }
            kotlin.check(accepted) { "B01 native text action rejected: $label" }
            instrumentation.waitForIdleSync()
        }
        fun hideIme() {
            if (!imeShown()) return
            main(instrumentation) {
                ViewCompat.getWindowInsetsController(activity.window.decorView)?.hide(WindowInsetsCompat.Type.ime())
            }
            await { !imeShown() }
        }
        fun completeInlineCustom() {
            fun done(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
                if (node == null || !node.refresh()) return null
                if (node.isVisibleToUser && (matches(node, "Done") || matches(node, "完成"))) return node
                for (index in 0 until node.childCount) done(node.getChild(index))?.let { return it }
                return null
            }
            var key: AccessibilityNodeInfo? = null
            await {
                key = done(automation.windows.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }?.root)
                key != null
            }
            tap(checkNotNull(key))
            page(ItineraryPage.D_SHOW)
            await { !imeShown() }
        }
        fun snapshot(name: String) {
            shot = "$mode-$name"
            checkNotNull(automation.takeScreenshot()).let { bitmap ->
                File(evidence, "$shot.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }; bitmap.recycle()
            }
        }
        fun check(id: String, passed: Boolean, observed: Any? = null) {
            seenPages.add(main(instrumentation) { model.page.name })
            results.put(obj("id" to "B01-ui-$mode-$id", "passed" to passed, "observed" to observed))
            File(evidence, "$mode-results.json").writeText(obj("checks" to results, "pages" to JSONArray(seenPages.toList()),
                "systemFontScale" to systemScale.get(), "appFontScale" to if (large) 1.3 else 1.0).toString(2))
            kotlin.check(passed) { "B01 UI failed: $id" }
        }
        fun referenceFrame(expected: ItineraryPage, renderedLabel: String) {
            val deadline = SystemClock.uptimeMillis() + 5_000
            page(expected, deadline)
            var last: Rect? = null
            var unchanged = 0
            val frames = AtomicInteger()
            var observedFrame = 0
            main(instrumentation) { activity.window.decorView.postOnAnimation { frames.incrementAndGet() } }
            await(deadline) {
                val currentFrame = frames.get()
                if (observedFrame == currentFrame) false else {
                    observedFrame = currentFrame
                    val current = find(renderedLabel)?.takeIf { it.isVisibleToUser }?.let(::bounds)
                    unchanged = if (current != null && current == last) unchanged + 1 else 0
                    last = current
                    if (unchanged >= 3) true else {
                        main(instrumentation) { activity.window.decorView.postOnAnimation { frames.incrementAndGet() } }
                        false
                    }
                }
            }
            snapshot(expected.name.lowercase(java.util.Locale.ROOT))
            check("captured-${expected.name}", renderedPage.get() == expected && systemScale.get() == 1f,
                obj("file" to "$shot.png", "visibleFrame" to visibleFrame().toShortString(), "density" to density.get(), "label" to renderedLabel))
        }
        fun timeDialog(label: String, hour: String, minute: String, nextDay: Boolean? = null) {
            fun current() = main(instrumentation) { if (label == "结束时间") model.time?.end else model.time?.start }
            val previousNextDay = (current() ?: 0.0) >= 1440
            val expected = hour.toInt() * 60 + minute.toInt() + if (nextDay ?: previousNextDay) 1440 else 0
            click(label)
            await { find("选择$label") != null }
            val sheetWindow = checkNotNull(find("选择$label")).windowId
            fun pick(unit: String, value: String) {
                val field = checkNotNull(nodes().firstOrNull {
                    it.windowId == sheetWindow && it.isVisibleToUser && it.contentDescription?.startsWith("$unit ") == true
                })
                val current = field.contentDescription.toString().substringAfter(' ').toInt()
                if (current == value.toInt()) return
                val previousWindows = automation.windows.map { it.id }.toSet()
                tap(field)
                await { nodes().any { it.windowId !in previousWindows && it.isScrollable } }
                val popupWindow = checkNotNull(nodes().firstOrNull { it.windowId !in previousWindows && it.isScrollable }).windowId
                val scroll = if (value.toInt() > current) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                for (attempt in 0..16) {
                    val option = nodes().firstOrNull { it.windowId == popupWindow && it.isVisibleToUser && matches(it, value) }
                    if (option != null) {
                        val control = checkNotNull(controlAncestor(option))
                        kotlin.check(control.performAction(AccessibilityNodeInfo.ACTION_CLICK)) { "$unit $value did not accept selection" }
                        await { find("$unit $value") != null }
                        return
                    }
                    val list = checkNotNull(nodes().firstOrNull { it.windowId == popupWindow && it.isScrollable })
                    kotlin.check(list.performAction(scroll)) { "$unit $value could not be reached" }
                    SystemClock.sleep(200)
                }
                error("$unit $value did not appear")
            }
            pick("小时", hour)
            pick("分钟", minute)
            if (nextDay != null && nextDay != previousNextDay) click("次日")
            val confirm = checkNotNull(nodes().firstOrNull { it.windowId == sheetWindow && it.isVisibleToUser && matches(it, "确认") })
            tap(checkNotNull(controlAncestor(confirm)))
            await { find("选择$label") == null && current() == expected.toDouble() }
        }
        try {
            main(instrumentation) {
                activity.setContent {
                    WarmTheme(if (large) DisplayPreferences(fontScale = 1.3f, cardWidthRatio = .88f) else DisplayPreferences(), reduceMotion = true) {
                        density.set(LocalDensity.current.density); systemScale.set(LocalConfiguration.current.fontScale)
                        var day by remember { mutableStateOf<String?>(f.firstId) }
                        val renderingPage = model.page
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
                            ItineraryHost(model, f.tripId, day, { day = it }, { returned.set(it) }, { _, _, _ -> }, {}, { _, _ -> }, {}, { _, _, _ -> },
                                Modifier.widthIn(max = if (large) 320.dp else 360.dp).fillMaxSize(), bottomBar = {
                                    WarmRootBar(WarmRootDestination.trip, {})
                                })
                        }
                        SideEffect { renderedPage.set(renderingPage); renderedDay.set(day) }
                    }
                }
            }
            if (figma) {
                main(instrumentation) {
                    kotlin.check(f.actions.upsertCustomInfo(f.tripId, f.firstEvent,
                        CustomInfo("b01-reference-ticket", "ticket", "门票", "免费开放")).accepted)
                }
                referenceFrame(ItineraryPage.H01, "行程封面")
                click("亮马河漫步", ItineraryPage.D_SHOW)
                click("门票", ItineraryPage.D_EDIT)
                input("内容", "免费开放"); hideIme()
                referenceFrame(ItineraryPage.D_EDIT, "内容")
                tap(reveal("地点详情")); page(ItineraryPage.D_SHOW)
                main(instrumentation) {
                    kotlin.check(f.actions.upsertCustomInfo(f.tripId, f.firstEvent,
                        CustomInfo("b01-reference-booking", "calendar", "预约", "无需预约")).accepted)
                }
                referenceFrame(ItineraryPage.D_SHOW, "无需预约")
                click("预约", ItineraryPage.A_CUSTOM)
                input("内容", "无需预约")
                referenceFrame(ItineraryPage.A_CUSTOM, "内容")
                hideIme(); click("更换自定义图标", ItineraryPage.A_ICONS)
                referenceFrame(ItineraryPage.A_ICONS, "已选择")
                click("返回", ItineraryPage.A_CUSTOM); click("完成", ItineraryPage.D_SHOW); hideIme()
                click("编辑", ItineraryPage.E04)
                main(instrumentation) { model.updateForm { it.copy(note = "沿河慢慢走，留一点拍照时间") } }
                referenceFrame(ItineraryPage.E04, "备注")
                click("更换地点", ItineraryPage.A_SEARCH); input("地点名称", "亮马河"); hideIme()
                referenceFrame(ItineraryPage.A_SEARCH, "亮马河示例地图预览")
                click("亮马河国际风情水岸", ItineraryPage.E04)
                kotlin.check(main(instrumentation) { model.form?.location?.let { JSONObject(it).optString("poiId") } } == "b01-reference")
                click("日期与起止时间", ItineraryPage.A_TIME)
                referenceFrame(ItineraryPage.A_TIME, "结束时间")
                click("返回", ItineraryPage.E04); click("预约与固定时间", ItineraryPage.A_APPOINTMENT)
                referenceFrame(ItineraryPage.A_APPOINTMENT, "固定到达时间")
                click("返回", ItineraryPage.E04); click("返回", ItineraryPage.D_SHOW); click("返回", ItineraryPage.H01)
                click("亮马河漫步，更多", ItineraryPage.A_MENU)
                referenceFrame(ItineraryPage.A_MENU, "查看详情")
                kotlin.check(listOf("上移", "下移", "立即上移", "立即下移").none { find(it) != null })
                click("在后面添加活动", ItineraryPage.A_ADD)
                referenceFrame(ItineraryPage.A_ADD, "手动添加")
                click("取消", ItineraryPage.H01)
                completed = true
                return results
            }
            await { renderedPage.get() == ItineraryPage.H01 && find("北海公园，更多") != null }
            if (scrollOnly) {
                click("Day 2")
                await { renderedDay.get() == f.secondId }
                val lastMore = "滚动回归末项，更多"
                check("long-day-requires-scroll", find(lastMore) == null)
                val before = click(lastMore, ItineraryPage.A_MENU)
                click("查看详情", ItineraryPage.D_SHOW)
                click("返回", ItineraryPage.H01)
                val after = find(lastMore)?.let { controlAncestor(it) }?.let(::bounds)
                check("more-detail-back-keeps-day", renderedDay.get() == f.secondId)
                check("more-detail-back-keeps-last-item-bounds", after == before,
                    obj("before" to before.toShortString(), "after" to after?.toShortString()))
                completed = true
                return results
            }
            snapshot("h01")
            if (!large) {
                val titles = listOf("北海公园", "玉渊潭公园", "颐和园")
                val visible = titles.map { title -> find("$title，更多")?.let { control("$title，更多") } }
                check("three-cards-fit", visible.all { it != null && bounds(it).height() >= 48 * density.get() - 1 },
                    JSONArray(visible.map { it?.let(::bounds)?.toShortString() }))
                val moreBoxes = visible.map { bounds(checkNotNull(it)) }
                val trafficBoxes = nodes().filter { it.isVisibleToUser &&
                    (it.text?.toString() == "交通待查询" || it.text?.toString()?.endsWith(" · 待查询") == true) }
                    .map { bounds(checkNotNull(controlAncestor(it))) }.distinct()
                val boxes = moreBoxes + trafficBoxes
                check("traffic-more-touch-targets", trafficBoxes.size == 2 && boxes.all {
                    it.width() >= 48 * density.get() - 1 && it.height() >= 48 * density.get() - 1
                } && boxes.indices.all { left -> (left + 1 until boxes.size).all { right -> !Rect.intersects(boxes[left], boxes[right]) } },
                    obj("more" to JSONArray(moreBoxes.map(Rect::toShortString)), "traffic" to JSONArray(trafficBoxes.map(Rect::toShortString))))
                check("cover-has-no-replacement-control", nodes().none { it.contentDescription?.contains("更换封面") == true || it.text?.contains("更换封面") == true })
            }
            click("北海公园", ItineraryPage.D_SHOW)
            if (large) {
                click("编辑", ItineraryPage.E04)
                val long = "中文 English 长地点与活动内容完整保留。".repeat(18)
                click("活动名称", ItineraryPage.A_TEXT)
                input("活动名称", long)
                await(condition = ::imeShown)
                snapshot("e04-ime")
                val save = reveal("完成")
                val aboveIme = main(instrumentation) {
                    val rootBox = Rect().also(activity.window.decorView::getWindowVisibleDisplayFrame)
                    bounds(save).bottom <= rootBox.bottom
                }
                check("ime-save-visible", aboveIme && imeShown(), bounds(save).toShortString())
                click("完成", ItineraryPage.E04)
                check("long-name-draft-before-save", model.form?.title == long && model.currentActivity()?.event?.title() != long)
                click("保存修改", ItineraryPage.D_SHOW)
                check("long-ime-input-saved", model.currentActivity()?.event?.title() == long)
                completed = true
                return results
            }
            click("新增自定义信息", ItineraryPage.A_ICONS); snapshot("a-icons")
            click("门票", ItineraryPage.D_EDIT)
            input("名称", "门票中文 Ticket"); input("内容", "自由输入 128元；无需套用模板")
            check("name-to-value-does-not-commit", model.custom?.name == "门票中文 Ticket" && f.presentation.customInfo(f.tripId, f.firstEvent).isEmpty())
            snapshot("d-edit")
            tap(reveal("地点详情"))
            await { model.custom == null }
            check("blank-tap-commits-both-fields", f.presentation.customInfo(f.tripId, f.firstEvent).single().getString("value") == "自由输入 128元；无需套用模板")
            hideIme()
            click("新增自定义信息"); click("预约", ItineraryPage.D_EDIT)
            input("名称", "预约 Booking"); input("内容", "2026-11-18 10:30")
            completeInlineCustom()
            check("done-adds-second-custom", f.presentation.customInfo(f.tripId, f.firstEvent).size == 2)
            click("预约 Booking", ItineraryPage.A_CUSTOM); snapshot("a-custom")
            input("内容", "已独立提交的预约信息")
            click("完成", ItineraryPage.D_SHOW); hideIme()
            click("门票中文 Ticket", ItineraryPage.D_EDIT)
            input("名称", "图标取消保留名称"); input("内容", "图标取消保留内容")
            click("更换自定义图标", ItineraryPage.A_ICONS)
            click("返回", ItineraryPage.D_EDIT)
            check("icon-cancel-keeps-fields", model.custom?.name == "图标取消保留名称" && model.custom?.value == "图标取消保留内容")
            tap(reveal("地点详情")); page(ItineraryPage.D_SHOW); hideIme()
            click("编辑", ItineraryPage.E04)
            val name = "真实中文 English 活动标题".repeat(8)
            click("活动名称", ItineraryPage.A_TEXT)
            input("活动名称", name)
            await(condition = ::imeShown); snapshot("e04-ime")
            check("real-ime-input-still-isolated", imeShown() && model.form?.title != name)
            click("完成", ItineraryPage.E04)
            check("name-draft-and-date-return", model.form?.title == name && model.form?.dayId == f.firstId && model.currentActivity()?.event?.title() != name)
            hideIme()
            click("更换地点", ItineraryPage.A_SEARCH)
            input("地点名称", "无Key原始名称"); snapshot("a-search")
            await { model.suggestions.state.value.result is AmapResult.NotConfigured }
            click("清除"); check("search-clear-cancels", model.query.isEmpty())
            input("地点名称", "长地点中文 English，原文保留")
            click("使用此名称（未匹配）", ItineraryPage.E04); hideIme()
            click("日期与起止时间", ItineraryPage.A_TIME); snapshot("a-time")
            timeDialog("开始时间", "23", "00"); timeDialog("结束时间", "00", "30", nextDay = true)
            click("确认固定开始与停留", ItineraryPage.E04)
            check("native-time-controls", model.form?.fixedMinute == 1380.0 && model.form?.minimum == "90")
            click("预约与固定时间", ItineraryPage.A_APPOINTMENT)
            click("到达时间", ItineraryPage.A_TIME)
            timeDialog("到达时间", "22", "00")
            click("确认到达时间", ItineraryPage.A_APPOINTMENT)
            click("保存预约设置", ItineraryPage.E04)
            check("appointment-does-not-rewrite-duration", model.form?.minimum == "90" && model.form?.fixedMinute == 1320.0)
            click("日期与起止时间", ItineraryPage.A_TIME)
            click("日期")
            val dateDeadline = SystemClock.uptimeMillis() + 5_000
            val newDate = control("新建日期", dateDeadline)
            kotlin.check(newDate.refresh() && newDate.isEnabled && newDate.isClickable)
            val dateOpened = newDate.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            lastTap = obj("target" to "新建日期", "operation" to "accessibility-click", "windowId" to newDate.windowId,
                "bounds" to bounds(newDate).toShortString(), "accepted" to dateOpened)
            kotlin.check(dateOpened) { "B01 new-date menu action rejected" }
            await(dateDeadline) { nodes().any { it.viewIdResourceName == "android:id/button1" } }
            tap(checkNotNull(nodes().firstOrNull { it.viewIdResourceName == "android:id/button1" }))
            await { model.time?.dayId?.let { it != f.firstId } == true }
            check("native-date-creates-real-day", objects(model.trip(f.tripId)!!.getJSONArray("days")).any { it.getString("id") == model.time?.dayId } &&
                model.form?.dayId == f.firstId)
            click("日期"); click("Day 2")
            click("仅保存日期", ItineraryPage.E04)
            kotlin.check(model.form?.dayId == f.secondId && model.form?.fixedMinute == 1320.0 && model.form?.minimum == "90")
            click("保存修改", ItineraryPage.D_SHOW)
            check("save-id-cross-day-and-custom", model.target?.eventId == f.firstEvent && model.currentActivity()?.dayId == f.secondId &&
                model.currentActivity()?.event?.title() == name && f.presentation.customInfo(f.tripId, f.firstEvent).size == 2)
            click("编辑", ItineraryPage.E04); click("活动名称", ItineraryPage.A_TEXT)
            input("活动名称", "取消的活动内容"); hideIme(); click("返回", ItineraryPage.E04)
            check("name-back-keeps-activity-draft", model.form?.title == name && model.form?.dayId == f.secondId)
            click("返回", ItineraryPage.D_SHOW)
            check("event-cancel-keeps-committed-custom", model.currentActivity()?.event?.title() == name &&
                f.presentation.customInfo(f.tripId, f.firstEvent).any { it.getString("value") == "已独立提交的预约信息" })
            click("返回", ItineraryPage.H01)
            check("itinerary-origin-return", returned.get() == DetailOrigin.H01)
            main(instrumentation) { model.openDetail(ActivityRef(f.tripId, f.secondId, f.firstEvent, DetailOrigin.M02)) }
            page(ItineraryPage.D_SHOW); click("返回", ItineraryPage.H01)
            check("map-origin-return-callback", returned.get() == DetailOrigin.M02)
            click("玉渊潭公园，更多", ItineraryPage.A_MENU); snapshot("a-menu-add")
            click("在后面添加活动", ItineraryPage.A_ADD); snapshot("a-menu-add")
            click("手动添加", ItineraryPage.E04)
            click("活动名称", ItineraryPage.A_TEXT); input("活动名称", "UI锚点后的新增活动")
            click("完成", ItineraryPage.E04); click("保存修改", ItineraryPage.D_SHOW); hideIme()
            val newId = model.target!!.eventId
            val events = objects(model.trip(f.tripId)!!.getJSONArray("days").getJSONObject(0).getJSONArray("events"))
            check("add-after-id-anchor", events.zipWithNext().any { (left, right) -> left.title() == "玉渊潭公园" && right.getString("id") == newId })
            click("编辑", ItineraryPage.E04); click("活动名称", ItineraryPage.A_TEXT)
            input("活动名称", "未保存的顺序草稿"); click("完成", ItineraryPage.E04); hideIme()
            click("其他操作"); click("立即上移", ItineraryPage.E04)
            val moved = objects(model.trip(f.tripId)!!.getJSONArray("days").getJSONObject(0).getJSONArray("events"))
            kotlin.check(moved.zipWithNext().any { (left, right) -> left.getString("id") == newId && right.title() == "玉渊潭公园" } &&
                model.form?.title == "未保存的顺序草稿" && model.currentActivity()?.event?.title() == "UI锚点后的新增活动")
            click("返回", ItineraryPage.D_SHOW)
            click("编辑"); click("其他操作"); click("删除活动"); click("取消")
            check("delete-dialog-cancel", model.locate(f.tripId, newId) != null && !model.deleteConfirmation)
            click("删除活动"); click("确认删除", ItineraryPage.H01)
            check("delete-dialog-confirm", model.locate(f.tripId, newId) == null)
            check("all-itinerary-states-observed", ItineraryPage.entries.all { it.name in seenPages }, JSONArray(seenPages.toList()))
            completed = true
        } finally {
            File(evidence, "$mode-results.json").writeText(obj("checks" to results, "pages" to JSONArray(seenPages.toList()),
                "complete" to completed, "page" to model.page.name, "renderedPage" to renderedPage.get()?.name,
                "lastTarget" to lastTarget, "lookupFailure" to lookupFailure, "lastTap" to lastTap, "lastScroll" to lastScroll,
                "writeTarget" to writeTarget,
                "systemFontScale" to systemScale.get()).toString(2))
            // Reuse the current stage image on failure: at most eight default + two large images.
            if (!completed && !scrollOnly && !figma) {
                automation.takeScreenshot()?.let { bitmap -> File(evidence, "$shot.png").outputStream().use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }; bitmap.recycle() }
            }
            main(instrumentation) { activity.finish(); f.owners.clear() }
            automation.serviceInfo = automation.serviceInfo.apply { flags = originalFlags }
        }
        return results
    }

    @JvmStatic fun run(instrumentation: Instrumentation): JSONArray {
        val results = JSONArray()
        fun check(id: String, passed: Boolean) { results.put(obj("id" to id, "passed" to passed)) }
        val root = File(instrumentation.targetContext.filesDir, "qa-itinerary/${uid()}").apply { mkdirs() }
        val fixtures = mutableListOf<Fixture>()
        fun fixture(name: String, client: AmapClient = AmapClient({ null })): Fixture =
            main(instrumentation) { Fixture(File(root, name), client) }.also(fixtures::add)
        try {
            val f = fixture("core")
            val model = f.model
            val longText = "中文 English itinerary，保留输入。".repeat(60)
            val created = main(instrumentation) {
                model.beginAdd(f.tripId, f.firstId); model.startManual()
                model.updateForm { it.copy(title = longText, note = longText, placeName = "未匹配原始地点", minimum = "30", maximum = "45") }
                model.saveActivity()
            }
            val ref = main(instrumentation) { model.target }
            check("B01-arbitrary-text-unmatched", created.accepted && ref != null && model.locate(f.tripId, ref.eventId)?.event?.title() == longText &&
                model.trip(f.tripId)!!.getJSONObject("locations").getJSONObject(model.currentActivity()!!.event.getString("locationId")).isNull("lnglat"))
            if (!created.accepted || ref == null) return results
            main(instrumentation) {
                model.addCustom(); model.chooseIcon("ticket"); model.updateCustom { it.copy(name = "门票中文", value = longText) }; model.commitCustom()
                model.addCustom(); model.chooseIcon("calendar"); model.updateCustom { it.copy(name = "Booking", value = "无需预约，保留原文") }; model.commitCustom()
            }
            val custom = f.presentation.customInfo(f.tripId, ref.eventId)
            check("B01-two-custom-fields-persist", custom.size == 2 && custom[0].getString("value") == longText && custom[1].getString("name") == "Booking")
            main(instrumentation) {
                model.openCustom(custom[0].getString("id")); model.updateCustom { it.copy(name = "临时名称", value = "临时内容") }
                model.openIcons(IconTarget.custom); model.back()
            }
            check("B01-icon-cancel-keeps-both-inputs", model.custom?.name == "临时名称" && model.custom?.value == "临时内容" &&
                f.presentation.customInfo(f.tripId, ref.eventId)[0].getString("name") == "门票中文")
            main(instrumentation) { model.back(); model.editCurrent(); model.updateForm { it.copy(title = "取消的活动标题") }; model.back() }
            check("B01-event-cancel-keeps-committed-custom", model.locate(f.tripId, ref.eventId)!!.event.title() == longText && f.presentation.customInfo(f.tripId, ref.eventId).size == 2)
            main(instrumentation) {
                model.editCurrent()
                f.actions.updateEvent(f.tripId, f.firstId, ref.eventId, obj("title" to "另一入口改名"))
                model.updateForm { it.copy(note = "只改备注") }; model.saveActivity()
            }
            check("B01-patch-keeps-concurrent-title", model.currentActivity()!!.event.title() == "另一入口改名" && model.currentActivity()!!.event.getString("note") == "只改备注")
            val concurrent = fixture("concurrent-defaults-and-move")
            main(instrumentation) {
                val eventId = objects(concurrent.second.getJSONArray("events")).single().getString("id")
                concurrent.model.openDetail(ActivityRef(concurrent.tripId, concurrent.secondId, eventId))
                concurrent.model.editCurrent()
                concurrent.actions.updateEvent(concurrent.tripId, concurrent.secondId, eventId, obj("icon" to "hotel"))
                concurrent.actions.moveEvent(concurrent.tripId, concurrent.secondId, eventId, concurrent.firstId, 0)
                concurrent.model.updateForm { it.copy(note = "只改备注，不还原日期和图标") }
                concurrent.model.saveActivity()
            }
            check("B01-note-patch-keeps-concurrent-default-icon-and-day", concurrent.model.currentActivity()?.let {
                it.dayId == concurrent.firstId && it.event.getString("icon") == "hotel" && it.event.getString("note") == "只改备注，不还原日期和图标"
            } == true)
            main(instrumentation) { model.openMenu(model.target!!); model.editCurrent(); model.back() }
            check("B01-editor-cancel-returns-menu-caller", model.page == ItineraryPage.A_MENU)
            main(instrumentation) { model.back() }
            main(instrumentation) { model.editCurrent(); model.chooseFormDay(f.secondId); model.saveActivity(); model.openMenu(model.target!!); model.shift(-1) }
            val secondEvents = objects(model.trip(f.tripId)!!.getJSONArray("days").getJSONObject(1).getJSONArray("events"))
            check("B01-cross-day-order-identity", secondEvents.first().getString("id") == ref.eventId && f.presentation.customInfo(f.tripId, ref.eventId).size == 2)
            val inserted = main(instrumentation) {
                model.openMenu(ActivityRef(f.tripId, f.secondId, ref.eventId)); model.addAfterCurrent(); model.startManual()
                model.updateForm { it.copy(title = "锚点后新增") }; model.saveActivity()
            }
            val insertionId = model.target!!.eventId
            val order = objects(model.trip(f.tripId)!!.getJSONArray("days").getJSONObject(1).getJSONArray("events"))
            check("B01-after-anchor-consumer", inserted.accepted && order[0].getString("id") == ref.eventId && order[1].getString("id") == insertionId)
            main(instrumentation) {
                model.editCurrent(); model.openTime(TimeCaller.activity)
                model.updateTime { it.copy(start = 23.0 * 60, end = 1440.0 + 30) }; model.applyTime()
                model.openAppointment(); model.openTime(TimeCaller.appointment)
                model.updateTime { it.copy(start = 22.0 * 60) }; model.applyTime(); model.applyAppointment()
            }
            check("B01-time-appointment-separate", model.form?.fixedMinute == 1320.0 && model.form?.minimum == "90" && model.form?.maximum == "90")
            main(instrumentation) { model.openTime(TimeCaller.activity); model.updateTime { it.copy(start = 1380.0, end = 30.0) } }
            val invalidTime = main(instrumentation) { model.applyTime() }
            check("B01-overnight-needs-explicit-day", !invalidTime && model.page == ItineraryPage.A_TIME && model.form?.fixedMinute == 1320.0)
            val restored = main(instrumentation) {
                ItineraryViewModel(SavedStateHandle(mapOf("itinerary" to Bundle(f.handle.get<Bundle>("itinerary")!!))), f.actions, f.presentation, AmapClient({ null }))
                    .also { f.owners.put("restored", it) }
            }
            check("B01-draft-restore-fields-and-ids", restored.form == model.form && restored.time == model.time && restored.page == ItineraryPage.A_TIME && restored.target == model.target)
            val beforeMissing = f.store.raw.value
            main(instrumentation) { model.openDetail(ActivityRef(f.tripId, f.firstId, "missing", DetailOrigin.M02)); model.editCurrent() }
            check("B01-missing-target-does-not-write", f.store.raw.value == beforeMissing && model.form == null && model.target?.detailOrigin == DetailOrigin.M02)

            val failing = fixture("failed-writes")
            main(instrumentation) { failing.model.openDetail(ActivityRef(failing.tripId, failing.firstId, failing.firstEvent)); failing.model.editCurrent(); failing.model.updateForm { it.copy(title = "保存失败保留") } }
            val oldCore = failing.store.raw.value
            File(failing.store.file.path + ".new").mkdirs()
            val coreFailure = main(instrumentation) { failing.model.saveActivity() }
            check("B01-core-io-failure-keeps-draft", coreFailure.status == MutationStatus.save_failed && failing.store.raw.value == oldCore && failing.model.form?.title == "保存失败保留")
            File(failing.presentation.file.path + ".new").mkdirs()
            main(instrumentation) { failing.model.addCustom(); failing.model.chooseIcon("note"); failing.model.updateCustom { it.copy(name = "失败名称", value = longText) } }
            val extensionFailure = main(instrumentation) { failing.model.commitCustom() }
            check("B01-custom-io-failure-keeps-input", extensionFailure.status == MutationStatus.save_failed && failing.model.custom?.value == longText && failing.presentation.customInfo(failing.tripId, failing.firstEvent).isEmpty())

            val offline = fixture("offline")
            main(instrumentation) { offline.model.beginAdd(offline.tripId, offline.firstId); offline.model.openSearch(fromAdd = true); offline.model.search("无Key原名") }
            await { offline.model.suggestions.state.value.result is AmapResult.NotConfigured }
            main(instrumentation) { offline.model.useUnmatchedName(); offline.model.saveActivity() }
            val offlineEvent = offline.model.currentActivity()!!.event
            check("B01-no-key-preserves-unmatched", offlineEvent.title() == "无Key原名" && offline.model.trip(offline.tripId)!!.getJSONObject("locations")
                .getJSONObject(offlineEvent.getString("locationId")).isNull("lnglat"))

            var resolveStarted = CountDownLatch(1); var releaseResolve = CountDownLatch(1); val hold = AtomicInteger()
            val intercepted = OkHttpClient.Builder().addInterceptor { chain ->
                val detail = chain.request().url.encodedPath.endsWith("/detail")
                if (detail && hold.get() == 1) {
                    resolveStarted.countDown()
                    if (!releaseResolve.await(5, TimeUnit.SECONDS)) throw IOException("B01 fixture gate timed out")
                }
                val body = if (detail) """{"status":"1","pois":[{"id":"p1","name":"核实地点","address":"真实夹具地址","location":"116.4,39.9"}]}"""
                    else """{"status":"1","tips":[{"id":"p1","name":"待补全地点","address":"候选地址","location":[]}]}"""
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("fixture")
                    .body(body.toResponseBody("application/json".toMediaType())).build()
            }.build()
            val provider = fixture("provider", AmapClient({ "b01-synthetic" }, intercepted))
            main(instrumentation) { provider.model.openDetail(ActivityRef(provider.tripId, provider.firstId, provider.firstEvent)); provider.model.editCurrent(); provider.model.openSearch(); provider.model.search("候选") }
            await { provider.model.suggestions.state.value.result is AmapResult.Ready }
            val candidates = (provider.model.suggestions.state.value.result as AmapResult.Ready).value
            main(instrumentation) { provider.model.resolve(candidates.single()) }
            await { provider.model.page == ItineraryPage.E04 }
            check("B01-resolve-before-location-binding", candidates.single().coordinate == null && provider.model.form?.location?.let { JSONObject(it).getString("poiId") == "p1" && JSONObject(it).has("lnglat") } == true)
            try {
                main(instrumentation) { provider.model.back(); provider.model.editCurrent(); provider.model.openSearch(); hold.set(1); provider.model.resolve(candidates.single()) }
                kotlin.check(resolveStarted.await(5, TimeUnit.SECONDS))
                main(instrumentation) { provider.model.back(); provider.model.back(); provider.model.openDetail(ActivityRef(provider.tripId, provider.firstId, objects(provider.first.getJSONArray("events"))[1].getString("id"))); provider.model.editCurrent() }
            } finally { releaseResolve.countDown() }
            await { intercepted.dispatcher.runningCallsCount() == 0 }
            main(instrumentation) { }
            check("B01-late-resolve-cannot-fill-other-target", provider.model.form?.title == "玉渊潭公园" && provider.model.form?.location == null && provider.model.resolution.state.value.result is AmapResult.Cancelled)
            resolveStarted = CountDownLatch(1); releaseResolve = CountDownLatch(1)
            var replacementApplied = false
            var resetClearedOnlyOwnState = false
            val replacedEventId = provider.model.form!!.eventId!!
            try {
                main(instrumentation) { provider.model.openSearch(); provider.model.resolve(candidates.single()) }
                kotlin.check(resolveStarted.await(5, TimeUnit.SECONDS))
                main(instrumentation) {
                    val replacement = provider.store.snapshot()!!
                    objects(replacement.getJSONArray("trips")).single().getJSONArray("days").getJSONObject(0).getJSONArray("events")
                        .let(::objects).first { it.getString("id") == replacedEventId }.put("title", "整库替换后的同ID活动")
                    replacementApplied = provider.actions.replaceWorkspace(replacement, false).accepted
                    provider.handle["unrelated"] = "保留"
                    val replacedCore = provider.store.raw.value
                    provider.model.workspaceReplaced()
                    resetClearedOnlyOwnState = provider.handle.get<Bundle>("itinerary") == null && provider.handle.get<String>("unrelated") == "保留" &&
                        provider.model.page == ItineraryPage.H01 && provider.model.target == null && provider.model.form == null && provider.model.custom == null &&
                        provider.model.time == null && provider.model.appointment == null && provider.model.query.isEmpty() && !provider.model.deleteConfirmation &&
                        provider.model.suggestions.state.value.result is AmapResult.Cancelled && provider.model.resolution.state.value.result is AmapResult.Cancelled &&
                        provider.store.raw.value == replacedCore
                    provider.model.openDetail(ActivityRef(provider.tripId, provider.firstId, replacedEventId)); provider.model.editCurrent()
                }
            } finally { releaseResolve.countDown() }
            await { intercepted.dispatcher.runningCallsCount() == 0 }
            main(instrumentation) { }
            check("B01-same-id-workspace-replacement-clears-owned-session", replacementApplied && resetClearedOnlyOwnState)
            check("B01-replacement-late-resolve-cannot-refill-same-id-draft", provider.model.form?.eventId == replacedEventId &&
                provider.model.form?.title == "整库替换后的同ID活动" && provider.model.form?.location == null && provider.model.page == ItineraryPage.E04)

            main(instrumentation) { model.openDetail(ActivityRef(f.tripId, f.secondId, ref.eventId)); model.requestDelete(); model.cancelDelete() }
            check("B01-delete-cancel-no-write", model.locate(f.tripId, ref.eventId) != null && !model.deleteConfirmation)
            val deleted = main(instrumentation) { model.requestDelete(); model.deleteActivity() }
            check("B01-delete-shares-actions-and-cleans-extension", deleted.accepted && model.locate(f.tripId, ref.eventId) == null && f.presentation.customInfo(f.tripId, ref.eventId).isEmpty())
        } finally {
            main(instrumentation) { fixtures.forEach { it.owners.clear() } }
        }
        return results
    }
}
