package one.zerosixteen.stackconnect.feature.appstore.history

import androidx.compose.runtime.Immutable
import one.zerosixteen.stackconnect.core.catalog.ReviewSubmissionStates
import one.zerosixteen.stackconnect.core.catalog.StatusLabel
import one.zerosixteen.stackconnect.core.catalog.activity
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.designsystem.search.StackSearch
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.AppStoreVersionModel
import one.zerosixteen.stackconnect.core.model.ReviewSubmissionModel
import one.zerosixteen.stackconnect.core.model.matches
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.created
import one.zerosixteen.stackconnect.core.resources.version_created
import one.zerosixteen.stackconnect.feature.appstore.common.MISSING
import kotlin.time.Instant

/** One moment of a version. Without a date it is how the version is now. */
@Immutable
data class HistoryEntry(val id: String, val activity: UiText, val status: StatusLabel, val date: Instant?, val person: String? = null)

@Immutable
data class VersionHistory(val versionId: String, val version: String, val platform: AppPlatform, val entries: List<HistoryEntry>)

/**
 * What happened to each version, put together from what Apple still has: a change that left no submission is missing.
 * The newest version first, and in it the current state, then the submissions from the newest, then its creation.
 */
internal fun buildHistory(versions: List<AppStoreVersionModel>, submissions: List<ReviewSubmissionModel>): List<VersionHistory> {
    val sent = submissions.groupBy { it.versionId }
    return versions.sortedByDescending { it.createdDate ?: Instant.DISTANT_PAST }.map { version ->
        val now = version.appStoreState?.let { HistoryEntry("${version.id}/now", it.activity, it.label, date = null) }
        val reviews = sent[version.id]
            .orEmpty()
            .sortedByDescending { it.submittedDate ?: Instant.DISTANT_PAST }
            .map {
                HistoryEntry(
                    it.id,
                    ReviewSubmissionStates.activity(it.state),
                    ReviewSubmissionStates.label(it.state),
                    it.submittedDate,
                    it.submittedByName,
                )
            }
        val created = version.createdDate?.let {
            HistoryEntry(
                "${version.id}/created",
                UiText.of(Res.string.version_created),
                StatusLabel(UiText.of(Res.string.created), StatusTone.NEUTRAL),
                it,
            )
        }
        VersionHistory(
            version.id,
            version.versionString ?: MISSING,
            version.platform ?: AppPlatform.IOS,
            listOfNotNull(now) + reviews + listOfNotNull(created),
        )
    }
}

/** The words of an entry as the screen shows them. */
internal class HistoryWords(val entry: HistoryEntry, val activity: String, val status: String)

/** A version that matches stays whole. Of another only the entries that match stay, if any. */
internal fun searchHistory(
    sections: List<Triple<VersionHistory, String, List<HistoryWords>>>,
    query: String,
): List<VersionHistory> = sections.mapNotNull { (section, platform, words) ->
    if (StackSearch.matches(query, section.version, platform)) return@mapNotNull section
    val entries = StackSearch.filter(words, query) { listOf(it.activity, it.entry.person, it.status) }.map { it.entry }
    section.copy(entries = entries).takeIf { entries.isNotEmpty() }
}
