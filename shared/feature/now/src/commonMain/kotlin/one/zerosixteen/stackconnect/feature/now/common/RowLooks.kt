package one.zerosixteen.stackconnect.feature.now.common

import androidx.compose.runtime.Immutable
import androidx.compose.ui.semantics.role
import one.zerosixteen.stackconnect.core.appstoreui.asDate
import one.zerosixteen.stackconnect.core.appstoreui.withOneDecimal
import one.zerosixteen.stackconnect.core.catalog.CertificateTypes
import one.zerosixteen.stackconnect.core.catalog.ProfileKind
import one.zerosixteen.stackconnect.core.catalog.text
import one.zerosixteen.stackconnect.core.designsystem.component.PlatformGlyph
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.BetaFeedbackKind
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.isExpired
import one.zerosixteen.stackconnect.core.model.pipelineStatus
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.now.BetaFeedbackRow
import one.zerosixteen.stackconnect.core.now.ExpirationRow
import one.zerosixteen.stackconnect.core.now.NowPlatform
import one.zerosixteen.stackconnect.core.now.NowRow
import one.zerosixteen.stackconnect.core.now.PipelineHealthRow
import one.zerosixteen.stackconnect.core.now.PipelineRunRow
import one.zerosixteen.stackconnect.core.now.ProjectFact
import one.zerosixteen.stackconnect.core.now.PullRequestRow
import one.zerosixteen.stackconnect.core.now.ReleaseRow
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.android_now_crash
import one.zerosixteen.stackconnect.core.resources.now_beta_feedback_build
import one.zerosixteen.stackconnect.core.resources.now_beta_feedback_comment
import one.zerosixteen.stackconnect.core.resources.now_expiration_certificate
import one.zerosixteen.stackconnect.core.resources.now_expiration_profile
import one.zerosixteen.stackconnect.core.resources.now_pipelines_pass_rate
import one.zerosixteen.stackconnect.core.resources.now_project_pipelines
import one.zerosixteen.stackconnect.core.resources.now_project_pipelines_counts
import one.zerosixteen.stackconnect.core.resources.now_project_pipelines_failing
import one.zerosixteen.stackconnect.core.resources.now_project_pipelines_none
import one.zerosixteen.stackconnect.core.resources.now_project_pipelines_passing
import one.zerosixteen.stackconnect.core.resources.now_project_pipelines_running
import one.zerosixteen.stackconnect.core.resources.now_project_reviews
import one.zerosixteen.stackconnect.core.resources.now_project_reviews_none
import one.zerosixteen.stackconnect.core.resources.now_project_reviews_summary
import one.zerosixteen.stackconnect.core.resources.now_project_version
import one.zerosixteen.stackconnect.core.resources.now_project_version_none
import one.zerosixteen.stackconnect.core.resources.now_pull_request_awaiting_review
import one.zerosixteen.stackconnect.core.resources.now_pull_request_draft
import one.zerosixteen.stackconnect.core.resources.now_pull_request_mine
import one.zerosixteen.stackconnect.core.resources.now_pull_request_to_review
import one.zerosixteen.stackconnect.core.resources.screenshot
import one.zerosixteen.stackconnect.core.resources.text_b947
import one.zerosixteen.stackconnect.core.resources.today_certificate_dependents
import java.text.NumberFormat
import kotlin.time.Instant

/** What a row of a list says, ready to draw. */
@Immutable
internal data class RowLook(
    val lead: Lead?,
    val title: UiText,
    /** With a tone it is a state, else a plain second line. */
    val status: UiText? = null,
    val tone: StatusTone? = null,
    val platform: PlatformGlyph? = null,
    val isPrivate: Boolean = false,
    val detail: UiText? = null,
    val progress: ProgressLook? = null,
    val strip: List<CodePipelineStatus> = emptyList(),
    /** At the end of the row, short. */
    val value: UiText? = null,
    val valueTone: StatusTone? = null,
    /** When it happened, for the end of the row. */
    val date: Instant? = null,
)

internal fun NowRow.look(): RowLook = when (this) {
    is ReleaseRow -> look()
    is BetaFeedbackRow -> look()
    is ExpirationRow -> look()
    is PipelineHealthRow -> look()
    is PullRequestRow -> look()
    is PipelineRunRow -> look()
    is ProjectFact.Version -> look()
    is ProjectFact.Pipelines -> look()
    is ProjectFact.Reviews -> look()
}

private fun ReleaseRow.look(): RowLook = entry.label.let { label ->
    RowLook(Lead.App(entry.iconUrl), entry.title, label.text, label.tone, entry.platform?.glyph, progress = entry.progress?.look())
}

private fun BetaFeedbackRow.look(): RowLook {
    val isCrash = feedback.kind == BetaFeedbackKind.CRASH
    val kind = UiText.of(if (isCrash) Res.string.android_now_crash else Res.string.screenshot)
    val tester = listOfNotNull(feedback.testerFirstName, feedback.testerLastName).joinToString(" ").ifBlank { null }
    val build = feedback.buildNumber?.let { UiText.of(Res.string.now_beta_feedback_build, it) }
    return RowLook(
        Lead.Symbol(
            if (isCrash) StackIcons.BugReportFilled else StackIcons.ForumFilled,
            if (isCrash) StatusTone.ERROR else StatusTone.INFO,
        ),
        feedback.comment?.ifBlank { null }?.let { UiText.of(Res.string.now_beta_feedback_comment, it) } ?: kind,
        joinedAll(listOfNotNull(kind.takeIf { !feedback.comment.isNullOrBlank() }, UiText.Plain(appName), build)),
        platform = platform?.glyph,
        detail = tester?.let(UiText::Plain),
        date = date,
    )
}

