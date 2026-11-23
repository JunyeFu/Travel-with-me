package me.travel.journal.repairs

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.function.Supplier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import me.travel.journal.application.ImportActions
import me.travel.journal.application.WorkspaceActions
import me.travel.journal.data.AssetStore
import me.travel.journal.data.CredentialState
import me.travel.journal.data.CredentialStore
import me.travel.journal.data.PresentationStore
import me.travel.journal.data.Provider
import me.travel.journal.data.WorkspaceStore
import me.travel.journal.export
import me.travel.journal.obj
import me.travel.journal.objects
import me.travel.journal.services.AmapClient
import me.travel.journal.services.AmapCoordinate
import me.travel.journal.services.DeepSeekClient
import me.travel.journal.trip
import me.travel.journal.ui.library.GuideState
import me.travel.journal.ui.library.ImportViewModel
import me.travel.journal.ui.library.LibraryStage
import me.travel.journal.uid
import me.travel.journal.writeAtomic
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject

/** Explicit live phase. Uses synthetic input and its own stores, outside the offline library suite. */
object WarmLibraryLiveChecks {
    private const val GUIDE = "松灯试行。第一天去天坛，停留37分钟。第二天去景山公园。"
    private const val COMPLETIONS = "/chat/completions"
    private const val SUGGEST = "/v3/assistant/inputtips"
    private const val RESOLVE = "/v3/place/detail"

