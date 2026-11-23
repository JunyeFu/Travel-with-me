package me.travel.journal.repairs

import android.app.Application
import android.app.Instrumentation
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.net.Uri
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import me.travel.journal.*
import me.travel.journal.agent.*
import me.travel.journal.application.*
import me.travel.journal.data.*
import me.travel.journal.platform.*
import me.travel.journal.services.*
import me.travel.journal.services.deepseek.*
import me.travel.journal.ui.itinerary.ActivityRef
import me.travel.journal.ui.map.*
import me.travel.journal.ui.theme.WarmTheme
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject

/** Q01 only: real manual operations versus registered operations on the same private synthetic seed. */
object WarmCapabilityParityChecks {
    private val target = ConversationContext("trip")
    private fun seed(): String {
        val locations = JSONObject()
        listOf("s", "a", "b", "e").forEachIndexed { index, id ->
            locations.put(id, obj("name" to id, "addr" to ("合成地址" + id), "city" to "测试城",
                "resolved" to true, "lnglat" to JSONArray(listOf(116.0 + index * .01, 40.0))))
        }
        val day = obj("id" to "day", "title" to "第一天",
            "events" to JSONArray(listOf("a", "b").map { obj("id" to it, "title" to it, "locationId" to it,
                "note" to "原备注", "visit" to obj("min" to 10, "max" to 20)) }),
            "plan" to obj("start" to obj("locationId" to "s", "minute" to 480), "end" to obj("locationId" to "e", "minute" to 1080)))
        val trip = obj("id" to "trip", "title" to "同权合成行程", "city" to "测试城", "locations" to locations,
            "days" to JSONArray().put(day).put(obj("id" to "day2", "title" to "第二天", "events" to JSONArray())), "unscheduled" to JSONArray())
        syncDayPlan(trip, day)
        return export(obj("trips" to JSONArray().put(trip).put(obj("id" to "other", "title" to "保留行程", "city" to "测试城",
            "locations" to JSONObject(), "days" to JSONArray().put(obj("id" to "other-day", "title" to "另一天", "events" to JSONArray())),
            "unscheduled" to JSONArray())), "activeTripId" to "trip"))
    }
    private data class Receipt(val json: JSONObject, val request: AgentSystemRequest?, val state: ConversationToolState) {
        val data get() = json.optJSONObject("data") ?: JSONObject()
        val passed get() = state == ConversationToolState.completed
    }
    private class Graph(val app: Context, initial: String = seed()) {
        val root = File(app.filesDir, "qa-q01/" + uid()).apply { mkdirs() }
        val store = WorkspaceStore(File(root, "workspace.json"), File(root, "restore.json")) { initial }
        val assets = AssetStore(root)
        val presentation = PresentationStore(root, assets)
        val workspace = WorkspaceActions(store, presentation)
        val conversations = ConversationActions(ConversationStore(root), store)
        val conversationId = conversations.create("Q01独立同权", target).entityId!!
        val dayPlan = DayPlanActions(store)
        val assessment = DayPlanService(store)
        val imports = ImportActions(workspace)
        val artifacts = ArtifactActions(app, store, presentation)
        val profiles = ProfileStore(root, assets)
        val profileActions = ProfileActions(profiles)
        val credentials = CredentialStore(root)
        private val preferenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val preferences = PreferencesStore(PreferenceDataStoreFactory.create(scope = preferenceScope) { File(root, "settings.preferences_pb") })
        val media = MediaActions(root, assets, workspace, presentation, profiles)
        val navigation = NavigationActions(store, preferences)
        val routes = DayRouteActions(store)
        val journeys = DayJourneyActions(store, routes, DayJourneyStore(root))
        val backup = BackupActions(root, store, presentation)
        val registry = ToolRegistry(workspace, presentation, conversations, dayPlan, assessment, imports, artifacts,
            media, profileActions, preferences, credentials, navigation, routes, journeys)
        val observedRequests = CopyOnWriteArrayList<Request>()
        val responses = java.util.ArrayDeque<String>()
        @Volatile var response = ""
        @Volatile var holdRequest = false
        val http = OkHttpClient.Builder().retryOnConnectionFailure(false).addInterceptor { chain ->
            observedRequests.add(chain.request())
            while (holdRequest && !chain.call().isCanceled()) Thread.sleep(5)
            if (chain.call().isCanceled()) throw IOException("Q01 controlled cancellation")
            val next = synchronized(responses) { responses.pollFirst() } ?: response
            require(next.isNotBlank()) { "Q01 unexpected model request" }
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("Q01 synthetic provider input")
                .body(next.toResponseBody("text/event-stream".toMediaType())).build()
        }.build()
        val client = DeepSeekClient(credentials, http)
        val runner = AgentRunner(conversations, workspace, assessment, media, credentials, client, registry)
        fun conversation() = conversations.store.state.value!!.conversations.first { it.id == conversationId }
        fun core() = store.snapshot()!!
        fun trip(id: String = "trip") = objects(core().getJSONArray("trips")).first { it.getString("id") == id }
        suspend fun call(name: String, args: JSONObject = JSONObject()): Receipt {
            val started = runner.runTool(conversationId, name, args, requireNotNull(conversation().target))
            check(started.accepted) { "Q01 " + name + ": " + started.message }
            return receipt(requireNotNull(started.entityId))
        }
        suspend fun finish(request: AgentSystemRequest, native: AgentNativeResult, claim: Boolean = false): Receipt {
            if (claim) check(runner.claimSystemRequest(request).status == MutationStatus.applied)
            runner.resume(request, "", native)
            return receipt(request.runId)
        }
        suspend fun receipt(runId: String): Receipt {
            await { runner.state.value[conversationId]?.let { it.runId == runId && it.phase in setOf(
                AgentPhase.completed, AgentPhase.failed, AgentPhase.cancelled, AgentPhase.waiting_user, AgentPhase.needs_verification) } == true }
            val c = conversation()
            val tool = c.tools.last { it.runId == runId }
            return Receipt(JSONObject(requireNotNull(tool.result)), runner.systemRequests.value.firstOrNull { it.runId == runId }, tool.state)
        }
        suspend fun close() { runner.cancelAllAndJoin(); preferenceScope.cancel(); http.dispatcher.executorService.shutdown() }
        suspend fun persistedDisplay(): DisplayPreferences {
            preferenceScope.cancel()
            preferenceScope.coroutineContext[Job]!!.join()
            val readingScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            return try {
                PreferencesStore(PreferenceDataStoreFactory.create(scope = readingScope) { File(root, "settings.preferences_pb") }).display.first()
            } finally { readingScope.cancel(); readingScope.coroutineContext[Job]!!.join() }
        }
    }
    private class Pairing(app: Context) {
        val manual = Graph(app)
        val tool = Graph(app)
        /** Only IDs returned by a known creation or the two actual draft structures are paired. */
        private val ids = mutableMapOf<String, String>()
        val observations = JSONArray()
        fun bind(manual: String, tool: String) {
            check(tool !in ids || ids[tool] == manual)
            check(ids.none { (key, value) -> value == manual && key != tool })
            ids[tool] = manual
        }
        fun bindDraft(a: JSONObject, b: JSONObject) {
            bind(a.getString("id"), b.getString("id"))
            val ad = objects(a.getJSONArray("days")); val bd = objects(b.getJSONArray("days"))
            check(ad.size == bd.size)
            ad.zip(bd).forEach { (x, y) -> bind(x.getString("id"), y.getString("id")) }
            val al = a.getJSONObject("locations").keys().asSequence().toList()
            val bl = b.getJSONObject("locations").keys().asSequence().toList()
            check(al.size == bl.size)
            al.zip(bl).forEach { (x, y) -> bind(x, y) }
            val ae = ImportActions.allEvents(a); val be = ImportActions.allEvents(b)
            check(ae.size == be.size)
            ae.zip(be).forEach { (x, y) -> bind(x.getString("id"), y.getString("id")) }
        }
        private fun paired(value: Any?): Any? = when (value) {
            is JSONObject -> JSONObject().also { out -> value.keys().asSequence().forEach { key -> out.put(ids[key] ?: key, paired(value.get(key))) } }
            is JSONArray -> JSONArray((0 until value.length()).map { paired(value.get(it)) })
            is String -> ids[value] ?: value
            else -> value
        }
        fun same(a: Any?, b: Any?): Boolean {
            val equal = semantic(a) == semantic(paired(b))
            observations.put(obj("manual" to a, "registered" to b, "sameWithReturnedIdPairs" to equal))
            return equal
        }
        fun evidence() = obj("observations" to observations, "returnedIdPairs" to JSONObject(ids as Map<*, *>))
        fun sameCore() = same(manual.core(), tool.core())
        suspend fun close() { manual.close(); tool.close() }
    }
    private fun semantic(value: Any?): String = when (value) {
        null, JSONObject.NULL -> "null"
        is JSONObject -> value.keys().asSequence().toList().sorted().joinToString(prefix = "{", postfix = "}") { JSONObject.quote(it) + ":" + semantic(value.get(it)) }
        is JSONArray -> (0 until value.length()).joinToString(prefix = "[", postfix = "]") { semantic(value.get(it)) }
        is Number -> value.toDouble().toString()
        else -> JSONObject.quote(value.toString())
    }
    private suspend fun await(predicate: () -> Boolean) = withTimeout(8000) { while (!predicate()) delay(5) }
    private fun eventArgs(event: String = "a", day: String = "day") = obj("tripId" to "trip", "dayId" to day, "eventId" to event)
    private fun legArgs() = obj("tripId" to "trip", "dayId" to "day", "from" to "start", "to" to "a")
    private fun bitmap(app: Context, ref: ArtifactRef): Bitmap = app.contentResolver.openInputStream(Uri.parse(ref.contentUri)).use { requireNotNull(BitmapFactory.decodeStream(it)) }
    private fun artifact(result: Receipt): ArtifactRef = result.data.getJSONObject("artifact").let {
        ArtifactRef(it.getString("localId"), it.getString("contentUri"), it.getString("mimeType"), it.getString("displayName"))
    }
    private fun sourceImage(root: File): File = File(root, "synthetic.png").also { file ->
        val image = Bitmap.createBitmap(180, 100, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.rgb(180, 90, 60)) }
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }; image.recycle()
    }
    private fun applyPhoto(g: Graph, session: String): String {
        check(g.media.markPickerLaunched(session).accepted)
        check(g.media.acceptPickedPhoto(session, g.app.contentResolver, Uri.fromFile(sourceImage(g.root))).accepted)
        check(g.media.previewCrop(session).accepted)
        val actual = g.media.applyCrop(session)
        check(actual is MediaApplyResult.Applied)
        return requireNotNull(g.media.current(session)?.resultAssetId)
    }
    private fun sameAssets(a: Graph, idA: String, b: Graph, idB: String): Boolean {
        val first = BitmapFactory.decodeFile(a.assets.file(idA).path)
        val second = BitmapFactory.decodeFile(b.assets.file(idB).path)
        return try { first != null && second != null && first.sameAs(second) } finally { first?.recycle(); second?.recycle() }
    }
    private fun body(content: String) = "data: " + obj("choices" to JSONArray().put(obj("index" to 0, "delta" to obj("content" to content)))).toString() +
        "\n\ndata: " + obj("choices" to JSONArray().put(obj("index" to 0, "delta" to JSONObject(), "finish_reason" to "stop"))).toString() + "\n\ndata: [DONE]\n\n"

    /** The changed draft branch, using the same guide facts, source photo and choices on both paths. */
    @JvmStatic fun runDraftRework(app: Context): JSONArray = runBlocking {
        val p = Pairing(app)
        try {
            val manual = p.manual
            val agent = p.tool
            val source = "第一天去天坛，停留37分钟。第二天去景山公园。"
            val input = obj("title_suggestion" to "两日草稿", "events" to JSONArray().put(
                obj("place_name" to "天坛", "source_quote" to "第一天去天坛，停留37分钟。", "day" to 1,
                    "time_facts" to obj("duration" to obj("min" to 37, "max" to 37)))).put(
                obj("place_name" to "景山公园", "source_quote" to "第二天去景山公园。", "day" to 2)))
            val originalFormal = manual.core().toString()
            check(agent.core().toString() == originalFormal)
            val manualDraft = ImportActions.guideCandidate(input, source, "北京")
            val extraction = requireNotNull(agent.call("extractGuide", obj("guide" to source, "city" to "北京")).request)
            val prepared = agent.finish(extraction, AgentNativeResult.GuideExtracted(input.toString()), claim = true)
            val originalCard = agent.conversation().cards.single()
            val agentDraft = prepared.data.getJSONObject("draft")
            p.bindDraft(manualDraft, agentDraft)
            val sameStart = p.same(manualDraft, agentDraft)
            val draftIdA = manualDraft.getString("id")
            val draftIdB = agentDraft.getString("id")
            val eventA = ImportActions.allEvents(manualDraft).last().getString("id")
            val eventB = ImportActions.allEvents(agentDraft).last().getString("id")
            ImportActions.resizeDays(manualDraft, 3)
            val resized = agent.call("resizeTripDraft", obj("draftId" to draftIdB, "days" to 3)).data.getJSONObject("draft")
            fun third(draft: JSONObject) = draft.getJSONArray("days").getJSONObject(2)
            val dayA = third(manualDraft).getString("id")
            val dayB = third(resized).getString("id")
            p.bind(dayA, dayB)
            val sameResize = p.same(manualDraft, resized)
            ImportActions.moveDraftEvent(manualDraft, eventA, null)
            val unscheduled = agent.call("moveTripDraftEvent", obj("draftId" to draftIdB, "eventId" to eventB, "targetDayId" to ""))
            val sameUnscheduled = p.same(manualDraft, unscheduled.data.getJSONObject("draft"))
            ImportActions.moveDraftEvent(manualDraft, eventA, dayA)
            val moved = agent.call("moveTripDraftEvent", obj("draftId" to draftIdB, "eventId" to eventB, "targetDayId" to dayB))
            val sameMove = p.same(manualDraft, moved.data.getJSONObject("draft"))

            val image = File(manual.root, "paired-draft-cover.png")
            val bitmap = Bitmap.createBitmap(360, 240, Bitmap.Config.ARGB_8888)
            try {
                bitmap.eraseColor(0xff93563a.toInt())
                val paint = android.graphics.Paint().apply { color = 0xff153047.toInt() }
                android.graphics.Canvas(bitmap).drawRect(0f, 0f, 144f, 240f, paint)
                image.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally { bitmap.recycle() }
            val sourceUri = Uri.fromFile(image)
            val aSession = manual.media.beginPhotoSelection(MediaTarget.DraftCover(draftIdA), "library").request.id
            val photo = requireNotNull(agent.call("requestDraftCoverPhoto", obj("draftId" to draftIdB)).request)
            check(agent.runner.claimSystemRequest(photo).status == MutationStatus.applied)
            fun crop(g: Graph, session: String): MediaApplyResult.Prepared {
                check(g.media.markPickerLaunched(session).accepted)
                check(g.media.acceptPickedPhoto(session, app.contentResolver, sourceUri).accepted)
                check(g.media.updateCrop(session, CropTransform(quarterTurns = 1)).accepted)
                check(g.media.previewCrop(session).accepted)
                return g.media.applyCrop(session) as MediaApplyResult.Prepared
            }
            val first = crop(manual, aSession)
            val second = crop(agent, requireNotNull(photo.sessionId))
            check(agent.finish(photo, AgentNativeResult.Completed).data.getString("coverAssetId") == second.assetId)
            val sameCrop = sameAssets(manual, first.assetId, agent, second.assetId)
            val dimensions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(agent.assets.file(second.assetId).path, dimensions)
            val confirm = requireNotNull(agent.call("adoptTripDraft", obj("draftId" to draftIdB)).request)
            val shown = agent.registry.tripDraftDetailsFor(confirm)
            val samePreview = p.same(manualDraft, shown.draft) && shown.coverAssetId == second.assetId
            val cancelled = agent.finish(confirm, AgentNativeResult.Cancelled)
            val uncommitted = cancelled.state == ConversationToolState.cancelled &&
                manual.core().toString() == originalFormal && agent.core().toString() == originalFormal &&
                manual.presentation.cover(draftIdA) == null && agent.presentation.cover(draftIdB) == null &&
                agent.registry.resolveCardAction(originalCard, "preview-trip-draft")?.draftCoverAssetId == second.assetId

            val selectedA = ImportActions.allEvents(manualDraft).first().getString("id")
            val selectedB = ImportActions.allEvents(shown.draft).first().getString("id")
            val formalA = manual.imports.adopt(manualDraft.toString(), setOf(selectedA))
            check(formalA.entityId == draftIdA && manual.workspace.setCover(draftIdA, first.assetId).accepted)
            val retry = requireNotNull(agent.call("adoptTripDraft", obj("draftId" to draftIdB)).request)
            val formalB = agent.finish(retry, AgentNativeResult.TripDraftAccepted(setOf(selectedB)))
            val firstDay = ImportActions.allEvents(agent.trip(draftIdB)).first()
            val lastDay = third(agent.trip(draftIdB)).getJSONArray("events").getJSONObject(0)
            val actualLinks = formalB.passed && formalB.data.getString("adoptedDraftId") == draftIdB &&
                formalB.data.getString("tripId") == draftIdB && formalB.data.getString("coverAssetId") == second.assetId &&
                manual.presentation.cover(draftIdA) == first.assetId && agent.presentation.cover(draftIdB) == second.assetId
            val sameSaved = p.sameCore()
            val passed = sameStart && sameResize && sameUnscheduled && sameMove && samePreview && uncommitted && sameCrop &&
                dimensions.outWidth > 0 && dimensions.outWidth * 7 == dimensions.outHeight * 18 &&
                actualLinks && sameSaved && firstDay.getJSONObject("visit").getInt("min") == 37 &&
                lastDay.getString("id") == eventB && !lastDay.has("visit") &&
                first.request.target == MediaTarget.DraftCover(draftIdA) && second.request.target == MediaTarget.DraftCover(draftIdB)
            JSONArray().put(obj("id" to "Q01-rework-F01-F11-F16-paired-draft-cover-and-adoption", "passed" to passed,
                "actual" to obj("sameInitialDraft" to sameStart, "sameAfterResize" to sameResize,
                    "sameWhileUnscheduled" to sameUnscheduled, "sameAfterMove" to sameMove, "samePreview" to samePreview,
                    "formalUnchangedThroughCancel" to uncommitted, "sameRotatedCoverPixels" to sameCrop,
                    "coverWidth" to dimensions.outWidth, "coverHeight" to dimensions.outHeight, "sameAdoptedCore" to sameSaved,
                    "adoptedIdsAndCoverReferencesMatch" to actualLinks, "referencePairs" to p.evidence().getJSONObject("returnedIdPairs"),
                    "manualDraftId" to draftIdA, "agentDraftId" to draftIdB, "finalDayCount" to resized.getJSONArray("days").length(),
                    "durationMinutesAdopted" to firstDay.getJSONObject("visit").getInt("min"), "thirdDayEvent" to lastDay.title())))
        } finally { p.close() }
    }

    @JvmStatic fun run(app: Context): JSONArray = runRows(app, verifiedRouteOnly = false)

    @JvmStatic fun runVerifiedRoute(app: Context): JSONArray = runRows(app, verifiedRouteOnly = true)

    private fun runRows(app: Context, verifiedRouteOnly: Boolean): JSONArray = runBlocking {
        val results = JSONArray()
        suspend fun row(id: String, expected: String, block: suspend (Pairing) -> Boolean) {
            val p = Pairing(app)
            try {
                val passed = block(p)
                results.put(obj("id" to id, "passed" to passed, "expected" to expected,
                    "actual" to p.evidence()))
            } catch (error: Exception) {
                if (error is CancellationException && error !is TimeoutCancellationException) throw error
                results.put(obj("id" to id, "passed" to false, "expected" to expected,
                    "actual" to (error.javaClass.simpleName + ": " + error.message)))
            } finally { p.close() }
        }
        // Per-feature executions follow below. No pre-recorded result is consumed as a pass.
        if (verifiedRouteOnly) {
            verifiedRouteCases(::row)
        } else {
            cases(app, ::row)
            boundaries(::row)
        }
        results
    }

    private suspend fun cases(app: Context, row: suspend (String, String, suspend (Pairing) -> Boolean) -> Unit) {
        row("Q01-F01", "新建/修改/选择行程语义一致，实际返回ID保持正式引用") { p ->
            val a = p.manual.imports.create(" 新行程 ", " 新城市 ", 2)
            val b = p.tool.call("createTrip", obj("name" to " 新行程 ", "city" to " 新城市 ", "days" to 2))
            val aid = requireNotNull(a.entityId); val bid = b.data.getString("tripId")
            p.bindDraft(p.manual.trip(aid), p.tool.trip(bid))
            p.manual.workspace.updateTrip(aid, "改名", "另一城市")
            check(p.tool.conversations.selectTarget(p.tool.conversationId, ConversationContext(bid)).accepted)
            p.tool.call("updateTrip", obj("tripId" to bid, "title" to "改名", "city" to "另一城市"))
            p.manual.workspace.selectTrip(aid); p.tool.call("selectTrip", obj("tripId" to bid))
            a.accepted && b.passed && p.sameCore()
        }
        row("Q01-F02", "删除取消不写；明确确认删除同一目标且保留其他行程") { p ->
            val before = p.tool.core().toString()
            val cancelled = p.tool.call("deleteTrip", obj("tripId" to "trip")).request!!
            p.tool.finish(cancelled, AgentNativeResult.Cancelled)
            check(before == p.tool.core().toString())
            val pending = p.tool.call("deleteTrip", obj("tripId" to "trip")).request!!
            val a = p.manual.workspace.deleteTrip("trip")
            val b = p.tool.finish(pending, AgentNativeResult.Confirmed)
            a.accepted && b.passed && p.sameCore() && objects(p.tool.core().getJSONArray("trips")).single().getString("id") == "other"
        }
        row("Q01-F03", "日期新增/改名/移除同权，删除日活动按共享方法转未排期") { p ->
            val a = p.manual.workspace.addDay("trip", "新增日")
            val b = p.tool.call("addDay", obj("tripId" to "trip", "title" to "新增日"))
            val aid = requireNotNull(a.entityId); val bid = b.data.getString("entityId"); p.bind(aid, bid)
            p.manual.workspace.updateDay("trip", aid, "日程三"); p.tool.call("updateDay", obj("tripId" to "trip", "dayId" to bid, "title" to "日程三"))
            p.manual.workspace.removeDay("trip", "day")
            p.tool.finish(p.tool.call("removeDay", obj("tripId" to "trip", "dayId" to "day")).request!!, AgentNativeResult.Confirmed)
            p.sameCore() && p.tool.trip().getJSONArray("unscheduled").length() == 2
        }
        row("Q01-F04", "活动真实字段/插入锚点/跨日排序/移除及引用保持一致") { p ->
            val fields = obj("title" to "新增活动", "note" to "保留说明", "visit" to obj("min" to 15, "max" to 25))
            val a = p.manual.workspace.saveEvent("trip", EventEdit("day", null, fields, insertAfterEventId = "a"))
            val b = p.tool.call("addEvent", obj("tripId" to "trip", "dayId" to "day", "fields" to fields, "afterEventId" to "a"))
            val aid = requireNotNull(a.entityId); val bid = b.data.getString("entityId"); p.bind(aid, bid)
            val inserted = p.sameCore()
            p.manual.workspace.moveEvent("trip", "day", aid, "day2", 0)
            p.tool.call("moveEvent", eventArgs(bid).put("targetDayId", "day2").put("index", 0))
            val moved = p.sameCore()
            p.manual.workspace.removeEvent("trip", "day2", aid)
            p.tool.finish(p.tool.call("removeEvent", eventArgs(bid, "day2")).request!!, AgentNativeResult.Confirmed)
            inserted && moved && p.sameCore()
        }
        row("Q01-F05", "停留范围/预约/次日字段复用相同校验与保存") { p ->
            val fields = obj("visit" to obj("min" to 25.5, "max" to 45.5), "fixedStart" to 1470, "timeSlot" to "morning")
            val a = p.manual.workspace.updateEvent("trip", "day", "a", fields)
            val b = p.tool.call("updateEvent", eventArgs().put("fields", fields))
            a.accepted && b.passed && p.sameCore()
        }
        row("Q01-F06", "实际受控POI输入经同bindPlace保存，坐标/POI与活动引用一致") { p ->
            val place = AmapPlace("q01-poi", "同权地点", "合成地址", "测试区", "测试城", AmapCoordinate(116.25, 40.05))
            val a = p.manual.workspace.bindPlace("trip", "day", "a", place.location())
            val b = p.tool.finish(p.tool.call("requestPlaceBinding", eventArgs()).request!!, AgentNativeResult.PlaceSelected(place))
            p.bind(ImportActions.allEvents(p.manual.trip()).first { it.getString("id") == "a" }.getString("locationId"),
                ImportActions.allEvents(p.tool.trip()).first { it.getString("id") == "a" }.getString("locationId"))
            a.accepted && b.passed && p.sameCore()
        }
        row("Q01-F07", "地图交接保原trip/day/event，实际投影一致且仅launched") { p ->
            val request = p.tool.call("openMap", eventArgs()).request!!
            val data = JSONObject(request.payloadJson)
            val direct = p.manual.navigation.map(MapSelection("trip", "day", "a"))
            val controlled = p.tool.navigation.map(MapSelection(data.getString("tripId"), data.getString("dayId"), data.getString("eventId")))
            val done = p.tool.finish(request, AgentNativeResult.Opened, claim = true)
            p.same(direct.toString(), controlled.toString()) && done.json.getString("status") == "launched"
        }
        row("Q01-F08", "交通方式与真实道路票据结果保存同权，输入变化不复活旧估计") { p -> roadCase(p) }
        row("Q01-F09", "当天边界只改明确字段，保留其他最新字段与地点引用") { p ->
            val key = DayPlanKey("trip", "day")
            val original = p.manual.dayPlan.boundaries(p.manual.dayPlan.snapshot(key)!!)
            val a = p.manual.dayPlan.saveBoundaries(key, DayBoundaryDraft(original, original.copy(departure = "09:10", deadline = "20:00")))
            val b = p.tool.call("updateDayPlan", obj("tripId" to "trip", "dayId" to "day", "departure" to "09:10", "deadline" to "20:00"))
            a.accepted && b.passed && p.sameCore()
        }
        row("Q01-F10", "缺项和完整日评估同权，完整日比较完成区间、目标和余量") { p ->
            val args = obj("tripId" to "trip", "dayId" to "day")
            val incompleteManual = p.manual.assessment.evaluateDay("trip", "day")
            val incompleteTool = p.tool.call("evaluateDay", args)
            val incompleteEqual = p.same(incompleteManual.toJson(), incompleteTool.data)

            val completeWorkspace = obj("trips" to JSONArray().put(WarmAssessmentChecks.fixture()), "activeTripId" to "trip")
            val completeCore = JSONObject(export(completeWorkspace))
            check(p.manual.store.replace(completeCore, saveRestorePoint = false).accepted)
            check(p.tool.store.replace(completeCore, saveRestorePoint = false).accepted)
            val completeManual = p.manual.assessment.evaluateDay("trip", "day")
            val completeTool = p.tool.call("evaluateDay", args)
            val completeEqual = p.same(completeManual.toJson(), completeTool.data)

            !incompleteManual.complete && incompleteTool.passed && incompleteEqual &&
                completeTool.passed && completeEqual && completeManual.complete &&
                completeManual.completionSeconds == AssessmentRange(34200.0, 34800.0) &&
                completeManual.deadlineSeconds == 39600.0 && completeManual.marginSeconds == AssessmentRange(4800.0, 5400.0)
        }
        row("Q01-F11", "攻略原文/时长候选先预览，再逐点采用；随机ID按实际稿绑定并核引用") { p ->
            val source = "第一天去故宫停留30分钟，然后去景山停留20分钟"
            val input = obj("title_suggestion" to "真实合成草稿", "events" to JSONArray().put(
                obj("place_name" to "故宫", "source_quote" to source, "day" to 1, "time_facts" to obj("duration" to obj("min" to 30, "max" to 30)))).put(
                obj("place_name" to "景山", "source_quote" to source, "day" to 1, "time_facts" to obj("duration" to obj("min" to 20, "max" to 20)))))
            val draftA = ImportActions.guideCandidate(input, source, "北京")
            val before = p.tool.core().toString()
            val extracted = p.tool.finish(p.tool.call("extractGuide", obj("guide" to source, "city" to "北京")).request!!,
                AgentNativeResult.GuideExtracted(input.toString()), claim = true)
            val draftB = extracted.data.getJSONObject("draft"); p.bindDraft(draftA, draftB)
            check(p.same(draftA, draftB) && before == p.tool.core().toString())
            val a = p.manual.imports.adopt(draftA.toString(), setOf(ImportActions.allEvents(draftA).first().getString("id")))
            val pending = p.tool.call("adoptTripDraft", obj("draftId" to draftB.getString("id"))).request!!
            val b = p.tool.finish(pending, AgentNativeResult.TripDraftAccepted(setOf(ImportActions.allEvents(draftB).first().getString("id"))))
            a.accepted && b.passed && p.sameCore() &&
                !ImportActions.allEvents(p.tool.trip(draftB.getString("id"))).last().has("visit")
        }
        row("Q01-F12", "JSON预览不替换；原生交接后实际Root替换门提交同一核心数据") { p -> coreReplacement(p) }
        row("Q01-F13", "真实JSON生成/文件保存与回读同权，分享仅产生真实Intent并记launched") { p ->
            val first = p.manual.artifacts.exportWorkspace()
            val exported = p.tool.call("exportWorkspace")
            val second = artifact(exported)
            val aFile = File(p.manual.root, "saved.json"); val bFile = File(p.tool.root, "saved.json")
            val a = ArtifactFiles.saveDocument(app, first, Uri.fromFile(aFile))
            val pending = p.tool.call("saveArtifact", obj("artifactId" to second.localId, "destination" to "file")).request!!
            check(p.tool.runner.claimSystemRequest(pending).status == MutationStatus.applied)
            val actual = ArtifactFiles.saveDocument(app, p.tool.registry.artifactFor(pending), Uri.fromFile(bFile))
            val b = p.tool.finish(pending, AgentNativeResult.ArtifactFinished(actual))
            val manualShare = ArtifactFiles.shareIntent(first)
            val share = p.tool.call("shareArtifact", obj("artifactId" to second.localId)).request!!
            check(p.tool.runner.claimSystemRequest(share).status == MutationStatus.applied)
            val controlledShare = ArtifactFiles.shareIntent(p.tool.registry.artifactFor(share))
            val shareResult = p.tool.finish(share, AgentNativeResult.ArtifactFinished(
                ArtifactSystemResult(ArtifactSystemStatus.launched, "Q01受控回执，未启动系统分享")))
            val compared = p.same(obj("fileStatus" to a.status.name, "shareIntent" to manualShare.action,
                "systemShareActuallyStarted" to false), obj("fileStatus" to b.json.getString("status"),
                "shareIntent" to controlledShare.action, "systemShareActuallyStarted" to false))
            a.status == ArtifactSystemStatus.savedToFile && b.json.getString("status") == "savedToFile" &&
                p.same(parse(aFile.readText()), parse(bFile.readText())) && compared &&
                manualShare.action == Intent.ACTION_CHOOSER && controlledShare.action == Intent.ACTION_CHOOSER && shareResult.json.getString("status") == "launched"
        }
        row("Q01-F14", "长图选项产生真实可读PNG，两路径像素/尺寸一致") { p ->
            val options = LongImageOptions("day", true, true, true)
            val first = p.manual.artifacts.renderLongImage("trip", options)
            val second = artifact(p.tool.call("renderLongImage", obj("tripId" to "trip", "dayId" to "day", "notes" to true, "transport" to true, "unscheduled" to true)))
            val a = bitmap(app, first); val b = bitmap(app, second)
            try { p.same(obj("width" to a.width, "height" to a.height, "mime" to first.mimeType),
                obj("width" to b.width, "height" to b.height, "mime" to second.mimeType)) && a.sameAs(b) } finally { a.recycle(); b.recycle() }
        }
        row("Q01-F15", "真实单点Ready与交接协议一致，launched不表示到达") { p ->
            val a = p.manual.navigation.prepareNavigation(ActivityRef("trip", "day", "a"), "explore")!!.prepared
            val pending = p.tool.call("launchNavigation", eventArgs()).request!!
            check(p.tool.runner.claimSystemRequest(pending).status == MutationStatus.applied)
            val b = p.tool.registry.navigationRequest(pending)
            val done = p.tool.finish(pending, AgentNativeResult.NavigationFinished(AgentLaunchOutcome.launched))
            a is PreparedNavigation.Ready && b is PreparedNavigation.Ready && p.same(a.request.parameters.toString(), b.request.parameters.toString()) &&
                done.json.getString("status") == "launched" && p.sameCore()
        }
        row("Q01-F16", "同M01真实选图裁剪应用封面，正式引用指向相同像素") { p -> coverCase(p) }
        row("Q01-F17", "详情新增/修改/图标/删除使用相同活动归属与正式扩展") { p ->
            val id = uid()
            val a = p.manual.workspace.upsertCustomInfo("trip", "a", CustomInfo(id, "note", "门票", "已预约"))
            val created = p.tool.call("upsertCustomInfo", eventArgs().put("iconId", "note").put("name", "门票").put("value", "已预约"))
            val otherId = created.data.getJSONObject("info").getString("id"); p.bind(id, otherId)
            val same = p.same(JSONArray(p.manual.presentation.customInfo("trip", "a")), JSONArray(p.tool.presentation.customInfo("trip", "a")))
            check(p.manual.workspace.upsertCustomInfo("trip", "a", CustomInfo(id, "ticket", "门票更新", "已确认")).accepted)
            val updated = p.tool.call("upsertCustomInfo", eventArgs().put("infoId", otherId).put("iconId", "ticket").put("name", "门票更新").put("value", "已确认"))
            val sameUpdated = updated.passed && p.same(JSONArray(p.manual.presentation.customInfo("trip", "a")), JSONArray(p.tool.presentation.customInfo("trip", "a")))
            p.manual.workspace.removeCustomInfo("trip", "a", id)
            p.tool.finish(p.tool.call("removeCustomInfo", eventArgs().put("infoId", otherId)).request!!, AgentNativeResult.Confirmed)
            a.accepted && same && sameUpdated && p.manual.presentation.customInfo("trip", "a").isEmpty() && p.tool.presentation.customInfo("trip", "a").isEmpty()
        }
        row("Q01-F18", "真实发送/停止与消息持久化控制同权，停止join受控HTTP且无业务改写") { p -> sendingCase(p) }
        row("Q01-F19", "真实会话创建/改名/置顶语义一致，UUID/时间不当业务差异") { p ->
            val a = p.manual.conversations.create("独立会话")
            val b = p.tool.call("createConversation", obj("name" to "独立会话"))
            val aid = a.entityId!!; val bid = b.data.getString("entityId"); p.bind(aid, bid)
            p.manual.conversations.rename(aid, "改名会话"); p.manual.conversations.pin(aid, true)
            p.tool.call("renameConversation", obj("conversationId" to bid, "name" to "改名会话"))
            p.tool.call("pinConversation", obj("conversationId" to bid, "pinned" to true))
            val first = p.manual.conversations.store.state.value!!.conversations.first { it.id == aid }
            val second = p.tool.conversations.store.state.value!!.conversations.first { it.id == bid }
            p.same(obj("id" to first.id, "name" to first.name, "pinned" to first.pinned, "target" to first.target?.toString()),
                obj("id" to second.id, "name" to second.name, "pinned" to second.pinned, "target" to second.target?.toString()))
        }
        row("Q01-F20", "工作目标只影响后续请求，本次run原归属不漂移") { p ->
            val next = ConversationContext("other", "other-day")
            val a = p.manual.conversations.selectTarget(p.manual.conversationId, next)
            val b = p.tool.call("setConversationContext", obj("tripId" to "other", "dayId" to "other-day"))
            val oldContext = p.tool.conversation().runs.last().context
            p.tool.call("getTrip", obj("tripId" to "other"))
            a.accepted && b.passed && oldContext == target && p.tool.conversation().runs.last().context == next &&
                p.manual.conversation().target == p.tool.conversation().target && p.sameCore()
        }
        row("Q01-F21", "助手名字及真实头像应用保角色/资产一致") { p -> avatarCase(p, ProfileRole.assistant) }
        row("Q01-F22", "用户名字及真实头像应用独立于助手角色") { p -> avatarCase(p, ProfileRole.user) }
        row("Q01-F23", "安全表单实际保存/清除凭据与型号同权，结果/会话不含Key") { p -> credentialCase(p) }
        row("Q01-F24", "原生测试仅交接；真实Web请求读取当前凭据；SDK根宿主另runSdkRoot联验") { p -> connectionCase(p) }
        verifiedRouteCases(row)
        row("Q01-F27", "逐站真实队列/当前腿/明确到达推进同权，launch本身不推进") { p -> journeyCase(p) }
        row("Q01-F28", "真实动作自动落盘，重开Core/会话保ID/字段及已完成结果，无虚设save") { p ->
            p.manual.workspace.updateEvent("trip", "day", "a", obj("note" to "重开保留"))
            p.tool.call("updateEvent", eventArgs().put("fields", obj("note" to "重开保留")))
            check(coverCase(p) && avatarCase(p, ProfileRole.user))
            val info = uid()
            check(p.manual.workspace.upsertCustomInfo("trip", "a", CustomInfo(info, "note", "重开详情", "仍保存")).accepted)
            val infoB = p.tool.call("upsertCustomInfo", eventArgs().put("iconId", "note").put("name", "重开详情").put("value", "仍保存")).data.getJSONObject("info").getString("id")
            p.bind(info, infoB)
            val a = WorkspaceStore(p.manual.store.file, p.manual.store.restoreFile) { error("must read actual saved file") }
            val b = WorkspaceStore(p.tool.store.file, p.tool.store.restoreFile) { error("must read actual saved file") }
            val reopened = ConversationStore(p.tool.root).state.value!!.conversations.first { it.id == p.tool.conversationId }
            val assetsA = AssetStore(p.manual.root); val assetsB = AssetStore(p.tool.root)
            val presentationA = PresentationStore(p.manual.root, assetsA); val presentationB = PresentationStore(p.tool.root, assetsB)
            val profileA = ProfileStore(p.manual.root, assetsA).profile(ProfileRole.user)!!
            val profileB = ProfileStore(p.tool.root, assetsB).profile(ProfileRole.user)!!
            p.same(a.snapshot(), b.snapshot()) && p.same(presentationA.snapshot(), presentationB.snapshot()) && p.same(profileA, profileB) &&
                assetsA.file(presentationA.cover("trip")!!).canRead() && assetsB.file(presentationB.cover("trip")!!).canRead() &&
                sameAssets(p.manual, profileA.getString("avatarAssetId"), p.tool, profileB.getString("avatarAssetId")) &&
                reopened.tools.size == 4 && reopened.tools.all { it.state == ConversationToolState.completed } &&
                reopened.runs.all { it.state == ConversationRunState.completed }
        }
        row("Q01-F29", "真实完整ZIP/预览/Root恢复门与封面/详情引用一致，不把Opened记已恢复") { p -> backupCase(p) }
        row("Q01-F30", "五项显示偏好一次真实应用同权；预览重置取消不提交") { p ->
            val values = DisplayPreferences(1.15f, .94f, CardDensity.roomy, 12, 16)
            val a = p.manual.preferences.applyDisplayPreferences(values)
            val b = p.tool.call("updateDisplayPreferences", obj("fontScale" to 1.15, "cardWidthRatio" to .94, "cardDensity" to "roomy", "horizontalGapDp" to 12, "verticalGapDp" to 16))
            val draft = DisplayDraft().apply { open(p.manual.preferences.display.first(), "Q01"); reset() }
            a.accepted && b.passed && p.same(p.manual.preferences.display.first().toString(), p.tool.preferences.display.first().toString()) &&
                draft.preferences == DisplayPreferences() && p.manual.preferences.display.first() == values &&
                p.same(p.manual.persistedDisplay().toString(), p.tool.persistedDisplay().toString())
        }
    }

    private suspend fun verifiedRouteCases(row: suspend (String, String, suspend (Pairing) -> Boolean) -> Unit) {
        row("Q01-F25", "整天驾车预填就绪，手动和工具均保留步行默认") { p ->
            p.manual.preferences.setNavigationMode("walking"); p.tool.call("setNavigationMode", obj("mode" to "walking"))
            val a = p.manual.routes.prepareDayRoute("trip", "day", drivingOverride = true)!!.prepared
            val b = p.tool.call("prepareDayRoute", obj("tripId" to "trip", "dayId" to "day", "drivingOverride" to true))
            p.same(p.manual.preferences.navigationMode.first(), p.tool.preferences.navigationMode.first()) &&
                a is PreparedNavigation.Ready && a.request.input.legs.all { it.mode == "driving" } &&
                b.passed && b.data.getString("status") == "prepared" &&
                objects(b.data.getJSONObject("input").getJSONArray("legs")).all { it.getString("mode") == "driving" } &&
                p.tool.preferences.navigationMode.first() == "walking"
        }
        row("Q01-F26", "两途经路线就绪，完整点序和重复引用随导航请求等待用户同意") { p ->
            val key = DayPlanKey("trip", "day")
            val before = p.manual.dayPlan.boundaries(p.manual.dayPlan.snapshot(key)!!)
            check(p.manual.dayPlan.saveBoundaries(key, DayBoundaryDraft(before,
                before.copy(end = DayPlace("s", p.manual.trip().getJSONObject("locations").getJSONObject("s").toString())))).accepted)
            check(p.tool.call("updateDayPlan", obj("tripId" to "trip", "dayId" to "day", "endLocationId" to "s")).passed)
            check(p.sameCore())
            val a = p.manual.routes.prepareDayRoute("trip", "day")!!.prepared as PreparedNavigation.Ready
            val b = p.tool.call("launchDayRoute", obj("tripId" to "trip", "dayId" to "day"))
            val stops = a.request.input.orderedStops
            val request = b.request
            stops.map { it.locationId } == listOf("s", "a", "b", "s") &&
                stops.first().stopId != stops.last().stopId && a.request.input.legs.size == stops.size - 1 &&
                request?.kind == AgentSystemKind.navigation && b.state == ConversationToolState.waiting_user &&
                !b.json.toString().contains("testCandidate") &&
                p.same(a.toString(), p.tool.registry.navigationRequest(request).toString())
        }
    }

    private suspend fun roadCase(p: Pairing): Boolean {
        val key = DayPlanKey("trip", "day")
        val chosen = DayScheduleDraft(key).apply { mode(DayLegKey("start", "a"), "walking") }
        check(p.manual.dayPlan.saveSchedule(chosen).accepted)
        p.tool.call("setLegMode", legArgs().put("mode", "walking"))
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val response = obj("status" to "1", "route" to obj("paths" to JSONArray().put(obj("duration" to "600", "distance" to "1000",
                "steps" to JSONArray().put(obj("polyline" to "116,40;116.01,40"))))))
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("Q01 synthetic road facts")
                .body(response.toString().toResponseBody("application/json".toMediaType())).build()
        }.build()
        try {
            val client = AmapClient({ "q01-synthetic-web" }, http)
            val view = p.manual.dayPlan.project(p.manual.dayPlan.snapshot(key)!!, DayScheduleDraft(key))
            val ticket = p.manual.dayPlan.ticket(view, p.manual.dayPlan.legs(view).first())
            val factsA = client.queryRoad(ticket.input) as AmapResult.Ready
            val draft = DayScheduleDraft(key).apply { roads[ticket] = factsA }
            check(p.manual.dayPlan.saveSchedule(draft).accepted)
            val request = p.tool.call("queryRoutes", legArgs()).request!!
            val input = p.tool.registry.roadInputFor(request)
            val factsB = client.queryRoad(input) as AmapResult.Ready
            val done = p.tool.finish(request, AgentNativeResult.RoadQueried(factsB.value))
            val initiallySame = done.passed && p.sameCore()
            val oldRequest = p.tool.call("queryRoutes", legArgs()).request!!
            for (g in listOf(p.manual, p.tool)) check(g.dayPlan.saveSchedule(DayScheduleDraft(key).apply {
                mode(DayLegKey("start", "a"), "driving")
            }).accepted)
            val staleManual = p.manual.dayPlan.saveSchedule(DayScheduleDraft(key).apply { roads[ticket] = factsA })
            val staleTool = p.tool.finish(oldRequest, AgentNativeResult.RoadQueried(factsB.value))
            p.observations.put(obj("lateManualStatus" to staleManual.status.name, "lateRegisteredState" to staleTool.state.name))
            val leg = p.tool.trip().getJSONArray("days").getJSONObject(0).getJSONObject("plan").getJSONArray("legs").getJSONObject(0)
            return initiallySame && staleTool.state == ConversationToolState.failed && leg.optString("queryState") == "changed" &&
                leg.getString("mode") == "driving" && leg.getJSONObject("estimate").getJSONObject("query").getString("mode") == "walking" && p.sameCore()
        } finally { http.dispatcher.executorService.shutdown() }
    }
    private suspend fun sendingCase(p: Pairing): Boolean {
        suspend fun perform(g: Graph): JSONObject {
            check(g.credentials.writeCredential(Provider.DeepSeek, "q01-synthetic-model").accepted)
            g.response = body("实际受控响应")
            val initial = g.core().toString()
            val result = g.runner.send(g.conversationId, "任意原生输入", target, "q01-fixture")
            check(result.accepted)
            await { g.runner.state.value[g.conversationId]?.phase == AgentPhase.completed }
            val completed = g.conversation()
            g.holdRequest = true
            val next = g.runner.send(g.conversationId, "停止这次输入", target, "q01-fixture")
            check(next.accepted)
            await { g.observedRequests.size == 2 }
            check(g.runner.cancel(g.conversationId).accepted)
            val last = g.conversation().runs.last()
            check(g.core().toString() == initial)
            return obj("user" to completed.messages.first().text, "assistant" to completed.messages.last().text,
                "complete" to completed.runs.last().state.name, "stopped" to last.state.name,
                "http" to g.observedRequests.size, "coreUnchanged" to true)
        }
        return p.same(perform(p.manual), perform(p.tool))
    }
    private suspend fun coverCase(p: Pairing): Boolean {
        val manual = p.manual.media.beginPhotoSelection(MediaTarget.TripCover("trip"), "explore")
        val idA = applyPhoto(p.manual, manual.request.id)
        val pending = p.tool.call("requestCoverPhoto", obj("tripId" to "trip")).request!!
        check(p.tool.runner.claimSystemRequest(pending).status == MutationStatus.applied)
        val idB = applyPhoto(p.tool, pending.sessionId!!)
        p.bind(idA, idB)
        val done = p.tool.finish(pending, AgentNativeResult.Completed)
        val matched = sameAssets(p.manual, idA, p.tool, idB)
        return done.passed && matched && p.same(obj("cover" to p.manual.presentation.cover("trip"), "samePixels" to matched),
            obj("cover" to p.tool.presentation.cover("trip"), "samePixels" to matched))
    }
    private suspend fun avatarCase(p: Pairing, role: ProfileRole): Boolean {
        val name = if (role == ProfileRole.assistant) "助手新名字" else "用户新名字"
        val first = p.manual.media.beginPhotoSelection(MediaTarget.Avatar(role, name), "explore")
        val a = applyPhoto(p.manual, first.request.id)
        val pending = p.tool.call("requestProfilePhoto", obj("role" to role.name, "name" to name)).request!!
        check(p.tool.runner.claimSystemRequest(pending).status == MutationStatus.applied)
        val b = applyPhoto(p.tool, pending.sessionId!!)
        p.bind(a, b)
        val applied = p.tool.finish(pending, AgentNativeResult.Completed)
        val manual = p.manual.profiles.profile(role)!!
        val controlled = p.tool.profiles.profile(role)!!
        return applied.passed && p.same(manual.getString("name"), controlled.getString("name")) &&
            manual.getString("avatarAssetId") == a && controlled.getString("avatarAssetId") == b &&
            sameAssets(p.manual, a, p.tool, b) && p.manual.profiles.profile(if (role == ProfileRole.user) ProfileRole.assistant else ProfileRole.user) == null &&
            p.tool.profiles.profile(if (role == ProfileRole.user) ProfileRole.assistant else ProfileRole.user) == null
    }
    private suspend fun credentialCase(p: Pairing): Boolean {
        val secret = "q01-synthetic-never-real"
        check(p.manual.credentials.writeCredential(Provider.DeepSeek, secret).accepted)
        val waiting = p.tool.call("requestServiceConfiguration", obj("provider" to "DeepSeek")).request!!
        check(p.tool.runner.claimSystemRequest(waiting).status == MutationStatus.applied)
        check(p.tool.credentials.writeCredential(Provider.DeepSeek, secret).accepted)
        val configured = p.tool.finish(waiting, AgentNativeResult.Completed)
        check(configured.data.getBoolean("configured"))
        p.manual.preferences.setDeepSeekModelId(" q01-model ")
        p.tool.call("updateProviderModel", obj("modelId" to " q01-model "))
        val sameModel = p.same(p.manual.preferences.deepSeekModelId.first(), p.tool.preferences.deepSeekModelId.first())
        check(p.manual.credentials.clearCredential(Provider.DeepSeek).accepted)
        val cleared = p.tool.call("clearProviderKey", obj("provider" to "DeepSeek"))
        return sameModel && cleared.passed && p.same(p.manual.credentials.states.value.toString(), p.tool.credentials.states.value.toString()) &&
            !p.tool.conversations.store.state.value.toString().contains(secret)
    }
    private suspend fun connectionCase(p: Pairing): Boolean {
        suspend fun observe(g: Graph, registered: Boolean): JSONObject {
            val keys = mutableListOf<String?>()
            val http = OkHttpClient.Builder().addInterceptor { chain ->
                keys.add(chain.request().url.queryParameter("key"))
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("Q01 intercepted current credential")
                    .body("""{"status":"1","tips":[]}""".toResponseBody("application/json".toMediaType())).build()
            }.build()
            try {
                val first = "q01-web-first"; val second = "q01-web-second"
                val web = AmapClient({ g.credentials.withCredential(Provider.AMapWeb) { it } }, http)
                check(g.credentials.writeCredential(Provider.AMapWeb, first).accepted)
                check(web.suggestPlaces(AmapPlaceInput("故宫", "北京")) is AmapResult.Ready)
                check(g.credentials.writeCredential(Provider.AMapWeb, second).accepted)
                check(web.suggestPlaces(AmapPlaceInput("景山", "北京")) is AmapResult.Ready)
                val blocker = File(g.root, "credentials.json.new").apply { mkdirs() }
                File(blocker, "occupied").writeText("Q01 Web save failure")
                check(g.credentials.writeCredential(Provider.AMapWeb, "q01-uncommitted").status == MutationStatus.save_failed)
                check(web.suggestPlaces(AmapPlaceInput("天坛", "北京")) is AmapResult.Ready)
                val failedClear = if (registered) g.call("clearProviderKey", obj("provider" to "AMapWeb")).state == ConversationToolState.failed
                    else g.credentials.clearCredential(Provider.AMapWeb).status == MutationStatus.save_failed
                check(failedClear)
                check(web.suggestPlaces(AmapPlaceInput("北海", "北京")) is AmapResult.Ready)
                check(blocker.renameTo(File(g.root, "failed-web-write-evidence")))
                val handed = if (registered) {
                    val pending = g.call("testConnection", obj("provider" to "AMapWeb")).request!!
                    g.finish(pending, AgentNativeResult.Opened, claim = true).json.getString("status") == "launched"
                } else true // Manual connection page owns its explicit Test button, exercised above.
                if (registered) g.call("clearProviderKey", obj("provider" to "AMapWeb")) else g.credentials.clearCredential(Provider.AMapWeb)
                val absent = web.suggestPlaces(AmapPlaceInput("天坛", "北京")) == AmapResult.NotConfigured
                return obj("firstRequestUsesCurrent" to (keys.getOrNull(0) == first), "replacementRequestUsesCurrent" to (keys.getOrNull(1) == second),
                    "failedWriteRequestKeepsOld" to (keys.getOrNull(2) == second), "failedClearRequestKeepsOld" to (keys.getOrNull(3) == second),
                    "clearedMakesNoRequest" to (absent && keys.size == 4), "handoffOnly" to handed, "requestCount" to keys.size)
            } finally { http.dispatcher.executorService.shutdown() }
        }
        val a = observe(p.manual, false); val b = observe(p.tool, true)
        return p.same(a, b) && a.getBoolean("firstRequestUsesCurrent") && a.getBoolean("replacementRequestUsesCurrent") &&
            a.getBoolean("failedWriteRequestKeepsOld") && a.getBoolean("failedClearRequestKeepsOld") && a.getBoolean("clearedMakesNoRequest")
    }
    private suspend fun journeyCase(p: Pairing): Boolean {
        val a = p.manual.journeys.startDayJourney("trip", "day")
        val b = p.tool.call("startDayJourney", obj("tripId" to "trip", "dayId" to "day"))
        check(a.accepted && b.passed)
        val first = p.manual.journeys.current("trip", "day").journey!!
        val second = p.tool.journeys.current("trip", "day").journey!!
        p.bind(first.id, second.id)
        val aStop = first.currentStop!!.stopId; val bStop = second.currentStop!!.stopId; p.bind(aStop, bStop)
        val args = obj("tripId" to "trip", "dayId" to "day", "journeyId" to second.id, "expectedStopId" to bStop)
        val legA = p.manual.journeys.nextLeg("trip", "day", first.id, aStop)!!
        val legB = p.tool.call("nextLeg", args)
        check(legB.passed && legA.destination.stopId == aStop && legB.data.getString("stopId") == bStop)
        val pending = p.tool.call("markStopVisited", args).request!!
        check(p.tool.journeys.current("trip", "day").journey!!.outcomes.isEmpty())
        check(p.manual.journeys.markStopVisited("trip", "day", first.id, aStop).accepted)
        check(p.tool.finish(pending, AgentNativeResult.Confirmed).passed)
        val actualA = p.manual.journeys.current("trip", "day").journey!!
        val actualB = p.tool.journeys.current("trip", "day").journey!!
        return p.same(obj("id" to actualA.id, "outcomes" to JSONArray(actualA.outcomes.map { it.name })),
            obj("id" to actualB.id, "outcomes" to JSONArray(actualB.outcomes.map { it.name }))) && actualB.outcomes == listOf(JourneyStopOutcome.Visited)
    }

    private class IsolatedApplication(base: Context, private val directory: File) : Application() {
        init { attachBaseContext(base) }
        override fun getFilesDir() = directory
        override fun getCacheDir() = File(directory, "cache").apply { mkdirs() }
        // PreferencesStore's process singleton must keep the actual Application path. Root cases never write preferences.
        override fun getApplicationContext(): Context = baseContext.applicationContext
    }
    private class RootFixture(context: Context) {
        val directory = File(context.filesDir, "qa-q01/root-" + uid()).apply { mkdirs() }
        init { writeAtomic(File(directory, "workspace.json"), seed()) }
        val model = JournalModel(IsolatedApplication(context, directory))
        val conversation = model.conversationActions.create("Q01真实根门", target).entityId!!
        suspend fun request(name: String, args: JSONObject): AgentSystemRequest {
            val begun = model.agent.runTool(conversation, name, args, target)
            check(begun.accepted)
            await { model.agent.systemRequests.value.any { it.runId == begun.entityId } }
            return model.agent.systemRequests.value.first { it.runId == begun.entityId }
        }
        suspend fun handoff(request: AgentSystemRequest) {
            check(model.agent.claimSystemRequest(request).status == MutationStatus.applied)
            check(model.agent.resume(request, "", AgentNativeResult.Opened).accepted)
            await { model.agent.state.value[conversation]?.phase == AgentPhase.cancelled }
        }
        suspend fun close() { model.agent.cancelAllAndJoin() }
    }
    private suspend fun coreReplacement(p: Pairing): Boolean {
        val a = RootFixture(p.manual.app); val b = RootFixture(p.tool.app)
        try {
            val replacement = parse(seed()).apply { getJSONArray("trips").getJSONObject(0).put("title", "确认后替换") }
            val previewA = a.model.imports.previewJson(export(replacement), "Q01.json") as ImportPreviewResult.Ready
            val previewB = b.model.imports.previewJson(export(replacement), "Q01.json") as ImportPreviewResult.Ready
            val before = b.model.workspace.raw.value
            val pending = b.request("manageWorkspace", obj("operation" to "importJson"))
            check(before == b.model.workspace.raw.value)
            b.handoff(pending)
            val resultA = a.model.replacements.replaceCore(a.model, JSONObject(previewA.preview.candidateJson), true)
            val resultB = b.model.replacements.replaceCore(b.model, JSONObject(previewB.preview.candidateJson), true)
            withContext(Dispatchers.Main.immediate) {
                a.model.replacements.consume(a.model.replacements.state.value.completionId)
                b.model.replacements.consume(b.model.replacements.state.value.completionId)
            }
            return resultA.accepted && resultB.accepted && p.same(a.model.workspace.snapshot(), b.model.workspace.snapshot()) &&
                parse(b.model.workspace.restoreFile.readText()).getJSONArray("trips").getJSONObject(0).title() == "同权合成行程"
        } finally { a.close(); b.close() }
    }
    private suspend fun backupCase(p: Pairing): Boolean {
        val source = p.manual
        val imageId = source.assets.prepare(sourceImage(source.root).inputStream())
        val imageIdB = p.tool.assets.prepare(sourceImage(p.tool.root).inputStream())
        p.bind(imageId, imageIdB)
        check(source.workspace.setCover("trip", imageId).accepted)
        check(p.tool.workspace.setCover("trip", imageIdB).accepted)
        check(source.workspace.upsertCustomInfo("trip", "a", CustomInfo("backup-info", "note", "备份详情", "应恢复")).accepted)
        check(p.tool.workspace.upsertCustomInfo("trip", "a", CustomInfo("backup-info", "note", "备份详情", "应恢复")).accepted)
        val fileA = File(source.root, "full-backup.zip")
        fileA.outputStream().use(source.backup::exportFullBackup)
        val export = p.tool.call("exportFullBackup").request!!
        check(p.tool.runner.claimSystemRequest(export).status == MutationStatus.applied)
        val fileB = File(p.tool.root, "full-backup.zip")
        fileB.outputStream().use(p.tool.backup::exportFullBackup)
        check(fileB.isFile && fileB.length() > 0)
        check(p.tool.finish(export, AgentNativeResult.ArtifactFinished(
            ArtifactSystemResult(ArtifactSystemStatus.savedToFile, "Q01真实私有文件输出", Uri.fromFile(fileB).toString()))).passed)
        val a = RootFixture(p.manual.app); val b = RootFixture(p.tool.app)
        try {
            fun snapshot(f: RootFixture) = obj("core" to f.model.workspace.snapshot(), "cover" to f.model.presentation.cover("trip"),
                "details" to JSONArray(f.model.presentation.customInfo("trip", "a")))
            val beforeA = snapshot(a); val beforeB = snapshot(b)
            val first = a.model.backup.previewFullRestore(fileA.inputStream(), "Q01.zip")
            val pending = b.request("previewFullRestore", JSONObject())
            b.handoff(pending)
            val second = b.model.backup.previewFullRestore(fileB.inputStream(), "Q01.zip")
            check(first.canConfirm && second.canConfirm)
            check(p.same(beforeA, snapshot(a)) && p.same(beforeB, snapshot(b)))
            a.model.replacements.beforeFullRestore(a.model); b.model.replacements.beforeFullRestore(b.model)
            val resultA = a.model.backup.confirmFullRestore(first.id)
            val resultB = b.model.backup.confirmFullRestore(second.id)
            withContext(Dispatchers.Main.immediate) {
                a.model.replacements.fullRestoreCompleted(a.model); b.model.replacements.fullRestoreCompleted(b.model)
                a.model.replacements.finishFullRestore(a.model); b.model.replacements.finishFullRestore(b.model)
            }
            await { !a.model.replacements.state.value.busy && !b.model.replacements.state.value.busy }
            val assetA = a.model.presentation.cover("trip")!!; val assetB = b.model.presentation.cover("trip")!!
            val imageA = BitmapFactory.decodeFile(a.model.assets.file(assetA).path)
            val imageB = BitmapFactory.decodeFile(b.model.assets.file(assetB).path)
            val same = try { imageA.sameAs(imageB) } finally { imageA.recycle(); imageB.recycle() }
            return resultA.restored && resultB.restored && p.same(a.model.workspace.snapshot(), b.model.workspace.snapshot()) &&
                p.same(JSONArray(a.model.presentation.customInfo("trip", "a")), JSONArray(b.model.presentation.customInfo("trip", "a"))) && same
        } finally { a.close(); b.close() }
    }

    private suspend fun boundaries(row: suspend (String, String, suspend (Pairing) -> Boolean) -> Unit) {
        row("Q01-save-failure", "真实文件保存失败时两路径不发布或改正式字段，工具记失败") { p ->
            val savedFiles = mutableMapOf<Graph, String>()
            for (g in listOf(p.manual, p.tool)) {
                val original = g.store.raw.value
                writeAtomic(g.store.file, original)
                savedFiles[g] = original
                // Block startWrite itself; a directory at the base path does not guarantee an IOException.
                val blocker = File(g.store.file.path + ".new").apply { check(mkdirs()) }
                File(blocker, "occupied").writeText("Q01 failed-save fixture")
            }
            val before = p.tool.core().toString()
            val a = p.manual.workspace.updateEvent("trip", "day", "a", obj("note" to "不能发布"))
            val b = p.tool.call("updateEvent", eventArgs().put("fields", obj("note" to "不能发布")))
            val same = p.sameCore()
            val unchangedMemory = before == p.tool.core().toString()
            val unchangedFiles = listOf(p.manual, p.tool).all { it.store.file.isFile && it.store.file.readText() == savedFiles[it] &&
                it.store.raw.value == savedFiles[it] }
            p.observations.put(obj("manualStatus" to a.status.name, "registeredState" to b.state.name, "registeredResult" to b.json,
                "unchangedFormalMemory" to unchangedMemory, "unchangedActualFiles" to unchangedFiles))
            a.status == MutationStatus.save_failed && b.state == ConversationToolState.failed && unchangedMemory && unchangedFiles && same
        }
        row("Q01-cancel-late-media", "停止真实待选图操作，迟到结果不得应用封面或重启任务") { p ->
            val a = p.manual.media.beginPhotoSelection(MediaTarget.TripCover("trip"), "explore")
            check(p.manual.media.cancel(a.request.id).accepted)
            val b = p.tool.call("requestCoverPhoto", obj("tripId" to "trip")).request!!
            check(p.tool.runner.cancelRequest(b).accepted)
            val late = p.tool.runner.resume(b, "", AgentNativeResult.Completed)
            !late.accepted && p.manual.presentation.cover("trip") == null && p.tool.presentation.cover("trip") == null && p.sameCore()
        }
        row("Q01-duplicate-call", "同一run/call重复只复用真实已存结果，新增活动只执行一次") { p ->
            val fields = obj("title" to "只新增一次", "visit" to obj("min" to 12, "max" to 15))
            val args = obj("tripId" to "trip", "dayId" to "day", "fields" to fields)
            val call = DeepSeekToolCall("q01-duplicate", "addEvent", args.toString())
            val delta = obj("tool_calls" to JSONArray().put(call.toJson().put("index", 0)))
            val frame = "data: " + obj("choices" to JSONArray().put(obj("index" to 0, "delta" to delta))).toString() +
                "\n\ndata: " + obj("choices" to JSONArray().put(obj("index" to 0, "delta" to JSONObject(), "finish_reason" to "tool_calls"))).toString() + "\n\ndata: [DONE]\n\n"
            p.tool.responses.addAll(listOf(frame, frame, body("已收到实际结果")))
            check(p.tool.credentials.writeCredential(Provider.DeepSeek, "q01-synthetic-duplicate").accepted)
            val direct = p.manual.workspace.saveEvent("trip", EventEdit("day", null, fields))
            val started = p.tool.runner.send(p.tool.conversationId, "新增一次活动", target, "q01-fixture")
            check(started.accepted)
            await { p.tool.runner.state.value[p.tool.conversationId]?.phase in setOf(AgentPhase.completed, AgentPhase.failed) }
            val saved = p.tool.conversation().tools.single()
            val newId = JSONObject(saved.result!!).getJSONObject("data").getString("entityId")
            p.bind(direct.entityId!!, newId)
            saved.state == ConversationToolState.completed && p.tool.observedRequests.size == 3 && p.sameCore()
        }
        row("Q01-deleted-target", "目标删除后原卡失效，旧ID/错误ID不会改其他实体") { p ->
            p.tool.call("getTrip", obj("tripId" to "trip"))
            val card = p.tool.conversation().cards.last()
            val invalid = p.tool.call("updateEvent", eventArgs("missing").put("fields", obj("title" to "不应修改")))
            check(invalid.state == ConversationToolState.failed && p.sameCore())
            p.manual.workspace.deleteTrip("trip"); p.tool.workspace.deleteTrip("trip")
            p.tool.registry.resolveCardAction(card, "open-trip") == null && p.tool.registry.resolveCardAction(card, "open-map") == null && p.sameCore()
        }
        row("Q01-interrupted-unknown", "业务已存但工具结果未登记的真实重开显示待核实，不自动重做/出网") { p ->
            val g = p.tool
            val begun = g.conversations.beginRun(g.conversationId, "中断窗口", target)
            val run = begun.entityId!!
            val call = DeepSeekToolCall("interrupted-call", "updateEvent", eventArgs().put("fields", obj("note" to "已保存事实")).toString())
            check(g.conversations.appendMessage(g.conversationId, ConversationMessage("q01-assistant", run, ConversationRole.assistant, "", target,
                System.currentTimeMillis(), toolCalls = listOf(call))).accepted)
            check(g.conversations.recordToolStart(g.conversationId, run, call, "q01-effect").accepted)
            check(g.workspace.updateEvent("trip", "day", "a", obj("note" to "已保存事实")).accepted)
            check(p.manual.workspace.updateEvent("trip", "day", "a", obj("note" to "已保存事实")).accepted)
            val reopened = ConversationActions(ConversationStore(g.root), g.store)
            val recovered = AgentRunner(reopened, g.workspace, g.assessment, g.media, g.credentials, g.client, g.registry)
            try {
                val state = recovered.state.value[g.conversationId]
                state?.phase == AgentPhase.needs_verification && recovered.systemRequests.value.isEmpty() &&
                    g.observedRequests.isEmpty() && p.sameCore()
            } finally { recovered.cancelAllAndJoin() }
        }
        row("Q01-system-result-truth", "文件取消/错误回执不成为保存成功，分享与导航发起不冒充完成外部效果") { p ->
            val a = p.manual.artifacts.exportWorkspace()
            val cancelled = ArtifactFiles.saveDocument(p.manual.app, a, null)
            val b = artifact(p.tool.call("exportWorkspace"))
            val pending = p.tool.call("saveArtifact", obj("artifactId" to b.localId, "destination" to "file")).request!!
            check(p.tool.runner.claimSystemRequest(pending).status == MutationStatus.applied)
            val actual = ArtifactFiles.saveDocument(p.tool.app, p.tool.registry.artifactFor(pending), null)
            val result = p.tool.finish(pending, AgentNativeResult.ArtifactFinished(actual))
            val wrong = p.tool.call("saveArtifact", obj("artifactId" to b.localId, "destination" to "file")).request!!
            val rejected = p.tool.finish(wrong, AgentNativeResult.ArtifactFinished(ArtifactSystemResult(ArtifactSystemStatus.launched, "仅发起")), claim = true)
            p.same(cancelled.status.name, result.json.getString("status")) && rejected.state == ConversationToolState.failed && p.sameCore()
        }
    }

    /** Integration runs this phase with networking isolated, then stops the process before restoring networking. */
    @JvmStatic fun runSdkRoot(instrumentation: Instrumentation): JSONArray = runBlocking {
        val results = JSONArray()
        val context = instrumentation.targetContext
        val automation = instrumentation.uiAutomation
        val originalFlags = automation.serviceInfo.flags
        automation.serviceInfo = automation.serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
        }
        fun <T> main(block: () -> T): T = AtomicReference<T>().also { box -> instrumentation.runOnMainSync { box.set(block()) } }.get()
        fun views(view: View): List<com.amap.api.maps.MapView> = buildList {
            if (view is com.amap.api.maps.MapView) add(view)
            if (view is ViewGroup) for (index in 0 until view.childCount) addAll(views(view.getChildAt(index)))
        }
        fun nodes(): List<AccessibilityNodeInfo> = buildList {
            fun visit(node: AccessibilityNodeInfo) {
                if (!node.refresh()) return
                add(node)
                for (index in 0 until node.childCount) node.getChild(index)?.let(::visit)
            }
            automation.windows.mapNotNull { it.root }.filter { it.packageName?.toString() == context.packageName }.forEach(::visit)
        }
        fun visibleText(text: String) = nodes().firstOrNull { it.isVisibleToUser && it.isEnabled && it.text?.toString() == text }
        fun hasText(text: String) = visibleText(text) != null
        fun policyNode() = nodes().firstOrNull { it.isVisibleToUser &&
            (it.text?.toString()?.startsWith("地图由高德地图 Android SDK") == true || it.text?.toString() == "高德地图开放平台隐私权政策") }
        fun privacyViewport(): AccessibilityNodeInfo? {
            var node = policyNode()?.parent
            while (node != null) {
                if (node.isScrollable) return node
                node = node.parent
            }
            return null
        }
        fun privacyAncestors(): JSONArray {
            val output = JSONArray()
            var node = policyNode()?.parent
            while (node != null) {
                val current = node
                val bounds = Rect().also(current::getBoundsInScreen)
                output.put(obj("class" to current.className?.toString(), "scrollable" to current.isScrollable,
                    "bounds" to bounds.toShortString(), "actions" to JSONArray(current.actionList.map { it.id })))
                node = current.parent
            }
            return output
        }
        fun scene(activity: ComponentActivity): JSONObject {
            val texts = nodes().filter { it.isVisibleToUser && !it.isPassword && !it.isEditable }
                .mapNotNull { it.text?.toString()?.takeIf(String::isNotBlank) }.distinct().take(60)
            return obj("activeWindowPackage" to automation.rootInActiveWindow?.packageName?.toString(),
                "windowPackages" to JSONArray(automation.windows.mapNotNull { it.root?.packageName?.toString() }.distinct()),
                "visibleTexts" to JSONArray(texts), "sdkStatusTexts" to JSONArray(texts.filter { it.contains("地图") || it.contains("高德") }),
                "osFontScale" to context.resources.configuration.fontScale,
                "privacyAncestors" to privacyAncestors(),
                "activityFocused" to main { activity.hasWindowFocus() }, "lifecycle" to main { activity.lifecycle.currentState.name },
                "decorAttached" to main { activity.window.decorView.isAttachedToWindow })
        }
        suspend fun uiAwait(predicate: () -> Boolean): Boolean {
            val until = SystemClock.uptimeMillis() + 8000
            while (!predicate()) { if (SystemClock.uptimeMillis() >= until) return false; delay(25) }
            return true
        }
        fun add(id: String, passed: Boolean, observed: Any) {
            results.put(obj("id" to id, "passed" to passed, "observed" to observed))
        }
        try {
        for (operation in listOf("replace", "clear")) {
            val g = Graph(context)
            val sdk = AmapSdkSession { g.credentials.withCredential(Provider.AMapSdk) { it } }
            val secret = "0000000000000000000000000000cafe"
            check(g.credentials.writeCredential(Provider.AMapSdk, secret).accepted)
            val activity = instrumentation.startActivitySync(Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as ComponentActivity
            try {
                main {
                    activity.setContent {
                        WarmTheme(DisplayPreferences()) {
                            MapPage(activity, g.navigation, sdk, g.credentials, MapSelection("trip", "day"),
                                onSelectionChange = {}, onDetail = {}, onCompleteCoordinates = {}, onSettings = {},
                                onRoutes = { _, _ -> }, onConfigureServices = {}, modifier = Modifier.fillMaxSize())
                        }
                    }
                }
                val revealScrolls = JSONArray()
                val revealDeadline = SystemClock.uptimeMillis() + 8000
                var nextScrollAt = 0L
                while (visibleText("同意并显示地图") == null && SystemClock.uptimeMillis() < revealDeadline) {
                    val viewport = privacyViewport()
                    if (viewport != null && revealScrolls.length() < 3 && SystemClock.uptimeMillis() >= nextScrollAt) {
                        val bounds = Rect().also(viewport::getBoundsInScreen)
                        val moved = viewport.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                        revealScrolls.put(obj("target" to "sdk-privacy-viewport", "bounds" to bounds.toShortString(), "actionReturned" to moved))
                        instrumentation.waitForIdleSync()
                        nextScrollAt = SystemClock.uptimeMillis() + 250
                    }
                    delay(25)
                }
                var consentButton = visibleText("同意并显示地图")
                val consentVisible = consentButton != null
                while (consentButton != null && !consentButton.isClickable) consentButton = consentButton.parent
                val clicked = consentButton?.takeIf { it.isEnabled && it.isVisibleToUser }?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
                val constructed = consentVisible && clicked && uiAwait { main { views(activity.window.decorView).singleOrNull()?.isAttachedToWindow == true } }
                add("Q01-F24-root-" + operation + "-actual-view", constructed,
                    obj("consentButtonVisible" to consentVisible, "actualButtonAction" to clicked,
                        "mapViews" to main { views(activity.window.decorView).size }, "authenticationVerified" to false,
                        "revealScrolls" to revealScrolls))
                results.getJSONObject(results.length() - 1).getJSONObject("observed").put("scene", scene(activity))
                if (!constructed) continue
                val original = main { views(activity.window.decorView).single() }
                val before = g.credentials.revisions.value.getValue(Provider.AMapSdk)
                val blocker = File(g.root, "credentials.json.new").apply { mkdirs() }
                File(blocker, "occupied").writeText("Q01 preserves failed write evidence")
                val failedWrite = g.credentials.writeCredential(Provider.AMapSdk, "q01-uncommitted")
                instrumentation.waitForIdleSync()
                val unchangedAfterWrite = failedWrite.status == MutationStatus.save_failed &&
                    g.credentials.withCredential(Provider.AMapSdk) { it == secret } == true &&
                    g.credentials.revisions.value.getValue(Provider.AMapSdk) == before &&
                    main { views(activity.window.decorView).singleOrNull() === original && original.isAttachedToWindow }
                add("Q01-F24-root-" + operation + "-failed-write-preserves-view", unchangedAfterWrite,
                    obj("status" to failedWrite.status.name, "sameAttachedView" to main { original.isAttachedToWindow && original in views(activity.window.decorView) }))
                val failedClear = g.call("clearProviderKey", obj("provider" to "AMapSdk"))
                instrumentation.waitForIdleSync()
                val unchangedAfterClear = failedClear.state == ConversationToolState.failed &&
                    g.credentials.withCredential(Provider.AMapSdk) { it == secret } == true &&
                    g.credentials.revisions.value.getValue(Provider.AMapSdk) == before &&
                    main { views(activity.window.decorView).singleOrNull() === original && original.isAttachedToWindow }
                add("Q01-F24-root-" + operation + "-failed-clear-preserves-view", unchangedAfterClear,
                    obj("toolState" to failedClear.state.name, "sameAttachedView" to main { original.isAttachedToWindow && original in views(activity.window.decorView) }))
                check(blocker.renameTo(File(g.root, "failed-credential-write-evidence")))
                val changed = if (operation == "replace") g.credentials.writeCredential(Provider.AMapSdk, secret).accepted
                    else g.call("clearProviderKey", obj("provider" to "AMapSdk")).passed
                val expected = if (operation == "replace") "地图配置已变更，请重新启动应用后查看地图。" else "配置高德地图服务后显示地图"
                val removed = changed && uiAwait { hasText(expected) && main { views(activity.window.decorView).isEmpty() && !original.isAttachedToWindow } }
                add("Q01-F24-root-" + operation + "-revision-removes-old-view", removed,
                    obj("expectedRootTextVisible" to hasText(expected), "remainingMapViews" to main { views(activity.window.decorView).size },
                        "oldViewAttached" to main { original.isAttachedToWindow }, "changed" to changed,
                        "credentialState" to g.credentials.states.value.getValue(Provider.AMapSdk).name))
            } finally {
                main { activity.finish() }
                instrumentation.waitForIdleSync()
                g.close()
            }
        }
        results
        } finally { automation.serviceInfo = automation.serviceInfo.apply { flags = originalFlags } }
    }
}
