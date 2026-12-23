package one.zerosixteen.stackconnect.feature.now.common

import androidx.compose.runtime.Immutable
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.appstoreui.formatted
import one.zerosixteen.stackconnect.core.appstoreui.withOneDecimal
import one.zerosixteen.stackconnect.core.catalog.CertificateTypes
import one.zerosixteen.stackconnect.core.catalog.StatusLabel
import one.zerosixteen.stackconnect.core.catalog.body
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.text
import one.zerosixteen.stackconnect.core.catalog.title
import one.zerosixteen.stackconnect.core.designsystem.component.PlatformGlyph
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.CodeActivityKind
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.now.NowCard
import one.zerosixteen.stackconnect.core.now.NowCardContent
import one.zerosixteen.stackconnect.core.now.NowPlatform
import one.zerosixteen.stackconnect.core.now.ReleaseEntry
import one.zerosixteen.stackconnect.core.now.ReleaseProgress
import one.zerosixteen.stackconnect.core.now.ReleaseStatus
import one.zerosixteen.stackconnect.core.now.ReviewEntry
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.day_of
import one.zerosixteen.stackconnect.core.resources.halted_at
import one.zerosixteen.stackconnect.core.resources.now_beta_feedback_comment
import one.zerosixteen.stackconnect.core.resources.paused
import one.zerosixteen.stackconnect.core.resources.rolling_out
import one.zerosixteen.stackconnect.core.resources.rolling_out_7a48
import one.zerosixteen.stackconnect.core.resources.rollout_as_of
import one.zerosixteen.stackconnect.core.resources.today_activity_merge
import one.zerosixteen.stackconnect.core.resources.today_activity_opened
import one.zerosixteen.stackconnect.core.resources.today_activity_push
import one.zerosixteen.stackconnect.core.resources.today_activity_push_commits
import one.zerosixteen.stackconnect.core.resources.today_activity_pushes
import one.zerosixteen.stackconnect.core.resources.today_activity_release
import one.zerosixteen.stackconnect.core.resources.today_activity_someone
import one.zerosixteen.stackconnect.core.resources.today_activity_tag
import one.zerosixteen.stackconnect.core.resources.today_certificate_dependents
import one.zerosixteen.stackconnect.core.resources.today_certificate_expired_ago
import one.zerosixteen.stackconnect.core.resources.today_certificate_expired_today
import one.zerosixteen.stackconnect.core.resources.today_certificate_expires_in
import one.zerosixteen.stackconnect.core.resources.today_certificate_expires_today
import one.zerosixteen.stackconnect.core.resources.today_comments_new_count
import one.zerosixteen.stackconnect.core.resources.today_comments_title
import one.zerosixteen.stackconnect.core.resources.today_crash_spike_affected
import one.zerosixteen.stackconnect.core.resources.today_crash_spike_detail_others
import one.zerosixteen.stackconnect.core.resources.today_crash_spike_detail_version
import one.zerosixteen.stackconnect.core.resources.today_crash_spike_higher
import one.zerosixteen.stackconnect.core.resources.today_crash_spike_started
import one.zerosixteen.stackconnect.core.resources.today_pipeline_status
import one.zerosixteen.stackconnect.core.resources.today_pipeline_status_no_branch
import one.zerosixteen.stackconnect.core.resources.today_remote_config_published
import one.zerosixteen.stackconnect.core.resources.today_remote_config_published_no_version
import one.zerosixteen.stackconnect.core.resources.today_review_low_rating
import one.zerosixteen.stackconnect.core.resources.today_review_related_crash_spike
import one.zerosixteen.stackconnect.core.resources.today_sign_in_apple_id_expired
import one.zerosixteen.stackconnect.core.resources.today_sign_in_apple_id_missing
import one.zerosixteen.stackconnect.core.resources.today_sign_in_expired
import one.zerosixteen.stackconnect.core.resources.today_sign_in_google_expired
import one.zerosixteen.stackconnect.core.resources.today_sign_in_google_missing
import one.zerosixteen.stackconnect.core.resources.today_sign_in_missing
import one.zerosixteen.stackconnect.core.resources.today_sign_in_title
import one.zerosixteen.stackconnect.core.resources.today_tag_new
import one.zerosixteen.stackconnect.core.resources.today_testflight_failed
import one.zerosixteen.stackconnect.core.resources.today_testflight_processing
import one.zerosixteen.stackconnect.core.resources.today_testflight_ready
import org.jetbrains.compose.resources.DrawableResource
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.time.Instant
import kotlin.time.toJavaInstant

