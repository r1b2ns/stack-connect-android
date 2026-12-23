package one.zerosixteen.stackconnect.feature.code.merge

import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeMergeMethod
import one.zerosixteen.stackconnect.core.model.CodePullRequestDetail
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.list.host

/** What the host writes when the person writes nothing: it shows in the fields, and is not sent unless it changed. */
internal data class MergeMessage(val title: String, val body: String = "")

internal fun CodePullRequestDetail.message(target: RepositoryRef, method: CodeMergeMethod): MergeMessage = when (target.host) {
    CodeHostKind.GITLAB -> MergeMessage(
        if (method == CodeMergeMethod.SQUASH) {
            title
        } else {
            "Merge branch '$sourceBranch' into '$targetBranch'\n\n$title\n\nSee merge request ${target.path}!$number"
        },
    )

    CodeHostKind.AZURE_DEV_OPS -> MergeMessage("Merged PR $number: $title")

    else -> when {
        method == CodeMergeMethod.SQUASH -> MergeMessage("$title (#$number)")

        // The owner of a fork is not known here: GitHub writes it.
        isFromFork -> MergeMessage("", title)

        else -> MergeMessage("Merge pull request #$number from ${target.path.substringBefore('/')}/$sourceBranch", title)
    }
}

/** GitHub has a title and a description, the others one message. */
internal val CodeHostKind.hasMergeTitle: Boolean get() = this == CodeHostKind.GITHUB
