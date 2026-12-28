package one.zerosixteen.stackconnect.core.providers

import io.github.r1b2ns.stackcore.AccessTokenProvider
import io.github.r1b2ns.stackcore.AppInfo
import io.github.r1b2ns.stackcore.AppMetadata
import io.github.r1b2ns.stackcore.AppStoreVersions
import io.github.r1b2ns.stackcore.CodeHostKind
import io.github.r1b2ns.stackcore.CodeHostProvider
import io.github.r1b2ns.stackcore.CommitOptions
import io.github.r1b2ns.stackcore.CredentialStore
import io.github.r1b2ns.stackcore.CustomerReview
import io.github.r1b2ns.stackcore.CustomerReviewsPage
import io.github.r1b2ns.stackcore.FirebaseProvider
import io.github.r1b2ns.stackcore.GooglePubSub
import io.github.r1b2ns.stackcore.NoHandle
import io.github.r1b2ns.stackcore.OfferCodes
import io.github.r1b2ns.stackcore.Provider
import io.github.r1b2ns.stackcore.ReleaseChange
import io.github.r1b2ns.stackcore.ReleaseSummaryInfo
import io.github.r1b2ns.stackcore.ReviewResponse
import io.github.r1b2ns.stackcore.Reviews
import io.github.r1b2ns.stackcore.ServiceKind
import io.github.r1b2ns.stackcore.SessionStore
import io.github.r1b2ns.stackcore.StackException
import io.github.r1b2ns.stackcore.TrackInfo
import io.github.r1b2ns.stackcore.TrackReleaseInfo
import io.github.r1b2ns.stackcore.Tracks

/** A provider of the core that answers what a test tells it to. */
internal class ScriptedProvider(private val kind: ServiceKind = ServiceKind.APP_STORE_CONNECT) : Provider(NoHandle) {
    var failure: Exception? = null
    val calls = mutableListOf<String>()
    var tokens: AccessTokenProvider? = null

    private suspend fun answer(call: String) {
        tokens?.accessToken("login")
        calls += call
        failure?.let { throw it }
    }

    override fun kind() = kind

    override suspend fun validate() = answer("validate")

    override suspend fun fetchApps(): List<AppInfo> {
        answer("apps")
        return listOf(AppInfo("1", "Skylight", "com.example.skylight", "IOS"))
    }

    override fun reviews(): Reviews? = object : Reviews(NoHandle) {
        override suspend fun fetchCustomerReviewsPage(
            appId: String,
            sort: String,
            filterRating: List<String>,
            limit: UInt,
            pageToken: String?,
        ): CustomerReviewsPage {
            answer("reviews $sort $filterRating $limit $pageToken")
            val response = ReviewResponse("r1", "Thanks", "PUBLISHED", "2026-01-02T03:04:05-07:00")
            val review = CustomerReview("1", 5, "Great", null, "Dana", "2026-01-01T00:00:00Z", "BRA", response)
            return CustomerReviewsPage(listOf(review), "next")
        }

        override fun close() = Unit
    }

    override fun tracks(): Tracks? = if (kind != ServiceKind.GOOGLE_PLAY) null else scriptedTracks

    private val scriptedTracks = object : Tracks(NoHandle) {
        override suspend fun fetchReleaseSummaries(appId: String, track: String): List<ReleaseSummaryInfo> {
            answer("summaries $track")
            return listOf(ReleaseSummaryInfo(track, "1.0", "RELEASE_LIFECYCLE_STATE_IN_REVIEW", listOf("10")))
        }

        override suspend fun applyReleaseChange(appId: String, track: String, change: ReleaseChange, options: CommitOptions): TrackInfo {
            answer("change $track $change")
            val release = TrackReleaseInfo("1.0", "inProgress", listOf("10"), 0.5, emptyList(), null, null)
            return TrackInfo(track, listOf(release))
        }

        override fun close() = Unit
    }

    var versions: AppStoreVersions? = null

    override fun appStoreVersions() = versions

    var metadata: AppMetadata? = null

    override fun appMetadata() = metadata

    /** Without it the account has no capability `offerCodes`. */
    var offerCodes: OfferCodes? = null

    override fun offerCodes() = offerCodes

    override fun betaFeedback() = null

    override fun close() {
        calls += "close"
    }
}

/** Hands out [provider] and remembers how it was asked. */
internal class ScriptedConnector(val provider: ScriptedProvider) : CoreConnector {
    val connections = mutableListOf<String>()
    var credentials: CredentialStore? = null

    override fun connect(kind: ServiceKind, accountId: String, credentials: CredentialStore): Provider {
        connections += "$kind $accountId"
        this.credentials = credentials
        return provider
    }

    override fun connectWithAccessToken(
        kind: ServiceKind,
        accountId: String,
        tokens: AccessTokenProvider,
    ): Provider {
        connections += "$kind token $accountId"
        provider.tokens = tokens
        return provider
    }

    override fun connectWithAppleSession(appleId: String, teamId: ULong, sessions: SessionStore): Provider {
        connections += "session $appleId $teamId"
        return provider
    }

    override fun connectFirebase(accountId: String, credentials: CredentialStore): FirebaseProvider = error("Not scripted")

    override fun connectFirebaseWithAccessToken(
        accountId: String,
        tokens: AccessTokenProvider,
    ): FirebaseProvider = error("Not scripted")

    override fun connectPubSub(accountId: String, credentials: CredentialStore): GooglePubSub = error("Not scripted")

    /** `null` until the core can connect to the host. */
    var codeHost: CodeHostProvider? = null

    override fun connectCodeHost(host: CodeHostKind, accountId: String, credentials: CredentialStore): CodeHostProvider {
        connections += "$host $accountId"
        this.credentials = credentials
        return codeHost ?: throw StackException.Unsupported("this code host cannot be connected yet")
    }
}
