package one.zerosixteen.stackconnect.feature.appstoreteam

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.BetaFeedbackKind
import one.zerosixteen.stackconnect.core.navigation.AnalyticsReportsRoute
import one.zerosixteen.stackconnect.core.navigation.AppStoreUsersRoute
import one.zerosixteen.stackconnect.core.navigation.BuildRoute
import one.zerosixteen.stackconnect.core.navigation.CertificateRoute
import one.zerosixteen.stackconnect.core.navigation.CertificatesRoute
import one.zerosixteen.stackconnect.core.navigation.DevicesRoute
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.FeedbackDetailRoute
import one.zerosixteen.stackconnect.core.navigation.IdentifiersRoute
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.OfferCodesRoute
import one.zerosixteen.stackconnect.core.navigation.ProfileRoute
import one.zerosixteen.stackconnect.core.navigation.ProfilesRoute
import one.zerosixteen.stackconnect.core.navigation.TestFlightRoute
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackDetail
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackPanes
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackSource
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.OfferCodes
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.OfferDetail
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.OfferSource
import one.zerosixteen.stackconnect.feature.appstoreteam.reports.ReportDetail
import one.zerosixteen.stackconnect.feature.appstoreteam.reports.ReportFiles
import one.zerosixteen.stackconnect.feature.appstoreteam.reports.ReportsPanes
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.CertificateDetail
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.CertificatesPanes
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.CreateCertificate
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.CreateProfile
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.DeviceDetail
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.DevicesPanes
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.IdentifierDetail
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.IdentifiersPanes
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.ImportDevices
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.ProfileDetail
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.ProfilesPanes
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.BetaGroup
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.BuildDetail
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.BuildsPanes
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.TestFlightPanes
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.TestInformationEditor
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.Testers
import one.zerosixteen.stackconnect.feature.appstoreteam.users.UserDetail
import one.zerosixteen.stackconnect.feature.appstoreteam.users.UsersPanes

/** The screens of the team of an App Store Connect account. */
internal class AppStoreTeamEntry : FeatureEntry {
    override fun NavGraphBuilder.screens(navigator: Navigator) {
        composable<AppStoreUsersRoute> { UsersPanes(it.toRoute<AppStoreUsersRoute>().accountId, navigator) }
        composable<UserRoute> { entry -> entry.toRoute<UserRoute>().let { UserDetail(it.accountId, it.userId, navigator::back) } }
        composable<TestFlightRoute> { entry ->
            entry.toRoute<TestFlightRoute>().let { TestFlightPanes(it.accountId, it.appId, navigator) }
        }
        composable<BetaGroupRoute> { entry ->
            entry.toRoute<BetaGroupRoute>().let { BetaGroup(it.accountId, it.appId, it.groupId, navigator, navigator::back) }
        }
        composable<TestersRoute> { entry ->
            entry.toRoute<TestersRoute>().let { Testers(it.accountId, it.appId, it.groupId, navigator::back) }
        }
        composable<TestInformationRoute> { entry ->
            entry.toRoute<TestInformationRoute>().let { TestInformationEditor(it.accountId, it.appId, navigator::back) }
        }
        composable<BuildsRoute> { entry ->
            entry.toRoute<BuildsRoute>().let { route ->
                BuildsPanes(route.accountId, route.appId, route.platform?.let(AppPlatform::fromRaw), navigator)
            }
        }
        composable<BuildRoute> { entry ->
            entry.toRoute<BuildRoute>().let { BuildDetail(it.accountId, it.appId, it.buildId, navigator::back) }
        }
        composable<FeedbackRoute> { entry ->
            entry.toRoute<FeedbackRoute>().let { FeedbackPanes(FeedbackSource(it.accountId, it.appId, kindOf(it.areCrashes)), navigator) }
        }
        composable<FeedbackDetailRoute> { entry ->
            entry.toRoute<FeedbackDetailRoute>().let {
                FeedbackDetail(FeedbackSource(it.accountId, it.appId, kindOf(it.areCrashes)), it.feedbackId, navigator::back)
            }
        }
        composable<OfferCodesRoute> { entry ->
            entry.toRoute<OfferCodesRoute>().let { OfferCodes(it.accountId, it.appId, navigator) }
        }
        composable<OfferCodeRoute> { entry ->
            entry.toRoute<OfferCodeRoute>().let {
                OfferDetail(OfferSource(it.accountId, it.appId, it.subscriptionId, it.offerId), navigator::back)
            }
        }
        signing(navigator)
        analytics(navigator)
    }

    private fun NavGraphBuilder.analytics(navigator: Navigator) {
        composable<AnalyticsReportsRoute> { entry ->
            entry.toRoute<AnalyticsReportsRoute>().let { ReportsPanes(it.accountId, it.appId, navigator) }
        }
        composable<ReportRoute> { entry ->
            entry.toRoute<ReportRoute>().let { ReportDetail(it.accountId, it.appId, it.name, navigator, navigator::back) }
        }
        composable<ReportFilesRoute> { entry ->
            entry.toRoute<ReportFilesRoute>().let { ReportFiles(it.accountId, it.appId, it.name, navigator::back) }
        }
    }

    private fun NavGraphBuilder.signing(navigator: Navigator) {
        composable<CertificatesRoute> { CertificatesPanes(it.toRoute<CertificatesRoute>().accountId, navigator) }
        composable<CertificateRoute> { entry ->
            entry.toRoute<CertificateRoute>().let { CertificateDetail(it.accountId, it.certificateId, navigator::back) }
        }
        composable<CreateCertificateRoute> { CreateCertificate(it.toRoute<CreateCertificateRoute>().accountId, navigator::back) }
        composable<IdentifiersRoute> { IdentifiersPanes(it.toRoute<IdentifiersRoute>().accountId, navigator) }
        composable<IdentifierRoute> { entry ->
            entry.toRoute<IdentifierRoute>().let { IdentifierDetail(it.accountId, it.identifierId, navigator::back) }
        }
        composable<DevicesRoute> { DevicesPanes(it.toRoute<DevicesRoute>().accountId, navigator) }
        composable<DeviceRoute> { entry ->
            entry.toRoute<DeviceRoute>().let { DeviceDetail(it.accountId, it.deviceId, navigator::back) }
        }
        composable<ImportDevicesRoute> { ImportDevices(it.toRoute<ImportDevicesRoute>().accountId, navigator::back) }
        composable<ProfilesRoute> { ProfilesPanes(it.toRoute<ProfilesRoute>().accountId, navigator) }
        composable<ProfileRoute> { entry ->
            entry.toRoute<ProfileRoute>().let { ProfileDetail(it.accountId, it.profileId, navigator::back) }
        }
        composable<CreateProfileRoute> { CreateProfile(it.toRoute<CreateProfileRoute>().accountId, navigator::back) }
    }

    private fun kindOf(areCrashes: Boolean) = if (areCrashes) BetaFeedbackKind.CRASH else BetaFeedbackKind.SCREENSHOT
}
