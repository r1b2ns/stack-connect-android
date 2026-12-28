package one.zerosixteen.stackconnect.feature.accounts

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.designsystem.component.StepState
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRole
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.navigation.LocalHasPush
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.activity
import one.zerosixteen.stackconnect.core.resources.was_deleted_with_something_to_check
import one.zerosixteen.stackconnect.core.sync.deletion.AccountProgress
import one.zerosixteen.stackconnect.core.sync.deletion.Deletion
import one.zerosixteen.stackconnect.core.sync.deletion.leftovers
import one.zerosixteen.stackconnect.feature.accounts.deletion.DeletionTexts
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountCredentialsActions
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountCredentialsScreen
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountCredentialsState
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountDetailActions
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountDetailScreen
import one.zerosixteen.stackconnect.feature.accounts.detail.AccountDetailState
import one.zerosixteen.stackconnect.feature.accounts.detail.CredentialField
import one.zerosixteen.stackconnect.feature.accounts.detail.CredentialRow
import one.zerosixteen.stackconnect.feature.accounts.detail.Repair
import one.zerosixteen.stackconnect.feature.accounts.export.ExportAccountState
import one.zerosixteen.stackconnect.feature.accounts.export.ExportActions
import one.zerosixteen.stackconnect.feature.accounts.export.ExportFields
import one.zerosixteen.stackconnect.feature.accounts.export.ExportForm
import one.zerosixteen.stackconnect.feature.accounts.export.PermissionChoice
import one.zerosixteen.stackconnect.feature.accounts.list.AccountsActions
import one.zerosixteen.stackconnect.feature.accounts.list.AccountsScreen
import one.zerosixteen.stackconnect.feature.accounts.list.AccountsState
import one.zerosixteen.stackconnect.feature.accounts.ui.summary
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalTestApi::class)
internal class AccountScreensTest {
    private val calls = mutableListOf<String>()
    private val account =
        AccountModel("a", "Northwind Studio", ProviderType.APPLE, Instant.fromEpochSeconds(1_780_000_000), role = AccountRole.ADMIN)

    @BeforeTest
    fun speakEnglish() = Locale.setDefault(Locale.US)

    private fun uiTest(content: @Composable () -> Unit, block: SkikoComposeUiTest.() -> Unit) = runSkikoComposeUiTest(
        size = Size(420f, 1600f),
    ) {
        setContent { StackTheme { content() } }
        waitForIdle()
        block()
    }

    @Test
    fun deletingAnAccountIsAskedFirst() = uiTest({
        AccountDetailScreen(
            AccountDetailState(isLoading = false, account, showsProvisioning = true),
            AccountDetailActions(onOpen = { calls += it.name }, onAskDelete = { calls += "ask" }, onDelete = { calls += "delete" }),
        )
    }) {
        onNodeWithText("Certificates").performScrollTo().performClick()
        onNodeWithText("Delete account").performScrollTo().performClick()
        onNodeWithText("Are you sure", substring = true).assertExists()
        assertEquals(listOf("CERTIFICATES", "ask"), calls)
        onNode(hasText("Delete") and hasClickAction()).performClick()
        assertEquals("delete", calls.last())
    }

    @Test
    fun anAccountThatIsSignedOutOffersToSignIn() = uiTest({
        val signedOut = account.copy(authMethod = AccountAuthMethod.APPLE_ID_SIGN_IN)
        AccountDetailScreen(
            AccountDetailState(isLoading = false, signedOut, listOf(AccountIssue.SIGN_IN_EXPIRED), Repair.SIGN_IN),
            AccountDetailActions(onRepair = { calls += it.name }),
        )
    }) {
        onNodeWithText("Disconnected", useUnmergedTree = true).assertExists()
        onNodeWithText("Sign in again").performClick()
        assertEquals(listOf("SIGN_IN"), calls)
    }

    @Test
    fun everythingThatIsWrongIsTold() = uiTest({
        val issues = listOf(AccountIssue.MISSING_CREDENTIALS, AccountIssue.PENDING_AGREEMENTS)
        AccountDetailScreen(AccountDetailState(isLoading = false, account, issues), AccountDetailActions())
    }) {
        onNodeWithText("The credentials of this account", substring = true).assertExists()
        onNodeWithText("App Store Connect has agreements", substring = true).assertExists()
        // The badge says both: a screen reader does not have to look for the rest.
        onNode(
            hasContentDescription("credentials", substring = true) and hasContentDescription("agreements", substring = true),
        ).assertExists()
    }

