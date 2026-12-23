package one.zerosixteen.stackconnect.feature.appstore

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import one.zerosixteen.stackconnect.core.navigation.AllReviewsRoute
import one.zerosixteen.stackconnect.core.navigation.AppReviewsRoute
import one.zerosixteen.stackconnect.core.navigation.AppStoreAppRoute
import one.zerosixteen.stackconnect.core.navigation.AppStoreAppsRoute
import one.zerosixteen.stackconnect.core.navigation.AppStoreVersionRoute
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.HiddenAppsRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.ReviewRoute
import one.zerosixteen.stackconnect.core.navigation.SubmissionsRoute
import one.zerosixteen.stackconnect.feature.appstore.app.AppDetail
import one.zerosixteen.stackconnect.feature.appstore.history.AppHistory
import one.zerosixteen.stackconnect.feature.appstore.info.AppAccessibility
import one.zerosixteen.stackconnect.feature.appstore.info.AppInformation
import one.zerosixteen.stackconnect.feature.appstore.info.AppPrivacy
import one.zerosixteen.stackconnect.feature.appstore.info.Localizations
import one.zerosixteen.stackconnect.feature.appstore.list.AppListPanes
import one.zerosixteen.stackconnect.feature.appstore.list.HiddenApps
import one.zerosixteen.stackconnect.feature.appstore.reviews.AllReviewsPanes
import one.zerosixteen.stackconnect.feature.appstore.reviews.AppReviewsPanes
import one.zerosixteen.stackconnect.feature.appstore.reviews.ReviewDetail
import one.zerosixteen.stackconnect.feature.appstore.screenshot.Screenshots
import one.zerosixteen.stackconnect.feature.appstore.submissions.SubmissionDetail
import one.zerosixteen.stackconnect.feature.appstore.submissions.SubmissionsPanes
import one.zerosixteen.stackconnect.feature.appstore.version.VersionDetail
import one.zerosixteen.stackconnect.feature.appstore.version.VersionListPanes

/** The screens of the App Store Connect apps, and the reviews of both stores. */
internal class AppStoreEntry : FeatureEntry {
    override fun NavGraphBuilder.screens(navigator: Navigator) {
        composable<AppStoreAppsRoute> { AppListPanes(it.toRoute<AppStoreAppsRoute>().accountId, navigator) }
        composable<AppStoreAppRoute> { entry ->
            entry.toRoute<AppStoreAppRoute>().let { AppDetail(it.accountId, it.appId, navigator, navigator::back) }
        }
        composable<VersionListRoute> { entry ->
            entry.toRoute<VersionListRoute>().let { VersionListPanes(it.accountId, it.appId, it.platform, navigator) }
        }
        composable<AppStoreVersionRoute> { entry ->
            entry.toRoute<AppStoreVersionRoute>().let { VersionDetail(it.accountId, it.appId, it.versionId, navigator, navigator::back) }
        }
        composable<ScreenshotsRoute> { Screenshots(it.toRoute(), navigator) }
        composable<SubmissionsRoute> { entry ->
            entry.toRoute<SubmissionsRoute>().let { SubmissionsPanes(it.accountId, it.appId, navigator) }
        }
        composable<SubmissionRoute> { entry ->
            entry.toRoute<SubmissionRoute>().let { SubmissionDetail(it.accountId, it.appId, it.submissionId, navigator::back) }
        }
        composable<AppInformationRoute> { entry ->
            entry.toRoute<AppInformationRoute>().let { AppInformation(it.accountId, it.appId, navigator) }
        }
        composable<LocalizationsRoute> { entry ->
            entry.toRoute<LocalizationsRoute>().let { Localizations(it.accountId, it.appId, navigator) }
        }
        composable<AppPrivacyRoute> { entry ->
            entry.toRoute<AppPrivacyRoute>().let { AppPrivacy(it.accountId, it.appId, navigator) }
        }
        composable<AppAccessibilityRoute> { entry ->
            entry.toRoute<AppAccessibilityRoute>().let { AppAccessibility(it.accountId, it.appId, navigator) }
        }
        composable<AppHistoryRoute> { entry ->
            entry.toRoute<AppHistoryRoute>().let { AppHistory(it.accountId, it.appId, navigator) }
        }
        composable<AppReviewsRoute> { entry ->
            entry.toRoute<AppReviewsRoute>().let { AppReviewsPanes(it.accountId, it.appId, navigator) }
        }
        composable<ReviewRoute> { ReviewDetail(it.toRoute(), navigator::back) }
        composable<AllReviewsRoute> { AllReviewsPanes(navigator) }
        composable<HiddenAppsRoute> { HiddenApps(it.toRoute<HiddenAppsRoute>().accountId, navigator) }
    }
}
