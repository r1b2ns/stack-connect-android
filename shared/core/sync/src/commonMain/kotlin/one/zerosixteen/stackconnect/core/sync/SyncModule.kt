package one.zerosixteen.stackconnect.core.sync

import kotlinx.coroutines.Dispatchers
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.providers.google.GoogleLoginStatus
import one.zerosixteen.stackconnect.core.providers.google.GoogleLogins
import one.zerosixteen.stackconnect.core.sync.appstore.AppStoreAccountSync
import one.zerosixteen.stackconnect.core.sync.appstore.AppStoreOfferCodeRepository
import one.zerosixteen.stackconnect.core.sync.appstore.AppStoreSources
import one.zerosixteen.stackconnect.core.sync.appstore.AppStoreSubmissionRepository
import one.zerosixteen.stackconnect.core.sync.appstore.AppStoreVersionWriter
import one.zerosixteen.stackconnect.core.sync.appstore.ConnectedAppStoreSources
import one.zerosixteen.stackconnect.core.sync.appstore.SigningAssetsSync
import one.zerosixteen.stackconnect.core.sync.code.CodeHostAccountSync
import one.zerosixteen.stackconnect.core.sync.code.CodeHostSyncDependencies
import one.zerosixteen.stackconnect.core.sync.code.CodeRepositoryList
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.AppAnnotations
import one.zerosixteen.stackconnect.core.sync.data.AppRatingRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreAppRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreBuildRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreFeedbackRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreMetadataRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreProvisioningRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreReportsRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreTestFlightRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreUserRepository
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryDependencies
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryRepository
import one.zerosixteen.stackconnect.core.sync.data.CodeReviewRepository
import one.zerosixteen.stackconnect.core.sync.data.CustomerReviewRepository
import one.zerosixteen.stackconnect.core.sync.data.FirebaseProjectRepository
import one.zerosixteen.stackconnect.core.sync.data.PlayAppDependencies
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import one.zerosixteen.stackconnect.core.sync.data.PlayUserRepository
import one.zerosixteen.stackconnect.core.sync.data.ProjectInventory
import one.zerosixteen.stackconnect.core.sync.data.ProjectRepository
import one.zerosixteen.stackconnect.core.sync.data.ReplyTemplateRepository
import one.zerosixteen.stackconnect.core.sync.data.RevenueRecorder
import one.zerosixteen.stackconnect.core.sync.data.RevenueRepository
import one.zerosixteen.stackconnect.core.sync.deletion.AccountDeleter
import one.zerosixteen.stackconnect.core.sync.deletion.AccountDeletionDependencies
import one.zerosixteen.stackconnect.core.sync.deletion.DeletionRunner
import one.zerosixteen.stackconnect.core.sync.deletion.FactoryReset
import one.zerosixteen.stackconnect.core.sync.deletion.GoogleSignOut
import one.zerosixteen.stackconnect.core.sync.deletion.InterruptedDeletion
import one.zerosixteen.stackconnect.core.sync.deletion.LeftoverGoogleLogins
import one.zerosixteen.stackconnect.core.sync.deletion.LocalFilesReset
import one.zerosixteen.stackconnect.core.sync.deletion.ResetStep
import one.zerosixteen.stackconnect.core.sync.play.ConnectedPlaySources
import one.zerosixteen.stackconnect.core.sync.play.PlayAccountCaller
import one.zerosixteen.stackconnect.core.sync.play.PlayAccountSync
import one.zerosixteen.stackconnect.core.sync.play.PlayAppList
import one.zerosixteen.stackconnect.core.sync.play.PlayReleaseSummaries
import one.zerosixteen.stackconnect.core.sync.play.PlayReleaseWriter
import one.zerosixteen.stackconnect.core.sync.play.PlaySources
import one.zerosixteen.stackconnect.core.sync.play.PlaySyncDependencies
import one.zerosixteen.stackconnect.core.sync.play.PlayUserWriter
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module

/**
 * The sync, the repositories and the deletion. Features take part by binding a [PostSyncStep], an [AccountSync], an
 * `AccountHooks` or a `ResetStep`, and the notifications replace [NoSyncNotifications]. The app gives a `ProjectPhotoStore`.
 */
