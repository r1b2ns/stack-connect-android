package one.zerosixteen.stackconnect.feature.appstoreteam.testflight

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.add
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.DraftField
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.appstoreui.Problem
import one.zerosixteen.stackconnect.core.appstoreui.toProblem
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.model.TeamMemberModel
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_choose_tester
import one.zerosixteen.stackconnect.core.resources.android_file_unreadable
import one.zerosixteen.stackconnect.core.resources.android_invites_failed
import one.zerosixteen.stackconnect.core.resources.import_failed
import one.zerosixteen.stackconnect.core.resources.imported_tester_s
import one.zerosixteen.stackconnect.core.resources.tester_invited
import one.zerosixteen.stackconnect.core.resources.testers_invited
import one.zerosixteen.stackconnect.feature.appstoreteam.common.checkEmail
import one.zerosixteen.stackconnect.feature.appstoreteam.common.explanation
import one.zerosixteen.stackconnect.feature.appstoreteam.common.sortedByName
import kotlin.time.Duration.Companion.seconds

/** People from a file, before and while they are invited. */
@Immutable
data class TesterImport(
    val rows: List<TesterRow>,
    /** The addresses that are in the group already. */
    val known: Set<String>,
    /** How many were tried. `null` before it starts. */
    val done: Int? = null,
    val failed: List<String> = emptyList(),
) {
    val new: List<TesterRow> get() = rows.filter { it.key !in known }
}

@Immutable
data class AddTesterState(
    val error: UiText? = null,
    val import: TesterImport? = null,
    /** Everything was sent: what to tell. */
    val result: UiText? = null,
)

/** Invites somebody by their address, or everybody of a CSV file. */
class AddTesterViewModel(
    private val accountId: String,
    private val groupId: String,
    private val dependencies: TestFlightDependencies,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.ADD_TESTER) {
    val email = DraftField()
    val firstName = DraftField()
    val lastName = DraftField()
    private val current = MutableStateFlow(AddTesterState())
    val state: StateFlow<AddTesterState> = current.asStateFlow()
    private var importing: Job? = null

    fun invite() {
        tap(AnalyticsButton.INVITE)
        if (!email.checkEmail()) return
        current.update { it.copy(error = null) }
        write(
            AnalyticsAction.INVITE_TESTER,
            onFailure = { error -> current.update { it.copy(error = error.toProblem().explanation) } },
            change = { add(email.text.trim(), firstName.text.trim(), lastName.text.trim()) },
        ) { current.update { it.copy(result = UiText.of(Res.string.tester_invited)) } }
    }

    private suspend fun add(email: String, firstName: String, lastName: String): Outcome<Unit> =
        dependencies.access.withAccount(accountId) { dependencies.testFlight.addTester(it, groupId, email, firstName, lastName) }

    /** @param content `null` when the file could not be read. */
    fun open(content: ByteArray?) {
        if (content == null) {
            show(Problem(UiText.of(Res.string.android_file_unreadable), title = UiText.of(Res.string.import_failed)))
            return
        }
        viewModelScope.launch {
            val known = dependencies.testFlight
                .observeTesters(groupId)
                .first()
                .orEmpty()
                .mapNotNull { it.email?.lowercase() }
            val rows = withContext(Dispatchers.Default) { TesterCsv.parse(content) }
            current.update { it.copy(import = TesterImport(rows, known.toSet()), error = null) }
        }
    }

    fun drop(row: TesterRow) {
        tap(AnalyticsButton.REMOVE, AnalyticsScreen.CSV_TESTER_IMPORT)
        current.update { state -> state.copy(import = state.import?.let { it.copy(rows = it.rows - row) }) }
    }

    /** One after the other with a pause: Apple refuses a burst of invitations. */
    fun startImport() {
        tap(AnalyticsButton.CONTINUE, AnalyticsScreen.CSV_TESTER_IMPORT)
        val new = current.value.import
            ?.takeIf { it.done == null }
            ?.new
            ?.ifEmpty { null } ?: return
        current.update { it.copy(import = it.import?.copy(done = 0), error = null) }
        importing = viewModelScope.launch {
            new.forEachIndexed { index, row ->
                if (index > 0) delay(PAUSE)
                // Somebody who is being invited when the user stops is still counted right.
                val outcome = withContext(NonCancellable) { add(row.email, row.firstName, row.lastName) }
                current.update { state -> state.copy(import = state.import?.counting(row, outcome is Outcome.Success)) }
            }
            current.value.import?.let(::finish)
        }
    }

    private fun TesterImport.counting(row: TesterRow, isAdded: Boolean) =
        copy(done = (done ?: 0) + 1, failed = if (isAdded) failed else failed + row.email)

    /** The ones already invited stay in the group. */
    fun stopImport() {
        val running = importing ?: return
        val _ = viewModelScope.launch {
            // Whoever is being invited right now still counts.
            running.cancelAndJoin()
            val import = current.value.import?.takeIf { it.done != null } ?: return@launch
            if (import.done != 0) finish(import) else current.update { it.copy(import = null) }
        }
    }

    fun closeImport() {
        tap(AnalyticsButton.CANCEL, AnalyticsScreen.CSV_TESTER_IMPORT)
        current.update { it.copy(import = null, error = null) }
    }

    private fun finish(import: TesterImport) {
        val failed = import.failed.size
        val added = (import.done ?: 0) - failed
        track(
            AnalyticsAction.IMPORT_TESTERS,
            if (added > 0) Outcome.Success(Unit) else Outcome.Failure(AppError.Network()),
            mapOf(AnalyticsParameterKey.COUNT to added.analytics, AnalyticsParameterKey.FAILED_COUNT to failed.analytics),
        )
        if (failed == 0) {
            current.update { it.copy(result = UiText.of(Res.string.imported_tester_s, added)) }
        } else {
            // The file stays open with the ones that are left, to see who they are and to try again.
            val left = import.rows.filter { it.email in import.failed }
            current.update {
                it.copy(
                    import = TesterImport(left, emptySet()),
                    error = UiText.of(Res.string.android_invites_failed, import.failed.joinToString(", ")),
                )
            }
        }
    }

    private companion object {
        val PAUSE = 1.seconds
    }
}

