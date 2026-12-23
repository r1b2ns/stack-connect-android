package one.zerosixteen.stackconnect.core.now

import one.zerosixteen.stackconnect.core.model.FirebaseVersionStability
import one.zerosixteen.stackconnect.core.model.FirebaseVersionStabilityRow
import one.zerosixteen.stackconnect.core.model.VersionNumbers
import kotlin.math.roundToInt

/**
 * A version that crashes clearly more than what it is compared with.
 *
 * @param baselineVersion `null` when it is compared with all the other versions
 */
data class CrashSpike(
    val appVersion: String,
    val platform: String,
    val users: Long,
    val crashFreeRate: Double,
    val baselineCrashFreeRate: Double,
    val baselineVersion: String?,
) {
    /** How many times more; `null` when nothing crashed before. */
    val ratio: Double? get() = (1 - baselineCrashFreeRate).takeIf { it > 0 }?.let { (1 - crashFreeRate) / it }

    val affectedUsers: Int get() = (users * (1 - crashFreeRate)).roundToInt()
}

/**
 * Compares each version with the one before it: in the same days, else in the days before, else with all the others. It
 * takes 50 users, twice the crashes and one point less of crash-free users to be a spike.
 */
object CrashSpikes {
    const val MINIMUM_USERS = 50L
    private const val MINIMUM_RATIO = 2.0
    private const val MINIMUM_DROP = 0.01

    /** So that a drop of exactly one point counts. */
    private const val ROUNDING = 1e-9

    fun of(stability: FirebaseVersionStability): List<CrashSpike> = stability.current
        .map { it.platform }
        .distinct()
        .flatMap { platform ->
            val current = stability.current.versionsOf(platform)
            val previous = stability.previous.versionsOf(platform)
            current.filter { it.activeUsers >= MINIMUM_USERS }.mapNotNull { spike(it, current, previous) }
        }.sortedWith(compareByDescending<CrashSpike> { it.affectedUsers }.thenBy { it.appVersion })

    private fun spike(
        row: FirebaseVersionStabilityRow,
        current: List<FirebaseVersionStabilityRow>,
        previous: List<FirebaseVersionStabilityRow>,
    ): CrashSpike? {
        val rate = row.crashFreeRate ?: return null
        val older = older(row.appVersion, current) ?: older(row.appVersion, previous)
        val baseline = older?.crashFreeRate ?: others(row, current) ?: return null
        val crashes = 1 - rate
        val before = 1 - baseline
        val isSpike = crashes + ROUNDING >= before * MINIMUM_RATIO && crashes - before + ROUNDING >= MINIMUM_DROP
        return if (isSpike) CrashSpike(row.appVersion, row.platform, row.activeUsers, rate, baseline, older?.appVersion) else null
    }

    /** The newest version before [version] with enough users. */
    private fun older(version: String, rows: List<FirebaseVersionStabilityRow>): FirebaseVersionStabilityRow? = rows
        .filter { it.activeUsers >= MINIMUM_USERS && VersionNumbers.compare(it.appVersion, version) < 0 }
        .maxWithOrNull(compareBy(VersionNumbers) { it.appVersion })

    private fun others(row: FirebaseVersionStabilityRow, rows: List<FirebaseVersionStabilityRow>): Double? {
        val others = rows.filter { it.appVersion != row.appVersion }
        val users = others.sumOf { it.activeUsers }
        if (users < MINIMUM_USERS) return null
        return 1 - others.sumOf { it.activeUsers * (1 - (it.crashFreeRate ?: 1.0)) } / users
    }
}

/** One row for each version. Google Analytics writes "(not set)" for events without one. */
internal fun List<FirebaseVersionStabilityRow>.versionsOf(platform: String): List<FirebaseVersionStabilityRow> = this
    .filter { it.platform == platform && it.crashFreeRate != null && it.appVersion.isNotBlank() && !it.appVersion.trim().startsWith("(") }
    .sortedByDescending { it.activeUsers }
    .distinctBy { it.appVersion }
