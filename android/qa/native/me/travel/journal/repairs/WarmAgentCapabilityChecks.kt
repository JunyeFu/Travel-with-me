package me.travel.journal.repairs

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import me.travel.journal.*
import me.travel.journal.agent.*
import me.travel.journal.application.*
import me.travel.journal.data.*
import me.travel.journal.platform.*
import me.travel.journal.services.*
import me.travel.journal.services.DeepSeekClient
import me.travel.journal.services.deepseek.DeepSeekToolCall
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject

/** Same synthetic initial facts, real manual Actions versus registered operations. No provider or system UI. */
object WarmAgentCapabilityChecks {
    private val target = ConversationContext("trip", "day")
    private fun fixture(): String {
        val locations = JSONObject()
        listOf("s", "a", "b", "e").forEachIndexed { i, id -> locations.put(id,
            obj("name" to id, "addr" to ("合成地址" + id), "city" to "测试城", "resolved" to true, "lnglat" to JSONArray(listOf(116.0 + i * .01, 40.0)))) }
        val events = JSONArray(listOf("a", "b").map { id -> obj("id" to id, "title" to id, "locationId" to id,
            "note" to "原备注", "visit" to obj("min" to 10, "max" to 20)) })
        val day = obj("id" to "day", "title" to "第一天", "events" to events,
            "plan" to obj("start" to obj("locationId" to "s", "minute" to 480), "end" to obj("locationId" to "e", "minute" to 1080)))
        val trip = obj("id" to "trip", "title" to "合成行程", "city" to "测试城", "locations" to locations,
            "days" to JSONArray().put(day).put(obj("id" to "day2", "title" to "第二天", "events" to JSONArray())), "unscheduled" to JSONArray())
        syncDayPlan(trip, day)
        return export(obj("trips" to JSONArray().put(trip).put(obj("id" to "other", "title" to "另一个真实行程", "city" to "测试城",
            "locations" to JSONObject(), "days" to JSONArray().put(obj("id" to "other-day", "title" to "另一天", "events" to JSONArray())), "unscheduled" to JSONArray())), "activeTripId" to "trip"))
    }

    private class Graph(val app: Context, seed: String, private val scope: ConversationContext = target) {
        val directory = File(app.filesDir, "qa-agent-capabilities/" + uid()).apply { mkdirs() }
        val workspace = WorkspaceStore(File(directory, "workspace.json"), File(directory, "restore.json")) { seed }
        val assets = AssetStore(directory)
        val presentation = PresentationStore(directory, assets)
        val actions = WorkspaceActions(workspace, presentation)
        val conversations = ConversationActions(ConversationStore(directory), workspace)
        val conversationId = conversations.create("工具同权", scope).entityId!!
        val days = DayPlanActions(workspace)
        val assessment = DayPlanService(workspace)
        val imports = ImportActions(actions)
        val artifacts = ArtifactActions(app, workspace, presentation)
        val profileStore = ProfileStore(directory, assets)
        val profiles = ProfileActions(profileStore)
        val credentials = CredentialStore(directory)
        private val preferenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val preferences = PreferencesStore(PreferenceDataStoreFactory.create(scope = preferenceScope,
            produceFile = { File(directory, "preferences.preferences_pb") }))
        val media = MediaActions(directory, assets, actions, presentation, profileStore)
        val routes = DayRouteActions(workspace)
        val journeys = DayJourneyActions(workspace, routes, DayJourneyStore(directory))
        val registry = ToolRegistry(actions, presentation, conversations, days, assessment, imports, artifacts, media,
            profiles, preferences, credentials, NavigationActions(workspace, preferences), routes, journeys)
        val tools = AgentTools(actions, assessment, media, credentials, registry)
        val runner = AgentRunner(conversations, actions, assessment, media, credentials,
            DeepSeekClient(credentials, okhttp3.Call.Factory { throw AssertionError("Native local action must not call a model") }), registry)

        suspend fun call(name: String, args: JSONObject): AgentToolResult {
            val started = runner.runTool(conversationId, name, args, scope)
            kotlin.check(started.accepted) { "A03 local action " + name + ": " + started.message }
            return readResult(requireNotNull(started.entityId))
        }
        suspend fun finish(request: AgentSystemRequest, receipt: AgentNativeResult): AgentToolResult {
            runner.resume(request, "", receipt)
            return readResult(request.runId)
        }
        suspend fun openHandoff(name: String, args: JSONObject): AgentSystemRequest {
            val request = requireNotNull(call(name, args).waiting)
            check(runner.claimSystemRequest(request).status == MutationStatus.applied)
            check(finish(request, AgentNativeResult.Opened).json.getString("status") == "launched")
            check(!runner.isPending(request))
            return request
        }
        private suspend fun readResult(runId: String): AgentToolResult {
            try {
                withTimeout(8000) {
                    while (true) {
                        val progress = runner.state.value[conversationId]
                        if (progress?.runId == runId && progress.phase in setOf(AgentPhase.completed, AgentPhase.waiting_user, AgentPhase.failed, AgentPhase.cancelled)) break
                        kotlin.check(progress?.phase != AgentPhase.needs_verification) { "A03 unexpected unknown result: " + progress?.message }
                        delay(5)
                    }
                }
            } catch (timeout: TimeoutCancellationException) {
                throw IllegalStateException("A03 local action timed out: " + runner.state.value[conversationId], timeout)
            }
            val c = conversations.store.state.value!!.conversations.first { it.id == conversationId }
            val tool = c.tools.last { it.runId == runId }
            kotlin.check(tool.state != ConversationToolState.completed || c.runs.first { it.id == runId }.state in
                setOf(ConversationRunState.completed, ConversationRunState.cancelled)) { "Local action unexpectedly continued a model request" }
            return AgentToolResult(JSONObject(requireNotNull(tool.result)), runner.systemRequests.value.firstOrNull { it.runId == runId },
                failed = tool.state == ConversationToolState.failed)
        }
        fun core() = workspace.snapshot()!!.toString()
        suspend fun close() { runner.cancelAllAndJoin(); preferenceScope.cancel() }
    }