val syncModule: Module = module {
    single { AppAnnotations(get<StackDatabase>().recordAnnotationDao(), get()) }
    single { AccountRecords(get<StackDatabase>().accountDao(), get<StackDatabase>().customerReviewDao(), get()) }

    single<AppStoreSources> { ConnectedAppStoreSources(get()) }
    single { SigningAssetsSync(get(), get()) }
    single { AppStoreAccountSync(get(), get(), get(), get(), get(), get()) } bind AccountSync::class

    single<PlaySources> { ConnectedPlaySources(get()) }
    single { PlayAppList(get<StackDatabase>().playAppDao()) }
    single { PlayReleaseSummaries(get(), get(), get(ApplicationScope)) }
    single {
        val dependencies = PlaySyncDependencies(get(), get(), get(), get<StackDatabase>().accountDao(), get(), get(), get(), get())
        PlayAccountSync(dependencies)
    } bind AccountSync::class
    single { PlayReleaseWriter(get(), get(), get(), get()) }
    single { PlayAccountCaller(get(), get(), get(), get()) }
    single { PlayUserWriter(get(), get(), get()) }

    single { CodeRepositoryList(get<StackDatabase>().codeRepositoryDao(), get(), get()) }
    single { CodeHostAccountSync(CodeHostSyncDependencies(get(), get(), get(), get(), get(), get(), get())) } bind AccountSync::class
    single { CodeReviewRepository(get<StackDatabase>().codeReviewDao(), get(), get()) }
    single {
        val scope = this
        val database: StackDatabase = get()
        val dependencies = CodeRepositoryDependencies(
            dao = database.codeRepositoryDao(),
            accounts = database.accountDao(),
            list = get(),
            caches = get(),
            connections = get(),
            annotations = get(),
            hooks = getAll(),
            syncAgain = { scope.get<SyncService>().syncAgain() },
            clock = get(),
        )
        CodeRepositoryRepository(dependencies)
    }

    single { AccountRepository(get<StackDatabase>().accountDao(), get()) }
    single { AppStoreAppRepository(get<StackDatabase>().appStoreDao(), get(), get()) }
    single { AppStoreVersionWriter(get(), get()) }
    single { AppStoreSubmissionRepository(get(), get()) }
    single { AppStoreOfferCodeRepository(get(), get()) }
    single { AppStoreMetadataRepository(get(), get()) }
    single { AppStoreBuildRepository(get()) }
    single { AppStoreUserRepository(get()) }
    single { AppStoreTestFlightRepository(get()) }
    single { AppStoreFeedbackRepository(get()) }
    single { AppStoreProvisioningRepository(get(), get()) }
    single { AppStoreReportsRepository(get(), get(), get(), get(), Dispatchers.IO) }
    single { AppRatingRepository(get(), get(), get()) }
    single { FirebaseProjectRepository(get(), get(), get()) }
    single { ProjectRepository(get<StackDatabase>().projectDao()) }
    single { ProjectInventory(get(), get(), get(), get(), get(), get()) }
    single { RevenueRepository(get<StackDatabase>().revenueEventDao(), get<StackDatabase>().pushDao(), get()) } bind RevenueRecorder::class
    single { ReplyTemplateRepository(get<StackDatabase>().replyTemplateDao(), get()) }
    single {
        PlayAppRepository(PlayAppDependencies(get<StackDatabase>().playAppDao(), get(), get(), get(), get(), get(), get(), get()))
    }
    single { PlayUserRepository(get(), get(), get()) }
    single { CustomerReviewRepository(get<StackDatabase>().customerReviewDao(), get()) }

    single { GoogleSignOut(get<GoogleLogins>()::signOut) }
    single { LeftoverGoogleLogins(get(), get()) } bind ResetStep::class
    single {
        val database: StackDatabase = get()
        val dependencies =
            AccountDeletionDependencies(database.accountDao(), database.accountCleanupDao(), get(), get(), get(), getAll())
        AccountDeleter(dependencies)
    }
    single { FactoryReset(get(), get(), get(), get(), getAll()) }
    single { InterruptedDeletion(get<StackDatabase>().accountDao(), get(), get(), get(), get(), get()) }
    single { DeletionRunner(get(), get(), get(), get(), get(ApplicationScope)) }
    single { LocalFilesReset(get(), get()) } bind ResetStep::class

    single<SyncNotifications> { NoSyncNotifications }
    single<ExpiredSessions> { ExpiredSignIns(get(), get(), GoogleLoginStatus(get())) }
    single { FirstAppsLoaded(get(), get()) }
    single {
        val dependencies = SyncDependencies(
            accounts = get<StackDatabase>().accountDao(),
            syncs = getAll(),
            steps = getAll(),
            notifications = get(),
            expiredSessions = get(),
            connectivity = get(),
            analytics = get(),
            firstAppsLoaded = get(),
            clock = get(),
        )
        SyncService(dependencies, get(ApplicationScope))
    }
}
