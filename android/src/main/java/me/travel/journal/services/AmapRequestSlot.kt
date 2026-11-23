package me.travel.journal.services

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AmapRequestState<I, T>(val input: I?, val result: AmapResult<T>)

/** One UI-owned slot per search, POI selection or road leg. Call on the owning UI thread. */
class AmapRequestSlot<I, T>(private val scope: CoroutineScope) {
    private var generation = 0
    private var job: Job? = null
    private val current = MutableStateFlow(AmapRequestState<I, T>(null, AmapResult.Cancelled))
    val state = current.asStateFlow()

    fun submit(input: I, query: suspend (I) -> AmapResult<T>) {
        val requested = ++generation
        job?.cancel()
        current.value = AmapRequestState(input, AmapResult.Pending)
        job = scope.launch {
            try {
                val result = query(input)
                if (generation == requested && current.value.input == input)
                    current.value = AmapRequestState(input, result)
            } catch (cancelled: CancellationException) {
                if (generation == requested) current.value = AmapRequestState(input, AmapResult.Cancelled)
                throw cancelled
            }
        }
    }

    fun cancel() {
        generation++
        job?.cancel()
        current.value = AmapRequestState(current.value.input, AmapResult.Cancelled)
    }

    /** Input clearing invalidates even a non-cooperative old response immediately. */
    fun clear() {
        cancel()
        current.value = AmapRequestState(null, AmapResult.Cancelled)
    }
}
