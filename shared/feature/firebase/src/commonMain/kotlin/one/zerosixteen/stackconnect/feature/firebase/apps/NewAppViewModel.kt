package one.zerosixteen.stackconnect.feature.firebase.apps

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import io.github.r1b2ns.stackcore.NewFirebaseApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.Problem
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.model.FirebaseAppPlatform
import one.zerosixteen.stackconnect.core.providers.errorCategory
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_firebase_app_unknown
import one.zerosixteen.stackconnect.core.resources.android_firebase_bundle_id_missing
import one.zerosixteen.stackconnect.core.resources.android_firebase_package_missing
import one.zerosixteen.stackconnect.core.resources.android_firebase_uncertain
import one.zerosixteen.stackconnect.core.resources.app_created
import one.zerosixteen.stackconnect.core.resources.failed_to_create_app
import one.zerosixteen.stackconnect.core.sync.data.FirebaseProjectRepository
import one.zerosixteen.stackconnect.core.sync.data.isUncertain
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseArea
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseFailure
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseViewModel

@Immutable
data class NewAppState(
    val platform: FirebaseAppPlatform = FirebaseAppPlatform.IOS,
    val isEnteringDetails: Boolean = false,
    val identifierError: UiText? = null,
    /** The app was sent: the form closes, and the list tells how it went. */
    val isSent: Boolean = false,
)

/** Registers an app in two steps. Google creates it in the background: the list may take a moment to have it. */
class NewAppViewModel(
    accountId: String,
    override val projectId: String,
    private val repository: FirebaseProjectRepository,
    private val events: AppEvents,
    access: FirebaseAccess,
    tracker: AnalyticsTracker,
) : FirebaseViewModel(accountId, access, FirebaseArea.PROJECTS, tracker, AnalyticsScreen.CREATE_FIREBASE_APP) {
    private val current = MutableStateFlow(NewAppState())
    val state: StateFlow<NewAppState> = current.asStateFlow()
    override val isFinished: Boolean get() = current.value.isSent

    val identifier = TextFieldState()
    val nickname = TextFieldState()
    val appStoreId = TextFieldState()

    val hasChanges: Boolean get() = listOf(identifier, nickname, appStoreId).any { it.text.isNotBlank() }

    fun pick(platform: FirebaseAppPlatform) {
        tap(AnalyticsButton.SELECT)
        current.update { it.copy(platform = platform, identifierError = null) }
    }

    fun next() {
        tap(AnalyticsButton.CONTINUE)
        current.update { it.copy(isEnteringDetails = true) }
    }

    fun previous() = current.update { it.copy(isEnteringDetails = false, identifierError = null) }

    fun create() {
        tap(AnalyticsButton.CREATE)
        val app = newApp() ?: return
        write(
            AnalyticsAction.CREATE_FIREBASE_APP,
            current.value.platform.asDetail,
            onFailure = ::onFailure,
            change = { repository.createApp(accountId, projectId, app) },
        ) { close(AppEvents.Event(projectId, UiText.of(Res.string.app_created), changesList = true)) }
    }

    private fun newApp(): NewFirebaseApp? {
        val id = identifier.value
        val missing = when (current.value.platform) {
            FirebaseAppPlatform.IOS -> Res.string.android_firebase_bundle_id_missing
            FirebaseAppPlatform.ANDROID -> Res.string.android_firebase_package_missing
            else -> return NewFirebaseApp.Web(nickname.value)
        }
        current.update { it.copy(identifierError = UiText.of(missing).takeIf { id == null }) }
        return when {
            id == null -> null
            current.value.platform == FirebaseAppPlatform.IOS -> NewFirebaseApp.Ios(id, nickname.value, appStoreId.value)
            else -> NewFirebaseApp.Android(id, nickname.value)
        }
    }

    private val TextFieldState.value: String? get() = text.trim().toString().ifEmpty { null }

    /** Sent twice it would be registered twice, so without an answer the form is not offered again. */
    private fun onFailure(error: AppError) {
        if (error.isUncertain) {
            val problem = Problem(
                UiText.of(Res.string.android_firebase_app_unknown),
                category = error.errorCategory,
                title = UiText.of(Res.string.android_firebase_uncertain),
            )
            close(AppEvents.Event(projectId, problem = problem, changesList = true))
        } else {
            showFailure(error, UiText.of(Res.string.failed_to_create_app))
        }
    }

    /** The list below reads again and shows the prompt. */
    override fun onSignInNeeded(failure: FirebaseFailure.SignIn) = close(AppEvents.Event(projectId, changesList = true))

    private fun close(event: AppEvents.Event) {
        events.send(event)
        current.update { it.copy(isSent = true) }
    }
}
