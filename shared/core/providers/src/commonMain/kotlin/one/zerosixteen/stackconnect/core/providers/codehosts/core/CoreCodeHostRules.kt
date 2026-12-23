package one.zerosixteen.stackconnect.core.providers.codehosts.core

import io.github.r1b2ns.stackcore.codeCombinedStatus
import io.github.r1b2ns.stackcore.codeIssueMatches
import io.github.r1b2ns.stackcore.codePreviousTag
import io.github.r1b2ns.stackcore.codeReleaseNotes
import io.github.r1b2ns.stackcore.codeRunOverview
import io.github.r1b2ns.stackcore.codeRunProgress
import io.github.r1b2ns.stackcore.codeSettingsApplying
import io.github.r1b2ns.stackcore.codeTagNameIssue
import io.github.r1b2ns.stackcore.codeTaskListSegments
import io.github.r1b2ns.stackcore.codeTaskListToggling
import io.github.r1b2ns.stackcore.codeTaskProgress
import io.github.r1b2ns.stackcore.codeUnifiedDiff
import io.github.r1b2ns.stackcore.codeVersionSuggestions
import io.github.r1b2ns.stackcore.codeWebhookEvents
import io.github.r1b2ns.stackcore.codeWebhookIsUpToDate
import io.github.r1b2ns.stackcore.codeWebhookProjectEvents
import io.github.r1b2ns.stackcore.codeWebhookRepositoryEvents
import io.github.r1b2ns.stackcore.codeWorkflowInputAccepts
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import one.zerosixteen.stackconnect.core.model.CodeCommit
import one.zerosixteen.stackconnect.core.model.CodeDiff
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostUser
import one.zerosixteen.stackconnect.core.model.CodeIssue
import one.zerosixteen.stackconnect.core.model.CodeIssueFilter
import one.zerosixteen.stackconnect.core.model.CodePipelineJob
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineRunProgress
import one.zerosixteen.stackconnect.core.model.CodePipelineStatus
import one.zerosixteen.stackconnect.core.model.CodeRepositorySettings
import one.zerosixteen.stackconnect.core.model.CodeRunOverview
import one.zerosixteen.stackconnect.core.model.CodeSettingChange
import one.zerosixteen.stackconnect.core.model.CodeTagNameIssue
import one.zerosixteen.stackconnect.core.model.CodeTaskListSegment
import one.zerosixteen.stackconnect.core.model.CodeTaskProgress
import one.zerosixteen.stackconnect.core.model.CodeVersionSuggestions
import one.zerosixteen.stackconnect.core.model.CodeWebhookAlert
import one.zerosixteen.stackconnect.core.model.CodeWorkflowInput
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRules
import kotlin.time.Instant

/** The rules of the Rust core. Native calls stay off the main thread. */
class CoreCodeHostRules(private val dispatcher: CoroutineDispatcher) : CodeHostRules {
    private suspend fun <T> core(call: () -> T): T = withContext(dispatcher) { call() }

    override suspend fun runOverview(run: CodePipelineRun, jobs: List<CodePipelineJob>): CodeRunOverview =
        core { codeRunOverview(run.toCore(), jobs.map { it.toCore() }).toModel() }

    override suspend fun runProgress(run: CodePipelineRun, jobs: List<CodePipelineJob>, fetchedAt: Instant): CodePipelineRunProgress =
        core { codeRunProgress(run.toCore(), jobs.map { it.toCore() }).toModel(fetchedAt) }

    override suspend fun combinedStatus(statuses: List<CodePipelineStatus>): CodePipelineStatus? =
        core { codeCombinedStatus(statuses.map { it.toCore() })?.toModel() }

    override suspend fun tagNameIssue(name: String, existing: List<String>): CodeTagNameIssue? =
        core { codeTagNameIssue(name, existing)?.toModel() }

    override suspend fun versionSuggestions(tagNames: List<String>): CodeVersionSuggestions =
        core { codeVersionSuggestions(tagNames).toModel() }

    override suspend fun previousTag(tagName: String, tags: List<String>): String? = core { codePreviousTag(tagName, tags) }

    override suspend fun releaseNotes(commits: List<CodeCommit>, previousTag: String?): String =
        core { codeReleaseNotes(commits.map { it.toCore() }, previousTag) }

    override suspend fun taskProgress(markdown: String): CodeTaskProgress? = core { codeTaskProgress(markdown)?.toModel() }

    override suspend fun taskSegments(markdown: String): List<CodeTaskListSegment> =
        core { codeTaskListSegments(markdown).map { it.toModel() } }

    override suspend fun togglingTask(markdown: String, index: Int): String? = core { codeTaskListToggling(markdown, index.toUInt()) }

    override suspend fun issueMatches(issue: CodeIssue, filter: CodeIssueFilter, viewer: CodeHostUser?): Boolean =
        core { codeIssueMatches(issue.toCore(), filter.toCore(), viewer?.toCore()) }

    override suspend fun inputAccepts(input: CodeWorkflowInput, value: String?): Boolean =
        core { codeWorkflowInputAccepts(input.toCore(), value) }

    override suspend fun unifiedDiff(patch: String): CodeDiff = core { codeUnifiedDiff(patch).toModel() }

    override suspend fun settingsApplying(settings: CodeRepositorySettings, change: CodeSettingChange): CodeRepositorySettings =
        core { codeSettingsApplying(settings.toCore(), change.toCore()).toModel() }

    override suspend fun webhookEvents(host: CodeHostKind, alerts: List<CodeWebhookAlert>): List<String> =
        core { codeWebhookEvents(host.toCore(), alerts.map { it.toCore() }) }

    override suspend fun webhookProjectEvents(host: CodeHostKind, events: List<String>): List<String> =
        core { codeWebhookProjectEvents(host.toCore(), events) }

    override suspend fun webhookRepositoryEvents(host: CodeHostKind, events: List<String>): List<String> =
        core { codeWebhookRepositoryEvents(host.toCore(), events) }

    override suspend fun isWebhookUpToDate(current: List<String>, wanted: List<String>): Boolean =
        core { codeWebhookIsUpToDate(current, wanted) }
}