/** What a card says and in which tone, ready to draw. When it happened is added on screen, where the time is known. */
@Immutable
internal data class EventLook(
    val lead: Lead,
    val title: UiText,
    val status: UiText,
    val tone: StatusTone,
    val platform: PlatformGlyph? = null,
    /** Of a review, from 1 to 5. */
    val stars: Int? = null,
    val detail: UiText? = null,
    val progress: ProgressLook? = null,
    val hint: UiText? = null,
    /** At the end of the line that says where it comes from. */
    val note: UiText? = null,
    /** Where it comes from, when the service is not enough. */
    val place: String? = null,
)

/** The picture of a card or a row. */
internal sealed interface Lead {
    data class App(val url: String?) : Lead

    data class Service(val provider: ProviderType) : Lead

    data class Symbol(val icon: DrawableResource, val tone: StatusTone) : Lead
}

/** @param share from 0 to 1 */
@Immutable
internal data class ProgressLook(val share: Float, val text: UiText, val tone: StatusTone)

/**
 * `null` for the cards that are not an event: a number and a delivery have their own drawing.
 *
 * @param namesAppleId whether a text may say "Apple ID": only while signing in with one is on
 */
internal fun NowCard.look(namesAppleId: Boolean): EventLook? = when (val content = content) {
    is NowCardContent.Release -> content.entry.look()
    is NowCardContent.TestFlightBuild -> content.look()
    is NowCardContent.Review -> content.entry.look(crashSpikeVersion)
    is NowCardContent.RemoteConfigPublished -> content.look()
    is NowCardContent.PipelineRun -> content.look()
    is NowCardContent.Tag -> content.look()
    is NowCardContent.Comments -> content.look()
    is NowCardContent.Activity -> content.look()
    is NowCardContent.CertificateExpiry -> content.look()
    is NowCardContent.CrashSpikeFound -> content.look()
    is NowCardContent.SignInRequired -> content.look(source.provider, namesAppleId)
    is NowCardContent.Metric, is NowCardContent.DeliveryProgress -> null
}

private fun ReleaseEntry.look(): EventLook = label.let { label ->
    EventLook(Lead.App(iconUrl), title, label.text, label.tone, platform?.glyph, progress = progress?.look())
}

/** The name and the version, or only the name. */
internal val ReleaseEntry.title: UiText get() = UiText.Plain(listOfNotNull(name, version).joinToString(" "))

/** Where the release is, with its track on Google Play. */
internal val ReleaseEntry.label: StatusLabel
    get() = when (val status = status) {
        is ReleaseStatus.AppStore -> {
            when (val progress = progress) {
                is ReleaseProgress.Phased -> if (progress.isPaused) {
                    StatusLabel(UiText.of(Res.string.paused), StatusTone.WARNING)
                } else {
                    StatusLabel(UiText.of(Res.string.rolling_out_7a48), StatusTone.INFO)
                }

                else -> status.state.label
            }
        }

        is ReleaseStatus.Play -> {
            status.state.label.let { StatusLabel(joined(status.track.trackTitle, it.text), it.tone) }
        }

        is ReleaseStatus.Rollout -> {
            val text = if (status.isHalted) Res.string.halted_at else Res.string.rolling_out
            val tone = if (status.isHalted) StatusTone.WARNING else StatusTone.INFO
            StatusLabel(UiText.of(text, status.track.trackTitle, percent(status.fraction)), tone)
        }
    }

