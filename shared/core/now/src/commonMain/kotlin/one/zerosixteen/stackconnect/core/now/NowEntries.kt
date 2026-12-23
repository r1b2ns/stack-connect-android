package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.CustomerReviewModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseKey
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseLifecycleState
import one.zerosixteen.stackconnect.core.model.ProviderType
import kotlin.time.Instant

/** In the order the lists group them. */
enum class NowPlatform {
    IOS,
    MAC_OS,
    TV_OS,
    VISION_OS,
    ANDROID,
    ;

    companion object {
        /** Reads the names of App Store Connect and of Google Analytics. */
        fun of(raw: String?): NowPlatform? = when (raw?.uppercase()?.filter(Char::isLetter)) {
            "IOS" -> IOS
            "MACOS" -> MAC_OS
            "TVOS" -> TV_OS
            "VISIONOS" -> VISION_OS
            "ANDROID" -> ANDROID
            else -> null
        }
    }
}

sealed interface ReleaseStatus {
    data class AppStore(val state: AppStoreState) : ReleaseStatus

    data class Play(val track: String, val state: GooglePlayReleaseLifecycleState) : ReleaseStatus

    data class Rollout(val track: String, val fraction: Double, val isHalted: Boolean) : ReleaseStatus
}

sealed interface ReleaseProgress {
    data class Phased(val day: Int, val isPaused: Boolean) : ReleaseProgress {
        companion object {
            const val DAYS = 7
        }
    }

    /** @param asOf when the app last read it: a background sync cannot */
    data class Rollout(val fraction: Double, val isHalted: Boolean, val asOf: Instant?) : ReleaseProgress
}

/** One version of one app that is with a store or on its way out, of either store. */
data class ReleaseEntry(
    val id: String,
    val provider: ProviderType,
    val accountId: String,
    /** The id at App Store Connect, or the package name. */
    val appId: String,
    val name: String,
    val iconUrl: String?,
    val platform: NowPlatform?,
    val status: ReleaseStatus,
    val version: String?,
    val progress: ReleaseProgress? = null,
    /** `null` on Google Play, which gives no dates. */
    val changedAt: Instant? = null,
    /** At App Store Connect. */
    val versionId: String? = null,
    /** On Google Play. */
    val releaseKey: GooglePlayReleaseKey? = null,
) {
    val isRejected: Boolean
        get() = when (status) {
            is ReleaseStatus.AppStore -> status.state in rejectedStates
            is ReleaseStatus.Play -> status.state == GooglePlayReleaseLifecycleState.NotApproved
            is ReleaseStatus.Rollout -> false
        }

    private companion object {
        val rejectedStates = setOf(AppStoreState.REJECTED, AppStoreState.METADATA_REJECTED, AppStoreState.INVALID_BINARY)
    }
}

/** A review of either store with the app it is about. */
data class ReviewEntry(
    val review: CustomerReviewModel,
    val provider: ProviderType,
    val accountId: String,
    val appId: String,
    val appName: String,
    val iconUrl: String?,
    val platform: NowPlatform?,
) {
    val id: String get() = "${provider.raw}.$appId.${review.id}"

    val hasReply: Boolean get() = !review.responseBody.isNullOrEmpty()

    val isLow: Boolean get() = review.rating in 1..2
}
