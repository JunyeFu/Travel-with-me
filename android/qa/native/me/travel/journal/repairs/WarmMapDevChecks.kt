package me.travel.journal.repairs

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Instrumentation
import android.content.Intent
import android.graphics.Rect
import android.os.SystemClock
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import me.travel.journal.MainActivity
import me.travel.journal.application.MapSelection
import me.travel.journal.application.NavigationActions
import me.travel.journal.data.CredentialStore
import me.travel.journal.data.DisplayPreferences
import me.travel.journal.data.PreferencesStore
import me.travel.journal.data.WorkspaceStore
import me.travel.journal.obj
import me.travel.journal.ui.itinerary.ActivityRef
import me.travel.journal.ui.map.AmapSdkSession
import me.travel.journal.ui.map.MapPage
import me.travel.journal.ui.theme.WarmTheme
import org.json.JSONArray

/** Exercises the actual map page with local marker buttons. Does not construct an AMap view. */
object WarmMapDevChecks {
    @JvmStatic fun run(instrumentation: Instrumentation): JSONArray {
        val context = instrumentation.targetContext
        val directory = File(context.cacheDir, "map-dev-ui")
        val workspace = WorkspaceStore(File(directory, "workspace.json"), File(directory, "restore.json")) {
            context.assets.open("beijing.json").bufferedReader().use { it.readText() }
        }
        val actions = NavigationActions(workspace, PreferencesStore(context))
        val credentials = CredentialStore(directory)
        val session = AmapSdkSession { error("Offline map QA must not access an SDK Key") }
        val initial = MapSelection("demo-trip-bj-may", "day-3")
        val selection = AtomicReference(initial)
        val detail = AtomicReference<ActivityRef?>()
        val routes = AtomicReference<Pair<String, String?>?>()
        val results = JSONArray()
        val automation = instrumentation.uiAutomation

        fun find(label: String): AccessibilityNodeInfo? {
            fun findIn(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
                if (node.isVisibleToUser && node.text?.toString() == label) return node
                return (0 until node.childCount).firstNotNullOfOrNull { node.getChild(it)?.let(::findIn) }
            }
            return automation.windows.firstNotNullOfOrNull { window ->
                window.root?.takeIf { it.packageName == context.packageName }?.let(::findIn)
            }
        }
        fun waitFor(predicate: () -> Boolean): Boolean {
            val until = SystemClock.uptimeMillis() + 6000
            while (!predicate()) {
                if (SystemClock.uptimeMillis() >= until) return false
                SystemClock.sleep(60)
            }
            return true
        }
        fun click(label: String): Boolean {
            if (!waitFor { find(label) != null }) return false
            val node = find(label) ?: return false
            val bounds = Rect().also(node::getBoundsInScreen)
            if (bounds.isEmpty) return false
            val down = SystemClock.uptimeMillis()
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, bounds.exactCenterX(),
                    bounds.exactCenterY(), 0).also { event ->
                    try { instrumentation.sendPointerSync(event) } finally { event.recycle() }
                }
            }
            instrumentation.waitForIdleSync()
            return true
        }
        fun record(id: String, passed: Boolean) { results.put(obj("id" to id, "passed" to passed, "source" to "offline fixture")) }

        val originalFlags = automation.serviceInfo.flags
        automation.serviceInfo = automation.serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
        val activity = instrumentation.startActivitySync(Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as ComponentActivity
        try {
            instrumentation.runOnMainSync {
                activity.setContent {
                    WarmTheme(DisplayPreferences()) {
                        var current by remember { mutableStateOf(initial) }
                        MapPage(activity, actions, session, credentials, current,
                            onSelectionChange = { selection.set(it); current = it }, onDetail = detail::set,
                            onCompleteCoordinates = {}, onSettings = {},
                            onRoutes = { trip, day -> routes.set(trip to day) }, onConfigureServices = {},
                            onSdkState = { error("Offline map QA must not publish an SDK result") },
                            offlineMap = { content, modifier, pick ->
                                Column(modifier.padding(8.dp)) {
                                    Text("离线地图测试")
                                    content.markers.distinctBy { it.coordinate }.forEach { marker ->
                                        TextButton(onClick = { pick(marker.eventId) }) { Text("标记：${marker.title}") }
                                    }
                                }
                            })
                    }
                }
            }
            record("N01-dev-no-key-or-consent", waitFor { find("离线地图测试") != null } &&
                find("同意并显示地图") == null && find("配置高德地图服务后显示地图") == null)
            val riverTapped = click("标记：亮马河漫步")
            val riverSelected = riverTapped &&
                waitFor { selection.get().eventId == "d3-e1" && find("亮马河漫步") != null }
            val detailClicked = riverSelected && click("详情")
            record("N01-dev-marker-detail-target", detailClicked &&
                waitFor { detail.get()?.let { it.tripId == initial.tripId && it.dayId == "day-3" && it.eventId == "d3-e1" } == true })
            results.getJSONObject(results.length() - 1).put("observation",
                obj("riverTapped" to riverTapped, "riverSelected" to riverSelected, "clicked" to detailClicked,
                    "selection" to selection.get().eventId, "event" to detail.get()?.eventId))
            record("N01-dev-shared-marker-uses-chosen-event", click("标记：蓝色港湾午餐") &&
                waitFor { find("选择活动") != null } && click("蓝色港湾晚餐") &&
                waitFor { selection.get().eventId == "d3-e4" })
            val dateTapped = waitFor { find("选择活动") == null } && click("Day 4")
            val dateChanged = dateTapped &&
                waitFor { selection.get() == initial.copy(dayId = "day-4") && find("标记：亮马河漫步") == null }
            val routeClicked = dateChanged && click("路线")
            record("N01-dev-date-route-keeps-day-id", routeClicked && waitFor { routes.get() == (initial.tripId to "day-4") })
            results.getJSONObject(results.length() - 1).put("observation",
                obj("dateTapped" to dateTapped, "dateChanged" to dateChanged, "clicked" to routeClicked,
                    "selection" to selection.get().dayId, "day" to routes.get()?.second))
        } finally {
            instrumentation.runOnMainSync { activity.finish() }
            automation.serviceInfo = automation.serviceInfo.apply { flags = originalFlags }
        }
        return results
    }
}
