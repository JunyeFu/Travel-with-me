package me.travel.journal.repairs

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import me.travel.journal.*
import me.travel.journal.application.*
import me.travel.journal.data.*
import me.travel.journal.services.*
import me.travel.journal.ui.library.*
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject

/** Private synthetic input only. Interceptors return controlled responses without chain.proceed/network. */
object WarmLibraryChecks {
    private const val source = "第一天天坛，停留2小时。景山还没有决定哪天去。"
    private fun response(): JSONObject = obj("title_suggestion" to "用户原文草稿", "city" to "北京", "events" to JSONArray()
        .put(obj("day" to 1, "place_name" to "天坛", "source_quote" to "第一天天坛，停留2小时。", "note" to "用户备注",
            "time_facts" to obj("duration" to obj("min" to 120, "max" to 120)), "lnglat" to JSONArray(listOf(0, 0)), "fixedStart" to 540))
        .put(obj("day" to JSONObject.NULL, "place_name" to "景山", "source_quote" to "景山还没有决定哪天去。")))
    private fun candidate() = ImportActions.guideCandidate(response(), source, "北京")
    private fun event(draft: JSONObject) = ImportActions.allEvents(draft).first { it.getString("title") == "天坛" }
    private fun empty() = export(obj("trips" to JSONArray(), "activeTripId" to JSONObject.NULL))
    private fun actions(directory: File, seed: String = empty()): ImportActions {
        val workspace = WorkspaceStore(File(directory, "workspace.json"), File(directory, "restore.json")) { seed }
        return ImportActions(WorkspaceActions(workspace, PresentationStore(directory, AssetStore(directory))))
    }

    @JvmStatic fun pure(directory: File): JSONArray {
        val results = JSONArray()
        fun check(id: String, value: Boolean) { results.put(obj("id" to id, "passed" to value)) }
        val draft = candidate()
        val first = event(draft)
        check("B02-duration-candidate-kept-before-confirm", first.isNull("visit") && first.getJSONObject("sourceFacts").getJSONObject("duration").getDouble("min") == 120.0 &&
            first.getString("sourceQuote") == "第一天天坛，停留2小时。")
        val confirmed = confirmGuideDraft(JSONObject(draft.toString()))
        check("B02-duration-confirm-uses-existing-helper", event(confirmed).getJSONObject("visit").getDouble("min") == 120.0 &&
            event(confirmed).getJSONObject("visit").getString("source") == "guide" && first.isNull("visit"))
        val manual = JSONObject(draft.toString())
        event(manual).put("visit", obj("min" to 30, "max" to 45, "source" to "user"))
        check("B02-confirm-keeps-user-visit", event(confirmGuideDraft(manual)).getJSONObject("visit").getDouble("min") == 30.0)
        check("B02-unknown-stays-unscheduled-unresolved", draft.getJSONArray("unscheduled").length() == 1 &&
            ImportActions.allEvents(draft).all { it.isNull("fixedStart") } && draft.getJSONObject("locations").keys().asSequence().all {
                draft.getJSONObject("locations").getJSONObject(it).isNull("lnglat") && !draft.getJSONObject("locations").getJSONObject(it).optBoolean("resolved") })
        val invalid = response()
        invalid.getJSONArray("events").getJSONObject(0).getJSONObject("time_facts").getJSONObject("duration").put("max", 30)
        check("B02-invalid-duration-not-filled", event(ImportActions.guideCandidate(invalid, source, "北京")).optJSONObject("sourceFacts")?.has("duration") != true)
        val invented = response()
        invented.getJSONArray("events").getJSONObject(0).put("source_quote", "这句话不在原文里")
        val rejected = try { ImportActions.guideCandidate(invented, source, "北京"); false } catch (_: IllegalArgumentException) { true }
        check("B02-invented-quote-rejected", rejected)
        ImportActions.resizeDays(draft, 3)
        val id = first.getString("id")
        ImportActions.moveDraftEvent(draft, id, draft.getJSONArray("days").getJSONObject(2).getString("id"))
        ImportActions.resizeDays(draft, 1)
        check("B02-shrinking-days-keeps-events", ImportActions.allEvents(draft).size == 2 && objects(draft.getJSONArray("unscheduled")).any { it.getString("id") == id })
        val new = ImportActions.newDraft("任意名称🚆", "杭州", 5)
        check("B02-new-current-name-day-count", new.getString("title") == "任意名称🚆" && new.getJSONArray("days").length() == 5 &&
            objects(new.getJSONArray("days")).map { it.getString("id") }.distinct().size == 5)
        val client = actions(directory)
        val before = client.workspace.store.raw.value
        val example = ImportActions.exampleDraft()
        check("B02-figma-example-four-days-and-sixteen-locations",
            example.getString("title") == "北京四日慢旅行" &&
                objects(example.getJSONArray("days")).map { it.getString("title") } ==
                listOf("天坛与老城", "故宫与景山", "朝阳水岸", "颐和园") &&
                ImportActions.allEvents(example).size == 16 &&
                client.workspace.store.raw.value == before && !client.workspace.store.file.exists())
        val preview = client.previewJson(export(obj("trips" to JSONArray().put(new), "activeTripId" to new.getString("id"))), "输入文件")
        check("B02-parse-preview-no-formal-write", preview is ImportPreviewResult.Ready && client.workspace.store.raw.value == before && !client.workspace.store.file.exists())
        check("B02-invalid-json-does-not-change-workspace", client.previewJson("不是JSON", "非法文件") is ImportPreviewResult.Failed && client.workspace.store.raw.value == before)
        return results
    }

