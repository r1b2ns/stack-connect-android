package one.zerosixteen.stackconnect.core.catalog

import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.AppStoreState
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseModel
import one.zerosixteen.stackconnect.core.model.PhasedReleaseStatus
import one.zerosixteen.stackconnect.core.model.ReviewSubmissionModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.accepted
import one.zerosixteen.stackconnect.core.resources.active
import one.zerosixteen.stackconnect.core.resources.app_store_eligible
import one.zerosixteen.stackconnect.core.resources.approved_87b4
import one.zerosixteen.stackconnect.core.resources.automatic
import one.zerosixteen.stackconnect.core.resources.automatically_release_after_app_review
import one.zerosixteen.stackconnect.core.resources.automatically_release_this_version
import one.zerosixteen.stackconnect.core.resources.canceling
import one.zerosixteen.stackconnect.core.resources.canceling_review
import one.zerosixteen.stackconnect.core.resources.complete
import one.zerosixteen.stackconnect.core.resources.completing
import one.zerosixteen.stackconnect.core.resources.compliance_review
import one.zerosixteen.stackconnect.core.resources.developer_rejected
import one.zerosixteen.stackconnect.core.resources.draft
import one.zerosixteen.stackconnect.core.resources.expired
import one.zerosixteen.stackconnect.core.resources.failed_031a
import one.zerosixteen.stackconnect.core.resources.frequent_or_intense
import one.zerosixteen.stackconnect.core.resources.in_review_2677
import one.zerosixteen.stackconnect.core.resources.inactive
import one.zerosixteen.stackconnect.core.resources.infrequent_or_mild
import one.zerosixteen.stackconnect.core.resources.installed
import one.zerosixteen.stackconnect.core.resources.internal_only
import one.zerosixteen.stackconnect.core.resources.invalid
import one.zerosixteen.stackconnect.core.resources.invalid_binary
import one.zerosixteen.stackconnect.core.resources.invited
import one.zerosixteen.stackconnect.core.resources.issues_found
import one.zerosixteen.stackconnect.core.resources.manual
import one.zerosixteen.stackconnect.core.resources.manually_release_this_version
import one.zerosixteen.stackconnect.core.resources.metadata_rejected
import one.zerosixteen.stackconnect.core.resources.missing_export_compliance
import one.zerosixteen.stackconnect.core.resources.no_third_party_content
import one.zerosixteen.stackconnect.core.resources.none
import one.zerosixteen.stackconnect.core.resources.not_applicable
import one.zerosixteen.stackconnect.core.resources.not_invited
import one.zerosixteen.stackconnect.core.resources.other
import one.zerosixteen.stackconnect.core.resources.paused
import one.zerosixteen.stackconnect.core.resources.pending
import one.zerosixteen.stackconnect.core.resources.pending_apple_release
import one.zerosixteen.stackconnect.core.resources.pending_contract
import one.zerosixteen.stackconnect.core.resources.pending_developer_release
import one.zerosixteen.stackconnect.core.resources.phased_release_of_7_days
import one.zerosixteen.stackconnect.core.resources.pre_order_ready
import one.zerosixteen.stackconnect.core.resources.pre_order_ready_for_sale
import one.zerosixteen.stackconnect.core.resources.prepare_for_submission
import one.zerosixteen.stackconnect.core.resources.preparing_for_submission
import one.zerosixteen.stackconnect.core.resources.processing
import one.zerosixteen.stackconnect.core.resources.processing_for_app_store
import one.zerosixteen.stackconnect.core.resources.published_2ef4
import one.zerosixteen.stackconnect.core.resources.ready
import one.zerosixteen.stackconnect.core.resources.ready_for_review
import one.zerosixteen.stackconnect.core.resources.ready_for_sale
import one.zerosixteen.stackconnect.core.resources.ready_for_testing
import one.zerosixteen.stackconnect.core.resources.ready_to_submit
import one.zerosixteen.stackconnect.core.resources.rejected
import one.zerosixteen.stackconnect.core.resources.rejected_by_app_review
import one.zerosixteen.stackconnect.core.resources.released_to_app_store
import one.zerosixteen.stackconnect.core.resources.removed_from_sale
import one.zerosixteen.stackconnect.core.resources.replaced
import one.zerosixteen.stackconnect.core.resources.replaced_with_new_version
import one.zerosixteen.stackconnect.core.resources.review_completed
import one.zerosixteen.stackconnect.core.resources.review_started
import one.zerosixteen.stackconnect.core.resources.revoked
import one.zerosixteen.stackconnect.core.resources.scheduled
import one.zerosixteen.stackconnect.core.resources.scheduled_release
import one.zerosixteen.stackconnect.core.resources.services
import one.zerosixteen.stackconnect.core.resources.submitted_for_review
import one.zerosixteen.stackconnect.core.resources.testing
import one.zerosixteen.stackconnect.core.resources.universal
import one.zerosixteen.stackconnect.core.resources.unknown
import one.zerosixteen.stackconnect.core.resources.unresolved_issues
import one.zerosixteen.stackconnect.core.resources.uses_third_party_content
import one.zerosixteen.stackconnect.core.resources.waiting_for_export_compliance
import one.zerosixteen.stackconnect.core.resources.waiting_for_review
import one.zerosixteen.stackconnect.core.resources.waiting_review

