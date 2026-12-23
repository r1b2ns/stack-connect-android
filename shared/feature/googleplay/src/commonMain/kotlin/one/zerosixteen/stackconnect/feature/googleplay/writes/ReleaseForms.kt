package one.zerosixteen.stackconnect.feature.googleplay.writes

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import one.zerosixteen.stackconnect.core.catalog.title
import one.zerosixteen.stackconnect.core.model.GooglePlayNewReleaseStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseChange
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackKind
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackModel
import one.zerosixteen.stackconnect.core.model.rolloutFraction
import one.zerosixteen.stackconnect.core.model.supportsStagedRollout
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.all_users
import one.zerosixteen.stackconnect.core.resources.draft
import one.zerosixteen.stackconnect.core.resources.draft_f409
import one.zerosixteen.stackconnect.core.resources.live_at
import one.zerosixteen.stackconnect.core.resources.live_cee3
import one.zerosixteen.stackconnect.core.resources.no_releases
import one.zerosixteen.stackconnect.core.resources.version_code_isnt_higher_than_already
import one.zerosixteen.stackconnect.feature.googleplay.common.percentText
import one.zerosixteen.stackconnect.feature.googleplay.common.releaseTitle
import kotlin.math.roundToInt

/** Google cuts nothing: it refuses longer release notes. */
internal const val MAX_NOTES = 500

/** The percentages offered as one tap. */
internal val rolloutSteps = listOf(1, 5, 10, 20, 50, 99)
private const val DEFAULT_PERCENT = 10
internal const val EVERYONE = 100
private const val DEFAULT_LANGUAGE = "en-US"

internal val GooglePlayReleaseModel.percent: Int? get() = rolloutFraction?.let { (it * EVERYONE).roundToInt() }

/** Who gets a release of a track with staged rollouts. */
@Serializable
@Immutable
internal data class RolloutForm(val toEveryone: Boolean = false, val percent: Int = DEFAULT_PERCENT) {
    /** `null` when nothing would change. */
    fun change(release: GooglePlayReleaseModel): GooglePlayReleaseChange? = when {
        toEveryone -> GooglePlayReleaseChange.Complete(release.versionCodes)
        release.status == GooglePlayReleaseStatus.IN_PROGRESS && release.percent == percent -> null
        else -> GooglePlayReleaseChange.SetRollout(release.versionCodes, percent / EVERYONE.toDouble())
    }

    companion object {
        fun of(release: GooglePlayReleaseModel?, isIncrease: Boolean): RolloutForm {
            val current = release?.percent ?: return RolloutForm()
            val next = rolloutSteps.firstOrNull { it > current } ?: current
            return RolloutForm(percent = (if (isIncrease) next else current).coerceIn(rolloutSteps.first(), rolloutSteps.last()))
        }
    }
}

/** A new release, or the copy of one on another track. The texts are kept by the screen. */
@Serializable
@Immutable
internal data class NewReleaseForm(
    val track: String,
    /** Empty until a bundle is picked. */
    val versionCodes: List<String> = emptyList(),
    val priority: Int = 0,
    val isDraft: Boolean = false,
    /** 100 is everyone. */
    val percent: Int = initialPercent(track),
) {
    val kind: GooglePlayTrackKind get() = GooglePlayTrackKind.of(track)

    val highestCode: Long? get() = versionCodes.mapNotNull(String::toLongOrNull).maxOrNull()

    fun onTrack(other: String): NewReleaseForm = copy(track = other, percent = initialPercent(other))

    val status: GooglePlayNewReleaseStatus
        get() = when {
            isDraft -> GooglePlayNewReleaseStatus.Draft
            percent >= EVERYONE || !kind.supportsStagedRollout -> GooglePlayNewReleaseStatus.Completed
            else -> GooglePlayNewReleaseStatus.InProgress(percent / EVERYONE.toDouble())
        }

    companion object {
        val percentOptions = rolloutSteps.dropLast(1) + EVERYONE

        fun initialPercent(track: String): Int = if (GooglePlayTrackKind.of(track).supportsStagedRollout) DEFAULT_PERCENT else EVERYONE
    }
}

private val standardTracks = listOf("production", "beta", "alpha", "internal")

