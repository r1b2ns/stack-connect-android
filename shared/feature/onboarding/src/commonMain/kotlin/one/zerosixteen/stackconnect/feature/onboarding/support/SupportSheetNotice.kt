package one.zerosixteen.stackconnect.feature.onboarding.support

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsEvent
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.AnalyticsValue
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.files.rememberStoreOpener
import one.zerosixteen.stackconnect.core.navigation.LaunchNotice
import one.zerosixteen.stackconnect.core.navigation.LocalNavigator
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.NoticeLevel
import one.zerosixteen.stackconnect.core.navigation.NoticeTrigger
import one.zerosixteen.stackconnect.core.navigation.SupportOffer
import one.zerosixteen.stackconnect.core.navigation.SupportOfferOutcome
import org.koin.compose.viewmodel.koinViewModel

internal class SupportSheetNotice(private val sheets: SupportSheets) : LaunchNotice {
    override val id = "supportSheet"
    override val level = NoticeLevel.SUPPORT
    override val trigger = NoticeTrigger.COLD_START
    override val changes: Flow<Unit> = sheets.changes

    override suspend fun isDue(): Boolean = sheets.next() != null

    @Composable
    override fun Content(navigator: Navigator, onEnd: () -> Unit) {
        val viewModel = koinViewModel<SupportSheetViewModel>()
        val state by viewModel.state.collectAsStateWithLifecycle()
        val end by rememberUpdatedState(onEnd)
        val pages = LocalUriHandler.current
        val openStore = rememberStoreOpener()
        LaunchedEffect(state.isDone) { if (state.isDone) end() }
        val request = state.request ?: return
        SupportSheet(
            request,
            state.prices,
            onContinue = viewModel::onContinue,
            onPrimary = {
                viewModel.onPrimary()
                when (request.kind) {
                    SupportKind.OPEN_SOURCE -> pages.openUri("$PROJECT_URL/blob/master/CONTRIBUTING.md")
                    SupportKind.GITHUB_STAR -> pages.openUri(PROJECT_URL)
                    SupportKind.STORE_RATING -> openStore()
                    SupportKind.PUSH_PLAN, SupportKind.TIP_JAR -> Unit
                }
            },
            onNotNow = viewModel::onNotNow,
        )
        if (state.showsOffer) {
            // The offers open screens of the app, and this is over its navigation.
            CompositionLocalProvider(LocalNavigator provides navigator) { viewModel.offer?.Content(viewModel::onOfferEnd) }
        }
    }
}

/** @param prices of the two or three things on sale, in the order of the tiles */
@Immutable
internal data class SupportSheetUiState(
    val request: SupportRequest? = null,
    val prices: List<String?> = emptyList(),
    val showsOffer: Boolean = false,
    val isDone: Boolean = false,
)

internal class SupportSheetViewModel(
    private val sheets: SupportSheets,
    private val analytics: AnalyticsTracker,
    private val scope: CoroutineScope,
) : ViewModel() {
    private val current = MutableStateFlow(SupportSheetUiState())
    val state: StateFlow<SupportSheetUiState> = current.asStateFlow()

    /** What the second step sells, for the kinds that sell something. */
    val offer: SupportOffer? get() = current.value.request?.let { sheets.offer(it.kind) }

    init {
        viewModelScope.launch {
            val kind = sheets.next()
            if (kind == null) {
                current.value = SupportSheetUiState(isDone = true)
                return@launch
            }
            current.value = SupportSheetUiState(sheets.markShown(kind))
            val prices = sheets.offer(kind)?.prices() ?: return@launch
            current.update { it.copy(prices = prices) }
        }
    }

    fun onContinue() = tap(AnalyticsButton.CONTINUE, step = 1)

    /** Whatever comes after it, the user did it: this kind is never asked again. */
    fun onPrimary() {
        val request = current.value.request?.takeUnless { current.value.showsOffer } ?: return
        tap(AnalyticsButton.SUPPORT_SHEET_PRIMARY, step = 2)
        answer(request, isDone = true)
        if (request.kind.offer != null) current.update { it.copy(showsOffer = true) } else close(request, "link_opened")
    }

    fun onNotNow() {
        val request = current.value.request ?: return
        tap(AnalyticsButton.NOT_NOW, step = 2)
        answer(request, isDone = false)
        close(request, "skipped")
    }

    fun onOfferEnd(outcome: SupportOfferOutcome) {
        current.value.request?.let { close(it, outcome.value) }
    }

    /** Outlives the sheet, which closes at once. */
    private fun answer(request: SupportRequest, isDone: Boolean) {
        scope.launch { sheets.onAnswer(request.kind, isDone) }
    }

    private fun close(request: SupportRequest, outcome: String) {
        val details = request.details() + (AnalyticsParameterKey.OUTCOME to outcome.analytics)
        analytics.track(AnalyticsEvent.action(AnalyticsAction.SUPPORT_SHEET_OUTCOME, null, AnalyticsScreen.SUPPORT_SHEET, details))
        current.value = SupportSheetUiState(isDone = true)
    }

    private fun tap(button: AnalyticsButton, step: Int) {
        val request = current.value.request ?: return
        val details = request.details() + (AnalyticsParameterKey.STEP to step.analytics)
        analytics.track(AnalyticsEvent.buttonTap(button, AnalyticsScreen.SUPPORT_SHEET, details))
    }
}

private fun SupportRequest.details(): Map<String, AnalyticsValue> = buildMap {
    put(AnalyticsParameterKey.KIND, kind.raw.analytics)
    if (isForced) put(AnalyticsParameterKey.FORCED, true.analytics)
}

internal fun SupportRequest.viewDetails(step: Int): Map<String, AnalyticsValue> = details() + buildMap {
    put(AnalyticsParameterKey.STEP, step.analytics)
    if (step == 1) {
        put(AnalyticsParameterKey.TIMES_SHOWN, timesShown.analytics)
        put(AnalyticsParameterKey.SHOWN_COUNT, shownCount.analytics)
        put(AnalyticsParameterKey.LAUNCH_COUNT, launchCount.analytics)
    }
}

/** The public repository of the project. */
private const val PROJECT_URL = "https://github.com/r1b2ns/stack-connect"
