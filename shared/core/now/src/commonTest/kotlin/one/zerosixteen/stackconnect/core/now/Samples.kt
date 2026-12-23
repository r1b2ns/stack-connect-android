package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.AppPlatformVersion
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostRepositorySnapshot
import one.zerosixteen.stackconnect.core.model.CodePipelineConclusion
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.withMissingRules
import java.time.ZoneOffset
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

internal val now = Instant.parse("2026-01-15T12:00:00Z")
internal const val APPLE = "apple"
internal const val GITHUB = "github"

internal fun account(id: String, provider: ProviderType) = AccountModel(id, name = "Team $id", provider, createdAt = now).withMissingRules()

internal val accounts = listOf(
    account(APPLE, ProviderType.APPLE),
    account("play", ProviderType.GOOGLE_PLAY),
    account("firebase", ProviderType.FIREBASE),
    account(GITHUB, ProviderType.GITHUB),
).associateBy { it.id }

internal fun app(state: AppStoreState, id: String = "1", version: String = "2.0.0", accountId: String = APPLE) = AppModel(
    id = id,
    name = "Contoso $id",
    bundleId = "com.contoso.app$id",
    platform = "IOS",
    accountId = accountId,
    lastModifiedDate = now - 2.hours,
    platformVersions = listOf(AppPlatformVersion("IOS", state, version, id = "version-$id")),
)

internal fun review(id: String, rating: Int, age: kotlin.time.Duration = 1.hours, reply: String? = null) = ReviewEntry(
    review = CustomerReviewModel(id, rating, title = "Title", createdDate = now - age, responseBody = reply, appId = "1"),
    provider = ProviderType.APPLE,
    accountId = APPLE,
    appId = "1",
    appName = "Contoso 1",
    iconUrl = null,
    platform = NowPlatform.IOS,
)

internal fun repository(name: String = "contoso/app") = CodeRepository(
    host = CodeHostKind.GITHUB,
    externalId = name,
    fullPath = name,
    name = name.substringAfter('/'),
    defaultBranch = "main",
    visibility = CodeRepositoryVisibility.PRIVATE,
)

internal fun run(
    id: String,
    conclusion: CodePipelineConclusion? = null,
    workflow: String = "Build",
    branch: String = "main",
    minutesAgo: Int = 30,
) = CodePipelineRun(
    id = id,
    name = workflow,
    branch = branch,
    state = if (conclusion == null) CodePipelineState.RUNNING else CodePipelineState.COMPLETED,
    conclusion = conclusion,
    rawStatus = "",
    startedAt = now - (minutesAgo + 5).minutes,
    finishedAt = if (conclusion == null) null else now - minutesAgo.minutes,
    workflowId = workflow,
)

internal fun snapshot(vararg runs: CodePipelineRun, accountId: String = GITHUB, repository: CodeRepository = repository()) =
    CodeHostRepositorySnapshot(accountId, repository, runs.toList(), fetchedAt = now)

internal fun feed(data: NowData, readState: NowReadState = NowReadState(), sync: NowSyncState = NowSyncState()) =
    NowFeed.of(data, readState, sync, ZoneOffset.UTC)
