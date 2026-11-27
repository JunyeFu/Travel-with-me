package me.travel.journal.ui.library

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.travel.journal.*
import me.travel.journal.application.*
import me.travel.journal.data.MutationResult
import me.travel.journal.services.*
import me.travel.journal.services.deepseek.*
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

enum class LibraryStage { library, new_trip, import_trip, edit_name, adjust, import_source, adjust_details, manage_trips }
enum class GuideState { idle, receiving, ready, not_configured, cancelled, failed, interrupted, needs_model }
data class DraftReplacement(val json: String, val source: String, val example: Boolean)
data class LibraryState(
    val entryId: String = "", val sourceRoute: String = "", val stage: LibraryStage = LibraryStage.library,
    val selectedTripId: String? = null, val menu: Boolean = false, val deleting: Boolean = false,
    val nameTarget: String = "", val nameText: String = "", val nameBack: LibraryStage = LibraryStage.library,
    val newName: String = "", val city: String = "", val dayCount: Int = 1,
    val guide: String = "", val modelId: String = "", val guideState: GuideState = GuideState.idle,
    val draftJson: String? = null, val adoptedDurations: Set<String> = emptySet(), val draftCoverAssetId: String? = null,
    val preview: WorkspaceImportPreview? = null, val pickerTicket: String? = null,
    val placeEventId: String? = null, val placeQuery: String = "", val candidates: List<AmapPlace> = emptyList(),
    val busy: Boolean = false, val message: String = "", val navigationPending: Boolean = false, val openTripId: String? = null,
    val moreRest: Boolean = false, val createdTripId: String? = null,
    val handoffPending: Boolean = false, val moreRestTripId: String? = null,
    val nameBackMenu: Boolean = false,
    val draftBack: LibraryStage = LibraryStage.import_trip,
    val exampleDraft: Boolean = false,
    val adoptedInConversation: Boolean = false,
    val replacement: DraftReplacement? = null,
    val draftGuide: String? = null,
    val capacityReturn: LibraryStage? = null,
)

/** One retained import flow. Saved data is local UI/draft state, never a navigation Workspace payload. */
class ImportViewModel(private val saved: SavedStateHandle) : ViewModel() {
    var state by mutableStateOf(LibraryState()); private set
    private var actions: ImportActions? = null
    private var deepSeek: DeepSeekClient? = null
    private var amap: AmapClient? = null
    private var job: Job? = null
    private var version = 0
    private var initialized = false
    private var restoring = false
    private data class ReturnedFile(val context: Context, val entryId: String, val ticket: String?, val uri: Uri?)
    private var returnedFile: ReturnedFile? = null
    private var handoffToken: Int? = null
    private val draftLock = Mutex()
    @Volatile private var saveVersion = 0
    private var saveJob: Job? = null
    @Volatile private var saveFailed = false