val AppStoreState.label: StatusLabel
    get() = when (this) {
        AppStoreState.PREPARE_FOR_SUBMISSION -> UiText.of(Res.string.prepare_for_submission) with StatusTone.INFO

        AppStoreState.READY_FOR_REVIEW -> UiText.of(Res.string.ready_for_review) with StatusTone.INFO

        AppStoreState.WAITING_FOR_REVIEW -> UiText.of(Res.string.waiting_for_review) with StatusTone.WARNING

        AppStoreState.IN_REVIEW -> UiText.of(Res.string.in_review_2677) with StatusTone.WARNING

        AppStoreState.WAITING_FOR_EXPORT_COMPLIANCE -> UiText.of(Res.string.waiting_for_export_compliance) with StatusTone.WARNING

        AppStoreState.PENDING_CONTRACT -> UiText.of(Res.string.pending_contract) with StatusTone.WARNING

        AppStoreState.PENDING_APPLE_RELEASE -> UiText.of(Res.string.pending_apple_release) with StatusTone.WARNING

        AppStoreState.PENDING_DEVELOPER_RELEASE -> UiText.of(Res.string.pending_developer_release) with StatusTone.WARNING

        AppStoreState.PROCESSING_FOR_APP_STORE -> UiText.of(Res.string.processing_for_app_store) with StatusTone.WARNING

        AppStoreState.ACCEPTED -> UiText.of(Res.string.accepted) with StatusTone.SUCCESS

        AppStoreState.PREORDER_READY_FOR_SALE -> UiText.of(Res.string.pre_order_ready_for_sale) with StatusTone.SUCCESS

        AppStoreState.READY_FOR_SALE -> UiText.of(Res.string.ready_for_sale) with StatusTone.SUCCESS

        AppStoreState.REJECTED -> UiText.of(Res.string.rejected) with StatusTone.ERROR

        AppStoreState.METADATA_REJECTED -> UiText.of(Res.string.metadata_rejected) with StatusTone.ERROR

        AppStoreState.INVALID_BINARY -> UiText.of(Res.string.invalid_binary) with StatusTone.ERROR

        AppStoreState.DEVELOPER_REJECTED -> UiText.of(Res.string.developer_rejected) with StatusTone.NEUTRAL

        AppStoreState.DEVELOPER_REMOVED_FROM_SALE, AppStoreState.REMOVED_FROM_SALE -> UiText.of(Res.string.removed_from_sale) with
            StatusTone.NEUTRAL

        AppStoreState.REPLACED_WITH_NEW_VERSION -> UiText.of(Res.string.replaced_with_new_version) with StatusTone.NEUTRAL

        AppStoreState.NOT_APPLICABLE -> UiText.of(Res.string.not_applicable) with StatusTone.NEUTRAL

        AppStoreState.UNKNOWN -> UiText.of(Res.string.unknown) with StatusTone.NEUTRAL
    }

/** How the history of an app tells the state. */
val AppStoreState.activity: UiText
    get() = when (this) {
        AppStoreState.READY_FOR_SALE -> UiText.of(Res.string.released_to_app_store)
        AppStoreState.PREPARE_FOR_SUBMISSION -> UiText.of(Res.string.preparing_for_submission)
        AppStoreState.REJECTED -> UiText.of(Res.string.rejected_by_app_review)
        AppStoreState.PREORDER_READY_FOR_SALE -> UiText.of(Res.string.pre_order_ready)
        else -> label.text
    }

