package one.zerosixteen.stackconnect.feature.firebase.common

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorCategory
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsErrorPresentation
import one.zerosixteen.stackconnect.core.appstoreui.rememberTextSharer
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.messages
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.analytics.TrackErrorShown
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackPermissionRequest
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.navigation.ConnectAccountRoute
import one.zerosixteen.stackconnect.core.navigation.ConnectSource
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.account_that_needs_access
import one.zerosixteen.stackconnect.core.resources.allow_analytics_access
import one.zerosixteen.stackconnect.core.resources.allow_remote_config_access
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.ask_an_admin
import one.zerosixteen.stackconnect.core.resources.firebase
import one.zerosixteen.stackconnect.core.resources.go_back
import one.zerosixteen.stackconnect.core.resources.google_didnt_grant_the_permission_its
import one.zerosixteen.stackconnect.core.resources.google_may_warn_that_it_hasnt_verified
import one.zerosixteen.stackconnect.core.resources.grant_access
import one.zerosixteen.stackconnect.core.resources.no_credentials_found_for_this_account_a55d
import one.zerosixteen.stackconnect.core.resources.re_import_file
import one.zerosixteen.stackconnect.core.resources.reconnect_account
import one.zerosixteen.stackconnect.core.resources.service_account_key_required
import one.zerosixteen.stackconnect.core.resources.share_link
import one.zerosixteen.stackconnect.core.resources.sign_in_again
import one.zerosixteen.stackconnect.core.resources.sign_in_to_google_again
import one.zerosixteen.stackconnect.core.resources.this_account_doesnt_have_access_to
import one.zerosixteen.stackconnect.core.resources.to_read_and_publish_your_remote_config
import one.zerosixteen.stackconnect.core.resources.to_show_your_google_analytics_reports
import one.zerosixteen.stackconnect.core.resources.your_google_sign_in_expired_or_was_16fd
import org.jetbrains.compose.resources.stringResource

internal class FailureActions(
    val onRetry: () -> Unit = {},
    /** Opens the wizard that signs in again or takes a new key. */
    val onReconnect: () -> Unit = {},
    val onGrant: () -> Unit = {},
    val onBack: (() -> Unit)? = null,
    val onTap: (AnalyticsButton) -> Unit = {},
    val onAskAdmin: (AccessRequest) -> Unit = {},
    val grant: StateFlow<GrantState> = MutableStateFlow(GrantState()),
)

internal fun failureActions(
    viewModel: FirebaseViewModel,
    accountId: String,
    navigator: Navigator,
    onBack: (() -> Unit)? = navigator::back,
    onRetry: () -> Unit,
) = FailureActions(
    onRetry = onRetry,
    onReconnect = {
        viewModel.tap(AnalyticsButton.SIGN_IN_AGAIN)
        navigator.open(ConnectAccountRoute.reconnect(accountId, ConnectSource.OTHER))
    },
    onGrant = viewModel::grantAccess,
    onBack = onBack,
    onTap = viewModel::tap,
    onAskAdmin = { viewModel.tap(AnalyticsButton.SHARE_PERMISSION_REQUEST, details = it.details) },
    grant = viewModel.grant,
)

/** What a screen shows in place of its content. */
@Composable
internal fun FailureView(failure: FirebaseFailure, actions: FailureActions, modifier: Modifier = Modifier) {
    val grant by actions.grant.collectAsStateWithLifecycle()
    TrackErrorShown(failure.text.asString(), AnalyticsErrorPresentation.FULL_SCREEN, failure.category)
    val back = actions.onBack?.let {
        {
            actions.onTap(AnalyticsButton.BACK)
            it()
        }
    }
    val goBack = stringResource(Res.string.go_back)
    when (failure) {
        is FirebaseFailure.SignIn -> StackPermissionRequest(
            stringResource(Res.string.sign_in_to_google_again),
            failure.message.asString(),
            stringResource(Res.string.sign_in_again),
            actions.onReconnect,
            modifier,
            icon = StackIcons.PersonAlert,
            secondaryText = goBack,
            onSecondary = back,
        )

        is FirebaseFailure.Grant -> GrantRequest(failure, actions, back, grant, modifier)

        is FirebaseFailure.KeyRequired -> StackEmptyState(
            stringResource(Res.string.service_account_key_required),
            modifier,
            listOfNotNull(failure.message.asString(), failure.email).joinToString("\n\n"),
            StackIcons.Key,
            goBack.takeIf { back != null },
            back,
        )

        is FirebaseFailure.Refused -> RefusedView(failure, actions, modifier)

        is FirebaseFailure.Other -> StackErrorState(
            listOfNotNull(failure.message.asString(), failure.detail).joinToString("\n\n"),
            modifier,
            onRetry = {
                actions.onTap(AnalyticsButton.TRY_AGAIN)
                actions.onRetry()
            },
            onShare = failure.detail?.let { rememberShareError(failure, actions) },
            extra = if (failure.isDisconnected) {
                {
                    StackButton(stringResource(Res.string.reconnect_account), actions.onReconnect, emphasis = ButtonEmphasis.TEXT)
                }
            } else {
                null
            },
        )
    }
}

