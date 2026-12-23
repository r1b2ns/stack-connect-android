package one.zerosixteen.stackconnect.feature.appstore.info

import androidx.compose.runtime.Immutable
import androidx.compose.ui.semantics.error
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AppInfoLocalizationModel
import one.zerosixteen.stackconnect.core.model.AppInformationModel
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.providers.errors.AppStoreErrors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.age_rating_updated
import one.zerosixteen.stackconnect.core.resources.category_updated
import one.zerosixteen.stackconnect.core.resources.content_rights_updated
import one.zerosixteen.stackconnect.core.sync.data.AppStoreMetadataRepository
import one.zerosixteen.stackconnect.feature.appstore.common.FeatureViewModel
import one.zerosixteen.stackconnect.feature.appstore.common.StoreAccess
import one.zerosixteen.stackconnect.feature.appstore.common.languageName

@Immutable
data class InformationState(
    val isLoading: Boolean = true,
    /** Nothing could be read and nothing is stored. */
    val error: UiText? = null,
    val app: AppModel? = null,
    val information: AppInformationModel? = null,
    val canEdit: Boolean = false,
    val canDelete: Boolean = false,
    val isRefreshing: Boolean = false,
) {
    /** The primary language first, then by name. */
    val localizations: List<AppInfoLocalizationModel>
        get() = information?.localizations.orEmpty().sortedWith(
            compareByDescending<AppInfoLocalizationModel> { it.locale == primaryLocale }.thenBy { languageName(it.locale) },
        )
    val primaryLocale: String get() = information?.primaryLocale ?: "en-US"
}

class InformationDependencies(val access: StoreAccess, val metadata: AppStoreMetadataRepository)

/** What the screens of the app's information share: the stored copy first, then the service, and their changes in both. */
abstract class InformationViewModel(
    protected val accountId: String,
    protected val appId: String,
    protected val dependencies: InformationDependencies,
    tracker: AnalyticsTracker,
    screen: AnalyticsScreen,
) : FeatureViewModel(tracker, screen) {
    private val load = MutableStateFlow(Load())

    val state: StateFlow<InformationState> = combine(
        dependencies.metadata.observeInformation(accountId, appId),
        dependencies.access.account(accountId),
        dependencies.access.app(accountId, appId),
        load,
    ) { information, account, app, load ->
        InformationState(
            isLoading = information == null && !load.hasAnswer,
            error = load.error.takeIf { information == null },
            app = app,
            information = information,
            canEdit = account?.canEdit(AccountRuleResource.APPS) == true,
            canDelete = account?.canDelete(AccountRuleResource.APPS) == true,
            isRefreshing = load.isRunning,
        )
    }.stateIn(viewModelScope, whileShown, InformationState())

    init {
        viewModelScope.launch { load() }
    }

    fun refresh() {
        viewModelScope.launch { load()?.let { track(AnalyticsAction.REFRESH, it) } }
    }

    private suspend fun load(): Outcome<*>? {
        if (load.value.isRunning) return null
        load.update { it.copy(isRunning = true) }
        val outcome = dependencies.metadata.refreshInformation(accountId, appId)
        load.value = Load(hasAnswer = true, error = outcome.errorOrNull()?.let(AppStoreErrors::text))
        outcome.onFailure {
            val isStored = dependencies.metadata.observeInformation(accountId, appId).first() != null
            if (isStored) tellRefreshFailed(it, ::refresh)
        }
        return outcome
    }

    private data class Load(val isRunning: Boolean = false, val hasAnswer: Boolean = false, val error: UiText? = null)
}

class AppInformationViewModel(accountId: String, appId: String, dependencies: InformationDependencies, tracker: AnalyticsTracker) :
    InformationViewModel(accountId, appId, dependencies, tracker, AnalyticsScreen.APP_INFORMATION) {
    fun setContentRights(declaration: String, onDone: () -> Unit) {
        tap(AnalyticsButton.SELECT, AnalyticsScreen.CONTENT_RIGHTS)
        if (declaration == state.value.information?.contentRightsDeclaration) {
            onDone()
            return
        }
        write(
            AnalyticsAction.UPDATE_CONTENT_RIGHTS,
            mapOf(AnalyticsParameterKey.KIND to declaration.lowercase().analytics),
            change = {
                dependencies.access.withAccount(accountId) { dependencies.metadata.updateContentRights(it, appId, declaration) }
            },
        ) {
            onDone()
            tell(Res.string.content_rights_updated)
        }
    }

    fun onCategorySaved() = tell(Res.string.category_updated)

    fun onAgeRatingSaved() {
        tell(Res.string.age_rating_updated)
        // Apple computes the rating.
        refresh()
    }
}
