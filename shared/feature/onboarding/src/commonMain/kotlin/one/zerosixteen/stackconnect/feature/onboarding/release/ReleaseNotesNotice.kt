package one.zerosixteen.stackconnect.feature.onboarding.release

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackedScreen
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeSheet
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepHeader
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.navigation.LaunchNotice
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.NoticeLevel
import one.zerosixteen.stackconnect.core.navigation.NoticeTrigger
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_reveal_with_lock
import one.zerosixteen.stackconnect.core.resources.android_turn_on_app_lock
import one.zerosixteen.stackconnect.core.resources.continue_text
import one.zerosixteen.stackconnect.core.resources.group_everything_by_product
import one.zerosixteen.stackconnect.core.resources.projects_04e2
import one.zerosixteen.stackconnect.core.resources.version_69ea
import one.zerosixteen.stackconnect.core.resources.whats_new
import one.zerosixteen.stackconnect.feature.onboarding.flow.color
import one.zerosixteen.stackconnect.feature.onboarding.flow.title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

internal class ReleaseNotesNotice(private val status: ReleaseNotesStatus) : LaunchNotice {
    override val id = "releaseNotes"
    override val level = NoticeLevel.WHATS_NEW
    override val trigger = NoticeTrigger.ANY_TIME
    override val changes: Flow<Unit> = status.changes

    override suspend fun isDue(): Boolean = status.due() != null

    @Composable
    override fun Content(navigator: Navigator, onEnd: () -> Unit) {
        val viewModel = koinViewModel<ReleaseNotesViewModel>()
        val state by viewModel.state.collectAsStateWithLifecycle()
        val end by rememberUpdatedState(onEnd)
        LaunchedEffect(state.isDone) { if (state.isDone) end() }
        val notes = state.notes ?: return
        TrackedScreen(AnalyticsScreen.RELEASE_NOTES) { ReleaseNotesSheet(notes, viewModel::onContinue) }
    }
}

@Immutable
internal data class ReleaseNotesUiState(val notes: ReleaseNotes? = null, val isDone: Boolean = false)

internal class ReleaseNotesViewModel(private val status: ReleaseNotesStatus, private val analytics: AnalyticsTracker) : ViewModel() {
    private val current = MutableStateFlow(ReleaseNotesUiState())
    val state: StateFlow<ReleaseNotesUiState> = current.asStateFlow()

    init {
        viewModelScope.launch {
            val notes = status.due()
            current.value = ReleaseNotesUiState(notes, isDone = notes == null)
        }
    }

    fun onContinue() {
        if (current.value.notes == null) return
        analytics.track(AnalyticsEvent.buttonTap(AnalyticsButton.CONTINUE, AnalyticsScreen.RELEASE_NOTES))
        viewModelScope.launch {
            status.markSeen()
            current.value = ReleaseNotesUiState(isDone = true)
        }
    }
}

/** Back is the same as "Continue": there is nothing to decide. */
@Composable
internal fun ReleaseNotesSheet(notes: ReleaseNotes, onContinue: () -> Unit) = StackNoticeSheet(
    onBack = onContinue,
    footer = { StackFlowActions(stringResource(Res.string.continue_text), onContinue) },
) {
    Column(
        Modifier.fillMaxWidth().padding(start = Spacing.xl, top = Spacing.xxl, end = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.xl),
    ) {
        StackStepHeader(
            stringResource(Res.string.whats_new),
            eyebrow = stringResource(Res.string.version_69ea, notes.version),
        )
        notes.highlights.forEach { HighlightRow(it) }
    }
}

@Composable
private fun HighlightRow(highlight: Highlight) = Row(
    Modifier.fillMaxWidth().semantics(mergeDescendants = true) { },
    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
) {
    StackIconTile(highlight.icon, highlight.color, size = Sizes.minTarget)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(stringResource(highlight.title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(highlight.text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@StackScreenPreview
@Composable
private fun ReleaseNotesPreview() = PreviewTheme {
    ReleaseNotesSheet(
        ReleaseNotes(
            "1.1.0",
            listOf(
                Highlight(StackIcons.FolderFilled, TileColors.purple, Res.string.projects_04e2, Res.string.group_everything_by_product),
                Highlight(
                    StackIcons.ShieldFilled,
                    TileColors.green,
                    Res.string.android_turn_on_app_lock,
                    Res.string.android_reveal_with_lock,
                ),
            ),
        ),
        onContinue = {},
    )
}
