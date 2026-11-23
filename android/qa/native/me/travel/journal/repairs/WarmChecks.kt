package me.travel.journal.repairs

import android.content.Context
import java.io.File
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread
import me.travel.journal.*
import me.travel.journal.data.*
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first

object WarmChecks {
    @JvmStatic fun run(context: Context): JSONArray {
        val results = JSONArray()
        fun check(id: String, passed: Boolean) { results.put(obj("id" to id, "passed" to passed)) }
        val dir = File(context.filesDir, "qa-warm").apply { mkdirs() }
        val file = File(dir, "workspace.json")
        val restore = File(dir, "restore.json")
        val t = trip("原标题", "北京")
        val d = t.getJSONArray("days").getJSONObject(0)
        d.getJSONArray("events").put(obj("id" to "e", "title" to "活动", "note" to "原备注"))
        val seed = export(obj("trips" to JSONArray().put(t), "activeTripId" to t.getString("id")))
        writeAtomic(file, seed)
        val store = WorkspaceStore(file, restore) { seed }
        val gate = CountDownLatch(1)
        val edits = listOf(
            thread {
                gate.await()
                store.mutate { it.getJSONArray("trips").getJSONObject(0).put("title", "新标题"); MutationStatus.applied }
            },
            thread {
                gate.await()
                store.mutate {
                    it.getJSONArray("trips").getJSONObject(0).getJSONArray("days").getJSONObject(0)
                        .getJSONArray("events").getJSONObject(0).put("note", "新备注")
                    MutationStatus.applied
                }
            },
        )
        gate.countDown(); edits.forEach { it.join() }
        val saved = parse(store.raw.value).getJSONArray("trips").getJSONObject(0)
        check("D01-concurrent-fields", saved.title() == "新标题" && saved.getJSONArray("days").getJSONObject(0)
            .getJSONArray("events").getJSONObject(0).optString("note") == "新备注")
        val reopened = WorkspaceStore(file, restore) { error("must read saved file") }
        check("D01-reopen-v6-identity", reopened.snapshot()?.getJSONArray("trips")?.getJSONObject(0)?.getString("id") == t.getString("id") &&
            reopened.snapshot()?.getJSONArray("trips")?.getJSONObject(0)?.getJSONArray("days")?.getJSONObject(0)?.getString("id") == d.getString("id"))
        val blocker = File(dir, "not-a-directory").apply { writeText("blocked") }
        val failing = WorkspaceStore(File(blocker, "workspace.json"), restore) { seed }
        val failure = failing.mutate { it.put("activeTripId", "changed"); MutationStatus.applied }
        check("D01-save-failure-no-publication", failure.status == MutationStatus.save_failed && failing.raw.value == seed)
        val originalEvent = store.snapshot()!!.getJSONArray("trips").getJSONObject(0).getJSONArray("days").getJSONObject(0).getJSONArray("events").getJSONObject(0)
        val form = EventDraft(t, originalEvent, d.getString("id"))
        store.mutate {
            it.getJSONArray("trips").getJSONObject(0).getJSONArray("days").getJSONObject(0).getJSONArray("events").getJSONObject(0).put("title", "另一入口改名")
            MutationStatus.applied
        }
        form.note = "只改备注"
        store.mutate {
            form.applyFields(it.getJSONArray("trips").getJSONObject(0).getJSONArray("days").getJSONObject(0).getJSONArray("events").getJSONObject(0), null, null, null)
            MutationStatus.applied
        }
        val merged = store.snapshot()!!.getJSONArray("trips").getJSONObject(0).getJSONArray("days").getJSONObject(0).getJSONArray("events").getJSONObject(0)
        check("D01-real-form-preserves-other-edit", merged.title() == "另一入口改名" && merged.optString("note") == "只改备注")
        val latestBefore = store.raw.value
        check("D01-missing-no-write", store.mutate { MutationStatus.missing_entity }.status == MutationStatus.missing_entity && store.raw.value == latestBefore)
        check("D01-explicit-empty-replace", store.replace(obj("trips" to JSONArray(), "activeTripId" to JSONObject.NULL), true).accepted && store.snapshot()?.getJSONArray("trips")?.length() == 0)
        check("D01-restore-latest", parse(restore.readText()).getJSONArray("trips").getJSONObject(0).title() == "新标题")
        writeAtomic(file, "broken json")
        check("D01-corrupt-recovery", WorkspaceStore(file, restore) { seed }.snapshot() == null && file.readText() == "broken json")
        val credentialDir = File(dir, "credentials").apply { mkdirs() }
        val credentialFile = File(credentialDir, "credentials.json")
        writeAtomic(credentialFile, "{}")
        val credentials = CredentialStore(credentialDir)
        Provider.entries.forEach { check("C01-save-${it.name}", credentials.writeCredential(it, "synthetic-${it.name}").accepted) }
        check("C01-provider-isolation", Provider.entries.all { provider -> credentials.withCredential(provider) { it == "synthetic-${provider.name}" } == true })
        credentials.writeCredential(Provider.DeepSeek, "synthetic-replacement")
        credentials.clearCredential(Provider.AMapWeb)
        val reopenedCredentials = CredentialStore(credentialDir)
        check("C01-replace-clear-reopen", reopenedCredentials.withCredential(Provider.DeepSeek) { it == "synthetic-replacement" } == true &&
            reopenedCredentials.states.value[Provider.AMapWeb] == CredentialState.NotConfigured && reopenedCredentials.states.value[Provider.AMapSdk] == CredentialState.Configured)
        check("C01-no-plaintext", !credentialFile.readText().contains("synthetic") && !store.raw.value.contains("synthetic"))
        val corruptCiphertext = JSONObject(credentialFile.readText())
        corruptCiphertext.getJSONObject("DeepSeek").put("ciphertext", "AAAA")
        writeAtomic(credentialFile, corruptCiphertext.toString())
        check("C01-ciphertext-tamper", CredentialStore(credentialDir).states.value[Provider.DeepSeek] == CredentialState.RequiresConfiguration)
        writeAtomic(credentialFile, "{\"DeepSeek\":\"broken\"}")
        val invalidCredentials = CredentialStore(credentialDir)
        val unavailable = try { invalidCredentials.withCredential(Provider.DeepSeek) { false }; false } catch (_: CredentialUnavailable) { true }
        check("C01-malformed-is-not-unconfigured", invalidCredentials.states.value[Provider.DeepSeek] == CredentialState.RequiresConfiguration && unavailable)
        writeAtomic(credentialFile, "broken vault")
        val brokenCredentials = CredentialStore(credentialDir)
        check("C01-explicit-corrupt-reset", brokenCredentials.resetAllCredentials().accepted && brokenCredentials.writeCredential(Provider.AMapWeb, "synthetic-new").accepted)

        val presentationDir = File(dir, "presentation-${uid()}").apply { mkdirs() }
        val assets = AssetStore(presentationDir)
        val asset = assets.prepare("synthetic photo".byteInputStream())
        val presentation = PresentationStore(presentationDir, assets)
        presentation.setCover(t.getString("id"), asset)
        presentation.setCover("shared-trip", asset)
        presentation.upsertCustomInfo(t.getString("id"), "e", CustomInfo("info", "note", "门票", "已预约"))
        val profiles = ProfileStore(presentationDir, assets)
        profiles.update(ProfileRole.user, "旅行者", asset)
        val reopenedPresentation = PresentationStore(presentationDir, assets)
        check("D03-reopen-extension-profile", reopenedPresentation.cover(t.getString("id")) == asset && reopenedPresentation.customInfo(t.getString("id"), "e").single().getString("value") == "已预约" &&
            ProfileStore(presentationDir, assets).profile(ProfileRole.user)?.optString("name") == "旅行者")
        val sharedWorkspace = obj("trips" to JSONArray().put(obj("id" to "shared-trip", "days" to JSONArray(), "unscheduled" to JSONArray())))
        val retained = reopenedPresentation.retainEntities(sharedWorkspace)
        check("D03-shared-asset-remains", retained.accepted && reopenedPresentation.cover(t.getString("id")) == null && reopenedPresentation.cover("shared-trip") == asset && assets.file(asset).canRead() && asset in reopenedPresentation.referencedAssets())
        reopenedPresentation.setCover(t.getString("id"), asset)
        val failedAsset = assets.prepare("replacement photo".byteInputStream())
        File(presentation.file.path + ".new").mkdirs()
        check("D03-failed-reference-keeps-old", reopenedPresentation.setCover(t.getString("id"), failedAsset).status == MutationStatus.save_failed && reopenedPresentation.cover(t.getString("id")) == asset && assets.file(asset).canRead())
        check("D03-v6-excludes-extension", !seed.contains("coverAssetId") && !seed.contains("customInfo"))

        runBlocking {
            val preferences = PreferencesStore(context)
            val baseline = preferences.display.first()
            val oldMode = preferences.navigationMode.first()
            writeAtomic(File(dir, "preferences-baseline.json"), displayJson(baseline).put("navigationMode", oldMode).toString())
            val expected = DisplayPreferences(1.3f, .88f, CardDensity.roomy, 16, 12)
            check("D04-five-values-one-apply", preferences.applyDisplayPreferences(expected).accepted && preferences.display.first() == expected && PreferencesStore(context).display.first() == expected)
            val draft = DisplayDraft()
            draft.open(expected, "助手设置")
            draft.reset()
            check("D04-draft-reset-cancel", preferences.display.first() == expected && draft.preferences == DisplayPreferences())
            draft.open(preferences.display.first(), "行程设置")
            check("D04-draft-reopen", draft.preferences == expected && draft.source == "行程设置")
            preferences.setNavigationMode("walking")
            check("D04-mode-independent", preferences.display.first() == expected && preferences.navigationMode.first() == "walking")
        }
        return results
    }

