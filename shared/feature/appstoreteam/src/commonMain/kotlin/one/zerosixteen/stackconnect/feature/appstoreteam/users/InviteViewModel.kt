package one.zerosixteen.stackconnect.feature.appstoreteam.users

import androidx.compose.runtime.Immutable
import androidx.compose.ui.semantics.role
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
import one.zerosixteen.stackconnect.core.providers.appstore.UserInvite
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.select_a_role_before_saving
import one.zerosixteen.stackconnect.feature.appstoreteam.common.checkEmail
import one.zerosixteen.stackconnect.feature.appstoreteam.common.checkFilled
import one.zerosixteen.stackconnect.feature.appstoreteam.common.explanation

@Immutable
data class InviteState(
    val draft: AccessDraft = AccessDraft(role = null),
    val roleError: UiText? = null,
    /** What the service refused: the form stays to correct it. */
    val error: UiText? = null,
    val isDone: Boolean = false,
)

/** Invites somebody to the team. */
class InviteViewModel(private val accountId: String, private val dependencies: UserDependencies, tracker: AnalyticsTracker) :
    FeatureViewModel(tracker, AnalyticsScreen.INVITE_USER) {
    val email = DraftField()
    val firstName = DraftField()
    val lastName = DraftField()
    private val content = MutableStateFlow(InviteState())
    val state: StateFlow<InviteState> = content.asStateFlow()
    override val isFinished: Boolean get() = content.value.isDone

    fun pick(role: String) {
        tap(AnalyticsButton.TOGGLE_ROLE)
        content.update { it.copy(draft = it.draft.pick(role), roleError = null) }
    }

    fun change(change: (AccessDraft) -> AccessDraft) = content.update { it.copy(draft = change(it.draft)) }

    fun send() {
        tap(AnalyticsButton.INVITE)
        val isFilled = listOf(firstName.checkFilled(), lastName.checkFilled(), email.checkEmail(), checkRole()).all { it }
        if (!isFilled) return
        val draft = content.value.draft
        val roles = draft.compose()
        val invite = UserInvite(
            email.text.trim(),
            firstName.text.trim(),
            lastName.text.trim(),
            roles,
            draft.seesAllApps,
            draft.isProvisioningAllowed,
        )
        content.update { it.copy(error = null) }
        write(
            AnalyticsAction.INVITE_USER,
            mapOf(AnalyticsParameterKey.COUNT to roles.size.analytics, AnalyticsParameterKey.SCOPED to (!draft.seesAllApps).analytics),
            onFailure = { error ->
                val problem = error.toUserProblem()
                if (problem.asksAdmin) show(problem) else content.update { it.copy(error = problem.explanation) }
            },
            change = { dependencies.access.withAccount(accountId) { dependencies.users.invite(it, invite) } },
        ) { content.update { it.copy(isDone = true) } }
    }

    private fun checkRole(): Boolean {
        val isPicked = content.value.draft.role != null
        content.update { it.copy(roleError = UiText.of(Res.string.select_a_role_before_saving).takeIf { !isPicked }) }
        return isPicked
    }
}
