package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.AnalyticsActiveUsersInfo
import io.github.r1b2ns.stackcore.AnalyticsDashboardInfo
import io.github.r1b2ns.stackcore.AnalyticsPropertyInfo
import io.github.r1b2ns.stackcore.AnalyticsSummaryInfo
import io.github.r1b2ns.stackcore.AppDistributionReleaseInfo
import io.github.r1b2ns.stackcore.AppDistributionReleases
import io.github.r1b2ns.stackcore.CloudMessage
import io.github.r1b2ns.stackcore.CloudMessageDeliveryPage
import io.github.r1b2ns.stackcore.CloudMessaging
import io.github.r1b2ns.stackcore.FirebaseAppConfigFile
import io.github.r1b2ns.stackcore.FirebaseAppKind
import io.github.r1b2ns.stackcore.FirebaseApps
import io.github.r1b2ns.stackcore.FirebaseAppsResult
import io.github.r1b2ns.stackcore.FirebasePlatformApp
import io.github.r1b2ns.stackcore.FirebaseProjectInfo
import io.github.r1b2ns.stackcore.FirebaseProjects
import io.github.r1b2ns.stackcore.FirebaseProvider
import io.github.r1b2ns.stackcore.GoogleAnalyticsReports
import io.github.r1b2ns.stackcore.GoogleApiException
import io.github.r1b2ns.stackcore.GooglePubSub
import io.github.r1b2ns.stackcore.GoogleRefusalReason
import io.github.r1b2ns.stackcore.NewFirebaseApp
import io.github.r1b2ns.stackcore.NoHandle
import io.github.r1b2ns.stackcore.RemoteConfigAuthor
import io.github.r1b2ns.stackcore.RemoteConfigConditionInfo
import io.github.r1b2ns.stackcore.RemoteConfigOrigin
import io.github.r1b2ns.stackcore.RemoteConfigRevision
import io.github.r1b2ns.stackcore.RemoteConfigSnapshotInfo
import io.github.r1b2ns.stackcore.RemoteConfigTemplateInfo
import io.github.r1b2ns.stackcore.RemoteConfigTemplates
import io.github.r1b2ns.stackcore.RemoteConfigVersionInfo
import io.github.r1b2ns.stackcore.RemoteConfigVersionPage
import one.zerosixteen.stackconnect.core.fakedata.FakeFirebaseApp
import one.zerosixteen.stackconnect.core.fakedata.FakeFirebaseProject
import io.github.r1b2ns.stackcore.FirebaseProjectState as ProjectLifecycle

/** Firebase in memory. */
internal class FakeFirebaseProvider(private val account: FakeStore<FirebaseState>, private val clientEmail: String) :
    FirebaseProvider(NoHandle) {
    override fun close() = Unit

    override suspend fun validate() = Unit

    override fun projects() = FakeProjects(account)

    override fun apps() = FakeFirebaseApps(account)

    override fun remoteConfig() = FakeRemoteConfig(account, clientEmail)

    override fun analytics() = FakeAnalyticsReports(account)

    override fun messaging() = FakeMessaging(account)

    override fun appDistribution() = FakeAppDistribution(account)
}

internal class FakeProjects(private val account: FakeStore<FirebaseState>) : FirebaseProjects(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchProjects(): List<FirebaseProjectInfo> =
        account.use { projects.map { it.project.record() }.sortedBy { it.displayName } }

    override suspend fun fetchProject(projectId: String): FirebaseProjectInfo = account.use { project(projectId).record() }

    override suspend fun fetchAnalyticsProperty(projectId: String): AnalyticsPropertyInfo? =
        account.use { analyticsOf(projectId).property() }

    private fun FakeFirebaseProject.record() = FirebaseProjectInfo(
        projectId = projectId,
        projectNumber = projectNumber,
        displayName = displayName,
        state = ProjectLifecycle.ACTIVE,
        hostingSite = projectId,
        realtimeDatabaseInstance = "$projectId-default-rtdb",
        storageBucket = "$projectId.appspot.example",
        locationId = locationId,
    )
}

private fun FirebaseState.analyticsOf(projectId: String): FakeAnalytics {
    val project = project(projectId)
    if (deniesAnalytics) throw refusal(GoogleRefusalReason.PERMISSION_DENIED, "The caller does not have permission")
    return FakeAnalytics(project, clock)
}

