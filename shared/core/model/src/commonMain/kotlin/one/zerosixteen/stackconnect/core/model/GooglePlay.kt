package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlin.time.Instant

/**
 * A Google Play app in an account's app list, either returned by the Play Developer Reporting API or added
 * manually by package name. Phase 1 keeps Play apps out of `AppModel` / `SyncService` (plan D6): the whole list
 * is cached as one `[GooglePlayAppItem]` blob under `cacheKey(accountId:)`.
 */
@Serializable
data class GooglePlayAppItem(
    val id: String,
    val packageName: String,
    val title: String? = null,
    val isManuallyAdded: Boolean = false,
    val iconUrl: String? = null,
    /** Default `false`. Pinned to the top of the app list ("Favorites"), like `AppModel.isFavorite`. */
    val isFavorite: Boolean = false,
    /**
     * Default `false`. Hidden from the app list, the Home widgets and the background sync's release status /
     * reviews; listed under "Archived Apps" instead, like `AppModel.isArchived`.
     */
    val isArchived: Boolean = false,
)

/**
 * Store details of a Google Play app (Android Publisher `edits.details`): the default store-listing language and
 * the public contact details. Read-only.
 */
@Serializable
data class GooglePlayAppDetailsModel(
    val packageName: String,
    /** BCP-47 code of the default store listing (e.g. `en-US`). */
    val defaultLanguage: String? = null,
    val contactEmail: String? = null,
    val contactPhone: String? = null,
    val contactWebsite: String? = null,
)

/** Cached App Details section (`GooglePlayAppDetailsModel`). */
@Serializable
data class GooglePlayAppDetailsCache(
    val accountId: String,
    val packageName: String,
    val details: GooglePlayAppDetailsModel,
)

/** One localized Google Play store listing (Android Publisher `edits.listings`). Read-only. */
@Serializable
data class GooglePlayStoreListingModel(
    /** BCP-47 language code (e.g. `en-US`). */
    val language: String,
    val title: String? = null,
    val shortDescription: String? = null,
    val fullDescription: String? = null,
    /** Promo video URL (YouTube), when set. */
    val video: String? = null,
)

/** Cached Store Listings section. */
@Serializable
data class GooglePlayStoreListingsCache(
    val accountId: String,
    val packageName: String,
    val listings: List<GooglePlayStoreListingModel> = emptyList(),
)

/**
 * Raw Google Play release status, with unknown values (e.g. `statusUnspecified` or a future status) folded into
 * `UNKNOWN`.
 */
@Serializable(with = GooglePlayReleaseStatus.Serializer::class)
enum class GooglePlayReleaseStatus(override val raw: String) : RawValued {
    DRAFT("draft"),
    IN_PROGRESS("inProgress"),
    HALTED("halted"),
    COMPLETED("completed"),
    UNKNOWN("unknown"),
    ;

    internal object Serializer : RawEnumSerializer<GooglePlayReleaseStatus>("GooglePlayReleaseStatus", entries, UNKNOWN)

    companion object {
        fun fromRaw(raw: String?): GooglePlayReleaseStatus = Serializer.fromRaw(raw)
    }
}

/** A text in one language (e.g. release notes). */
@Serializable
data class GooglePlayLocalizedTextModel(
    /** BCP-47 language code. */
    val language: String,
    val text: String,
)

/** Countries a release is limited to (`countryTargeting`). */
@Serializable
data class GooglePlayCountryTargetingModel(
    /** ISO 3166-1 alpha-2 codes. */
    val countries: List<String> = emptyList(),
    /** Also serve countries Google adds later. */
    val includeRestOfWorld: Boolean = false,
)

/** One release on a Google Play track. */
@Serializable
data class GooglePlayReleaseModel(
    /** Release name as set in Play Console (often the version name). */
    val name: String? = null,
    val status: GooglePlayReleaseStatus,
    /** Version codes as decimal strings (Play's int64 values). */
    val versionCodes: List<String> = emptyList(),
    /** Staged-rollout fraction in `(0, 1)`, set only while a rollout is in progress or halted. */
    val userFraction: Double? = null,
    /** Localized "What's new" texts. */
    val releaseNotes: List<GooglePlayLocalizedTextModel> = emptyList(),
    /** In-app update priority, `0`–`5`; null when unset. */
    val inAppUpdatePriority: Int? = null,
    val countryTargeting: GooglePlayCountryTargetingModel? = null,
)

/** A Google Play release track with its releases (Android Publisher `edits.tracks`). Read-only. */
@Serializable
data class GooglePlayTrackModel(
    /** Raw track name: `production`, `beta`, `alpha`, `internal` or a custom closed-testing track name. */
    val track: String,
    val releases: List<GooglePlayReleaseModel> = emptyList(),
)

