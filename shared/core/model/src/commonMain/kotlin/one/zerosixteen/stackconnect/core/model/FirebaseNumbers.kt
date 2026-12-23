package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** The last numbers read of one Firebase project, for Now and the widgets. */
@Serializable
data class FirebaseNumbers(
    val accountId: String,
    val projectId: String,
    /** `null` until they were read once. */
    val metrics: FirebaseMetrics? = null,
    /** The sign-in does not allow reading them: only the Analytics dashboard can ask for it. */
    val needsAccess: Boolean = false,
    val versionStability: FirebaseVersionStability? = null,
)

/** Each part is empty when its report failed. */
@Serializable
data class FirebaseMetrics(
    val updatedAt: Instant,
    /** In the last 30 minutes. */
    val realtimeTotal: Long? = null,
    /** The oldest minute first. */
    val realtimePerMinute: List<Long> = emptyList(),
    val daily: Long? = null,
    val weekly: Long? = null,
    val monthly: Long? = null,
    /** The oldest day first, at most 30. */
    val dailySeries: List<Long> = emptyList(),
    /** From 0 to 1, over the last 30 days. */
    val crashFreeRate: Double? = null,
) {
    companion object {
        const val MINUTES = 30
        const val DAYS = 30
    }
}

/** The crash-free users of each version, in the last 7 days and in the 7 before. */
@Serializable
data class FirebaseVersionStability(
    val fetchedAt: Instant,
    val windowStart: Instant,
    val current: List<FirebaseVersionStabilityRow> = emptyList(),
    val previous: List<FirebaseVersionStabilityRow> = emptyList(),
)

/** @param platform as Google Analytics writes it: "iOS", "Android" or "web" */
@Serializable
data class FirebaseVersionStabilityRow(
    val appVersion: String,
    val platform: String,
    val activeUsers: Long,
    val crashFreeRate: Double? = null,
)

enum class CrashFreeLevel {
    GOOD,
    WARNING,
    CRITICAL,
    ;

    companion object {
        fun of(rate: Double): CrashFreeLevel = when {
            rate >= 0.995 -> GOOD
            rate >= 0.98 -> WARNING
            else -> CRITICAL
        }
    }
}
