package me.travel.journal.data

import android.util.AtomicFile
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import me.travel.journal.obj
import me.travel.journal.writeAtomic
import org.json.JSONException
import org.json.JSONObject

enum class ProfileRole { user, assistant }

internal fun JSONObject?.profileAvatarAssetId(): String? =
    this?.takeUnless { it.isNull("avatarAssetId") }?.optString("avatarAssetId")?.takeIf(String::isNotBlank)

class ProfileStore(directory: File, private val assets: AssetStore) {
    private val file = File(directory, "profiles.json")
    private val current = MutableStateFlow(try {
        if (file.exists() || File(file.path + ".bak").exists()) AtomicFile(file).openRead().bufferedReader().use { JSONObject(it.readText()).toString() }
        else "{}"
    } catch (_: IOException) { null } catch (_: JSONException) { null })
    val raw = current.asStateFlow()
    fun profile(role: ProfileRole): JSONObject? = current.value?.let { JSONObject(it).optJSONObject(role.name) }
    @Synchronized fun update(role: ProfileRole, name: String, avatarAssetId: String?): MutationResult {
        if (name.isBlank()) return MutationResult(MutationStatus.invalid_input, "请填写名字")
        if (avatarAssetId != null && !assets.file(avatarAssetId).isFile) return MutationResult(MutationStatus.invalid_input, "头像尚未准备好")
        val next = current.value?.let(::JSONObject) ?: return MutationResult(MutationStatus.save_failed, "资料文件无法读取，原文件已保留")
        next.put(role.name, obj("name" to name, "avatarAssetId" to avatarAssetId))
        return persist(next)
    }

    @Synchronized fun rename(names: Map<ProfileRole, String>): MutationResult {
        if (names.isEmpty()) return MutationResult(MutationStatus.unchanged)
        if (names.values.any(String::isBlank)) return MutationResult(MutationStatus.invalid_input, "请填写名字")
        val next = current.value?.let(::JSONObject) ?: return MutationResult(MutationStatus.save_failed, "资料文件无法读取，原文件已保留")
        names.forEach { (role, name) ->
            val profile = next.optJSONObject(role.name) ?: JSONObject()
            next.put(role.name, profile.put("name", name))
        }
        return persist(next)
    }

    private fun persist(next: JSONObject): MutationResult {
        try { writeAtomic(file, next.toString()) }
        catch (_: IOException) { return MutationResult(MutationStatus.save_failed, "资料保存失败，原内容已保留") }
        current.value = next.toString()
        return MutationResult(MutationStatus.applied)
    }
}