private val String.trackTitle: UiText get() = GooglePlayTrackKind.of(this).title

internal fun ReleaseProgress.look(): ProgressLook = when (this) {
    is ReleaseProgress.Phased -> ProgressLook(
        day.toFloat() / ReleaseProgress.Phased.DAYS,
        UiText.of(Res.string.day_of, day, ReleaseProgress.Phased.DAYS),
        if (isPaused) StatusTone.WARNING else StatusTone.INFO,
    )

    is ReleaseProgress.Rollout -> ProgressLook(
        fraction.toFloat(),
        asOf?.let { UiText.of(Res.string.rollout_as_of, it.asDate()) } ?: UiText.Plain(percent(fraction)),
        if (isHalted) StatusTone.WARNING else StatusTone.INFO,
    )
}

private fun NowCardContent.TestFlightBuild.look(): EventLook {
    val (text, tone) = when (state) {
        NowCardContent.TestFlightBuild.State.PROCESSING -> Res.string.today_testflight_processing to StatusTone.WARNING
        NowCardContent.TestFlightBuild.State.READY -> Res.string.today_testflight_ready to StatusTone.SUCCESS
        NowCardContent.TestFlightBuild.State.FAILED -> Res.string.today_testflight_failed to StatusTone.ERROR
    }
    val title = UiText.Plain(listOfNotNull(appName, version).joinToString(" "))
    return EventLook(Lead.App(iconUrl), title, UiText.of(text, buildNumber ?: MISSING), tone, platform?.glyph)
}

private fun ReviewEntry.look(crashSpikeVersion: String?) = EventLook(
    Lead.App(iconUrl),
    UiText.Plain(appName),
    UiText.of(Res.string.today_review_low_rating),
    StatusTone.ERROR,
    platform?.glyph,
    stars = review.rating,
    detail = (review.title?.ifBlank { null } ?: review.body)?.let(UiText::Plain),
    hint = crashSpikeVersion?.let { UiText.of(Res.string.today_review_related_crash_spike, it) },
)

private fun NowCardContent.RemoteConfigPublished.look() = EventLook(
    Lead.Service(ProviderType.FIREBASE),
    UiText.Plain(projectName),
    version?.let { UiText.of(Res.string.today_remote_config_published, it) }
        ?: UiText.of(Res.string.today_remote_config_published_no_version),
    StatusTone.INFO,
)

private fun NowCardContent.PipelineRun.look(): EventLook {
    val status = run.pipelineStatus
    val workflow = run.name?.ifBlank { null } ?: run.title(repository)
    val branch = run.branch
    return EventLook(
        Lead.Service(repository.host.providerType),
        UiText.Plain(repository.name),
        if (branch == null) {
            joined(status.text, UiText.Plain(workflow))
        } else {
            UiText.of(Res.string.today_pipeline_status, status.text, workflow, branch)
        },
        status.tone,
        detail = joinedAll(listOfNotNull(run.title, run.author).filter(String::isNotBlank).map(UiText::Plain)),
    )
}

internal val CodePipelineStatus.tone: StatusTone
    get() = when (this) {
        CodePipelineStatus.SUCCEEDED -> StatusTone.SUCCESS
        CodePipelineStatus.FAILED -> StatusTone.ERROR
        CodePipelineStatus.RUNNING -> StatusTone.INFO
        else -> StatusTone.NEUTRAL
    }

private fun NowCardContent.Tag.look() = EventLook(
    Lead.Service(repository.host.providerType),
    UiText.Plain(repository.name),
    UiText.of(Res.string.today_tag_new, tag.name),
    StatusTone.MERGED,
    detail = tag.commitTitle?.let(UiText::Plain),
)

