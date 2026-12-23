package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.deliveries.Delivery
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AppModel
import one.zerosixteen.stackconnect.core.model.AppStoreDownloadsResult
import one.zerosixteen.stackconnect.core.model.AppleSigningAssetsSnapshot
import one.zerosixteen.stackconnect.core.model.CodeHostRepositorySnapshot
import one.zerosixteen.stackconnect.core.model.CodeHostUser
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.FirebaseMetrics
import one.zerosixteen.stackconnect.core.model.FirebaseVersionStability
import one.zerosixteen.stackconnect.core.model.GooglePlayAppItem
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseSummaryModel
import one.zerosixteen.stackconnect.core.model.GooglePlayTracksCache
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.RemoteConfigSummary
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.TestFlightSummary
import one.zerosixteen.stackconnect.core.model.canView
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import kotlin.time.Instant

/**
 * A Google Play app with its releases.
 *
 * @param tracks as fresh as the last time the user opened them: reading them opens an edit
 */
data class PlayAppReleases(
    val accountId: String,
    val app: GooglePlayAppItem,
    val summaries: List<GooglePlayReleaseSummaryModel>? = null,
    val tracks: GooglePlayTracksCache? = null,
)

/** A Firebase project the user can choose, with the last numbers read of it. */
data class FirebaseProjectNumbers(
    val accountId: String,
    val projectId: String,
    val name: String,
    val accountName: String,
    val metrics: FirebaseMetrics? = null,
    val versionStability: FirebaseVersionStability? = null,
    val needsAccess: Boolean = false,
    /** The App Store apps with a bundle id that is registered in it. */
    val appStoreIds: Set<String> = emptySet(),
    val playPackages: Set<String> = emptySet(),
    val remoteConfig: RemoteConfigSummary? = null,
) {
    /** The store apps of a platform of Google Analytics; none for the web. */
    internal fun appIds(platform: String): Set<String> = when (NowPlatform.of(platform)) {
        NowPlatform.ANDROID -> playPackages
        null -> emptySet()
        else -> appStoreIds
    }
}

/** What was last asked about an App Store app besides its sync. */
data class AppServices(
    val testFlight: TestFlightSummary? = null,
    val downloads: AppStoreDownloadsResult? = null,
    val downloadsReadAt: Instant? = null,
)

/**
 * Everything Now draws, as stored. It is read once and every card, row and widget is built from it, so they agree and
 * nothing is read twice. Only what belongs to a known account and is not archived is in it.
 */
data class NowData(
    val now: Instant,
    /** By id, in the order they were added. */
    val accounts: Map<String, AccountModel> = emptyMap(),
    val issues: Map<String, AccountIssue> = emptyMap(),
    val apps: List<AppModel> = emptyList(),
    /** By version id. */
    val phasedReleases: Map<String, PhasedReleaseModel> = emptyMap(),
    /** By account id and app id. */
    val services: Map<Pair<String, String>, AppServices> = emptyMap(),
    val playApps: List<PlayAppReleases> = emptyList(),
    /** Of both stores, the newest first. */
    val reviews: List<ReviewEntry> = emptyList(),
    /** By account, then repository. */
    val repositories: List<CodeHostRepositorySnapshot> = emptyList(),
    /** Who the token of each account belongs to. */
    val codeUsers: Map<String, CodeHostUser> = emptyMap(),
    val signing: List<AppleSigningAssetsSnapshot> = emptyList(),
    /** By name. */
    val firebaseProjects: List<FirebaseProjectNumbers> = emptyList(),
    val projects: List<StackProject> = emptyList(),
    val deliveries: List<Delivery> = emptyList(),
    /** A failed delivery the user opened goes to the activity. */
    val seenCardIds: Set<String> = emptySet(),
) {
    internal fun canView(accountId: String, resource: AccountRuleResource): Boolean = accounts[accountId]?.canView(resource) == true
}

/** The reviews of the apps that are known, the newest first. [reviews] come with the account they were read with. */
internal fun reviewEntries(
    reviews: List<Pair<String, CustomerReviewModel>>,
    apps: List<AppModel>,
    playApps: List<PlayAppReleases>,
    accounts: Map<String, AccountModel>,
): List<ReviewEntry> {
    val appStore = apps.associateBy { it.accountId to it.id }
    val play = playApps.associateBy { it.accountId to it.app.packageName }
    return reviews
        .filter { (accountId, _) -> accounts[accountId]?.canView(AccountRuleResource.REVIEW) == true }
        .mapNotNull { (accountId, review) ->
            val appId = review.appId ?: return@mapNotNull null
            val app = appStore[accountId to appId]
            val playApp = play[accountId to appId]?.app
            when {
                app != null -> {
                    ReviewEntry(review, ProviderType.APPLE, accountId, appId, app.name, app.iconUrl, NowPlatform.of(app.platform))
                }

                playApp != null -> {
                    val (name, icon) = playApp.displayName to playApp.iconUrl
                    ReviewEntry(review, ProviderType.GOOGLE_PLAY, accountId, appId, name, icon, NowPlatform.ANDROID)
                }

                else -> {
                    null
                }
            }
        }
        // The same app through two accounts.
        .distinctBy { it.id }
        .sortedWith(compareByDescending<ReviewEntry> { it.review.createdDate ?: Instant.DISTANT_PAST }.thenBy { it.id })
}