/** Cached Tracks & Releases section. */
@Serializable
data class GooglePlayTracksCache(
    val accountId: String,
    val packageName: String,
    val tracks: List<GooglePlayTrackModel> = emptyList(),
    val fetchedAt: Instant? = null,
)

/**
 * One release of a track as `tracks.releases.list` reports it (no edit, plan R1): its review / publishing state,
 * not its rollout. Obsolete releases are not listed by Google.
 */
@Serializable
data class GooglePlayReleaseSummaryModel(
    /** Raw track name (`production`, `beta`, `alpha`, `internal` or custom). */
    val track: String,
    val name: String? = null,
    val lifecycleState: GooglePlayReleaseLifecycleState,
    /** Version codes as decimal strings. */
    val versionCodes: List<String> = emptyList(),
)

/**
 * Cached release summaries of one app, every track it was asked for (`googleplay-
 * releases.{accountId}.{packageName}`). Written by the app list after each sync; edit-free, so it may refresh
 * automatically (plan R1).
 */
@Serializable
data class GooglePlayReleaseSummariesCache(
    val accountId: String,
    val packageName: String,
    val summaries: List<GooglePlayReleaseSummaryModel> = emptyList(),
    val fetchedAt: Instant? = null,
    /**
     * When every standard track was last asked (an automatic refresh may ask only the tracks known to hold a
     * release, see `GooglePlayReleaseSummariesRefresher`).
     */
    val tracksDiscoveredAt: Instant? = null,
)

/** One versionCode on one track. */
@Serializable
data class GooglePlayVersionCodeSighting(
    val versionCode: String,
    /** The release's name when first seen ("3.6.0 (2041)"). */
    val releaseName: String? = null,
    /** The refresh that first read it on the track. */
    val firstSeenAt: Instant,
    /** The app's previous refresh, when it was not there; null for a baseline. */
    val notSeenAt: Instant? = null,
    /** Already there at the first record: not a new build. */
    val isBaseline: Boolean = false,
)

/**
 * When each versionCode of one Google Play app first appeared on each track (`googleplay-versioncodes-
 * seen.{accountId}.{packageName}`). Google Play's tracks carry no timestamps , so Today's deliveries date a Play
 * build by the syncs around it: the versionCode was absent at `notSeenAt` (the app's previous check) and present
 * at `firstSeenAt`.
 */
@Serializable
data class GooglePlayVersionCodesSeenCache(
    val accountId: String,
    val packageName: String,
    /** The latest refresh that read this app's tracks. */
    val lastCheckedAt: Instant,
    /** Track → its sightings, newest first. */
    val tracks: Map<String, List<GooglePlayVersionCodeSighting>> = emptyMap(),
)

/** One release of a track, as far as its rollout goes. */
@Serializable
data class GooglePlayRolloutRelease(
    val track: String,
    val versionCodes: List<String> = emptyList(),
    val name: String? = null,
    val status: GooglePlayReleaseStatus,
    /** Staged-rollout fraction in `(0, 1)` while in progress or halted. */
    val userFraction: Double? = null,
)

/**
 * The staged rollouts of one Google Play app as the background sync last read them (`googleplay-rollout-
 * snapshot.{accountId}.{packageName}`), the baseline of the next read's rollout alerts. Written only while the
 * account's "Release and rollout alerts" is ON; removed when it is turned off and by `AccountCascadeDeleter`
 * with the account.
 */
@Serializable
data class GooglePlayRolloutSnapshot(
    val accountId: String,
    val packageName: String,
    /** When the tracks were read. */
    val checkedAt: Instant,
    /**
     * The published releases of the release summaries at that read: a new one (maybe a new staged rollout) asks
     * for a read again.
     */
    val publishedReleaseIds: List<String> = emptyList(),
    val releases: List<GooglePlayRolloutRelease> = emptyList(),
)

/**
 * One user's access to one app (`developers.users.grants`): app-level permissions as raw Google strings
 * (`CAN_REPLY_TO_REVIEWS`, …), kept verbatim so a permission the app doesn't know survives a save.
 */
@Serializable
data class GooglePlayGrantModel(
    val packageName: String,
    val appLevelPermissions: List<String> = emptyList(),
)

/**
 * A user of a Google Play developer account (`developers.users`). Google exposes no first / last name:
 * `displayName` is derived from the e-mail for accepted users, and invitations show the address itself.
 */