    private fun displayJson(p: DisplayPreferences) = obj("font" to p.fontScale, "width" to p.cardWidthRatio,
        "density" to p.cardDensity.name, "horizontal" to p.horizontalGapDp, "vertical" to p.verticalGapDp)

    @JvmStatic fun reopenPreferences(context: Context): JSONArray = runBlocking {
        val preferences = PreferencesStore(context)
        val expected = DisplayPreferences(1.3f, .88f, CardDensity.roomy, 16, 12)
        val passed = preferences.display.first() == expected && preferences.navigationMode.first() == "walking"
        val credentials = CredentialStore(File(context.filesDir, "qa-warm/credentials"))
        val credentialsPassed = credentials.withCredential(Provider.AMapWeb) { it == "synthetic-new" } == true &&
            credentials.states.value[Provider.DeepSeek] == CredentialState.NotConfigured && credentials.states.value[Provider.AMapSdk] == CredentialState.NotConfigured
        credentials.resetAllCredentials()
        val baseline = JSONObject(File(context.filesDir, "qa-warm/preferences-baseline.json").readText())
        preferences.applyDisplayPreferences(DisplayPreferences(baseline.getDouble("font").toFloat(), baseline.getDouble("width").toFloat(),
            CardDensity.valueOf(baseline.getString("density")), baseline.getInt("horizontal"), baseline.getInt("vertical")))
        preferences.setNavigationMode(baseline.getString("navigationMode"))
        JSONArray().put(obj("id" to "D04-process-reopen", "passed" to passed)).put(obj("id" to "C01-process-reopen", "passed" to credentialsPassed))
    }
}
