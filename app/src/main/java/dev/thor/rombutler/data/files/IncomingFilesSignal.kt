package dev.thor.rombutler.data.files

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/** Tells the scan screen that files arrived while it was already visible. */
@Singleton
class IncomingFilesSignal @Inject constructor() {

    private val _arrivals = MutableStateFlow(0)

    /** Counts up with every finished import. */
    val arrivals: StateFlow<Int> = _arrivals.asStateFlow()

    fun filesArrived() = _arrivals.update { it + 1 }
}
