package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** Which side of a diff a line comment sits on. */
@Serializable(with = CodeReviewLineSide.Serializer::class)
enum class CodeReviewLineSide(override val raw: String) : RawValued {
    OLD("old"),
    NEW("new"),
    ;

    internal object Serializer : RawEnumSerializer<CodeReviewLineSide>("CodeReviewLineSide", entries, NEW)

    companion object {
        fun fromRaw(raw: String?): CodeReviewLineSide = Serializer.fromRaw(raw)
    }
}

/**
 * Where a line comment sits: a file, the line's numbers before / after the change and the side it belongs to.
 * Built from a diff row (`init?(line:file:)`), mapped to each host's form by the adapters (GitHub `line` +
 * `side`, GitLab `position` with `old_line` / …
 */
@Serializable
data class CodeReviewLinePosition(
    /** The file's path after the change, no leading slash. */
    val path: String,
    /** The path before a rename, else null (GitLab `old_path`). */
    val oldPath: String? = null,
    /** The line's number before the change; null for an added line. */
    val oldLine: Int? = null,
    /** The line's number after the change; null for a removed line. */
    val newLine: Int? = null,
    val side: CodeReviewLineSide,
)

/** A line comment kept on the device until the review is submitted. */
@Serializable
data class CodeReviewDraftComment(
    val id: String,
    val position: CodeReviewLinePosition,
    val body: String,
    val createdAt: Instant,
)

/**
 * The pending review of one pull request (line comments and the summary), kept on the device per account /
 * repository / pull request (`CodeReviewDraftStore`) and dropped after a successful submit.
 */
@Serializable
data class CodeReviewDraft(
    val comments: List<CodeReviewDraftComment> = emptyList(),
    val summary: String,
    val updatedAt: Instant? = null,
)