    /** A file can end in the middle of the day. */
    @Test
    fun theEndOfASharedAccountHasItsTime() = uiTest({
        val end = Instant.parse("2026-03-09T12:34:00Z")
        AccountDetailScreen(AccountDetailState(isLoading = false, account.copy(expirationDate = end)), AccountDetailActions())
    }) {
        onNodeWithText(":34", substring = true).performScrollTo().assertExists()
    }

    @Test
    fun aHiddenSecretIsNotInTheScreen() = uiTest({
        AccountCredentialsScreen(
            AccountCredentialsState(
                isLoading = false,
                rows = listOf(
                    CredentialRow(CredentialField.KEY_ID, UiText.Plain("ABCDE12345")),
                    CredentialRow(CredentialField.PRIVATE_KEY, value = null),
                ),
            ),
            AccountCredentialsActions(onToggle = { calls += "show ${it.name}" }, onCopy = { calls += "copy ${it.name}" }),
            rememberStackSnackbarState(),
        )
    }) {
        onNodeWithText("ABCDE12345").assertExists()
        onAllNodesWithContentDescription("Copy", substring = true).onLast().performClick()
        assertEquals(listOf("copy PRIVATE_KEY"), calls)
    }

    @Test
    fun anEmptyListConnectsTheFirstAccount() = uiTest({
        AccountsScreen(AccountsState(isLoading = false, showsFirstAccountCard = false), AccountsActions(onAdd = { calls += "add" }))
    }) {
        onAllNodes(hasText("Add account") and hasClickAction()).onFirst().performClick()
        assertEquals(listOf("add"), calls)
    }

    @Test
    fun whatAPermissionImpliesCannotBeTakenAway() = uiTest({
        PermissionChoice(null, onTap = {}, onChosen = { calls += it.toString() })
    }) {
        onNodeWithText("Delete").performClick()
        onNodeWithText("View").assertIsNotEnabled()
        onNodeWithText("Edit").assertIsNotEnabled()
        onNodeWithText("OK").performClick()
        onNodeWithText("None").performClick()
        onNodeWithText("OK").performClick()
        onNodeWithText("None").performClick()
        onNodeWithText("OK").performClick()
        assertEquals(listOf("[VIEW, EDIT, DELETE]", "[]", "null"), calls)
    }

    @Test
    fun aFormSaysWhatIsMissingAfterTheTap() = uiTest({
        ExportForm(
            ExportAccountState(
                account,
                permissions = mapOf(AccountRuleResource.APPS to null),
                expiration = Instant.fromEpochSeconds(1_780_000_000),
                showsErrors = true,
            ),
            ExportFields(),
            ExportActions(),
            PaddingValues(),
        )
    }) {
        onNodeWithText("Choose the permissions, or None.").assertExists()
        onNodeWithText("Use at least 12 characters", substring = true).assertExists()
    }

    @Test
    fun aDeletionThatLeftSomethingSaysWhere() {
        val progress = AccountProgress(account.copy(providerType = ProviderType.GITHUB))
        assertEquals(StepState.PENDING, DeletionTexts.resetSteps(Deletion.All()).first().state)
        assertEquals(
            UiText.of(Res.string.was_deleted_with_something_to_check, account.name),
            DeletionTexts.resultTitle(Deletion.One(progress), Deletion.Outcome.DELETED_WITH_LEFTOVERS),
        )
        val kept = DeletionTexts.summary(Deletion.One(progress), Deletion.Outcome.ACCOUNT_KEPT)
        assertEquals(StatusTone.ERROR, kept[1].tone)
        assertTrue(DeletionTexts.leftovers(Deletion.One(progress)).isEmpty())
    }

    @Test
    fun anAccountHasPushOnlyWhereTheAppHasIt() = listOf(true, false).forEach { hasPush ->
        uiTest({
            CompositionLocalProvider(LocalHasPush provides hasPush) {
                AccountDetailScreen(AccountDetailState(isLoading = false, account), AccountDetailActions())
            }
        }) {
            onNodeWithText("Credentials").assertExists()
            if (hasPush) onNodeWithText("Push notifications").assertExists() else onNodeWithText("Push notifications").assertDoesNotExist()
        }
    }
}