    @JvmStatic fun runRework(app: Context): JSONArray = runBlocking {
        val results = JSONArray()
        fun record(id: String, passed: Boolean, observed: JSONObject) {
            results.put(obj("id" to id, "passed" to passed, "observed" to observed))
        }
        val places = Graph(app, fixture())
        val requests = mutableListOf<Pair<String?, String?>>()
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val url = request.url
            requests += url.queryParameter("keywords") to url.queryParameter("city")
            val body = when (url.encodedPath) {
                "/v3/assistant/inputtips" -> """{"status":"1","tips":[{"id":"branch-a","name":"北京图书馆","address":"分馆甲","location":"116.70,39.90"},{"id":"branch-b","name":"北京图书馆","address":"分馆乙","location":"116.72,39.91"}]}"""
                "/v3/place/detail" -> """{"status":"1","pois":[{"id":"branch-b","name":"北京图书馆","address":"分馆乙","cityname":"北京市","location":"116.72,39.91"}]}"""
                else -> error("unexpected route")
            }
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("controlled")
                .body(body.toResponseBody("application/json".toMediaType())).build()
        }.build()
        try {
            val g = places
            val before = g.core()
            val args = obj("tripId" to "trip", "dayId" to "day", "eventId" to "a", "name" to "北京图书馆", "city" to "北京市")
            val waiting = requireNotNull(g.call("requestPlaceBinding", args).waiting)
            val input = g.registry.placeInputFor(waiting)
            check(g.runner.claimSystemRequest(waiting).status == MutationStatus.applied)
            val client = AmapClient({ "a03-synthetic" }, http)
            val candidates = (client.suggestPlaces(input) as AmapResult.Ready).value
            val selected = (client.resolvePlace(candidates.single { it.id == "branch-b" }) as AmapResult.Ready).value
            val draftOnly = before == g.core()
            val bound = g.finish(waiting, AgentNativeResult.PlaceSelected(selected)).json.getJSONObject("data")
            val trip = g.workspace.snapshot()!!.getJSONArray("trips").getJSONObject(0)
            val event = ImportActions.allEvents(trip).first { it.getString("id") == "a" }
            val current = trip.getJSONObject("locations").getJSONObject(event.getString("locationId"))
            record("A03-F06-dialog-prefill-controlled-candidates-and-bind",
                requests == listOf("北京图书馆" to "北京市", null to null) && candidates.size == 2 && draftOnly &&
                    bound.getString("poiId") == "branch-b" && bound.getString("eventId") == "a" &&
                    bound.getString("placeName") == current.getString("name") && current.getString("poiId") == "branch-b",
                obj("query" to input.keywords, "city" to input.city, "candidateCount" to candidates.size,
                    "formalUnchangedBeforeSelection" to draftOnly, "bound" to bound))
        } finally { places.close(); http.dispatcher.executorService.shutdown() }

