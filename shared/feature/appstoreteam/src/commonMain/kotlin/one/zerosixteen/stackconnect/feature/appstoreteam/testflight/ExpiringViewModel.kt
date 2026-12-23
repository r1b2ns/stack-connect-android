package one.zerosixteen.stackconnect.feature.appstoreteam.testflight

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.StoreAccess
import one.zerosixteen.stackconnect.core.appstoreui.toProblem
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.build_expired
import one.zerosixteen.stackconnect.core.resources.expire_failed
import one.zerosixteen.stackconnect.core.sync.data.AppStoreTestFlightRepository
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ListViewModel

/** A build that waits for a yes to expire, and the one that is expiring. */
@Immutable
data class Expiry(val prompt: BuildModel? = null, val busyId: String? = null)

class TestFlightDependencies(val access: StoreAccess, val testFlight: AppStoreTestFlightRepository)

/** A screen with builds: every one of them can expire a build, in the same way. */
abstract class ExpiringViewModel(
    protected val accountId: String,
    protected val dependencies: TestFlightDependencies,
    tracker: AnalyticsTracker,
    screen: AnalyticsScreen,
) : ListViewModel(tracker, screen) {
    private val current = MutableStateFlow(Expiry())
    val expiry: StateFlow<Expiry> = current.asStateFlow()

    fun askToExpire(build: BuildModel) {
        if (isWriting.value) return
        tap(AnalyticsButton.EXPIRE)
        current.value = Expiry(prompt = build)
    }

    fun closeExpiry() {
        tap(AnalyticsButton.CANCEL)
        current.value = Expiry()
    }

    fun confirmExpiry() {
        val build = current.value.prompt ?: return
        tap(AnalyticsButton.CONFIRM_EXPIRE)
        current.value = Expiry(busyId = build.id)
        write(
            AnalyticsAction.EXPIRE_BUILD,
            onFailure = {
                current.value = Expiry()
                show(it.toProblem().copy(title = UiText.of(Res.string.expire_failed)))
            },
            change = { withAccount { dependencies.testFlight.expire(it, build.id) } },
        ) {
            current.value = Expiry()
            onExpired(build.id)
            tell(Res.string.build_expired)
        }
    }

    /** For a list that is not one of the repository. */
    protected open fun onExpired(buildId: String) = Unit

    protected suspend fun <T> withAccount(change: suspend (AccountModel) -> Outcome<T>): Outcome<T> =
        dependencies.access.withAccount(accountId, change)
}