    @JvmStatic fun run(context: Context): JSONArray = runBlocking {
        val root = File(context.filesDir, "qa-warm-library").apply { mkdirs() }
        val results = pure(File(root, "pure-${uid()}"))
        fun check(id: String, value: Boolean) { results.put(obj("id" to id, "passed" to value)) }
        val directory = File(root, "crud-${uid()}").apply { mkdirs() }
        val client = actions(directory)
        val a = client.create("原行程", "北京", 2).entityId!!
        val original = client.workspace.store.raw.value
        val incomingTrip = ImportActions.newDraft("文件行程", "杭州", 3)
        val ready = client.previewJson(export(obj("trips" to JSONArray().put(incomingTrip), "activeTripId" to incomingTrip.getString("id"))), "合成文件") as ImportPreviewResult.Ready
        check("B02-preview-cancel-keeps-formal", client.confirmReplacement(ready.preview, false).accepted && client.workspace.store.raw.value == original && client.workspace.store.file.readText() == original)
        check("B02-confirm-and-reopen-json", client.confirmReplacement(ready.preview, true).accepted && actions(directory).workspace.store.snapshot()!!.getJSONArray("trips").getJSONObject(0).getString("id") == incomingTrip.getString("id"))
        val restore = client.previewRestorePoint() as ImportPreviewResult.Ready
        check("B02-restore-point-preview", restore.preview.tripNames == listOf("原行程"))
        check("B02-restore-confirm", client.confirmReplacement(restore.preview, true).accepted && actions(directory).workspace.store.snapshot()!!.getJSONArray("trips").getJSONObject(0).getString("id") == a)
        val conversation = ConversationStore(File(root, "names-${uid()}").apply { mkdirs() })
        val conversations = ConversationActions(conversation, client.workspace.store)
        val chat = conversations.create("独立会话名").entityId!!
        client.workspace.updateTrip(a, title = "修改后行程")
        check("B02-trip-rename-not-conversation", conversation.state.value!!.conversations.first { it.id == chat }.name == "独立会话名")
        client.create("二", "", 1); client.create("三", "", 1)
        val atLimit = client.workspace.store.raw.value
        check("B02-latest-three-limit", !client.create("四", "", 2).accepted && !client.adopt(candidate().toString(), emptySet()).accepted && client.workspace.store.raw.value == atLimit)
        objects(client.workspace.store.snapshot()!!.getJSONArray("trips")).forEach { client.workspace.deleteTrip(it.getString("id")) }
        check("B02-delete-last-real-empty", client.workspace.store.snapshot()!!.getJSONArray("trips").length() == 0 && client.workspace.store.snapshot()!!.isNull("activeTripId"))
        val declined = candidate()
        val declinedId = client.adopt(declined.toString(), emptySet()).entityId!!
        check("B02-unselected-duration-not-formal-visit", event(client.workspace.store.snapshot()!!.getJSONArray("trips").getJSONObject(0)).isNull("visit"))
        client.workspace.deleteTrip(declinedId)
        val accepted = candidate()
        val acceptedId = client.adopt(accepted.toString(), setOf(event(accepted).getString("id"))).entityId!!
        check("B02-selected-duration-only-after-adopt", acceptedId == accepted.getString("id") && event(client.workspace.store.snapshot()!!.getJSONArray("trips").getJSONObject(0)).getJSONObject("visit").getDouble("min") == 120.0)
        val blocked = File(root, "blocked-${uid()}").apply { writeText("blocked") }
        val failing = actions(blocked)
        check("B02-replacement-io-failure-keeps-formal", !failing.confirmReplacement(ready.preview, true).accepted && failing.workspace.store.snapshot()!!.getJSONArray("trips").length() == 0)
        results.putAll(replacementChecks(root))
        results.putAll(vmChecks(context, root))
        return@runBlocking results
    }

