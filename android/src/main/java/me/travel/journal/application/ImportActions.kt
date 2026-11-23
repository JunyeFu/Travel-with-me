package me.travel.journal.application

import android.util.AtomicFile
import java.io.IOException
import me.travel.journal.*
import me.travel.journal.data.MutationResult
import me.travel.journal.data.MutationStatus
import me.travel.journal.services.AmapPlace
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class WorkspaceImportPreview(val label: String, val candidateJson: String, val tripNames: List<String>, val activeTripId: String?)
sealed interface ImportPreviewResult {
    data class Ready(val preview: WorkspaceImportPreview) : ImportPreviewResult
    data class Failed(val reason: String) : ImportPreviewResult
}

/** Pending imports are drafts. Only the existing WorkspaceActions publishes formal data. */
class ImportActions(val workspace: WorkspaceActions) {
    val changes get() = workspace.store.raw
    val draftFile = java.io.File(workspace.store.file.parentFile, "library-draft.json")
    fun readDraft(): String? = if (draftFile.exists() || java.io.File(draftFile.path + ".bak").exists())
        AtomicFile(draftFile).openRead().bufferedReader().use { it.readText() } else null
    fun writeDraft(raw: String) { writeAtomic(draftFile, raw) }

    fun previewJson(raw: String, label: String): ImportPreviewResult = try {
        val parsed = parse(raw)
        ImportPreviewResult.Ready(WorkspaceImportPreview(label, parsed.toString(),
            objects(parsed.getJSONArray("trips")).map { it.getString("title") },
            parsed.optString("activeTripId").takeIf { !parsed.isNull("activeTripId") }))
    } catch (_: JSONException) { ImportPreviewResult.Failed("文件不是有效的行程JSON") }
      catch (error: IllegalArgumentException) { ImportPreviewResult.Failed(error.message ?: "行程格式无效") }

    fun previewRestorePoint(): ImportPreviewResult = try {
        val file = workspace.store.restoreFile
        if (!file.exists() && !java.io.File(file.path + ".bak").exists()) ImportPreviewResult.Failed("暂无核心恢复点")
        else AtomicFile(file).openRead().bufferedReader().use { previewJson(it.readText(), "核心恢复点") }
    } catch (_: IOException) { ImportPreviewResult.Failed("恢复点无法读取，原文件已保留") }

    fun confirmReplacement(preview: WorkspaceImportPreview, confirmed: Boolean): MutationResult =
        if (!confirmed) MutationResult(MutationStatus.unchanged)
        else workspace.replaceWorkspace(JSONObject(preview.candidateJson), saveRestorePoint = true)

    fun create(name: String, city: String, dayCount: Int): MutationResult = try {
        workspace.adoptTrip(newDraft(name, city, dayCount))
    } catch (error: IllegalArgumentException) { MutationResult(MutationStatus.invalid_input, error.message ?: "新建字段无效") }

    fun adopt(draftJson: String, adoptedDurations: Set<String>): MutationResult = try {
        val draft = JSONObject(draftJson)
        allEvents(draft).filterNot { it.getString("id") in adoptedDurations }.forEach {
            it.optJSONObject("sourceFacts")?.remove("duration")
        }
        workspace.adoptTrip(confirmGuideDraft(draft))
    } catch (_: JSONException) { MutationResult(MutationStatus.invalid_input, "草稿格式无效") }
      catch (error: IllegalArgumentException) { MutationResult(MutationStatus.invalid_input, error.message ?: "草稿字段无效") }