@Immutable
data class MemberRow(val member: TeamMemberModel, val isInGroup: Boolean)

@Immutable
data class MembersState(
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val members: List<MemberRow> = emptyList(),
    val selected: Set<String> = emptySet(),
    val failure: UiText? = null,
    val result: UiText? = null,
)

/** Adds people of the team to an internal group. */
class MembersViewModel(
    private val accountId: String,
    private val groupId: String,
    private val dependencies: TestFlightDependencies,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.INTERNAL_TESTER_PICKER) {
    private val current = MutableStateFlow(MembersState())
    val state: StateFlow<MembersState> = current.asStateFlow()

    init {
        load()
    }

    fun load() {
        current.value = MembersState()
        viewModelScope.launch {
            val outcome = dependencies.testFlight.teamMembers(accountId)
            val inGroup = dependencies.testFlight
                .observeTesters(groupId)
                .first()
                .orEmpty()
                .mapNotNullTo(mutableSetOf()) { it.email?.lowercase() }
            current.value = MembersState(
                isLoading = false,
                error = outcome.errorOrNull()?.let(AppStoreErrors::text),
                members = outcome
                    .getOrNull()
                    .orEmpty()
                    // Without an address nobody can be invited.
                    .filter { !it.username.isNullOrBlank() }
                    .sortedByName { it.displayName }
                    .map { MemberRow(it, it.username?.lowercase() in inGroup) },
            )
        }
    }

    fun toggle(id: String) {
        tap(AnalyticsButton.SELECT)
        current.update { it.copy(selected = if (id in it.selected) it.selected - id else it.selected + id, failure = null) }
    }

    fun invite() {
        tap(AnalyticsButton.INVITE)
        val chosen = current.value.members
            .map { it.member }
            .filter { it.id in current.value.selected }
        if (chosen.isEmpty()) {
            current.update { it.copy(failure = UiText.of(Res.string.android_choose_tester)) }
            return
        }
        if (isWriting.value) return
        val failed = mutableListOf<TeamMemberModel>()
        var reason: AppError? = null
        write<Unit>(
            AnalyticsAction.INVITE_TESTERS,
            mapOf(AnalyticsParameterKey.COUNT to chosen.size.analytics),
            onFailure = { error ->
                val left = failed.mapTo(mutableSetOf()) { it.id }
                val done = chosen.mapNotNull { member -> member.id.takeIf { it !in left } }
                current.update { state ->
                    state.copy(
                        selected = left,
                        members = state.members.map { if (it.member.id in done) it.copy(isInGroup = true) else it },
                        failure = if (chosen.size == 1) error.toProblem().explanation else failure(failed),
                    )
                }
            },
            change = {
                chosen.forEach { member ->
                    val outcome = dependencies.access.withAccount(accountId) {
                        dependencies.testFlight.addTester(it, groupId, member.username.orEmpty(), member.firstName, member.lastName)
                    }
                    outcome.onFailure {
                        reason = it
                        failed += member
                    }
                }
                reason?.let { Outcome.Failure(it) } ?: Outcome.Success(Unit)
            },
        ) { current.update { it.copy(result = UiText.of(Res.string.testers_invited)) } }
    }

    private fun failure(failed: List<TeamMemberModel>) =
        UiText.of(Res.string.android_invites_failed, failed.joinToString(", ") { it.displayName })
}
