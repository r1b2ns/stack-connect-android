package one.zerosixteen.stackconnect.feature.code.merge

import one.zerosixteen.stackconnect.core.designsystem.code.MergeMethod
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeMergeMethod
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.code_merge_button
import one.zerosixteen.stackconnect.core.resources.code_merge_button_azure
import one.zerosixteen.stackconnect.core.resources.code_merge_bypass_confirm
import one.zerosixteen.stackconnect.core.resources.code_merge_bypass_confirm_azure
import one.zerosixteen.stackconnect.core.resources.code_merge_confirm_fast_forward
import one.zerosixteen.stackconnect.core.resources.code_merge_confirm_rebase
import one.zerosixteen.stackconnect.core.resources.code_merge_confirm_semi_linear
import one.zerosixteen.stackconnect.core.resources.code_merge_confirm_squash
import one.zerosixteen.stackconnect.core.resources.code_merge_error_queued
import one.zerosixteen.stackconnect.core.resources.code_merge_error_still_processing
import one.zerosixteen.stackconnect.core.resources.code_merge_method_fast_forward
import one.zerosixteen.stackconnect.core.resources.code_merge_method_fast_forward_help
import one.zerosixteen.stackconnect.core.resources.code_merge_method_merge
import one.zerosixteen.stackconnect.core.resources.code_merge_method_merge_commit
import one.zerosixteen.stackconnect.core.resources.code_merge_method_merge_help_azure
import one.zerosixteen.stackconnect.core.resources.code_merge_method_merge_help_github
import one.zerosixteen.stackconnect.core.resources.code_merge_method_merge_help_gitlab
import one.zerosixteen.stackconnect.core.resources.code_merge_method_rebase
import one.zerosixteen.stackconnect.core.resources.code_merge_method_rebase_help
import one.zerosixteen.stackconnect.core.resources.code_merge_method_rebase_help_azure
import one.zerosixteen.stackconnect.core.resources.code_merge_method_semi_linear
import one.zerosixteen.stackconnect.core.resources.code_merge_method_semi_linear_help
import one.zerosixteen.stackconnect.core.resources.code_merge_method_squash
import one.zerosixteen.stackconnect.core.resources.code_merge_method_squash_help
import one.zerosixteen.stackconnect.feature.code.pulls.MergeProgress
import org.jetbrains.compose.resources.StringResource

internal fun MergeProgress.text(host: CodeHostKind): UiText = when (this) {
    MergeProgress.PROCESSING -> UiText.of(Res.string.code_merge_error_still_processing, host.displayName)
    MergeProgress.QUEUED -> UiText.of(Res.string.code_merge_error_queued, host.displayName)
}

internal fun CodeMergeMethod.title(host: CodeHostKind): StringResource = when (this) {
    CodeMergeMethod.MERGE -> if (host ==
        CodeHostKind.GITHUB
    ) {
        Res.string.code_merge_method_merge_commit
    } else {
        Res.string.code_merge_method_merge
    }

    CodeMergeMethod.SQUASH -> Res.string.code_merge_method_squash

    CodeMergeMethod.REBASE -> Res.string.code_merge_method_rebase

    CodeMergeMethod.REBASE_MERGE -> Res.string.code_merge_method_semi_linear

    CodeMergeMethod.FAST_FORWARD -> Res.string.code_merge_method_fast_forward
}

internal fun CodeMergeMethod.help(host: CodeHostKind, targetBranch: String): UiText = when (this) {
    CodeMergeMethod.MERGE -> {
        UiText.of(
            when (host) {
                CodeHostKind.GITLAB -> Res.string.code_merge_method_merge_help_gitlab
                CodeHostKind.AZURE_DEV_OPS -> Res.string.code_merge_method_merge_help_azure
                else -> Res.string.code_merge_method_merge_help_github
            },
        )
    }

    CodeMergeMethod.SQUASH -> {
        UiText.of(Res.string.code_merge_method_squash_help, targetBranch)
    }

    CodeMergeMethod.REBASE -> {
        val isAzure = host == CodeHostKind.AZURE_DEV_OPS
        UiText.of(if (isAzure) Res.string.code_merge_method_rebase_help_azure else Res.string.code_merge_method_rebase_help, targetBranch)
    }

    CodeMergeMethod.REBASE_MERGE -> {
        UiText.of(Res.string.code_merge_method_semi_linear_help, targetBranch)
    }

    CodeMergeMethod.FAST_FORWARD -> {
        UiText.of(Res.string.code_merge_method_fast_forward_help, targetBranch)
    }
}

internal fun CodeMergeMethod.confirmText(host: CodeHostKind, bypasses: Boolean): StringResource = when {
    host == CodeHostKind.AZURE_DEV_OPS -> if (bypasses) Res.string.code_merge_bypass_confirm_azure else Res.string.code_merge_button_azure
    bypasses -> Res.string.code_merge_bypass_confirm
    this == CodeMergeMethod.MERGE -> Res.string.code_merge_button
    this == CodeMergeMethod.SQUASH -> Res.string.code_merge_confirm_squash
    this == CodeMergeMethod.REBASE -> Res.string.code_merge_confirm_rebase
    this == CodeMergeMethod.REBASE_MERGE -> Res.string.code_merge_confirm_semi_linear
    else -> Res.string.code_merge_confirm_fast_forward
}

internal val CodeMergeMethod.diagram: MergeMethod
    get() = when (this) {
        CodeMergeMethod.MERGE -> MergeMethod.MERGE_COMMIT
        CodeMergeMethod.SQUASH -> MergeMethod.SQUASH
        CodeMergeMethod.REBASE -> MergeMethod.REBASE
        CodeMergeMethod.REBASE_MERGE -> MergeMethod.SEMI_LINEAR
        CodeMergeMethod.FAST_FORWARD -> MergeMethod.FAST_FORWARD
    }

internal val CodeMergeMethod.key: String
    get() = when (this) {
        CodeMergeMethod.MERGE -> "merge"
        CodeMergeMethod.SQUASH -> "squash"
        CodeMergeMethod.REBASE -> "rebase"
        CodeMergeMethod.REBASE_MERGE -> "rebase_merge"
        CodeMergeMethod.FAST_FORWARD -> "fast_forward"
    }
