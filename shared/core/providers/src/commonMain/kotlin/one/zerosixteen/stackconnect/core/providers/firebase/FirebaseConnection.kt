package one.zerosixteen.stackconnect.core.providers.firebase

import io.github.r1b2ns.stackcore.AnalyticsActiveUsersInfo
import io.github.r1b2ns.stackcore.AnalyticsDashboardInfo
import io.github.r1b2ns.stackcore.AnalyticsPropertyInfo
import io.github.r1b2ns.stackcore.AnalyticsSummaryInfo
import io.github.r1b2ns.stackcore.AppDistributionReleaseInfo
import io.github.r1b2ns.stackcore.CloudMessage
import io.github.r1b2ns.stackcore.CloudMessageDeliveryPage
import io.github.r1b2ns.stackcore.FirebaseAppConfigFile
import io.github.r1b2ns.stackcore.FirebaseAppKind
import io.github.r1b2ns.stackcore.FirebaseAppsResult
import io.github.r1b2ns.stackcore.FirebaseProjectInfo
import io.github.r1b2ns.stackcore.FirebaseProvider
import io.github.r1b2ns.stackcore.NewFirebaseApp
import io.github.r1b2ns.stackcore.RemoteConfigConditionInfo
import io.github.r1b2ns.stackcore.RemoteConfigRevision
import io.github.r1b2ns.stackcore.RemoteConfigSnapshotInfo
import io.github.r1b2ns.stackcore.RemoteConfigTemplateInfo
import io.github.r1b2ns.stackcore.RemoteConfigVersionInfo
import io.github.r1b2ns.stackcore.RemoteConfigVersionPage
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.allowsApp
import one.zerosixteen.stackconnect.core.providers.CoreSession
import one.zerosixteen.stackconnect.core.providers.google.GoogleLoginTokens

// The records are those of the Rust core: they are already typed and nothing here adds to them.

interface FirebaseProjectsSource {
    suspend fun validate(): Outcome<Unit>

    /** Sorted by name. An export can be limited to some projects: pass the result through `visibleTo`. */
    suspend fun projects(): Outcome<List<FirebaseProjectInfo>>

    suspend fun project(projectId: String): Outcome<FirebaseProjectInfo>

    /** `null` for a project without Google Analytics. */
    suspend fun analyticsProperty(projectId: String): Outcome<AnalyticsPropertyInfo?>
}

interface FirebaseAppsSource {
    /** One platform can fail alone: its failure comes with the apps of the others. */
    suspend fun apps(projectId: String): Outcome<FirebaseAppsResult>

    suspend fun createApp(projectId: String, app: NewFirebaseApp): Outcome<Unit>

    suspend fun renameApp(projectId: String, kind: FirebaseAppKind, appId: String, displayName: String): Outcome<Unit>

    /** Google keeps it for 30 days, when it can be restored in the console. */
    suspend fun removeApp(projectId: String, kind: FirebaseAppKind, appId: String): Outcome<Unit>

    suspend fun configFile(projectId: String, kind: FirebaseAppKind, appId: String): Outcome<FirebaseAppConfigFile>
}

interface RemoteConfigSource {
    suspend fun template(projectId: String): Outcome<RemoteConfigRevision>

    /** Checks a template without publishing it. */
    suspend fun validateTemplate(projectId: String, template: RemoteConfigTemplateInfo, etag: String?): Outcome<Unit>

    /** `Refused(CHANGED_ELSEWHERE)` when somebody published since [etag] was read: read again and rebase the draft. */
    suspend fun publish(projectId: String, template: RemoteConfigTemplateInfo, etag: String?): Outcome<RemoteConfigRevision>

    /** Publishes right away, on top of the latest template. */
    suspend fun addCondition(projectId: String, condition: RemoteConfigConditionInfo): Outcome<RemoteConfigRevision>

    suspend fun replaceCondition(
        projectId: String,
        originalName: String,
        condition: RemoteConfigConditionInfo,
    ): Outcome<RemoteConfigRevision>

    suspend fun versions(projectId: String, pageToken: String? = null): Outcome<RemoteConfigVersionPage>

    suspend fun snapshot(projectId: String, version: RemoteConfigVersionInfo): Outcome<RemoteConfigSnapshotInfo>
}

interface FirebaseAnalyticsSource {
    suspend fun activeUsers(projectId: String, days: Int): Outcome<AnalyticsActiveUsersInfo>

    suspend fun dashboard(projectId: String): Outcome<AnalyticsDashboardInfo>

    suspend fun summary(projectId: String, includesVersionStability: Boolean = false): Outcome<AnalyticsSummaryInfo>
}

interface FirebaseMessagingSource {
    /** Answers the id of the message. */
    suspend fun send(projectId: String, message: CloudMessage): Outcome<String>

    suspend fun deliveryData(projectId: String, androidAppId: String, pageToken: String? = null): Outcome<CloudMessageDeliveryPage>
}

