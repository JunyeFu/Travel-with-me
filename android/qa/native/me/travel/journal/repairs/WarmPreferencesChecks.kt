package me.travel.journal.repairs

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import me.travel.journal.DisplayDraft
import me.travel.journal.data.CardDensity
import me.travel.journal.data.DisplayPreferences
import me.travel.journal.data.MutationStatus
import me.travel.journal.data.PreferencesStore
import me.travel.journal.obj
import me.travel.journal.uid
import org.json.JSONArray

object WarmPreferencesChecks {
    @JvmStatic fun run(context: Context): JSONArray = runBlocking {
        val results = JSONArray()
        fun check(id: String, passed: Boolean) { results.put(obj("id" to id, "passed" to passed)) }
        val dir = File(context.filesDir, "qa-warm/preferences-${uid()}").apply { mkdirs() }
        val job = SupervisorJob()
        val scope = CoroutineScope(Dispatchers.IO + job)
        try {
            val data = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "display.preferences_pb") }
            val preferences = PreferencesStore(data)
            val baseline = preferences.display.first()
            val expected = DisplayPreferences(1.15f, .94f, CardDensity.comfortable, 12, 16)
            preferences.setNavigationMode("walking")
            withTimeout(5_000) {
                val firstReady = CompletableDeferred<Unit>()
                val secondReady = CompletableDeferred<Unit>()
                val first = async {
                    preferences.display.onEach { firstReady.complete(Unit) }.take(2).toList()
                }
                val second = async {
                    PreferencesStore(data).display.onEach { secondReady.complete(Unit) }.take(2).toList()
                }
                firstReady.await()
                secondReady.await()
                val applied = preferences.applyDisplayPreferences(expected)
                check("D04-active-observers-atomic", applied.accepted && baseline == DisplayPreferences() &&
                    first.await() == listOf(baseline, expected) && second.await() == listOf(baseline, expected))
            }
            check("D04-display-apply-keeps-navigation", preferences.navigationMode.first() == "walking" &&
                preferences.display.first() == expected)

            val blocker = File(dir, "not-a-directory").apply { writeText("blocked") }
            val failing = PreferencesStore(PreferenceDataStoreFactory.create(scope = scope) {
                File(blocker, "display.preferences_pb")
            })
            val official = failing.display.first()
            val draft = DisplayDraft().apply {
                open(official, "行程设置")
                this.preferences = expected
            }
            val failure = failing.applyDisplayPreferences(draft.preferences)
            check("D04-save-failure-keeps-official-and-draft", failure.status == MutationStatus.save_failed &&
                failing.display.first() == official && draft.preferences == expected)
        } finally {
            job.cancelAndJoin()
        }
        results
    }
}