    @JvmStatic fun run(
        context: Context, modelId: String, deepSeekKey: Supplier<String?>, webKey: Supplier<String?>,
    ): JSONArray = runBlocking {
        val results = JSONArray()
        val modelKey = deepSeekKey.get()?.takeIf { it.isNotBlank() }
        val mapKey = webKey.get()?.takeIf { it.isNotBlank() }
        if (modelId.isBlank() || modelKey == null || mapKey == null) {
            return@runBlocking results.put(check("B02-live-input", false, obj(
                "modelSpecified" to modelId.isNotBlank(), "deepSeekPresent" to (modelKey != null),
                "webPresent" to (mapKey != null),
            )))
        }

        val directory = File(context.filesDir, "qa-library-live/" + uid()).apply { mkdirs() }
        val baselineTrip = trip("B02 独立基线", "北京")
        val baseline = export(obj("activeTripId" to baselineTrip.getString("id"), "trips" to JSONArray().put(baselineTrip)))
        val formalFile = File(directory, "workspace.json")
        writeAtomic(formalFile, baseline)
        val store = WorkspaceStore(formalFile, File(directory, "restore.json")) { baseline }
        val imports = ImportActions(WorkspaceActions(store, PresentationStore(directory, AssetStore(directory))))
        val credentials = CredentialStore(directory)
        val transport = LiveReceipts()
        val deepSeekHttp = OkHttpClient.Builder().readTimeout(0, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(false).followRedirects(false).followSslRedirects(false)
            .eventListener(transport).build()
        val webHttp = OkHttpClient.Builder().eventListener(transport).build()
        val holder = ViewModelStore()
        try {
            if (credentials.writeCredential(Provider.DeepSeek, modelKey).accepted) {
                withContext(Dispatchers.Main) {
                    val model = ImportViewModel(SavedStateHandle())
                    holder.put("live-library", model)
                    val entry = "b02-live:" + uid()
                    model.bind(imports, DeepSeekClient(credentials, deepSeekHttp), AmapClient({ mapKey }, webHttp),
                        entry, "L06", LibraryStage.import_trip, initialCity = "北京", modelId = modelId)
                    model.guide(GUIDE)
                    verify(model, entry, modelId, transport, results) {
                        store.raw.value == baseline && formalFile.readText() == baseline
                    }
                }
            } else results.put(check("B02-live-encrypted-vault", false))
        } finally {
            withContext(Dispatchers.Main) { holder.clear() }
            results.put(check("B02-live-clear-isolated-credential", credentials.clearCredential(Provider.DeepSeek).accepted &&
                credentials.states.value.getValue(Provider.DeepSeek) == CredentialState.NotConfigured))
        }
        results
    }

    /** Continue from the persisted draft from the first run, without issuing another model request. */
    @JvmStatic fun runPoi(context: Context, runId: String, webKey: Supplier<String?>): JSONArray = runBlocking {
        val results = JSONArray()
        val root = File(context.filesDir, "qa-library-live").canonicalFile
        val directory = File(root, runId).canonicalFile
        if (directory.parentFile != root || !File(directory, "workspace.json").isFile) {
            return@runBlocking results.put(check("B02-live-reopen-original-draft", false))
        }
        val original = JSONArray(File(root, "results.json").readText()).getJSONObject(0).getJSONObject("actual")
        val entry = original.getString("entryId")
        val expected = original.getJSONObject("draft")
        val formalFile = File(directory, "workspace.json")
        val baseline = formalFile.readText()
        val store = WorkspaceStore(formalFile, File(directory, "restore.json")) { baseline }
        val imports = ImportActions(WorkspaceActions(store, PresentationStore(directory, AssetStore(directory))))
        val key = webKey.get()?.takeIf { it.isNotBlank() }
        if (key == null) return@runBlocking results.put(check("B02-live-poi-credential-ingress", false))
        val receipts = LiveReceipts()
        val http = OkHttpClient.Builder().eventListener(receipts).build()
        val holder = ViewModelStore()
        withContext(Dispatchers.Main) {
            try {
                val model = ImportViewModel(SavedStateHandle(mapOf("libraryEntryId" to entry)))
                holder.put("live-library", model)
                model.bind(imports, DeepSeekClient(CredentialStore(directory), http), AmapClient({ key }, http),
                    entry, "L06", LibraryStage.import_trip)
                val settled = settled(model, 5_000)
                val draft = model.draft()
                val temple = eventOn(draft, 1, "天坛")
                val park = eventOn(draft, 2, "景山")
                val reopened = settled && model.isEntry(entry) && model.state.stage == LibraryStage.adjust &&
                    draft?.toString() == expected.toString() && model.state.createdTripId == null &&
                    model.state.adoptedDurations.isEmpty() && receipts.matches(emptyList()) && original.getBoolean("formalUnchanged")
                results.put(check("B02-live-reopen-original-draft", reopened, obj(
                    "entryId" to entry, "draftId" to draft?.optString("id"), "stage" to model.state.stage.name,
                    "draftEqual" to (draft?.toString() == expected.toString()), "http" to receipts.json(),
                )))
                if (reopened && temple != null && park != null) {
                    verifyPoi(model, draft, temple, park, receipts, emptyList(), results) {
                        store.raw.value == baseline && formalFile.readText() == baseline
                    }
                }
            } finally { holder.clear() }
        }
        results
    }

    private suspend fun verify(
        model: ImportViewModel, entry: String, modelId: String, receipts: LiveReceipts, results: JSONArray,
        formalUnchanged: () -> Boolean,
    ) {
        model.extract()
        val extractionFinished = settled(model, 55_000)
        if (!extractionFinished) model.cancelExtraction()
        val draft = model.draft()
        val temple = eventOn(draft, 1, "天坛")
        val park = eventOn(draft, 2, "景山")
        val duration = temple?.optJSONObject("sourceFacts")?.optJSONObject("duration")
        val quotesMatch = listOf(temple, park).all { event ->
            event?.optString("sourceQuote")?.let { it.isNotBlank() && it in GUIDE } == true
        }
        val unresolved = draft != null && ImportActions.allEvents(draft).all { event ->
            val place = placeFor(draft, event)
            place.isNull("lnglat") && !place.optBoolean("resolved") && event.isNull("visit")
        }
        val noTrip = model.state.createdTripId == null && formalUnchanged()
        val extracted = extractionFinished && receipts.matches(listOf(COMPLETIONS)) && model.isEntry(entry) &&
            model.state.guideState == GuideState.ready && model.state.stage == LibraryStage.adjust &&
            quotesMatch && unresolved && noTrip && model.state.adoptedDurations.isEmpty() &&
            (duration == null || duration.optDouble("min") == 37.0 && duration.optDouble("max") == 37.0)
        results.put(check("B02-live-extraction-kept-as-draft", extracted, obj(
            "requestedModel" to modelId, "guide" to GUIDE, "state" to model.state.guideState.name,
            "message" to model.state.message, "timedOut" to !extractionFinished, "entryId" to entry, "draft" to draft,
            "createdTripId" to model.state.createdTripId, "formalUnchanged" to noTrip, "http" to receipts.json(),
        )))
        if (!extracted || temple == null || park == null) return
        verifyPoi(model, draft, temple, park, receipts, listOf(COMPLETIONS), results, formalUnchanged)
    }

    private suspend fun verifyPoi(
        model: ImportViewModel, draft: JSONObject, temple: JSONObject, park: JSONObject,
        receipts: LiveReceipts, priorPaths: List<String>, results: JSONArray, formalUnchanged: () -> Boolean,
    ) {
        model.choosePlace(temple.getString("id"))
        model.placeQuery("天坛")
        model.searchPlaces()
        val searchFinished = settled(model, 18_000)
        val candidates = model.state.candidates
        val selected = candidates.firstOrNull { it.id.isNotBlank() && it.name in setOf("天坛", "天坛公园") }
            ?: candidates.firstOrNull { it.id.isNotBlank() && "天坛公园" in it.name }
        val stillPending = searchFinished && receipts.matches(priorPaths + SUGGEST) && selected != null &&
            model.state.draftJson == draft.toString() && formalUnchanged()
        results.put(check("B02-live-poi-suggestions-do-not-adopt", stillPending, obj(
            "candidates" to JSONArray(candidates.map { obj("id" to it.id, "name" to it.name) }),
            "selectedId" to selected?.id, "selectedName" to selected?.name,
            "message" to model.state.message, "timedOut" to !searchFinished, "formalUnchanged" to formalUnchanged(),
            "http" to receipts.json(),
        )))
        if (!stillPending) return

        model.resolvePlace(selected)
        val resolveFinished = settled(model, 18_000)
        val changed = model.draft()
        val matchedPlace = changed?.let { placeFor(it, temple) }
        val parkPlace = changed?.let { placeFor(it, park) }
        val matched = resolveFinished && receipts.matches(priorPaths + listOf(SUGGEST, RESOLVE)) &&
            changed?.optString("id") == draft.getString("id") && model.state.placeEventId == null &&
            matchedPlace?.optString("poiId") == selected.id && matchedPlace?.optBoolean("resolved") == true &&
            AmapCoordinate.fromLocation(matchedPlace) != null && parkPlace?.isNull("lnglat") == true &&
            !parkPlace.optBoolean("resolved") && model.state.createdTripId == null && formalUnchanged() && model.flushDraft()
        results.put(check("B02-live-explicit-poi-selection-stays-in-draft", matched, obj(
            "selectedPlace" to matchedPlace, "untouchedPlace" to parkPlace, "message" to model.state.message,
            "timedOut" to !resolveFinished, "draftId" to changed?.optString("id"),
            "createdTripId" to model.state.createdTripId, "formalUnchanged" to formalUnchanged(), "http" to receipts.json(),
        )))
    }

    private fun eventOn(draft: JSONObject?, day: Int, place: String): JSONObject? =
        draft?.getJSONArray("days")?.let(::objects)?.find { it.getString("title") == "第 $day 天" }
            ?.getJSONArray("events")?.let(::objects)?.find { place in it.getString("title") }

    private fun placeFor(draft: JSONObject, event: JSONObject): JSONObject =
        draft.getJSONObject("locations").getJSONObject(event.getString("locationId"))

    private suspend fun settled(model: ImportViewModel, millis: Long): Boolean =
        withTimeoutOrNull(millis) {
            while (model.state.busy) delay(10)
            true
        } == true

    private fun check(id: String, passed: Boolean, actual: JSONObject = JSONObject()) =
        obj("id" to id, "passed" to passed, "actual" to actual)

    private class LiveReceipts : EventListener() {
        private val requests = CopyOnWriteArrayList<String>()
        private val responses = CopyOnWriteArrayList<Pair<String, Int>>()

        override fun callStart(call: Call) {
            requests += call.request().url.encodedPath
        }

        override fun responseHeadersEnd(call: Call, response: Response) {
            responses += call.request().url.encodedPath to response.code
        }

        fun matches(expected: List<String>): Boolean = requests.toList() == expected &&
            responses.toList() == expected.map { it to 200 }

        fun json() = obj("requests" to JSONArray(requests), "responses" to JSONArray(responses.map { (path, status) ->
            obj("path" to path, "http" to status)
        }))
    }
}
