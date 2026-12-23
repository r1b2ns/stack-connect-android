package one.zerosixteen.stackconnect.feature.accounts.wizard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackDisclosure
import one.zerosixteen.stackconnect.core.designsystem.component.StackExternalLink
import one.zerosixteen.stackconnect.core.designsystem.component.StackNumberedStepRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostInput
import one.zerosixteen.stackconnect.core.providers.codehosts.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.a_fine_grained_token_with_access_to_the
import one.zerosixteen.stackconnect.core.resources.a_personal_access_token_for_this
import one.zerosixteen.stackconnect.core.resources.a_personal_access_token_with_the_read
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.choose_the_repositories
import one.zerosixteen.stackconnect.core.resources.code_discovery_wizard_azure
import one.zerosixteen.stackconnect.core.resources.code_discovery_wizard_github
import one.zerosixteen.stackconnect.core.resources.code_feed_wizard_github
import one.zerosixteen.stackconnect.core.resources.code_issues_wizard_azure
import one.zerosixteen.stackconnect.core.resources.code_issues_wizard_github
import one.zerosixteen.stackconnect.core.resources.code_review_wizard_azure
import one.zerosixteen.stackconnect.core.resources.code_review_wizard_github
import one.zerosixteen.stackconnect.core.resources.code_write_wizard_azure
import one.zerosixteen.stackconnect.core.resources.code_write_wizard_github
import one.zerosixteen.stackconnect.core.resources.code_write_wizard_gitlab
import one.zerosixteen.stackconnect.core.resources.code_write_wizard_gitlab_reads
import one.zerosixteen.stackconnect.core.resources.come_back_here_and_paste_the_token_in
import one.zerosixteen.stackconnect.core.resources.copy_link
import one.zerosixteen.stackconnect.core.resources.copy_the_issuer_id_and_key_id
import one.zerosixteen.stackconnect.core.resources.copy_the_key_id
import one.zerosixteen.stackconnect.core.resources.create_a_json_key
import one.zerosixteen.stackconnect.core.resources.create_a_service_account
import one.zerosixteen.stackconnect.core.resources.create_a_token_on
import one.zerosixteen.stackconnect.core.resources.create_and_copy
import one.zerosixteen.stackconnect.core.resources.create_the_token
import one.zerosixteen.stackconnect.core.resources.download_the_p8_file
import one.zerosixteen.stackconnect.core.resources.enable_the_reporting_api
import one.zerosixteen.stackconnect.core.resources.for_analytics_also_enable_the_google
import one.zerosixteen.stackconnect.core.resources.generate_a_new_key
import one.zerosixteen.stackconnect.core.resources.generate_and_copy
import one.zerosixteen.stackconnect.core.resources.generate_new_private_key
import one.zerosixteen.stackconnect.core.resources.generate_your_key
import one.zerosixteen.stackconnect.core.resources.go_to_appstoreconnect_apple_com_and_sign
import one.zerosixteen.stackconnect.core.resources.go_to_console_cloud_google_com_and
import one.zerosixteen.stackconnect.core.resources.how_to_create_the_token
import one.zerosixteen.stackconnect.core.resources.how_to_generate_the_api_key
import one.zerosixteen.stackconnect.core.resources.how_to_generate_the_json_key
import one.zerosixteen.stackconnect.core.resources.how_to_set_up_the_service_account
import one.zerosixteen.stackconnect.core.resources.import_json_file
import one.zerosixteen.stackconnect.core.resources.import_p8_file
import one.zerosixteen.stackconnect.core.resources.import_the_json_file
import one.zerosixteen.stackconnect.core.resources.in_apis_services_library_search_for
import one.zerosixteen.stackconnect.core.resources.in_iam_admin_service_accounts_create_a
import one.zerosixteen.stackconnect.core.resources.in_play_google_com_console_go_to_users
import one.zerosixteen.stackconnect.core.resources.in_the_individual_api_key_section_of
import one.zerosixteen.stackconnect.core.resources.in_the_top_navigation_go_to_users_and
import one.zerosixteen.stackconnect.core.resources.in_users_and_access_select_your_own_name
import one.zerosixteen.stackconnect.core.resources.integrations_app_store_connect_api
import one.zerosixteen.stackconnect.core.resources.invite_it_in_play_console
import one.zerosixteen.stackconnect.core.resources.only_users_with_the_admin_role_can
import one.zerosixteen.stackconnect.core.resources.open_app_store_connect
import one.zerosixteen.stackconnect.core.resources.open_app_store_connect_api
import one.zerosixteen.stackconnect.core.resources.open_google_cloud_console
import one.zerosixteen.stackconnect.core.resources.open_people_in_app_store_connect
import one.zerosixteen.stackconnect.core.resources.open_service_accounts
import one.zerosixteen.stackconnect.core.resources.open_service_accounts_in_firebase
import one.zerosixteen.stackconnect.core.resources.open_service_accounts_in_google_cloud
import one.zerosixteen.stackconnect.core.resources.open_the_google_analytics_data_api
import one.zerosixteen.stackconnect.core.resources.open_the_reporting_api
import one.zerosixteen.stackconnect.core.resources.open_the_service_account_go_to_keys_add
import one.zerosixteen.stackconnect.core.resources.open_users_and_permissions
import one.zerosixteen.stackconnect.core.resources.paste_it_above
import one.zerosixteen.stackconnect.core.resources.paste_the_token
import one.zerosixteen.stackconnect.core.resources.play_console_access_can_take_a_while
import one.zerosixteen.stackconnect.core.resources.read_only_permissions_metadata_contents
import one.zerosixteen.stackconnect.core.resources.read_scopes_code_build_work_items_and
import one.zerosixteen.stackconnect.core.resources.select_the_integrations_tab_then_choose
import one.zerosixteen.stackconnect.core.resources.tap_create_and_copy_the_token_azure
import one.zerosixteen.stackconnect.core.resources.tap_create_token_and_copy_it_gitlab
import one.zerosixteen.stackconnect.core.resources.tap_download_api_key_this_is_the_only
import one.zerosixteen.stackconnect.core.resources.tap_generate_token_and_copy_it_github
import one.zerosixteen.stackconnect.core.resources.tap_the_button_below_and_sign_in_with
import one.zerosixteen.stackconnect.core.resources.tap_the_button_below_choose_your
import one.zerosixteen.stackconnect.core.resources.tap_the_button_below_the_name_and_read
import one.zerosixteen.stackconnect.core.resources.tap_the_button_below_the_name_and_the
import one.zerosixteen.stackconnect.core.resources.tap_the_button_give_the_key_a_name
import one.zerosixteen.stackconnect.core.resources.team_keys_need_the_admin_role
import one.zerosixteen.stackconnect.core.resources.the_issuer_id_appears_at_the_top_of_the
import one.zerosixteen.stackconnect.core.resources.the_key_id_is_listed_next_to_your_key
import one.zerosixteen.stackconnect.core.resources.under_firebase_admin_sdk_tap_generate
import one.zerosixteen.stackconnect.core.resources.under_repository_access_pick_the
import one.zerosixteen.stackconnect.core.resources.users_and_access
import one.zerosixteen.stackconnect.core.resources.users_and_access_your_user
import one.zerosixteen.stackconnect.core.resources.your_browser_downloads_a_json_file_tap
import one.zerosixteen.stackconnect.feature.accounts.platform.rememberSystemActions
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import java.net.URLEncoder

