package me.travel.journal.data

import android.util.AtomicFile
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import me.travel.journal.*
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class AssetStore(directory: File) {
    val directory = File(directory, "assets").apply { mkdirs() }
    fun file(id: String): File {
        require(UUID.fromString(id).toString() == id) { "图片引用无效" }
        return File(directory, id)
    }
    fun prepare(input: InputStream): String {
        val id = uid()
        val target = AtomicFile(file(id))
        val output = target.startWrite()
        try { input.copyTo(output); target.finishWrite(output) }
        catch (error: IOException) { target.failWrite(output); throw error }
        return id
    }
}

data class CustomInfo(val id: String, val iconId: String, val name: String, val value: String) {
    fun json() = obj("id" to id, "iconId" to iconId, "name" to name, "value" to value)
}

class PresentationStore(directory: File, val assets: AssetStore) {
    val file = File(directory, "presentation.json")
    private val lock = Any()
    private var recoveryRequired = false
    private val current = MutableStateFlow(try {
        val text = if (file.exists() || File(file.path + ".bak").exists()) AtomicFile(file).openRead().bufferedReader().use { it.readText() }
            else obj("formatVersion" to 1, "trips" to JSONObject()).toString()
        require(JSONObject(text).getInt("formatVersion") == 1)
        JSONObject(text).getJSONObject("trips")
        text
    } catch (_: IOException) { null } catch (_: JSONException) { null } catch (_: IllegalArgumentException) { null })
    val raw = current.asStateFlow()
    fun snapshot(): JSONObject? = synchronized(lock) { if (recoveryRequired) null else current.value?.let(::JSONObject) }
    fun <T> withSnapshot(use: (JSONObject?) -> T): T = synchronized(lock) { use(snapshot()) }

    /** Only BackupActions uses these while holding workspace then presentation locks. */
    internal fun <T> withRestoreLock(use: () -> T): T = synchronized(lock) { use() }
    internal fun writeFullRestore(text: String) { writeAtomic(file, text) }
    internal fun publishFullRestore(text: String) { current.value = text; recoveryRequired = false }
    internal fun requireFullRecovery() { recoveryRequired = true }
    fun cover(tripId: String): String? = snapshot()?.getJSONObject("trips")?.optJSONObject(tripId)?.optString("coverAssetId")?.takeIf { it.isNotEmpty() }
    fun customInfo(tripId: String, eventId: String): List<JSONObject> = snapshot()?.getJSONObject("trips")?.optJSONObject(tripId)
        ?.optJSONObject("events")?.optJSONObject(eventId)?.optJSONArray("customInfo")?.let(::objects).orEmpty()

    fun setCover(tripId: String, assetId: String?): MutationResult {
        if (assetId != null && !assets.file(assetId).isFile) return MutationResult(MutationStatus.invalid_input, "图片尚未准备好")
        return change { root ->
            val trip = tripData(root, tripId)
            if (assetId == null) trip.remove("coverAssetId") else trip.put("coverAssetId", assetId)
        }
    }
    fun upsertCustomInfo(tripId: String, eventId: String, info: CustomInfo): MutationResult {
        if (info.name.isBlank()) return MutationResult(MutationStatus.invalid_input, "请填写详情名称")
        return change { root ->
            val trip = tripData(root, tripId)
            val events = trip.optJSONObject("events") ?: JSONObject().also { trip.put("events", it) }
            val event = events.optJSONObject(eventId) ?: JSONObject().also { events.put(eventId, it) }
            val list = event.optJSONArray("customInfo") ?: JSONArray().also { event.put("customInfo", it) }
            val index = objects(list).indexOfFirst { it.getString("id") == info.id }
            if (index < 0) list.put(info.json()) else list.put(index, info.json())
        }
    }
    fun removeCustomInfo(tripId: String, eventId: String, infoId: String) = change { root ->
        val list = root.getJSONObject("trips").optJSONObject(tripId)?.optJSONObject("events")?.optJSONObject(eventId)?.optJSONArray("customInfo")
        val index = list?.let(::objects)?.indexOfFirst { it.getString("id") == infoId } ?: -1
        if (index >= 0) list!!.remove(index)
    }
    /** Called only after a successful core deletion. Assets remain available to other references. */
    fun retainEntities(workspace: JSONObject) = change { root ->
        val validTrips = objects(workspace.getJSONArray("trips")).associateBy { it.getString("id") }
        val trips = root.getJSONObject("trips")
        trips.keys().asSequence().toList().forEach { tripId ->
            val core = validTrips[tripId]
            if (core == null) trips.remove(tripId) else {
                val ids = (objects(core.getJSONArray("days")).flatMap { objects(it.getJSONArray("events")) } + objects(core.getJSONArray("unscheduled"))).map { it.getString("id") }.toSet()
                trips.getJSONObject(tripId).optJSONObject("events")?.let { events ->
                    events.keys().asSequence().toList().filter { it !in ids }.forEach(events::remove)
                }
            }
        }
    }
    fun referencedAssets(document: JSONObject = snapshot() ?: throw IOException("详情扩展无法读取")): Set<String> =
        document.getJSONObject("trips").keys().asSequence().mapNotNull { document.getJSONObject("trips").getJSONObject(it).optString("coverAssetId").takeIf(String::isNotEmpty) }.toSet()

    private fun tripData(root: JSONObject, tripId: String): JSONObject = root.getJSONObject("trips").optJSONObject(tripId)
        ?: JSONObject().also { root.getJSONObject("trips").put(tripId, it) }
    private fun change(edit: (JSONObject) -> Unit): MutationResult = synchronized(lock) {
        val next = snapshot() ?: return@synchronized MutationResult(MutationStatus.save_failed, "详情扩展无法读取，原文件已保留")
        val before = next.toString()
        edit(next)
        if (next.toString() == before) return@synchronized MutationResult(MutationStatus.unchanged)
        try { writeAtomic(file, next.toString()) }
        catch (_: IOException) { return@synchronized MutationResult(MutationStatus.save_failed, "详情保存失败，原内容已保留") }
        current.value = next.toString()
        MutationResult(MutationStatus.applied)
    }
}