internal class FakeFirebaseApps(private val account: FakeStore<FirebaseState>) : FirebaseApps(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchApps(projectId: String): FirebaseAppsResult = account.use {
        FirebaseAppsResult(
            project(projectId).apps.map { app ->
                FirebasePlatformApp(app.appId, FirebaseAppKind.valueOf(app.platform.name), app.displayName, app.identifier, app.appStoreId)
            },
            failures = emptyList(),
        )
    }

    override suspend fun createApp(projectId: String, app: NewFirebaseApp) = change(projectId) { project ->
        val suffix = fakeId("app").takeLast(8).repeat(2)
        val created = when (app) {
            is NewFirebaseApp.Ios -> newApp(FakeFirebaseApp.Platform.IOS, app.displayName, app.bundleId, app.appStoreId)
            is NewFirebaseApp.Android -> newApp(FakeFirebaseApp.Platform.ANDROID, app.displayName, app.packageName)
            is NewFirebaseApp.Web -> newApp(FakeFirebaseApp.Platform.WEB, app.displayName, identifier = null)
        }
        val id = "1:${project.projectNumber}:${created.platform.name.lowercase()}:$suffix"
        project.copy(apps = project.apps + created.copy(appId = id))
    }

    private fun newApp(platform: FakeFirebaseApp.Platform, name: String?, identifier: String?, appStoreId: String? = null) =
        FakeFirebaseApp("", platform, name ?: identifier ?: "New app", identifier, appStoreId)

    override suspend fun fetchConfig(projectId: String, kind: FirebaseAppKind, appId: String): FirebaseAppConfigFile =
        account.use { FirebaseConfigFiles(project(projectId), appOf(projectId, appId)).file() }

    override suspend fun removeApp(projectId: String, kind: FirebaseAppKind, appId: String) = change(projectId) { project ->
        appOf(projectId, appId)
        project.copy(apps = project.apps.filterNot { it.appId == appId })
    }

    override suspend fun updateDisplayName(projectId: String, kind: FirebaseAppKind, appId: String, displayName: String) =
        change(projectId) { project ->
            appOf(projectId, appId)
            project.copy(apps = project.apps.map { if (it.appId == appId) it.copy(displayName = displayName) else it })
        }

    private fun change(projectId: String, change: FirebaseState.(FakeFirebaseProject) -> FakeFirebaseProject) = account.use {
        val state = state(projectId)
        state.project = change(state.project)
    }
}

internal class FakeRemoteConfig(private val account: FakeStore<FirebaseState>, private val clientEmail: String) :
    RemoteConfigTemplates(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchTemplate(projectId: String): RemoteConfigRevision = account.use { revision(projectId) }

    override suspend fun fetchVersions(projectId: String, pageToken: String?): RemoteConfigVersionPage = account.use {
        val (page, next) = state(projectId).versions.map { it.info }.page(PAGE_SIZE, pageToken)
        RemoteConfigVersionPage(page, next)
    }

    override suspend fun fetchSnapshot(projectId: String, version: RemoteConfigVersionInfo): RemoteConfigSnapshotInfo = account.use {
        val stored = state(projectId).versions.firstOrNull { it.info.number == version.number }
        val template = stored?.template ?: throw GoogleApiException.VersionExpired(version.number)
        RemoteConfigSnapshotInfo(stored.info, template.copy(version = stored.info), template.toJsonText())
    }

    override suspend fun validate(projectId: String, template: RemoteConfigTemplateInfo, etag: String?) =
        account.use { check(projectId, template, etag) }

    override suspend fun publish(projectId: String, template: RemoteConfigTemplateInfo, etag: String?): RemoteConfigRevision = account.use {
        check(projectId, template, etag)
        val state = state(projectId)
        val names = template.conditions.map { it.name }
        val stored = template.copy(
            parameters = template.parameters.map { it.copy(conditionalValues = it.conditionalValues.filterKeys(names::contains)) },
            version = null,
        )
        val info = RemoteConfigVersionInfo(
            number = (
                state.versions
                    .first()
                    .info.number
                    .toInt() + 1
            ).toString(),
            updateTime = account.now.iso,
            author = RemoteConfigAuthor.ServiceAccount(clientEmail),
            origin = RemoteConfigOrigin.RestApi,
            isForced = false,
            isRollback = false,
            rollbackSource = null,
            note = null,
            isLegacy = false,
            isFirst = false,
        )
        state.versions = listOf(FakeConfigVersion(info, stored)) + state.versions
        revision(projectId)
    }

    override suspend fun appendCondition(projectId: String, condition: RemoteConfigConditionInfo): RemoteConfigRevision {
        val (template, etag) = fetchTemplate(projectId)
        return publish(projectId, template.copy(conditions = template.conditions + condition), etag)
    }

    /** A new name follows into the values of the parameters. */
    override suspend fun replaceCondition(
        projectId: String,
        originalName: String,
        condition: RemoteConfigConditionInfo,
    ): RemoteConfigRevision {
        val (template, etag) = fetchTemplate(projectId)
        if (template.conditions.none { it.name == originalName }) throw GoogleApiException.ConditionNotFound(originalName)
        val changed = template.copy(
            conditions = template.conditions.map { if (it.name == originalName) condition else it },
            parameters = template.parameters.map { parameter ->
                val values = parameter.conditionalValues.mapKeys { (name, _) -> if (name == originalName) condition.name else name }
                parameter.copy(conditionalValues = values)
            },
        )
        return publish(projectId, changed, etag)
    }

    private fun FirebaseState.check(projectId: String, template: RemoteConfigTemplateInfo, etag: String?) {
        if (etag == null || etag == "*") throw GoogleApiException.MissingEtag()
        val names = template.conditions.map { it.name }
        val error = names.firstOrNull { name -> names.count { it == name } > 1 }?.let(GoogleApiException::DuplicateName)
            ?: refusal(GoogleRefusalReason.CONFLICT, "The template was changed since it was read").takeIf { etag != revision(projectId).etag }
        error?.let { throw it }
    }

    private fun FirebaseState.revision(projectId: String): RemoteConfigRevision {
        val latest = state(projectId).versions.first()
        val template = checkNotNull(latest.template) { "The latest version always has its content" }
        return RemoteConfigRevision(template.copy(version = latest.info), "etag-$projectId-${latest.info.number}")
    }

    private companion object {
        const val PAGE_SIZE = 50u
    }
}

