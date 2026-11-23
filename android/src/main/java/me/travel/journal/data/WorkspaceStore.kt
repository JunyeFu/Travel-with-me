package me.travel.journal.data

import android.util.AtomicFile
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import me.travel.journal.export
import me.travel.journal.parse
import me.travel.journal.writeAtomic
import org.json.JSONException
import org.json.JSONObject

enum class MutationStatus { applied, unchanged, missing_entity, invalid_input, save_failed }

data class MutationResult(val status: MutationStatus, val message: String = "", val entityId: String? = null) {
    val accepted get() = status == MutationStatus.applied || status == MutationStatus.unchanged
}

/** One owner of workspace.json. Published values are immutable serialized snapshots. */
class WorkspaceStore(val file: File, val restoreFile: File, seed: () -> String) {
    private val lock = Any()
    private var recoveryRequired = false
    private val current = MutableStateFlow(try {
        if (file.exists() || File(file.path + ".bak").exists()) read(file) else seed()
    } catch (_: IOException) { "" })
    val raw = current.asStateFlow()

    fun snapshot(): JSONObject? = synchronized(lock) { if (recoveryRequired) null else try { parse(current.value) }
        catch (_: JSONException) { null }
        catch (_: IllegalArgumentException) { null } }

    fun <T> withSnapshot(use: (JSONObject?) -> T): T = synchronized(lock) { use(snapshot()) }

    fun mutate(change: (JSONObject) -> MutationStatus): MutationResult = synchronized(lock) {
        val next = snapshot() ?: return@synchronized MutationResult(MutationStatus.invalid_input, "请先恢复工作区")
        val before = next.toString()
        val status = change(next)
        if (status != MutationStatus.applied) return@synchronized MutationResult(status)
        if (next.toString() == before) return@synchronized MutationResult(MutationStatus.unchanged)
        persist(export(next))
    }

    /** Only an explicit whole-workspace import/recovery uses replacement. */
    fun replace(candidate: JSONObject, saveRestorePoint: Boolean): MutationResult = synchronized(lock) {
        if (recoveryRequired) return@synchronized MutationResult(MutationStatus.save_failed, "请先恢复完整数据")
        val text = try { export(parse(candidate.toString())) }
            catch (error: JSONException) { return@synchronized MutationResult(MutationStatus.invalid_input, "工作区格式无效") }
            catch (error: IllegalArgumentException) { return@synchronized MutationResult(MutationStatus.invalid_input, error.message.orEmpty()) }
        try {
            if (saveRestorePoint) {
                val original = if (file.exists() || File(file.path + ".bak").exists()) read(file) else current.value
                writeAtomic(restoreFile, original)
            }
        } catch (_: IOException) {
            return@synchronized MutationResult(MutationStatus.save_failed, "无法创建恢复点，原工作区未替换")
        }
        persist(text)
    }

    /** Full restore holds this lock before the presentation lock; publication waits for both files. */
    internal fun <T> withRestoreLock(use: () -> T): T = synchronized(lock) { use() }
    internal fun writeFullRestore(text: String) { writeAtomic(file, text) }
    internal fun publishFullRestore(text: String) { current.value = text; recoveryRequired = false }
    internal fun requireFullRecovery() { recoveryRequired = true }

    private fun persist(text: String): MutationResult {
        try { writeAtomic(file, text) }
        catch (_: IOException) { return MutationResult(MutationStatus.save_failed, "保存失败，草稿已保留，请重试") }
        current.value = text
        return MutationResult(MutationStatus.applied)
    }

    private fun read(source: File) = AtomicFile(source).openRead().bufferedReader().use { it.readText() }
}
