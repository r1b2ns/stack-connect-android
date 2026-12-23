package one.zerosixteen.stackconnect.feature.appstoreteam.feedback

import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.ImagePager
import one.zerosixteen.stackconnect.core.appstoreui.PagerImage
import one.zerosixteen.stackconnect.core.appstoreui.ScreenshotImage
import one.zerosixteen.stackconnect.core.appstoreui.asDateTime
import one.zerosixteen.stackconnect.core.appstoreui.rememberTextSharer
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCover
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoData
import one.zerosixteen.stackconnect.core.designsystem.component.StackNothingSelected
import one.zerosixteen.stackconnect.core.designsystem.component.StackPageDots
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.files.rememberTextCopier
import one.zerosixteen.stackconnect.core.model.BetaFeedbackKind
import one.zerosixteen.stackconnect.core.model.BetaFeedbackModel
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.kind
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_deleting
import one.zerosixteen.stackconnect.core.resources.android_save_logs
import one.zerosixteen.stackconnect.core.resources.android_save_screenshots
import one.zerosixteen.stackconnect.core.resources.android_screenshot_position
import one.zerosixteen.stackconnect.core.resources.anonymous_tester
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.build
import one.zerosixteen.stackconnect.core.resources.copy
import one.zerosixteen.stackconnect.core.resources.copy_log
import one.zerosixteen.stackconnect.core.resources.crash_log
import one.zerosixteen.stackconnect.core.resources.delete_feedback
import one.zerosixteen.stackconnect.core.resources.device
import one.zerosixteen.stackconnect.core.resources.load_crash_log
import one.zerosixteen.stackconnect.core.resources.loading_crash_log
import one.zerosixteen.stackconnect.core.resources.no_screenshots
import one.zerosixteen.stackconnect.core.resources.open_ed07
import one.zerosixteen.stackconnect.core.resources.preparing_5d1f
import one.zerosixteen.stackconnect.core.resources.screenshots_0673
import one.zerosixteen.stackconnect.core.resources.share_all_zip
import one.zerosixteen.stackconnect.core.resources.share_logs_zip
import one.zerosixteen.stackconnect.core.resources.share_screenshot
import one.zerosixteen.stackconnect.core.resources.share_text
import one.zerosixteen.stackconnect.core.resources.this_feedback_has_no_crash_log
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ExportFiles
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadedList
import one.zerosixteen.stackconnect.feature.appstoreteam.common.refreshMenu
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.section
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** @param onBack `null` when the feedback is beside the list. */
@Composable
internal fun FeedbackDetail(source: FeedbackSource, feedbackId: String, onBack: (() -> Unit)?) {
    val viewModel = koinViewModel<FeedbackDetailViewModel> { parametersOf(source, feedbackId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val work by viewModel.work.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    val copy = rememberTextCopier()
    val shareText = rememberTextSharer()
    val pager = rememberPagerState { state.feedback?.screenshots?.size ?: 0 }
    var isViewerOpen by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val subject = stringResource(Res.string.crash_log)

    LaunchedEffect(state.isDeleted) { if (state.isDeleted) onBack?.invoke() }
    ExportFiles(viewModel.exports, viewModel::onSaved)
    FeatureScreen(viewModel, snackbar) {
        if (state.isDeleted) {
            StackNothingSelected()
            return@FeatureScreen
        }
        val actions = FeedbackDetailActions(
            onRefresh = viewModel::refresh,
            onShare = { saves -> state.feedback?.let { viewModel.share(it, saves) } },
            onShareScreenshot = { index -> state.feedback?.let { viewModel.shareScreenshot(it, index) } },
            onOpenScreenshot = {
                viewModel.tap(AnalyticsButton.SCREENSHOT)
                isViewerOpen = true
            },
            onDelete = { state.feedback?.let(viewModel::askToDelete) },
            onLoadLog = viewModel::loadLog,
            onCopyLog = { viewModel.copyLog(copy) },
            onShareText = { viewModel.shareText { shareText(it, subject) } },
        )
        FeedbackDetailScreen(source.kind, state, work, actions, snackbar, onBack, pager = pager)
        val shown = state.feedback
        if (isViewerOpen && shown != null) {
            ScreenshotViewer(shown, pager.currentPage, work.isPreparing, actions.onShareScreenshot) { last ->
                isViewerOpen = false
                val _ = scope.launch { pager.scrollToPage(last) }
            }
        }
        DeleteFeedbackDialog(work, viewModel::confirmDelete, viewModel::closePrompt)
    }
}

/** @param onClose gets the page that was on screen. */
@Composable
private fun ScreenshotViewer(
    feedback: BetaFeedbackModel,
    firstPage: Int,
    isPreparing: Boolean,
    onShare: (Int) -> Unit,
    onClose: (Int) -> Unit,
) {
    val pager = rememberPagerState(firstPage) { feedback.screenshots.size }
    StackCover({ onClose(pager.currentPage) }) {
        ImagePager(
            feedback.screenshots.mapIndexed { index, shot ->
                PagerImage(shot.url, shot.url, screenshotLabel(index, feedback.screenshots.size), feedback.imageKey(index))
            },
            rememberStackSnackbarState(),
            onBack = { onClose(pager.currentPage) },
            pager = pager,
            actions = listOf(
                StackAction(stringResource(Res.string.share_screenshot), StackIcons.Share, isEnabled = !isPreparing) {
                    onShare(pager.currentPage)
                },
            ),
            syncLabel = stringResource(Res.string.preparing_5d1f).takeIf { isPreparing },
        )
    }
}

@Composable
private fun screenshotLabel(index: Int, count: Int) = stringResource(Res.string.android_screenshot_position, index + 1, count)

internal class FeedbackDetailActions(
    val onRefresh: () -> Unit = {},
    /** `true` keeps the file on the device. */
    val onShare: (Boolean) -> Unit = {},
    val onShareScreenshot: (Int) -> Unit = {},
    val onOpenScreenshot: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onLoadLog: () -> Unit = {},
    val onCopyLog: () -> Unit = {},
    val onShareText: () -> Unit = {},
)

@Composable
internal fun FeedbackDetailScreen(
    kind: BetaFeedbackKind,
    state: FeedbackDetailState,
    work: FeedbackWork,
    actions: FeedbackDetailActions,
    snackbar: StackSnackbarState,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    pager: PagerState = rememberPagerState { state.feedback?.screenshots?.size ?: 0 },
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(kind.title),
            onBack = onBack,
            menu = detailMenu(kind, state, isBusy = work.isPreparing || work.deletingId != null, pager, actions),
            scrollBehavior = it,
        )
    },
    modifier = modifier,
    snackbar = snackbar,
    syncLabel = when {
        work.isPreparing -> stringResource(Res.string.preparing_5d1f)
        work.deletingId != null -> stringResource(Res.string.android_deleting)
        else -> null
    },
) { padding ->
    val logScroll = rememberScrollState()
    val lines = (state.log as? CrashLogState.Loaded)?.lines
    val logWidth = logWidth(lines)
    LoadedList(state.load, padding, actions.onRefresh) {
        val feedback = state.feedback ?: return@LoadedList
        item(key = "header") { FeedbackHeader(feedback) }
        if (kind == BetaFeedbackKind.SCREENSHOT) {
            item(key = "screenshots") { Gallery(feedback, pager, work.isPreparing, actions) }
        }
        section(Res.string.build, buildFacts(feedback))
        section(Res.string.device, deviceFacts(feedback))
        if (kind == BetaFeedbackKind.CRASH) {
            item(key = "log") { CrashLog(state.log, actions) }
            if (lines != null) {
                itemsIndexed(lines, key = { index, _ -> "line-$index" }) { _, line -> LogLine(line, logWidth, logScroll) }
            }
        }
    }
}

