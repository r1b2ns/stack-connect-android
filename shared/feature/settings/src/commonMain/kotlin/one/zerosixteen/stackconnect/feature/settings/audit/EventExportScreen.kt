package one.zerosixteen.stackconnect.feature.settings.audit

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoticeRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.networkaudit.AuditCategory
import one.zerosixteen.stackconnect.core.networkaudit.AuditCredentialKind
import one.zerosixteen.stackconnect.core.networkaudit.AuditEvent
import one.zerosixteen.stackconnect.core.networkaudit.AuditEventKind
import one.zerosixteen.stackconnect.core.networkaudit.AuditExportFormat
import one.zerosixteen.stackconnect.core.networkaudit.AuditTokenInclusion
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.a_readable_summary_good_for_pasting_in_a
import one.zerosixteen.stackconnect.core.resources.already_masked
import one.zerosixteen.stackconnect.core.resources.always_masked_curl_included
import one.zerosixteen.stackconnect.core.resources.android_audit_asc_token
import one.zerosixteen.stackconnect.core.resources.android_audit_copy_clears
import one.zerosixteen.stackconnect.core.resources.android_audit_curl_hint
import one.zerosixteen.stackconnect.core.resources.android_audit_google_token
import one.zerosixteen.stackconnect.core.resources.android_audit_har_event_hint
import one.zerosixteen.stackconnect.core.resources.android_save_to_device
import one.zerosixteen.stackconnect.core.resources.apple_id_session_cookies_refresh_token
import one.zerosixteen.stackconnect.core.resources.can_leave_unmasked
import one.zerosixteen.stackconnect.core.resources.copy
import one.zerosixteen.stackconnect.core.resources.credential
import one.zerosixteen.stackconnect.core.resources.event_not_found
import one.zerosixteen.stackconnect.core.resources.every_export_is_recorded_in_the_audit
import one.zerosixteen.stackconnect.core.resources.export_event
import one.zerosixteen.stackconnect.core.resources.include_body
import one.zerosixteen.stackconnect.core.resources.include_real_token
import one.zerosixteen.stackconnect.core.resources.it_may_have_been_deleted_by_the
import one.zerosixteen.stackconnect.core.resources.no_secret_headers_in_this_event_secrets
import one.zerosixteen.stackconnect.core.resources.of_response_already_masked
import one.zerosixteen.stackconnect.core.resources.secrets_will_be_masked_only_curl_can
import one.zerosixteen.stackconnect.core.resources.share
import one.zerosixteen.stackconnect.core.resources.short_lived_tokens_the_app_store_connect
import one.zerosixteen.stackconnect.core.resources.stackconnects_telemetry_key_never
import one.zerosixteen.stackconnect.core.resources.text_7198
import one.zerosixteen.stackconnect.core.resources.the_token_is_masked_the_command_returns
import one.zerosixteen.stackconnect.core.resources.the_tokens_expiry_isnt_known_so_it_cant
import one.zerosixteen.stackconnect.core.resources.the_whole_event_in_json_request_response
import one.zerosixteen.stackconnect.core.resources.this_command_carries_a_valid_token
import one.zerosixteen.stackconnect.core.resources.this_credential_cant_leave_unmasked
import one.zerosixteen.stackconnect.core.resources.this_is_stackconnects_own_telemetry_its
import one.zerosixteen.stackconnect.core.resources.token_expired_at_it_cant_be_included_the
import one.zerosixteen.stackconnect.core.resources.token_valid_for_more_min_expires_at
import one.zerosixteen.stackconnect.feature.settings.common.asByteCount
import one.zerosixteen.stackconnect.feature.settings.common.asTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

internal class EventExportActions(
    val onClose: () -> Unit = {},
    val onFormat: (AuditExportFormat) -> Unit = {},
    val onToken: (Boolean) -> Unit = {},
    val onBody: (Boolean) -> Unit = {},
    val onCopy: () -> Unit = {},
    val onSave: () -> Unit = {},
    /** `null` where files are not shared with other apps. */
    val onShare: (() -> Unit)? = null,
)

/** One event, as a command to repeat or as a file. */
@Composable
internal fun EventExportScreen(
    state: EventExportState,
    actions: EventExportActions,
    snackbar: StackSnackbarState = rememberStackSnackbarState(),
) {
    val event = state.event
    StackScaffold(
        topBar = {
            StackTopAppBar(
                stringResource(Res.string.export_event),
                onBack = actions.onClose,
                actions = listOfNotNull(
                    event?.let {
                        StackAction(stringResource(Res.string.android_save_to_device), StackIcons.Download, onClick = actions.onSave)
                    },
                ),
                scrollBehavior = it,
                isClose = true,
            )
        },
        snackbar = snackbar,
        bottomBar = {
            if (event != null) {
                StackFlowActions(
                    stringResource(Res.string.copy),
                    actions.onCopy,
                    secondaryText = stringResource(Res.string.share).takeIf { actions.onShare != null },
                    onSecondary = actions.onShare,
                )
            }
        },
    ) { padding ->
        when {
            state.isLoading -> StackLoading(Modifier.padding(padding))

            event == null -> StackEmptyState(
                stringResource(Res.string.event_not_found),
                Modifier.padding(padding),
                stringResource(Res.string.it_may_have_been_deleted_by_the),
                StackIcons.Search,
            )

            else -> StackFormColumn(padding) { Form(state, event, actions) }
        }
    }
}

