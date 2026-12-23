package one.zerosixteen.stackconnect.core.providers.codehosts.core

import one.zerosixteen.stackconnect.core.model.CodeFileBody
import one.zerosixteen.stackconnect.core.model.CodeFileContent
import one.zerosixteen.stackconnect.core.model.CodeReadme
import one.zerosixteen.stackconnect.core.model.CodeTreeEntry
import one.zerosixteen.stackconnect.core.model.CodeTreeEntryKind
import io.github.r1b2ns.stackcore.CodeFileBody as CoreCodeFileBody
import io.github.r1b2ns.stackcore.CodeFileContent as CoreCodeFileContent
import io.github.r1b2ns.stackcore.CodeReadme as CoreCodeReadme
import io.github.r1b2ns.stackcore.CodeTreeEntry as CoreCodeTreeEntry
import io.github.r1b2ns.stackcore.CodeTreeEntryKind as CoreCodeTreeEntryKind

fun CoreCodeTreeEntry.toModel() = CodeTreeEntry(
    name = name,
    path = path,
    kind = kind.toModel(),
    sizeBytes = sizeBytes,
    webUrl = webUrl,
)

fun CoreCodeTreeEntryKind.toModel(): CodeTreeEntryKind = when (this) {
    CoreCodeTreeEntryKind.DIRECTORY -> CodeTreeEntryKind.DIRECTORY
    CoreCodeTreeEntryKind.FILE -> CodeTreeEntryKind.FILE
    CoreCodeTreeEntryKind.SYMLINK -> CodeTreeEntryKind.SYMLINK
    CoreCodeTreeEntryKind.SUBMODULE -> CodeTreeEntryKind.SUBMODULE
}

fun CoreCodeFileContent.toModel() = CodeFileContent(path, body.toModel(), webUrl)

fun CoreCodeFileBody.toModel(): CodeFileBody = when (this) {
    is CoreCodeFileBody.Text -> CodeFileBody.Text(text)
    CoreCodeFileBody.Binary -> CodeFileBody.Binary
    CoreCodeFileBody.TooLarge -> CodeFileBody.TooLarge
}

fun CoreCodeReadme.toModel() = CodeReadme(path, text, webUrl)
