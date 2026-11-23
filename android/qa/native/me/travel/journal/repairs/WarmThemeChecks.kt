package me.travel.journal.repairs

import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.RectF
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.accessibilityservice.AccessibilityServiceInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import me.travel.journal.MainActivity
import me.travel.journal.data.DisplayPreferences
import me.travel.journal.obj
import me.travel.journal.ui.components.*
import me.travel.journal.ui.theme.WarmColors
import me.travel.journal.ui.theme.WarmTheme
import org.json.JSONArray
import org.json.JSONObject

/** Mounts the real components. The integration runner owns device font_scale=1.0 / 2.0. */
object WarmThemeChecks {
    @JvmStatic fun run(instrumentation: Instrumentation): JSONArray {
        val context = instrumentation.targetContext
        val automation = instrumentation.uiAutomation
        val originalFlags = automation.serviceInfo.flags
        automation.serviceInfo = automation.serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
        val activity = instrumentation.startActivitySync(Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as ComponentActivity
        val results = JSONArray()
        val screenshotDir = File(context.filesDir, "qa-theme").apply { mkdirs() }
        val title = "沿亮马河慢慢走到蓝色港湾"
        val place = "北京市朝阳区亮马桥路与湖畔步道交会处"
        fun check(id: String, passed: Boolean, observed: Any) {
            results.put(obj("id" to id, "passed" to passed, "observed" to observed))
        }
        fun nodes(): List<AccessibilityNodeInfo> {
            val found = mutableListOf<AccessibilityNodeInfo>()
            fun visit(node: AccessibilityNodeInfo) {
                if (!node.refresh()) return
                found.add(node)
                for (index in 0 until node.childCount) node.getChild(index)?.let(::visit)
            }
            automation.windows.mapNotNull { it.root }.filter { it.packageName?.toString() == context.packageName }
                .forEach { root -> if (root.refresh()) visit(root) }
            return found
        }
        fun find(text: String) = nodes().firstOrNull { it.isVisibleToUser &&
            (it.text?.toString() == text || it.contentDescription?.toString() == text) }
        fun await(condition: () -> Boolean) {
            val deadline = SystemClock.uptimeMillis() + 5_000
            while (!condition()) {
                kotlin.check(SystemClock.uptimeMillis() < deadline) { "Theme UI did not reach the requested state" }
                SystemClock.sleep(30)
            }
        }
        fun node(text: String): AccessibilityNodeInfo {
            await { find(text) != null }
            return checkNotNull(find(text))
        }
        fun control(text: String): AccessibilityNodeInfo {
            var target = node(text)
            while (true) {
                kotlin.check(target.refresh()) { "Control is no longer in the current tree: $text" }
                if (target.isClickable) return target
                target = checkNotNull(target.parent) { "Expected clickable control: $text" }
            }
        }
        fun selectedRootTab(text: String): AccessibilityNodeInfo {
            // Compose marks an already-selected Role.Tab as selected, deliberately not clickable.
            fun selectedAncestor(): AccessibilityNodeInfo? {
                var target = find(text)
                while (target != null) {
                    if (!target.refresh()) return null
                    if (target.isSelected) return target
                    target = target.parent
                }
                return null
            }
            await { selectedAncestor() != null }
            return checkNotNull(selectedAncestor()) { "Expected selected root tab: $text" }
        }
        fun bounds(node: AccessibilityNodeInfo) = Rect().also(node::getBoundsInScreen)
        fun tap(node: AccessibilityNodeInfo) {
            val box = bounds(node)
            val now = SystemClock.uptimeMillis()
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val event = MotionEvent.obtain(now, SystemClock.uptimeMillis(), action, box.exactCenterX(), box.exactCenterY(), 0)
                automation.injectInputEvent(event, true)
                event.recycle()
            }
            instrumentation.waitForIdleSync()
        }
        fun screenshot(name: String): Bitmap {
            val bitmap = checkNotNull(automation.takeScreenshot())
            File(screenshotDir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            return bitmap
        }
        try {
            for ((name, preferences, width) in listOf(
                Triple("default", DisplayPreferences(), 360.dp),
                Triple("app130-width88", DisplayPreferences(fontScale = 1.3f, cardWidthRatio = .88f), 320.dp),
            )) {
                val opened = AtomicInteger()
                val more = AtomicInteger()
                val traffic = AtomicInteger()
                val selected = AtomicReference(WarmRootDestination.trip)
                val committedRoot = AtomicReference<WarmRootDestination?>(null)
                val committedScenario = AtomicReference<String?>(null)
                val edited = AtomicReference("原有输入")
                val saved = AtomicReference("")
                val measured = AtomicReference<List<Int>>()
                val systemScale = AtomicReference(0f)
                val density = AtomicReference(1f)
                val composeImeBottom = AtomicInteger()
                val inputLayout = AtomicReference<Pair<ComposeRect, ComposeRect>?>(null)
                instrumentation.runOnMainSync {
                    activity.setContent { key(name) {
                        WarmTheme(preferences, reduceMotion = true) {
                            systemScale.set(LocalConfiguration.current.fontScale)
                            density.set(LocalDensity.current.density)
                            composeImeBottom.set(WindowInsets.ime.getBottom(LocalDensity.current))
                            val measurer = rememberTextMeasurer()
                            val style = MaterialTheme.typography.bodySmall
                            measured.set(listOf("11:11", "88:88", "09:30").map { measurer.measure(it, style, softWrap = false).size.width })
                            var text by remember(name) { mutableStateOf(edited.get()) }
                            var root by remember(name) { mutableStateOf(WarmRootDestination.trip) }
                            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
                                Box(Modifier.widthIn(max = width).fillMaxSize()) {
                                    WarmFormPage("暖色组件", onBack = { opened.incrementAndGet() },
                                        bottomBar = {
                                            val renderedRoot = root
                                            WarmRootBar(renderedRoot, { root = it; selected.set(it) })
                                            SideEffect { committedRoot.set(renderedRoot); committedScenario.set(name) }
                                        },
                                        actions = { WarmActionButton("保存", { saved.set(text) }, Modifier.fillMaxWidth()) }) {
                                        WarmActivityCard("09:30", "10:45", title, place,
                                            { opened.incrementAndGet() }, { more.incrementAndGet() })
                                        WarmTrafficSlot("步行约12分钟", { traffic.incrementAndGet() })
                                        WarmCard {
                                            WarmInfoRow("地址", "北京市朝阳区亮马桥路湖畔步道", icon = WarmIcons.place)
                                            Text("停留60分钟", style = MaterialTheme.typography.bodyLarge)
                                        }
                                        WarmInput(text, { text = it; edited.set(it) }, "活动备注",
                                            modifier = Modifier.onGloballyPositioned { coordinates ->
                                                val root = coordinates.findRootCoordinates()
                                                inputLayout.set(root.localBoundingBoxOf(coordinates, clipBounds = false) to
                                                    root.localBoundingBoxOf(coordinates, clipBounds = true))
                                            }, supportingText = "填写你想保留的备注")
                                    }
                                }
                            }
                        }
                    } }
                }
                await { committedScenario.get() == name }
                instrumentation.waitForIdleSync()
                node("保存")
                node("$title，更多")
                val prefix = "U01-$name-system${systemScale.get()}"
                val dp = density.get()
                val windows = JSONArray(automation.windows.map { window ->
                    obj("id" to window.id, "type" to window.type, "active" to window.isActive,
                        "focused" to window.isFocused, "package" to window.root?.packageName?.toString())
                })
                val scenarioNodes = nodes()
                fun labelSemantics(label: String, sourceNodes: List<AccessibilityNodeInfo>, refreshAncestors: Boolean = false): JSONObject {
                    val matches = sourceNodes.filter { it.text?.toString() == label ||
                        it.contentDescription?.toString() == label }
                    val candidates = JSONArray(matches.map { match ->
                        val ancestors = JSONArray()
                        var current: AccessibilityNodeInfo? = match
                        while (current != null) {
                            if (refreshAncestors && !current.refresh()) {
                                ancestors.put(obj("refreshSucceeded" to false))
                                break
                            }
                            val info = obj("text" to current.text?.toString(), "class" to current.className?.toString(),
                                "selected" to current.isSelected, "clickable" to current.isClickable,
                                "visible" to current.isVisibleToUser, "windowId" to current.windowId,
                                "bounds" to bounds(current).toShortString())
                            if (refreshAncestors) info.put("refreshSucceeded", true)
                            ancestors.put(info)
                            current = current.parent
                        }
                        ancestors
                    })
                    return obj("label" to label, "candidates" to candidates)
                }
                val navigationSemantics = JSONArray(WarmRootDestination.entries.map { labelSemantics(it.label, scenarioNodes) })
                val semanticsFile = File(screenshotDir, "$name-system${systemScale.get()}-semantics.json")
                val baselineFocusedInputs = scenarioNodes.count { it.isEditable && it.isFocused }
                val semantics = obj("scenario" to name, "systemFontScale" to systemScale.get(), "density" to dp,
                    "baseline" to obj("committedScenario" to committedScenario.get(), "focusedInputs" to baselineFocusedInputs),
                    "expectedSelected" to selected.get().name, "windows" to windows, "tabs" to navigationSemantics,
                    "activity" to labelSemantics(title, scenarioNodes))
                semanticsFile.writeText(semantics.toString(2))
                val moreBox = bounds(control("$title，更多"))
                val timeBox = bounds(node("09:30"))
                val saveBox = bounds(control("保存"))
                val backBox = bounds(control("返回"))
                val tabs = WarmRootDestination.entries.map {
                    if (it == selected.get()) selectedRootTab(it.label) else control(it.label)
                }
                val tabBoxes = tabs.map(::bounds)
                fun largeEnough(box: Rect) = box.width() / dp >= 47.5f && box.height() / dp >= 47.5f
                check("$prefix-touch-targets", (tabBoxes + moreBox + saveBox + backBox).all(::largeEnough) &&
                    tabs.zip(WarmRootDestination.entries).all { (tab, destination) -> tab.isSelected == (destination == selected.get()) },
                    obj("density" to dp, "more" to moreBox.toShortString(), "save" to saveBox.toShortString(),
                        "tabs" to JSONArray(tabs.mapIndexed { index, tab -> obj("label" to WarmRootDestination.entries[index].label,
                            "bounds" to tabBoxes[index].toShortString(), "selected" to tab.isSelected, "clickable" to tab.isClickable) })))
                check("$prefix-time-more-separated", !Rect.intersects(timeBox, moreBox) && timeBox.width() >= measured.get()[2],
                    obj("time" to timeBox.toShortString(), "more" to moreBox.toShortString()))
                check("$prefix-rendered-tnum", measured.get()[0] == measured.get()[1], JSONArray(measured.get()))
                val bitmap = screenshot("$name-system${systemScale.get()}")
                val buttonPixel = bitmap.getPixel((saveBox.left + 12 * dp).toInt(), saveBox.centerY())
                val backgroundPixel = bitmap.getPixel((8 * dp).toInt(), backBox.centerY())
                check("$prefix-colors", baselineFocusedInputs == 0 && buttonPixel == WarmColors.primary.toArgb() && backgroundPixel == WarmColors.background.toArgb(),
                    obj("buttonArgb" to buttonPixel, "backgroundArgb" to backgroundPixel, "baselineFocusedInputs" to baselineFocusedInputs))
                bitmap.recycle()
                tap(control("$title，更多"))
                await { more.get() == 1 }
                check("$prefix-more-callback-isolated", opened.get() == 0 && more.get() == 1, obj("opened" to opened.get(), "more" to more.get()))
                val activityNode = control(title)
                tap(activityNode)
                await { opened.get() == 1 }
                check("$prefix-activity-callback-isolated", opened.get() == 1 && more.get() == 1,
                    obj("opened" to opened.get(), "more" to more.get()))
                tap(control("行程库"))
                await { selected.get() == WarmRootDestination.library }
                val beforeRefreshNodes = nodes()
                val beforeRefreshTabs = JSONArray(WarmRootDestination.entries.map { labelSemantics(it.label, beforeRefreshNodes) })
                var selectionReadback = false
                val selectedLibrary = try {
                    selectedRootTab("行程库").also { selectionReadback = true }
                } finally {
                    var activityState = JSONObject()
                    instrumentation.runOnMainSync {
                        activityState = obj("finishing" to activity.isFinishing, "destroyed" to activity.isDestroyed,
                            "focused" to activity.hasWindowFocus(), "attached" to activity.window.decorView.isAttachedToWindow,
                            "lifecycle" to activity.lifecycle.currentState.name)
                    }
                    val afterNodes = nodes()
                    val afterWindows = JSONArray(automation.windows.map { window ->
                        obj("id" to window.id, "type" to window.type, "active" to window.isActive,
                            "focused" to window.isFocused, "package" to window.root?.packageName?.toString())
                    })
                    semantics.put("selectionAfterTap", obj("callbackSelected" to selected.get().name,
                        "committedSelected" to (committedRoot.get()?.name ?: JSONObject.NULL),
                        "committedScenario" to (committedScenario.get() ?: JSONObject.NULL),
                        "activityState" to activityState, "windows" to afterWindows,
                        "beforeRefreshTabs" to beforeRefreshTabs, "selectionReadback" to selectionReadback,
                        "tabs" to JSONArray(WarmRootDestination.entries.map { labelSemantics(it.label, afterNodes, refreshAncestors = true) })))
                    semanticsFile.writeText(semantics.toString(2))
                    if (!selectionReadback) screenshot("$name-system${systemScale.get()}").recycle()
                }
                check("$prefix-root-selection", selected.get() == WarmRootDestination.library && selectedLibrary.isSelected && control("行程").isClickable,
                    obj("selected" to selected.get().name, "nativeSelected" to selectedLibrary.isSelected,
                        "bounds" to bounds(selectedLibrary).toShortString()))

                var scrolling = 0
                while ((find("步行约12分钟") == null || !largeEnough(bounds(control("步行约12分钟")))) && scrolling++ < 12) {
                    val scroll = checkNotNull(nodes().firstOrNull { it.isScrollable })
                    scroll.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                    instrumentation.waitForIdleSync()
                    SystemClock.sleep(150)
                }
                val trafficNode = control("步行约12分钟")
                val trafficBox = bounds(trafficNode)
                check("$prefix-traffic-touch", largeEnough(trafficBox) && !Rect.intersects(trafficBox, bounds(control("保存"))), trafficBox.toShortString())
                tap(trafficNode)
                await { traffic.get() == 1 }
                check("$prefix-traffic-callback", traffic.get() == 1 && more.get() == 1, traffic.get())

                fun refreshedEditable() = nodes().firstOrNull { it.isEditable && it.refresh() }
                fun inputReady(): AccessibilityNodeInfo? {
                    val input = refreshedEditable() ?: return null
                    val layout = inputLayout.get() ?: return null
                    val box = bounds(input)
                    return input.takeIf { it.isVisibleToUser && largeEnough(box) && layout.first == layout.second &&
                        !Rect.intersects(box, bounds(control("保存"))) }
                }
                fun inputSnapshot() = JSONArray(nodes().filter { it.isEditable }.map { input ->
                    val refreshed = input.refresh()
                    obj("refreshSucceeded" to refreshed, "focused" to if (refreshed) input.isFocused else JSONObject.NULL,
                        "visible" to if (refreshed) input.isVisibleToUser else JSONObject.NULL,
                        "bounds" to if (refreshed) bounds(input).toShortString() else JSONObject.NULL)
                })
                val tailKey = AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY
                var fullCharacter: RectF? = null
                val inputFocus = obj("beforeReveal" to inputSnapshot(), "savedBefore" to saved.get())
                semantics.put("inputFocus", inputFocus)
                semanticsFile.writeText(semantics.toString(2))
                var inputFocused = false
                try {
                    scrolling = 0
                    while (inputReady() == null && scrolling++ < 12) {
                        inputFocus.put("unclippedRootBounds", inputLayout.get()?.first?.toString())
                            .put("clippedRootBounds", inputLayout.get()?.second?.toString()).put("duringReveal", inputSnapshot())
                        semanticsFile.writeText(semantics.toString(2))
                        val scroll = checkNotNull(nodes().firstOrNull { it.isScrollable }) {
                            "Input is clipped or unavailable, but the App has no scrollable container"
                        }
                        scroll.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                        instrumentation.waitForIdleSync()
                        SystemClock.sleep(150)
                    }
                    checkNotNull(refreshedEditable()).performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.id)
                    instrumentation.waitForIdleSync()
                    await { inputReady() != null }
                    val input = checkNotNull(inputReady())
                    val inputBox = bounds(input)
                    val referenceIndex = input.text?.toString()?.indexOf(edited.get()) ?: -1
                    if (referenceIndex >= 0 && input.refreshWithExtraData(tailKey, Bundle().apply {
                        putInt(AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_START_INDEX, referenceIndex)
                        putInt(AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_LENGTH, 1)
                    })) {
                        val reference = input.extras.getParcelableArray(tailKey, RectF::class.java)?.singleOrNull()
                        if (reference != null && !reference.isEmpty && RectF(inputBox).contains(reference)) fullCharacter = RectF(reference)
                    }
                    inputFocus.put("before", inputSnapshot()).put("saveBefore", bounds(control("保存")).toShortString())
                        .put("fullCharacterBounds", fullCharacter?.toString())
                        .put("tapBounds", inputBox.toShortString()).put("tapX", inputBox.exactCenterX()).put("tapY", inputBox.exactCenterY())
                    semanticsFile.writeText(semantics.toString(2))
                    tap(input)
                    await { refreshedEditable()?.isFocused == true }
                    inputFocused = true
                } finally {
                    inputFocus.put("after", inputSnapshot()).put("focusedReadback", inputFocused)
                        .put("unclippedRootBounds", inputLayout.get()?.first?.toString())
                        .put("clippedRootBounds", inputLayout.get()?.second?.toString())
                        .put("saveAfter", bounds(control("保存")).toShortString()).put("savedAfter", saved.get())
                    instrumentation.runOnMainSync {
                        val insets = ViewCompat.getRootWindowInsets(activity.window.decorView)
                        inputFocus.put("nativeImeVisible", insets?.isVisible(WindowInsetsCompat.Type.ime()) ?: JSONObject.NULL)
                            .put("nativeImeBottomPx", insets?.getInsets(WindowInsetsCompat.Type.ime())?.bottom ?: JSONObject.NULL)
                    }
                    semanticsFile.writeText(semantics.toString(2))
                    if (!inputFocused) screenshot("$name-system${systemScale.get()}").recycle()
                }
                var nativeImeBottom: Int? = null
                var nativeImeVisible: Boolean? = null
                var nativeWindow = JSONObject()
                fun nativeImeShown(): Boolean {
                    instrumentation.runOnMainSync {
                        val decor = activity.window.decorView
                        val insets = ViewCompat.getRootWindowInsets(decor)
                        nativeImeBottom = insets?.getInsets(WindowInsetsCompat.Type.ime())?.bottom
                        nativeImeVisible = insets?.isVisible(WindowInsetsCompat.Type.ime())
                        val decorBounds = Rect().also { decor.getGlobalVisibleRect(it) }
                        val visibleFrame = Rect().also { decor.getWindowVisibleDisplayFrame(it) }
                        nativeWindow = obj("rootInsetsAvailable" to (insets != null),
                            "nativeImeVisible" to (nativeImeVisible ?: JSONObject.NULL),
                            "nativeImeBottomPx" to (nativeImeBottom ?: JSONObject.NULL),
                            "softInputMode" to activity.window.attributes.softInputMode,
                            "windowFocused" to activity.hasWindowFocus(), "decorBounds" to decorBounds.toShortString(),
                            "visibleFrame" to visibleFrame.toShortString())
                    }
                    return nativeImeVisible == true && nativeImeBottom?.let { it > 0 } == true
                }
                try {
                    await { nativeImeShown() }
                } finally {
                    val imeWindows = JSONArray(automation.windows.filter { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }.map { window ->
                        val box = Rect().also { window.getBoundsInScreen(it) }
                        obj("id" to window.id, "type" to window.type, "active" to window.isActive,
                            "focused" to window.isFocused, "package" to window.root?.packageName?.toString(), "bounds" to box.toShortString())
                    })
                    val editables = JSONArray(nodes().filter { it.isEditable }.map {
                        obj("focused" to it.isFocused, "visible" to it.isVisibleToUser,
                            "windowId" to it.windowId, "bounds" to bounds(it).toShortString())
                    })
                    semantics.put("ime", nativeWindow.put("composeImeBottomPx", composeImeBottom.get())
                        .put("windows", imeWindows).put("editables", editables))
                    semanticsFile.writeText(semantics.toString(2))
                }
                val changed = "保留原文字，再补充一段较长的中文备注，检查光标与键盘上的保存操作"
                val focused = checkNotNull(nodes().firstOrNull { it.isEditable && it.isFocused })
                val setText = focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, changed)
                })
                await { edited.get() == changed }
                await { focused.refresh() && focused.isFocused && focused.text?.toString()?.contains(changed) == true }
                instrumentation.waitForIdleSync()
                val tailIndex = checkNotNull(focused.text?.toString()).indexOf(changed) + changed.lastIndex
                var tailBounds: RectF? = null
                fun tailReady(): Boolean {
                    tailBounds = null
                    focused.extras.remove(tailKey)
                    if (!focused.refreshWithExtraData(tailKey, Bundle().apply {
                        putInt(AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_START_INDEX, tailIndex)
                        putInt(AccessibilityNodeInfo.EXTRA_DATA_TEXT_CHARACTER_LOCATION_ARG_LENGTH, 1)
                    }) || !focused.isFocused) return false
                    tailBounds = focused.extras.getParcelableArray(tailKey, RectF::class.java)?.singleOrNull()
                    val tail = tailBounds ?: return false
                    val reference = fullCharacter ?: return false
                    val field = RectF(bounds(focused))
                    return !tail.isEmpty && tail.width() >= reference.width() && tail.height() >= reference.height() &&
                        tail.left > field.left && tail.right < field.right &&
                        tail.top > field.top && tail.bottom < field.bottom &&
                        !RectF.intersects(tail, RectF(bounds(control("保存"))))
                }
                var tailScrolls = 0
                var tailScroll: JSONObject? = null
                while (!tailReady() && scrolling < 12) {
                    val scroll = nodes().firstOrNull { it.isScrollable && it.refresh() && it.isVisibleToUser &&
                        it.actionList.any { action -> action.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN.id } } ?: break
                    scrolling++; tailScrolls++
                    val accepted = scroll.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                    tailScroll = obj("bounds" to bounds(scroll).toShortString(), "forwardAccepted" to accepted)
                    if (!accepted) break
                    instrumentation.waitForIdleSync()
                    SystemClock.sleep(150)
                }
                val tailVisible = tailReady()
                semantics.put("inputTail", obj("characterIndex" to tailIndex, "bounds" to tailBounds?.toString(), "fullCharacterBounds" to fullCharacter?.toString(),
                    "fieldBounds" to bounds(focused).toShortString(), "scrolls" to tailScrolls, "lastScroll" to tailScroll,
                    "visible" to tailVisible))
                semanticsFile.writeText(semantics.toString(2))
                val keyboard = nativeImeShown() && focused.refresh() && focused.isFocused
                screenshot("$name-system${systemScale.get()}-input").recycle()
                val visibleSave = control("保存")
                tap(visibleSave)
                await { saved.get() == changed }
                check("$prefix-focused-edit-save", setText && keyboard && tailVisible && saved.get() == changed,
                    obj("saved" to saved.get(), "saveBounds" to bounds(visibleSave).toShortString(), "systemFontScale" to systemScale.get(),
                        "imeBottomPx" to (nativeImeBottom ?: JSONObject.NULL), "tailVisible" to tailVisible,
                        "tailBounds" to tailBounds?.toString(), "screenshots" to screenshotDir.absolutePath))
                // Close only this test's IME before changing the component scenario.
                instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
                instrumentation.waitForIdleSync()
            }
        } finally {
            instrumentation.runOnMainSync { activity.finish() }
            automation.serviceInfo = automation.serviceInfo.apply { flags = originalFlags }
        }
        return results
    }
}