@Serializable
data class GooglePlayUserModel(
    val email: String,
    /** Resource name (`developers/{id}/users/{email}`). */
    val resourceName: String? = null,
    /** Raw `accessState`; read through `accessState`. */
    val accessStateRaw: String? = null,
    /** When the user's access ends, null for never. */
    val expirationTime: Instant? = null,
    val developerAccountPermissions: List<String> = emptyList(),
    val grants: List<GooglePlayGrantModel> = emptyList(),
    /** Google left out permissions the caller can't see (it doesn't manage every app). */
    val partial: Boolean = false,
)

/**
 * The account's users, cached for offline-first display (`googleplay-users.{accountId}`). It holds e-mail
 * addresses.
 */
@Serializable
data class GooglePlayUsersCache(
    val accountId: String,
    val users: List<GooglePlayUserModel> = emptyList(),
    val fetchedAt: Instant,
)

/**
 * A per-account pause of the automatic release-summary refreshes after Google answered with a quota or rate
 * limit (`googleplay-quota.{accountId}`). Removed by `AccountCascadeDeleter` with the account.
 */
@Serializable
data class GooglePlayQuotaCooldown(
    val accountId: String,
    /** No automatic refresh before this date. */
    val until: Instant,
    /** When the quota was hit. */
    val recordedAt: Instant,
    /** The core's message of the hit, for the log and a future report. */
    val message: String? = null,
)

/**
 * Where the lightweight (background) sync resumes reading reviews for one Play account (plan H5). Stored under
 * `storageId(accountId:)`, removed with the account.
 */
@Serializable
data class GooglePlayReviewRotation(
    val accountId: String,
    /** Index (in package-name order) of the first app the next run reads. */
    val nextIndex: Int,
)

/**
 * Review / publishing state of a release (`tracks.releases.list`). A raw value this version does not know is
 * kept in [Unknown] and written back as it came.
 */
@Serializable(with = GooglePlayReleaseLifecycleState.Serializer::class)
sealed interface GooglePlayReleaseLifecycleState {
    val raw: String?

    data object Draft : GooglePlayReleaseLifecycleState {
        override val raw = PREFIX + "DRAFT"
    }

    data object NotSentForReview : GooglePlayReleaseLifecycleState {
        override val raw = PREFIX + "NOT_SENT_FOR_REVIEW"
    }

    data object InReview : GooglePlayReleaseLifecycleState {
        override val raw = PREFIX + "IN_REVIEW"
    }

    data object ApprovedNotPublished : GooglePlayReleaseLifecycleState {
        override val raw = PREFIX + "APPROVED_NOT_PUBLISHED"
    }

    data object NotApproved : GooglePlayReleaseLifecycleState {
        override val raw = PREFIX + "NOT_APPROVED"
    }

    data object Published : GooglePlayReleaseLifecycleState {
        override val raw = PREFIX + "PUBLISHED"
    }

    data class Unknown(override val raw: String?) : GooglePlayReleaseLifecycleState

    companion object {
        private const val PREFIX = "RELEASE_LIFECYCLE_STATE_"
        private val known by lazy {
            listOf(Draft, NotSentForReview, InReview, ApprovedNotPublished, NotApproved, Published)
        }

        fun fromRaw(raw: String?): GooglePlayReleaseLifecycleState = known.firstOrNull { it.raw == raw } ?: Unknown(raw)
    }

    object Serializer : KSerializer<GooglePlayReleaseLifecycleState> {
        override val descriptor =
            PrimitiveSerialDescriptor("one.zerosixteen.stackconnect.GooglePlayReleaseLifecycleState", PrimitiveKind.STRING)

        override fun serialize(encoder: Encoder, value: GooglePlayReleaseLifecycleState) =
            encoder.encodeString(value.raw.orEmpty())

        override fun deserialize(decoder: Decoder): GooglePlayReleaseLifecycleState =
            fromRaw(decoder.decodeString().ifEmpty { null })
    }
}

/** A track by kind. Custom closed-testing tracks keep the name the user gave them. */
sealed interface GooglePlayTrackKind {
    data object Production : GooglePlayTrackKind

    data object OpenTesting : GooglePlayTrackKind

    data object ClosedTesting : GooglePlayTrackKind

    data object InternalTesting : GooglePlayTrackKind

    data class Custom(val name: String) : GooglePlayTrackKind

    companion object {
        fun of(track: String): GooglePlayTrackKind = when (track.lowercase()) {
            "production" -> Production
            "beta" -> OpenTesting
            "alpha" -> ClosedTesting
            "internal" -> InternalTesting
            else -> Custom(track)
        }
    }
}
