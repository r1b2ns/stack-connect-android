package one.zerosixteen.stackconnect.core.networkaudit

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.preferences.get
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

enum class AuditRetention(val days: Int) {
    SEVEN_DAYS(7),
    FIFTEEN_DAYS(15),
    THIRTY_DAYS(30),
    ;

    fun cutoff(now: Instant): Instant = now - days.days

    companion object {
        fun of(days: Int): AuditRetention = entries.firstOrNull { it.days == days } ?: FIFTEEN_DAYS
    }
}

class AuditSettings(private val preferences: PreferenceStore, scope: CoroutineScope) {
    val retention: Flow<AuditRetention> = preferences.observe(PreferenceKeys.networkAuditRetentionDays).map(AuditRetention::of)

    val recordsFullBodies: Flow<Boolean> = preferences.observe(PreferenceKeys.networkAuditFullBodies)

    /**
     * For callers that cannot wait. Until the choice is read it says yes: the recorder reads the stored choice
     * again before it saves a body.
     */
    val capturesBodies: StateFlow<Boolean> = recordsFullBodies.stateIn(scope, SharingStarted.Eagerly, true)

    suspend fun currentRetention(): AuditRetention = AuditRetention.of(preferences.get(PreferenceKeys.networkAuditRetentionDays))

    suspend fun setRetention(value: AuditRetention) = preferences.set(PreferenceKeys.networkAuditRetentionDays, value.days)

    suspend fun setRecordsFullBodies(value: Boolean) = preferences.set(PreferenceKeys.networkAuditFullBodies, value)

    internal suspend fun recordsFullBodiesNow(): Boolean = preferences.get(PreferenceKeys.networkAuditFullBodies)
}
