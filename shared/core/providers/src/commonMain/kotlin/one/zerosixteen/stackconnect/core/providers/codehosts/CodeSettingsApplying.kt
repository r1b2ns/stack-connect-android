package one.zerosixteen.stackconnect.core.providers.codehosts

import one.zerosixteen.stackconnect.core.model.CodeHostSettings
import one.zerosixteen.stackconnect.core.model.CodeRepositorySettings
import one.zerosixteen.stackconnect.core.model.CodeSettingChange
import one.zerosixteen.stackconnect.core.model.CodeSettingFlagValue
import one.zerosixteen.stackconnect.core.model.GitHubSettings
import one.zerosixteen.stackconnect.core.model.GitLabFeatureAccess
import one.zerosixteen.stackconnect.core.model.GitLabSettings

/** The settings after [change], as `code_settings_applying` of the core does for the hosts it knows. */
@Suppress("CyclomaticComplexMethod")
fun CodeRepositorySettings.applying(change: CodeSettingChange): CodeRepositorySettings = when (change) {
    is CodeSettingChange.Name -> copy(name = change.value)

    is CodeSettingChange.Description -> copy(description = change.value)

    is CodeSettingChange.Homepage -> copy(homepage = change.value)

    is CodeSettingChange.Topics -> copy(topics = change.values)

    is CodeSettingChange.DefaultBranch -> copy(defaultBranch = change.value)

    is CodeSettingChange.Visibility -> copy(visibility = change.value)

    is CodeSettingChange.Archived -> copy(isArchived = change.value)

    is CodeSettingChange.Flag -> copy(flags = flags.with(change))

    is CodeSettingChange.GitHubMerge -> withGitHub { it.copy(merge = change.settings) }

    is CodeSettingChange.GitLabMerge -> withGitLab { it.copy(mergeMethod = change.method) }

    is CodeSettingChange.GitLabSquash -> withGitLab { it.copy(squashOption = change.option) }

    is CodeSettingChange.GitLabAccess -> withGitLab { settings ->
        val changed = GitLabFeatureAccess(change.feature, change.level)
        settings.copy(features = settings.features.map { if (it.feature == change.feature) changed else it })
    }
}

private fun List<CodeSettingFlagValue>.with(change: CodeSettingChange.Flag): List<CodeSettingFlagValue> {
    val changed = CodeSettingFlagValue(change.flag, change.isOn)
    return if (any { it.flag == change.flag }) map { if (it.flag == change.flag) changed else it } else this + changed
}

private fun CodeRepositorySettings.withGitHub(change: (GitHubSettings) -> GitHubSettings) =
    (hostSettings as? CodeHostSettings.GitHub)?.let { copy(hostSettings = CodeHostSettings.GitHub(change(it.settings))) } ?: this

private fun CodeRepositorySettings.withGitLab(change: (GitLabSettings) -> GitLabSettings) =
    (hostSettings as? CodeHostSettings.GitLab)?.let { copy(hostSettings = CodeHostSettings.GitLab(change(it.settings))) } ?: this