/** The states of a review submission. */
object ReviewSubmissionStates {
    const val READY_FOR_REVIEW = "READY_FOR_REVIEW"
    const val WAITING_FOR_REVIEW = "WAITING_FOR_REVIEW"
    const val IN_REVIEW = "IN_REVIEW"
    const val UNRESOLVED_ISSUES = "UNRESOLVED_ISSUES"
    const val CANCELING = "CANCELING"
    const val COMPLETING = "COMPLETING"
    const val COMPLETE = "COMPLETE"

    fun label(state: String?): StatusLabel = when (state) {
        READY_FOR_REVIEW -> UiText.of(Res.string.ready_for_review) with StatusTone.WARNING
        WAITING_FOR_REVIEW -> UiText.of(Res.string.waiting_for_review) with StatusTone.WARNING
        IN_REVIEW -> UiText.of(Res.string.in_review_2677) with StatusTone.INFO
        UNRESOLVED_ISSUES -> UiText.of(Res.string.unresolved_issues) with StatusTone.ERROR
        CANCELING -> UiText.of(Res.string.canceling) with StatusTone.NEUTRAL
        COMPLETING -> UiText.of(Res.string.completing) with StatusTone.INFO
        COMPLETE -> UiText.of(Res.string.complete) with StatusTone.SUCCESS
        else -> unknownStatus(state)
    }

    /** In the list a submission nobody sent yet is a draft. */
    fun listLabel(state: String?): StatusLabel =
        if (state == READY_FOR_REVIEW) UiText.of(Res.string.draft) with StatusTone.WARNING else label(state)

    fun activity(state: String?): UiText = when (state) {
        IN_REVIEW -> UiText.of(Res.string.review_started)
        COMPLETE -> UiText.of(Res.string.review_completed)
        UNRESOLVED_ISSUES -> UiText.of(Res.string.issues_found)
        CANCELING -> UiText.of(Res.string.canceling_review)
        READY_FOR_REVIEW -> UiText.of(Res.string.ready_for_review)
        else -> UiText.of(Res.string.submitted_for_review)
    }
}

/** Apple counts it toward the limit of unfinished submissions. */
val ReviewSubmissionModel.isUnfinished: Boolean get() = state != ReviewSubmissionStates.COMPLETE

val PhasedReleaseStatus.label: StatusLabel
    get() = when (this) {
        PhasedReleaseStatus.ACTIVE -> UiText.of(Res.string.active) with StatusTone.SUCCESS
        PhasedReleaseStatus.PAUSED -> UiText.of(Res.string.paused) with StatusTone.WARNING
        PhasedReleaseStatus.COMPLETE -> UiText.of(Res.string.complete) with StatusTone.NEUTRAL
        PhasedReleaseStatus.INACTIVE -> UiText.of(Res.string.inactive) with StatusTone.NEUTRAL
        PhasedReleaseStatus.UNKNOWN -> UiText.of(Res.string.unknown) with StatusTone.NEUTRAL
    }

/** Replaces the state of a version while its phased release runs. */
val PhasedReleaseModel.runningText: UiText?
    get() = currentDayNumber
        ?.takeIf { state == PhasedReleaseStatus.ACTIVE || state == PhasedReleaseStatus.PAUSED }
        ?.let { UiText.of(Res.string.phased_release_of_7_days, it) }

/** Apple's name of when a version goes out after its approval. */
enum class ReleaseType(val raw: String) {
    MANUAL("MANUAL"),
    AFTER_APPROVAL("AFTER_APPROVAL"),
    SCHEDULED("SCHEDULED"),
    ;

    val title: UiText
        get() = when (this) {
            MANUAL -> UiText.of(Res.string.manually_release_this_version)
            AFTER_APPROVAL -> UiText.of(Res.string.automatically_release_this_version)
            SCHEDULED -> UiText.of(Res.string.automatically_release_after_app_review)
        }

    val subtitle: UiText get() = if (this == SCHEDULED) UiText.of(Res.string.scheduled_release) else title

