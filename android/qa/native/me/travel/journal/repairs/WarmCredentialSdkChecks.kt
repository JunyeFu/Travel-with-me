package me.travel.journal.repairs

import android.content.Context
import java.io.File
import me.travel.journal.data.CredentialStore
import me.travel.journal.data.Provider
import me.travel.journal.obj
import me.travel.journal.uid
import me.travel.journal.ui.map.AmapPrivacyConsent
import me.travel.journal.ui.map.AmapSdkSession
import me.travel.journal.ui.map.AmapSdkState
import org.json.JSONArray

/** Real vault + existing session gate; the initialization callback never invokes the SDK/network. */
object WarmCredentialSdkChecks {
    @JvmStatic fun run(context: Context): JSONArray {
        val credentials = CredentialStore(File(context.filesDir, "qa-sdk-credentials-${uid()}").apply { mkdirs() })
        val session = AmapSdkSession { credentials.withCredential(Provider.AMapSdk) { it } }
        val consent = AmapPrivacyConsent(true, true, true) // Synthetic gate input, not a recorded user consent.
        var initialized = 0
        credentials.writeCredential(Provider.AMapSdk, "synthetic-sdk-one")
        val originalRevision = credentials.revisions.value.getValue(Provider.AMapSdk)
        val first = session.prepare(consent) { initialized++ }
        val unrelatedSaved = credentials.writeCredential(Provider.DeepSeek, "synthetic-other-provider").accepted
        val unaffected = unrelatedSaved && credentials.revisions.value.getValue(Provider.AMapSdk) == originalRevision &&
            session.prepare(consent) { initialized++ } == AmapSdkState.Initialized && initialized == 1
        credentials.writeCredential(Provider.AMapSdk, "synthetic-sdk-two")
        val replacement = first == AmapSdkState.Initialized &&
            credentials.revisions.value.getValue(Provider.AMapSdk) == originalRevision + 1 &&
            session.prepare(consent) { initialized++ } == AmapSdkState.RestartRequired && initialized == 1
        credentials.resetAllCredentials()
        return JSONArray()
            .put(obj("id" to "C01-sdk-session-unrelated-provider", "passed" to unaffected))
            .put(obj("id" to "C01-sdk-session-replacement-gated", "passed" to replacement))
    }
}
