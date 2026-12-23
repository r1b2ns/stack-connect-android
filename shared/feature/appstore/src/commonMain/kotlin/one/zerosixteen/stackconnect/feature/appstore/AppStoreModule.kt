package one.zerosixteen.stackconnect.feature.appstore

import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.ReviewRoute
import one.zerosixteen.stackconnect.core.network.HttpClientFactory
import one.zerosixteen.stackconnect.feature.appstore.app.AppDetailViewModel
import one.zerosixteen.stackconnect.feature.appstore.app.NewVersionViewModel
import one.zerosixteen.stackconnect.feature.appstore.common.AccountHealth
import one.zerosixteen.stackconnect.feature.appstore.common.HttpRemoteFiles
import one.zerosixteen.stackconnect.feature.appstore.common.RemoteFiles
import one.zerosixteen.stackconnect.feature.appstore.common.StoreAccess
import one.zerosixteen.stackconnect.feature.appstore.history.AppHistoryViewModel
import one.zerosixteen.stackconnect.feature.appstore.info.AccessibilityViewModel
import one.zerosixteen.stackconnect.feature.appstore.info.AgeRatingViewModel
import one.zerosixteen.stackconnect.feature.appstore.info.AppInformationViewModel
import one.zerosixteen.stackconnect.feature.appstore.info.AppPrivacyViewModel
import one.zerosixteen.stackconnect.feature.appstore.info.CategoryViewModel
import one.zerosixteen.stackconnect.feature.appstore.info.InformationDependencies
import one.zerosixteen.stackconnect.feature.appstore.info.LocalizationsViewModel
import one.zerosixteen.stackconnect.feature.appstore.list.AppListDependencies
import one.zerosixteen.stackconnect.feature.appstore.list.AppListViewModel
import one.zerosixteen.stackconnect.feature.appstore.list.HiddenAppsViewModel
import one.zerosixteen.stackconnect.feature.appstore.reviews.AllReviewsViewModel
import one.zerosixteen.stackconnect.feature.appstore.reviews.AppReviewsViewModel
import one.zerosixteen.stackconnect.feature.appstore.reviews.ReviewApps
import one.zerosixteen.stackconnect.feature.appstore.reviews.ReviewDependencies
import one.zerosixteen.stackconnect.feature.appstore.reviews.ReviewDetailViewModel
import one.zerosixteen.stackconnect.feature.appstore.screenshot.ScreenshotsViewModel
import one.zerosixteen.stackconnect.feature.appstore.submissions.SubmissionDependencies
import one.zerosixteen.stackconnect.feature.appstore.submissions.SubmissionDetailViewModel
import one.zerosixteen.stackconnect.feature.appstore.submissions.SubmissionResults
import one.zerosixteen.stackconnect.feature.appstore.submissions.SubmissionsViewModel
import one.zerosixteen.stackconnect.feature.appstore.submit.ReviewChecklistLoader
import one.zerosixteen.stackconnect.feature.appstore.submit.VersionActionDependencies
import one.zerosixteen.stackconnect.feature.appstore.templates.ReplyTemplatesViewModel
import one.zerosixteen.stackconnect.feature.appstore.version.AvailableBuildsViewModel
import one.zerosixteen.stackconnect.feature.appstore.version.BuildPickerViewModel
import one.zerosixteen.stackconnect.feature.appstore.version.ReviewContactViewModel
import one.zerosixteen.stackconnect.feature.appstore.version.VersionDetailViewModel
import one.zerosixteen.stackconnect.feature.appstore.version.VersionListViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

/** The apps of App Store Connect: their versions, their review, their store page and the reviews of both stores. */
val appStoreModule: Module = module {
    single { AppStoreEntry() } bind FeatureEntry::class
    single { AccountHealth(get(), get(), get()) }
    single { StoreAccess(get(), get()) }
    single { ReviewChecklistLoader(get(), get()) }
    single<RemoteFiles> { HttpRemoteFiles(get<HttpClientFactory>().create()) }
    single { InformationDependencies(get(), get()) }
    single { SubmissionResults() }
    single { ReviewApps(get(), get()) }
    single { ReviewDependencies(get(), get(), get(), get()) }
    single { VersionActionDependencies(get(), get(), get(), get(), get()) }
    viewModel { (accountId: String) ->
        AppListViewModel(accountId, AppListDependencies(get(), get(), get(), get(), get(), get()), get())
    }
    viewModel { (accountId: String, provider: ProviderType) -> HiddenAppsViewModel(accountId, provider, get(), get(), get(), get()) }
    viewModel { (accountId: String, appId: String) -> AppDetailViewModel(accountId, appId, get(), get(), get(), get()) }
    viewModel { (accountId: String, appId: String) -> NewVersionViewModel(accountId, appId, get(), get(), get(), get()) }
    viewModel { (accountId: String, appId: String, platform: AppPlatform) ->
        VersionListViewModel(accountId, appId, platform, get(), get())
    }
    viewModel { (accountId: String, appId: String, versionId: String) ->
        VersionDetailViewModel(accountId, appId, versionId, get(), get(), get(), get())
    }
    viewModel { (accountId: String, version: AppStoreVersionModel) ->
        BuildPickerViewModel(accountId, version, get(), get(), get(), get(), get())
    }
    viewModel { (accountId: String, appId: String, platform: AppPlatform) ->
        AvailableBuildsViewModel(accountId, appId, platform, get(), get())
    }
    viewModel { (route: ScreenshotsRoute) -> ScreenshotsViewModel(route, get(), get(), get(), get(), get()) }
    viewModel { (accountId: String, appId: String) ->
        SubmissionsViewModel(accountId, appId, SubmissionDependencies(get(), get(), get(), get(), get()), get())
    }
    viewModel { (accountId: String, appId: String, submissionId: String) ->
        SubmissionDetailViewModel(accountId, appId, submissionId, SubmissionDependencies(get(), get(), get(), get(), get()), get())
    }
    viewModel { (accountId: String, appId: String) -> AppInformationViewModel(accountId, appId, get(), get()) }
    viewModel { (accountId: String, appId: String) -> CategoryViewModel(accountId, appId, get(), get()) }
    viewModel { (accountId: String, appId: String) -> AgeRatingViewModel(accountId, appId, get(), get()) }
    viewModel { (accountId: String, appId: String) -> LocalizationsViewModel(accountId, appId, get(), get()) }
    viewModel { (accountId: String, appId: String) -> AppPrivacyViewModel(accountId, appId, get(), get()) }
    viewModel { (accountId: String, appId: String) -> AccessibilityViewModel(accountId, appId, get(), get()) }
    viewModel { (accountId: String, appId: String) -> AppHistoryViewModel(accountId, appId, get(), get(), get()) }
    viewModel { (accountId: String, appRef: String) -> AppReviewsViewModel(accountId, appRef, get(), get(), get()) }
    viewModel { (route: ReviewRoute) -> ReviewDetailViewModel(route, get(), get(), get()) }
    viewModel { AllReviewsViewModel(get(), get(), get(), get(), get(), get()) }
    viewModel { (accountId: String) -> ReplyTemplatesViewModel(accountId, get(), get()) }
    viewModel { (accountId: String, versionId: String) -> ReviewContactViewModel(accountId, versionId, get(), get(), get()) }
}