    private suspend fun replacementChecks(root: File): JSONArray {
        val results = JSONArray()
        fun check(id: String, value: Boolean) { results.put(obj("id" to id, "passed" to value)) }
        val directory = File(root, "replacement-${uid()}").apply { mkdirs() }
        val client = actions(directory)
        val previous = client.create("恢复点中的行程", "北京", 1).entityId!!
        val incoming = ImportActions.newDraft("当前行程", "杭州", 2)
        client.workspace.replaceWorkspace(obj("trips" to JSONArray().put(incoming), "activeTripId" to incoming.getString("id")), true)
        val before = client.workspace.store.raw.value
        val credentials = CredentialStore(File(directory, "credentials").apply { mkdirs() })
        val deepSeek = DeepSeekClient(credentials)
        val amap = AmapClient({ null })
        val holder = ViewModelStore()
        val model = ImportViewModel(SavedStateHandle())
        val pending = CompletableDeferred<MutationResult>()
        val called = CompletableDeferred<Pair<JSONObject, Boolean>>()
        val lateGate = CompletableDeferred<Unit>()
        var calls = 0
        try {
            withContext(Dispatchers.Main) {
                holder.put("import", model)
                model.bind(client, deepSeek, amap, "replace", "qa")
                model.restorePoint()
            }
            until { !model.state.busy && model.state.preview != null }
            val replace: suspend (JSONObject, Boolean) -> MutationResult = { candidate, savePoint ->
                calls++; called.complete(candidate to savePoint); pending.await()
            }
            withContext(Dispatchers.Main) { model.confirmPreview(replace); model.confirmPreview(replace) }
            val (candidate, savePoint) = withTimeout(5000) { called.await() }
            check("B02-replacement-delegates-once-and-awaits-host", calls == 1 && savePoint && model.state.busy &&
                candidate.getJSONArray("trips").getJSONObject(0).getString("id") == previous && client.workspace.store.raw.value == before)
            pending.complete(MutationResult(MutationStatus.save_failed, "宿主未提交"))
            until { !model.state.busy }
            check("B02-host-failure-keeps-preview-and-workspace", model.state.preview != null && model.state.message == "宿主未提交" &&
                !model.state.navigationPending && client.workspace.store.raw.value == before)
            withContext(Dispatchers.Main) {
                model.confirmPreview { value, save -> withContext(Dispatchers.IO) { client.workspace.replaceWorkspace(value, save) } }
            }
            until { !model.state.busy && model.state.preview == null }
            check("B02-host-success-does-not-navigate-or-reset-root", !model.state.navigationPending &&
                client.workspace.store.snapshot()!!.getJSONArray("trips").getJSONObject(0).getString("id") == previous)
            withContext(Dispatchers.Main) { model.restorePoint() }
            until { !model.state.busy && model.state.preview != null }
            val lateStarted = CompletableDeferred<Unit>()
            val lateReturned = CompletableDeferred<Unit>()
            withContext(Dispatchers.Main) {
                model.confirmPreview { _, _ ->
                    lateStarted.complete(Unit)
                    // Models an already started host operation whose completion belongs to Main.
                    withContext(NonCancellable) { lateGate.await() }
                    lateReturned.complete(Unit)
                    MutationResult(MutationStatus.save_failed, "旧页面结果")
                }
            }
            withTimeout(5000) { lateStarted.await() }
            withContext(Dispatchers.Main) {
                model.leave("replace")
                model.bind(client, deepSeek, amap, "next-entry", "qa")
            }
            lateGate.complete(Unit)
            withTimeout(5000) { lateReturned.await() }
            withContext(Dispatchers.Main) {
                check("B02-late-host-result-does-not-enter-new-library-flow", model.state.entryId == "next-entry" &&
                    model.state.message.isEmpty() && !model.state.busy && !model.state.navigationPending)
            }
        } finally {
            pending.complete(MutationResult(MutationStatus.save_failed))
            lateGate.complete(Unit)
            withContext(Dispatchers.Main) { holder.clear() }
        }
        return results
    }

