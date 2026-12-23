package one.zerosixteen.stackconnect.feature.code.settings

import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.analytics.AnalyticsTracker
import one.zerosixteen.stackconnect.core.analytics.analytics
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsParameterKey
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsScreen
import one.zerosixteen.stackconnect.core.common.AppError
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.errorOrNull
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.map
import one.zerosixteen.stackconnect.core.common.onFailure
import one.zerosixteen.stackconnect.core.common.onSuccess
import one.zerosixteen.stackconnect.core.model.AzureBranchPolicies
import one.zerosixteen.stackconnect.core.model.AzureDevOpsSettings
import one.zerosixteen.stackconnect.core.model.AzureMergeType
import one.zerosixteen.stackconnect.core.model.CodeBranchRules
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostSettings
import one.zerosixteen.stackconnect.core.model.CodeRepository
import one.zerosixteen.stackconnect.core.model.CodeRepositorySettings
import one.zerosixteen.stackconnect.core.model.CodeRepositoryVisibility
import one.zerosixteen.stackconnect.core.model.CodeSettingChange
import one.zerosixteen.stackconnect.core.model.CodeSettingsAccess
import one.zerosixteen.stackconnect.core.model.CodeSettingsPermission
import one.zerosixteen.stackconnect.core.model.GitHubMergeSettings
import one.zerosixteen.stackconnect.core.model.GitHubSettings
import one.zerosixteen.stackconnect.core.model.GitLabSettings
import one.zerosixteen.stackconnect.core.model.branchName
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.model.id
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnection
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostErrors.Operation
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRules
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.providers.codehosts.codeRepositoryIdsMatch
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_error_not_admin
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_error_plan
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_save_failed
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_saved
import one.zerosixteen.stackconnect.core.resources.code_repositories_import_toast
import one.zerosixteen.stackconnect.core.resources.code_repositories_stop_importing_toast
import one.zerosixteen.stackconnect.core.resources.try_again
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryRepository
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.Part
import one.zerosixteen.stackconnect.feature.code.common.Problem
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.RepositoryViewModel
import one.zerosixteen.stackconnect.feature.code.common.lacksPermission
import one.zerosixteen.stackconnect.feature.code.common.toProblem
import one.zerosixteen.stackconnect.feature.code.diff.change
import one.zerosixteen.stackconnect.feature.code.home.shown
import one.zerosixteen.stackconnect.feature.code.list.toImportProblem
import one.zerosixteen.stackconnect.feature.code.refs.RefRow
import one.zerosixteen.stackconnect.feature.code.refs.toRow
import org.jetbrains.compose.resources.StringResource

/** What is being edited apart from the list. A draft changes nothing until it is saved. */
sealed interface SettingsEditor {
    data class Text(val field: SettingText, val value: String, val isInvalid: Boolean = false) : SettingsEditor

    data class Topics(val original: List<String>, val topics: List<String> = original, val isInvalid: Boolean = false) : SettingsEditor

    data class DefaultBranch(val original: String?, val selected: String? = original, val isMissing: Boolean = false) : SettingsEditor

    data class MergeMethods(val original: GitHubMergeSettings, val draft: GitHubMergeSettings = original, val isLastOne: Boolean = false) :
        SettingsEditor

    data class Protection(
        /** `null`: a new protected branch of GitLab, named here. */
        val branch: String?,
        val rules: Part<CodeBranchRules> = Part(),
        /** As the host has them; `null` when the branch has none. */
        val original: CodeBranchRules? = null,
        val needsPaidPlan: Boolean = false,
        val nameIssue: NameIssue? = null,
    ) : SettingsEditor {
        enum class NameIssue { INVALID, TAKEN }
    }

    data class MergeTypes(
        val branch: String,
        val original: Set<AzureMergeType>?,
        val draft: Set<AzureMergeType>? = original,
        val isLastOne: Boolean = false,
    ) : SettingsEditor

    data class Visibility(
        val original: CodeRepositoryVisibility?,
        val options: List<CodeRepositoryVisibility>,
        val selected: CodeRepositoryVisibility? = original,
        /** The name typed is not the repository's. */
        val isRefused: Boolean = false,
    ) : SettingsEditor

