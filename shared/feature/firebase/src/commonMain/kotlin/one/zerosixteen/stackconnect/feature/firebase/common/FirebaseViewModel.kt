package one.zerosixteen.stackconnect.feature.firebase.common

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsResult
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.appstoreui.Problem
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_firebase_uncertain
import one.zerosixteen.stackconnect.core.resources.retry_9420
import one.zerosixteen.stackconnect.core.sync.data.isUncertain

/** The access prompt while the page of Google is open, and what it gave. */
@Immutable
data class GrantState(val isWorking: Boolean = false, val feedback: UiText? = null)

/** A ViewModel of one Firebase account: its failures come with the words and the way out that fit the account. */
abstract class FirebaseViewModel(
    protected val accountId: String,
    protected val access: FirebaseAccess,
    private val area: FirebaseArea,
    tracker: AnalyticsTracker,
    screen: AnalyticsScreen,
) : FeatureViewModel(tracker, screen) {
    private val granting = MutableStateFlow(GrantState())
    val grant: StateFlow<GrantState> = granting.asStateFlow()

    /** The project the screen is about: where a missing role is given. */
    protected open val projectId: String? = null

    protected val loads = MutableStateFlow(LoadState())
    private val loading = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            access.observeSignIn(accountId).drop(1).collect { signIn ->
                if (!signIn.isExpired && loads.value.failure.asksToSignIn) onAccessGranted()
            }
        }
    }

    /**
     * Reads what the screen shows, one at a time.
     *
     * @param isManual the user asked for it, so it counts for analytics
     * @param hasContent something is on screen: a failure is only told then
     */
    protected fun load(isManual: Boolean, hasContent: suspend () -> Boolean, retry: () -> Unit, read: suspend () -> Outcome<*>) {
        if (!loading.compareAndSet(expect = false, update = true)) return
        loads.update { it.copy(isSyncing = true) }
        viewModelScope.launch {
            val outcome = ifAllowed(read)
            if (isManual) track(AnalyticsAction.REFRESH, outcome)
            val failure = outcome.errorOrNull()?.let { explain(it) }
            if (failure != null && failure !is FirebaseFailure.SignIn && hasContent()) tellStale(failure, retry)
            // Free before the state says so: who waited for it may read again at once.
            loading.value = false
            loads.value = LoadState(isSyncing = false, failure)
        }
    }

    /** [read], unless the Google login never allowed it: the screen then asks for it first. */
    protected suspend fun ifAllowed(read: suspend () -> Outcome<*>): Outcome<*> =
        access.missingAccess(accountId, area)?.let { Outcome.Failure(it) } ?: read()

    protected open suspend fun explain(error: AppError): FirebaseFailure = access.explain(accountId, error, area, projectId)

    /** Reads again what the screen shows, after an access was given or the account signed in again. */
    protected open fun onAccessGranted() = Unit

    fun grantAccess() {
        if (granting.value.isWorking) return
        tap(AnalyticsButton.GRANT_GOOGLE_ACCESS)
        granting.value = GrantState(isWorking = true)
        trackGrant(AnalyticsAction.GOOGLE_SCOPE_GRANT_STARTED)
        viewModelScope.launch {
            val result = access.grant(accountId, area)
            granting.value = GrantState(feedback = (result as? GrantResult.Refused)?.message)
            when (result) {
                GrantResult.Granted -> {
                    trackGrant(AnalyticsAction.GOOGLE_SCOPE_GRANT, AnalyticsResult.SUCCESS)
                    onAccessGranted()
                }

                is GrantResult.Refused -> {
                    val outcome = if (result.category == null) AnalyticsResult.CANCELLED else AnalyticsResult.FAILURE
                    trackGrant(AnalyticsAction.GOOGLE_SCOPE_GRANT, outcome, result.category)
                }

                is GrantResult.SignInNeeded -> {
                    trackGrant(AnalyticsAction.GOOGLE_SCOPE_GRANT, AnalyticsResult.FAILURE, result.failure.category)
                    onSignInNeeded(result.failure)
                }
            }
        }
    }

    private fun trackGrant(action: AnalyticsAction, result: AnalyticsResult? = null, category: AnalyticsErrorCategory? = null) {
        val details = buildMap {
            put(AnalyticsParameterKey.KIND, area.name.lowercase().analytics)
            category?.let { put(AnalyticsParameterKey.ERROR_CATEGORY, it.value.analytics) }
        }
        tracker.track(AnalyticsEvent.action(action, result, screen, details))
    }

    /**
     * A change that was not made, in a dialog. When nobody knows whether it was made it says that instead, and never that
     * it failed.
     */
    protected fun showFailure(error: AppError, title: UiText) {
        viewModelScope.launch {
            val failure = explain(error)
            if (failure is FirebaseFailure.SignIn) return@launch onSignInNeeded(failure)
            val link = (failure as? FirebaseFailure.Refused)?.link
            show(
                Problem(
                    text = failure.text,
                    detail = failure.details,
                    category = failure.category,
                    title = if (error.isUncertain) UiText.of(Res.string.android_firebase_uncertain) else title,
                    link = link?.let { Problem.Link(it.title, it.url, it.button) },
                ),
            )
        }
    }

    /** A change found out that the login expired: the screen shows the prompt instead of its content. */
    protected open fun onSignInNeeded(failure: FirebaseFailure.SignIn) = loads.update { it.copy(failure = failure) }

    /** What is on screen stays: the failure of a refresh is only told. */
    private fun tellStale(failure: FirebaseFailure, retry: () -> Unit) = offer(failure.text, UiText.of(Res.string.retry_9420), retry)
}

private val FirebaseFailure?.asksToSignIn: Boolean
    get() = this is FirebaseFailure.SignIn || (this is FirebaseFailure.Other && isDisconnected)