    fun bind(value: ImportActions, model: DeepSeekClient, places: AmapClient, entryId: String,
        sourceRoute: String, initialStage: LibraryStage = LibraryStage.library, initialCity: String = "", modelId: String = "") {
        actions = value; deepSeek = model; amap = places
        if (initialized && state.entryId == entryId) { if (state.pickerTicket == null) finishHandoff(entryId); return }
        stop()
        val fresh = LibraryState(entryId = entryId, sourceRoute = sourceRoute, stage = initialStage, city = initialCity, modelId = modelId)
        val restoreEntry = !initialized && saved.get<String>("libraryEntryId") == entryId
        initialized = true
        if (restoreEntry) {
            val stamp = version
            state = fresh.copy(busy = true)
            restoring = true
            job = viewModelScope.launch {
                try {
                    val raw = withContext(Dispatchers.IO) { draftLock.withLock { value.readDraft() } }
                    if (stamp == version) {
                        val recovered = raw?.let(::restore)
                        state = if (raw == null) fresh else recovered?.takeIf { it.entryId == entryId }
                            ?: fresh.copy(message = "导入草稿无法恢复，原文件已保留")
                    }
                } catch (_: IOException) { if (stamp == version) state = fresh.copy(message = "导入草稿读取失败，原文件已保留") }
                finally { restoring = false; deliverFile() }
            }
        } else { update(fresh); deliverFile() }
    }
    fun isEntry(id: String) = state.entryId == id
    fun draft(): JSONObject? = state.draftJson?.let(::JSONObject)
    fun enter(stage: LibraryStage, capacityReturn: LibraryStage? = null) {
        stop()
        update(state.copy(stage = stage, menu = false, deleting = false, placeEventId = null, candidates = emptyList(), message = "", busy = false,
            pickerTicket = null, preview = null, replacement = null, capacityReturn = capacityReturn,
            guideState = if (state.guideState == GuideState.receiving) GuideState.cancelled else state.guideState))
    }
    fun manageCapacity() = enter(LibraryStage.manage_trips, capacityReturn = state.stage)
    fun menu(id: String) { update(state.copy(selectedTripId = id, menu = true, deleting = false, message = "")) }
    fun dismissMenu() { update(state.copy(menu = false, deleting = false)) }
    fun deletePrompt(value: Boolean) { update(state.copy(deleting = value)) }
    fun promptTripDeletion(id: String) { update(state.copy(selectedTripId = id, deleting = true, message = "")) }
    fun newName(value: String) { update(state.copy(newName = value)) }
    fun city(value: String) { stop(); update(state.copy(city = value, busy = false, guideState = GuideState.idle)) }
    fun newDays(value: Int) { update(state.copy(dayCount = value)) }
    fun modelId(value: String) { stop(); update(state.copy(modelId = value, busy = false, guideState = GuideState.idle)) }
    fun importOptions(city: String, modelId: String) {
        if (state.city == city && state.modelId == modelId) return
        stop()
        update(state.copy(city = city.trim(), modelId = modelId.trim(), busy = false, guideState = GuideState.idle, message = ""))
    }
    fun guide(value: String) { stop(); update(state.copy(guide = value, busy = false, guideState = GuideState.idle)) }
    fun message(value: String) { update(state.copy(message = value)) }
    fun openName(target: String, text: String) { update(state.copy(stage = LibraryStage.edit_name, nameBack = state.stage, nameBackMenu = state.menu, nameTarget = target, nameText = text, menu = false)) }
    fun nameText(value: String) { update(state.copy(nameText = value)) }
    fun cancelName() { update(state.copy(stage = state.nameBack, menu = state.nameBackMenu)) }

    fun saveName() {
        if (state.nameTarget == "new") { update(state.copy(newName = state.nameText, stage = state.nameBack)); return }
        if (state.nameTarget == "draft") { editDraft { it.put("title", state.nameText) }; update(state.copy(stage = state.nameBack)); return }
        val id = state.selectedTripId ?: return
        val name = state.nameText
        mutation({ it.workspace.updateTrip(id, title = name) }) { update(state.copy(stage = state.nameBack, menu = state.nameBackMenu)) }
    }
    fun create() {
        val name = state.newName; val city = state.city; val count = state.dayCount
        mutation({ it.create(name, city, count) }) { result -> navigateTo(result.entityId) }
    }
    fun openTrip(id: String) = mutation({ it.workspace.selectTrip(id) }) {
        val completedDraft = state.createdTripId == id && state.adoptedInConversation
        navigateTo(id, consumeDraft = completedDraft)
    }
    fun deleteSelected() {
        val id = state.selectedTripId ?: return
        mutation({ it.workspace.deleteTrip(id) }) { update(state.copy(menu = false, deleting = false, selectedTripId = null)) }
    }
    fun takeNavigation(): String? { val id = state.openTripId; update(state.copy(navigationPending = false)); return id }