/** A page to open, or to copy the address of when it is opened on a computer. */
@Immutable
internal data class TutorialLink(val label: UiText, val url: String, val open: AnalyticsButton, val copy: AnalyticsButton)

/** What a step of a tutorial does in the app. */
internal enum class TutorialAction { IMPORT_KEY, IMPORT_SERVICE_ACCOUNT, PASTE_TOKEN }

@Immutable
internal data class TutorialStep(
    val title: StringResource,
    val detail: StringResource,
    val link: TutorialLink? = null,
    val action: TutorialAction? = null,
)

@Immutable
internal data class Tutorial(
    val title: StringResource,
    val steps: List<TutorialStep>,
    val note: StringResource? = null,
    val noteLink: TutorialLink? = null,
)

/** How to get each kind of credential on the website of its service. */
internal object Tutorials {
    val teamKey = Tutorial(
        Res.string.how_to_generate_the_api_key,
        listOf(
            TutorialStep(Res.string.open_app_store_connect, Res.string.go_to_appstoreconnect_apple_com_and_sign),
            TutorialStep(Res.string.users_and_access, Res.string.in_the_top_navigation_go_to_users_and),
            TutorialStep(
                Res.string.integrations_app_store_connect_api,
                Res.string.select_the_integrations_tab_then_choose,
                TutorialLink(
                    UiText.of(Res.string.open_app_store_connect_api),
                    "https://appstoreconnect.apple.com/access/integrations/api",
                    AnalyticsButton.TUTORIAL_ASCAPIKEYS,
                    AnalyticsButton.COPY_TUTORIAL_ASCAPIKEYS,
                ),
            ),
            TutorialStep(Res.string.team_keys_need_the_admin_role, Res.string.only_users_with_the_admin_role_can),
            TutorialStep(Res.string.generate_a_new_key, Res.string.tap_the_button_give_the_key_a_name),
            TutorialStep(Res.string.copy_the_issuer_id_and_key_id, Res.string.the_issuer_id_appears_at_the_top_of_the),
            downloadKey(),
        ),
    )

