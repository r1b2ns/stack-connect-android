package one.zerosixteen.stackconnect.feature.appstore.screenshot

import androidx.compose.runtime.Immutable
import androidx.compose.ui.semantics.error
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.catalog.ScreenshotDisplays
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.ScreenshotSetModel
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_save_failed
import one.zerosixteen.stackconnect.core.resources.android_screenshots_deleted
import one.zerosixteen.stackconnect.core.resources.android_screenshots_saved
import one.zerosixteen.stackconnect.core.resources.delete_failed
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreMetadataRepository
import one.zerosixteen.stackconnect.feature.appstore.ScreenshotsRoute
import one.zerosixteen.stackconnect.feature.appstore.common.FeatureViewModel
import one.zerosixteen.stackconnect.feature.appstore.common.RemoteFiles
import one.zerosixteen.stackconnect.feature.appstore.common.StoreAccess
import one.zerosixteen.stackconnect.feature.appstore.common.inches
import one.zerosixteen.stackconnect.feature.appstore.common.toProblem
import java.io.File

@Immutable
sealed interface DownloadState {
    data object None : DownloadState

    data class Running(val done: Int, val total: Int) : DownloadState

    data class Ready(val file: File) : DownloadState

    data class Failed(val text: UiText) : DownloadState
}

@Immutable
data class ScreenshotsState(
    val isLoading: Boolean = true,
    val error: UiText? = null,
    val devices: List<DeviceScreenshots> = emptyList(),
    /** Only of a version that was not sent yet, and only with the right to change it. */
    val canDelete: Boolean = false,
    val download: DownloadState = DownloadState.None,
    val isRefreshing: Boolean = false,
) {
    val count: Int get() = devices.sumOf { it.count }

    fun set(id: String): ScreenshotSetModel? = devices.firstNotNullOfOrNull { device -> device.sets.firstOrNull { it.id == id } }
}

/** The screenshots of a version in one language, for the four screens that show them: what one deletes leaves all. */
internal class ScreenshotsViewModel(
    private val route: ScreenshotsRoute,
    private val access: StoreAccess,
    apps: AppStoreAppRepository,
    private val metadata: AppStoreMetadataRepository,
    private val files: RemoteFiles,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.SCREENSHOT_PREVIEW) {
    private val content = MutableStateFlow(Content())
    private var download: Job? = null

    private val version = apps.observeVersions(route.accountId, route.appId).map { all -> all.firstOrNull { it.id == route.versionId } }

    val state: StateFlow<ScreenshotsState> = combine(content, version, access.account(route.accountId)) { content, version, account ->
        ScreenshotsState(
            isLoading = content.sets == null && content.error == null,
            error = content.error,
            devices = content.sets?.let { devices(version?.platform, it) }.orEmpty(),
            canDelete = version?.appStoreState == AppStoreState.PREPARE_FOR_SUBMISSION &&
                account?.canEdit(AccountRuleResource.VERSION) == true,
            download = content.download,
            isRefreshing = content.isRefreshing,
        )
    }.stateIn(viewModelScope, whileShown, ScreenshotsState())

    init {
        load()
    }

    fun load() {
        if (content.value.isRefreshing) return
        content.update { it.copy(error = null, isRefreshing = true) }
        viewModelScope.launch {
            val outcome = metadata.screenshotSets(route.accountId, route.localizationId)
            val hadContent = content.value.sets != null
            content.update {
                it.copy(
                    sets = outcome.getOrNull() ?: it.sets,
                    error = outcome.errorOrNull()?.takeIf { !hadContent }?.let(AppStoreErrors::text),
                    isRefreshing = false,
                )
            }
            outcome.onFailure { if (hadContent) tellRefreshFailed(it, ::load) }
        }
    }

    fun download() {
        if (download?.isActive == true) return
        tap(AnalyticsButton.DOWNLOAD_ALL)
        val sets = state.value.devices.flatMap { it.sets }
        download = viewModelScope.launch {
            val names = sets.map { it.displayType }.distinct().associateWith { ScreenshotDisplays.name(it, ::inches).resolve() }
            val items = zipItems(sets) { names[it].orEmpty() }
            content.update { it.copy(download = DownloadState.Running(0, items.size)) }
            val outcome = ScreenshotZip(files).create("Screenshots-${route.versionId}", items) { done ->
                content.update { it.copy(download = DownloadState.Running(done, items.size)) }
            }
            track(AnalyticsAction.DOWNLOAD_SCREENSHOTS, outcome, mapOf(AnalyticsParameterKey.COUNT to items.size.analytics))
            content.update { old ->
                old.copy(
                    download = when (outcome) {
                        is Outcome.Success -> DownloadState.Ready(outcome.value)
                        is Outcome.Failure -> DownloadState.Failed(AppStoreErrors.text(outcome.error))
                    },
                )
            }
        }
    }

    fun onSaved(isSaved: Boolean) = tell(if (isSaved) Res.string.android_screenshots_saved else Res.string.android_save_failed)

    /** Every size of this language. */
    fun deleteAll() {
        val sets = content.value.sets.orEmpty()
        delete(screen, sets.size) { account ->
            sets.forEach { set ->
                metadata.deleteScreenshotSet(account, set.id).getOrThrow()
                change { all -> all.filter { it.id != set.id } }
            }
        }
    }

    /** One by one: the first that fails stops, and those already deleted stay away. */
    fun delete(ids: Collection<String>, from: AnalyticsScreen) = delete(from, ids.size) { account ->
        ids.forEach { id ->
            metadata.deleteScreenshot(account, id).getOrThrow()
            change { all -> all.map { set -> set.copy(screenshots = set.screenshots.filter { it.id != id }) } }
        }
    }

    private fun delete(from: AnalyticsScreen, count: Int, block: suspend (AccountModel) -> Unit) {
        tap(AnalyticsButton.CONFIRM_DELETE, from)
        if (count == 0) return
        write(
            AnalyticsAction.DELETE_SCREENSHOTS,
            mapOf(AnalyticsParameterKey.COUNT to count.analytics),
            onFailure = { show(it.toProblem().copy(title = UiText.of(Res.string.delete_failed))) },
            change = { access.withAccount(route.accountId) { account -> outcomeOf { block(account) } } },
        ) { tell(Res.string.android_screenshots_deleted) }
    }

    private fun change(change: (List<ScreenshotSetModel>) -> List<ScreenshotSetModel>) = content.update {
        // The zip had what is gone now.
        it.copy(sets = it.sets?.let(change), download = DownloadState.None)
    }

    private data class Content(
        val sets: List<ScreenshotSetModel>? = null,
        val error: UiText? = null,
        val download: DownloadState = DownloadState.None,
        val isRefreshing: Boolean = false,
    )
}
