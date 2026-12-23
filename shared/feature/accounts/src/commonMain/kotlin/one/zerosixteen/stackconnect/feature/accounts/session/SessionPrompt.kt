package one.zerosixteen.stackconnect.feature.accounts.session

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.StackBottomSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.model.isAppleIdSession
import one.zerosixteen.stackconnect.core.navigation.AppOverlay
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.preferences.PreferenceKeys
import one.zerosixteen.stackconnect.core.preferences.PreferenceStore
import one.zerosixteen.stackconnect.core.providers.appstore.AppleAutoSignIn
import one.zerosixteen.stackconnect.core.providers.appstore.AppleAutoSignInState
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionReferences
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.not_now
import one.zerosixteen.stackconnect.core.resources.sign_in_again
import one.zerosixteen.stackconnect.core.resources.sign_in_to_apple_again
import one.zerosixteen.stackconnect.core.resources.your_apple_id_session_for_app_store
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** @param accountId one of the accounts of this Apple ID: signing in again with it repairs them all */
@Immutable
internal data class ExpiredSession(val appleId: String, val accountId: String)

/**
 * Asks to sign in again when the session of an Apple ID ended and the app cannot renew it by itself. Once for an Apple ID
 * until the app starts again, and never while the feature is off.
 */
internal class SessionPromptViewModel(
    accounts: AccountRepository,
    preferences: PreferenceStore,
    private val references: AppleSessionReferences,
    private val automatic: AppleAutoSignIn,
    flags: FeatureFlags,
    private val analytics: AnalyticsTracker,
) : ViewModel() {
    private val asked = MutableStateFlow<Set<String>>(emptySet())

    val state: StateFlow<ExpiredSession?> = combine(
        // The outcome of the last try is part of the decision, so that it is asked again after each one.
        combine(
            preferences.observe(PreferenceKeys.expiredAppleIds),
            preferences.observe(PreferenceKeys.appleAutoReauthAttempts),
        ) { ids, _ -> ids },
        automatic.states,
        flags.changes,
        accounts.accounts,
        asked,
    ) { expired, states, values, all, answered ->
        if (!values.isEnabled(FeatureFlag.APPLE_ID_SIGN_IN)) return@combine null
        val signedIn = all.filter { it.isAppleIdSession }.map { it.id }
        expired.sorted().filter { it !in answered && needsUser(it, states[it]) }.firstNotNullOfOrNull { appleId ->
            references.accountsUsing(appleId, signedIn).firstOrNull()?.let { ExpiredSession(appleId, it) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    /** A code that Apple sent needs the user too: the sign-in then goes on where the app left it. */
    private suspend fun needsUser(appleId: String, state: AppleAutoSignInState?): Boolean = when (state) {
        AppleAutoSignInState.Reconnecting -> false
        is AppleAutoSignInState.AwaitingCode -> true
        null -> !automatic.handlesExpiry(appleId)
    }

    fun onSignIn(session: ExpiredSession) {
        tap(AnalyticsButton.SIGN_IN_AGAIN)
        asked.update { it + session.appleId }
    }

    fun onNotNow(session: ExpiredSession) {
        tap(AnalyticsButton.NOT_NOW)
        asked.update { it + session.appleId }
        viewModelScope.launch { automatic.dismissChallenge(session.appleId) }
    }

    private fun tap(button: AnalyticsButton) = analytics.track(AnalyticsEvent.buttonTap(button, AnalyticsScreen.APPLE_SESSION_EXPIRED))
}

internal class SessionPromptOverlay : AppOverlay {
    @Composable
    override fun Content(navigator: Navigator) {
        val viewModel = koinViewModel<SessionPromptViewModel>()
        val session = viewModel.state.collectAsStateWithLifecycle().value ?: return
        TrackedScreen(AnalyticsScreen.APPLE_SESSION_EXPIRED) {
            StackBottomSheet(onDismiss = { viewModel.onNotNow(session) }, title = stringResource(Res.string.sign_in_to_apple_again)) {
                SessionPrompt(
                    session.appleId,
                    onSignIn = {
                        viewModel.onSignIn(session)
                        navigator.open(ConnectAccountRoute.reconnect(session.accountId, ConnectSource.OTHER))
                    },
                    onNotNow = { viewModel.onNotNow(session) },
                )
            }
        }
    }
}

@Composable
internal fun SessionPrompt(
    appleId: String,
    onSignIn: () -> Unit,
    onNotNow: () -> Unit,
) = Column(Modifier.padding(horizontal = screenMargin())) {
    Text(stringResource(Res.string.your_apple_id_session_for_app_store), color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(appleId, Modifier.padding(vertical = Spacing.l), style = MaterialTheme.typography.titleMedium)
    StackButton(stringResource(Res.string.sign_in_again), onSignIn, Modifier.fillMaxWidth(), size = ButtonSize.MEDIUM)
    StackButton(
        stringResource(Res.string.not_now),
        onNotNow,
        Modifier.fillMaxWidth().padding(top = Spacing.s, bottom = Spacing.l),
        emphasis = ButtonEmphasis.TEXT,
        size = ButtonSize.MEDIUM,
    )
}

@StackScreenPreview
@Composable
private fun SessionPromptPreview() = PreviewTheme { SessionPrompt("jordan.avery@mail.example", onSignIn = {}, onNotNow = {}) }