    val individualKey = Tutorial(
        Res.string.how_to_generate_the_api_key,
        listOf(
            TutorialStep(Res.string.open_app_store_connect, Res.string.go_to_appstoreconnect_apple_com_and_sign),
            TutorialStep(
                Res.string.users_and_access_your_user,
                Res.string.in_users_and_access_select_your_own_name,
                TutorialLink(
                    UiText.of(Res.string.open_people_in_app_store_connect),
                    "https://appstoreconnect.apple.com/access/users",
                    AnalyticsButton.TUTORIAL_ASCPEOPLE,
                    AnalyticsButton.COPY_TUTORIAL_ASCPEOPLE,
                ),
            ),
            TutorialStep(Res.string.generate_your_key, Res.string.in_the_individual_api_key_section_of),
            TutorialStep(Res.string.copy_the_key_id, Res.string.the_key_id_is_listed_next_to_your_key),
            downloadKey(),
        ),
    )

    private fun downloadKey() = TutorialStep(
        Res.string.download_the_p8_file,
        Res.string.tap_download_api_key_this_is_the_only,
        action = TutorialAction.IMPORT_KEY,
    )

    val firebase = Tutorial(
        Res.string.how_to_generate_the_json_key,
        listOf(
            TutorialStep(
                Res.string.open_service_accounts,
                Res.string.tap_the_button_below_and_sign_in_with,
                TutorialLink(
                    UiText.of(Res.string.open_service_accounts_in_firebase),
                    "https://console.firebase.google.com/project/_/settings/serviceaccounts/adminsdk",
                    AnalyticsButton.TUTORIAL_FIREBASE_SERVICE_ACCOUNTS,
                    AnalyticsButton.COPY_TUTORIAL_FIREBASE_SERVICE_ACCOUNTS,
                ),
            ),
            TutorialStep(Res.string.generate_new_private_key, Res.string.under_firebase_admin_sdk_tap_generate),
            importServiceAccount(),
        ),
        note = Res.string.for_analytics_also_enable_the_google,
        noteLink = TutorialLink(
            UiText.of(Res.string.open_the_google_analytics_data_api),
            "https://console.cloud.google.com/apis/library/analyticsdata.googleapis.com",
            AnalyticsButton.TUTORIAL_ANALYTICS_DATA_API,
            AnalyticsButton.COPY_TUTORIAL_ANALYTICS_DATA_API,
        ),
    )