    val shortTitle: UiText
        get() = when (this) {
            MANUAL -> UiText.of(Res.string.manual)
            AFTER_APPROVAL -> UiText.of(Res.string.automatic)
            SCHEDULED -> UiText.of(Res.string.scheduled)
        }

    companion object {
        fun fromRaw(raw: String?): ReleaseType = entries.firstOrNull { it.raw == raw } ?: MANUAL
    }
}

/** Builds and TestFlight. */
object BuildStates {
    fun processing(state: String?): StatusLabel = when (state) {
        "VALID" -> UiText.of(Res.string.ready) with StatusTone.SUCCESS
        "PROCESSING" -> UiText.of(Res.string.processing) with StatusTone.WARNING
        "FAILED" -> UiText.of(Res.string.failed_031a) with StatusTone.ERROR
        "INVALID" -> UiText.of(Res.string.invalid) with StatusTone.ERROR
        else -> UiText.Plain(MISSING) with StatusTone.NEUTRAL
    }

    /** Whether testers can install it, inside the team or outside. */
    fun beta(state: String?): StatusLabel = when (state) {
        "READY_FOR_BETA_SUBMISSION" -> UiText.of(Res.string.ready_to_submit) with StatusTone.WARNING
        "WAITING_FOR_BETA_REVIEW" -> UiText.of(Res.string.waiting_review) with StatusTone.WARNING
        "IN_BETA_REVIEW" -> UiText.of(Res.string.in_review_2677) with StatusTone.INFO
        "BETA_REJECTED" -> UiText.of(Res.string.rejected) with StatusTone.ERROR
        "BETA_APPROVED" -> UiText.of(Res.string.approved_87b4) with StatusTone.SUCCESS
        "READY_FOR_BETA_TESTING" -> UiText.of(Res.string.ready_for_testing) with StatusTone.SUCCESS
        "IN_BETA_TESTING" -> UiText.of(Res.string.testing) with StatusTone.SUCCESS
        "MISSING_EXPORT_COMPLIANCE" -> UiText.of(Res.string.missing_export_compliance) with StatusTone.ERROR
        "IN_EXPORT_COMPLIANCE_REVIEW" -> UiText.of(Res.string.compliance_review) with StatusTone.INFO
        "EXPIRED" -> UiText.of(Res.string.expired) with StatusTone.NEUTRAL
        "PROCESSING" -> UiText.of(Res.string.processing) with StatusTone.WARNING
        "PROCESSING_EXCEPTION" -> UiText.of(Res.string.failed_031a) with StatusTone.ERROR
        else -> unknownStatus(state)
    }

    fun betaReview(state: String?): StatusLabel = when (state) {
        "WAITING_FOR_REVIEW" -> UiText.of(Res.string.waiting_review) with StatusTone.WARNING
        "IN_REVIEW" -> UiText.of(Res.string.in_review_2677) with StatusTone.INFO
        "REJECTED" -> UiText.of(Res.string.rejected) with StatusTone.ERROR
        "APPROVED" -> UiText.of(Res.string.approved_87b4) with StatusTone.SUCCESS
        else -> unknownStatus(state)
    }

    fun audience(raw: String?): UiText = when (raw) {
        "INTERNAL_ONLY" -> UiText.of(Res.string.internal_only)
        "APP_STORE_ELIGIBLE" -> UiText.of(Res.string.app_store_eligible)
        else -> UiText.Plain(raw ?: MISSING)
    }

    fun tester(state: String?): StatusLabel = when (state) {
        "INSTALLED" -> UiText.of(Res.string.installed) with StatusTone.SUCCESS
        "ACCEPTED" -> UiText.of(Res.string.accepted) with StatusTone.INFO
        "INVITED" -> UiText.of(Res.string.invited) with StatusTone.WARNING
        "NOT_INVITED" -> UiText.of(Res.string.not_invited) with StatusTone.NEUTRAL
        "REVOKED" -> UiText.of(Res.string.revoked) with StatusTone.ERROR
        else -> unknownStatus(state)
    }
}

/** The list of all builds. */
val BuildModel.label: StatusLabel
    get() = if (isExpired) UiText.of(Res.string.expired) with StatusTone.NEUTRAL else BuildStates.processing(processingState)

