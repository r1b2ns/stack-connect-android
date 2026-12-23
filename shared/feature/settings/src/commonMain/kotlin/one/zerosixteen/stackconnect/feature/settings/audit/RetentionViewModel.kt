package one.zerosixteen.stackconnect.feature.settings.audit

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.networkaudit.AuditRecorder
import one.zerosixteen.stackconnect.core.networkaudit.AuditRetention
import one.zerosixteen.stackconnect.core.networkaudit.AuditSettings
import one.zerosixteen.stackconnect.core.networkaudit.AuditStorageStats
import one.zerosixteen.stackconnect.core.networkaudit.AuditStore
import one.zerosixteen.stackconnect.core.resources.send
import kotlin.time.Clock
import kotlin.time.Instant

@Immutable
internal data class RetentionState(
    val retention: AuditRetention = AuditRetention.FIFTEEN_DAYS,
    val recordsBodies: Boolean = true,
    val stats: AuditStorageStats = AuditStorageStats(),
    /** A shorter period that would delete events now: the user decides first. */
    val reduction: Reduction? = null,
    val asksToDelete: Boolean = false,
) {
    @Immutable
    data class Reduction(val to: AuditRetention, val eventCount: Int, val before: Instant)
}

internal class RetentionViewModel(
    private val store: AuditStore,
    private val settings: AuditSettings,
    private val recorder: AuditRecorder,
    private val clock: Clock,
) : ViewModel() {
    private class Questions(val reduction: RetentionState.Reduction? = null, val asksToDelete: Boolean = false)

    private val questions = MutableStateFlow(Questions())
    private val deleted = Channel<Unit>(Channel.CONFLATED)

    /** Each time the log was emptied. */
    val deletions: Flow<Unit> = deleted.receiveAsFlow()

    val state: StateFlow<RetentionState> = combine(
        settings.retention,
        settings.recordsFullBodies,
        store.revision.map { store.stats() },
        questions,
    ) { retention, recordsBodies, stats, questions ->
        RetentionState(retention, recordsBodies, stats, questions.reduction, questions.asksToDelete)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RetentionState())

    fun choose(retention: AuditRetention) {
        viewModelScope.launch {
            val cutoff = retention.cutoff(clock.now())
            val count = if (retention.days < settings.currentRetention().days) store.count(cutoff) else 0
            if (count > 0) {
                questions.value = Questions(RetentionState.Reduction(retention, count, cutoff))
            } else {
                questions.value = Questions()
                settings.setRetention(retention)
            }
        }
    }

    fun reduce() {
        val reduction = questions.value.reduction ?: return
        questions.value = Questions()
        viewModelScope.launch {
            settings.setRetention(reduction.to)
            recorder.purgeExpired()
        }
    }

    fun setRecordsBodies(isOn: Boolean) {
        viewModelScope.launch { settings.setRecordsFullBodies(isOn) }
    }

    fun askToDelete() {
        questions.value = Questions(asksToDelete = true)
    }

    fun cancel() {
        questions.value = Questions()
    }

    fun deleteAll() {
        cancel()
        viewModelScope.launch {
            recorder.deleteAll()
            deleted.send(Unit)
        }
    }
}
