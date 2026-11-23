package me.travel.journal.repairs

import android.content.Context
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import me.travel.journal.data.CredentialState
import me.travel.journal.data.CredentialStore
import me.travel.journal.data.CredentialUnavailable
import me.travel.journal.data.MutationStatus
import me.travel.journal.data.Provider
import me.travel.journal.obj
import me.travel.journal.ui.map.AmapPrivacyConsent
import me.travel.journal.ui.map.AmapSdkSession
import me.travel.journal.ui.map.AmapSdkState
import me.travel.journal.writeAtomic
import org.json.JSONArray
import org.json.JSONObject

/** Synthetic credentials only; never reads the application's configured provider values. */
object WarmCredentialChecks {
    private fun directory(context: Context) = File(context.filesDir, "qa-warm-credentials").apply { mkdirs() }
    private fun secret(provider: Provider, version: String) = "C01-synthetic-${provider.name}-$version"

    private fun matches(store: CredentialStore, expected: Map<Provider, String>): Boolean =
        Provider.entries.all { provider ->
            val configured = provider in expected
            store.states.value[provider] == (if (configured) CredentialState.Configured else CredentialState.NotConfigured) &&
                store.withCredential(provider) { it == expected[provider] } == (if (configured) true else null)
        }

    @JvmStatic fun run(context: Context): JSONArray {
        val results = JSONArray()
        fun check(id: String, passed: Boolean) { results.put(obj("id" to id, "passed" to passed)) }
        val dir = directory(context)
        val file = File(dir, "credentials.json")
        writeAtomic(file, "{}")
        val store = CredentialStore(dir)
        val expected = mutableMapOf<Provider, String>()
        check("C01-independent-empty", matches(store, expected))
        Provider.entries.forEach { provider ->
            val value = secret(provider, "original")
            val before = store.revisions.value
            val saved = store.writeCredential(provider, value).accepted
            expected[provider] = value
            check("C01-independent-save-${provider.name}", saved && matches(CredentialStore(dir), expected) &&
                store.revisions.value == before + (provider to (before.getValue(provider) + 1)))
        }
        check("C01-revision-process-local", CredentialStore(dir).revisions.value.values.all { it == 0 })
        Provider.entries.forEach { provider ->
            val value = secret(provider, "replacement")
            val before = store.revisions.value
            val previousStates = store.states.value
            val observed = mutableListOf<Map<Provider, Int>>()
            val saved = runBlocking {
                val observer = launch(Dispatchers.Unconfined) { store.revisions.collect { observed.add(it) } }
                try { store.writeCredential(provider, value).accepted }
                finally { observer.cancelAndJoin() }
            }
            expected[provider] = value
            check("C01-independent-replace-${provider.name}", saved && matches(CredentialStore(dir), expected))
            check("C01-revision-replacement-${provider.name}", saved && store.states.value == previousStates &&
                observed == listOf(before, before + (provider to (before.getValue(provider) + 1))))
        }
        check("C01-independent-encrypted-file", !file.readText().contains("C01-synthetic-"))
        val sdkSession = AmapSdkSession { store.withCredential(Provider.AMapSdk) { it } }
        val consent = AmapPrivacyConsent(true, true, true)
        var sdkInitializations = 0
        val sdkStarted = sdkSession.prepare(consent) { sdkInitializations++ }
        Provider.entries.forEach { provider ->
            val before = store.revisions.value
            val cleared = store.clearCredential(provider).accepted
            expected.remove(provider)
            check("C01-independent-clear-${provider.name}", cleared && matches(CredentialStore(dir), expected) &&
                store.revisions.value == before + (provider to (before.getValue(provider) + 1)))
        }
        check("C01-sdk-session-clear-stops-map", sdkStarted == AmapSdkState.Initialized &&
            sdkSession.prepare(consent) { sdkInitializations++ } == AmapSdkState.NotConfigured && sdkInitializations == 1)

        Provider.entries.forEach { store.writeCredential(it, secret(it, "replacement")) }
        val corrupt = JSONObject(file.readText())
        corrupt.getJSONObject(Provider.AMapWeb.name).put("ciphertext", "AAAA")
        writeAtomic(file, corrupt.toString())
        val damaged = CredentialStore(dir)
        val unavailable = try {
            damaged.withCredential(Provider.AMapWeb) { false }
            false
        } catch (error: CredentialUnavailable) {
            error.message == "凭据无法解密，请在服务配置中重新填写"
        }
        check("C01-independent-corrupt-provider", unavailable &&
            damaged.states.value[Provider.AMapWeb] == CredentialState.RequiresConfiguration &&
            listOf(Provider.DeepSeek, Provider.AMapSdk).all { provider ->
                damaged.states.value[provider] == CredentialState.Configured &&
                    damaged.withCredential(provider) { it == secret(provider, "replacement") } == true
            })
        val repaired = damaged.writeCredential(Provider.AMapWeb, secret(Provider.AMapWeb, "replacement")).accepted
        val replacements = Provider.entries.associateWith { secret(it, "replacement") }
        check("C01-independent-corrupt-replace", repaired && matches(CredentialStore(dir), replacements))

        writeAtomic(file, "broken vault")
        val broken = CredentialStore(dir)
        val beforeFailure = broken.revisions.value
        val failedWrite = broken.writeCredential(Provider.DeepSeek, secret(Provider.DeepSeek, "replacement"))
        val failedClear = broken.clearCredential(Provider.AMapWeb)
        check("C01-independent-broken-vault-no-auto-reset",
            broken.states.value.values.all { it == CredentialState.RequiresConfiguration } &&
                !failedWrite.accepted && !failedClear.accepted && file.readText() == "broken vault")
        check("C01-revision-failed-write-clear", !failedWrite.accepted && !failedClear.accepted &&
            broken.revisions.value == beforeFailure)
        check("C01-independent-explicit-reset", broken.resetAllCredentials().accepted && matches(CredentialStore(dir), emptyMap()) &&
            broken.revisions.value == beforeFailure.mapValues { (_, revision) -> revision + 1 })

        val blocked = CredentialStore(File(dir, "not-a-directory").apply { writeText("blocked") })
        val blockedRevision = blocked.revisions.value
        val blockedStates = blocked.states.value
        val failures = listOf(blocked.writeCredential(Provider.AMapSdk, secret(Provider.AMapSdk, "replacement")),
            blocked.clearCredential(Provider.AMapSdk), blocked.resetAllCredentials())
        check("C01-revision-io-failure", failures.all { it.status == MutationStatus.save_failed } &&
            blocked.revisions.value == blockedRevision && blocked.states.value == blockedStates)

        val prepared = Provider.entries.map { broken.writeCredential(it, replacements.getValue(it)).accepted }.all { it }
        check("C01-independent-process-prepared", prepared && matches(CredentialStore(dir), replacements))
        return results
    }

    /** Run in a later instrumentation process, after run(). Clears only this suite's synthetic vault. */
    @JvmStatic fun reopen(context: Context): JSONArray {
        val store = CredentialStore(directory(context))
        val results = JSONArray()
        Provider.entries.forEach { provider ->
            results.put(obj("id" to "C01-independent-process-${provider.name}", "passed" to
                (store.states.value[provider] == CredentialState.Configured &&
                    store.withCredential(provider) { it == secret(provider, "replacement") } == true)))
        }
        results.put(obj("id" to "C01-independent-process-reset", "passed" to store.resetAllCredentials().accepted))
        return results
    }
}
