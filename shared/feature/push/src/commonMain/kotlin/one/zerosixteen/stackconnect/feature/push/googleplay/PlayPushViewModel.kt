package one.zerosixteen.stackconnect.feature.push.googleplay

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.PushAlertCategory
import one.zerosixteen.stackconnect.core.model.PushHook
import one.zerosixteen.stackconnect.core.push.hooks.PlayAlertKind
import one.zerosixteen.stackconnect.core.push.hooks.PlayRevenuePush
import one.zerosixteen.stackconnect.core.push.hooks.PushFailure
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.no_test_notification_yet_check_the_topic
import one.zerosixteen.stackconnect.core.resources.the_setting_couldnt_be_saved_try_again
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import one.zerosixteen.stackconnect.core.sync.data.ProjectRepository
import one.zerosixteen.stackconnect.feature.push.appstore.revenueKey
import one.zerosixteen.stackconnect.feature.push.common.AdminRequest
import one.zerosixteen.stackconnect.feature.push.common.ChangeReport
import one.zerosixteen.stackconnect.feature.push.common.ProviderViewModel
import one.zerosixteen.stackconnect.feature.push.common.PushServices
import one.zerosixteen.stackconnect.feature.push.common.PushTarget
import one.zerosixteen.stackconnect.feature.push.common.missingAccount

class PlayParts(
    val accounts: AccountRepository,
    val apps: PlayAppRepository,
    val projects: ProjectRepository,
    val push: PlayRevenuePush,
)

/** What is left to do in Play Console, and whether its test arrived. */
@Immutable
data class PlaySetup(
    val accountId: String,
    val accountName: String,
    val topic: String,
    val request: AdminRequest,
    val test: Test = Test.Waiting,
) {
    sealed interface Test {
        data object Waiting : Test

        data object Received : Test

        data class Missing(val text: UiText) : Test
    }
}

class PlayPushViewModel(target: PushTarget, private val parts: PlayParts, services: PushServices) :
    ProviderViewModel(services, target, AnalyticsScreen.PUSH_SETTINGS_GOOGLE_PLAY) {
    private val alerts: Flow<PlayAlerts> = combine(
        parts.accounts.accounts,
        parts.apps.observeApps(),
        parts.accounts.releaseAlertAccountIds,
        parts.push.hooks,
        target.projectId?.let(parts.projects::observe) ?: flowOf(null),
    ) { accounts, apps, released, hooks, project -> PlaySources(accounts, apps, released, hooks, project).toAlerts(target) }

    /** `null` until read. */
    val state: StateFlow<PlayAlerts?> = alerts.stateIn(viewModelScope, whileShown, null)

    private val currentSetup = MutableStateFlow<PlaySetup?>(null)
    private var waiting: Job? = null

    /** The open sheet. */
    val setup: StateFlow<PlaySetup?> = currentSetup

    /** Everything on screen is stored here. */
    override suspend fun read() = Unit

    fun onReleaseAlerts(row: PlayAccountAlerts, isOn: Boolean) =
        changes.run(row.releaseKey, toggled(RELEASES, isOn)) {
            if (parts.accounts.setReleaseAlerts(row.accountId, isOn) is Outcome.Failure) throw notSaved()
        }

    private fun notSaved() = PushFailure(
        PushFailure.Kind.OTHER,
        UiText.of(Res.string.the_setting_couldnt_be_saved_try_again),
        AnalyticsErrorCategory.STORAGE,
        isRetryable = true,
    )

    private fun toggled(kind: String, isOn: Boolean) = ChangeReport(
        AnalyticsAction.TOGGLE_ALERT_CATEGORY,
        mapOf(AnalyticsParameterKey.KIND to kind.analytics, AnalyticsParameterKey.ENABLED to isOn.analytics),
    )

    fun onRevenue(row: PlayAccountAlerts, isOn: Boolean) {
        val action = if (isOn) AnalyticsAction.ENABLE_REVENUE_ALERTS else AnalyticsAction.DISABLE_REVENUE_ALERTS
        changes.run(row.revenueKey, ChangeReport(action), services.requests::ofGoogleCloud) {
            val account = parts.accounts.find(row.accountId) ?: throw missingAccount()
            val hook = row.hook
            if (isOn) {
                val made = parts.push.enable(account, row.apps, PlayAlertKind.defaults)
                if (!made.testReceived) openSetup(made)
            } else if (hook != null) {
                parts.push.disable(account, hook)
            }
        }
    }

    fun onKind(row: PlayAccountAlerts, kind: PlayAlertKind, isOn: Boolean) {
        val hook = row.hook ?: return
        changes.run(kindKey(row, kind), toggled(kind.raw, isOn)) {
            val _ = parts.push.setCategories(hook, mapOf(kind to isOn))
            // Without its own switch no renewal would show.
            if (kind == PlayAlertKind.RENEWAL && isOn) onCategory(PushAlertCategory.REVENUE_RENEWALS, isOn = true)
        }
    }

    fun onOpenSetup(row: PlayAccountAlerts) {
        row.hook?.let { viewModelScope.launch { openSetup(it) } }
    }

    private suspend fun openSetup(hook: PushHook) {
        val topic = PlayRevenuePush.topicName(hook.projectId.orEmpty())
        currentSetup.value = PlaySetup(
            hook.accountId,
            parts.accounts
                .find(hook.accountId)
                ?.name
                .orEmpty(),
            topic,
            services.requests.ofPlayConsole(topic, hook.apps.map { it.name }),
            if (hook.testReceived) PlaySetup.Test.Received else PlaySetup.Test.Waiting,
        )
    }

    /** While the sheet is on screen. It asks the push service every few seconds. */
    fun onSetupShown() {
        val shown = currentSetup.value ?: return
        if (shown.test == PlaySetup.Test.Waiting &&
            waiting?.isActive != true
        ) {
            waiting = viewModelScope.launch { awaitTest(shown.accountId) }
        }
    }

    fun onSetupHidden() {
        waiting?.cancel()
        waiting = null
    }

    fun onRetryTest() {
        currentSetup.update { it?.copy(test = PlaySetup.Test.Waiting) }
        onSetupShown()
    }

    fun onCloseSetup() {
        onSetupHidden()
        currentSetup.value = null
    }

    fun onOpenPlayConsole() = tap(AnalyticsButton.OPEN_PLAY_CONSOLE)

    private suspend fun awaitTest(accountId: String) {
        val hook = parts.push.hooks
            .first()
            .find { it.accountId == accountId } ?: return
        val result = try {
            if (parts.push.awaitTest(hook) == null) {
                PlaySetup.Test.Missing(UiText.of(Res.string.no_test_notification_yet_check_the_topic))
            } else {
                PlaySetup.Test.Received
            }
        } catch (failure: PushFailure) {
            PlaySetup.Test.Missing(failure.text)
        }
        currentSetup.update { if (it?.accountId == accountId) it.copy(test = result) else it }
    }

    companion object {
        /** How iOS names the switch of the releases. */
        private const val RELEASES = "googleplay_releases"

        internal fun kindKey(row: PlayAccountAlerts, kind: PlayAlertKind) = "${row.accountId}.kind.${kind.raw}"
    }
}