    val googlePlay = Tutorial(
        Res.string.how_to_set_up_the_service_account,
        listOf(
            TutorialStep(Res.string.open_google_cloud_console, Res.string.go_to_console_cloud_google_com_and),
            TutorialStep(
                Res.string.enable_the_reporting_api,
                Res.string.in_apis_services_library_search_for,
                TutorialLink(
                    UiText.of(Res.string.open_the_reporting_api),
                    "https://console.cloud.google.com/apis/library/playdeveloperreporting.googleapis.com",
                    AnalyticsButton.TUTORIAL_PLAY_REPORTING_API,
                    AnalyticsButton.COPY_TUTORIAL_PLAY_REPORTING_API,
                ),
            ),
            TutorialStep(
                Res.string.create_a_service_account,
                Res.string.in_iam_admin_service_accounts_create_a,
                TutorialLink(
                    UiText.of(Res.string.open_service_accounts_in_google_cloud),
                    "https://console.cloud.google.com/iam-admin/serviceaccounts",
                    AnalyticsButton.TUTORIAL_GCPSERVICE_ACCOUNTS,
                    AnalyticsButton.COPY_TUTORIAL_GCPSERVICE_ACCOUNTS,
                ),
            ),
            TutorialStep(Res.string.create_a_json_key, Res.string.open_the_service_account_go_to_keys_add),
            TutorialStep(
                Res.string.invite_it_in_play_console,
                Res.string.in_play_google_com_console_go_to_users,
                TutorialLink(
                    UiText.of(Res.string.open_users_and_permissions),
                    "https://play.google.com/console/users-and-permissions",
                    AnalyticsButton.TUTORIAL_PLAY_USERS_PERMISSIONS,
                    AnalyticsButton.COPY_TUTORIAL_PLAY_USERS_PERMISSIONS,
                ),
            ),
            importServiceAccount(),
        ),
        note = Res.string.play_console_access_can_take_a_while,
    )

    private fun importServiceAccount() = TutorialStep(
        Res.string.import_the_json_file,
        Res.string.your_browser_downloads_a_json_file_tap,
        action = TutorialAction.IMPORT_SERVICE_ACCOUNT,
    )

    /** @param address what was typed so far: the page is on that GitLab, or of that organization */
    fun token(host: CodeHostKind, address: String): Tutorial {
        val link = TutorialLink(
            UiText.of(Res.string.create_a_token_on, host.displayName),
            tokenPage(host, address),
            AnalyticsButton.TOKEN_PAGE,
            AnalyticsButton.COPY_TOKEN_PAGE,
        )
        val paste = TutorialStep(
            Res.string.paste_it_above,
            Res.string.come_back_here_and_paste_the_token_in,
            action = TutorialAction.PASTE_TOKEN,
        )
        val steps = when (host) {
            CodeHostKind.GITLAB -> listOf(
                TutorialStep(Res.string.create_the_token, Res.string.tap_the_button_below_the_name_and_the, link),
                TutorialStep(Res.string.create_and_copy, Res.string.tap_create_token_and_copy_it_gitlab),
            )

            CodeHostKind.AZURE_DEV_OPS -> listOf(
                TutorialStep(Res.string.create_the_token, Res.string.tap_the_button_below_choose_your, link),
                TutorialStep(Res.string.create_and_copy, Res.string.tap_create_and_copy_the_token_azure),
            )

            CodeHostKind.GITHUB, CodeHostKind.UNKNOWN -> listOf(
                TutorialStep(Res.string.create_the_token, Res.string.tap_the_button_below_the_name_and_read, link),
                TutorialStep(Res.string.choose_the_repositories, Res.string.under_repository_access_pick_the),
                TutorialStep(Res.string.generate_and_copy, Res.string.tap_generate_token_and_copy_it_github),
            )
        }
        return Tutorial(Res.string.how_to_create_the_token, steps + paste)
    }

    /** The name and the permissions are filled in where the host allows it. */
    fun tokenPage(host: CodeHostKind, address: String): String {
        val name = "name=StackConnect&description=" + URLEncoder.encode("Access for the StackConnect app", "UTF-8").replace("+", "%20")
        return when (host) {
            CodeHostKind.GITLAB -> {
                val instance = CodeHostInput.instanceUrl(address) ?: CodeHostInput.GITLAB
                "$instance/-/user_settings/personal_access_tokens?$name&scopes=read_api"
            }

            CodeHostKind.AZURE_DEV_OPS -> {
                CodeHostInput
                    .organization(address)
                    ?.let { "https://dev.azure.com/$it/_usersSettings/tokens" }
                    ?: "https://dev.azure.com"
            }

            CodeHostKind.GITHUB, CodeHostKind.UNKNOWN -> {
                val permissions = listOf("metadata", "contents", "pull_requests", "actions", "issues").joinToString("&") { "$it=read" }
                "https://github.com/settings/personal-access-tokens/new?$name&$permissions"
            }
        }
    }

