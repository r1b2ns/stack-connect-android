package one.zerosixteen.stackconnect.feature.appstoreteam

import one.zerosixteen.stackconnect.core.appstoreui.appStoreUiModule
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.BetaGroupModel
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackDependencies
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackDetailViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackExporter
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackListViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.feedback.FeedbackSource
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
}
