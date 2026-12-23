package one.zerosixteen.stackconnect.feature.googleplay.common

import kotlinx.coroutines.flow.Flow
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.providers.errors.PlayOperation
import one.zerosixteen.stackconnect.core.providers.errors.PlayUsersCall
import one.zerosixteen.stackconnect.core.resources.UiText

/** A screen of one Google Play account. */
abstract class PlayViewModel(
    protected val accountId: String,
    protected val access: PlayAccess,
    tracker: AnalyticsTracker,
    screen: AnalyticsScreen,
) : FeatureViewModel(tracker, screen) {
    protected val account: Flow<AccountModel?> = access.accounts.observe(accountId)

    /** The account as it is at this moment, for a request. */
    protected suspend fun <T> withAccount(request: suspend (AccountModel) -> Outcome<T>): Outcome<T> =
        access.accounts.find(accountId)?.let { request(it) }
            ?: Outcome.Failure(AppError.Refused(AppError.Refused.Reason.MISSING_CREDENTIALS))

    protected suspend fun explain(error: AppError, operation: PlayOperation, call: PlayUsersCall? = null): PlayFailure =
        access.explain(access.accounts.find(accountId), error, operation, call)

    /** What a dialog above the screen did, once it is closed. */
    fun announce(text: UiText) = tell(text)

    protected fun trackToggle(action: AnalyticsAction, isOn: Boolean) =
        track(action, Outcome.Success(Unit), mapOf(AnalyticsParameterKey.ENABLED to isOn.analytics))
}