private fun NowCardContent.Comments.look(): EventLook {
    val newest = comments.first()
    val number = repository.host.requestNumber(number)
    return EventLook(
        Lead.Service(repository.host.providerType),
        UiText.Plain(title?.let { "$number $it" } ?: "${repository.name} $number"),
        UiText.of(Res.string.today_comments_title, newest.author.orSomeone(), number),
        StatusTone.INFO,
        detail = newest.body.ifBlank { null }?.let { UiText.of(Res.string.now_beta_feedback_comment, it.onOneLine()) },
        note = comments.size.takeIf { it > 1 }?.let { UiText.of(Res.plurals.today_comments_new_count, it) },
        place = repository.name,
    )
}

private fun NowCardContent.Activity.look(): EventLook {
    val actor = event.actor.orSomeone()
    val request = event.number?.let { repository.host.requestNumber(it) } ?: event.ref ?: repository.name
    val (text, tone) = when (event.kind) {
        CodeActivityKind.PUSH -> pushText(actor) to StatusTone.INFO
        CodeActivityKind.MERGE -> UiText.of(Res.string.today_activity_merge, actor, request) to StatusTone.MERGED
        CodeActivityKind.PULL_REQUEST_OPENED -> UiText.of(Res.string.today_activity_opened, actor, request) to StatusTone.SUCCESS
        CodeActivityKind.TAG -> UiText.of(Res.string.today_activity_tag, actor, event.ref ?: repository.name) to StatusTone.MERGED
        CodeActivityKind.RELEASE -> UiText.of(Res.string.today_activity_release, actor, event.ref ?: request) to StatusTone.MERGED
        CodeActivityKind.COMMENT -> UiText.of(Res.string.today_comments_title, actor, request) to StatusTone.INFO
        CodeActivityKind.UNKNOWN -> UiText.Plain(request) to StatusTone.NEUTRAL
    }
    return EventLook(
        Lead.Service(repository.host.providerType),
        UiText.Plain(repository.name),
        text,
        tone,
        detail = event.title
            ?.onOneLine()
            ?.ifEmpty { null }
            ?.let(UiText::Plain),
        note = count.takeIf { it > 1 }?.let { UiText.of(Res.plurals.today_activity_pushes, it) },
    )
}

/** The commits of one push: several folded into a card do not have the same number. */
private fun NowCardContent.Activity.pushText(actor: Any): UiText {
    val branch = event.ref ?: repository.name
    val commits = event.commitCount
    return if (commits == null || commits < 2 || count > 1) {
        UiText.of(Res.string.today_activity_push, actor, branch)
    } else {
        UiText.of(Res.string.today_activity_push_commits, actor, commits, branch)
    }
}

private fun String.onOneLine(): String = lines().map(String::trim).filter(String::isNotEmpty).joinToString(" ")

private fun String?.orSomeone(): Any = this?.ifBlank { null } ?: UiText.of(Res.string.today_activity_someone)

/** GitHub writes `#12`, the others `!12`. */
internal fun CodeHostKind.requestNumber(number: Int): String = if (this == CodeHostKind.GITHUB) "#$number" else "!$number"

private fun NowCardContent.CertificateExpiry.look(): EventLook {
    val tone = if (isUrgent) StatusTone.ERROR else StatusTone.WARNING
    val expiry = expiryText(isExpired, daysLeft)
    return EventLook(
        Lead.Symbol(StackIcons.Key, tone),
        UiText.Plain(certificate.displayName.ifBlank { certificate.name }),
        if (profileNames.isEmpty()) {
            expiry
        } else {
            joined(expiry, UiText.of(Res.plurals.today_certificate_dependents, profileNames.size))
        },
        tone,
        detail = if (profileNames.isEmpty()) {
            CertificateTypes.name(certificate.certificateType)
        } else {
            UiText.Plain(profileNames.take(MAX_PROFILES).joinToString(", "))
        },
    )
}

