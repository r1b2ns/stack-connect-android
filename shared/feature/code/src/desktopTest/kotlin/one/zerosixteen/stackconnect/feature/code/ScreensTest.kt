package one.zerosixteen.stackconnect.feature.code

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.core.fakedata.FakeDataMode
import one.zerosixteen.stackconnect.core.model.CodePushReference
import one.zerosixteen.stackconnect.core.model.CodeRef
import one.zerosixteen.stackconnect.core.model.CodeRefKind
import one.zerosixteen.stackconnect.core.model.CodeRunFilter
import one.zerosixteen.stackconnect.core.model.isLive
import one.zerosixteen.stackconnect.core.navigation.AccountRoute
import one.zerosixteen.stackconnect.core.navigation.LinkTarget
import one.zerosixteen.stackconnect.core.navigation.LocalHasPush
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.core.providers.codehosts.issueFilters
import one.zerosixteen.stackconnect.feature.code.common.CodeHosts
import one.zerosixteen.stackconnect.feature.code.common.RepositoryRef
import one.zerosixteen.stackconnect.feature.code.common.Viewers
import one.zerosixteen.stackconnect.feature.code.feed.Feed
import one.zerosixteen.stackconnect.feature.code.feed.Push
import one.zerosixteen.stackconnect.feature.code.files.FileContents
import one.zerosixteen.stackconnect.feature.code.files.FilePanes
import one.zerosixteen.stackconnect.feature.code.files.Readme
import one.zerosixteen.stackconnect.feature.code.history.CommitPanes
import one.zerosixteen.stackconnect.feature.code.history.CommitWithFiles
import one.zerosixteen.stackconnect.feature.code.history.route
import one.zerosixteen.stackconnect.feature.code.home.RepositoryHome
import one.zerosixteen.stackconnect.feature.code.issues.Issue
import one.zerosixteen.stackconnect.feature.code.issues.IssuePanes
import one.zerosixteen.stackconnect.feature.code.list.HiddenRepositories
import one.zerosixteen.stackconnect.feature.code.list.NotImportedRepositories
import one.zerosixteen.stackconnect.feature.code.list.RepositoryListPanes
import one.zerosixteen.stackconnect.feature.code.merge.Merge
import one.zerosixteen.stackconnect.feature.code.people.Contributors
import one.zerosixteen.stackconnect.feature.code.pulls.Pull
import one.zerosixteen.stackconnect.feature.code.pulls.PullPanes
import one.zerosixteen.stackconnect.feature.code.refs.Branches
import one.zerosixteen.stackconnect.feature.code.refs.Tags
import one.zerosixteen.stackconnect.feature.code.releases.NewRelease
import one.zerosixteen.stackconnect.feature.code.releases.Release
import one.zerosixteen.stackconnect.feature.code.releases.ReleasePanes
import one.zerosixteen.stackconnect.feature.code.review.PullFilePanes
import one.zerosixteen.stackconnect.feature.code.review.Review
import one.zerosixteen.stackconnect.feature.code.runs.Run
import one.zerosixteen.stackconnect.feature.code.runs.RunPanes
import one.zerosixteen.stackconnect.feature.code.runs.RunScope
import one.zerosixteen.stackconnect.feature.code.settings.RepositorySettings
import org.koin.compose.KoinIsolatedContext
import org.koin.compose.koinInject
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.coroutines.CoroutineContext
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Every screen draws what the demo has: on a phone, with the largest text and on a wide window. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class ScreensTest {
    private class Opened : Navigator {
        val routes = mutableListOf<Route>()
        var backs = 0

        override fun open(route: Route) {
            routes += route
        }

        override fun back() {
            backs++
        }

        override fun open(target: LinkTarget) = Unit
    }

    /** The main thread of the app: what a ViewModel does there never runs in the middle of a composition. */
    private class MainThread : CoroutineDispatcher() {
        private val waiting = ConcurrentLinkedQueue<Runnable>()

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            waiting += block
        }

        fun run() {
            while (true) waiting.poll()?.run() ?: return
        }
    }

    private val navigator = Opened()
    private val mainThread = MainThread()

    @BeforeTest
    fun speakEnglish() = Locale.setDefault(Locale.US)

    private fun screen(size: Size = PHONE, fontScale: Float = 1f, content: @Composable () -> Unit, block: SkikoComposeUiTest.() -> Unit) {
        Dispatchers.setMain(mainThread)
        val mode = FakeDataMode(isEnabled = true)
        val demo = Demo(mode)
        runBlocking { demo.seed(mode) }
        try {
            runSkikoComposeUiTest(size, Density(1f, fontScale)) {
                val owner = object : ViewModelStoreOwner {
                    override val viewModelStore = ViewModelStore()
                }
                setContent {
                    KoinIsolatedContext(demo.application) {
                        CompositionLocalProvider(LocalViewModelStoreOwner provides owner) { StackTheme { content() } }
                    }
                }
                block()
                owner.viewModelStore.clear()
            }
        } finally {
            runBlocking { demo.close() }
            Dispatchers.resetMain()
        }
    }

    /** Says what was on screen when the text never comes: a timeout alone does not. */
    private fun SkikoComposeUiTest.waitFor(text: String) = try {
        waitUntil(timeoutMillis = 20_000) {
            runOnUiThread { mainThread.run() }
            onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    } catch (timeout: ComposeTimeoutException) {
        throw AssertionError("\"$text\" is not in ${texts()}", timeout)
    }

    private fun SkikoComposeUiTest.settle() {
        runOnUiThread { mainThread.run() }
        waitForIdle()
    }

    private fun SkikoComposeUiTest.texts(): List<String> = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text))
        .fetchSemanticsNodes()
        .flatMap { node -> node.config[SemanticsProperties.Text].map { it.text } }

    private fun everywhere(shows: String, content: @Composable () -> Unit) {
        screen(content = content) { waitFor(shows) }
        screen(fontScale = 2f, content = content) { waitFor(shows) }
        screen(WIDE, content = content) { waitFor(shows) }
    }

    private val gitHub = RepositoryRef(GITHUB, "github:northwind-labs/trailhead-ios")
    private val gitLab = RepositoryRef(GITLAB, "gitlab:northwind/mobile/trailhead-android")
    private val azure = RepositoryRef(AZURE, "azureDevOps:northwind/Mobile/Trailhead")
    private val main = CodeRef("main", CodeRefKind.BRANCH)

    @Test
    fun theGearOpensTheAccount() = screen(content = { RepositoryListPanes(GITHUB, navigator) }) {
        waitFor("trailhead-ios")
        onNodeWithContentDescription("Account settings").performClick()
        assertEquals<List<Route>>(listOf(AccountRoute(GITHUB)), navigator.routes)
    }

    @Test
    fun theLists() {
        everywhere("trailhead-ios") { RepositoryListPanes(GITHUB, navigator) }
        everywhere("api-gateway") { RepositoryListPanes(GITLAB, navigator) }
        everywhere("Trailhead") { RepositoryListPanes(AZURE, navigator) }
        everywhere("No hidden repositories") { HiddenRepositories(GITHUB, navigator) }
        screen(content = { NotImportedRepositories(GITHUB, navigator) }) { waitForIdle() }
    }

    @Test
    fun theHomeOnEachHost() {
        for (target in listOf(gitHub, gitLab, azure)) everywhere("Code") { RepositoryHome(target, navigator, navigator::back) }
    }

    @Test
    fun theHistory() {
        everywhere("Map style picker") { CommitPanes(gitHub, main, navigator) }
        everywhere("Default") { Branches(gitHub, navigator) }
        everywhere("v3.") { Tags(gitLab, navigator) }
        everywhere("mateus-r") { Contributors(gitHub, navigator) }
    }

    @Test
    fun aCommitAndAPush() {
        screen(content = { CommitPanes(gitHub, main, navigator) }) {
            waitFor("Keep the camera")
            onAllNodesWithText("Map style picker", substring = true)[0].performClick()
            onAllNodesWithText("Keep the camera", substring = true)[0].performClick()
        }
        val (head, before) = navigator.routes.filterIsInstance<CommitRoute>().map { it.sha }
        everywhere("files changed") { CommitWithFiles(gitHub, head, navigator) }
        everywhere("Map style picker") {
            Push(gitHub, CodePushReference("main", beforeSha = before, headSha = head, actor = "mateus-r", commitCount = 1), navigator)
        }
    }

    @Test
    fun theFiles() {
        everywhere("import Foundation") {
            FileContents(gitHub, main, "Trailhead/Map/TileStore.swift", navigator, navigator::back)
        }
        everywhere("README.md") { FilePanes(gitHub, main, "", navigator) }
        everywhere("Trailhead") { Readme(gitHub, navigator) }
    }

    @Test
    fun theFeedAndTheInbox() {
        everywhere("Activity") { Feed(GITHUB, navigator) }
        everywhere("Activity") { Feed(GITLAB, navigator) }
        everywhere("Work items") { Feed(AZURE, navigator) }
    }

    @Test
    fun thePullRequests() {
        everywhere("#42") { PullPanes(gitHub, navigator) }
        everywhere("Merge requests") { PullPanes(gitLab, navigator) }
        everywhere("Pull requests") { PullPanes(azure, navigator) }
        everywhere("Files changed") { Pull(gitHub, 42, navigator, navigator::back) }
    }

    @Test
    fun theIssues() {
        everywhere("Open · ") { IssuePanes(gitHub, navigator) }
        everywhere("Issues") { IssuePanes(gitLab, navigator) }
        everywhere("Work items") { IssuePanes(azure, navigator) }
        for (target in listOf(gitHub, gitLab, azure)) {
            everywhere("Assignee") { WithFirstIssue(target) { Issue(target, it, navigator, navigator::back) } }
        }
    }

    @Test
    fun anIssueIsWrittenInItsForm() = screen(content = { IssuePanes(gitHub, navigator) }) {
        waitFor("Open · ")
        onNodeWithText("New issue", useUnmergedTree = true).performClick()
        waitFor("Repository")
        onNodeWithText("Create").performClick()
        waitFor("Write a title first.")
        onNodeWithText("Bold").performClick()
        waitFor("**")
    }

    @Test
    fun theReleases() {
        for (target in listOf(gitHub, gitLab)) {
            everywhere("Latest") { ReleasePanes(target, navigator) }
            everywhere("Files · ") { WithFirstRelease(target) { Release(target, it, null, navigator, navigator::back) } }
            everywhere("New tag") { NewRelease(target, null, navigator) }
        }
        everywhere("Azure Repos has no releases") { NewRelease(azure, null, navigator) }
    }

    @Test
    fun aReleaseIsPublishedStepByStep() = screen(content = { NewRelease(gitLab, null, navigator) }) {
        waitFor("Patch")
        waitFor("main ·")
        onNodeWithText("Continue").performClick()
        waitFor("Compare with")
        onNodeWithText("Continue").performClick()
        waitFor("Schedule")
        onNodeWithText("Add link").performClick()
        waitFor("URL")
        onNodeWithText("Add").performClick()
        waitFor("Enter an https address.")
        onAllNodes(hasSetTextAction())[1].performTextInput("files.example/app.apk")
        onNodeWithText("Add").performClick()
        waitFor("app.apk")
        onNodeWithText("Review").performClick()
        waitFor("(new)")
        onNodeWithText("Publish release").performClick()
        waitFor("published")
    }

    @Test
    fun theRuns() {
        everywhere("Running") { RunPanes(gitHub, RunScope(), onlyFailed = false, navigator) }
        everywhere("Nothing matches this filter.") { RunPanes(gitLab, RunScope(main, "8db10b9c2f"), onlyFailed = false, navigator) }
        everywhere("Failed") { RunPanes(azure, RunScope(), onlyFailed = true, navigator) }
        for (target in listOf(gitHub, gitLab, azure)) {
            everywhere("Restart all") { WithFirstRun(target) { Run(target, it, null, navigator, navigator::back) } }
        }
    }

    @Test
    fun aRunIsStartedFromItsForm() = screen(content = { RunPanes(gitHub, RunScope(), onlyFailed = false, navigator) }) {
        waitFor("Release")
        onNodeWithText("Run", useUnmergedTree = true).performClick()
        waitFor("Run on main")
        onNodeWithText("Run on main").performClick()
        waitFor("Fill this in to run.")
        onNodeWithText("version *").performTextInput("3.3.0")
        onNodeWithText("Run on main").performClick()
        waitFor("queued")
    }

    @Test
    fun aWideWindowShowsTheJobBesideTheRun() = screen(
        WIDE,
        content = { WithFirstRun(gitHub) { Run(gitHub, it, null, navigator, navigator::back) } },
    ) {
        waitFor("Restart all")
        // A selected row, not one that opens and closes.
        onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Collapsed")).assertCountEquals(0)
        waitFor("Nothing selected")
        val jobs = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))
        jobs.onFirst().performClick().assertIsSelected()
    }

    @Test
    fun theTagARunListIsAboutIsSpoken() = screen(content = {
        RunPanes(gitHub, RunScope(CodeRef("v3.2.0", CodeRefKind.TAG)), onlyFailed = false, navigator)
    }) {
        waitFor("Runs")
        onNodeWithContentDescription("Tag v3.2.0").assertExists()
    }

    @Test
    fun aRunAsksBeforeItIsRestarted() = screen(content = { WithFirstRun(gitHub) { Run(gitHub, it, null, navigator, navigator::back) } }) {
        waitFor("Restart all")
        onNodeWithText("Restart all").performClick()
        waitFor("Restart every job?")
        onNodeWithText("Restart all jobs").performClick()
        waitFor("Cancel run")
    }

    @Test
    fun theFilesOfAPullRequestAndTheReview() {
        everywhere("viewed") { PullFilePanes(gitHub, 42, navigator) }
        everywhere("Verdict") { Review(gitHub, 42, navigator) { } }
        everywhere("Approve with suggestions") { WithFirst(azure) { Review(azure, it, navigator) { } } }
        everywhere("Checks") { Merge(gitHub, 42, navigator, onClose = {}, onMerged = {}) }
    }

    @Test
    fun theSettingsOnEachHost() {
        everywhere("Description") { RepositorySettings(gitHub, navigator) }
        everywhere("Description") { RepositorySettings(gitLab, navigator) }
        everywhere("Default branch") { RepositorySettings(azure, navigator) }
    }

    @Test
    fun aSettingOpensItsEditorAndSaves() = screen(content = { RepositorySettings(gitLab, navigator) }) {
        waitFor("trailhead-android")
        onNodeWithText("Name").performClick()
        waitFor("the repository's address stays the same")
        onNodeWithText("Cancel").performClick()
        // The editor is still closing: a tap would not reach the row behind it.
        settle()
        onNodeWithText("Topics").performClick()
        waitFor("Tap × to remove")
        onNode(hasSetTextAction()).performTextInput("trails,")
        waitFor("trails")
        onNodeWithText("Save").performClick()
        waitFor("maps, offline +2")
    }

    @Test
    fun theDefaultBranchIsPickedFromEveryBranch() = screen(content = { RepositorySettings(azure, navigator) }) {
        waitFor("Default branch")
        onNodeWithText("Default branch").performClick()
        waitFor("spike/icons")
        onNode(hasSetTextAction()).performTextInput("spike")
        onNode(hasText("spike/icons") and hasClickAction()).performClick()
        onNodeWithText("Save").performClick()
        waitFor("Saved on Azure DevOps")
    }

    @Test
    fun aNewTagPicksItsBranchFromADialog() = screen(content = { Tags(gitHub, navigator) }) {
        waitFor("v3.")
        onNodeWithText("Create", useUnmergedTree = true).performClick()
        onNodeWithText("New tag").performClick()
        waitFor("From")
        waitFor("main ·")
        onNode(hasText("main ·", substring = true) and hasClickAction()).performClick()
        waitFor("Choose a branch")
    }

    /** The numbers of the demo depend on the host. */
    @Composable
    private fun WithFirst(target: RepositoryRef, content: @Composable (Int) -> Unit) {
        val hosts = koinInject<CodeHosts>()
        val number by produceState<Int?>(null) {
            value = hosts
                .ask(target) { pullRequests.open(it) }
                .getOrNull()
                ?.first()
                ?.number
        }
        number?.let { content(it) }
    }

    @Composable
    private fun WithFirstIssue(target: RepositoryRef, content: @Composable (Int) -> Unit) {
        val hosts = koinInject<CodeHosts>()
        val viewers = koinInject<Viewers>()
        val number by produceState<Int?>(null) {
            val viewer = viewers.of(target.accountId)
            value = hosts
                .ask(target) { issues.list(it, target.host.issueFilters.first(), viewer) }
                .getOrNull()
                ?.items
                ?.first()
                ?.number
        }
        number?.let { content(it) }
    }

    @Composable
    private fun WithFirstRelease(target: RepositoryRef, content: @Composable (String) -> Unit) {
        val hosts = koinInject<CodeHosts>()
        val tag by produceState<String?>(null) {
            value = hosts
                .ask(target) { releases.list(it) }
                .getOrNull()
                ?.items
                ?.first()
                ?.tagName
        }
        tag?.let { content(it) }
    }

    /** The first one that is over. */
    @Composable
    private fun WithFirstRun(target: RepositoryRef, content: @Composable (String) -> Unit) {
        val hosts = koinInject<CodeHosts>()
        val id by produceState<String?>(null) {
            value = hosts
                .ask(target) { pipelines.runs(it, CodeRunFilter()) }
                .getOrNull()
                ?.items
                ?.first { !it.isLive }
                ?.id
        }
        id?.let { content(it) }
    }

    private companion object {
        val PHONE = Size(420f, 900f)
        val WIDE = Size(1280f, 900f)
    }

    @Test
    fun aRepositoryHasPushOnlyWhereTheAppHasIt() = listOf(true, false).forEach { hasPush ->
        screen(content = {
            CompositionLocalProvider(LocalHasPush provides hasPush) { RepositorySettings(gitHub, navigator) }
        }) {
            waitFor("Description")
            assertEquals(hasPush, "Push" in texts())
        }
    }
}
