package me.travel.journal.repairs

import android.app.Instrumentation
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.lifecycle.ViewModelProvider
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import me.travel.journal.*
import me.travel.journal.agent.*
import me.travel.journal.data.*
import me.travel.journal.services.AmapClient
import me.travel.journal.ui.explore.chat.*
import me.travel.journal.ui.navigation.JournalAgentHostModel
import me.travel.journal.ui.navigation.JournalAgentNativeHost
import me.travel.journal.ui.theme.WarmTheme
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject

/** Opt-in device fixture. Integration supplies a staged empty v6 workspace and preserves the original files. */
object WarmExploreReworkChecks {
    private const val PLACE_CONVERSATION = "A04 选点重验"
    private const val ORIGINAL_NAME = "对话里的图书馆"
    private const val ORIGINAL_CITY = "对话里的城市"
    private const val EDITED_NAME = "北京图书馆"
    private const val EDITED_CITY = "北京市"
    private const val CHOSEN = "北京图书馆北区"

    @JvmStatic fun seedUi(context: Context): JSONArray = runBlocking {
        val graph = graph(context)
        check(graph.workspace.snapshot()!!.getJSONArray("trips").length() == 0) { "A04 需要已隔离的空 v6 工作区" }
        val guide = "第一天去天坛，停留37分钟。第二天去景山公园。"
        val base = trip("A04 验收行程", "北京")
        val tripId = base.getString("id")
        val day = base.getJSONArray("days").getJSONObject(0)
        val dayId = day.getString("id")
        val eventId = uid()
        day.getJSONArray("events").put(obj("id" to eventId, "title" to "原活动"))
        check(graph.actions.adoptTrip(base).accepted)
        val baseline = graph.workspace.raw.value
        val exact = ConversationContext(tripId, dayId, eventId)

        suspend fun launch(name: String, tool: String, args: JSONObject, target: ConversationContext = ConversationContext.Global): AgentSystemRequest {
            val id = graph.conversationActions.create(name, target).entityId!!
            val run = graph.agent.runTool(id, tool, args, target)
            check(run.accepted) { run.message }
            until { graph.agent.systemRequests.value.any { it.conversationId == id && it.runId == run.entityId } }
            return graph.agent.systemRequests.value.single { it.conversationId == id && it.runId == run.entityId }
        }
        val draftRequest = launch("A04 草稿重验", "extractGuide", obj("guide" to guide, "city" to "北京"))
        val guideJson = obj("title_suggestion" to "A04 两日草稿", "city" to "北京", "events" to JSONArray()
            .put(obj("day" to 1, "place_name" to "天坛", "source_quote" to "第一天去天坛，停留37分钟。",
                "time_facts" to obj("duration" to obj("min" to 37, "max" to 37))))
            .put(obj("day" to 2, "place_name" to "景山公园", "source_quote" to "第二天去景山公园。")))
        check(graph.agent.claimSystemRequest(draftRequest).status == MutationStatus.applied)
        check(graph.agent.resume(draftRequest, "", AgentNativeResult.GuideExtracted(guideJson.toString())).accepted)
        until { graph.agent.state.value[draftRequest.conversationId]?.phase == AgentPhase.completed }
        val draftCard = conversation(graph, draftRequest.conversationId).cards.single { it.runId == draftRequest.runId }
        val draft = JSONObject(graph.toolRegistry.resolveCardAction(draftCard, "preview-trip-draft")!!.draftJson!!)

        val place = launch(PLACE_CONVERSATION, "requestPlaceBinding", obj("tripId" to tripId, "dayId" to dayId, "eventId" to eventId,
            "name" to ORIGINAL_NAME, "city" to ORIGINAL_CITY), exact)
        val pngId = graph.conversationActions.create("A04 长图重验", exact).entityId!!
        val png = graph.agent.runTool(pngId, "renderLongImage", obj("tripId" to tripId, "dayId" to dayId,
            "notes" to false, "transport" to false, "unscheduled" to false), exact)
        check(png.accepted) { png.message }
        until { graph.agent.state.value[pngId]?.phase in setOf(AgentPhase.completed, AgentPhase.failed) }
        val pngCard = conversation(graph, pngId).cards.single { it.runId == png.entityId }
        check(graph.toolRegistry.resolveCardAction(pngCard, "preview-artifact")?.artifact?.mimeType == "image/png")

        val handoffs = JSONArray()
        suspend fun seedHandoff(name: String, tool: String, args: JSONObject, target: ConversationContext = ConversationContext.Global) {
            val request = launch(name, tool, args, target)
            handoffs.put(obj("conversation" to name, "conversationId" to request.conversationId,
                "runId" to request.runId, "callId" to request.toolCallId, "effectId" to request.effectId))
        }
        seedHandoff("A04 连接测试", "testConnection", obj("provider" to "AMapWeb"))
        seedHandoff("A04 连接取消", "testConnection", obj("provider" to "AMapWeb"))
        seedHandoff("A04 SDK 初始化", "testConnection", obj("provider" to "AMapSdk"))
        seedHandoff("A04 导入工作区", "manageWorkspace", obj("operation" to "importJson"), exact)
        seedHandoff("A04 导入取消", "manageWorkspace", obj("operation" to "importJson"))
        seedHandoff("A04 导入失败", "manageWorkspace", obj("operation" to "importJson"))

        val directory = File(context.filesDir, "qa-explore-rework").apply { mkdirs() }
        val cover = File(directory, "A04-cover.png")
        val bitmap = Bitmap.createBitmap(400, 280, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            val paint = Paint().apply { color = 0xffeea126.toInt() }
            canvas.drawColor(0xff338ba4.toInt())
            canvas.drawRect(0f, 0f, 105f, 280f, paint)
            cover.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally { bitmap.recycle() }
        check(graph.conversationActions.select(draftRequest.conversationId).accepted)
        JSONArray().put(result("A04-rework-real-root-seed", graph.workspace.raw.value == baseline, obj(
            "baseTripId" to tripId, "baseDayId" to dayId, "baseEventId" to eventId,
            "draftConversationId" to draftRequest.conversationId, "draftId" to draft.getString("id"),
            "placeConversationId" to place.conversationId, "pngConversationId" to pngId, "pngCard" to JSONObject(pngCard.dataJson),
            "coverSource" to "files/qa-explore-rework/${cover.name}", "handoffs" to handoffs,
        )))
    }

    /** Each successful replacement closes other active runs, so seed the next operation only after that result. */
    @JvmStatic fun seedNextRestore(context: Context, operation: String): JSONArray = runBlocking {
        val graph = graph(context)
        val title = when (operation) {
            "restoreCore" -> "A04 恢复核心"
            "fullRestore" -> "A04 恢复完整"
            "recoverFull" -> "A04 恢复完整点"
            else -> error("Unsupported A04 restore fixture")
        }
        val target = ConversationContext.Global
        val id = graph.conversationActions.create(title, target).entityId!!
        val run = graph.agent.runTool(id, "manageWorkspace", obj("operation" to operation), target)
        check(run.accepted) { run.message }
        until { graph.agent.systemRequests.value.any { it.conversationId == id && it.runId == run.entityId } }
        val request = graph.agent.systemRequests.value.single { it.conversationId == id && it.runId == run.entityId }
        JSONArray().put(result("A04-rework-restore-seed", request.kind == AgentSystemKind.workspace, obj(
            "conversation" to title, "conversationId" to request.conversationId, "runId" to request.runId,
            "callId" to request.toolCallId, "effectId" to request.effectId, "operation" to operation,
        )))
    }

    /** Uses the production Chat/Native host with an Amap HTTP fixture on the existing device. */
    @JvmStatic fun placeUi(instrumentation: Instrumentation): JSONArray = runBlocking {
        val context = instrumentation.targetContext
        val graph = graph(context)
        val owner = graph.conversations.state.value!!.conversations.single { it.name == PLACE_CONVERSATION }
        check(graph.conversationActions.select(owner.id).accepted)
        val request = graph.agent.systemRequests.value.single { it.conversationId == owner.id && it.kind == AgentSystemKind.place }
        val args = JSONObject(request.payloadJson)
        val core = graph.workspace.raw.value
        val traffic = CopyOnWriteArrayList<Pair<String, String>>()
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val url = chain.request().url
            val body = when (url.encodedPath) {
                "/v3/assistant/inputtips" -> {
                    traffic.add(url.queryParameter("keywords").orEmpty() to url.queryParameter("city").orEmpty())
                    """{"status":"1","tips":[{"id":"a04-poi","name":"$CHOSEN","address":"北区入口","location":"116.72,39.91"}]}"""
                }
                "/v3/place/detail" -> {
                    traffic.add("detail" to url.queryParameter("id").orEmpty())
                    """{"status":"1","pois":[{"id":"a04-poi","name":"$CHOSEN","address":"北区入口","cityname":"北京市","location":"116.72,39.91"}]}"""
                }
                else -> error("Unexpected controlled place request")
            }
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("controlled")
                .body(body.toResponseBody("application/json".toMediaType())).build()
        }.build()
        val client = AmapClient({ "synthetic-place-transport" }, http)
        val activity = instrumentation.startActivitySync(Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as ComponentActivity
        val ui = DeviceUi(instrumentation)
        try {
            instrumentation.runOnMainSync {
                val models = ViewModelProvider(activity)
                val chat = models["a04-place-chat", ExploreViewModel::class.java]
                val host = models["a04-place-host", JournalAgentHostModel::class.java]
                activity.setContent {
                    var opened by remember { mutableStateOf<AgentSystemRequest?>(null) }
                    WarmTheme(DisplayPreferences(fontScale = 1.3f, cardWidthRatio = .88f)) {
                        val native = opened
                        if (native == null) ExploreChatPage(chat, graph.conversationActions, graph.agent, graph.toolRegistry,
                            graph.profiles, graph.preferences, graph.media, graph.assets, graph.workspace, graph.dayPlanService,
                            onHistory = {}, onSettings = {}, onCardTarget = {}, onNativeRequest = { opened = it },
                            onImeVisible = {}, workspaceBusy = false)
                        else ExploreNativeHost(activity, chat, native, graph.toolRegistry, graph.media, graph.deepSeek, "", false,
                            onClose = { opened = null }, assets = graph.assets) { req, receipt, claim, stop ->
                            JournalAgentNativeHost(activity, graph, host, req, receipt, claim, stop, { opened = null }, {}, client)
                        }
                    }
                }
            }
            ui.click("选择地点")
            ui.setText(ORIGINAL_NAME, EDITED_NAME)
            ui.setText(ORIGINAL_CITY, EDITED_CITY)
            ui.click("搜索地点")
            ui.find(CHOSEN, reveal = true)
            check(graph.workspace.raw.value == core)
            ui.click("选择此地点")
            ui.find("地点已绑定")
            ui.find(CHOSEN, reveal = true)
            val saved = conversation(graph, owner.id)
            val card = saved.cards.single { it.id == "${request.runId}:${request.toolCallId}" }
            val data = JSONObject(card.dataJson).getJSONObject("data")
            val trip = objects(graph.workspace.snapshot()!!.getJSONArray("trips")).single { it.getString("id") == args.getString("tripId") }
            val event = objects(objects(trip.getJSONArray("days")).single { it.getString("id") == args.getString("dayId") }
                .getJSONArray("events")).single { it.getString("id") == args.getString("eventId") }
            val location = trip.getJSONObject("locations").getJSONObject(event.getString("locationId"))
            val matched = location.getString("poiId") == "a04-poi"
            JSONArray().put(result("A04-rework-place-real-ui", traffic.toList() == listOf(EDITED_NAME to EDITED_CITY, "detail" to "a04-poi") &&
                card.state == "applied" && data.getString("placeName") == CHOSEN && matched,
                obj("request" to request.effectId, "actualPlace" to data.getString("placeName"), "matchedOriginalEvent" to matched,
                    "controlledCalls" to traffic.size, "initialName" to ORIGINAL_NAME, "initialCity" to ORIGINAL_CITY,
                    "editedName" to EDITED_NAME, "editedCity" to EDITED_CITY)))
        } finally {
            instrumentation.runOnMainSync { activity.finish() }
            http.connectionPool.evictAll()
        }
    }

    private class DeviceUi(private val instrumentation: Instrumentation) {
        suspend fun find(label: String, reveal: Boolean = false, matches: (AccessibilityNodeInfo) -> Boolean = { true }): AccessibilityNodeInfo = withTimeout(10_000) {
            fun visit(node: AccessibilityNodeInfo, match: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
                if (node.isVisibleToUser && match(node)) return node
                for (i in 0 until node.childCount) node.getChild(i)?.let { visit(it, match)?.let { found -> return found } }
                return null
            }
            var attempts = 0
            while (true) {
                val root = instrumentation.uiAutomation.rootInActiveWindow
                val found = root?.let { visit(it) { n -> (n.text?.toString() == label || n.contentDescription?.toString() == label) && matches(n) } }
                if (found != null) return@withTimeout found
                if (reveal && attempts in 8..40 && attempts % 4 == 0) root?.let { visit(it) { n -> n.isScrollable } }
                    ?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                attempts++
                delay(80)
            }
            error("UI control missing")
        }
        suspend fun click(label: String) {
            fun button(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
                var candidate: AccessibilityNodeInfo? = node
                while (candidate != null && !candidate.isClickable) candidate = candidate.parent
                return candidate
            }
            val labelNode = find(label, reveal = true) { button(it)?.isEnabled == true }
            val control = button(labelNode)
            check(control?.isEnabled == true && control.performAction(AccessibilityNodeInfo.ACTION_CLICK)) { "Cannot click $label" }
        }
        suspend fun setText(from: String, to: String) {
            check(find(from) { it.isEditable }.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, to)
            })) { "Cannot edit $from" }
            find(to) { it.isEditable }
        }
    }

    private suspend fun graph(context: Context): JournalModel {
        val application = context.applicationContext as JournalApplication
        until { application.startupRecovery.value?.ready == true }
        return application.journalModel
    }
    private fun conversation(graph: JournalModel, id: String) = graph.conversations.state.value!!.conversations.single { it.id == id }
    private suspend fun until(ready: () -> Boolean) = withTimeout(12_000) { while (!ready()) delay(20) }
    private fun result(id: String, passed: Boolean, actual: JSONObject) = obj("id" to id, "passed" to passed, "actual" to actual)
}
