package me.travel.journal.repairs

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import me.travel.journal.MainActivity
import me.travel.journal.data.DisplayPreferences
import me.travel.journal.obj
import me.travel.journal.ui.components.*
import me.travel.journal.ui.theme.WarmTheme
import org.json.JSONArray
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong

/** Real component interactions using the visible H01 / D_EDIT / A_MENU public sample. */
object WarmFigmaChecks {
    @JvmStatic fun run(instrumentation: Instrumentation): JSONArray {
        val context = instrumentation.targetContext
        val automation = instrumentation.uiAutomation
        val flags = automation.serviceInfo.flags
        automation.serviceInfo = automation.serviceInfo.apply {
            this.flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
        val activity = instrumentation.startActivitySync(Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as ComponentActivity
        val screenshots = File(context.filesDir, "qa-theme-figma").apply { mkdirs() }
        val results = JSONArray()

        fun find(match: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
            fun visit(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
                if (!node.refresh() || !node.isVisibleToUser) return null
                if (match(node)) return node
                for (index in 0 until node.childCount) node.getChild(index)?.let { child ->
                    visit(child)?.let { return it }
                }
                return null
            }
            return automation.windows.mapNotNull { it.root }
                .filter { it.packageName?.toString() == context.packageName }
                .firstNotNullOfOrNull(::visit)
        }
        fun label(value: String) = find { it.text?.toString() == value || it.contentDescription?.toString() == value }
        fun await(message: String, condition: () -> Boolean) {
            val deadline = SystemClock.uptimeMillis() + 5_000
            while (!condition()) {
                check(SystemClock.uptimeMillis() < deadline) { message }
                SystemClock.sleep(30)
            }
        }
        fun tap(node: AccessibilityNodeInfo) {
            val rect = Rect().also(node::getBoundsInScreen)
            check(!rect.isEmpty)
            val at = SystemClock.uptimeMillis()
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val e = MotionEvent.obtain(at, SystemClock.uptimeMillis(), action, rect.exactCenterX(), rect.exactCenterY(), 0)
                check(automation.injectInputEvent(e, true))
                e.recycle()
            }
        }
        fun capture(name: String) {
            val image = checkNotNull(automation.takeScreenshot())
            File(screenshots, "$name.png").outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            image.recycle()
        }

        try {
            for (reduced in listOf(false, true)) {
                val heights = CopyOnWriteArrayList<Int>()
                val feedbackAt = AtomicLong()
                val screen = if (reduced) "减少动态效果" else "地点详情"
                instrumentation.runOnMainSync {
                    activity.setContent { key(reduced) {
                        WarmTheme(DisplayPreferences(), reduceMotion = reduced) {
                            var expanded by remember { mutableStateOf(false) }
                            var sheet by remember { mutableStateOf(false) }
                            var feedback by remember { mutableIntStateOf(0) }
                            var name by remember { mutableStateOf("门票") }
                            var value by remember { mutableStateOf("免费开放") }
                            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
                                Box(Modifier.widthIn(max = 360.dp).fillMaxHeight()) {
                                    WarmFormPage(screen, onBack = {}, bottomBar = { WarmRootBar(WarmRootDestination.trip, {}) }, actions = {
                                        WarmSuccessFeedback("已复制分享信息", feedback, Modifier.padding(vertical = 4.dp))
                                        WarmActionButton("显示复制反馈", {
                                            feedbackAt.set(SystemClock.uptimeMillis())
                                            feedback++
                                        }, Modifier.fillMaxWidth())
                                    }) {
                                        WarmActivityCard("08:30", null, "从酒店出发", "汉庭酒店（通州会议中心店）", {}, { sheet = true }, icon = WarmIcons.hotel)
                                        WarmTrafficSlot("步行 · 约12分钟", {}, icon = WarmIcons.walk)
                                        WarmCard(Modifier.onSizeChanged { heights += it.height }) {
                                            WarmInfoRow("地点", "亮马河国际风情水岸", icon = WarmIcons.place)
                                            if (expanded) Text("沿亮马河步道继续前往蓝色港湾。\n按原路线返回，保留当天安排。")
                                        }
                                        WarmActionButton("展开或折叠", { expanded = !expanded }, style = WarmActionStyle.tonal)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            WarmInput(name, { name = it }, "名称", Modifier.weight(78f), singleLine = true)
                                            WarmInput(value, { value = it }, "内容", Modifier.weight(190f), singleLine = true)
                                        }
                                    }
                                }
                            }
                            if (sheet) WarmSheet(onDismissRequest = { sheet = false }) {
                                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                    Text("亮马河漫步", style = MaterialTheme.typography.titleLarge)
                                    WarmSheetAction("查看详情", WarmIcons.place, {})
                                    HorizontalDivider()
                                    WarmSheetAction("编辑活动", WarmIcons.edit, {})
                                    HorizontalDivider()
                                    WarmSheetAction("在后面添加活动", WarmIcons.plus, {})
                                    HorizontalDivider()
                                    WarmActionButton("取消", { sheet = false }, Modifier.fillMaxWidth(), style = WarmActionStyle.text)
                                }
                            }
                        }
                    } }
                }
                await("Reference layout did not appear") { label(screen) != null && heights.isNotEmpty() }
                if (!reduced) {
                    val input = checkNotNull(find { it.isEditable && it.text?.toString() == "免费开放" })
                    tap(input)
                    await("Tapping the input did not focus it") { find { it.isEditable && it.isFocused } != null }
                    fun imeVisible() = ViewCompat.getRootWindowInsets(activity.window.decorView)
                        ?.isVisible(WindowInsetsCompat.Type.ime()) == true
                    await("The focused reference state needs the real keyboard", ::imeVisible)
                    capture("reference-components-default")
                    tap(checkNotNull(label(screen)))
                    await("Tapping blank header failed to clear focus") { find { it.isEditable && it.isFocused } == null }
                    await("The keyboard did not close after the blank tap") { !imeVisible() }
                    results.put(obj("id" to "U01-figma-input-focus-and-blank-blur", "passed" to true))
                    tap(checkNotNull(label("从酒店出发，更多")))
                    await("Warm sheet did not open") { label("亮马河漫步") != null && label("取消") != null }
                    instrumentation.waitForIdleSync()
                    capture("reference-sheet-default")
                    tap(checkNotNull(label("取消")))
                    await("Explicit sheet cancellation did not restore the form") {
                        label("取消") == null && label("从酒店出发，更多") != null
                    }
                    tap(checkNotNull(label("从酒店出发，更多")))
                    await("Warm sheet did not reopen") { label("取消") != null }
                    instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
                    await("System Back did not restore the form") {
                        label("取消") == null && label("展开或折叠") != null
                    }
                    results.put(obj("id" to "U01-figma-sheet-cancel-and-back", "passed" to true))
                }
                val collapsed = heights.last()
                heights.clear()
                tap(checkNotNull(label("展开或折叠")))
                await("Shared card did not expand") { (heights.lastOrNull() ?: collapsed) > collapsed }
                SystemClock.sleep(450)
                val expanded = heights.last()
                val expandFrames = heights.count { it in (collapsed + 1) until expanded }
                heights.clear()
                tap(checkNotNull(label("展开或折叠")))
                await("Shared card did not collapse") { heights.lastOrNull() == collapsed }
                val collapseFrames = heights.count { it in (collapsed + 1) until expanded }
                results.put(obj("id" to "U01-figma-height-motion-$reduced",
                    "passed" to (expanded > collapsed && if (reduced) expandFrames == 0 && collapseFrames == 0 else expandFrames > 0 && collapseFrames > 0),
                    "observed" to obj("collapsedPx" to collapsed, "expandedPx" to expanded,
                        "intermediateExpandFrames" to expandFrames, "intermediateCollapseFrames" to collapseFrames)))
                tap(checkNotNull(label("显示复制反馈")))
                await("Explicit feedback did not display") { label("已复制分享信息") != null }
                val start = feedbackAt.get()
                SystemClock.sleep((start + 2250 - SystemClock.uptimeMillis()).coerceAtLeast(0))
                val held = label("已复制分享信息") != null
                await("Feedback did not dismiss") { label("已复制分享信息") == null }
                val disappearedAt = SystemClock.uptimeMillis() - start
                results.put(obj("id" to "U01-figma-feedback-timing-$reduced",
                    "passed" to (held && disappearedAt >= if (reduced) 2480 else 2640),
                    "observed" to obj("at2250ms" to held, "dismissedByMs" to disappearedAt)))
            }
            val centerOffsets = AtomicLong()
            instrumentation.runOnMainSync {
                activity.setContent {
                    WarmTheme(DisplayPreferences()) {
                        val dp = LocalDensity.current.density
                        SideEffect { centerOffsets.set((20 * dp).toLong()) }
                        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)
                            .background(MaterialTheme.colorScheme.background)) {
                            WarmCenteredTopBar("搜索地点", onBack = {})
                            WarmCenteredTopBar("名字", onBack = {}, endSlotWidth = 88.dp) {
                                WarmActionButton("保存", {}, style = WarmActionStyle.text)
                            }
                        }
                    }
                }
            }
            await("Centered top bar variants did not appear") { label("搜索地点") != null && label("名字") != null }
            val search = Rect().also(checkNotNull(label("搜索地点"))::getBoundsInScreen)
            val name = Rect().also(checkNotNull(label("名字"))::getBoundsInScreen)
            val window = Rect().also(activity.window.decorView::getWindowVisibleDisplayFrame)
            val adjustedCenter = search.centerX() - name.centerX()
            results.put(obj("id" to "U01-figma-centered-title-slots",
                "passed" to (kotlin.math.abs(search.centerX() - window.centerX()) <= 2 &&
                    kotlin.math.abs(adjustedCenter - centerOffsets.get()) <= 2),
                "observed" to obj("searchCenterPx" to search.centerX(), "nameCenterPx" to name.centerX(),
                    "windowCenterPx" to window.centerX(), "nameOffsetPx" to adjustedCenter)))
        } finally {
            instrumentation.runOnMainSync { activity.finish() }
            automation.serviceInfo = automation.serviceInfo.apply { this.flags = flags }
        }
        return results
    }
}