    val hasChanges: Boolean
        get() = when (this) {
            is Text -> false
            is Topics -> topics != original
            is DefaultBranch -> selected != original
            is MergeMethods -> draft != original
            is Protection -> rules.value != null && rules.value != (original ?: rules.value.takeIf { branch != null })
            is MergeTypes -> draft != original
            is Visibility -> selected != original
        }
}

@Immutable
data class SettingsState(
    val host: CodeHostKind,
    val owner: String,
    val settings: Part<CodeRepositorySettings> = Part(),
    /** The page of its settings on the host. */
    val webUrl: String? = null,
    val repositoryUrl: String? = null,
    /** The rulesets of GitHub, which only its website changes. */
    val rulesetsUrl: String? = null,
    val isRefreshing: Boolean = false,
    /** Rows on their way to the host. */
    val saving: Set<String> = emptySet(),
    /** Rows whose last change was undone. */
    val failed: Set<String> = emptySet(),
    val access: CodeSettingsAccess = CodeSettingsAccess.CAN_EDIT,
    /** The branch of Azure DevOps whose policies show. */
    val policyBranch: String? = null,
    val policies: Part<AzureBranchPolicies> = Part(),
    val branches: Part<List<RefRow>> = Part(),
    /** `null` while the app cannot tell. */
    val isImported: Boolean? = null,
    val isImporting: Boolean = false,
    val editor: SettingsEditor? = null,
    val isSavingEditor: Boolean = false,
) {
    /** An archived repository only takes to be brought back. */
    fun canEdit(permission: CodeSettingsPermission? = null): Boolean {
        val settings = settings.value ?: return false
        return access == CodeSettingsAccess.CAN_EDIT && !settings.isArchived && permission !in settings.deniedPermissions
    }

    fun canArchive(): Boolean {
        val settings = settings.value ?: return false
        return access == CodeSettingsAccess.CAN_EDIT && settings.canArchive && CodeSettingsPermission.DISABLE !in settings.deniedPermissions
    }

    val visibility: CodeRepositoryVisibility? get() = settings.value?.visibility
}

/**
 * The settings of a repository. Each is saved on its own: it shows at once, and goes back when the host refuses it. Two
 * rows may be on their way at the same time, the same row never twice.
 */