@Composable
private fun detailMenu(
    kind: BetaFeedbackKind,
    state: FeedbackDetailState,
    isBusy: Boolean,
    pager: PagerState,
    actions: FeedbackDetailActions,
): List<List<StackAction>> {
    val feedback = state.feedback ?: return refreshMenu(actions.onRefresh)
    val isCrash = kind == BetaFeedbackKind.CRASH
    val hasShots = feedback.screenshots.isNotEmpty()

    @Composable
    fun action(text: StringResource, icon: DrawableResource, onClick: () -> Unit) =
        StackAction(stringResource(text), icon, isEnabled = !isBusy, onClick = onClick)
    val files = if (isCrash) {
        listOf(
            action(Res.string.share_logs_zip, StackIcons.Share) { actions.onShare(false) },
            action(Res.string.android_save_logs, StackIcons.Download) { actions.onShare(true) },
            action(Res.string.copy_log, StackIcons.ContentCopy, actions.onCopyLog),
        )
    } else if (hasShots) {
        listOf(
            action(Res.string.share_all_zip, StackIcons.Share) { actions.onShare(false) },
            action(Res.string.android_save_screenshots, StackIcons.Download) { actions.onShare(true) },
            action(Res.string.share_screenshot, StackIcons.Image) { actions.onShareScreenshot(pager.currentPage) },
        )
    } else {
        emptyList()
    }
    val delete = StackAction(
        stringResource(Res.string.delete_feedback),
        StackIcons.Delete,
        isEnabled = !isBusy,
        isDestructive = true,
        onClick = actions.onDelete,
    )
    return listOf(files, listOf(delete).takeIf { state.canDelete }.orEmpty()).filter { it.isNotEmpty() }
}

