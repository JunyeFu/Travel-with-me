package me.travel.journal

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import me.travel.journal.data.DisplayPreferences

class DisplayDraft : ViewModel() {
    var preferences by mutableStateOf(DisplayPreferences())
    var source by mutableStateOf("行程设置")
        private set
    fun open(current: DisplayPreferences, sourceRoute: String) {
        preferences = current.copy()
        source = sourceRoute
    }
    fun reset() { preferences = DisplayPreferences() }
}
