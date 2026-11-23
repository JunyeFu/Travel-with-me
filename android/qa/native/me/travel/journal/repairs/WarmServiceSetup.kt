package me.travel.journal.repairs

import android.content.Context
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import me.travel.journal.data.CredentialStore
import me.travel.journal.data.CredentialUnavailable
import me.travel.journal.data.PreferencesStore
import me.travel.journal.data.Provider
import me.travel.journal.obj
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

object WarmServiceSetup {
    @JvmStatic
    fun pipe(context: Context, id: String): File {
        require(id.matches(Regex("[a-f0-9]{32}")))
        return File(context.cacheDir, "service-setup-$id")
    }

    @JvmStatic
    fun apply(context: Context, payload: String?): JSONArray = runBlocking {
        val input = try {
            JSONObject(payload.orEmpty())
        } catch (_: JSONException) {
            return@runBlocking JSONArray().put(obj("id" to "input", "passed" to false))
        }
        val credentials = CredentialStore(context.filesDir)
        val results = JSONArray()
        for (provider in Provider.entries) {
            val secret = input.optString(provider.name).trim()
            if (secret.isEmpty()) continue
            val saved = credentials.writeCredential(provider, secret).accepted
            val matches = try {
                saved && credentials.withCredential(provider) { it == secret } == true
            } catch (_: CredentialUnavailable) {
                false
            }
            results.put(obj("id" to provider.name, "passed" to matches))
        }
        if (input.has(Provider.DeepSeek.name)) {
            val preferences = PreferencesStore(context)
            val existing = preferences.deepSeekModelId.first()
            val model = existing.ifBlank { input.optString("model").trim() }
            val saved = model.isNotBlank() && (existing == model || preferences.setDeepSeekModelId(model).accepted)
            results.put(obj("id" to "DeepSeekModel", "passed" to (saved && preferences.deepSeekModelId.first() == model)))
        }
        results
    }
}
