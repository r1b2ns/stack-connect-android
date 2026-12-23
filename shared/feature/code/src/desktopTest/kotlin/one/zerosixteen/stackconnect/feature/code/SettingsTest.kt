package one.zerosixteen.stackconnect.feature.code

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.model.CodeBranchRules
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.CodeHostSettings
import one.zerosixteen.stackconnect.core.model.CodeSettingChange
import one.zerosixteen.stackconnect.core.model.CodeSettingFlag
import one.zerosixteen.stackconnect.core.model.CodeSettingsAccess
import one.zerosixteen.stackconnect.core.model.GitLabProtectedBranch
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.diff.change
import one.zerosixteen.stackconnect.feature.code.settings.SettingText
import one.zerosixteen.stackconnect.feature.code.settings.SettingsEditor
import one.zerosixteen.stackconnect.feature.code.settings.SettingsState
import one.zerosixteen.stackconnect.feature.code.settings.SettingsViewModel
import one.zerosixteen.stackconnect.feature.code.settings.Topics
import one.zerosixteen.stackconnect.feature.code.settings.fileLimit
import one.zerosixteen.stackconnect.feature.code.settings.flags
import one.zerosixteen.stackconnect.feature.code.settings.validity
import one.zerosixteen.stackconnect.feature.code.settings.visibilitiesOf
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsTest {
    private val gitHub = "northwind-labs/trailhead-ios"
    private val gitLab = "northwind/mobile/trailhead-android"
    private val azure = "northwind/Mobile/Trailhead"

    private fun Demo.settings(account: String, path: String): SettingsViewModel = keep(koin.get { parametersOf(repository(account, path)) })

    private suspend fun SettingsViewModel.loaded(): SettingsState = state.until { it.settings.value != null && !it.settings.isLoading }

    private fun SettingsState.isOn(flag: CodeSettingFlag): Boolean? = settings.value
        ?.flags
        ?.firstOrNull { it.flag == flag }
        ?.isOn

    @Test
    fun aSwitchSavesOnceAndStays() = demoTest {
        for ((account, path, flag) in listOf(
            Triple(GITHUB, gitHub, CodeSettingFlag.WIKI),
            Triple(GITLAB, gitLab, CodeSettingFlag.AUTOCLOSE_ISSUES),
            Triple(AZURE, azure, CodeSettingFlag.CASE_ENFORCEMENT),
        )) {
            val settings = settings(account, path)
            val before = settings.loaded().isOn(flag) == true
            repeat(2) { settings.change(CodeSettingChange.Flag(flag, !before)) }
            settings.state.until { it.isOn(flag) == !before && it.saving.isEmpty() }
            settings.notices.until { true }
            settings.load().join()
            assertEquals(!before, settings.loaded().isOn(flag))
        }
    }

    @Test
    fun aRefusedSettingGoesBackAndCanBeTriedAgain() = demoTest {
        val settings = settings(GITHUB, gitHub)
        val before = settings.loaded().isOn(CodeSettingFlag.DISCUSSIONS)
        settings.change(CodeSettingChange.Flag(CodeSettingFlag.DISCUSSIONS, before != true))
        val state = settings.state.until { "discussions" in it.failed && it.saving.isEmpty() }
        assertEquals(before, state.isOn(CodeSettingFlag.DISCUSSIONS))
        assertNotNull(settings.notices.first().actionText)
        assertTrue(state.canEdit())
    }

    @Test
    fun aRenameOnGitHubMovesTheRepository() = demoTest {
        val target = repository(GITHUB, "northwind-labs/design-tokens")
        val settings = settings(GITHUB, "northwind-labs/design-tokens")
        val state = settings.loaded()
        settings.open(
            SettingsEditor.Text(
                SettingText.NAME,
                state.settings.value
                    ?.name
                    .orEmpty(),
            ),
        )
        settings.saveEditor("two words")
        settings.state.until { (it.editor as? SettingsEditor.Text)?.isInvalid == true }
        settings.saveEditor("tokens")
        settings.state.until { it.editor == null && it.settings.value?.name == "tokens" }
        val hosts = koin.get<CodeHosts>()
        assertEquals("northwind-labs/tokens", hosts.current(target).path)
        // The screens that are open go on with the old address.
        settings.load().join()
        assertEquals(
            "tokens",
            settings
                .loaded()
                .settings.value
                ?.name,
        )
    }

    @Test
    fun aNewVisibilityNeedsTheExactName() = demoTest {
        val settings = settings(GITLAB, gitLab)
        val current = settings.loaded().visibility
        val options = visibilitiesOf(CodeHostKind.GITLAB, current)
        val other = options.first { it != current }
        settings.open(SettingsEditor.Visibility(current, options, other))
        settings.saveEditor("Trailhead-Android")
        settings.state.until { (it.editor as? SettingsEditor.Visibility)?.isRefused == true }
        assertEquals(0, tracker.count(AnalyticsAction.CHANGE_REPOSITORY_SETTING))
        repeat(2) { settings.saveEditor("trailhead-android") }
        settings.state.until { it.editor == null && it.visibility == other }
        assertEquals(1, tracker.count(AnalyticsAction.CHANGE_REPOSITORY_SETTING))
    }

    @Test
    fun branchesAreProtectedAndFreed() = demoTest {
        val settings = settings(GITHUB, gitHub)
        settings.loaded()
        settings.open(SettingsEditor.Protection("main"))
        val editor = settings.state.map { it.editor as? SettingsEditor.Protection }.until { it?.rules?.value != null }
        val rules = assertIs<CodeBranchRules.GitHub>(editor?.rules?.value)
        val stricter = rules.protection.copy(requirePullRequest = true, requiredApprovals = 2)
        settings.edit(assertNotNull(editor).copy(rules = editor.rules.copy(value = CodeBranchRules.GitHub(stricter))))
        settings.saveEditor()
        val saved = settings.state
            .until { it.editor == null }
            .settings.value
            ?.hostSettings
        assertEquals(stricter, assertIs<CodeHostSettings.GitHub>(saved).settings.defaultBranchProtection)

        settings.open(SettingsEditor.Protection("main"))
        settings.state.until { (it.editor as? SettingsEditor.Protection)?.original != null }
        settings.removeProtection()
        settings.removeProtection()
        val freed = settings.state
            .until { it.editor == null }
            .settings.value
            ?.hostSettings
        assertNull(assertIs<CodeHostSettings.GitHub>(freed).settings.defaultBranchProtection)
        assertEquals(1, tracker.count(AnalyticsAction.REMOVE_BRANCH_PROTECTION))
    }

    @Test
    fun aPatternOfGitLabIsProtectedOnce() = demoTest {
        val settings = settings(GITLAB, gitLab)
        settings.loaded()

        suspend fun typed(name: String) {
            settings.open(SettingsEditor.Protection(branch = null))
            val editor = settings.state.map { it.editor as? SettingsEditor.Protection }.until { it?.rules?.value != null }
            settings.edit(
                assertNotNull(editor).copy(rules = editor.rules.copy(value = CodeBranchRules.GitLab(GitLabProtectedBranch(name)))),
            )
            settings.saveEditor()
        }
        typed(" release/* ")
        val state = settings.state.until { it.editor == null }
        val branches = assertIs<CodeHostSettings.GitLab>(state.settings.value?.hostSettings).settings.protectedBranches.orEmpty()
        assertEquals(listOf("main", "release/*"), branches.map { it.name })
        typed("main")
        settings.state.until { (it.editor as? SettingsEditor.Protection)?.nameIssue == SettingsEditor.Protection.NameIssue.TAKEN }
    }

    @Test
    fun thePoliciesOfAzureAreSavedOneByOne() = demoTest {
        val settings = settings(AZURE, azure)
        settings.state.until { it.policies.value != null }
        settings.changePolicies("a") { it.copy(minimumReviewers = 3) }
        settings.changePolicies("b") { it.copy(requireCommentResolution = true) }
        val state = settings.state.until { it.saving.isEmpty() && it.policies.value?.requireCommentResolution == true }
        assertEquals(3, state.policies.value?.minimumReviewers)
        settings.retryPolicies()
        val again = settings.state
            .until { it.policies.value != null && !it.policies.isLoading }
            .policies.value
        assertEquals(3 to true, again?.minimumReviewers to again?.requireCommentResolution)
        val other = settings.state
            .until { it.branches.value != null }
            .branches.value
            .orEmpty()
            .last()
            .name
        settings.showPolicies(other)
        assertEquals(
            0,
            settings.state
                .until { it.policies.value?.branch == other }
                .policies.value
                ?.count,
        )
    }

    @Test
    fun anArchivedRepositoryOnlyComesBack() = demoTest {
        val settings = settings(GITHUB, gitHub)
        settings.loaded()
        settings.change(CodeSettingChange.Archived(true))
        val archived = settings.state.until { it.settings.value?.isArchived == true && it.saving.isEmpty() }
        assertTrue(!archived.canEdit() && archived.canArchive())
        settings.change(CodeSettingChange.Archived(false))
        assertTrue(settings.state.until { it.settings.value?.isArchived == false && it.saving.isEmpty() }.canEdit())
    }

    @Test
    fun aTokenThatOnlyReadsLocksEverything() = demoTest {
        useToken(GITLAB, "fake-read-only")
        val state = settings(GITLAB, gitLab).state.until { it.access == CodeSettingsAccess.READ_ONLY_TOKEN }
        assertTrue(!state.canEdit() && !state.canArchive())
    }

    /** The user comes back from the form of the token. */
    @Test
    fun aNewTokenUnlocksTheSettings() = demoTest {
        useToken(GITHUB, "fake-read-only")
        val settings = settings(GITHUB, gitHub)
        settings.state.until { it.access == CodeSettingsAccess.READ_ONLY_TOKEN }
        useToken(GITHUB, "fake-token")
        assertTrue(settings.state.until { it.access == CodeSettingsAccess.CAN_EDIT }.canEdit())
    }

    @Test
    fun whatTheAppDoesNotChangeOpensOnItsPage() = demoTest {
        val github = settings(GITHUB, gitHub).state.until { it.webUrl != null }
        assertTrue(github.webUrl.orEmpty().endsWith("/$gitHub/settings"))
        assertTrue(github.rulesetsUrl.orEmpty().endsWith("/$gitHub/settings/rules"))
        assertTrue(
            settings(GITLAB, gitLab)
                .state
                .until { it.webUrl != null }
                .webUrl
                .orEmpty()
                .endsWith("$gitLab/-/edit"),
        )
        assertTrue(
            settings(AZURE, azure)
                .state
                .until { it.webUrl != null }
                .webUrl
                .orEmpty()
                .endsWith("/Mobile/_settings/repositories"),
        )
    }

    @Test
    fun aDefaultBranchHasToBeChosen() = demoTest {
        val settings = settings(GITHUB, gitHub)
        settings.loaded()
        settings.open(SettingsEditor.DefaultBranch(null))
        settings.saveEditor()
        settings.state.until { (it.editor as? SettingsEditor.DefaultBranch)?.isMissing == true }
    }

    @Test
    fun aRepositoryLeavesTheAccountAndComesBack() = demoTest {
        val settings = settings(GITHUB, gitHub)
        settings.state.until { it.isImported == true && it.settings.value != null }
        settings.stopImporting()
        settings.state.until { it.isImported == false && !it.isImporting }
        settings.import()
        settings.state.until { it.isImported == true && !it.isImporting }
    }

    @Test
    fun textsAreWrittenAsTheHostTakesThem() {
        assertEquals("https://example.com/docs", SettingText.HOMEPAGE.accepted(" example.com/docs "))
        assertEquals("", SettingText.HOMEPAGE.accepted("  "))
        assertNull(SettingText.HOMEPAGE.accepted("example"))
        assertNull(SettingText.HOMEPAGE.accepted("ftp://example.com"))
        assertEquals("tokens", SettingText.NAME.accepted(" tokens "))
        assertNull(SettingText.NAME.accepted("two words"))
        assertEquals(listOf("offline-maps"), Topics.accepted(listOf("Offline  Maps", "offline-maps"), CodeHostKind.GITHUB))
        assertNull(Topics.accepted(listOf("-maps"), CodeHostKind.GITHUB))
        assertNull(Topics.accepted(List(21) { "t$it" }, CodeHostKind.GITHUB))
        assertEquals(listOf("Offline maps"), Topics.accepted(listOf("Offline maps"), CodeHostKind.GITLAB))
        assertEquals(listOf("12h", "1h 30m", "45m"), listOf(720, 90, 45).map(::validity))
        assertEquals("10 MB", fileLimit(10L * 1024 * 1024))
    }
}