/** Where a release can go: the tracks every app has, and the closed ones of this app by their name. */
internal fun trackChoices(tracks: List<GooglePlayTrackModel>, source: String?): List<String> {
    val custom = tracks.map { it.track }.filter { it !in standardTracks }.sortedBy { it.lowercase() }
    return (standardTracks + custom) - setOfNotNull(source)
}

/** The track above, where a release goes next. */
internal fun nextTrack(source: String): String = when (GooglePlayTrackKind.of(source)) {
    GooglePlayTrackKind.InternalTesting -> "alpha"
    GooglePlayTrackKind.ClosedTesting, is GooglePlayTrackKind.Custom -> "beta"
    GooglePlayTrackKind.OpenTesting, GooglePlayTrackKind.Production -> "production"
}

private val GooglePlayReleaseModel.highestCode: Long get() = versionCodes.mapNotNull(String::toLongOrNull).maxOrNull() ?: 0

private val liveStatuses = setOf(GooglePlayReleaseStatus.IN_PROGRESS, GooglePlayReleaseStatus.HALTED, GooglePlayReleaseStatus.COMPLETED)

/** The highest version code people on a track already have. The release itself does not count. */
internal fun highestLive(track: GooglePlayTrackModel?, except: List<String> = emptyList()): Long? = track
    ?.releases
    .orEmpty()
    .filter { it.status in liveStatuses && it.versionCodes.sorted() != except.sorted() }
    .maxOfOrNull { it.highestCode }

/** What is on a track, in a line. */
internal fun trackHint(track: GooglePlayTrackModel?): UiText {
    val releases = track?.releases.orEmpty().sortedByDescending { it.highestCode }
    val newest = releases.firstOrNull()
    val shown = newest?.takeIf { it.status == GooglePlayReleaseStatus.DRAFT }
        ?: releases.firstOrNull { it.status == GooglePlayReleaseStatus.IN_PROGRESS || it.status == GooglePlayReleaseStatus.HALTED }
        ?: releases.firstOrNull { it.status == GooglePlayReleaseStatus.COMPLETED }
        ?: newest
        ?: return UiText.of(Res.string.no_releases)
    val fraction = shown.rolloutFraction
    return when {
        shown.status == GooglePlayReleaseStatus.DRAFT -> UiText.of(Res.string.draft_f409, shown.releaseTitle)
        fraction != null -> UiText.of(Res.string.live_at, shown.releaseTitle, percentText(fraction))
        else -> UiText.of(Res.string.live_cee3, shown.releaseTitle)
    }
}

/** Google refuses a version code that is not higher than what the track serves. `null` when it is, or before one is picked. */
internal fun versionProblem(form: NewReleaseForm, tracks: List<GooglePlayTrackModel>): UiText? {
    val highest = form.highestCode ?: return null
    val live = highestLive(tracks.firstOrNull { it.track == form.track }, except = form.versionCodes) ?: return null
    if (highest > live) return null
    return UiText.of(Res.string.version_code_isnt_higher_than_already, highest.toString(), live.toString(), form.kind.title)
}

/** Release notes to start from. @param from the release a text comes from, `null` for an empty one. */
internal data class NotesDraft(val language: String, val text: String, val from: UiText?)

/**
 * The texts of the release that is copied, or of the newest one with texts on the track, and an empty one for each other
 * language of the store page.
 *
 * @param languages of the store page, the default one first.
 */
internal fun initialNotes(track: GooglePlayTrackModel?, source: GooglePlayReleaseModel?, languages: List<String>): List<NotesDraft> {
    val origin = source ?: track
        ?.releases
        .orEmpty()
        .sortedByDescending { it.highestCode }
        .firstOrNull { it.releaseNotes.isNotEmpty() }
    val texts = origin?.releaseNotes.orEmpty().associate { it.language to it.text }
    val ordered = (languages + texts.keys).distinct().ifEmpty { listOf(DEFAULT_LANGUAGE) }
    return ordered.map { NotesDraft(it, texts[it].orEmpty(), origin?.releaseTitle.takeIf { _ -> it in texts }) }
}

/** "20%", "All users" or "Draft". */
internal fun GooglePlayNewReleaseStatus.text(): UiText = when (this) {
    GooglePlayNewReleaseStatus.Draft -> UiText.of(Res.string.draft)
    GooglePlayNewReleaseStatus.Completed -> UiText.of(Res.string.all_users)
    is GooglePlayNewReleaseStatus.InProgress -> UiText.Plain(percentText(userFraction))
}