@Composable
private fun ColumnScope.Form(state: EventExportState, event: AuditEvent, actions: EventExportActions) {
    EventRow(event.summary, RowPosition(0, 1))
    FormatChoice(
        listOf(
            Triple(AuditExportFormat.CURL, "cURL", Res.string.android_audit_curl_hint),
            Triple(AuditExportFormat.JSON, "JSON", Res.string.the_whole_event_in_json_request_response),
            Triple(AuditExportFormat.HAR, "HAR", Res.string.android_audit_har_event_hint),
            Triple(AuditExportFormat.TEXT, stringResource(Res.string.text_7198), Res.string.a_readable_summary_good_for_pasting_in_a),
        ).filter { event.kind == AuditEventKind.HTTP || (it.first != AuditExportFormat.CURL && it.first != AuditExportFormat.HAR) },
        state.format,
        actions.onFormat,
    )
    if (state.format == AuditExportFormat.CURL && state.token != AuditTokenInclusion.NotApplicable) Credential(state, actions.onToken)
    StackMessageCard(note(state, event), tone = if (state.includesToken) StatusTone.WARNING else StatusTone.NEUTRAL)
    val responseSize = event.responseBody.takeIf { it.text != null }?.byteCount
    StackToggleRow(
        stringResource(Res.string.include_body),
        state.includesBody,
        actions.onBody,
        subtitle = if (responseSize != null && state.format != AuditExportFormat.CURL) {
            stringResource(Res.string.of_response_already_masked, responseSize.asByteCount())
        } else {
            stringResource(Res.string.already_masked)
        },
        position = RowPosition(0, 1),
    )
    if (state.preview.isNotEmpty()) Preview(state.preview, onCopy = null)
    if (state.includesToken) StackSectionFooter(stringResource(Res.string.android_audit_copy_clears))
    StackSectionFooter(stringResource(Res.string.every_export_is_recorded_in_the_audit))
}

@Composable
private fun note(state: EventExportState, event: AuditEvent): String = when {
    event.category == AuditCategory.TELEMETRY -> stringResource(Res.string.this_is_stackconnects_own_telemetry_its)
    state.includesToken -> stringResource(Res.string.this_command_carries_a_valid_token)
    state.secretCount == 0 -> stringResource(Res.string.no_secret_headers_in_this_event_secrets)
    state.format == AuditExportFormat.CURL -> stringResource(Res.string.the_token_is_masked_the_command_returns)
    else -> stringResource(Res.string.secrets_will_be_masked_only_curl_can, state.secretCount)
}

@Composable
private fun Credential(state: EventExportState, onChange: (Boolean) -> Unit) = Column {
    val token = state.token
    StackSectionHeader(stringResource(Res.string.credential))
    StackToggleRow(
        stringResource(Res.string.include_real_token),
        state.includesToken,
        onChange,
        subtitle = stringResource(token.subtitle),
        enabled = token is AuditTokenInclusion.Available,
        position = RowPosition(0, 1),
    )
    val validity = when (token) {
        is AuditTokenInclusion.Available -> {
            stringResource(Res.string.token_valid_for_more_min_expires_at, state.minutesLeft, token.until.asTime())
        }

        is AuditTokenInclusion.Expired -> {
            stringResource(Res.string.token_expired_at_it_cant_be_included_the, token.at.asTime())
        }

        is AuditTokenInclusion.UnknownValidity -> {
            stringResource(Res.string.the_tokens_expiry_isnt_known_so_it_cant)
        }

        else -> {
            null
        }
    }
    if (validity != null) StackSectionFooter(validity)
    StackNoticeRow(
        stringResource(Res.string.can_leave_unmasked) + "\n" + stringResource(Res.string.short_lived_tokens_the_app_store_connect),
        icon = StackIcons.Key,
    )
    StackNoticeRow(
        stringResource(Res.string.always_masked_curl_included) + "\n" + stringResource(Res.string.apple_id_session_cookies_refresh_token),
        icon = StackIcons.Lock,
    )
}

private val AuditTokenInclusion.subtitle: StringResource
    get() {
        val kind = when (this) {
            is AuditTokenInclusion.Available -> kind
            is AuditTokenInclusion.Expired -> kind
            is AuditTokenInclusion.UnknownValidity -> kind
            else -> null
        }
        return when {
            this == AuditTokenInclusion.AppTelemetry -> Res.string.stackconnects_telemetry_key_never
            kind == AuditCredentialKind.APP_STORE_CONNECT_JWT -> Res.string.android_audit_asc_token
            kind == AuditCredentialKind.GOOGLE_ACCESS_TOKEN -> Res.string.android_audit_google_token
            else -> Res.string.this_credential_cant_leave_unmasked
        }
    }

@StackScreenPreview
@Composable
private fun EventExportPreview() = PreviewTheme {
    val until = Instant.fromEpochSeconds(1_780_000_600)
    val state = EventExportState(
        false,
        previewEvent,
        includesToken = true,
        token = AuditTokenInclusion.Available(AuditCredentialKind.APP_STORE_CONNECT_JWT, until),
        minutesLeft = 10,
        preview = "curl 'https://api.appstoreconnect.apple.com/v1/apps?limit=200' \\\n  -H 'Authorization: Bearer eyJhbGciOiJF…'",
    )
    EventExportScreen(state, EventExportActions(onShare = {}))
}
