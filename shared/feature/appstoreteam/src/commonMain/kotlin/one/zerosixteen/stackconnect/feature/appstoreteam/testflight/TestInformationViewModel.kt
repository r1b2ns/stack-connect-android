package one.zerosixteen.stackconnect.feature.appstoreteam.testflight

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import io.ktor.client.call.save
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.appstoreui.toProblem
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.ReviewContactModel
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_field_required
import one.zerosixteen.stackconnect.core.resources.android_phone_required
import one.zerosixteen.stackconnect.core.sync.data.TestInformation
import one.zerosixteen.stackconnect.feature.appstoreteam.common.checkEmail
import one.zerosixteen.stackconnect.feature.appstoreteam.common.checkFilled
import one.zerosixteen.stackconnect.feature.appstoreteam.common.explanation

/** The fields of what Apple's beta reviewers and the testers get. */
@Stable
class TestInformationForm {
    var isSignInRequired by mutableStateOf(false)
    private var savedSignInRequired by mutableStateOf(false)
    val description = DraftField()
    val feedbackEmail = DraftField()
    val firstName = DraftField()
    val lastName = DraftField()
    val phone = DraftField()
    val email = DraftField()
    val userName = DraftField()
    val password = DraftField()

    private val texts get() = listOf(description, feedbackEmail)
    private val contact get() = listOf(firstName, lastName, phone, email, userName, password)
    val hasChanges: Boolean get() = isSignInRequired != savedSignInRequired || (texts + contact).any { it.isChanged }

    fun load(information: TestInformation) {
        description.load(information.texts?.description)
        feedbackEmail.load(information.texts?.feedbackEmail)
        val contact = information.contact ?: return
        savedSignInRequired = contact.isDemoAccountRequired == true
        isSignInRequired = savedSignInRequired
        firstName.load(contact.firstName)
        lastName.load(contact.lastName)
        phone.load(contact.phone)
        email.load(contact.email)
        userName.load(contact.demoAccountName)
        password.load(contact.demoAccountPassword)
    }

    /** @param hasContact without a contact at Apple there is nothing to check in it. */
    fun check(hasContact: Boolean): Boolean {
        val checks = mutableListOf(description.checkFilled() && description.checkLimit(DESCRIPTION_LIMIT), feedbackEmail.checkEmail())
        if (hasContact) {
            checks += listOf(firstName.checkFilled(), lastName.checkFilled(), checkPhone(), email.checkEmail())
            if (isSignInRequired) {
                checks += listOf(userName.checkFilled(), password.checkFilled())
            } else {
                listOf(userName, password).forEach { it.error = null }
            }
        }
        return checks.all { it }
    }

    private fun checkPhone(): Boolean {
        phone.error = when {
            phone.text.isBlank() -> UiText.of(Res.string.android_field_required)
            !phoneShape.matches(phone.text.trim()) -> UiText.of(Res.string.android_phone_required)
            else -> null
        }
        return phone.error == null
    }

    fun changed(contact: ReviewContactModel) = contact.copy(
        firstName = firstName.text.trim(),
        lastName = lastName.text.trim(),
        email = email.text.trim(),
        phone = phone.text.trim(),
        demoAccountName = userName.text.trim(),
        demoAccountPassword = password.text,
        isDemoAccountRequired = isSignInRequired,
    )

    companion object {
        const val DESCRIPTION_LIMIT = 4000

        /** Spaces, dots, hyphens and brackets are how people write a number: Apple takes them. */
        private val phoneShape = Regex("\\+[0-9][0-9 ().-]{4,}")
    }
}

@Immutable
data class TestInformationState(
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val appName: String? = null,
    val hasContact: Boolean = true,
    val canEdit: Boolean = false,
    val failure: UiText? = null,
    val isSaved: Boolean = false,
)

/** What Apple needs before people outside the team can test. */
class TestInformationViewModel(
    private val accountId: String,
    private val appId: String,
    private val dependencies: TestFlightDependencies,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.BETA_APP_REVIEW_INFO) {
    private val content = MutableStateFlow(TestInformationState())
    private var contact: ReviewContactModel? = null
    val form = TestInformationForm()

    val state: StateFlow<TestInformationState> = combine(
        content,
        dependencies.access.account(accountId),
        dependencies.access.app(accountId, appId),
    ) { content, account, app ->
        content.copy(appName = app?.name, canEdit = account?.canEdit(AccountRuleResource.TEST_FLIGHT) == true)
    }.stateIn(viewModelScope, whileShown, TestInformationState())

    init {
        load()
    }

    fun load() {
        content.value = TestInformationState()
        viewModelScope.launch {
            val outcome = dependencies.testFlight.refreshInformation(accountId, appId)
            outcome.onSuccess {
                contact = it.contact
                form.load(it)
            }
            content.value = TestInformationState(
                isLoading = false,
                error = outcome.errorOrNull()?.let(AppStoreErrors::text),
                hasContact = contact != null,
            )
        }
    }

    fun save() {
        tap(AnalyticsButton.SAVE)
        val contact = contact
        if (!form.check(contact != null)) return
        content.update { it.copy(failure = null) }
        write(
            AnalyticsAction.UPDATE_BETA_APP_REVIEW_INFO,
            onFailure = { error ->
                val problem = error.toProblem()
                if (problem.asksAdmin) show(problem) else content.update { it.copy(failure = problem.explanation) }
            },
            change = {
                dependencies.access.withAccount(accountId) {
                    dependencies.testFlight.saveInformation(
                        it,
                        appId,
                        contact?.let(form::changed),
                        form.feedbackEmail.text.trim(),
                        form.description.text.trim(),
                    )
                }
            },
        ) { content.update { it.copy(isSaved = true) } }
    }
}
