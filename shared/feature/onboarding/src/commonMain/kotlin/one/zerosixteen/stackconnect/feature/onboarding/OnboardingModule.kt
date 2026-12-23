package one.zerosixteen.stackconnect.feature.onboarding

import one.zerosixteen.stackconnect.core.common.AppActive
import one.zerosixteen.stackconnect.core.common.AppInfo
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.designsystem.component.OpenWindows
import one.zerosixteen.stackconnect.core.navigation.AppOverlay
import one.zerosixteen.stackconnect.core.navigation.LaunchNotice
import one.zerosixteen.stackconnect.core.security.AppLock
import one.zerosixteen.stackconnect.core.security.securityModule
import one.zerosixteen.stackconnect.core.sync.SyncService
import one.zerosixteen.stackconnect.core.sync.deletion.ResetStep
import one.zerosixteen.stackconnect.feature.onboarding.expiry.AccountExpiry
import one.zerosixteen.stackconnect.feature.onboarding.expiry.AccountExpiryNotice
import one.zerosixteen.stackconnect.feature.onboarding.expiry.AccountExpiryViewModel
import one.zerosixteen.stackconnect.feature.onboarding.flow.OnboardingDependencies
import one.zerosixteen.stackconnect.feature.onboarding.flow.OnboardingNotice
import one.zerosixteen.stackconnect.feature.onboarding.flow.OnboardingPush
import one.zerosixteen.stackconnect.feature.onboarding.flow.OnboardingReset
import one.zerosixteen.stackconnect.feature.onboarding.flow.OnboardingStatus
import one.zerosixteen.stackconnect.feature.onboarding.flow.OnboardingViewModel
import one.zerosixteen.stackconnect.feature.onboarding.notices.LaunchHistory
import one.zerosixteen.stackconnect.feature.onboarding.notices.NoticeCenter
import one.zerosixteen.stackconnect.feature.onboarding.notices.NoticeHost
import one.zerosixteen.stackconnect.feature.onboarding.notices.NoticeOptions
import one.zerosixteen.stackconnect.feature.onboarding.notices.NoticeSignals
import one.zerosixteen.stackconnect.feature.onboarding.notices.ReviewRequestNotice
import one.zerosixteen.stackconnect.feature.onboarding.notices.successfulEnds
import one.zerosixteen.stackconnect.feature.onboarding.release.ReleaseNotesNotice
import one.zerosixteen.stackconnect.feature.onboarding.release.ReleaseNotesStatus
import one.zerosixteen.stackconnect.feature.onboarding.release.ReleaseNotesViewModel
import one.zerosixteen.stackconnect.feature.onboarding.release.currentReleaseNotes
import one.zerosixteen.stackconnect.feature.onboarding.support.SupportSheetNotice
import one.zerosixteen.stackconnect.feature.onboarding.support.SupportSheetViewModel
import one.zerosixteen.stackconnect.feature.onboarding.support.SupportSheets
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

/**
 * What the app shows on its own: the onboarding, the notes of a new version, the shared accounts that end and the sheets
 * that ask for support. Other features add a `LaunchNotice`. The app gives `AppActive` and may bind another [NoticeOptions].
 */
val onboardingModule: Module = module {
    includes(securityModule)
    single { NoticeOptions() }
    single { LaunchHistory(get(), get()) }
    single { ReleaseNotesStatus(currentReleaseNotes, get<AppInfo>().versionName, get(), get()) }
    single { AccountExpiry(get(), get(), get()) }
    single { SupportSheets(get(), get(), get(), getAll(), get(), get(), get()) }
    single { OnboardingStatus(get(), get()) }
    single { OnboardingReset(get()) } bind ResetStep::class
    single { OnboardingPush(getOrNull()) }

    single { AccountExpiryNotice(get()) } bind LaunchNotice::class
    single { OnboardingNotice(get()) } bind LaunchNotice::class
    single { ReleaseNotesNotice(get()) } bind LaunchNotice::class
    single { SupportSheetNotice(get()) } bind LaunchNotice::class
    single { ReviewRequestNotice(get(), get(), get(), get()) } bind LaunchNotice::class
    single {
        val signals = NoticeSignals(
            isAppActive = get(AppActive),
            isLocked = get<AppLock>().isLocked,
            openWindows = get<OpenWindows>().count,
            successfulSyncs = get<SyncService>().state.successfulEnds(),
        )
        NoticeCenter(getAll(), signals, get(ApplicationScope))
    }
    single { NoticeHost(get(), get()) } bind AppOverlay::class

    viewModel { AccountExpiryViewModel(get(), get()) }
    viewModel { ReleaseNotesViewModel(get(), get()) }
    viewModel { SupportSheetViewModel(get(), get(), get(ApplicationScope)) }
    viewModel {
        val dependencies = OnboardingDependencies(
            status = get(),
            accounts = get(),
            providers = get(),
            sync = get(),
            inventory = get(),
            projects = get(),
            backups = get(),
            appLock = get(),
            flags = get(),
            preferences = get(),
            userProperties = get(),
            push = get<OnboardingPush>().pages,
            clock = get(),
            dispatchers = get(),
            isAppActive = get(AppActive),
            applicationScope = get(ApplicationScope),
        )
        OnboardingViewModel(get(), dependencies, get())
    }
}