@Composable
private fun GrantRequest(
    failure: FirebaseFailure.Grant,
    actions: FailureActions,
    onBack: (() -> Unit)?,
    grant: GrantState,
    modifier: Modifier,
) {
    val isAnalytics = failure.area == FirebaseArea.ANALYTICS
    StackPermissionRequest(
        stringResource(if (isAnalytics) Res.string.allow_analytics_access else Res.string.allow_remote_config_access),
        listOfNotNull(
            stringResource(
                if (isAnalytics) Res.string.to_show_your_google_analytics_reports else Res.string.to_read_and_publish_your_remote_config,
            ),
            failure.email,
        ).joinToString("\n\n"),
        stringResource(Res.string.grant_access),
        actions.onGrant,
        modifier,
        notice = stringResource(Res.string.google_may_warn_that_it_hasnt_verified),
        feedback = grant.feedback?.asString(),
        isWorking = grant.isWorking,
        secondaryText = stringResource(Res.string.go_back),
        onSecondary = onBack,
    )
}

@Composable
private fun RefusedView(failure: FirebaseFailure.Refused, actions: FailureActions, modifier: Modifier) = StackErrorState(
    listOfNotNull(
        failure.message.asString(),
        failure.email?.let { stringResource(Res.string.account_that_needs_access, it) },
        failure.detail,
    ).joinToString("\n\n"),
    modifier,
    onRetry = {
        actions.onTap(AnalyticsButton.TRY_AGAIN)
        actions.onRetry()
    },
    extra = { AccessWays(failure, actions) },
)

/** Where the access is given, and the message for who can give it. */
@Composable
private fun AccessWays(failure: FirebaseFailure.Refused, actions: FailureActions) {
    val browser = LocalUriHandler.current
    val share = rememberTextSharer()
    val scope = rememberCoroutineScope()
    failure.link?.let { link ->
        StackButton(link.title.asString(), {
            actions.onTap(link.button)
            browser.openUri(link.url)
        }, emphasis = ButtonEmphasis.OUTLINED, icon = StackIcons.OpenInNew)
        val intro = link.shareIntro.asString()
        val subject = link.title.asString()
        StackButton(stringResource(Res.string.share_link), {
            actions.onTap(AnalyticsButton.SHARE_LINK)
            share("$intro\n${link.url}", subject)
        }, emphasis = ButtonEmphasis.TEXT, icon = StackIcons.Share)
    }
    failure.request?.let { request ->
        StackButton(stringResource(Res.string.ask_an_admin), {
            actions.onAskAdmin(request)
            scope.launch { request.compose().let { share(it.text, it.subject) } }
        }, emphasis = ButtonEmphasis.TEXT)
    }
}

@Composable
private fun rememberShareError(failure: FirebaseFailure, actions: FailureActions): () -> Unit {
    val share = rememberTextSharer()
    val text = listOfNotNull(failure.text.asString(), failure.details).joinToString("\n\n")
    val subject = stringResource(Res.string.firebase)
    return {
        actions.onTap(AnalyticsButton.SHARE_ERROR)
        share(text, subject)
    }
}

/** What is wrong with the account, over what it last read. */
@Composable
internal fun IssueCard(issues: List<AccountIssue>, onReconnect: () -> Unit) {
    val issue = issues.firstOrNull() ?: return
    val action = when (issue) {
        AccountIssue.SIGN_IN_EXPIRED -> stringResource(Res.string.sign_in_again)
        AccountIssue.SHARE_EXPIRED -> stringResource(Res.string.re_import_file)
        AccountIssue.MISSING_CREDENTIALS -> stringResource(Res.string.reconnect_account)
        else -> null
    }
    StackMessageCard(
        issues.messages(),
        Modifier.padding(horizontal = screenMargin(), vertical = Spacing.s),
        title = issue.label.text.asString(),
        tone = issue.label.tone,
        actions = action?.let { { StackButton(it, onReconnect, emphasis = ButtonEmphasis.TEXT) } },
    )
}

@StackScreenPreview
@Composable
private fun SignInPreview() = PreviewTheme {
    FailureView(FirebaseFailure.SignIn(UiText.of(Res.string.your_google_sign_in_expired_or_was_16fd)), FailureActions(onBack = {}))
}

@StackScreenPreview
@Composable
private fun GrantPreview() = PreviewTheme {
    FailureView(
        FirebaseFailure.Grant(FirebaseArea.ANALYTICS),
        FailureActions(
            onBack = {},
            grant = MutableStateFlow(GrantState(feedback = UiText.of(Res.string.google_didnt_grant_the_permission_its))),
        ),
    )
}

@StackScreenPreview
@Composable
private fun MissingRolePreview() = PreviewTheme {
    val email = "firebase-reader@northwind-labs.example"
    FailureView(
        FirebaseFailure.Refused(
            UiText.of(Res.string.this_account_doesnt_have_access_to),
            AnalyticsErrorCategory.FORBIDDEN,
            link = ConsoleLink.iam("trailhead"),
            email = email,
            request = AccessRequest(AccessRequest.Kind.ANALYTICS, "trailhead", email),
        ),
        FailureActions(),
    )
}

@StackScreenPreview
@Composable
private fun DisconnectedPreview() = PreviewTheme {
    FailureView(
        FirebaseFailure.Other(
            UiText.of(Res.string.no_credentials_found_for_this_account_a55d),
            AnalyticsErrorCategory.INVALID_CREDENTIALS,
            isDisconnected = true,
        ),
        FailureActions(),
    )
}
