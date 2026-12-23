package one.zerosixteen.stackconnect.feature.settings.audit

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.networkaudit.AuditCategory
import one.zerosixteen.stackconnect.core.networkaudit.AuditEvent
import one.zerosixteen.stackconnect.core.networkaudit.AuditRetention
import one.zerosixteen.stackconnect.core.networkaudit.AuditSecretVault
import one.zerosixteen.stackconnect.core.networkaudit.AuditSettings
import one.zerosixteen.stackconnect.core.networkaudit.AuditStore
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.copied_78f7
import one.zerosixteen.stackconnect.core.resources.reveal_the_token_recorded_in_the_network
import one.zerosixteen.stackconnect.core.resources.send
import one.zerosixteen.stackconnect.core.resources.the_token_cant_be_decrypted_on_this
import one.zerosixteen.stackconnect.core.security.AppLock
import one.zerosixteen.stackconnect.core.security.SecretAccess
import one.zerosixteen.stackconnect.core.security.SecretClipboard
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

@Immutable
internal data class EventState(
    val isLoading: Boolean = true,
    /** `null` once loaded: the event was deleted. */
    val event: AuditEvent? = null,
    val retentionDays: Int = AuditRetention.FIFTEEN_DAYS.days,
    /** By `AuditRecorder.secretKey`, `null` while they are hidden. */
    val revealed: Map<String, String>? = null,
    /** The device has a lock to ask for. */
    val canReveal: Boolean = true,
) {
    /** Of the values the user may see: those of the telemetry of the app are never kept. */
    val hasSecrets: Boolean get() = event?.sealedSecrets != null && event.category != AuditCategory.TELEMETRY
    val expiry: Instant? get() = event?.date?.plus(retentionDays.days)
}

internal class EventViewModel(
    private val id: String,
    private val store: AuditStore,
    private val settings: AuditSettings,
    private val vault: AuditSecretVault,
    private val lock: AppLock,
    private val clipboard: SecretClipboard,
    private val clock: Clock,
    private val analytics: AnalyticsTracker,
) : ViewModel() {
    private val current = MutableStateFlow(EventState())
    val state: StateFlow<EventState> = current.asStateFlow()
    private val messages = Channel<UiText>(Channel.BUFFERED)

    /** What to say in a snackbar. */
    val events: Flow<UiText> = messages.receiveAsFlow()

    init {
        viewModelScope.launch {
            val retention = settings.currentRetention()
            val event = store.find(id, retention.cutoff(clock.now()))
            current.value = EventState(false, event, retention.days, canReveal = lock.isAvailable)
        }
    }

    fun reveal() {
        val sealed = current.value.event?.sealedSecrets ?: return
        viewModelScope.launch {
            when (lock.requestSecretAccess(UiText.of(Res.string.reveal_the_token_recorded_in_the_network))) {
                SecretAccess.GRANTED -> {
                    val secrets = vault.open(sealed)
                    current.update { it.copy(revealed = secrets) }
                    if (secrets == null) messages.send(UiText.of(Res.string.the_token_cant_be_decrypted_on_this))
                }

                // The user knows: they cancelled.
                SecretAccess.DENIED -> {}

                SecretAccess.NO_SCREEN_LOCK -> {
                    current.update { it.copy(canReveal = false) }
                }
            }
        }
    }

    fun hide() = current.update { it.copy(revealed = null) }

    /** A credential in clear: the clipboard forgets it soon. */
    fun copySecret(name: String, value: String) {
        clipboard.copy(value, SecretClipboard.CREDENTIAL_LIFETIME)
        if (!clipboard.confirmsCopies) messages.trySend(UiText.of(Res.string.copied_78f7, name))
    }

    fun tapExport() =
        analytics.track(AnalyticsEvent.buttonTap(AnalyticsButton.NETWORK_AUDIT_EVENT_EXPORT, AnalyticsScreen.NETWORK_AUDIT_DETAIL))
}

/** Its folder is known by its date, which only the index has. */
internal suspend fun AuditStore.find(id: String, since: Instant): AuditEvent? =
    summaries(since).firstOrNull { it.id == id }?.let { event(it) }