        val drafts = Graph(app, export(obj("trips" to JSONArray(), "activeTripId" to JSONObject.NULL)), ConversationContext.Global)
        try {
            val g = drafts
            val before = g.core()
            val source = "第一天去故宫，停留30分钟"
            val extraction = requireNotNull(g.call("extractGuide", obj("guide" to source, "city" to "北京")).waiting)
            check(g.runner.claimSystemRequest(extraction).status == MutationStatus.applied)
            val extracted = obj("title_suggestion" to "北京行程", "events" to JSONArray().put(obj(
                "place_name" to "故宫", "source_quote" to source, "day" to 1,
                "time_facts" to obj("duration" to obj("min" to 30, "max" to 30)))))
            val original = g.finish(extraction, AgentNativeResult.GuideExtracted(extracted.toString())).json.getJSONObject("data").getJSONObject("draft")
            val oldCard = g.conversations.store.state.value!!.conversations.single().cards.last()
            val id = original.getString("id")
            val eventId = ImportActions.allEvents(original).single().getString("id")
            val resized = g.call("resizeTripDraft", obj("draftId" to id, "days" to 3)).json.getJSONObject("data").getJSONObject("draft")
            val latestDayId = resized.getJSONArray("days").getJSONObject(2).getString("id")
            val moved = g.call("moveTripDraftEvent", obj("draftId" to id, "eventId" to eventId, "targetDayId" to latestDayId))
                .json.getJSONObject("data").getJSONObject("draft")
            val noFormalEdits = g.core() == before && g.registry.resolveCardAction(oldCard, "resize-trip-draft")?.draftJson == moved.toString()
            val cancelledPhoto = requireNotNull(g.call("requestDraftCoverPhoto", obj("draftId" to id)).waiting)
            check(g.finish(cancelledPhoto, AgentNativeResult.Cancelled).json.getString("status") == "cancelled")
            check(g.registry.resolveCardAction(oldCard, "preview-trip-draft")?.draftCoverAssetId == null)
            val request = requireNotNull(g.call("requestDraftCoverPhoto", obj("draftId" to id)).waiting)
            check(g.runner.claimSystemRequest(request).status == MutationStatus.applied)
            val sessionId = requireNotNull(request.sessionId)
            val sourceFile = File(g.directory, "draft-cover.png")
            val bitmap = Bitmap.createBitmap(360, 240, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(0xff93563a.toInt())
            sourceFile.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            check(g.media.markPickerLaunched(sessionId).accepted)
            check(g.media.acceptPickedPhoto(sessionId, app.contentResolver, Uri.fromFile(sourceFile)).accepted)
            check(g.media.updateCrop(sessionId, CropTransform(quarterTurns = 1, fineDegrees = 5.0)).accepted)
            check(g.media.previewCrop(sessionId).accepted)
            val preview = checkNotNull(g.media.current(sessionId))
            val actualCrop = g.media.applyCrop(sessionId) as MediaApplyResult.Prepared
            val prepared = g.finish(request, AgentNativeResult.Completed).json.getJSONObject("data")
            val dimensions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(g.assets.file(actualCrop.assetId).path, dimensions)
            val cancelled = requireNotNull(g.call("adoptTripDraft", obj("draftId" to id)).waiting)
            val beforeCancel = g.registry.tripDraftDetailsFor(cancelled)
            check(g.finish(cancelled, AgentNativeResult.Cancelled).json.getString("status") == "cancelled")
            val retained = g.registry.resolveCardAction(oldCard, "preview-trip-draft")
            val retainedAfterCancel = g.core() == before && retained?.draftJson == moved.toString() &&
                retained?.draftCoverAssetId == actualCrop.assetId && g.presentation.cover(id) == null
            record("A03-F01-F11-same-draft-resize-move-and-cancel",
                noFormalEdits && retainedAfterCancel && moved.getString("id") == id && resized.getString("id") == id &&
                    moved.getJSONArray("days").length() == 3 &&
                    moved.getJSONArray("days").getJSONObject(2).getJSONArray("events").getJSONObject(0).getString("id") == eventId,
                obj("draftId" to id, "days" to 3, "eventId" to eventId, "destinationDayId" to latestDayId,
                    "formalUnchangedThroughCancel" to retainedAfterCancel))
            val adopt = requireNotNull(g.call("adoptTripDraft", obj("draftId" to id)).waiting)
            val adopted = g.finish(adopt, AgentNativeResult.TripDraftAccepted(setOf(eventId))).json.getJSONObject("data")
            val formal = g.workspace.snapshot()!!.getJSONArray("trips").getJSONObject(0)
            val savedEvent = formal.getJSONArray("days").getJSONObject(2).getJSONArray("events").getJSONObject(0)
            record("A03-F16-rotated-draft-cover-applies-with-latest-adoption",
                preview.request.target == MediaTarget.DraftCover(id) && preview.request.ratio == CropRatio.Cover &&
                    preview.transform.quarterTurns == 1 && preview.transform.fineDegrees == 5.0 &&
                    dimensions.outWidth > 0 && dimensions.outWidth * 7 == dimensions.outHeight * 18 &&
                    prepared.getString("coverAssetId") == actualCrop.assetId && beforeCancel.coverAssetId == actualCrop.assetId &&
                    adopted.getString("tripId") == id && g.presentation.cover(id) == actualCrop.assetId &&
                    savedEvent.getString("id") == eventId && savedEvent.getJSONObject("visit").getInt("min") == 30,
                obj("draftId" to id, "cropWidth" to dimensions.outWidth, "cropHeight" to dimensions.outHeight,
                    "quarterTurns" to preview.transform.quarterTurns, "fineDegrees" to preview.transform.fineDegrees,
                    "savedCoverMatches" to (g.presentation.cover(id) == actualCrop.assetId)))
        } finally { drafts.close() }

        val native = Graph(app, fixture())
        try {
            val g = native
            suspend fun finish(request: AgentSystemRequest, receipt: AgentHandoffReceipt, status: String): Boolean {
                val result = g.runner.completeNativeHandoff(request, receipt)
                val c = ConversationStore(g.directory).state.value!!.conversations.first { it.id == g.conversationId }
                val tool = c.tools.single { it.runId == request.runId && it.call.id == request.toolCallId }
                val card = c.cards.single { it.id == request.runId + ":" + request.toolCallId }
                val message = c.messages.single { it.runId == request.runId && it.role == ConversationRole.tool && it.toolCallId == request.toolCallId }
                return result.status == MutationStatus.applied && tool.effectId == request.effectId && card.state == status &&
                    card.dataJson == tool.result && message.text == tool.result &&
                    c.runs.single { it.id == request.runId }.state == ConversationRunState.cancelled &&
                    !g.runner.continueSavedResult(g.conversationId, request.runId, "").accepted
            }
            val before = g.core()
            val provider = Provider.AMapWeb
            val keyFixture = "a03-controlled-native-credential"
            check(g.credentials.writeCredential(provider, keyFixture).accepted)
            val nativeTest = OkHttpClient.Builder().addInterceptor { chain ->
                val request = chain.request()
                val fixture = if (request.url.queryParameter("keywords") == "故宫") """{"status":"1","tips":[]}"""
                    else """{"status":"0","infocode":"10001"}"""
                Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("controlled")
                    .body(fixture.toResponseBody("application/json".toMediaType())).build()
            }.build()
            val connection = AmapClient({ g.credentials.withCredential(provider) { it } }, nativeTest)
            try {
                val passed = g.openHandoff("testConnection", obj("provider" to provider.name))
                val stateAfterOpen = g.conversations.store.state.value
                val success = AgentHandoffReceipt.ConnectionTestFinished(provider, AgentConnectionOutcome.connected)
                val wrong = !g.runner.completeNativeHandoff(passed.copy(effectId = uid()), success).accepted &&
                    !g.runner.completeNativeHandoff(passed, success.copy(provider = Provider.DeepSeek)).accepted &&
                    !g.runner.completeNativeHandoff(passed.copy(sourceRoute = "different"), success).accepted &&
                    stateAfterOpen == g.conversations.store.state.value
                check(connection.suggestPlaces(AmapPlaceInput("故宫", "北京")) is AmapResult.Ready)
                val recorded = finish(passed, success, "tested")
                val after = g.conversations.store.state.value
                val duplicate = !g.runner.completeNativeHandoff(passed, success).accepted && after == g.conversations.store.state.value
                val cancelled = g.openHandoff("testConnection", obj("provider" to provider.name))
                val didCancel = finish(cancelled, success.copy(outcome = AgentConnectionOutcome.cancelled), "cancelled")
                val failed = g.openHandoff("testConnection", obj("provider" to provider.name))
                check(connection.suggestPlaces(AmapPlaceInput("失败对照")) is AmapResult.Failed)
                val didFail = finish(failed, success.copy(outcome = AgentConnectionOutcome.failed), "failed")
                val sdk = g.openHandoff("testConnection", obj("provider" to Provider.AMapSdk.name))
                val sdkAuthorized = AgentHandoffReceipt.ConnectionTestFinished(Provider.AMapSdk, AgentConnectionOutcome.authorized)
                val sdkRecorded = finish(sdk, sdkAuthorized, "tested")
                val afterSdk = g.conversations.store.state.value
                val sdkDuplicateRejected = !g.runner.completeNativeHandoff(sdk, sdkAuthorized).accepted &&
                    afterSdk == g.conversations.store.state.value
                record("A03-F24-native-test-receipts-safe-owned-and-durable",
                    recorded && didCancel && didFail && wrong && duplicate && sdkRecorded && sdkDuplicateRejected && g.core() == before &&
                        !g.conversations.store.file.readText().contains(keyFixture),
                    obj("completed" to recorded, "cancelled" to didCancel, "failed" to didFail,
                        "wrongOwnerRejected" to wrong, "duplicateRejected" to duplicate,
                        "sdkAuthorizationRecorded" to sdkRecorded, "sdkDuplicateRejected" to sdkDuplicateRejected))
            } finally { nativeTest.dispatcher.executorService.shutdown() }

            val importArgs = obj("operation" to "importJson")
            val cancelImport = g.openHandoff("manageWorkspace", importArgs)
            val importCancelled = finish(cancelImport, AgentHandoffReceipt.WorkspaceFinished(AgentWorkspaceOperation.importJson, AgentWorkspaceOutcome.cancelled), "cancelled")
            val failedImport = g.openHandoff("manageWorkspace", importArgs)
            check(g.imports.previewJson("not json", "invalid.json") is ImportPreviewResult.Failed)
            val importFailed = finish(failedImport, AgentHandoffReceipt.WorkspaceFinished(AgentWorkspaceOperation.importJson, AgentWorkspaceOutcome.failed), "failed")
            val beforeConfirmed = g.core() == before
            val importRequest = g.openHandoff("manageWorkspace", importArgs)
            val other = requireNotNull(g.conversations.create("旧执行", target).entityId)
            check(g.runner.runTool(other, "deleteTrip", obj("tripId" to "trip"), target).accepted)
            val old = withTimeout(8000) { g.runner.systemRequests.first { list -> list.any { it.conversationId == other } }.first { it.conversationId == other } }
            val empty = export(obj("trips" to JSONArray(), "activeTripId" to JSONObject.NULL))
            val incoming = (g.imports.previewJson(empty, "empty.json") as ImportPreviewResult.Ready).preview
            g.runner.cancelAllAndJoin()
            check(g.journeys.clearForWorkspaceReplacement().accepted)
            check(g.media.beginWorkspaceReplacement().durable)
            val replaced = try { g.imports.confirmReplacement(incoming, confirmed = true) }
                finally { check(g.media.endWorkspaceReplacement().accepted) }
            val importReceipt = AgentHandoffReceipt.WorkspaceFinished(AgentWorkspaceOperation.importJson, AgentWorkspaceOutcome.applied)
            val wrongOperation = !g.runner.completeNativeHandoff(importRequest, importReceipt.copy(operation = AgentWorkspaceOperation.fullRestore)).accepted
            val imported = finish(importRequest, importReceipt, "imported")
            val idleOld = !g.runner.isPending(old) && !g.runner.resume(old, "", AgentNativeResult.Confirmed).accepted
            record("A03-F12-json-import-receipts-and-replacement-gate",
                importCancelled && importFailed && beforeConfirmed && replaced.status == MutationStatus.applied &&
                    idleOld && wrongOperation && imported && g.workspace.snapshot()!!.getJSONArray("trips").length() == 0,
                obj("cancelled" to importCancelled, "failed" to importFailed, "imported" to imported,
                    "oldExecutionStopped" to idleOld, "wrongOperationRejected" to wrongOperation))
        } finally { native.close() }

        val backup = Graph(app, fixture())
        try {
            val g = backup
            val actions = BackupActions(g.directory, g.workspace, g.presentation)
            val bytes = ByteArrayOutputStream().also(actions::exportFullBackup).toByteArray()
            val original = g.core()
            check(g.actions.updateTrip("trip", title = "变更后").accepted)
            val priorToRestore = g.core()
            val receipt = AgentHandoffReceipt.WorkspaceFinished(AgentWorkspaceOperation.fullRestore, AgentWorkspaceOutcome.applied)
            val cancelled = g.openHandoff("previewFullRestore", JSONObject())
            val cancelWritten = g.runner.completeNativeHandoff(cancelled, receipt.copy(outcome = AgentWorkspaceOutcome.cancelled)).accepted
            val failed = g.openHandoff("previewFullRestore", JSONObject())
            val invalidZip = try { "invalid ZIP".byteInputStream().use { actions.previewFullRestore(it, "invalid.zip") }; false }
                catch (_: IOException) { true }
            val failureWritten = invalidZip && g.runner.completeNativeHandoff(failed, receipt.copy(outcome = AgentWorkspaceOutcome.failed)).accepted
            val unchanged = g.core() == priorToRestore
            val request = g.openHandoff("previewFullRestore", JSONObject())
            val preview = bytes.inputStream().use { actions.previewFullRestore(it, "original.zip") }
            g.runner.cancelAllAndJoin()
            check(g.journeys.clearForWorkspaceReplacement().accepted)
            check(g.media.beginWorkspaceReplacement().durable)
            val applied = try { actions.confirmFullRestore(preview.id) }
                finally { check(g.media.endWorkspaceReplacement().accepted) }
            val written = applied.restored && g.runner.completeNativeHandoff(request, receipt).status == MutationStatus.applied
            val reopened = ConversationStore(g.directory).state.value!!.conversations.single()
            record("A03-F29-full-restore-actual-outcome-to-origin-card", cancelWritten && failureWritten && unchanged &&
                reopened.cards.single { it.runId == cancelled.runId }.state == "cancelled" &&
                reopened.cards.single { it.runId == failed.runId }.state == "failed" && written && g.core() == original &&
                reopened.cards.single { it.runId == request.runId }.state == "restored" &&
                reopened.runs.single { it.id == request.runId }.state == ConversationRunState.cancelled && g.runner.systemRequests.value.isEmpty(),
                obj("cancelled" to cancelWritten, "invalidZipFailed" to failureWritten, "coreUnchangedUntilConfirm" to unchanged,
                    "restoredByBackupActions" to applied.restored, "receiptSaved" to written, "originalCoreRestored" to (g.core() == original)))
        } finally { backup.close() }

        val file = Graph(app, fixture(), ConversationContext("trip"))
        try {
            val g = file
            val scopes = listOf(null to "trip", "day" to "day", "" to "unscheduled")
            val observations = JSONArray()
            val passed = scopes.map { (dayId, kind) ->
                val args = obj("tripId" to "trip", "notes" to true, "transport" to false, "unscheduled" to false)
                dayId?.let { args.put("dayId", it) }
                val result = g.call("renderLongImage", args).json.getJSONObject("data")
                val scope = result.getJSONObject("exportScope")
                val stored = g.conversations.store.state.value!!.conversations.single().cards.last()
                val ref = requireNotNull(g.registry.resolveCardAction(stored, "preview-artifact")?.artifact)
                val uri = Uri.parse(ref.contentUri)
                val image = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                app.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, image) }
                val identity = listOf("save-artifact", "share-artifact").all { g.registry.resolveCardAction(stored, it)?.artifact == ref }
                observations.put(obj("scope" to scope, "mimeType" to image.outMimeType, "width" to image.outWidth, "sameFile" to identity))
                identity && scope.getString("kind") == kind && scope.opt("dayId").let { if (dayId == null) it == JSONObject.NULL else it == dayId } &&
                    result.getString("fileType") == "PNG" && ref.mimeType == "image/png" && image.outMimeType == ref.mimeType && image.outWidth > 0
            }.all { it }
            record("A03-F14-actual-PNG-scopes-one-file-per-card", passed, obj("files" to observations))
        } finally { file.close() }
        results
    }

    @JvmStatic fun runVerifiedRoute(app: Context): JSONArray = runBlocking {
        val results = JSONArray()
        val route = Graph(app, fixture())
        try {
            verifiedRouteChecks(route) { id, passed -> results.put(obj("id" to id, "passed" to passed)) }
        } finally { route.close() }
        results
    }

    private suspend fun verifiedRouteChecks(route: Graph, record: (String, Boolean) -> Unit): JSONObject {
        val preview = route.call("prepareDayRoute", obj("tripId" to "trip", "dayId" to "day"))
        record("A03-verified-two-via-prepared-without-test-candidate",
            preview.json.getJSONObject("data").getString("status") == "prepared" && preview.waiting == null &&
                !preview.json.toString().contains("testCandidate"))
        route.call("startDayJourney", obj("tripId" to "trip", "dayId" to "day"))
        val journey = route.journeys.current("trip", "day").journey!!
        val ids = obj("tripId" to "trip", "dayId" to "day", "journeyId" to journey.id, "expectedStopId" to journey.currentStop!!.stopId)
        val launch = route.call("launchNextLeg", ids)
        kotlin.check(route.runner.claimSystemRequest(launch.waiting!!).status == MutationStatus.applied)
        val next = route.registry.navigationRequest(launch.waiting!!)
        val launched = route.finish(launch.waiting, AgentNativeResult.NavigationFinished(AgentLaunchOutcome.launched))
        record("A03-single-leg-launch-does-not-advance-with-whole-route-prepared", next is PreparedNavigation.Ready && launched.json.getString("status") == "launched" &&
            route.journeys.current("trip", "day").journey!!.outcomes.isEmpty())
        return ids
    }

    @JvmStatic fun run(app: Context): JSONArray = runBlocking {
        val results = JSONArray()
        fun check(id: String, passed: Boolean) { results.put(obj("id" to id, "passed" to passed)) }
        val seed = fixture()
        val manual = Graph(app, seed)
        val agent = Graph(app, seed)
        try {
            val names = objects(agent.registry.definitions()).map { it.getJSONObject("function").getString("name") }
            check("A03-static-known-tools-no-recursive-send-save", names.size == names.distinct().size &&
                names.none { it in setOf("sendMessage", "save", "executeCode", "openUrl") } &&
                names.containsAll(listOf("createTrip", "exportFullBackup", "launchNextLeg", "updateDisplayPreferences")))

            val fields = obj("title" to "改名后的活动", "note" to "保留原备注", "visit" to obj("min" to 30, "max" to 45), "fixedStart" to 600)
            val a = manual.actions.updateEvent("trip", "day", "a", fields)
            val b = agent.call("updateEvent", obj("tripId" to "trip", "dayId" to "day", "eventId" to "a", "fields" to fields))
            check("A03-event-fields-manual-tool-same-facts", a.accepted && !b.failed && manual.core() == agent.core())

            manual.actions.moveEvent("trip", "day", "b", "day2", 0)
            val moved = agent.call("moveEvent", obj("tripId" to "trip", "dayId" to "day", "eventId" to "b", "targetDayId" to "day2", "index" to 0))
            val moveCard = agent.conversations.store.state.value!!.conversations.first { it.id == agent.conversationId }.cards.last()
            check("A03-move-event-order-and-reference-parity", manual.core() == agent.core() &&
                moved.json.getJSONObject("data").getString("dayId") == "day2" && agent.registry.resolveCardAction(moveCard, "open-trip")?.dayId == "day2")

            val draft = DayScheduleDraft(DayPlanKey("trip", "day")).apply { mode(DayLegKey("start", "a"), "driving") }
            manual.days.saveSchedule(draft)
            agent.call("setLegMode", obj("tripId" to "trip", "dayId" to "day", "from" to "start", "to" to "a", "mode" to "driving"))
            check("A03-leg-mode-manual-tool-parity", manual.core() == agent.core())

            val original = manual.days.boundaries(manual.days.snapshot(DayPlanKey("trip", "day"))!!)
            manual.days.saveBoundaries(DayPlanKey("trip", "day"), DayBoundaryDraft(original, original.copy(deadline = "19:00")))
            agent.call("updateDayPlan", obj("tripId" to "trip", "dayId" to "day", "deadline" to "19:00"))
            check("A03-partial-day-boundary-parity", manual.core() == agent.core())

            val actual = agent.call("evaluateDay", obj("tripId" to "trip", "dayId" to "day"))
            check("A03-assessment-is-shared-program-result", actual.json.getJSONObject("data").toString() == manual.assessment.evaluateDay("trip", "day").toJson().toString())

            manual.profiles.updateAgentProfile("旅行搭档")
            agent.call("updateAgentProfile", obj("name" to "旅行搭档"))
            check("A03-profile-name-manual-tool-parity", manual.profileStore.raw.value == agent.profileStore.raw.value)

            val display = DisplayPreferences(1.15f, .94f, CardDensity.roomy, 12, 16)
            manual.preferences.applyDisplayPreferences(display)
            agent.call("updateDisplayPreferences", obj("fontScale" to 1.15, "cardWidthRatio" to .94,
                "cardDensity" to "roomy", "horizontalGapDp" to 12, "verticalGapDp" to 16))
            check("A03-display-five-fields-manual-tool-parity", manual.preferences.display.first() == agent.preferences.display.first() &&
                agent.preferences.navigationMode.first() == "driving")

            val beforeInvalid = agent.core()
            val owner = AgentSystemRequest(agent.conversationId, "unexecuted", "call", "effect", AgentSystemKind.page, "explore")
            val wrongScope = runCatching { agent.tools.execute("updateTrip", """{"tripId":"other","title":"不应保存"}""", target, owner) }.isFailure
            val unknown = agent.tools.execute("executeCode", "{}", target, owner)
            val confirmedByModel = runCatching { agent.tools.execute("deleteTrip", """{"tripId":"trip","confirmed":true}""", target, owner) }.isFailure
            check("A03-wrong-scope-unknown-and-model-confirmation-no-write", wrongScope && unknown.failed && confirmedByModel && agent.core() == beforeInvalid)

            val badPreference = runCatching { agent.tools.execute("setLegMode", """{"tripId":"trip","dayId":"day","from":"start","to":"a","mode":"walking","transitPreference":"subway"}""", target, owner) }.isFailure
            val badIcon = runCatching { agent.tools.execute("upsertCustomInfo", """{"tripId":"trip","dayId":"day","eventId":"a","iconId":"model-code","name":"x","value":"y"}""", target, owner) }.isFailure
            check("A03-external-preference-and-icon-rejected", badPreference && badIcon && agent.core() == beforeInvalid)

            val pending = agent.call("removeEvent", obj("tripId" to "trip", "dayId" to "day", "eventId" to "a"))
            check("A03-delete-requires-native-confirmation", pending.waiting?.kind == AgentSystemKind.confirmation && agent.core() == beforeInvalid)
            manual.actions.removeEvent("trip", "day", "a")
            val deleted = agent.finish(pending.waiting!!, AgentNativeResult.Confirmed)
            check("A03-confirmed-delete-manual-tool-parity", !deleted.failed && manual.core() == agent.core())

            val exported = agent.call("exportWorkspace", JSONObject())
            val file = exported.json.getJSONObject("data").getJSONObject("artifact")
            val parsed = app.contentResolver.openInputStream(Uri.parse(file.getString("contentUri")))!!.bufferedReader().use { parse(it.readText()) }
            check("A03-export-real-file-and-native-parse", file.getString("mimeType") == "application/json" && parsed.toString() == agent.core())
            val save = agent.call("saveArtifact", obj("artifactId" to file.getString("localId"), "destination" to "file"))
            kotlin.check(agent.runner.claimSystemRequest(save.waiting!!).status == MutationStatus.applied)
            val cancelled = agent.finish(save.waiting!!, AgentNativeResult.ArtifactFinished(ArtifactSystemResult(ArtifactSystemStatus.cancelled, "合成取消回执")))
            check("A03-file-cancel-not-saved", cancelled.json.getString("status") == "cancelled")
        } finally { manual.close(); agent.close() }

        val deletion = Graph(app, seed)
        try {
            val before = deletion.core()
            val pending = deletion.call("deleteTrip", obj("tripId" to "trip")).waiting!!
            val cancelled = deletion.finish(pending, AgentNativeResult.Cancelled)
            val late = deletion.runner.resume(pending, "", AgentNativeResult.Confirmed)
            check("A03-delete-cancel-and-late-confirm-no-write", cancelled.json.getString("status") == "cancelled" &&
                !late.accepted && deletion.core() == before)

            deletion.call("getTrip", obj("tripId" to "trip"))
            val card = deletion.conversations.store.state.value!!.conversations.single().cards.last()
            val wrongId = deletion.call("updateEvent", obj("tripId" to "trip", "dayId" to "day", "eventId" to "missing", "fields" to obj("title" to "不能改写")))
            val wrongIdDidNotWrite = wrongId.failed && deletion.core() == before
            kotlin.check(deletion.actions.deleteTrip("trip").accepted)
            check("A03-wrong-id-and-deleted-card-target-no-unrelated-write", wrongIdDidNotWrite &&
                deletion.registry.resolveCardAction(card, "open-trip") == null && deletion.registry.resolveCardAction(card, "open-map") == null &&
                objects(deletion.workspace.snapshot()!!.getJSONArray("trips")).map { it.getString("id") } == listOf("other"))
        } finally { deletion.close() }

        val route = Graph(app, seed)
        try {
            val ids = verifiedRouteChecks(route, ::check)
            val visited = route.call("markStopVisited", ids)
            check("A03-arrival-only-after-native-confirmation", route.journeys.current("trip", "day").journey!!.outcomes.isEmpty() && visited.waiting?.kind == AgentSystemKind.confirmation)
            route.finish(visited.waiting!!, AgentNativeResult.Confirmed)
            val after = route.journeys.current("trip", "day").journey!!
            val stale = route.call("skipStop", ids)
            val skipped = route.finish(stale.waiting!!, AgentNativeResult.Confirmed)
            check("A03-old-journey-stop-does-not-advance-next", after.outcomes == listOf(JourneyStopOutcome.Visited) && skipped.failed && route.journeys.current("trip", "day").journey == after)
        } finally { route.close() }

        val photo = Graph(app, seed)
        try {
            val pending = photo.call("requestCoverPhoto", obj("tripId" to "trip"))
            val request = pending.waiting!!
            check("A03-cover-waits-with-real-media-owner", photo.media.current(request.sessionId!!)!!.request.owner == MediaOwner(request.conversationId, request.runId) && photo.presentation.cover("trip") == null)
            kotlin.check(photo.runner.claimSystemRequest(request).status == MutationStatus.applied)
            val image = Bitmap.createBitmap(180, 100, Bitmap.Config.ARGB_8888)
            val source = File(photo.directory, "synthetic.png")
            source.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }; image.recycle()
            photo.media.markPickerLaunched(request.sessionId)
            kotlin.check(photo.media.acceptPickedPhoto(request.sessionId, app.contentResolver, Uri.fromFile(source)).accepted)
            kotlin.check(photo.media.previewCrop(request.sessionId).accepted)
            val applied = photo.media.applyCrop(request.sessionId)
            val result = photo.finish(request, AgentNativeResult.Completed)
            check("A03-cover-applied-is-actual-media-reference", applied is MediaApplyResult.Applied && result.json.getJSONObject("data").getString("state") == "applied" &&
                photo.presentation.cover("trip") == result.json.getJSONObject("data").getString("assetId"))
        } finally { photo.close() }
        val empty = export(obj("trips" to JSONArray(), "activeTripId" to JSONObject.NULL))
        val globalManual = Graph(app, empty, ConversationContext.Global)
        val globalAgent = Graph(app, empty, ConversationContext.Global)
        try {
            val manualResult = globalManual.imports.create("第一条行程", "测试城", 2)
            val toolResult = globalAgent.call("createTrip", obj("name" to "第一条行程", "city" to "测试城", "days" to 2))
            val manualTrip = globalManual.workspace.snapshot()!!.getJSONArray("trips").getJSONObject(0)
            val toolTrip = globalAgent.workspace.snapshot()!!.getJSONArray("trips").getJSONObject(0)
            check("A03-explicit-global-empty-workspace-creates-first-trip", manualResult.accepted && !toolResult.failed &&
                manualTrip.getString("title") == toolTrip.getString("title") && manualTrip.getString("city") == toolTrip.getString("city") &&
                objects(manualTrip.getJSONArray("days")).map { it.title() } == objects(toolTrip.getJSONArray("days")).map { it.title() } &&
                globalAgent.conversations.store.state.value!!.conversations.single().runs.single().context.isGlobal)
            val before = globalAgent.core()
            val assessment = globalAgent.call("getDayAssessment", JSONObject())
            check("A03-global-entity-tool-requires-explicit-target", assessment.failed && assessment.json.getString("code") == "trip_required" && globalAgent.core() == before)
        } finally { globalManual.close(); globalAgent.close() }
        val libraryDrafts = Graph(app, empty, ConversationContext.Global)
        try {
            val before = libraryDrafts.core()
            val draft = ImportActions.exampleDraft()
            val draftId = draft.getString("id")
            val opened = libraryDrafts.registry.openLibraryConversation("A_ADJUST", draft, null,
                moreRest = true, preferredTripId = null, guide = "测试攻略", exampleDraft = true)
            val id = requireNotNull(opened.entityId)
            val recovered = ConversationStore(libraryDrafts.directory).state.value!!.conversations.single { it.id == id }
            check("UI-71-local-import-persists-conversation-with-same-draft", opened.accepted && recovered.target?.isGlobal == true &&
                recovered.messages.isEmpty() && libraryDrafts.core() == before &&
                libraryDrafts.registry.resolveCardAction(recovered.cards.single(), "preview-trip-draft")?.draftJson == draft.toString() &&
                libraryDrafts.registry.libraryDraft(libraryDrafts.conversationId, draftId) == null)
            val context = AgentRunner.history(recovered, "new-run", ConversationContext.Global).getJSONObject(1).getString("content")
            check("UI-71-library-source-and-rest-preference-in-explicit-send-context", draftId in context && "测试攻略" in context &&
                "\"moreRest\":true" in context)
            val plain = libraryDrafts.registry.openLibraryConversation("A_IMPORT", null, null, false, "missing-trip", "", false)
            val plainConversation = libraryDrafts.conversations.store.state.value!!.conversations.single { it.id == plain.entityId }
            check("UI-71-plain-import-opens-writable-global-conversation", plainConversation.target?.isGlobal == true &&
                plainConversation.cards.isEmpty() && plainConversation.messages.isEmpty() && libraryDrafts.core() == before)
        } finally { libraryDrafts.close() }
        val drafts = Graph(app, empty, ConversationContext.Global)
        val draftManual = Graph(app, empty, ConversationContext.Global)
        try {
            val before = drafts.core()
            val prepared = drafts.call("prepareTripDraft", obj("name" to "确认后出发", "city" to "测试城", "days" to 2))
            val draft = prepared.json.getJSONObject("data").getJSONObject("draft")
            val id = draft.getString("id")
            val card = drafts.conversations.store.state.value!!.conversations.single().cards.last()
            val forged = JSONObject(card.dataJson).apply { getJSONObject("data").getJSONObject("draft").put("title", "伪造预览") }
            check("A03-real-draft-prepared-preview-without-core-write", !prepared.failed && prepared.json.getString("status") == "prepared" &&
                drafts.core() == before && drafts.registry.resolveCardAction(card.copy(dataJson = forged.toString()), "preview-trip-draft")?.draftJson == draft.toString())

            val adoption = drafts.call("adoptTripDraft", obj("draftId" to id))
            val request = adoption.waiting!!
            val shown = drafts.registry.tripDraftFor(request)
            kotlin.check(drafts.core() == before && shown.toString() == draft.toString())
            val expected = draftManual.imports.adopt(draft.toString(), emptySet())
            val adopted = drafts.finish(request, AgentNativeResult.TripDraftAccepted(emptySet()))
            check("A03-native-draft-adoption-shared-import-parity", expected.accepted && !adopted.failed &&
                adopted.json.getJSONObject("data").getString("adoptedDraftId") == id && drafts.core() == draftManual.core())

            kotlin.check(drafts.actions.deleteTrip(id).accepted)
            val afterDelete = drafts.core()
            val repeated = drafts.call("adoptTripDraft", obj("draftId" to id))
            check("A03-old-adopted-card-cannot-recreate-deleted-trip", repeated.failed && drafts.core() == afterDelete &&
                drafts.registry.resolveCardAction(card, "adopt-trip-draft") == null)

            val uncertain = drafts.call("prepareTripDraft", obj("name" to "结果待核实", "city" to "测试城", "days" to 1))
                .json.getJSONObject("data").getString("draftId")
            val claimed = drafts.call("adoptTripDraft", obj("draftId" to uncertain)).waiting!!
            kotlin.check(drafts.runner.claimSystemRequest(claimed).status == MutationStatus.applied)
            drafts.runner.cancel(drafts.conversationId)
            val retry = drafts.call("adoptTripDraft", obj("draftId" to uncertain))
            check("A03-started-unknown-draft-adoption-not-replayed", retry.failed && drafts.core() == afterDelete)

            val source = "第一天去故宫，停留30分钟"
            val extracted = obj("title_suggestion" to "故宫一日", "events" to JSONArray().put(obj(
                "place_name" to "故宫", "source_quote" to source, "day" to 1,
                "time_facts" to obj("duration" to obj("min" to 30, "max" to 30)))))
            val extraction = drafts.call("extractGuide", obj("guide" to source, "city" to "北京")).waiting!!
            kotlin.check(drafts.runner.claimSystemRequest(extraction).status == MutationStatus.applied)
            val guide = drafts.finish(extraction, AgentNativeResult.GuideExtracted(extracted.toString()))
            val guideDraft = guide.json.getJSONObject("data").getJSONObject("draft")
            val guideEvent = ImportActions.allEvents(guideDraft).single()
            val durationId = guideEvent.getString("id")
            val stillDraft = drafts.core() == afterDelete && guide.json.getString("status") == "prepared" && guideEvent.getString("sourceQuote") == source
            val manualGuide = ImportActions.guideCandidate(extracted, source, "北京")
            val manualApplied = draftManual.imports.adopt(manualGuide.toString(), ImportActions.allEvents(manualGuide).map { it.getString("id") }.toSet())
            val guideAdopt = drafts.call("adoptTripDraft", obj("draftId" to guideDraft.getString("id"))).waiting!!
            val actualApplied = drafts.finish(guideAdopt, AgentNativeResult.TripDraftAccepted(setOf(durationId)))
            val actualTrip = objects(drafts.workspace.snapshot()!!.getJSONArray("trips")).single()
            val manualTrip = objects(draftManual.workspace.snapshot()!!.getJSONArray("trips")).first { it.getString("id") == manualGuide.getString("id") }
            val actualEvent = ImportActions.allEvents(actualTrip).single()
            val manualEvent = ImportActions.allEvents(manualTrip).single()
            check("A03-guide-original-quote-duration-and-controlled-adoption", stillDraft && manualApplied.accepted && !actualApplied.failed &&
                actualTrip.title() == manualTrip.title() && actualEvent.getJSONObject("visit").toString() == manualEvent.getJSONObject("visit").toString() &&
                actualEvent.getJSONObject("visit").getInt("min") == 30 && actualEvent.getString("sourceQuote") == source &&
                !actualTrip.getJSONObject("locations").getJSONObject(actualEvent.getString("locationId")).has("lnglat"))
        } finally { drafts.close(); draftManual.close() }
        results
    }
}
