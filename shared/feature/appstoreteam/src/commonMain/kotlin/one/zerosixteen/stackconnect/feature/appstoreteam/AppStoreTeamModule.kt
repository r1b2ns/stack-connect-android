package one.zerosixteen.stackconnect.feature.appstoreteam

import one.zerosixteen.stackconnect.core.appstoreui.appStoreUiModule
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.BetaGroupModel
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.providers.appstore.SubscriptionModel
import one.zerosixteen.stackconnect.core.sync.deletion.ResetStep
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackDependencies
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackDetailViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackExporter
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackListViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackSource
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.NewBatchViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.NewCustomCodeViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.NewOfferViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.OfferCodeDependencies
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.OfferCodeExporter
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.OfferCodesViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.OfferDetailViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.offercodes.OfferSource
import one.zerosixteen.stackconnect.feature.appstoreteam.reports.ReportDependencies
import one.zerosixteen.stackconnect.feature.appstoreteam.reports.ReportDetailViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.reports.ReportFilesViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.reports.ReportsReset
import one.zerosixteen.stackconnect.feature.appstoreteam.reports.ReportsViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.CertificateViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.CertificatesViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.CreateCertificateViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.CreateProfileViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.DeviceViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.DevicesViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.IdentifierViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.IdentifiersViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.ImportDevicesViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.NewDeviceViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.NewIdentifierViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.ProfileViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.ProfilesViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.SignedFiles
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.SigningDependencies
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.AddTesterViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.BuildDetailViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.BuildsViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.EditGroupViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.GroupBuildPickerViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.GroupViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.MembersViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.NewGroupViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.SubmitBuildViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.TestFlightDependencies
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.TestFlightViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.TestInformationViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.testflight.TestersViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.users.InviteViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.users.UserDependencies
import one.zerosixteen.stackconnect.feature.appstoreteam.users.UserDetailViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.users.UsersViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

/** The team of an App Store Connect account: its people, TestFlight, the signing and the analytics. */
val appStoreTeamModule: Module = module {
    includes(appStoreUiModule)
    single { AppStoreTeamEntry() } bind FeatureEntry::class
    single { UserDependencies(get(), get()) }
    viewModel { (accountId: String) -> UsersViewModel(accountId, get(), get()) }
    viewModel { (accountId: String, userId: String) -> UserDetailViewModel(accountId, userId, get(), get()) }
    viewModel { (accountId: String) -> InviteViewModel(accountId, get(), get()) }
    single { TestFlightDependencies(get(), get()) }
    viewModel { (accountId: String, appId: String) -> TestFlightViewModel(accountId, appId, get(), get()) }
    viewModel { (accountId: String, appId: String) -> NewGroupViewModel(accountId, appId, get(), get()) }
    viewModel { (accountId: String, group: BetaGroupModel) -> EditGroupViewModel(accountId, group, get(), get()) }
    viewModel { (accountId: String, appId: String, groupId: String) -> GroupViewModel(accountId, appId, groupId, get(), get()) }
    viewModel { (accountId: String, appId: String, groupId: String) ->
        GroupBuildPickerViewModel(accountId, appId, groupId, get(), get(), get())
    }
    viewModel { (accountId: String, buildId: String) -> SubmitBuildViewModel(accountId, buildId, get(), get()) }
    viewModel { (accountId: String, appId: String, groupId: String) -> TestersViewModel(accountId, appId, groupId, get(), get()) }
    viewModel { (accountId: String, groupId: String) -> AddTesterViewModel(accountId, groupId, get(), get()) }
    viewModel { (accountId: String, groupId: String) -> MembersViewModel(accountId, groupId, get(), get()) }
    viewModel { (accountId: String, appId: String) -> TestInformationViewModel(accountId, appId, get(), get()) }
    viewModel { (accountId: String, appId: String, platform: AppPlatform?) -> BuildsViewModel(accountId, appId, platform, get(), get()) }
    viewModel { (accountId: String, appId: String, buildId: String) -> BuildDetailViewModel(accountId, appId, buildId, get(), get()) }
    single { FeedbackDependencies(get(), get(), FeedbackExporter(get(), get()), get()) }
    viewModel { (source: FeedbackSource) -> FeedbackListViewModel(source, get(), get()) }
    viewModel { (source: FeedbackSource, feedbackId: String) -> FeedbackDetailViewModel(source, feedbackId, get(), get()) }
    single { OfferCodeDependencies(get(), get(), OfferCodeExporter(get()), get()) }
    viewModel { (accountId: String, appId: String) -> OfferCodesViewModel(accountId, appId, get(), get()) }
    viewModel { (accountId: String, subscriptions: List<SubscriptionModel>) -> NewOfferViewModel(accountId, subscriptions, get(), get()) }
    viewModel { (source: OfferSource) -> OfferDetailViewModel(source, get(), get()) }
    viewModel { (accountId: String, offerId: String) -> NewCustomCodeViewModel(accountId, offerId, get(), get()) }
    viewModel { (accountId: String, offerId: String) -> NewBatchViewModel(accountId, offerId, get(), get()) }
    single { SigningDependencies(get(), get(), SignedFiles(get()), get()) }
    viewModel { (accountId: String) -> CertificatesViewModel(accountId, get(), get()) }
    viewModel { (accountId: String, id: String) -> CertificateViewModel(accountId, id, get(), get()) }
    viewModel { (accountId: String) -> CreateCertificateViewModel(accountId, get(), get()) }
    viewModel { (accountId: String) -> IdentifiersViewModel(accountId, get(), get()) }
    viewModel { (accountId: String, id: String) -> IdentifierViewModel(accountId, id, get(), get()) }
    viewModel { (accountId: String) -> NewIdentifierViewModel(accountId, get(), get()) }
    viewModel { (accountId: String) -> DevicesViewModel(accountId, get(), get()) }
    viewModel { (accountId: String, id: String) -> DeviceViewModel(accountId, id, get(), get()) }
    viewModel { (accountId: String) -> NewDeviceViewModel(accountId, get(), get()) }
    viewModel { (accountId: String) -> ImportDevicesViewModel(accountId, get(), get()) }
    viewModel { (accountId: String) -> ProfilesViewModel(accountId, get(), get()) }
    viewModel { (accountId: String, id: String) -> ProfileViewModel(accountId, id, get(), get()) }
    viewModel { (accountId: String) -> CreateProfileViewModel(accountId, get(), get()) }
    single { ReportDependencies(get(), get(), get(), get(), get()) }
    single { ReportsReset(get()) } bind ResetStep::class
    viewModel { (accountId: String, appId: String) -> ReportsViewModel(accountId, appId, get(), get()) }
    viewModel { (accountId: String, appId: String, name: String) -> ReportDetailViewModel(accountId, appId, name, get(), get()) }
    viewModel { (accountId: String, appId: String, name: String) -> ReportFilesViewModel(accountId, appId, name, get(), get()) }
}
