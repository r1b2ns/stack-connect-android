package one.zerosixteen.stackconnect.feature.appstoreteam.testflight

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
import one.zerosixteen.stackconnect.core.appstoreui.toProblem
import one.zerosixteen.stackconnect.core.model.BetaGroupModel
import one.zerosixteen.stackconnect.core.providers.appstore.BetaGroupChange
import one.zerosixteen.stackconnect.core.providers.appstore.NewBetaGroup
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_limit_range
import one.zerosixteen.stackconnect.feature.appstoreteam.common.checkFilled
import one.zerosixteen.stackconnect.feature.appstoreteam.common.explanation

/** The form of a group, to make it or to change it. */
@Immutable
data class GroupFormState(
    val isInternal: Boolean = false,
    val isAutomatic: Boolean = false,
    val isFeedbackEnabled: Boolean = true,
    val isPublicLinkEnabled: Boolean = false,
    val error: UiText? = null,
    val isDone: Boolean = false,
)

class NewGroupViewModel(
    private val accountId: String,
    private val appId: String,
    private val dependencies: TestFlightDependencies,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.CREATE_BETA_GROUP) {
    private val current = MutableStateFlow(GroupFormState())
    val state: StateFlow<GroupFormState> = current.asStateFlow()
    override val isFinished: Boolean get() = current.value.isDone
    val name = DraftField()

    fun change(change: (GroupFormState) -> GroupFormState) = current.update(change)

    fun create() {
        tap(AnalyticsButton.CREATE)
        if (!name.checkFilled()) return
        val form = current.value
        val group = NewBetaGroup(name.text.trim(), form.isInternal, hasAccessToAllBuilds = form.isInternal && form.isAutomatic)
        current.update { it.copy(error = null) }
        write(
            AnalyticsAction.CREATE_BETA_GROUP,
            mapOf(
                AnalyticsParameterKey.KIND to (if (group.isInternal) "internal" else "external").analytics,
                AnalyticsParameterKey.ENABLED to group.hasAccessToAllBuilds.analytics,
            ),
            onFailure = { error -> current.update { it.copy(error = error.toProblem().explanation) } },
            change = { dependencies.access.withAccount(accountId) { dependencies.testFlight.createGroup(it, appId, group) } },
        ) { current.update { it.copy(isDone = true) } }
    }
}

class EditGroupViewModel(
    private val accountId: String,
    private val group: BetaGroupModel,
    private val dependencies: TestFlightDependencies,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.EDIT_BETA_GROUP) {
    private val saved = GroupFormState(
        isInternal = group.isInternalGroup,
        isFeedbackEnabled = group.isFeedbackEnabled,
        isPublicLinkEnabled = group.isPublicLinkEnabled,
    )
    private val current = MutableStateFlow(saved)
    val state: StateFlow<GroupFormState> = current.asStateFlow()
    val name = DraftField(group.name)

    /** Empty when it opens: Apple does not tell the current one. */
    val limit = DraftField()

    fun hasChanges(state: GroupFormState): Boolean = name.isChanged ||
        limit.isChanged ||
        state.isFeedbackEnabled != saved.isFeedbackEnabled ||
        state.isPublicLinkEnabled != saved.isPublicLinkEnabled

    fun change(change: (GroupFormState) -> GroupFormState) = current.update(change)

    fun save() {
        tap(AnalyticsButton.SAVE)
        val form = current.value
        val hasLimit = !group.isInternalGroup && form.isPublicLinkEnabled && limit.text.isNotBlank()
        val number = limit.text.trim().toIntOrNull()
        limit.error = UiText.of(Res.string.android_limit_range).takeIf { hasLimit && (number == null || number !in limits) }
        if (!name.checkFilled() || limit.error != null) return
        val change = BetaGroupChange(
            name.text.trim(),
            form.isPublicLinkEnabled.takeIf { !group.isInternalGroup },
            number.takeIf { hasLimit },
            form.isFeedbackEnabled,
        )
        current.update { it.copy(error = null) }
        write(
            AnalyticsAction.UPDATE_BETA_GROUP,
            onFailure = { error -> current.update { it.copy(error = error.toProblem().explanation) } },
            change = { dependencies.access.withAccount(accountId) { dependencies.testFlight.updateGroup(it, group, change) } },
        ) { current.update { it.copy(isDone = true) } }
    }

    private companion object {
        val limits = 1..10_000
    }
}