internal class FakeAnalyticsReports(private val account: FakeStore<FirebaseState>) : GoogleAnalyticsReports(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchActiveUsers(projectId: String, days: UInt): AnalyticsActiveUsersInfo =
        account.use { analyticsOf(projectId).activeUsers(days.toInt()) }

    override suspend fun fetchDashboard(projectId: String): AnalyticsDashboardInfo = account.use { analyticsOf(projectId).dashboard() }

    override suspend fun fetchSummary(projectId: String, includeVersionStability: Boolean): AnalyticsSummaryInfo = account.use {
        with(analyticsOf(projectId)) {
            val stability = if (includeVersionStability) versionStability() else null
            AnalyticsSummaryInfo(activeUsers(days = 31), realtime(), crashFreeRate(), stability)
        }
    }
}

internal class FakeMessaging(private val account: FakeStore<FirebaseState>) : CloudMessaging(NoHandle) {
    override fun close() = Unit

    override suspend fun send(projectId: String, message: CloudMessage): String = account.use {
        project(projectId)
        "projects/$projectId/messages/0:${account.now.toEpochMilliseconds()}%${fakeId("message").takeLast(8)}"
    }

    override suspend fun fetchDeliveryData(projectId: String, androidAppId: String, pageToken: String?): CloudMessageDeliveryPage =
        account.use { CloudMessageDeliveryPage(FakeAnalytics(project(projectId), clock).deliveries(androidAppId), nextPageToken = null) }
}

internal class FakeAppDistribution(private val account: FakeStore<FirebaseState>) : AppDistributionReleases(NoHandle) {
    override fun close() = Unit

    /** A build every other day. The web has none. */
    override suspend fun fetchReleases(firebaseAppId: String): List<AppDistributionReleaseInfo> = account.use {
        val project = projects.map { it.project }.firstOrNull { it.projectNumber == firebaseAppId.split(":").getOrNull(1) }
            ?: throw GoogleApiException.InvalidArgument("\"$firebaseAppId\" is not a Firebase app id")
        val app = appOf(project.projectId, firebaseAppId)
        if (app.platform == FakeFirebaseApp.Platform.WEB) return@use emptyList()
        List(RELEASES) { index ->
            AppDistributionReleaseInfo(
                id = "${firebaseAppId.takeLast(6)}-r${RELEASES - index}",
                displayVersion = "4.3.0",
                buildVersion = (4310 - index).toString(),
                createTime = clock.daysAgo(0.3 + index * 2).iso,
                consoleUrl = "https://console.firebase.example/project/${project.projectId}/appdistribution",
            )
        }
    }

    private companion object {
        const val RELEASES = 5
    }
}

/** Every change goes through and nothing is kept: the demo never sends to Pub/Sub. */
internal class FakePubSub : GooglePubSub(NoHandle) {
    override fun close() = Unit

    override suspend fun createTopic(projectId: String, topicId: String): Boolean = true

    override suspend fun grantPlayPublisher(projectId: String, topicId: String) = Unit

    override suspend fun upsertPushSubscription(projectId: String, subscriptionId: String, topicId: String, pushEndpoint: String) = Unit

    override suspend fun deleteSubscription(projectId: String, subscriptionId: String) = Unit
}