    private suspend fun vmChecks(context: Context, root: File): JSONArray {
        val results = JSONArray()
        fun check(id: String, value: Boolean) { results.put(obj("id" to id, "passed" to value)) }
        val directory = File(root, "vm").apply { mkdirs() }
        writeAtomic(File(directory, "workspace.json"), empty())
        val client = actions(directory)
        val credentials = CredentialStore(File(root, "synthetic-credentials").apply { mkdirs() })
        credentials.writeCredential(Provider.DeepSeek, "synthetic-library-key")
        var requests = 0
        val scenario = AtomicReference("complete")
        val started = AtomicReference<CountDownLatch?>(null)
        val gate = AtomicReference<CountDownLatch?>(null)
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            requests++
            if (scenario.get() == "held") { started.get()?.countDown(); gate.get()?.await(4, TimeUnit.SECONDS) }
            val content = if (scenario.get() == "invalid") "不是JSON" else response().toString()
            fun frame(delta: JSONObject, finish: Any = JSONObject.NULL) = "data: " + obj("model" to "fixture-model", "choices" to JSONArray().put(
                obj("index" to 0, "delta" to delta, "finish_reason" to finish))) + "\n\n"
            val body = frame(obj("content" to content)) + if (scenario.get() == "truncated") "" else frame(JSONObject(), "stop") + "data: [DONE]\n\n"
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("QA")
                .body(body.toResponseBody("text/event-stream".toMediaType())).build()
        }.build()
        val amap = AmapClient({ null })
        val saved = SavedStateHandle()
        val holder = ViewModelStore()
        lateinit var model: ImportViewModel
        try {
            withContext(Dispatchers.Main) {
                model = ImportViewModel(saved); holder.put("import", model)
                model.bind(client, DeepSeekClient(credentials, http), amap, "library-qa", "qa", LibraryStage.import_trip, modelId = "explicit-fixture-model")
                model.guide(source); model.extract()
            }
            until { !model.state.busy && model.state.guideState == GuideState.ready }
            val draft = model.draft()!!
            check("B02-vm-completed-makes-draft-not-trip", requests == 1 && client.workspace.store.snapshot()!!.getJSONArray("trips").length() == 0 && event(draft).isNull("visit"))
            val unchangedDraft = model.state.draftJson
            withContext(Dispatchers.Main) { model.eventNote("stale-event-id", "不能覆盖新草稿") }
            check("B02-stale-note-event-keeps-current-draft", model.state.draftJson == unchangedDraft)
            withContext(Dispatchers.Main) {
                model.adoptDuration(event(draft).getString("id"), true); model.moreRest(true)
                model.guide(source + "长输入".repeat(30000))
            }
            model.flushDraft()
            check("B02-saved-state-holds-only-small-reference", saved.keys() == setOf("libraryEntryId") && saved.get<String>("libraryEntryId") == "library-qa" &&
                client.readDraft()!!.length > 60000)
            withContext(Dispatchers.Main) { holder.clear() }
            val restored = ImportViewModel(SavedStateHandle(mapOf("libraryEntryId" to "library-qa")))
            val restoredHolder = ViewModelStore()
            withContext(Dispatchers.Main) {
                restoredHolder.put("import", restored)
                restored.bind(client, DeepSeekClient(credentials, http), amap, "library-qa", "qa")
            }
            until { !restored.state.busy }
            check("B02-draft-reopen-keeps-duration-choice-rest-text", restored.state.moreRest && event(restored.draft()!!).getString("id") in restored.state.adoptedDurations &&
                restored.state.guide.length > 60000 && requests == 1)
            val handoff = withContext(Dispatchers.Main) { restored.prepareHandoff("library-qa", LibraryStage.adjust, draft.getString("id")) }
            check("B02-single-handoff-ticket", handoff && !withContext(Dispatchers.Main) { restored.prepareHandoff("library-qa", LibraryStage.adjust, draft.getString("id")) })
            withContext(Dispatchers.Main) { restored.cancelHandoff("library-qa"); restored.enter(LibraryStage.library) }
            check("B02-old-stage-cannot-launch-handoff", !withContext(Dispatchers.Main) { restored.prepareHandoff("library-qa", LibraryStage.adjust, draft.getString("id")) })
            withContext(Dispatchers.Main) { restored.enter(LibraryStage.adjust) }
            val missingAsset = uid()
            withContext(Dispatchers.Main) {
                restored.acceptDraftCover("wrong-entry", draft.getString("id"), missingAsset)
            }
            check("B02-late-cover-ignores-other-entry", restored.state.draftCoverAssetId == null)
            withContext(Dispatchers.Main) { restored.acceptDraftCover("library-qa", draft.getString("id"), missingAsset); restored.adopt() }
            until { !restored.state.busy && restored.state.createdTripId != null }
            val created = restored.state.createdTripId!!
            check("B02-cover-failure-retains-created-id-and-asset", restored.state.draftCoverAssetId == missingAsset && restored.state.draftJson != null &&
                client.workspace.store.snapshot()!!.getJSONArray("trips").length() == 1)
            // A real prepared image file is supplied after the first save failed; retry must only setCover.
            File(directory, "assets").mkdirs()
            File(File(directory, "assets"), missingAsset).writeBytes(android.util.Base64.decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jRZkAAAAASUVORK5CYII=", android.util.Base64.DEFAULT))
            withContext(Dispatchers.Main) { restored.retryCover() }
            until { !restored.state.busy && restored.state.navigationPending }
            check("B02-cover-retry-does-not-readopt", client.workspace.store.snapshot()!!.getJSONArray("trips").length() == 1 &&
                client.workspace.store.snapshot()!!.getJSONArray("trips").getJSONObject(0).getString("id") == created && restored.state.draftCoverAssetId == null &&
                restored.state.moreRestTripId == created)
            withContext(Dispatchers.Main) {
                restored.takeNavigation(); restored.menu(created); restored.openName("trip", "原名")
                restored.nameText("任意新名🚆"); restored.saveName()
            }
            until { !restored.state.busy && restored.state.stage == LibraryStage.library }
            check("B02-name-editor-returns-to-selected-menu", restored.state.menu && restored.state.selectedTripId == created &&
                client.workspace.store.snapshot()!!.getJSONArray("trips").getJSONObject(0).getString("title") == "任意新名🚆")
            restored.flushDraft()
            withContext(Dispatchers.Main) { restoredHolder.clear() }

            val noKey = CredentialStore(File(root, "unconfigured-${uid()}").apply { mkdirs() })
            val noKeyModel = ImportViewModel(SavedStateHandle())
            val noKeyHolder = ViewModelStore()
            withContext(Dispatchers.Main) {
                noKeyHolder.put("import", noKeyModel)
                noKeyModel.bind(client, DeepSeekClient(noKey, http), amap, "no-key", "qa", modelId = "explicit-fixture-model")
                noKeyModel.guide(source); noKeyModel.extract()
            }
            until { !noKeyModel.state.busy && noKeyModel.state.guideState == GuideState.not_configured }
            check("B02-no-key-no-request-no-fixed-draft", requests == 1 && noKeyModel.state.draftJson == null)
            noKeyModel.flushDraft()
            withContext(Dispatchers.Main) { noKeyHolder.clear() }
            val controlSaved = SavedStateHandle()
            val control = ImportViewModel(controlSaved)
            val controlHolder = ViewModelStore()
            withContext(Dispatchers.Main) {
                controlHolder.put("import", control)
                control.bind(client, DeepSeekClient(credentials, http), amap, "control", "qa", modelId = "explicit-fixture-model")
            }
            for (mode in listOf("invalid", "truncated")) {
                scenario.set(mode)
                withContext(Dispatchers.Main) { control.guide(source); control.extract() }
                until { !control.state.busy && control.state.guideState == GuideState.failed }
                check("B02-vm-$mode-never-adopted", control.state.draftJson == null && client.workspace.store.snapshot()!!.getJSONArray("trips").length() == 1)
            }
            for (mode in listOf("cancel", "edit")) {
                scenario.set("held"); started.set(CountDownLatch(1)); gate.set(CountDownLatch(1))
                withContext(Dispatchers.Main) { control.guide(source); control.extract() }
                val receiving = withContext(Dispatchers.IO) { started.get()!!.await(3, TimeUnit.SECONDS) }
                withContext(Dispatchers.Main) { if (mode == "cancel") control.cancelExtraction() else control.guide("新的攻略文本") }
                gate.get()!!.countDown()
                until { http.dispatcher.runningCallsCount() == 0 }
                check("B02-vm-$mode-rejects-late-draft", receiving && control.state.draftJson == null && !control.state.busy &&
                    control.state.guideState == if (mode == "cancel") GuideState.cancelled else GuideState.idle)
            }
            scenario.set("held"); started.set(CountDownLatch(1)); gate.set(CountDownLatch(1))
            withContext(Dispatchers.Main) { control.guide(source); control.extract() }
            withContext(Dispatchers.IO) { started.get()!!.await(3, TimeUnit.SECONDS) }
            control.flushDraft()
            withContext(Dispatchers.Main) { controlHolder.clear() }
            gate.get()!!.countDown()
            until { http.dispatcher.runningCallsCount() == 0 }
            val requestCount = requests
            val recovered = ImportViewModel(SavedStateHandle(mapOf("libraryEntryId" to "control")))
            val recoveredHolder = ViewModelStore()
            withContext(Dispatchers.Main) {
                recoveredHolder.put("import", recovered)
                recovered.bind(client, DeepSeekClient(credentials, http), amap, "control", "qa")
            }
            until { !recovered.state.busy }
            check("B02-restored-receiving-interrupted-no-auto-request", recovered.state.guideState == GuideState.interrupted && requests == requestCount && recovered.state.draftJson == null)
            val exampleBefore = client.workspace.store.raw.value
            withContext(Dispatchers.Main) {
                recovered.enter(LibraryStage.import_trip)
                recovered.importExample()
            }
            val exampleId = recovered.draft()!!.getString("id")
            check("B02-figma-example-opens-draft-without-network-or-formal-write",
                recovered.state.stage == LibraryStage.adjust && recovered.state.exampleDraft &&
                    client.workspace.store.raw.value == exampleBefore && requests == requestCount)
            withContext(Dispatchers.Main) { recovered.enter(recovered.state.draftBack) }
            check("B02-figma-example-back-keeps-draft-and-formal-unchanged",
                recovered.state.stage == LibraryStage.import_trip &&
                    recovered.draft()!!.getString("id") == exampleId && client.workspace.store.raw.value == exampleBefore)
            withContext(Dispatchers.Main) { recovered.enter(LibraryStage.adjust); recovered.adopt() }
            until { !recovered.state.busy && recovered.state.navigationPending }
            val savedExample = objects(client.workspace.store.snapshot()!!.getJSONArray("trips")).single { it.getString("id") == exampleId }
            check("B02-figma-example-create-uses-same-draft-and-only-confirmation",
                savedExample.getString("title") == "北京四日慢旅行" &&
                    ImportActions.allEvents(savedExample).size == 16 && recovered.state.draftJson == null && requests == requestCount)
            val beforeInput = client.workspace.store.raw.value
            scenario.set("complete")
            withContext(Dispatchers.Main) {
                recovered.takeNavigation()
                recovered.enter(LibraryStage.import_source)
                recovered.guide(source)
                recovered.extract()
            }
            until { !recovered.state.busy && recovered.state.guideState == GuideState.ready }
            check("B02-figma-real-source-opens-editor-reusing-control-transport",
                recovered.state.stage == LibraryStage.adjust_details && recovered.state.draftBack == LibraryStage.import_source &&
                    recovered.state.guide == source && client.workspace.store.raw.value == beforeInput && requests == requestCount + 1)
            val realEventId = event(recovered.draft()!!).getString("id")
            withContext(Dispatchers.Main) {
                recovered.eventNote(realEventId, "用户实填备注")
                recovered.eventStay(realEventId, 45)
                recovered.adoptDuration(realEventId, true)
                recovered.editDraftOptions("编辑后的行程", 4, realEventId, 4)
                recovered.previewEditedDraft()
            }
            val edited = event(recovered.draft()!!)
            check("B02-figma-preview-returns-to-editor-and-manual-stay-wins",
                recovered.state.stage == LibraryStage.adjust && recovered.state.draftBack == LibraryStage.adjust_details &&
                    recovered.draft()!!.getString("title") == "编辑后的行程" &&
                    objects(recovered.draft()!!.getJSONArray("days").getJSONObject(3).getJSONArray("events")).single().getString("id") == realEventId &&
                    edited.getString("note") == "用户实填备注" && edited.getJSONObject("visit").getInt("min") == 45 &&
                    event(confirmGuideDraft(recovered.draft()!!)).getJSONObject("visit").getString("source") == "user" &&
                    client.workspace.store.raw.value == beforeInput)
            withContext(Dispatchers.Main) {
                recovered.enter(recovered.state.draftBack)
                recovered.choosePlace(realEventId)
                recovered.closePlace()
            }
            check("B02-figma-cancel-place-leaves-selection-and-draft-unchanged",
                recovered.state.stage == LibraryStage.adjust_details && recovered.state.placeEventId == null &&
                    event(recovered.draft()!!).toString() == edited.toString() && requests == requestCount + 1)
            val returnedDraft = recovered.draft()!!
            val returnedId = returnedDraft.getString("id")
            val countBefore = client.workspace.store.snapshot()!!.getJSONArray("trips").length()
            kotlin.check(client.adopt(returnedDraft.toString(), emptySet()).entityId == returnedId)
            withContext(Dispatchers.Main) {
                recovered.returnFromConversation("control", returnedId, returnedDraft, missingAsset, adopted = true, coverSaved = false)
                recovered.openTrip(returnedId)
            }
            until { !recovered.state.busy && recovered.state.navigationPending }
            check("B02-open-created-trip-keeps-draft-with-pending-cover", recovered.state.createdTripId == returnedId &&
                recovered.state.draftCoverAssetId == missingAsset && recovered.draft()?.getString("id") == returnedId)
            kotlin.check(client.workspace.setCover(returnedId, missingAsset).accepted)
            withContext(Dispatchers.Main) {
                recovered.takeNavigation()
                recovered.returnFromConversation("control", returnedId, returnedDraft, missingAsset, adopted = true, coverSaved = true)
                recovered.openTrip(returnedId)
            }
            until { !recovered.state.busy && recovered.state.navigationPending }
            check("B02-open-adopted-trip-consumes-confirmed-draft", recovered.state.openTripId == returnedId &&
                recovered.state.createdTripId == null && recovered.state.draftJson == null && recovered.state.draftCoverAssetId == null &&
                client.workspace.store.snapshot()!!.getJSONArray("trips").length() == countBefore + 1 &&
                PresentationStore(directory, AssetStore(directory)).cover(returnedId) == missingAsset)
            withContext(Dispatchers.Main) { recoveredHolder.clear() }
        } finally { gate.get()?.countDown(); http.connectionPool.evictAll(); http.dispatcher.executorService.shutdown() }
        return results
    }
    private suspend fun until(done: () -> Boolean) = withTimeout(5000) { while (!done()) delay(10) }
    private fun JSONArray.putAll(other: JSONArray) { for (i in 0 until other.length()) put(other.getJSONObject(i)) }

    @JvmStatic fun main(args: Array<String>) {
        val results = pure(File("output/android-warm-20261117/library/pure-${uid()}"))
        println(results)
        kotlin.check((0 until results.length()).all { results.getJSONObject(it).getBoolean("passed") })
    }
}
