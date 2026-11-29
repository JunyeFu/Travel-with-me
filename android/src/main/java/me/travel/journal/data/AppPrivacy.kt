package me.travel.journal.data

import android.content.Context
import android.content.pm.ApplicationInfo
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.json.JSONException
import org.json.JSONObject

enum class AppPrivacyChoice { Granted, Offline }

enum class AppPrivacyMode(val allowsNetwork: Boolean) {
    Loading(false), Pending(false), Updated(false), Granted(true), Offline(false), Unavailable(false), Development(true)
}

data class AppPrivacyPolicy(val version: String, val text: String)

/** The bundled document is shared by the first-launch prompt and settings. */
class AppPrivacy(context: Context, private val preferences: PreferencesStore, scope: CoroutineScope) {
    private val documentName = "app-privacy-policy.json"
    private val bundled = documentName in context.assets.list("").orEmpty()
    val policy = if (bundled) readPolicy(context) else null
    private val withoutPolicy = if (!bundled && context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0)
        AppPrivacyMode.Development else AppPrivacyMode.Unavailable
    val mode: StateFlow<AppPrivacyMode> = (policy?.let { document ->
        preferences.appPrivacyChoice.map { record ->
            when {
                record == null -> AppPrivacyMode.Pending
                record.first != document.version -> AppPrivacyMode.Updated
                record.second == AppPrivacyChoice.Granted -> AppPrivacyMode.Granted
                else -> AppPrivacyMode.Offline
            }
        }.catch { error ->
            if (error is IOException) emit(AppPrivacyMode.Unavailable) else throw error
        }
    } ?: flowOf(withoutPolicy)).stateIn(scope, SharingStarted.Eagerly,
        if (policy == null) withoutPolicy else AppPrivacyMode.Loading)

    fun allowsNetwork() = mode.value.allowsNetwork

    suspend fun save(choice: AppPrivacyChoice): MutationResult =
        policy?.let { preferences.setAppPrivacyChoice(it.version, choice) }
            ?: MutationResult(MutationStatus.invalid_input, "应用隐私政策暂不可用")

    private fun readPolicy(context: Context): AppPrivacyPolicy? = try {
        val json = JSONObject(context.assets.open(documentName).bufferedReader().use { it.readText() })
        val version = json.getString("version").trim()
        val text = json.getString("text").trim()
        if (version.isEmpty() || text.isEmpty()) null else AppPrivacyPolicy(version, text)
    } catch (_: JSONException) {
        null
    } catch (_: IOException) {
        null
    }
}