private const val MAX_PROFILES = 3

/** @param daysLeft by the calendar, below 0 once it ended */
internal fun expiryText(isExpired: Boolean, daysLeft: Int): UiText = when {
    isExpired && daysLeft >= 0 -> UiText.of(Res.string.today_certificate_expired_today)
    isExpired -> UiText.of(Res.plurals.today_certificate_expired_ago, -daysLeft)
    daysLeft == 0 -> UiText.of(Res.string.today_certificate_expires_today)
    else -> UiText.of(Res.plurals.today_certificate_expires_in, daysLeft)
}

private fun NowCardContent.CrashSpikeFound.look(): EventLook {
    val rates = listOf(percent(spike.crashFreeRate), percent(spike.baselineCrashFreeRate))
    return EventLook(
        Lead.Symbol(StackIcons.GppMaybeFilled, StatusTone.ERROR),
        UiText.Plain(projectName),
        spike.ratio?.let { UiText.of(Res.string.today_crash_spike_higher, timesText(it), spike.appVersion) }
            ?: UiText.of(Res.string.today_crash_spike_started, spike.appVersion),
        StatusTone.ERROR,
        NowPlatform.of(spike.platform)?.glyph,
        detail = spike.baselineVersion?.let { UiText.of(Res.string.today_crash_spike_detail_version, rates[0], rates[1], it) }
            ?: UiText.of(Res.string.today_crash_spike_detail_others, rates[0], rates[1]),
        note = UiText.of(Res.plurals.today_crash_spike_affected, spike.affectedUsers),
    )
}

private fun timesText(times: Double): String =
    if ((times * 10).roundToInt() >= WHOLE_TIMES * 10) times.roundToInt().formatted() else times.withOneDecimal()

private const val WHOLE_TIMES = 3

private fun NowCardContent.SignInRequired.look(provider: ProviderType, namesAppleId: Boolean): EventLook {
    val text = when {
        login == NowCardContent.SignInRequired.Login.GOOGLE && isMissing -> Res.string.today_sign_in_google_missing
        login == NowCardContent.SignInRequired.Login.GOOGLE -> Res.string.today_sign_in_google_expired
        namesAppleId && isMissing -> Res.string.today_sign_in_apple_id_missing
        namesAppleId -> Res.string.today_sign_in_apple_id_expired
        isMissing -> Res.string.today_sign_in_missing
        else -> Res.string.today_sign_in_expired
    }
    val title = UiText.of(Res.string.today_sign_in_title, accountName)
    return EventLook(Lead.Service(provider), title, UiText.of(text), StatusTone.ERROR)
}

internal val NowPlatform.glyph: PlatformGlyph
    get() = when (this) {
        NowPlatform.IOS -> PlatformGlyph.APPLE
        NowPlatform.MAC_OS -> PlatformGlyph.MAC
        NowPlatform.TV_OS -> PlatformGlyph.TV
        NowPlatform.VISION_OS -> PlatformGlyph.VISION
        NowPlatform.ANDROID -> PlatformGlyph.ANDROID
    }

/** `One · Another`. */
internal fun joined(first: Any, second: Any): UiText = UiText.of(Res.string.today_pipeline_status_no_branch, first, second)

/** `98.7%`, as the locale writes it. A share just under 1 never reads 100%. */
internal fun percent(share: Double): String = NumberFormat
    .getPercentInstance()
    .apply {
        maximumFractionDigits = 1
        roundingMode = if (share < 1) RoundingMode.FLOOR else RoundingMode.HALF_EVEN
    }.format(BigDecimal.valueOf(share))

/** `Tuesday, December 22, 2026` */
internal fun Instant.asDay(): String = DateTimeFormatter
    .ofLocalizedDate(FormatStyle.FULL)
    .withLocale(Locale.getDefault())
    .withZone(ZoneId.systemDefault())
    .format(toJavaInstant())
