package one.zerosixteen.stackconnect.feature.googleplay.sections

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.appstoreui.languageName
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.GooglePlayStoreListingModel
import one.zerosixteen.stackconnect.core.sync.data.PlayAppRepository
import one.zerosixteen.stackconnect.feature.googleplay.common.PlayAccess
import java.text.Collator

@Immutable
internal data class ListingRow(val listing: GooglePlayStoreListingModel, val name: String, val isDefault: Boolean) {
    val language: String get() = listing.language
}

internal class StoreListingsViewModel(
    accountId: String,
    packageName: String,
    private val apps: PlayAppRepository,
    access: PlayAccess,
    reads: EditReads,
    tracker: AnalyticsTracker,
) : SectionViewModel<List<ListingRow>>(accountId, packageName, access, reads, tracker, AnalyticsScreen.GOOGLE_PLAY_STORE_LISTINGS) {
    override val stored = combine(
        apps.observeListings(accountId, packageName),
        apps.observeDetails(accountId, packageName),
    ) { listings, details -> listings?.let { listingRows(it, details?.defaultLanguage) } }

    init {
        load()
    }

    override suspend fun read(account: AccountModel): Outcome<Unit> = when (val listings = apps.refreshListings(account, packageName)) {
        // The default language is in the details. Not knowing it is no failure.
        is Outcome.Success -> listings.also { apps.refreshDetails(account, packageName) }

        is Outcome.Failure -> listings
    }
}

/** The default language first, the others by their name. */
internal fun listingRows(listings: List<GooglePlayStoreListingModel>, defaultLanguage: String?): List<ListingRow> = listings
    .map { ListingRow(it, languageName(it.language), isDefault = it.language == defaultLanguage) }
    .sortedWith(compareByDescending<ListingRow> { it.isDefault }.thenBy(Collator.getInstance()) { it.name })
