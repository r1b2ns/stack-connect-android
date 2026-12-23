package one.zerosixteen.stackconnect.feature.push.removal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Starts the removal once: the question before it was the confirmation. No analytics: it names what the user had on. */
class RemovalViewModel(private val removal: WebhookRemoval) : ViewModel() {
    val state: StateFlow<RemovalProgress?> = removal.progress.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            // One that ended while nobody looked shows its result.
            if (removal.progress.first()?.isRunning != false) removal.start()
        }
    }

    fun onRetry() {
        viewModelScope.launch { removal.start() }
    }

    fun onClose(onClosed: () -> Unit) {
        viewModelScope.launch {
            removal.close()
            onClosed()
        }
    }
}