@Composable
private fun FeedbackHeader(feedback: BetaFeedbackModel) = SelectionContainer {
    Column(
        Modifier.padding(horizontal = screenMargin(), vertical = Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        val name = feedback.testerDisplayName ?: stringResource(Res.string.anonymous_tester)
        Text(name, style = MaterialTheme.typography.titleLarge)
        val details = listOfNotNull(feedback.email?.takeIf { it != name }, feedback.createdDate?.asDateTime())
        details.forEach {
            Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        FeedbackComment(feedback, Modifier.padding(top = Spacing.s))
    }
}

@Composable
private fun Gallery(feedback: BetaFeedbackModel, pager: PagerState, isPreparing: Boolean, actions: FeedbackDetailActions) = Column {
    val shots = feedback.screenshots
    StackSectionHeader(stringResource(Res.string.screenshots_0673)) {
        if (shots.isNotEmpty()) {
            StackIconButton(
                StackIcons.Share,
                stringResource(Res.string.share_screenshot),
                { actions.onShareScreenshot(pager.currentPage) },
                enabled = !isPreparing,
            )
        }
    }
    if (shots.isEmpty()) {
        StackNoData(Modifier.padding(horizontal = screenMargin()), stringResource(Res.string.no_screenshots))
        return@Column
    }
    HorizontalPager(pager, Modifier.fillMaxWidth().height(GalleryHeight), key = { it }) { page ->
        shots.getOrNull(page)?.let { shot ->
            ScreenshotImage(
                shot.url,
                screenshotLabel(page, shots.size),
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = screenMargin())
                    .clip(MaterialTheme.shapes.large)
                    .clickable(onClickLabel = stringResource(Res.string.open_ed07), onClick = actions.onOpenScreenshot),
                cacheKey = feedback.imageKey(page),
            )
        }
    }
    if (shots.size > 1) {
        StackPageDots(pager.currentPage, shots.size, Modifier.align(Alignment.CenterHorizontally).padding(top = Spacing.m))
    }
}

@Composable
private fun CrashLog(log: CrashLogState, actions: FeedbackDetailActions) = Column {
    StackSectionHeader(stringResource(Res.string.crash_log))
    val inset = Modifier.padding(horizontal = screenMargin())
    when (log) {
        CrashLogState.NotLoaded, CrashLogState.Loading -> StackButton(
            stringResource(if (log == CrashLogState.Loading) Res.string.loading_crash_log else Res.string.load_crash_log),
            actions.onLoadLog,
            inset,
            emphasis = ButtonEmphasis.TONAL,
            icon = StackIcons.Description,
            isBusy = log == CrashLogState.Loading,
        )

        CrashLogState.Missing -> StackNoData(inset, stringResource(Res.string.this_feedback_has_no_crash_log))

        is CrashLogState.Failed -> StackInlineError(log.text.asString(), inset, actions.onLoadLog)

        is CrashLogState.Loaded -> FlowRow(inset.padding(bottom = Spacing.s), Arrangement.spacedBy(Spacing.s)) {
            StackButton(
                stringResource(Res.string.copy),
                actions.onCopyLog,
                emphasis = ButtonEmphasis.TONAL,
                icon = StackIcons.ContentCopy,
            )
            StackButton(
                stringResource(Res.string.share_text),
                actions.onShareText,
                emphasis = ButtonEmphasis.TONAL,
                icon = StackIcons.Share,
            )
        }
    }
}

/** The width of the longest line. All lines have it, so that they scroll as one. */
@Composable
private fun logWidth(lines: List<String>?): Dp {
    val measurer = rememberTextMeasurer()
    val style = logStyle()
    val density = LocalDensity.current
    return remember(lines, style, density) {
        val longest = lines?.maxByOrNull { it.length }.orEmpty()
        // One pixel more: a rounded width would break the line.
        with(density) { (measurer.measure(longest, style, softWrap = false).size.width + 1).toDp() }
    }
}

@Composable
private fun logStyle() = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)

/** Never wrapped: the columns of a log mean something. A log can have thousands of lines, so each is an item of the list. */
@Composable
private fun LogLine(line: String, width: Dp, scroll: ScrollState) = SelectionContainer(
    Modifier.padding(horizontal = screenMargin()).fillMaxWidth().horizontalScroll(scroll),
) { Text(line, Modifier.width(width), style = logStyle(), softWrap = false, maxLines = 1) }

private val GalleryHeight = 460.dp

@StackScreenPreview
@Composable
private fun CrashDetailPreview() = PreviewTheme {
    FeedbackDetailScreen(
        BetaFeedbackKind.CRASH,
        FeedbackDetailState(
            LoadState(hasContent = true),
            previewCrash,
            CrashLogState.Loaded("Incident Identifier: 1\nException Type:  EXC_BREAKPOINT (SIGTRAP)\nThread 0 Crashed:"),
            canDelete = true,
        ),
        FeedbackWork(),
        FeedbackDetailActions(),
        rememberStackSnackbarState(),
        {},
    )
}
