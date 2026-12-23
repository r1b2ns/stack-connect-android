package one.zerosixteen.stackconnect.feature.appstoreteam.feedback

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.appstoreui.ScreenshotThumbnail
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.appstoreui.asTime
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackSearch
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoResults
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearchBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.designsystem.theme.isLargeText
import one.zerosixteen.stackconnect.core.model.BetaFeedbackKind
import one.zerosixteen.stackconnect.core.model.BetaFeedbackModel
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.kind
import one.zerosixteen.stackconnect.core.navigation.FeedbackDetailRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_deleting
import one.zerosixteen.stackconnect.core.resources.android_save_to_device
import one.zerosixteen.stackconnect.core.resources.anonymous_tester
import one.zerosixteen.stackconnect.core.resources.app_store_connect_doesnt_share_tester
import one.zerosixteen.stackconnect.core.resources.build
import one.zerosixteen.stackconnect.core.resources.crash_feedback
import one.zerosixteen.stackconnect.core.resources.crashes_that_testers_choose_to_report
import one.zerosixteen.stackconnect.core.resources.delete
import one.zerosixteen.stackconnect.core.resources.delete_feedback
import one.zerosixteen.stackconnect.core.resources.feedback
import one.zerosixteen.stackconnect.core.resources.feedback_unavailable
import one.zerosixteen.stackconnect.core.resources.no_comment
import one.zerosixteen.stackconnect.core.resources.no_crash_feedback
import one.zerosixteen.stackconnect.core.resources.no_screenshot_feedback
import one.zerosixteen.stackconnect.core.resources.preparing_5d1f
import one.zerosixteen.stackconnect.core.resources.screenshot_feedback
import one.zerosixteen.stackconnect.core.resources.screenshots_that_testers_share_from
import one.zerosixteen.stackconnect.core.resources.search_by_tester_comment_device_or_build
import one.zerosixteen.stackconnect.core.resources.share_all_zip
import one.zerosixteen.stackconnect.core.resources.share_logs_zip
import one.zerosixteen.stackconnect.core.resources.this_feedback_will_be_deleted_from_app
import one.zerosixteen.stackconnect.core.resources.yesterday
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ActionRow
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ExportFiles
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadState
import one.zerosixteen.stackconnect.feature.appstoreteam.common.LoadedList
import one.zerosixteen.stackconnect.feature.appstoreteam.common.Panes
import one.zerosixteen.stackconnect.feature.appstoreteam.common.refreshMenu
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.time.Instant
import kotlin.time.toJavaInstant

@Composable
internal fun FeedbackPanes(source: FeedbackSource, navigator: Navigator) = Panes(
    navigator,
    route = { FeedbackDetailRoute(source.accountId, source.appId, source.kind == BetaFeedbackKind.CRASH, it) },
    list = { selectedId, onOpen -> FeedbackList(source, navigator, onOpen, selectedId) },
    detail = { id, onBack -> FeedbackDetail(source, id, onBack) },
)