private fun ExpirationRow.look(): RowLook {
    val tone = if (isUrgent) StatusTone.ERROR else StatusTone.WARNING
    val expiry = expiryText(isExpired, daysLeft)
    return when (val asset = asset) {
        is ExpirationRow.Asset.Certificate -> RowLook(
            Lead.Symbol(StackIcons.Key, tone),
            UiText.Plain(asset.certificate.displayName.ifBlank { asset.certificate.name }),
            expiry,
            tone,
            detail = joinedAll(
                listOfNotNull(
                    UiText.of(Res.string.now_expiration_certificate),
                    CertificateTypes.name(asset.certificate.certificateType),
                    asset.profileCount.takeIf { it > 0 }?.let { UiText.of(Res.plurals.today_certificate_dependents, it) },
                ),
            ),
            value = UiText.Plain(expiresAt.asDate()),
        )

        is ExpirationRow.Asset.Profile -> RowLook(
            Lead.Symbol(StackIcons.Description, tone),
            UiText.Plain(asset.profile.name),
            expiry,
            tone,
            detail = joined(UiText.of(Res.string.now_expiration_profile), ProfileKind.name(asset.profile.profileType)),
            value = UiText.Plain(expiresAt.asDate()),
        )
    }
}

private fun PipelineHealthRow.look() = RowLook(
    Lead.Service(repository.host.providerType),
    UiText.Plain(repository.name),
    latest.text,
    latest.tone,
    isPrivate = repository.visibility != CodeRepositoryVisibility.PUBLIC,
    detail = joinedAll(
        listOfNotNull(branch?.let(UiText::Plain), passShare?.let { UiText.of(Res.string.now_pipelines_pass_rate, wholePercent(it)) }),
    ),
    strip = strip,
    date = latestAt,
)

private fun PullRequestRow.look(): RowLook {
    val who = when (role) {
        PullRequestRow.Role.REVIEW_REQUESTED -> UiText.of(Res.string.now_pull_request_awaiting_review)
        PullRequestRow.Role.MINE -> UiText.of(Res.string.now_pull_request_mine)
        PullRequestRow.Role.OTHER -> pullRequest.author?.let(UiText::Plain)
    }
    val (value, tone) = when {
        role == PullRequestRow.Role.REVIEW_REQUESTED -> UiText.of(Res.string.now_pull_request_to_review) to StatusTone.INFO
        pullRequest.isDraft -> UiText.of(Res.string.now_pull_request_draft) to StatusTone.NEUTRAL
        else -> null to null
    }
    return RowLook(
        Lead.Service(repository.host.providerType),
        UiText.Plain("${repository.host.requestNumber(pullRequest.number)} ${pullRequest.title}"),
        joinedAll(listOfNotNull(UiText.Plain(repository.name), who)),
        value = value,
        valueTone = tone,
        date = pullRequest.createdAt.takeIf { value == null },
    )
}

private fun PipelineRunRow.look() = RowLook(
    Lead.Service(repository.host.providerType),
    UiText.Plain(repository.name),
    run.pipelineStatus.text,
    run.pipelineStatus.tone,
    detail = joinedAll(listOfNotNull(run.name, run.branch).map(UiText::Plain)),
    date = date,
)

private fun ProjectFact.Version.look(): RowLook {
    val versions = releases.take(MAX_VERSIONS).map { row ->
        val platform = row.entry.platform
            ?.title
            .orEmpty()
        UiText.of(Res.string.text_b947, listOfNotNull(platform, row.entry.version).joinToString(" "), row.entry.label.text)
    }
    return RowLook(
        Lead.Symbol(StackIcons.Flight, StatusTone.INFO),
        UiText.of(Res.string.now_project_version),
        joinedAll(versions) ?: UiText.of(Res.string.now_project_version_none),
    )
}

private const val MAX_VERSIONS = 3

/** Product names are never translated. */
internal val NowPlatform.title: String
    get() = when (this) {
        NowPlatform.IOS -> "iOS"
        NowPlatform.MAC_OS -> "macOS"
        NowPlatform.TV_OS -> "tvOS"
        NowPlatform.VISION_OS -> "visionOS"
        NowPlatform.ANDROID -> "Android"
    }

private fun ProjectFact.Pipelines.look(): RowLook {
    val (value, tone) = when {
        counts.failed > 0 -> Res.string.now_project_pipelines_failing to StatusTone.ERROR
        counts.running > 0 -> Res.string.now_project_pipelines_running to StatusTone.INFO
        counts.passed > 0 -> Res.string.now_project_pipelines_passing to StatusTone.SUCCESS
        else -> null to null
    }
    return RowLook(
        Lead.Symbol(StackIcons.Sync, StatusTone.INFO),
        UiText.of(Res.string.now_project_pipelines),
        if (counts.total == 0) {
            UiText.of(Res.string.now_project_pipelines_none)
        } else {
            UiText.of(Res.string.now_project_pipelines_counts, counts.running, counts.failed, counts.passed)
        },
        value = value?.let { UiText.of(it) },
        valueTone = tone,
    )
}

private fun ProjectFact.Reviews.look() = RowLook(
    Lead.Symbol(StackIcons.Star, StatusTone.INFO),
    UiText.of(Res.string.now_project_reviews),
    average?.let { UiText.of(Res.string.now_project_reviews_summary, it.withOneDecimal(), unreplied) }
        ?: UiText.of(Res.string.now_project_reviews_none),
    value = average?.let { UiText.Plain("${it.withOneDecimal()} ★") },
)

private fun wholePercent(share: Double): String = NumberFormat.getPercentInstance().format(share)

/** With a dot between them; `null` without any. */
internal fun joinedAll(parts: List<UiText>): UiText? = parts.reduceOrNull(::joined)
