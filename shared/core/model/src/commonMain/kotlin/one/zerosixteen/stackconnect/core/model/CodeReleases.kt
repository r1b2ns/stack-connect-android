package one.zerosixteen.stackconnect.core.model

import kotlin.time.Instant

/** A file attached to a release. */
data class CodeReleaseAsset(
    val id: String,
    val name: String,
    val sizeBytes: Long? = null,
    val downloadCount: Long? = null,
    val downloadUrl: String? = null,
    /** An archive of the source, made by the host. */
    val isSourceArchive: Boolean = false,
)

data class CodeRelease(
    /** GitHub's numeric id; the tag on GitLab. */
    val id: String,
    val tagName: String,
    /** `null` when empty: the tag stands for it. */
    val name: String? = null,
    /** Markdown. */
    val body: String? = null,
    val author: String? = null,
    val publishedAt: Instant? = null,
    val isPrerelease: Boolean = false,
    val isDraft: Boolean = false,
    /** The newest published one that is not a prerelease. */
    val isLatest: Boolean = false,
    val commitSha: String? = null,
    val assets: List<CodeReleaseAsset> = emptyList(),
    val webUrl: String? = null,
)

/** A release to create. The options are per host. */
data class CodeReleaseDraft(
    val tagName: String,
    /** The branch or SHA a new tag is created from; `null` uses the existing tag. */
    val newTagTarget: String? = null,
    val name: String,
    /** Markdown. */
    val notes: String,
    /** GitHub. */
    val isDraft: Boolean = false,
    /** GitHub. */
    val isPrerelease: Boolean = false,
    /** GitHub. A draft or a prerelease is never the latest. */
    val makeLatest: Boolean = false,
    /** GitLab: the new tag's message; `null` for a lightweight tag. */
    val tagMessage: String? = null,
    /** GitLab. */
    val milestones: List<String> = emptyList(),
    /** GitLab: a future date makes it an upcoming release. */
    val releasedAt: Instant? = null,
    /** GitLab. */
    val links: List<CodeReleaseLink> = emptyList(),
)

/** A file link of a GitLab release. */
data class CodeReleaseLink(val name: String, val url: String, val kind: CodeReleaseLinkKind)

enum class CodeReleaseLinkKind { OTHER, PACKAGE, IMAGE, RUNBOOK }

/** What notes are generated for. */
data class CodeReleaseNotesRequest(
    val tagName: String,
    /** The branch a new tag is created from; `null` for an existing tag. */
    val target: String? = null,
    val previousTag: String? = null,
)