    companion object {
        fun newDraft(name: String, city: String, dayCount: Int): JSONObject {
            require(name.isNotBlank()) { "请填写行程名称" }
            require(dayCount in 1..30) { "天数须为1至30" }
            return trip(name.trim(), city.trim()).put("days", JSONArray((1..dayCount).map { day("第${it}天") }))
        }

        /** Model structure is untrusted. The original quote and a separate duration choice remain visible. */
        fun guideCandidate(result: JSONObject, source: String, city: String): JSONObject {
            val events = objects(result.getJSONArray("events")).map { event ->
                val place = event.getString("place_name")
                val quote = event.getString("source_quote")
                require(place.isNotBlank() && source.contains(place, ignoreCase = true) && quote.isNotBlank() && source.contains(quote)) {
                    "提取地点或引用与原文不一致，请保留原文后重试"
                }
                obj("place_name" to place, "source_quote" to quote, "note" to event.optString("note"),
                    "day" to (event.opt("day") ?: JSONObject.NULL), "time_slot" to event.optString("time_slot")).apply {
                    val duration = event.optJSONObject("time_facts")?.optJSONObject("duration")
                    val min = jsonNumber(duration?.opt("min"))
                    val max = jsonNumber(duration?.opt("max"))
                    if (min != null && max != null && min >= 0 && max >= min)
                        put("time_facts", obj("duration" to obj("min" to min, "max" to max)))
                }
            }
            require(events.isNotEmpty()) { "没有提取到有原文依据的地点" }
            return guideDraft(obj("title_suggestion" to result.optString("title_suggestion"), "city" to result.optString("city"),
                "events" to JSONArray(events)), city)
        }

        fun exampleDraft(): JSONObject {
            val days = linkedMapOf(
                "天坛与老城" to listOf("天坛", "祈年殿", "前门大街", "大栅栏"),
                "故宫与景山" to listOf("故宫博物院", "太和殿", "御花园", "景山公园"),
                "朝阳水岸" to listOf("朝阳公园", "蓝色港湾", "亮马河", "三里屯"),
                "颐和园" to listOf("颐和园", "昆明湖", "长廊", "佛香阁"),
            )
            val events = days.values.flatMapIndexed { index, places ->
                places.map { place -> obj("place_name" to place, "source_quote" to place, "day" to index + 1) }
            }
            val draft = guideCandidate(obj("title_suggestion" to "北京四日慢旅行", "events" to JSONArray(events)),
                days.values.flatten().joinToString("、"), "北京")
            objects(draft.getJSONArray("days")).zip(days.keys).forEach { (day, title) -> day.put("title", title) }
            return draft
        }

        fun allEvents(draft: JSONObject): List<JSONObject> = objects(draft.getJSONArray("days")).flatMap { objects(it.getJSONArray("events")) } +
            objects(draft.getJSONArray("unscheduled"))

        fun resizeDays(draft: JSONObject, count: Int) {
            require(count in 1..30) { "天数须为1至30" }
            val days = draft.getJSONArray("days")
            while (days.length() > count) {
                val removed = days.getJSONObject(days.length() - 1)
                objects(removed.getJSONArray("events")).forEach { draft.getJSONArray("unscheduled").put(it) }
                days.remove(days.length() - 1)
            }
            while (days.length() < count) days.put(day("第${days.length() + 1}天"))
        }

        fun moveDraftEvent(draft: JSONObject, eventId: String, targetDayId: String?) {
            val days = objects(draft.getJSONArray("days"))
            val destination = if (targetDayId == null) draft.getJSONArray("unscheduled") else
                requireNotNull(days.firstOrNull { it.getString("id") == targetDayId }?.getJSONArray("events")) { "草稿日期不存在" }
            val lists = days.map { it.getJSONArray("events") } + draft.getJSONArray("unscheduled")
            val source = requireNotNull(lists.firstOrNull { events -> objects(events).any { it.getString("id") == eventId } }) { "草稿活动不存在" }
            if (source === destination) return
            val index = objects(source).indexOfFirst { it.getString("id") == eventId }
            val event = source.getJSONObject(index)
            source.remove(index); destination.put(event)
        }

        fun bindPlace(draft: JSONObject, eventId: String, resolved: AmapPlace) {
            val event = requireNotNull(allEvents(draft).firstOrNull { it.getString("id") == eventId }) { "草稿活动不存在" }
            draft.getJSONObject("locations").put(event.getString("locationId"), resolved.location())
        }
    }
}
