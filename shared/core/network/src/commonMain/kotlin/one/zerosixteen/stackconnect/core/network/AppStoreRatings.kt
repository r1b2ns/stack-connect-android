package one.zerosixteen.stackconnect.core.network

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.ratings_summary
import one.zerosixteen.stackconnect.core.resources.read_the_public_rating_of_an_app_in_each
import java.io.IOException

data class StorefrontRating(val country: String, val averageRating: Double, val ratingCount: Int)

/** With [isComplete] off some storefront did not answer, so the numbers are too low. */
data class AppStoreRatingSummary(val storefronts: List<StorefrontRating>, val isComplete: Boolean) {
    val ratingCount: Int get() = storefronts.sumOf { it.ratingCount }

    /** Weighted by the ratings of each storefront; `null` without ratings. */
    val averageRating: Double?
        get() = if (ratingCount == 0) null else storefronts.sumOf { it.averageRating * it.ratingCount } / ratingCount
}

/** The public rating of an app. App Store Connect has no API for it: Apple's lookup answers for one country at a time. */
fun interface AppStoreRatings {
    suspend fun summary(bundleId: String): AppStoreRatingSummary
}

class LookupAppStoreRatings(
    private val client: HttpClient,
    private val storefronts: List<String> = appStoreStorefronts,
) : AppStoreRatings {
    override suspend fun summary(bundleId: String): AppStoreRatingSummary = coroutineScope {
        val limit = Semaphore(CONCURRENT_LOOKUPS)
        val lookups = storefronts.map { country -> async { limit.withPermit { lookup(bundleId, country) } } }.awaitAll()
        AppStoreRatingSummary(
            storefronts = lookups
                .filterIsInstance<Lookup.Listed>()
                .map { it.rating }
                .filter { it.averageRating > 0 }
                .sortedBy { it.country },
            isComplete = lookups.none { it is Lookup.Failed },
        )
    }

    private suspend fun lookup(bundleId: String, country: String): Lookup = try {
        val response = client.get("https://itunes.apple.com/lookup") {
            parameter("bundleId", bundleId)
            parameter("country", country)
            auditTag(AuditTag(UiText.of(Res.string.ratings_summary), UiText.of(Res.string.read_the_public_rating_of_an_app_in_each)))
        }
        val app = json.decodeFromString<Answer>(response.bodyAsText()).results?.firstOrNull()
        if (app ==
            null
        ) {
            Lookup.NotListed
        } else {
            Lookup.Listed(StorefrontRating(country, app.averageUserRating ?: 0.0, app.userRatingCount ?: 0))
        }
    } catch (_: IOException) {
        Lookup.Failed
    } catch (_: SerializationException) {
        Lookup.Failed
    }

    private sealed interface Lookup {
        class Listed(val rating: StorefrontRating) : Lookup

        data object NotListed : Lookup

        data object Failed : Lookup
    }

    @Serializable
    private class Answer(val results: List<App>? = null)

    @Serializable
    private class App(val averageUserRating: Double? = null, val userRatingCount: Int? = null)

    companion object {
        private const val CONCURRENT_LOOKUPS = 10
        private val json = Json { ignoreUnknownKeys = true }

        val appStoreStorefronts: List<String> = (
            "ae ag ai al am ao ar at au az bb be bf bg bh bj bm bn bo br bs bt bw by bz ca cd cg ch ci cl cm cn co cr cv cy cz de dk " +
                "dm do dz ec ee eg es fi fj fm fr ga gb gd gh gm gr gt gw gy hk hn hr hu id ie il in iq is it jm jo jp ke kg kh kn " +
                "kr kw ky kz la lb lc lk lr lt lu lv ly ma md me mg mk ml mm mn mo mr ms mt mu mv mw mx my mz na ne ng ni nl no np " +
                "nz om pa pe pg ph pk pl pt pw py qa ro rs ru rw sa sb sc se sg si sk sl sn sr st sv sz tc td th tj tm tn tr tt tw " +
                "tz ua ug us uy uz vc ve vg vn vu ye za zm zw"
        ).split(' ')
    }
}