@Composable
private fun FeedbackList(source: FeedbackSource, navigator: Navigator, onOpen: (String) -> Unit, selectedId: String? = null) {
    val viewModel = koinViewModel<FeedbackListViewModel> { parametersOf(source) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val work by viewModel.work.collectAsStateWithLifecycle()
    val snackbar = rememberStackSnackbarState()
    ExportFiles(viewModel.exports, viewModel::onSaved)
    FeatureScreen(viewModel, snackbar) {
        FeedbackListScreen(
            source.kind,
            state,
            work,
            FeedbackActions(
                onBack = navigator::back,
                onRefresh = viewModel::refresh,
                onOpen = {
                    viewModel.tap(AnalyticsButton.FEEDBACK_ITEM)
                    onOpen(it.id)
                },
                onShare = viewModel::share,
                onDelete = viewModel::askToDelete,
            ),
            snackbar,
            selectedId = selectedId,
        )
        DeleteFeedbackDialog(work, viewModel::confirmDelete, viewModel::closePrompt)
    }
}

@Composable
internal fun DeleteFeedbackDialog(work: FeedbackWork, onConfirm: () -> Unit, onClose: () -> Unit) {
    if (work.prompt == null) return
    StackConfirmDialog(
        stringResource(Res.string.delete_feedback),
        stringResource(Res.string.this_feedback_will_be_deleted_from_app),
        stringResource(Res.string.delete),
        onConfirm,
        onClose,
        isDestructive = true,
    )
}

internal class FeedbackActions(
    val onBack: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onOpen: (BetaFeedbackModel) -> Unit = {},
    /** The second one keeps the file on the device. */
    val onShare: (BetaFeedbackModel, Boolean) -> Unit = { _, _ -> },
    val onDelete: (BetaFeedbackModel) -> Unit = {},
)

internal val BetaFeedbackKind.title: StringResource
    get() = if (this == BetaFeedbackKind.CRASH) Res.string.crash_feedback else Res.string.screenshot_feedback

@Composable
internal fun FeedbackListScreen(
    kind: BetaFeedbackKind,
    state: FeedbackListState,
    work: FeedbackWork,
    actions: FeedbackActions,
    snackbar: StackSnackbarState,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
) = StackScaffold(
    topBar = {
        StackTopAppBar(
            stringResource(kind.title),
            onBack = actions.onBack,
            menu = refreshMenu(actions.onRefresh),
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
    LoadedList(
        state.load,
        padding,
        actions.onRefresh,
        empty = if (state.items.isEmpty()) ({ NoFeedback(kind, state.isUnavailable, it) }) else null,
    ) {
        item(key = "search") { FeedbackSearch(state.items, actions.onOpen) }
        stackGroup(state.items, key = { it.id }) { feedback, position ->
            FeedbackItem(
                feedback,
                position,
                isBusy = work.deletingId == feedback.id,
                isSelected = selectedId?.let { it == feedback.id },
                canShare = !work.isPreparing,
                canDelete = state.canDelete,
                actions,
            )
        }
        item(key = "count") { StackSectionFooter(stringResource(Res.string.feedback, state.items.size)) }
    }
}

@Composable
private fun NoFeedback(kind: BetaFeedbackKind, isUnavailable: Boolean, modifier: Modifier) {
    val isCrash = kind == BetaFeedbackKind.CRASH
    val (title, message) = when {
        isUnavailable -> Res.string.feedback_unavailable to Res.string.app_store_connect_doesnt_share_tester
        isCrash -> Res.string.no_crash_feedback to Res.string.crashes_that_testers_choose_to_report
        else -> Res.string.no_screenshot_feedback to Res.string.screenshots_that_testers_share_from
    }
    StackEmptyState(stringResource(title), modifier, stringResource(message), if (isUnavailable) StackIcons.ForumFilled else kind.icon)
}

private val BetaFeedbackKind.icon: DrawableResource
    get() = if (this == BetaFeedbackKind.CRASH) StackIcons.BugReportFilled else StackIcons.Image

@Composable
private fun FeedbackItem(
    feedback: BetaFeedbackModel,
    position: RowPosition,
    isBusy: Boolean,
    isSelected: Boolean?,
    canShare: Boolean,
    canDelete: Boolean,
    actions: FeedbackActions,
) {
    val isCrash = feedback.kind == BetaFeedbackKind.CRASH
    val hasFiles = isCrash || feedback.screenshots.isNotEmpty()
    val share = StackAction(
        stringResource(if (isCrash) Res.string.share_logs_zip else Res.string.share_all_zip),
        StackIcons.Share,
        isEnabled = canShare,
    ) { actions.onShare(feedback, false) }
    val save = StackAction(stringResource(Res.string.android_save_to_device), StackIcons.Download, isEnabled = canShare) {
        actions.onShare(feedback, true)
    }
    val delete = StackAction(stringResource(Res.string.delete), StackIcons.Delete, isDestructive = true) { actions.onDelete(feedback) }
    ActionRow(
        actions = listOfNotNull(share.takeIf { hasFiles }, save.takeIf { hasFiles }, delete.takeIf { canDelete })
            .takeIf { !isBusy }
            .orEmpty(),
        swipe = delete,
        startSwipe = share,
        action = RowAction.Click(isSelected) { actions.onOpen(feedback) },
        position = position,
        name = feedback.name(),
        isBusy = isBusy,
        leading = { FeedbackMark(feedback) },
        supporting = { FeedbackSummary(feedback) },
    ) { FeedbackTitle(feedback) }
}

@Composable
private fun FeedbackMark(feedback: BetaFeedbackModel) {
    val shot = feedback.screenshots.firstOrNull()
    if (shot == null) {
        StackIcon(
            feedback.kind.icon,
            contentDescription = null,
            tint = if (feedback.kind == BetaFeedbackKind.CRASH) StatusTone.ERROR.colors.color else MaterialTheme.colorScheme.primary,
        )
    } else {
        ScreenshotThumbnail(
            shot.url,
            contentDescription = null,
            Modifier.size(44.dp, 72.dp).clip(MaterialTheme.shapes.small),
            cacheKey = "${feedback.imageKey(0)}-small",
        )
    }
}

/** The address of an image is signed and changes: this does not. */
internal fun BetaFeedbackModel.imageKey(index: Int): String = "feedback-$id-$index"

@Composable
private fun BetaFeedbackModel.name(): String = testerDisplayName ?: stringResource(Res.string.anonymous_tester)

@Composable
private fun FeedbackTitle(feedback: BetaFeedbackModel) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    Text(
        feedback.name(),
        // With large text the date goes below the name.
        if (isLargeText) Modifier else Modifier.weight(1f),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    feedback.createdDate?.let {
        Text(recentDate(it), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
    }
}

/** The time of today, yesterday, or a date. */
@Composable
private fun recentDate(date: Instant): String {
    val day = date.toJavaInstant().atZone(ZoneId.systemDefault()).toLocalDate()
    return when (ChronoUnit.DAYS.between(day, LocalDate.now())) {
        0L -> date.asTime()
        1L -> stringResource(Res.string.yesterday)
        else -> date.asDate()
    }
}

@Composable
private fun FeedbackSummary(feedback: BetaFeedbackModel) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
    FeedbackComment(feedback, maxLines = 2)
    val facts = listOfNotNull(
        feedback.buildNumber?.let { "${stringResource(Res.string.build)} $it" },
        feedback.deviceModel,
        feedback.system,
    )
    if (facts.isNotEmpty()) Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
}

@Composable
internal fun FeedbackComment(feedback: BetaFeedbackModel, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) {
    val comment = feedback.comment?.trim()?.ifEmpty { null }
    Text(
        comment ?: stringResource(Res.string.no_comment),
        modifier,
        fontStyle = if (comment == null) FontStyle.Italic else null,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun FeedbackSearch(items: List<BetaFeedbackModel>, onOpen: (BetaFeedbackModel) -> Unit) {
    val query = rememberTextFieldState()
    StackSearchBar(
        query,
        stringResource(Res.string.search_by_tester_comment_device_or_build),
        Modifier.padding(bottom = Spacing.s),
    ) { close ->
        val text = query.text.trim().toString()
        val found = StackSearch.filter(items, text) {
            listOf(it.testerDisplayName, it.email, it.comment, it.deviceModel, it.osVersion, it.buildNumber)
        }
        TrackSearch(text, found.size)
        if (found.isEmpty()) {
            StackNoResults(text)
        } else {
            LazyColumn {
                items(found, key = { it.id }) { feedback ->
                    StackRow(
                        action = RowAction.Click {
                            close()
                            onOpen(feedback)
                        },
                        leading = { FeedbackMark(feedback) },
                        supporting = { FeedbackSummary(feedback) },
                    ) { FeedbackTitle(feedback) }
                }
            }
        }
    }
}

// Previews

internal val previewCrash = BetaFeedbackModel(
    "1",
    BetaFeedbackKind.CRASH,
    createdDate = Instant.parse("2026-11-20T10:30:00Z"),
    comment = "It closed as soon as I opened the map offline.",
    email = "mia@northwind.example",
    testerFirstName = "Mia",
    testerLastName = "Chen",
    deviceModel = "iPhone 17 Pro",
    osVersion = "26.1",
    deviceFamily = "IPHONE",
    devicePlatform = "IOS",
    appPlatform = "IOS",
    batteryPercentage = 64,
    connectionType = "WIFI",
    diskBytesAvailable = 48_000_000_000,
    diskBytesTotal = 256_000_000_000,
    buildNumber = "214",
    buildBundleId = "com.northwind.trailhead",
)

@StackScreenPreview
@Composable
private fun FeedbackListPreview() = PreviewTheme {
    FeedbackListScreen(
        BetaFeedbackKind.CRASH,
        FeedbackListState(
            LoadState(hasContent = true),
            listOf(previewCrash, previewCrash.copy(id = "2", comment = null, testerFirstName = null, testerLastName = null, email = null)),
            canDelete = true,
        ),
        FeedbackWork(),
        FeedbackActions(),
        rememberStackSnackbarState(),
    )
}

@StackScreenPreview
@Composable
private fun NoFeedbackPreview() = PreviewTheme {
    FeedbackListScreen(
        BetaFeedbackKind.SCREENSHOT,
        FeedbackListState(LoadState(hasContent = true), isUnavailable = true),
        FeedbackWork(),
        FeedbackActions(),
        rememberStackSnackbarState(),
    )
}
