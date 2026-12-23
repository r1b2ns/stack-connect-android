package one.zerosixteen.stackconnect.core.model

/** One entry of a directory. */
data class CodeTreeEntry(
    val name: String,
    /** From the root, without a leading slash. */
    val path: String,
    val kind: CodeTreeEntryKind,
    /** In bytes, when the listing says (GitHub). */
    val sizeBytes: Long? = null,
    val webUrl: String? = null,
)

enum class CodeTreeEntryKind {
    DIRECTORY,
    FILE,
    SYMLINK,

    /** Another repository pinned at a commit: not browsable here. */
    SUBMODULE,
}

data class CodeFileContent(val path: String, val body: CodeFileBody, val webUrl: String? = null)

sealed interface CodeFileBody {
    data class Text(val text: String) : CodeFileBody

    /** Not UTF-8 text. */
    data object Binary : CodeFileBody

    /** Over 512 KB. */
    data object TooLarge : CodeFileBody
}

data class CodeReadme(
    /** `README.md`, `docs/README.md`. */
    val path: String,
    /** Markdown, usually; its first 200,000 characters. */
    val text: String,
    val webUrl: String? = null,
)
