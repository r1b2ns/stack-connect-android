package one.zerosixteen.stackconnect.core.providers.codehosts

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
import kotlin.time.Instant

/**
 * What the core works out of what a host answered, without asking anyone: the same rules on iOS and Android. The simple
 * ones are properties and functions of the models, in `CodeHostPredicates.kt`.
 */
interface CodeHostRules {
    /** The jobs of a run in stages, with the state and the count its header shows. */
    suspend fun runOverview(run: CodePipelineRun, jobs: List<CodePipelineJob>): CodeRunOverview

    /** Where a live run stands, in a few segments. */
    suspend fun runProgress(run: CodePipelineRun, jobs: List<CodePipelineJob>, fetchedAt: Instant): CodePipelineRunProgress

    /** One status for all of them; `null` without any. */
    suspend fun combinedStatus(statuses: List<CodePipelineStatus>): CodePipelineStatus?

    /** Why a tag cannot have this name; `null` when it can. */
    suspend fun tagNameIssue(name: String, existing: List<String>): CodeTagNameIssue?

    suspend fun versionSuggestions(tagNames: List<String>): CodeVersionSuggestions

    /** The tag the notes of [tagName] start from. */
    suspend fun previousTag(tagName: String, tags: List<String>): String?

    /** Notes made of commits, in Markdown. */
    suspend fun releaseNotes(commits: List<CodeCommit>, previousTag: String?): String

    /** The tasks of a Markdown text; `null` when it has none. */
    suspend fun taskProgress(markdown: String): CodeTaskProgress?

    suspend fun taskSegments(markdown: String): List<CodeTaskListSegment>

    /** The text with its task number [index] checked or unchecked; `null` when there is no such task. */
    suspend fun togglingTask(markdown: String, index: Int): String?

    /** Whether an issue still belongs to a list after it changed. */
    suspend fun issueMatches(issue: CodeIssue, filter: CodeIssueFilter, viewer: CodeHostUser?): Boolean

    suspend fun inputAccepts(input: CodeWorkflowInput, value: String?): Boolean

    /** A unified diff in hunks and numbered lines. */
    suspend fun unifiedDiff(patch: String): CodeDiff

    /** The settings as they will be after [change], to show while it is saved. */
    suspend fun settingsApplying(settings: CodeRepositorySettings, change: CodeSettingChange): CodeRepositorySettings

    /** The events of a webhook that brings these alerts, in the words of the host. */
    suspend fun webhookEvents(host: CodeHostKind, alerts: List<CodeWebhookAlert>): List<String>

    /** Those of [events] the host only sends for a whole project (Azure DevOps), for `CodeHostWebhooks.ensureForProject`. */
    suspend fun webhookProjectEvents(host: CodeHostKind, events: List<String>): List<String>

    /** The others, for the webhook of the repository. */
    suspend fun webhookRepositoryEvents(host: CodeHostKind, events: List<String>): List<String>

    suspend fun isWebhookUpToDate(current: List<String>, wanted: List<String>): Boolean
}
