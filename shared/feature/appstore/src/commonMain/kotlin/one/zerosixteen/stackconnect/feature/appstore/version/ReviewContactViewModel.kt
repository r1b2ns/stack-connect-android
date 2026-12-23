package one.zerosixteen.stackconnect.feature.appstore.version

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.error
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.model.ReviewContactModel
import one.zerosixteen.stackconnect.core.model.matches
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_email_invalid
import one.zerosixteen.stackconnect.core.resources.android_phone_invalid
import one.zerosixteen.stackconnect.core.resources.required
import one.zerosixteen.stackconnect.core.sync.data.AppStoreMetadataRepository
import one.zerosixteen.stackconnect.feature.appstore.common.DraftField
import one.zerosixteen.stackconnect.feature.appstore.common.FeatureViewModel
import one.zerosixteen.stackconnect.feature.appstore.common.StoreAccess

/** The fields of what App Review receives. */
@Stable
class ReviewContactForm {
    var isDemoRequired by mutableStateOf(false)
    private var savedDemoRequired by mutableStateOf(false)
    val demoName = DraftField()
    val demoPassword = DraftField()
    val firstName = DraftField()
    val lastName = DraftField()
    val email = DraftField()
    val phone = DraftField()
    val notes = DraftField()

    private val fields get() = listOf(demoName, demoPassword, firstName, lastName, email, phone, notes)
    val hasChanges: Boolean get() = isDemoRequired != savedDemoRequired || fields.any { it.isChanged }

    fun load(contact: ReviewContactModel) {
        savedDemoRequired = contact.isDemoAccountRequired == true
        isDemoRequired = savedDemoRequired
        demoName.load(contact.demoAccountName)
        demoPassword.load(contact.demoAccountPassword)
        firstName.load(contact.firstName)
        lastName.load(contact.lastName)
        email.load(contact.email)
        phone.load(contact.phone)
        notes.load(contact.notes)
    }

    fun check(): Boolean {
        listOf(demoName, demoPassword).forEach { field ->
            field.error = UiText.of(Res.string.required).takeIf { isDemoRequired && field.text.isBlank() }
        }
        email.error = UiText.of(Res.string.android_email_invalid).takeIf { email.text.isNotBlank() && !mail.matches(email.text.trim()) }
        phone.error = UiText.of(Res.string.android_phone_invalid).takeIf { phone.text.isNotBlank() && !phone.text.trim().startsWith("+") }
        val isRight = fields.all { it.error == null }
        return notes.checkLimit(NOTES_LIMIT) && isRight
    }

    fun toContact(id: String) = ReviewContactModel(
        id,
        firstName = firstName.text.trim(),
        lastName = lastName.text.trim(),
        email = email.text.trim(),
        phone = phone.text.trim(),
        demoAccountName = demoName.text.trim(),
        demoAccountPassword = demoPassword.text,
        isDemoAccountRequired = isDemoRequired,
        notes = notes.text,
    )

    companion object {
        const val NOTES_LIMIT = 4000
        private val mail = Regex("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")
    }
}

@Immutable
data class ReviewContactState(
    val isLoading: Boolean = true,
    val error: UiText? = null,
    /** App Store Connect has no record for the version, and the app cannot create one. */
    val isMissing: Boolean = false,
    val failure: UiText? = null,
    val isSaved: Boolean = false,
)

class ReviewContactViewModel(
    private val accountId: String,
    private val versionId: String,
    private val access: StoreAccess,
    private val metadata: AppStoreMetadataRepository,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.APP_REVIEW_INFO) {
    private val current = MutableStateFlow(ReviewContactState())
    private var id: String? = null

    val state: StateFlow<ReviewContactState> = current.asStateFlow()
    val form = ReviewContactForm()

    init {
        load()
    }

    fun load() {
        current.value = ReviewContactState()
        viewModelScope.launch {
            val outcome = metadata.reviewContact(accountId, versionId)
            val contact = outcome.getOrNull()
            id = contact?.id
            contact?.let(form::load)
            val error = outcome.errorOrNull()?.let(AppStoreErrors::text)
            current.value = ReviewContactState(isLoading = false, error = error, isMissing = error == null && contact == null)
        }
    }

    fun save() {
        val id = id ?: return
        tap(AnalyticsButton.SAVE)
        if (!form.check()) return
        current.update { it.copy(failure = null) }
        write(
            AnalyticsAction.UPDATE_APP_REVIEW_INFO,
            onFailure = { error -> current.update { it.copy(failure = AppStoreErrors.text(error)) } },
            change = { access.withAccount(accountId) { metadata.updateReviewContact(it, form.toContact(id)) } },
        ) { current.update { it.copy(isSaved = true) } }
    }
}