    fun beginFilePick(): String? {
        if (state.busy || state.handoffPending || state.pickerTicket != null) return null
        val ticket = uid()
        update(state.copy(pickerTicket = ticket, message = ""))
        return ticket
    }
    fun fileResult(context: Context, entryId: String, ticket: String?, uri: Uri?) {
        if (actions == null || restoring) { returnedFile = ReturnedFile(context.applicationContext, entryId, ticket, uri); return }
        if (!isEntry(entryId) || ticket == null || state.pickerTicket != ticket) return
        handoffToken = null
        update(state.copy(pickerTicket = null, handoffPending = false))
        if (uri == null) { message("已取消选择文件"); return }
        val client = actions ?: return
        task {
            val result = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { client.previewJson(it.readText(), "所选JSON文件") }
                    ?: ImportPreviewResult.Failed("文件无法读取")
            }
            return@task { showPreview(result) }
        }
    }
    private fun deliverFile() { returnedFile?.let { returnedFile = null; fileResult(it.context, it.entryId, it.ticket, it.uri) } }
    fun restorePoint() {
        val client = actions ?: return
        task { val result = withContext(Dispatchers.IO) { client.previewRestorePoint() }; return@task { showPreview(result) } }
    }
    fun cancelPreview() { if (!state.busy) update(state.copy(preview = null, message = "")) }
    fun confirmPreview(replaceCore: suspend (JSONObject, Boolean) -> MutationResult) {
        val preview = state.preview ?: return
        task {
            val result = replaceCore(JSONObject(preview.candidateJson), true)
            return@task {
                if (result.accepted) update(state.copy(preview = null, message = result.message))
                else message(result.message.ifBlank { "行程导入失败" })
            }
        }
    }
    private fun showPreview(result: ImportPreviewResult) = when (result) {
        is ImportPreviewResult.Ready -> update(state.copy(preview = result.preview, message = ""))
        is ImportPreviewResult.Failed -> message(result.reason)
    }

    fun extract() {
        if (state.busy || state.replacement != null) return
        if (state.guide.isBlank()) { message("请粘贴或输入攻略原文"); return }
        if (state.modelId.isBlank()) { update(state.copy(guideState = GuideState.needs_model, message = "")); return }
        val client = deepSeek ?: return
        stop()
        val stamp = version
        val source = state.guide
        val city = state.city
        val modelId = state.modelId
        update(state.copy(busy = true, guideState = GuideState.receiving, message = ""))
        job = viewModelScope.launch {
            var terminal = false
            try {
                client.extractGuide(modelId, source, city).collect { event ->
                    if (version != stamp) return@collect
                    when (event) {
                        DeepSeekEvent.NotConfigured -> { terminal = true; update(state.copy(guideState = GuideState.not_configured)) }
                        is DeepSeekEvent.Failed -> { terminal = true; update(state.copy(guideState = GuideState.failed, message = event.reason)) }
                        is DeepSeekEvent.Completed -> {
                            terminal = true
                            require(event.assistant.toolCalls.isEmpty()) { "提取返回了非预期工具调用" }
                            val draft = ImportActions.guideCandidate(JSONObject(event.assistant.content), source, city)
                            offerDraft(draft, source, example = false)
                        }
                        else -> Unit // Partial text/arguments are never a usable draft.
                    }
                }
                if (version == stamp && !terminal) update(state.copy(guideState = GuideState.failed, message = "提取未完整结束，请手动重试"))
            } catch (error: CancellationException) { throw error }
              catch (_: JSONException) { if (version == stamp) update(state.copy(guideState = GuideState.failed, message = "提取结果不是完整行程JSON")) }
              catch (error: IllegalArgumentException) { if (version == stamp) update(state.copy(guideState = GuideState.failed, message = error.message ?: "提取结果无效")) }
            finally { if (version == stamp) update(state.copy(busy = false)) }
        }
    }
    fun cancelExtraction() { stop(); update(state.copy(busy = false, guideState = GuideState.cancelled, message = "提取已取消，原文已保留")) }
    fun dismissGuideRequirement() { update(state.copy(guideState = GuideState.idle, message = "")) }

    fun importExample() {
        if (state.exampleDraft && state.draftJson != null)
            update(state.copy(stage = LibraryStage.adjust, draftBack = LibraryStage.import_trip, message = ""))
        else offerDraft(ImportActions.exampleDraft(), "", example = true)
    }

    private fun offerDraft(draft: JSONObject, source: String, example: Boolean) {
        val candidate = DraftReplacement(draft.toString(), source, example)
        if (state.draftJson == null) showDraft(candidate)
        else update(state.copy(replacement = candidate, guideState = GuideState.ready, message = ""))
    }

    fun resolveReplacement(replace: Boolean) {
        val candidate = state.replacement ?: return
        if (replace) showDraft(candidate)
        else update(state.copy(replacement = null, guideState = GuideState.idle, message = ""))
    }

    private fun showDraft(candidate: DraftReplacement) {
        val back = if (candidate.example) LibraryStage.import_trip else state.stage
        update(state.copy(draftJson = candidate.json, draftGuide = candidate.source, replacement = null,
            adoptedDurations = emptySet(), draftCoverAssetId = null,
            stage = if (back == LibraryStage.import_source) LibraryStage.adjust_details else LibraryStage.adjust,
            guideState = GuideState.ready, message = "", createdTripId = null,
            moreRest = false, moreRestTripId = null, draftBack = back, exampleDraft = candidate.example, adoptedInConversation = false))
    }

    fun previewEditedDraft() { update(state.copy(stage = LibraryStage.adjust, draftBack = LibraryStage.adjust_details)) }

    fun resizeDraft(count: Int) { editDraft { ImportActions.resizeDays(it, count) } }
    fun moveEvent(eventId: String, targetDayId: String?) { editDraft { ImportActions.moveDraftEvent(it, eventId, targetDayId) } }
    fun editDraftOptions(name: String, count: Int, eventId: String?, dayNumber: Int) { editDraft { draft ->
        require(name.isNotBlank()) { "请填写草稿名称" }
        require(dayNumber in 0..count) { "请选择保留的目标日期" }
        draft.put("title", name.trim())
        ImportActions.resizeDays(draft, count)
        if (eventId != null) {
            val days = draft.getJSONArray("days")
            val present = objects(days).firstOrNull { day -> objects(day.getJSONArray("events")).any { it.getString("id") == eventId } }
            val target = days.optJSONObject(dayNumber - 1)?.getString("id")
            if (present?.getString("id") != target) ImportActions.moveDraftEvent(draft, eventId, target)
        }
    } }
    fun eventNote(eventId: String, note: String) { editDraft { draft ->
        requireNotNull(ImportActions.allEvents(draft).firstOrNull { it.getString("id") == eventId }) { "草稿活动已变更，请重新选择" }.put("note", note)
    } }
    fun eventStay(eventId: String, minutes: Int?) { editDraft { draft ->
        require(minutes == null || minutes >= 0) { "停留分钟不能小于零" }
        val event = requireNotNull(ImportActions.allEvents(draft).firstOrNull { it.getString("id") == eventId }) { "草稿活动已变更，请重新选择" }
        if (minutes == null) event.remove("visit") else event.put("visit", obj("min" to minutes, "max" to minutes, "source" to "user"))
    } }
    fun adoptDuration(eventId: String, checked: Boolean) {
        update(state.copy(adoptedDurations = if (checked) state.adoptedDurations + eventId else state.adoptedDurations - eventId))
    }
    fun moreRest(value: Boolean) { update(state.copy(moreRest = value)) }
    fun acceptDraftCover(entryId: String, draftId: String, assetId: String) {
        if (isEntry(entryId) && draft()?.optString("id") == draftId) {
            handoffToken = null
            update(state.copy(draftCoverAssetId = assetId, handoffPending = false))
        }
    }
    fun adopt() {
        if (state.createdTripId != null) { message("行程已创建，请打开行程或重试封面"); return }
        val draft = state.draftJson ?: return
        val durations = state.adoptedDurations
        val cover = state.draftCoverAssetId
        val client = actions ?: return
        task {
            val result = withContext(Dispatchers.IO) { client.adopt(draft, durations) }
            var message = result.message
            var coverFailed = false
            if (result.accepted && cover != null) {
                val covered = withContext(Dispatchers.IO) { client.workspace.setCover(result.entityId!!, cover) }
                if (!covered.accepted) { message = "行程已创建，封面保存失败"; coverFailed = true }
            }
            return@task {
                if (result.accepted && coverFailed) update(state.copy(createdTripId = result.entityId, adoptedInConversation = false, moreRestTripId = if (state.moreRest) result.entityId else null, message = message))
                else if (result.accepted) navigateTo(result.entityId, message, consumeDraft = true)
                else message(message.ifBlank { "草稿采用失败" })
            }
        }
    }
    fun retryCover() {
        val id = state.createdTripId ?: return
        val asset = state.draftCoverAssetId ?: return
        mutation({ it.workspace.setCover(id, asset) }) { navigateTo(id, consumeDraft = true) }
    }

    fun choosePlace(eventId: String) {
        val draft = draft() ?: return
        val event = ImportActions.allEvents(draft).firstOrNull { it.getString("id") == eventId } ?: return
        val name = draft.getJSONObject("locations").getJSONObject(event.getString("locationId")).getString("name")
        stop()
        update(state.copy(placeEventId = eventId, placeQuery = name, candidates = emptyList(), message = "", busy = false))
    }
    fun placeQuery(value: String) {
        stop()
        update(state.copy(placeQuery = value, candidates = emptyList(), busy = false, message = ""))
    }
    fun closePlace() { stop(); update(state.copy(placeEventId = null, candidates = emptyList(), busy = false)) }
    fun searchPlaces() {
        val client = amap ?: return
        val eventId = state.placeEventId ?: return
        val input = AmapPlaceInput(state.placeQuery, draft()?.optString("city").orEmpty())
        task { val result = client.suggestPlaces(input); return@task {
            if (state.placeEventId == eventId) when (result) {
                is AmapResult.Ready -> update(state.copy(candidates = result.value, message = if (result.value.isEmpty()) "没有找到地点" else ""))
                else -> message(placeFailure(result))
            }
        } }
    }
    fun resolvePlace(candidate: AmapPlace) {
        val client = amap ?: return
        val eventId = state.placeEventId ?: return
        task { val result = client.resolvePlace(candidate); return@task {
            if (state.placeEventId == eventId) when (result) {
                is AmapResult.Ready -> { editDraft { ImportActions.bindPlace(it, eventId, result.value) }; update(state.copy(placeEventId = null, candidates = emptyList())) }
                else -> message(placeFailure(result))
            }
        } }
    }

    fun leave(entryId: String) { if (isEntry(entryId)) { stop(); update(state.copy(busy = false, pickerTicket = null,
        guideState = if (state.guideState == GuideState.receiving) GuideState.interrupted else state.guideState)) } }
    private fun editDraft(change: (JSONObject) -> Unit) {
        val draft = draft() ?: return
        try { change(draft); update(state.copy(draftJson = draft.toString())) }
        catch (error: IllegalArgumentException) { message(error.message ?: "草稿修改失败") }
    }
    private fun mutation(action: (ImportActions) -> MutationResult, accepted: (MutationResult) -> Unit) {
        val client = actions ?: return
        task { val result = withContext(Dispatchers.IO) { action(client) }; return@task {
            if (result.accepted) { message(result.message); accepted(result) } else message(result.message.ifBlank { "行程操作失败" })
        } }
    }
    private fun navigateTo(id: String?, message: String = state.message, consumeDraft: Boolean = false) { update(state.copy(navigationPending = true, openTripId = id,
        stage = LibraryStage.library, draftJson = if (consumeDraft) null else state.draftJson, preview = null,
        draftGuide = state.draftGuide.takeUnless { consumeDraft },
        draftCoverAssetId = if (consumeDraft) null else state.draftCoverAssetId, createdTripId = if (consumeDraft) null else state.createdTripId,
        exampleDraft = !consumeDraft && state.exampleDraft,
        adoptedInConversation = !consumeDraft && state.adoptedInConversation,
        moreRestTripId = if (consumeDraft && state.moreRest) id else state.moreRestTripId, message = message)) }
    private fun stop() { version++; job?.cancel(); job = null; handoffToken = null; state = state.copy(handoffPending = false) }
    private fun task(work: suspend () -> (() -> Unit)) {
        if (state.busy) return
        stop(); val stamp = version
        update(state.copy(busy = true, message = ""))
        job = viewModelScope.launch {
            try { val apply = work(); if (stamp == version) apply() }
            catch (error: CancellationException) { throw error }
            catch (_: IOException) { if (stamp == version) message("文件读写失败，原数据和草稿已保留") }
            catch (_: SecurityException) { if (stamp == version) message("没有读取所选文件的权限，请重新选择") }
            catch (_: JSONException) { if (stamp == version) message("数据格式无效，原数据已保留") }
            catch (error: IllegalArgumentException) { if (stamp == version) message(error.message ?: "输入无效") }
            finally { if (stamp == version) update(state.copy(busy = false)) }
        }
    }
    private fun placeFailure(result: AmapResult<*>): String = when (result) {
        AmapResult.NotConfigured -> "请先配置高德Web凭据，地点仍未匹配"
        AmapResult.Cancelled -> "地点查询已取消"
        is AmapResult.Failed -> result.reason
        is AmapResult.NeedsInput -> result.fields.joinToString("、")
        is AmapResult.Unsupported -> result.reason
        else -> "地点尚未就绪"
    }

    private fun update(value: LibraryState) {
        state = value
        saved["libraryEntryId"] = value.entryId
        val client = actions ?: return
        val revision = ++saveVersion
        saveJob = viewModelScope.launch(Dispatchers.IO) {
            draftLock.withLock {
                if (revision == saveVersion) try { client.writeDraft(encode(value)); saveFailed = false }
                catch (_: IOException) {
                    saveFailed = true
                    withContext(Dispatchers.Main) { if (revision == saveVersion) state = state.copy(message = "导入草稿保存失败，当前输入仍保留") }
                }
            }
        }
    }
    suspend fun flushDraft(): Boolean {
        while (true) {
            val revision = saveVersion
            saveJob?.join()
            if (revision == saveVersion) return !saveFailed
        }
    }
    /** One handoff per visible entry. Awaiting disk cannot resurrect a departed flow. */
    suspend fun prepareHandoff(entryId: String, stage: LibraryStage, draftId: String? = null): Boolean {
        if (!isEntry(entryId) || state.stage != stage || state.busy || state.handoffPending ||
            (draftId != null && draft()?.optString("id") != draftId)) return false
        val ticket = version
        val revision = saveVersion
        handoffToken = ticket
        state = state.copy(handoffPending = true)
        val saved = flushDraft()
        val valid = saved && isEntry(entryId) && handoffToken == ticket && version == ticket && saveVersion == revision && state.stage == stage &&
            (draftId == null || draft()?.optString("id") == draftId)
        if (!valid && handoffToken == ticket) finishHandoff(entryId)
        return valid
    }
    fun returnFromConversation(entryId: String, draftId: String, returned: JSONObject, coverAssetId: String?, adopted: Boolean, coverSaved: Boolean) {
        if (!isEntry(entryId) || draft()?.optString("id") != draftId || returned.optString("id") != draftId) return
        val keptEvents = ImportActions.allEvents(returned).map { it.getString("id") }.toSet()
        update(state.copy(draftJson = returned.toString(), draftCoverAssetId = coverAssetId,
            adoptedDurations = state.adoptedDurations.intersect(keptEvents),
            createdTripId = draftId.takeIf { adopted } ?: state.createdTripId, adoptedInConversation = adopted && coverSaved))
    }
    fun finishHandoff(entryId: String) {
        if (isEntry(entryId) && state.handoffPending) {
            handoffToken = null
            update(state.copy(handoffPending = false, pickerTicket = null))
        }
    }
    fun cancelHandoff(entryId: String) { if (isEntry(entryId)) { stop(); update(state.copy(pickerTicket = null)) } }
    private fun encode(value: LibraryState): String = obj("entryId" to value.entryId, "sourceRoute" to value.sourceRoute, "stage" to value.stage.name,
            "selectedTripId" to value.selectedTripId, "menu" to value.menu, "deleting" to value.deleting,
            "nameTarget" to value.nameTarget, "nameText" to value.nameText, "nameBack" to value.nameBack.name,
            "newName" to value.newName, "city" to value.city, "dayCount" to value.dayCount, "guide" to value.guide,
            "modelId" to value.modelId, "guideState" to value.guideState.name, "draftJson" to value.draftJson,
            "placeEventId" to value.placeEventId, "placeQuery" to value.placeQuery.takeIf { value.placeEventId != null },
            "adoptedDurations" to JSONArray(value.adoptedDurations.toList()), "draftCoverAssetId" to value.draftCoverAssetId,
            "preview" to value.preview?.let { obj("label" to it.label, "candidateJson" to it.candidateJson, "tripNames" to JSONArray(it.tripNames), "activeTripId" to it.activeTripId) },
            "pickerTicket" to value.pickerTicket, "message" to value.message, "navigationPending" to value.navigationPending, "openTripId" to value.openTripId,
            "moreRest" to value.moreRest, "createdTripId" to value.createdTripId, "moreRestTripId" to value.moreRestTripId,
            "nameBackMenu" to value.nameBackMenu, "draftBack" to value.draftBack.name, "exampleDraft" to value.exampleDraft,
            "adoptedInConversation" to value.adoptedInConversation, "draftGuide" to value.draftGuide,
            "replacement" to value.replacement?.let { obj("json" to it.json, "source" to it.source, "example" to it.example) },
            "capacityReturn" to value.capacityReturn?.name).toString()
    private fun restore(raw: String): LibraryState {
        return try {
            val o = JSONObject(raw)
            fun text(key: String): String? = if (o.isNull(key)) null else o.getString(key)
            val preview = o.optJSONObject("preview")?.let { p -> WorkspaceImportPreview(p.getString("label"), p.getString("candidateJson"),
                (0 until p.getJSONArray("tripNames").length()).map { p.getJSONArray("tripNames").getString(it) },
                if (p.isNull("activeTripId")) null else p.getString("activeTripId")) }
            val storedPhase = GuideState.valueOf(o.getString("guideState"))
            val phase = if (storedPhase == GuideState.not_configured && o.optString("modelId").isBlank())
                GuideState.needs_model else storedPhase
            val stage = LibraryStage.valueOf(o.getString("stage"))
            val hasExistingImport = o.getString("guide").isNotBlank() || preview != null || text("pickerTicket") != null
            val entryStage = if (!o.has("draftBack") && stage == LibraryStage.import_trip && hasExistingImport)
                LibraryStage.import_source else stage
            val legacyDraftBack = if (hasExistingImport) LibraryStage.import_source else LibraryStage.import_trip
            val draftJson = text("draftJson")
            val placeEventId = text("placeEventId").takeIf { entryStage == LibraryStage.adjust_details && draftJson != null }
            LibraryState(o.getString("entryId"), o.getString("sourceRoute"), entryStage, text("selectedTripId"),
                o.getBoolean("menu"), o.getBoolean("deleting"), o.getString("nameTarget"), o.getString("nameText"), LibraryStage.valueOf(o.getString("nameBack")),
                o.getString("newName"), o.getString("city"), o.getInt("dayCount"), o.getString("guide"), o.getString("modelId"),
                if (phase == GuideState.receiving) GuideState.interrupted else phase, draftJson,
                o.getJSONArray("adoptedDurations").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }, text("draftCoverAssetId"), preview,
                placeEventId = placeEventId, placeQuery = if (placeEventId != null) text("placeQuery").orEmpty() else "",
                pickerTicket = text("pickerTicket"), message = if (phase == GuideState.receiving) "提取已中断，请手动重试" else o.optString("message"),
                navigationPending = o.getBoolean("navigationPending"), openTripId = text("openTripId"), moreRest = o.getBoolean("moreRest"),
                createdTripId = text("createdTripId"), moreRestTripId = text("moreRestTripId"), nameBackMenu = o.getBoolean("nameBackMenu"),
                draftBack = LibraryStage.valueOf(o.optString("draftBack", legacyDraftBack.name)), exampleDraft = o.optBoolean("exampleDraft"),
                adoptedInConversation = o.optBoolean("adoptedInConversation"),
                replacement = o.optJSONObject("replacement")?.let { DraftReplacement(it.getString("json"), it.getString("source"), it.getBoolean("example")) },
                draftGuide = text("draftGuide") ?: if (o.optBoolean("exampleDraft")) "" else o.getString("guide").takeIf { text("draftJson") != null },
                capacityReturn = text("capacityReturn")?.let(LibraryStage::valueOf))
        } catch (_: JSONException) { LibraryState(message = "导入草稿无法恢复，请重新打开") }
          catch (_: IllegalArgumentException) { LibraryState(message = "导入草稿无法恢复，请重新打开") }
    }
}