    /** What the token has to be allowed, the needed first. */
    fun tokenNeeds(host: CodeHostKind, showsFeed: Boolean): List<StringResource> = when (host) {
        CodeHostKind.GITLAB -> listOf(
            Res.string.a_personal_access_token_with_the_read,
            Res.string.code_write_wizard_gitlab_reads,
            Res.string.code_write_wizard_gitlab,
        )

        CodeHostKind.AZURE_DEV_OPS -> listOf(
            Res.string.a_personal_access_token_for_this,
            Res.string.read_scopes_code_build_work_items_and,
            Res.string.code_write_wizard_azure,
            Res.string.code_review_wizard_azure,
            Res.string.code_issues_wizard_azure,
            Res.string.code_discovery_wizard_azure,
        )

        CodeHostKind.GITHUB, CodeHostKind.UNKNOWN -> listOfNotNull(
            Res.string.a_fine_grained_token_with_access_to_the,
            Res.string.read_only_permissions_metadata_contents,
            Res.string.code_write_wizard_github,
            Res.string.code_review_wizard_github,
            Res.string.code_issues_wizard_github,
            Res.string.code_discovery_wizard_github,
            Res.string.code_feed_wizard_github.takeIf { showsFeed },
        )
    }
}

@Composable
internal fun TutorialSteps(tutorial: Tutorial, onTap: (AnalyticsButton) -> Unit, onAction: (TutorialAction) -> Unit) = Column {
    tutorial.steps.forEachIndexed { index, step ->
        StackNumberedStepRow(
            index + 1,
            stringResource(step.title),
            detail = stringResource(step.detail),
            accessory = when {
                step.link != null -> ({ LinkButtons(step.link, onTap) })
                step.action != null -> ({ ActionButton(step.action, onAction) })
                else -> null
            },
        )
    }
    tutorial.note?.let { StackSectionFooter(stringResource(it)) }
    tutorial.noteLink?.let { LinkButtons(it, onTap) }
}

/** The steps, open or behind their title. */
@Composable
internal fun CollapsibleTutorial(tutorial: Tutorial, onTap: (AnalyticsButton) -> Unit, onAction: (TutorialAction) -> Unit) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    Column {
        StackDisclosure(stringResource(tutorial.title), isExpanded, { isExpanded = !isExpanded })
        AnimatedVisibility(isExpanded) { TutorialSteps(tutorial, onTap, onAction) }
    }
}

@Composable
private fun LinkButtons(link: TutorialLink, onTap: (AnalyticsButton) -> Unit) {
    val system = rememberSystemActions()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), itemVerticalAlignment = Alignment.CenterVertically) {
        StackExternalLink(
            link.label.asString(),
            onOpen = {
                onTap(link.open)
                system.openLink(link.url)
            },
        )
        StackButton(
            stringResource(Res.string.copy_link),
            onClick = {
                onTap(link.copy)
                system.copy(link.url)
            },
            emphasis = ButtonEmphasis.TEXT,
            icon = StackIcons.ContentCopy,
        )
    }
}

@Composable
private fun ActionButton(action: TutorialAction, onAction: (TutorialAction) -> Unit) = StackButton(
    stringResource(
        when (action) {
            TutorialAction.IMPORT_KEY -> Res.string.import_p8_file
            TutorialAction.IMPORT_SERVICE_ACCOUNT -> Res.string.import_json_file
            TutorialAction.PASTE_TOKEN -> Res.string.paste_the_token
        },
    ),
    onClick = { onAction(action) },
    emphasis = ButtonEmphasis.OUTLINED,
    icon = if (action == TutorialAction.PASTE_TOKEN) StackIcons.ContentPaste else StackIcons.UploadFile,
)
