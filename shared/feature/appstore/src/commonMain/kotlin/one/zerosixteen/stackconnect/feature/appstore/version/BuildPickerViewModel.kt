package one.zerosixteen.stackconnect.feature.appstore.version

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
import one.zerosixteen.stackconnect.core.appstoreui.BuildPickerState
import one.zerosixteen.stackconnect.core.appstoreui.FeatureViewModel
import one.zerosixteen.stackconnect.core.appstoreui.StoreAccess
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.sync.appstore.AppStoreVersionWriter
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreBuildRepository

/** Chooses the build of a version. The list is read every time it opens. */
class BuildPickerViewModel(
    private val accountId: String,
    private val version: AppStoreVersionModel,
    private val access: StoreAccess,
    private val builds: AppStoreBuildRepository,
    private val writer: AppStoreVersionWriter,
    private val apps: AppStoreAppRepository,
    tracker: AnalyticsTracker,
) : FeatureViewModel(tracker, AnalyticsScreen.BUILD_PICKER) {
    private val current = MutableStateFlow(BuildPickerState())

    val state: StateFlow<BuildPickerState> = current.asStateFlow()

    init {
        load()
    }

    fun load() {
        current.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val outcome = builds.newest(accountId, version.appId)
            current.value = BuildPickerState(
                isLoading = false,
                error = outcome.errorOrNull()?.let(AppStoreErrors::text),
                builds = outcome
                    .getOrNull()
                    .orEmpty()
                    .filter { version.platform == null || it.platform == null || AppPlatform.fromRaw(it.platform) == version.platform },
            )
        }
    }

    fun pick(build: BuildModel, from: AnalyticsScreen = screen) {
        if (isWriting.value || current.value.pickedId != null) return
        tap(AnalyticsButton.BUILD, from)
        write(AnalyticsAction.SELECT_BUILD, change = {
            access.withAccount(accountId) { writer.attachBuild(it, version, build) }
        }) {
            // The version shows it at once; its details come with the next refresh.
            val _ = apps.refreshBuild(accountId, version.id)
            current.update { it.copy(pickedId = build.id) }
        }
    }
}
