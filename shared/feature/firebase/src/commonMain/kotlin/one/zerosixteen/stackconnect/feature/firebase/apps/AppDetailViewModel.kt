package one.zerosixteen.stackconnect.feature.firebase.apps

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import io.github.r1b2ns.stackcore.FirebaseAppConfigFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.model.FirebaseAppModel
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_file_saved
import one.zerosixteen.stackconnect.core.resources.android_save_failed
import one.zerosixteen.stackconnect.core.resources.app_removed
import one.zerosixteen.stackconnect.core.resources.failed_to_remove_app
import one.zerosixteen.stackconnect.core.resources.failed_to_update_nickname
import one.zerosixteen.stackconnect.core.resources.nickname_updated
import one.zerosixteen.stackconnect.core.sync.data.FirebaseProjectRepository
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseAccess
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseArea
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseFailure
import one.zerosixteen.stackconnect.feature.firebase.common.FirebaseViewModel
import one.zerosixteen.stackconnect.feature.firebase.common.LoadState
import java.io.File

@Immutable
sealed interface ConfigFile {
    data object Loading : ConfigFile

    data object Failed : ConfigFile

    data class Ready(val name: String) : ConfigFile
}

@Immutable
data class AppDetailState(
    val load: LoadState = LoadState(),
    val app: FirebaseAppModel? = null,
    val config: ConfigFile = ConfigFile.Loading,
    val isRenaming: Boolean = false,
    val isDeleted: Boolean = false,
) {
    val isGone: Boolean get() = app == null && !load.isSyncing && load.failure == null
}

class AppDetailViewModel(
    accountId: String,
    override val projectId: String,
    private val appId: String,
    private val repository: FirebaseProjectRepository,
    private val events: AppEvents,
    access: FirebaseAccess,
    tracker: AnalyticsTracker,
) : FirebaseViewModel(accountId, access, FirebaseArea.PROJECTS, tracker, AnalyticsScreen.FIREBASE_APP_DETAIL) {
    private data class Local(
        val config: ConfigFile = ConfigFile.Loading,
        val isRenaming: Boolean = false,
        val isDeleted: Boolean = false,
    )

    private val local = MutableStateFlow(Local())

    /** It holds the keys of the app: only its name goes to the state. */
    private var file: FirebaseAppConfigFile? = null

    val state: StateFlow<AppDetailState> = combine(repository.observeApp(accountId, projectId, appId), local, loads) { app, local, load ->
        AppDetailState(load, app, local.config, local.isRenaming, local.isDeleted)
    }.stateIn(viewModelScope, whileShown, AppDetailState())

    init {
        viewModelScope.launch {
            if (repository.observeApp(accountId, projectId, appId).first() == null) sync() else loads.value = LoadState(isSyncing = false)
            // Whether it was there or comes with the list.
            loadConfig(repository.observeApp(accountId, projectId, appId).filterNotNull().first())
        }
    }

    fun retry() = sync(isManual = true)

    override fun onAccessGranted() = sync()

    private fun sync(isManual: Boolean = false) = load(
        isManual,
        hasContent = { repository.observeApp(accountId, projectId, appId).first() != null },
        retry = ::retry,
    ) { repository.refreshApps(accountId, projectId) }

    fun retryConfig() {
        tap(AnalyticsButton.TRY_AGAIN)
        state.value.app?.let { app -> viewModelScope.launch { loadConfig(app) } }
    }

    private suspend fun loadConfig(app: FirebaseAppModel) {
        local.update { it.copy(config = ConfigFile.Loading) }
        file = repository.configFile(accountId, projectId, app).getOrNull()
        val name = file?.let { File(it.filename).name }
        local.update { it.copy(config = if (name == null) ConfigFile.Failed else ConfigFile.Ready(name)) }
    }

    /** A copy other apps may read, with the name the tools of Google expect. `null` when it could not be written. */
    suspend fun exportConfig(folder: File): File? {
        val config = file ?: return null
        val exported = withContext(Dispatchers.IO) {
            outcomeOf {
                folder.mkdirs()
                File(folder, File(config.filename).name).also { it.writeText(config.contents) }
            }
        }.getOrNull()
        if (exported == null) tell(Res.string.android_save_failed)
        return exported
    }

    fun tellSaved(isSaved: Boolean) = tell(if (isSaved) Res.string.android_file_saved else Res.string.android_save_failed)

    fun startRenaming() {
        tap(AnalyticsButton.EDIT_NAME)
        local.update { it.copy(isRenaming = true) }
    }

    fun stopRenaming() = local.update { it.copy(isRenaming = false) }

    /** The dialog stays open with what was typed until Google took the name. */
    fun rename(name: String) {
        val app = state.value.app ?: return
        tap(AnalyticsButton.SAVE)
        if (name == app.displayName) return stopRenaming()
        write(
            AnalyticsAction.UPDATE_NICKNAME,
            app.platform.asDetail,
            onFailure = { showFailure(it, UiText.of(Res.string.failed_to_update_nickname)) },
            change = { repository.renameApp(accountId, projectId, app, name) },
        ) {
            stopRenaming()
            tell(Res.string.nickname_updated)
        }
    }

    fun delete() {
        val app = state.value.app ?: return
        tap(AnalyticsButton.CONFIRM_DELETE)
        write(
            AnalyticsAction.DELETE_FIREBASE_APP,
            app.platform.asDetail,
            onFailure = { showFailure(it, UiText.of(Res.string.failed_to_remove_app)) },
            change = { repository.removeApp(accountId, projectId, app) },
        ) {
            local.update { it.copy(isDeleted = true) }
            events.send(AppEvents.Event(projectId, UiText.of(Res.string.app_removed)))
        }
    }

    override fun onSignInNeeded(failure: FirebaseFailure.SignIn) {
        stopRenaming()
        super.onSignInNeeded(failure)
    }
}