/** The builds of a TestFlight group: what the testers outside see counts once the build is processed. */
val BuildModel.betaLabel: StatusLabel
    get() = when {
        isExpired || (processingState != null && processingState != "VALID") -> label
        externalBuildState != null && externalBuildState != "NOT_APPLICABLE" -> BuildStates.beta(externalBuildState)
        else -> label
    }

/** The reply to a review of the App Store. */
fun reviewResponseLabel(state: String?): StatusLabel =
    if (state ==
        "PUBLISHED"
    ) {
        UiText.of(Res.string.published_2ef4) with StatusTone.SUCCESS
    } else {
        UiText.of(Res.string.pending) with StatusTone.WARNING
    }

fun accessibilityDeclarationLabel(state: String?): StatusLabel = when (state) {
    "DRAFT" -> UiText.of(Res.string.draft) with StatusTone.WARNING
    "PUBLISHED" -> UiText.of(Res.string.published_2ef4) with StatusTone.SUCCESS
    "REPLACED" -> UiText.of(Res.string.replaced) with StatusTone.NEUTRAL
    else -> unknownStatus(state)
}

fun contentRightsLabel(raw: String?): UiText = when (raw) {
    "DOES_NOT_USE_THIRD_PARTY_CONTENT" -> UiText.of(Res.string.no_third_party_content)
    "USES_THIRD_PARTY_CONTENT" -> UiText.of(Res.string.uses_third_party_content)
    else -> UiText.Plain(raw ?: MISSING)
}

object AgeRatings {
    val frequencies: List<String> = listOf("NONE", "INFREQUENT_OR_MILD", "FREQUENT_OR_INTENSE")
    val overrides: List<String> = listOf("NONE", "9PLUS", "13PLUS", "16PLUS", "18PLUS")

    fun frequency(raw: String?): UiText = when (raw) {
        "NONE" -> UiText.of(Res.string.none)
        "INFREQUENT_OR_MILD" -> UiText.of(Res.string.infrequent_or_mild)
        "FREQUENT_OR_INTENSE" -> UiText.of(Res.string.frequent_or_intense)
        else -> UiText.Plain(raw ?: MISSING)
    }

    /** `NINE_PLUS` → 9+. The raw value of a rating Apple added later. */
    fun rating(raw: String?): UiText = when (raw) {
        null -> UiText.Plain(MISSING)
        "NONE" -> UiText.of(Res.string.none)
        else -> UiText.Plain(ages[raw.substringBefore("_PLUS").substringBefore("PLUS")]?.let { "$it+" } ?: raw)
    }

    private val ages = mapOf(
        "FOUR" to 4,
        "NINE" to 9,
        "TWELVE" to 12,
        "THIRTEEN" to 13,
        "SIXTEEN" to 16,
        "SEVENTEEN" to 17,
        "EIGHTEEN" to 18,
        "9" to 9,
        "13" to 13,
        "16" to 16,
        "18" to 18,
    )
}

/** Names of platforms: not translated. */
object Platforms {
    fun name(raw: String?): UiText = when (raw) {
        "IOS" -> UiText.Plain("iOS")
        "MAC_OS", "MACOS" -> UiText.Plain("macOS")
        "TV_OS", "TVOS" -> UiText.Plain("tvOS")
        "VISION_OS", "XROS" -> UiText.Plain("visionOS")
        else -> UiText.of(Res.string.other)
    }

    /** iOS, macOS, tvOS, visionOS, then the others. */
    fun order(raw: String?): Int = when (raw) {
        "IOS" -> 0
        "MAC_OS", "MACOS" -> 1
        "TV_OS", "TVOS" -> 2
        "VISION_OS", "XROS" -> 3
        else -> 4
    }

    /** Certificates and identifiers have two more. */
    fun signingName(raw: String?): UiText = when (raw) {
        "IOS" -> UiText.Plain("iOS")
        "MAC_OS" -> UiText.Plain("macOS")
        "UNIVERSAL" -> UiText.of(Res.string.universal)
        "SERVICES" -> UiText.of(Res.string.services)
        else -> UiText.Plain(raw ?: MISSING)
    }

    /** An identifier for iOS serves every device but the Mac. */
    fun identifierName(raw: String?): UiText = if (raw == "IOS") UiText.Plain("iOS, tvOS, watchOS, visionOS") else signingName(raw)
}
