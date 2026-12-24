package one.zerosixteen.stackconnect.feature.appstore.app

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.appstoreui.StoreAccess
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.VersionNumbers
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.sync.appstore.AppStoreVersionWriter
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository

@Immutable
data class NewVersionState(
    val platforms: Set<AppPlatform> = emptySet(),
    val isVersionMissing: Boolean = false,
    val isPlatformMissing: Boolean = false,
    val error: UiText? = null,
    val isDone: Boolean = false,
)

/** Creates one version for each platform the user turned on, one after the other. */
class NewVersionViewModel(
    private val accountId: String,
    private val appId: String,
    private val access: StoreAccess,
    private val apps: AppStoreAppRepository,
    private val writer: AppStoreVersionWriter,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.CREATE_PLATFORM) {
    private val current = MutableStateFlow(NewVersionState())

    /** Made by an earlier try that stopped halfway: they are not made again. */
    private val created = mutableSetOf<AppPlatform>()

    val state: StateFlow<NewVersionState> = current.asStateFlow()
    override val isFinished: Boolean get() = current.value.isDone
    val version = TextFieldState()
    private var suggestion = ""

    init {
        viewModelScope.launch {
            val names = apps.observeVersions(accountId, appId).first().mapNotNull { it.versionString }
            suggestion = VersionNumbers.next(names)
            if (version.text.isEmpty()) version.setTextAndPlaceCursorAtEnd(suggestion)
        }
    }

    val hasChanges: Boolean get() = current.value.platforms.isNotEmpty() || version.text.toString() != suggestion

    fun toggle(platform: AppPlatform, isOn: Boolean) = current.update {
        it.copy(platforms = if (isOn) it.platforms + platform else it.platforms - platform, isPlatformMissing = false)
    }

    fun create() {
        tap(AnalyticsButton.ADD)
        val name = version.text.trim().toString()
        val platforms = current.value.platforms
        current.update { it.copy(isVersionMissing = name.isEmpty(), isPlatformMissing = platforms.isEmpty(), error = null) }
        if (name.isEmpty() || platforms.isEmpty()) return
        write(
            AnalyticsAction.CREATE_VERSION,
            mapOf(AnalyticsParameterKey.COUNT to platforms.size.analytics),
            onFailure = { error -> current.update { it.copy(error = AppStoreErrors.text(error)) } },
            change = { access.withAccount(accountId) { create(it, platforms.sorted() - created, name) } },
        ) {
            current.update { it.copy(isDone = true) }
        }
    }

    private suspend fun create(account: AccountModel, platforms: List<AppPlatform>, name: String): Outcome<Unit> {
        platforms.forEach { platform ->
            writer.create(account, appId, platform, name).onSuccess { created += platform }.errorOrNull()?.let {
                if (created.isNotEmpty()) apps.refreshVersions(accountId, appId)
                return Outcome.Failure(it)
            }
        }
        // They exist already: not reading them now is no failure.
        val _ = apps.refreshVersions(accountId, appId)
        return Outcome.Success(Unit)
    }
}
