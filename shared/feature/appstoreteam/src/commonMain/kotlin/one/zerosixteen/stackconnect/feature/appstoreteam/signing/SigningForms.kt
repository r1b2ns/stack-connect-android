package one.zerosixteen.stackconnect.feature.appstoreteam.signing

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.providers.appstore.ImportedDevice
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.feature.appstoreteam.common.checkFilled

/** A form that makes an identifier or registers a device. */
@Immutable
data class SigningFormState(val platform: String = "IOS", val error: UiText? = null, val isDone: Boolean = false)

abstract class SigningFormViewModel(
    private val accountId: String,
    protected val dependencies: SigningDependencies,
    tracker: AnalyticsTracker,
    screen: AnalyticsScreen,
) : FeatureViewModel(tracker, screen) {
    private val current = MutableStateFlow(SigningFormState())
    val state: StateFlow<SigningFormState> = current.asStateFlow()
    override val isFinished: Boolean get() = current.value.isDone

    fun pick(platform: String) = current.update { it.copy(platform = platform) }

    protected fun send(action: AnalyticsAction, create: suspend (AccountModel, platform: String) -> Outcome<*>) {
        val platform = current.value.platform
        current.update { it.copy(error = null) }
        write<Unit>(
            action,
            mapOf(AnalyticsParameterKey.KIND to platform.analytics),
            onFailure = { error ->
                val problem = error.toSigningProblem()
                if (problem.asksAdmin) show(problem) else current.update { it.copy(error = problem.text) }
            },
            change = { dependencies.access.withAccount(accountId) { account -> create(account, platform).map { } } },
        ) { current.update { it.copy(isDone = true) } }
    }
}

class NewIdentifierViewModel(accountId: String, dependencies: SigningDependencies, tracker: AnalyticsTracker) :
    SigningFormViewModel(accountId, dependencies, tracker, AnalyticsScreen.CREATE_BUNDLE_ID) {
    val identifier = DraftField()
    val name = DraftField()

    fun create() {
        tap(AnalyticsButton.CREATE)
        if (!listOf(identifier.checkFilled(), name.checkFilled()).all { it }) return
        send(AnalyticsAction.CREATE_BUNDLE_ID) { account, platform ->
            dependencies.provisioning.createIdentifier(account, identifier.text.trim(), name.text.trim(), platform)
        }
    }
}

class NewDeviceViewModel(accountId: String, dependencies: SigningDependencies, tracker: AnalyticsTracker) :
    SigningFormViewModel(accountId, dependencies, tracker, AnalyticsScreen.CREATE_DEVICE) {
    val name = DraftField()
    val udid = DraftField()

    /** Said before it is sent, but not refused: Apple can have other shapes one day. */
    val looksWrong: Boolean get() = udid.text.isNotBlank() && !ImportedDevice(udid.text.trim(), "").looksValid

    fun register() {
        tap(AnalyticsButton.REGISTER)
        if (!listOf(name.checkFilled(), udid.checkFilled()).all { it }) return
        send(AnalyticsAction.REGISTER_DEVICE) { account, platform ->
            dependencies.provisioning.registerDevice(account, name.text.trim(), platform, udid.text.trim())
        }
    }
}