interface AppDistributionSource {
    suspend fun releases(firebaseAppId: String): Outcome<List<AppDistributionReleaseInfo>>
}

/** Everything of one Firebase account. Ask for the narrowest interface that does the job. */
interface FirebaseConnection :
    FirebaseProjectsSource,
    FirebaseAppsSource,
    RemoteConfigSource,
    FirebaseAnalyticsSource,
    FirebaseMessagingSource,
    AppDistributionSource,
    AutoCloseable

fun List<FirebaseProjectInfo>.visibleTo(account: AccountModel): List<FirebaseProjectInfo> = filter { account.allowsApp(it.projectId) }

@Suppress("TooManyFunctions")
internal class CoreFirebaseConnection(private val session: CoreSession<FirebaseProvider>, private val login: GoogleLoginTokens?) :
    FirebaseConnection {
    private suspend fun <C : AutoCloseable, T> read(area: FirebaseProvider.() -> C, call: suspend (C) -> T): Outcome<T> =
        signedIn { session.read { provider -> provider.area().use { call(it) } } }

    private suspend fun <C : AutoCloseable, T> write(area: FirebaseProvider.() -> C, call: suspend (C) -> T): Outcome<T> =
        signedIn { session.write { provider -> provider.area().use { call(it) } } }

    private suspend fun <T> signedIn(call: suspend () -> Outcome<T>): Outcome<T> = login?.signedIn(call) ?: call()

    override suspend fun validate() = signedIn { session.write { it.validate() } }

    override suspend fun projects() = read(FirebaseProvider::projects) { projects ->
        projects.fetchProjects().sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName })
    }

    override suspend fun project(projectId: String) = read(FirebaseProvider::projects) { it.fetchProject(projectId) }

    override suspend fun analyticsProperty(projectId: String) =
        read(FirebaseProvider::projects) { it.fetchAnalyticsProperty(projectId) }

    override suspend fun apps(projectId: String) = read(FirebaseProvider::apps) { it.fetchApps(projectId) }

    override suspend fun createApp(projectId: String, app: NewFirebaseApp) =
        write(FirebaseProvider::apps) { it.createApp(projectId, app) }

    override suspend fun renameApp(projectId: String, kind: FirebaseAppKind, appId: String, displayName: String) =
        write(FirebaseProvider::apps) { it.updateDisplayName(projectId, kind, appId, displayName) }

    override suspend fun removeApp(projectId: String, kind: FirebaseAppKind, appId: String) =
        write(FirebaseProvider::apps) { it.removeApp(projectId, kind, appId) }

    override suspend fun configFile(projectId: String, kind: FirebaseAppKind, appId: String) =
        read(FirebaseProvider::apps) { it.fetchConfig(projectId, kind, appId) }

    override suspend fun template(projectId: String) = read(FirebaseProvider::remoteConfig) { it.fetchTemplate(projectId) }

    override suspend fun validateTemplate(projectId: String, template: RemoteConfigTemplateInfo, etag: String?) =
        write(FirebaseProvider::remoteConfig) { it.validate(projectId, template, etag) }

    override suspend fun publish(projectId: String, template: RemoteConfigTemplateInfo, etag: String?) =
        write(FirebaseProvider::remoteConfig) { it.publish(projectId, template, etag) }

    override suspend fun addCondition(projectId: String, condition: RemoteConfigConditionInfo) =
        write(FirebaseProvider::remoteConfig) { it.appendCondition(projectId, condition) }

    override suspend fun replaceCondition(projectId: String, originalName: String, condition: RemoteConfigConditionInfo) =
        write(FirebaseProvider::remoteConfig) { it.replaceCondition(projectId, originalName, condition) }

    override suspend fun versions(projectId: String, pageToken: String?) =
        read(FirebaseProvider::remoteConfig) { it.fetchVersions(projectId, pageToken) }

    override suspend fun snapshot(projectId: String, version: RemoteConfigVersionInfo) =
        read(FirebaseProvider::remoteConfig) { it.fetchSnapshot(projectId, version) }

    override suspend fun activeUsers(projectId: String, days: Int) =
        read(FirebaseProvider::analytics) { it.fetchActiveUsers(projectId, days.toUInt()) }

    override suspend fun dashboard(projectId: String) = read(FirebaseProvider::analytics) { it.fetchDashboard(projectId) }

    override suspend fun summary(projectId: String, includesVersionStability: Boolean) =
        read(FirebaseProvider::analytics) { it.fetchSummary(projectId, includesVersionStability) }

    override suspend fun send(projectId: String, message: CloudMessage) =
        write(FirebaseProvider::messaging) { it.send(projectId, message) }

    override suspend fun deliveryData(projectId: String, androidAppId: String, pageToken: String?) =
        read(FirebaseProvider::messaging) { it.fetchDeliveryData(projectId, androidAppId, pageToken) }

    override suspend fun releases(firebaseAppId: String) = read(FirebaseProvider::appDistribution) { it.fetchReleases(firebaseAppId) }

    override fun close() = session.close()
}
