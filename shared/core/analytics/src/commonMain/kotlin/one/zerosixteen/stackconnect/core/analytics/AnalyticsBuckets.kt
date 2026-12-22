package one.zerosixteen.stackconnect.core.analytics

import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAwayBucket
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsCountBucket
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsDurationBucket
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsTrackKind
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsUserProperty
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import kotlin.time.Duration

fun durationBucket(duration: Duration): AnalyticsDurationBucket = when (duration.inWholeMilliseconds) {
    in Long.MIN_VALUE until 5_000 -> AnalyticsDurationBucket.UNDER5S
    in 5_000 until 15_000 -> AnalyticsDurationBucket.FROM5_TO15S
    in 15_000 until 30_000 -> AnalyticsDurationBucket.FROM15_TO30S
    in 30_000 until 60_000 -> AnalyticsDurationBucket.FROM30_TO60S
    else -> AnalyticsDurationBucket.OVER60S
}

fun countBucket(count: Int): AnalyticsCountBucket = when {
    count < 1 -> AnalyticsCountBucket.ZERO
    count == 1 -> AnalyticsCountBucket.ONE
    count <= 5 -> AnalyticsCountBucket.TWO_TO_FIVE
    count <= 20 -> AnalyticsCountBucket.SIX_TO_TWENTY
    else -> AnalyticsCountBucket.OVER_TWENTY
}

fun awayBucket(duration: Duration): AnalyticsAwayBucket = when (duration.inWholeSeconds) {
    in Long.MIN_VALUE until 60 -> AnalyticsAwayBucket.UNDER1M
    in 60 until 600 -> AnalyticsAwayBucket.FROM1_TO10M
    in 600 until 3_600 -> AnalyticsAwayBucket.FROM10_TO60M
    else -> AnalyticsAwayBucket.OVER1H
}

/** `0`, `1`, `2`, `3+`. */
fun smallCountBucket(count: Int): String = if (count >= 3) "3+" else count.coerceAtLeast(0).toString()

/** Seconds of a step, capped so that one forgotten screen does not distort an average. */
fun stepSeconds(duration: Duration): Int = duration.inWholeSeconds.coerceIn(0, 3_600).toInt()

val AccountAuthMethod.analyticsValue: String
    get() = when (this) {
        AccountAuthMethod.KEY_FILE -> "key_file"
        AccountAuthMethod.GOOGLE_SIGN_IN -> "google_sign_in"
        AccountAuthMethod.APPLE_ID_SIGN_IN -> "apple_id_sign_in"
        AccountAuthMethod.ACCESS_TOKEN -> "access_token"
    }

/** The kind only: custom track names are chosen by the user. */
val GooglePlayTrackKind.analyticsKind: AnalyticsTrackKind
    get() = when (this) {
        GooglePlayTrackKind.Production -> AnalyticsTrackKind.PRODUCTION
        GooglePlayTrackKind.OpenTesting -> AnalyticsTrackKind.OPEN_TESTING
        GooglePlayTrackKind.ClosedTesting -> AnalyticsTrackKind.CLOSED_TESTING
        GooglePlayTrackKind.InternalTesting -> AnalyticsTrackKind.INTERNAL_TESTING
        is GooglePlayTrackKind.Custom -> AnalyticsTrackKind.CUSTOM
    }

/** What the stored accounts say about the user. */
fun accountUserProperties(providers: List<ProviderType>): Map<AnalyticsUserProperty, String> = mapOf(
    AnalyticsUserProperty.ACCOUNT_COUNT to smallCountBucket(providers.size),
    AnalyticsUserProperty.HAS_APPLE to (ProviderType.APPLE in providers).toString(),
    AnalyticsUserProperty.HAS_FIREBASE to (ProviderType.FIREBASE in providers).toString(),
    AnalyticsUserProperty.HAS_GOOGLE_PLAY to (ProviderType.GOOGLE_PLAY in providers).toString(),
)