@Suppress("TooManyFunctions")
class SettingsViewModel(
    target: RepositoryRef,
    hosts: CodeHosts,
    private val repositories: CodeRepositoryRepository,
    private val rules: CodeHostRules,
    tracker: AnalyticsTracker,
) : RepositoryViewModel(hosts, tracker, AnalyticsScreen.CODE_REPOSITORY_SETTINGS, target) {
    private data class Content(
        /** What the host has. */
        val settings: Part<CodeRepositorySettings> = Part(),
        /** By row, what was asked for and not answered yet. */
        val pending: Map<String, CodeSettingChange> = emptyMap(),
        val policies: Part<AzureBranchPolicies> = Part(),
        val pendingPolicies: Map<String, (AzureBranchPolicies) -> AzureBranchPolicies> = emptyMap(),
        val screen: SettingsState,
    )

    private val content = MutableStateFlow(Content(screen = SettingsState(host, target.path.substringBeforeLast('/', ""))))
    private val isImported =
        repositories.observe(accountId).map { items -> items.any { codeRepositoryIdsMatch(it.repository.id, hosts.current(target).id) } }

    val state: StateFlow<SettingsState> = combine(content, hosts.observe(target), isImported) { content, item, isImported ->
        val shown = content.settings.value?.let { settings ->
            content.pending.values.fold(settings) { known, change -> rules.settingsApplying(known, change) }
        }
        val policies = content.policies.value?.let { content.pendingPolicies.values.fold(it) { known, change -> change(known) } }
        content.screen.copy(
            settings = content.settings.copy(value = shown),
            policies = content.policies.copy(value = policies),
            webUrl = item?.repository?.webUrl?.let(::settingsAddress),
            repositoryUrl = item?.repository?.webUrl,
            rulesetsUrl = item
                ?.repository
                ?.webUrl
                ?.takeIf { host == CodeHostKind.GITHUB }
                ?.let { "$it/settings/rules" },
            saving = content.pending.keys + content.pendingPolicies.keys + content.screen.saving,
            isImported = isImported,
        )
    }.stateIn(viewModelScope, whileShown, content.value.screen)

    /** Two saves of the policies at once would each undo the other: they are sent whole. */
    private val policyWrites = Mutex()
    private var policyJob: Job? = null

    init {
        load()
        viewModelScope.launch { hosts.newTokens(accountId).collect { load() } }
    }

    private fun settingsAddress(web: String): String = when (host) {
        CodeHostKind.GITHUB -> "$web/settings"
        CodeHostKind.GITLAB -> "$web/-/edit"
        else -> if (PROJECT_MARK in web) web.substringBefore(PROJECT_MARK) + "/_settings/repositories" else web
    }

    private fun screen(change: (SettingsState) -> SettingsState) = content.update { it.copy(screen = change(it.screen)) }

    fun load(): Job {
        content.update { it.copy(settings = it.settings.loading()) }
        return viewModelScope.launch {
            val isRefused = CodeHostWrite.SETTINGS in hosts
                .connection(accountId)
                .getOrNull()
                ?.deniedWrites
                ?.value
                .orEmpty()
            val read = ask { settings.read(it) }
            content.update { it.copy(settings = it.settings.with(read, host)) }
            val settings = read.getOrNull() ?: return@launch
            val access = settings.access.takeUnless { isRefused && it == CodeSettingsAccess.CAN_EDIT } ?: CodeSettingsAccess.READ_ONLY_TOKEN
            screen { it.copy(access = access, failed = emptySet()) }
            if (host == CodeHostKind.AZURE_DEV_OPS) {
                val branch = content.value.screen.policyBranch ?: settings.defaultBranch
                launch { loadBranches() }
                if (branch != null) loadPolicies(branch)
            }
        }
    }

    fun refresh() {
        if (content.value.screen.isRefreshing) return
        screen { it.copy(isRefreshing = true) }
        viewModelScope.launch {
            load().join()
            screen { it.copy(isRefreshing = false) }
            val hasFailed = content.value.settings.problem != null
            track(AnalyticsAction.REFRESH, if (hasFailed) Outcome.Failure(AppError.Unknown()) else Outcome.Success(Unit))
        }
    }

    private suspend fun loadBranches() {
        screen { it.copy(branches = it.branches.loading()) }
        val branches = ask { history.branches(it) }.map { list -> list.map { branch -> branch.toRow() } }
        screen { it.copy(branches = it.branches.with(branches, host)) }
    }

    // Settings that save as they change

    fun change(change: CodeSettingChange) {
        viewModelScope.launch { save(change) { retry(it) { change(change) } } }
    }

    /** @param onFailure tells the user; the row is back at the old value already. */
    private suspend fun save(change: CodeSettingChange, onFailure: (Problem) -> Unit): Boolean = withContext(NonCancellable) {
        val key = change.key
        if (!start(key) { it.copy(pending = it.pending + (key to change)) }) return@withContext false
        val outcome = send { settings.apply(it, change) }
        val saved = if (outcome is Outcome.Success) {
            content.value.settings.value
                ?.let { rules.settingsApplying(it, change) }
        } else {
            null
        }
        content.update { it.copy(settings = it.settings.copy(value = saved ?: it.settings.value), pending = it.pending - key) }
        track(AnalyticsAction.CHANGE_REPOSITORY_SETTING, outcome, mapOf(AnalyticsParameterKey.SETTING to key.analytics))
        when (outcome) {
            is Outcome.Success -> {
                follow(change)
                tell(UiText.of(Res.string.code_repo_settings_saved, host.displayName))
            }

            is Outcome.Failure -> {
                refused(key, outcome.error, onFailure)
            }
        }
        outcome is Outcome.Success
    }

    /** One write for a row at a time. */
    private fun start(key: String, change: (Content) -> Content): Boolean {
        val before = content.getAndUpdate { if (key in it.pending || key in it.pendingPolicies) it else change(it) }
        if (key in before.pending || key in before.pendingPolicies) return false
        screen { it.copy(failed = it.failed - key) }
        return true
    }

    /** A token that was refused once is not tried again until it is replaced. */
    private suspend fun <T> send(change: suspend CodeHostConnection.(CodeRepository) -> Outcome<T>): Outcome<T> =
        ask { if (CodeHostWrite.SETTINGS in deniedWrites.value) Outcome.Failure(AppError.Forbidden()) else change(it) }

    private fun refused(key: String, error: AppError, onFailure: (Problem) -> Unit) {
        val isNotAdmin = (error as? AppError.Refused)?.reason == AppError.Refused.Reason.NOT_ADMIN
        screen {
            it.copy(
                failed = it.failed + key,
                access = when {
                    error.lacksPermission -> CodeSettingsAccess.READ_ONLY_TOKEN
                    isNotAdmin -> CodeSettingsAccess.NOT_ADMIN
                    else -> it.access
                },
                // Nothing in it can be saved any more.
                editor = it.editor.takeUnless { error.lacksPermission || isNotAdmin },
            )
        }
        when {
            error.lacksPermission -> showRefusal(error, host, CodeHostWrite.SETTINGS, Operation.SETTINGS)

            isNotAdmin -> show(
                Problem(UiText.of(Res.string.code_repo_settings_error_not_admin), title = Res.string.code_repo_settings_save_failed),
            )

            else -> onFailure(problemOf(error))
        }
    }

    private fun problemOf(error: AppError): Problem {
        val problem = error.toProblem(host, Operation.SETTINGS).copy(title = Res.string.code_repo_settings_save_failed)
        val needsPlan = (error as? AppError.Refused)?.reason == AppError.Refused.Reason.PLAN_REQUIRED
        return if (needsPlan) problem.copy(text = UiText.of(Res.string.code_repo_settings_error_plan)) else problem
    }

    private fun retry(problem: Problem, again: () -> Unit) = offer(problem.text, UiText.of(Res.string.try_again)) {
        tap(AnalyticsButton.RETRY_REPOSITORY_SETTING)
        again()
    }

    /** The list and the screens of the repository show the same. On GitHub a name is part of the address. */
    private suspend fun follow(change: CodeSettingChange) {
        val repository = hosts.repository(target).getOrNull() ?: return
        val changed = when (change) {
            is CodeSettingChange.Name -> repository.renamed(change.value)
            is CodeSettingChange.Description -> repository.copy(summary = change.value.ifBlank { null })
            is CodeSettingChange.DefaultBranch -> repository.copy(defaultBranch = change.value)
            is CodeSettingChange.Visibility -> repository.copy(visibility = change.value)
            else -> return
        }
        val _ = hosts.changed(target, changed)
    }

    private fun CodeRepository.renamed(name: String): CodeRepository = if (host == CodeHostKind.GITHUB) {
        copy(
            name = name,
            fullPath = fullPath.substringBeforeLast('/') + "/" + name,
            webUrl = webUrl?.let { it.substringBeforeLast('/') + "/" + name },
        )
    } else {
        copy(name = name)
    }

    // The policies of a branch of Azure DevOps

    fun showPolicies(branch: String) {
        screen { it.copy(policyBranch = branch) }
        content.update { it.copy(policies = Part()) }
        policyJob?.cancel()
        policyJob = viewModelScope.launch { loadPolicies(branch) }
    }

    fun retryPolicies() {
        content.value.screen.policyBranch
            ?.let(::showPolicies)
    }

    private suspend fun loadPolicies(branch: String) {
        screen { it.copy(policyBranch = branch) }
        val policies = ask { settings.branchRules(it, branch) }.map { rules -> rules.policies ?: AzureBranchPolicies(branch) }
        content.update { if (it.screen.policyBranch == branch) it.copy(policies = it.policies.with(policies, host)) else it }
    }

    private val CodeBranchRules?.policies: AzureBranchPolicies? get() = (this as? CodeBranchRules.AzureDevOps)?.policies

    fun changePolicies(key: String, change: (AzureBranchPolicies) -> AzureBranchPolicies) {
        viewModelScope.launch { savePolicies(key, change) { problem -> retry(problem) { changePolicies(key, change) } } }
    }

    private suspend fun savePolicies(
        key: String,
        change: (AzureBranchPolicies) -> AzureBranchPolicies,
        onFailure: (Problem) -> Unit,
    ): Boolean = withContext(NonCancellable) {
        val branch = content.value.policies.value
            ?.branch
        if (branch == null || !start(key) { it.copy(pendingPolicies = it.pendingPolicies + (key to change)) }) return@withContext false
        val outcome = policyWrites.withLock {
            val known = content.value.policies.value
                ?.takeIf { it.branch == branch }
            // The user moved to another branch before this one was sent.
            if (known == null) {
                Outcome.Failure(AppError.Unknown())
            } else {
                send { settings.saveBranchRules(it, CodeBranchRules.AzureDevOps(change(known))) }.onSuccess { saved -> keep(saved) }
            }
        }
        content.update { it.copy(pendingPolicies = it.pendingPolicies - key) }
        track(AnalyticsAction.SAVE_BRANCH_PROTECTION, outcome)
        when (outcome) {
            is Outcome.Success -> tell(UiText.of(Res.string.code_repo_settings_saved, host.displayName))
            is Outcome.Failure -> refused(key, outcome.error, onFailure)
        }
        outcome is Outcome.Success
    }

    /** What the host has now, in the row of the branch and in its rules. */
    private fun keep(saved: CodeBranchRules) = content.update { content ->
        val own = content.settings.value ?: return@update content
        when (saved) {
            is CodeBranchRules.AzureDevOps -> content.copy(
                policies = if (content.policies.value?.branch == saved.policies.branch) Part(saved.policies, false) else content.policies,
                settings = content.settings.copy(
                    value = own.withAzure { it.copy(branchPolicyCounts = it.branchPolicyCounts.orEmpty() + saved.count()) },
                ),
            )

            is CodeBranchRules.GitLab -> content.copy(
                settings = content.settings.copy(
                    value = own.withGitLab { settings ->
                        val others = settings.protectedBranches.orEmpty()
                        val isKnown = others.any { it.name == saved.branch.name }
                        val branches = if (isKnown) {
                            others.map {
                                if (it.name ==
                                    saved.branch.name
                                ) {
                                    saved.branch
                                } else {
                                    it
                                }
                            }
                        } else {
                            others + saved.branch
                        }
                        settings.copy(protectedBranches = branches)
                    },
                ),
            )

            is CodeBranchRules.GitHub -> content.copy(
                settings = content.settings.copy(value = own.withGitHub { it.copy(defaultBranchProtection = saved.protection) }),
            )
        }
    }

    private fun CodeBranchRules.AzureDevOps.count(): Pair<String, Int> = policies.branch to policies.count

    // Editors

    fun open(editor: SettingsEditor) {
        tap(AnalyticsButton.REPOSITORY_SETTING_ROW)
        screen { it.copy(editor = editor) }
        when (editor) {
            is SettingsEditor.Protection -> loadProtection(editor.branch)
            is SettingsEditor.DefaultBranch -> viewModelScope.launch { loadBranches() }
            else -> Unit
        }
    }

    /** While the host works nothing closes the editor. */
    fun closeEditor() = screen { if (it.isSavingEditor) it else it.copy(editor = null) }

    fun edit(editor: SettingsEditor) = screen { if (it.editor == null || it.isSavingEditor) it else it.copy(editor = editor) }

    private inline fun <reified E : SettingsEditor> update(crossinline change: (E) -> SettingsEditor) =
        screen { state -> (state.editor as? E)?.let { state.copy(editor = change(it)) } ?: state }

    private fun loadProtection(branch: String?) {
        if (branch == null) {
            update<SettingsEditor.Protection> { it.copy(rules = Part(newRules(host, ""), isLoading = false)) }
            return
        }
        viewModelScope.launch {
            val read = ask { settings.branchRules(it, branch) }
            val needsPlan = (read.errorOrNull() as? AppError.Refused)?.reason == AppError.Refused.Reason.PLAN_REQUIRED
            update<SettingsEditor.Protection> { editor ->
                val rules = editor.rules.with(read.map { it ?: newRules(host, branch) }, host)
                if (editor.branch == branch) editor.copy(rules = rules, original = read.getOrNull(), needsPaidPlan = needsPlan) else editor
            }
        }
    }

    /** Reads again what the open editor needs. */
    fun retryEditor() {
        val editor = content.value.screen.editor
        if (editor is SettingsEditor.Protection) {
            edit(editor.copy(rules = editor.rules.loading()))
            loadProtection(editor.branch)
        } else {
            viewModelScope.launch { loadBranches() }
        }
    }

    /** @param text what is typed in a [SettingsEditor.Text], or the name that confirms a new visibility. */
    fun saveEditor(text: String = "") {
        when (val editor = content.value.screen.editor) {
            is SettingsEditor.Text -> saveText(editor, text)

            is SettingsEditor.Topics -> saveTopics(editor)

            is SettingsEditor.DefaultBranch -> when (val branch = editor.selected) {
                null -> edit(editor.copy(isMissing = true))
                else -> saveChange(editor, CodeSettingChange.DefaultBranch(branch))
            }

            is SettingsEditor.MergeMethods -> saveChange(editor, CodeSettingChange.GitHubMerge(editor.draft.normalized()))

            is SettingsEditor.Protection -> saveProtection(editor)

            is SettingsEditor.MergeTypes -> saveMergeTypes(editor)

            is SettingsEditor.Visibility -> saveVisibility(editor, text)

            null -> Unit
        }
    }

    private fun saveText(editor: SettingsEditor.Text, text: String) {
        val value = editor.field.accepted(text)
        when (value) {
            null -> edit(editor.copy(isInvalid = true))
            editor.value -> closeEditor()
            else -> fromEditor { onFailure -> save(editor.field.change(value), onFailure) }
        }
    }

    private fun saveTopics(editor: SettingsEditor.Topics) = saveChange(editor, CodeSettingChange.Topics(editor.topics))

    private fun saveChange(editor: SettingsEditor, change: CodeSettingChange) {
        if (editor.hasChanges) fromEditor { save(change, it) } else closeEditor()
    }

    private fun saveMergeTypes(editor: SettingsEditor.MergeTypes) {
        if (!editor.hasChanges) return closeEditor()
        fromEditor { onFailure -> savePolicies(PolicyKey.MERGE_TYPES.key, { it.copy(mergeTypes = editor.draft) }, onFailure) }
    }

    /** Everyone or nobody sees the code after this one: the name has to be typed, exactly. */
    private fun saveVisibility(editor: SettingsEditor.Visibility, name: String) {
        val value = editor.selected
        when {
            value == null || !editor.hasChanges -> closeEditor()

            name != content.value.settings.value
                ?.name -> edit(editor.copy(isRefused = true))

            else -> fromEditor { save(CodeSettingChange.Visibility(value), it) }
        }
    }

    /** Runs one save of the open editor and closes it when it worked. A failure keeps what was typed. */
    private fun fromEditor(save: suspend (onFailure: (Problem) -> Unit) -> Boolean) {
        val before = content.getAndUpdate { it.copy(screen = it.screen.copy(isSavingEditor = true)) }
        if (before.screen.isSavingEditor) return
        viewModelScope.launch {
            val isSaved = save(::show)
            screen { it.copy(isSavingEditor = false, editor = it.editor.takeUnless { isSaved }) }
        }
    }

    private fun saveProtection(editor: SettingsEditor.Protection) {
        val draft = editor.rules.value?.trimmed() ?: return
        val taken = (
            content.value.settings.value
                ?.hostSettings as? CodeHostSettings.GitLab
        )?.settings?.protectedBranches.orEmpty()
        val issue = when {
            editor.branch != null -> null
            draft.branchName.isEmpty() || draft.branchName.any(Char::isWhitespace) -> SettingsEditor.Protection.NameIssue.INVALID
            taken.any { it.name == draft.branchName } -> SettingsEditor.Protection.NameIssue.TAKEN
            else -> null
        }
        when {
            issue != null -> edit(editor.copy(nameIssue = issue))

            draft == editor.original -> closeEditor()

            else -> fromEditor { onFailure ->
                val outcome = withContext(NonCancellable) { send { settings.saveBranchRules(it, draft) }.onSuccess(::keep) }
                track(AnalyticsAction.SAVE_BRANCH_PROTECTION, outcome)
                finish(outcome, onFailure)
            }
        }
    }

    private fun CodeBranchRules.trimmed() = if (this is CodeBranchRules.GitLab) copy(branch.copy(name = branch.name.trim())) else this

    /** The user confirmed it. */
    fun removeProtection() {
        val branch = (content.value.screen.editor as? SettingsEditor.Protection)?.branch ?: return
        fromEditor { onFailure ->
            val outcome = withContext(NonCancellable) { send { settings.removeBranchRules(it, branch) }.onSuccess { forget(branch) } }
            track(AnalyticsAction.REMOVE_BRANCH_PROTECTION, outcome)
            finish(outcome, onFailure)
        }
    }

    private fun forget(branch: String) = content.update { content ->
        val own = content.settings.value
            ?.withGitHub { it.copy(defaultBranchProtection = null) }
            ?.withGitLab { settings -> settings.copy(protectedBranches = settings.protectedBranches?.filter { it.name != branch }) }
        content.copy(settings = content.settings.copy(value = own))
    }

    private fun finish(outcome: Outcome<*>, onFailure: (Problem) -> Unit): Boolean {
        when (outcome) {
            is Outcome.Success -> tell(UiText.of(Res.string.code_repo_settings_saved, host.displayName))
            is Outcome.Failure -> refused(PROTECTION, outcome.error, onFailure)
        }
        return outcome is Outcome.Success
    }

    // This account

    fun import() {
        tap(AnalyticsButton.IMPORT_REPOSITORY)
        member(AnalyticsAction.IMPORT_REPOSITORY, Res.string.code_repositories_import_toast) { repository ->
            when (val all = repositories.reachable(accountId)) {
                is Outcome.Success -> repositories.import(accountId, repository, all.value)
                is Outcome.Failure -> all
            }
        }
    }

    /** The user confirmed it. The screen stays: the repository is still there on the host. */
    fun stopImporting() {
        tap(AnalyticsButton.STOP_IMPORTING_REPOSITORY)
        member(AnalyticsAction.STOP_IMPORTING_REPOSITORY, Res.string.code_repositories_stop_importing_toast) { repository ->
            hosts.remember(accountId, repository)
            repositories.stopImporting(accountId, repository)
        }
    }

    private fun member(action: AnalyticsAction, done: StringResource, change: suspend (CodeRepository) -> Outcome<*>) = single {
        screen { it.copy(isImporting = true) }
        val outcome = when (val repository = hosts.repository(target)) {
            is Outcome.Success -> change(repository.value)
            is Outcome.Failure -> repository
        }
        screen { it.copy(isImporting = false) }
        track(action, outcome)
        when (outcome) {
            is Outcome.Success -> tell(done)
            is Outcome.Failure -> show(outcome.error.toImportProblem())
        }
    }

    internal companion object {
        const val PROTECTION = "protection"

        /** In the address of a repository of Azure DevOps, after its project. */
        private const val PROJECT_MARK = "/_git/"
    }
}

private fun CodeRepositorySettings.withGitHub(change: (GitHubSettings) -> GitHubSettings) =
    (hostSettings as? CodeHostSettings.GitHub)?.let { copy(hostSettings = CodeHostSettings.GitHub(change(it.settings))) } ?: this

private fun CodeRepositorySettings.withGitLab(change: (GitLabSettings) -> GitLabSettings) =
    (hostSettings as? CodeHostSettings.GitLab)?.let { copy(hostSettings = CodeHostSettings.GitLab(change(it.settings))) } ?: this

private fun CodeRepositorySettings.withAzure(change: (AzureDevOpsSettings) -> AzureDevOpsSettings) =
    (hostSettings as? CodeHostSettings.AzureDevOps)?.let { copy(hostSettings = CodeHostSettings.AzureDevOps(change(it.settings))) } ?: this
