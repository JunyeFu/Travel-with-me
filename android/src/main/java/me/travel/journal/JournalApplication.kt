package me.travel.journal

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import me.travel.journal.application.BackupActions
import me.travel.journal.application.BackupRecovery

/** Process startup runs before either data store; Activity recreation never restarts a restore. */
class JournalApplication : Application() {
    val journalModel: JournalModel by lazy { JournalModel(this) }
    private val recoveryValue = MutableStateFlow<BackupRecovery?>(null)
    val startupRecovery = recoveryValue.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        CoroutineScope(Dispatchers.IO).launch {
            recoveryValue.value = BackupActions.recoverIfInterrupted(filesDir)
        }
    }

    fun recoveryCompleted() { recoveryValue.value = BackupRecovery(true, true) }
}
