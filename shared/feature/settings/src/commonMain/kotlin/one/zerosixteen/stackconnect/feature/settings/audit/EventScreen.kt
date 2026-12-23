package one.zerosixteen.stackconnect.feature.settings.audit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.TextStyle
import io.ktor.client.request.header
import io.ktor.http.isSuccess
import one.zerosixteen.stackconnect.core.designsystem.code.StackCodeBlock
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackCopyableRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.AuditColors
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.monospace
import one.zerosixteen.stackconnect.core.networkaudit.AuditBody
import one.zerosixteen.stackconnect.core.networkaudit.AuditBodyContent
import one.zerosixteen.stackconnect.core.networkaudit.AuditBodyFormat
import one.zerosixteen.stackconnect.core.networkaudit.AuditCategory
import one.zerosixteen.stackconnect.core.networkaudit.AuditCredential
import one.zerosixteen.stackconnect.core.networkaudit.AuditCredentialKind
import one.zerosixteen.stackconnect.core.networkaudit.AuditDirection
import one.zerosixteen.stackconnect.core.networkaudit.AuditEvent
import one.zerosixteen.stackconnect.core.networkaudit.AuditEventKind
import one.zerosixteen.stackconnect.core.networkaudit.AuditHeader
import one.zerosixteen.stackconnect.core.networkaudit.AuditRecorder
import one.zerosixteen.stackconnect.core.networkaudit.AuditSource
import one.zerosixteen.stackconnect.core.networkaudit.AuditStatus
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.account_used
import one.zerosixteen.stackconnect.core.resources.android_audit_app_values
import one.zerosixteen.stackconnect.core.resources.android_audit_tokens_footer
import one.zerosixteen.stackconnect.core.resources.android_milliseconds
import one.zerosixteen.stackconnect.core.resources.android_reveal_needs_lock
import one.zerosixteen.stackconnect.core.resources.android_reveal_with_lock
import one.zerosixteen.stackconnect.core.resources.app_data
import one.zerosixteen.stackconnect.core.resources.app_secret
import one.zerosixteen.stackconnect.core.resources.attempt
import one.zerosixteen.stackconnect.core.resources.binary_content_after_decompression
import one.zerosixteen.stackconnect.core.resources.binary_content_not_stored
import one.zerosixteen.stackconnect.core.resources.body
import one.zerosixteen.stackconnect.core.resources.compressed_not_decoded
import one.zerosixteen.stackconnect.core.resources.connection
import one.zerosixteen.stackconnect.core.resources.copy
import one.zerosixteen.stackconnect.core.resources.copy_all
import one.zerosixteen.stackconnect.core.resources.copy_full_url
import one.zerosixteen.stackconnect.core.resources.core_operation
import one.zerosixteen.stackconnect.core.resources.date_and_time
import one.zerosixteen.stackconnect.core.resources.days
import one.zerosixteen.stackconnect.core.resources.duration
import one.zerosixteen.stackconnect.core.resources.error
import one.zerosixteen.stackconnect.core.resources.event
import one.zerosixteen.stackconnect.core.resources.event_not_found
import one.zerosixteen.stackconnect.core.resources.export_event
import one.zerosixteen.stackconnect.core.resources.export_this_event
import one.zerosixteen.stackconnect.core.resources.failed_031a
import one.zerosixteen.stackconnect.core.resources.full_url
import one.zerosixteen.stackconnect.core.resources.headers
import one.zerosixteen.stackconnect.core.resources.headers_added_by_the_network_stack_while
import one.zerosixteen.stackconnect.core.resources.headers_secrets_masked
import one.zerosixteen.stackconnect.core.resources.hidden_belongs_to_stackconnect
import one.zerosixteen.stackconnect.core.resources.hide_token
import one.zerosixteen.stackconnect.core.resources.it_may_have_been_deleted_by_the
import one.zerosixteen.stackconnect.core.resources.masked
import one.zerosixteen.stackconnect.core.resources.method
import one.zerosixteen.stackconnect.core.resources.no_body
import one.zerosixteen.stackconnect.core.resources.no_headers
import one.zerosixteen.stackconnect.core.resources.not_available_the_request_failed_or_the
import one.zerosixteen.stackconnect.core.resources.not_recorded_full_bodies_was_off
import one.zerosixteen.stackconnect.core.resources.not_reported_by_the_caller
import one.zerosixteen.stackconnect.core.resources.on_the_wire
import one.zerosixteen.stackconnect.core.resources.only_the_first_256_kb_of_this_body_were
import one.zerosixteen.stackconnect.core.resources.operation
import one.zerosixteen.stackconnect.core.resources.origin
import one.zerosixteen.stackconnect.core.resources.protobuf_decoded_without_schema
import one.zerosixteen.stackconnect.core.resources.purpose
import one.zerosixteen.stackconnect.core.resources.received
import one.zerosixteen.stackconnect.core.resources.removed_from_the_log
import one.zerosixteen.stackconnect.core.resources.request_sent
import one.zerosixteen.stackconnect.core.resources.response_received
import one.zerosixteen.stackconnect.core.resources.retry
import one.zerosixteen.stackconnect.core.resources.secret
import one.zerosixteen.stackconnect.core.resources.sent_c16b
import one.zerosixteen.stackconnect.core.resources.show_less
import one.zerosixteen.stackconnect.core.resources.started_by
import one.zerosixteen.stackconnect.core.resources.summary
import one.zerosixteen.stackconnect.core.resources.view_full_body
import one.zerosixteen.stackconnect.core.resources.why_this_happened
import one.zerosixteen.stackconnect.feature.settings.common.asByteCount
import one.zerosixteen.stackconnect.feature.settings.common.asDate
import one.zerosixteen.stackconnect.feature.settings.common.asExactTime
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

internal class EventActions(
    /** `null` beside the list. */
    val onBack: (() -> Unit)? = null,
    val onReveal: () -> Unit = {},
    val onHide: () -> Unit = {},
    /** @param label what was copied, in words */
    val onCopy: (label: String, text: String) -> Unit = { _, _ -> },
    val onCopySecret: (name: String, value: String) -> Unit = { _, _ -> },
    val onExport: () -> Unit = {},
)

/** One request with everything that is known about it. What is secret stays hidden until the user asks. */
@Composable
internal fun EventScreen(state: EventState, actions: EventActions, snackbar: StackSnackbarState = rememberStackSnackbarState()) {
    val event = state.event
    StackScaffold(
        topBar = {
            StackTopAppBar(
                stringResource(Res.string.event),
                onBack = actions.onBack,
                actions = listOfNotNull(
                    event?.let { StackAction(stringResource(Res.string.export_event), StackIcons.Share, onClick = actions.onExport) },
                ),
                scrollBehavior = it,
            )
        },
        snackbar = snackbar,
    ) { padding ->
        when {
            state.isLoading -> StackLoading(Modifier.padding(padding))

            event == null -> StackEmptyState(
                stringResource(Res.string.event_not_found),
                Modifier.padding(padding),
                stringResource(Res.string.it_may_have_been_deleted_by_the),
                StackIcons.Search,
            )

            else -> StackFormColumn(padding) {
                Header(event, actions.onCopy)
                Why(event, actions.onCopy)
                Facts(event, state)
                if (event.kind == AuditEventKind.HTTP) {
                    Traffic(event, state, actions)
                } else if (event.requestBody.content != AuditBodyContent.EMPTY) {
                    Body(event.requestBody, actions.onCopy)
                }
                StackButton(
                    stringResource(Res.string.export_this_event),
                    actions.onExport,
                    Modifier.fillMaxWidth(),
                    emphasis = ButtonEmphasis.TONAL,
                    icon = StackIcons.Share,
                )
            }
        }
    }
}

@Composable
private fun Header(event: AuditEvent, onCopy: (String, String) -> Unit) = StackCard {
    val colors = AuditColors.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        TintedTag(event.method, if (event.direction == AuditDirection.OUTBOUND) colors.blue else colors.green)
        val failed = stringResource(Res.string.failed_031a)
        TintedTag(AuditStatus.title(event, failed).ifEmpty { "—" }, if (event.isSuccess) colors.green else colors.red)
        CategoryTag(event.category)
    }
    CopyableText(event.host, MaterialTheme.typography.titleMedium, onCopy)
    if (event.path.isNotEmpty()) CopyableText(event.path, MaterialTheme.typography.bodyMedium.monospace(), onCopy)
    event.url?.let { url ->
        val label = stringResource(Res.string.full_url)
        StackButton(
            stringResource(Res.string.copy_full_url),
            { onCopy(label, url) },
            emphasis = ButtonEmphasis.TEXT,
            icon = StackIcons.ContentCopy,
        )
    }
}

@Composable
private fun CopyableText(text: String, style: TextStyle, onCopy: (String, String) -> Unit) =
    Row(verticalAlignment = Alignment.CenterVertically) {
        SelectionContainer(Modifier.weight(1f)) { Text(text, style = style) }
        StackIconButton(StackIcons.ContentCopy, stringResource(Res.string.copy) + ": " + text.take(LABEL_LENGTH), { onCopy(text, text) })
    }

@Composable
private fun Why(event: AuditEvent, onCopy: (String, String) -> Unit) = Column {
    StackSectionHeader(stringResource(Res.string.why_this_happened))
    val unknown = stringResource(Res.string.not_reported_by_the_caller)
    val rows = listOfNotNull(
        Res.string.origin to (event.origin ?: unknown),
        event.parentOrigin?.let { Res.string.started_by to it },
        event.attempt?.takeIf { it > 1 }?.let { Res.string.attempt to stringResource(Res.string.retry, it) },
        Res.string.account_used to (event.accountName ?: unknown),
        Res.string.purpose to (event.purpose ?: unknown),
        event.operation?.let { Res.string.core_operation to it },
    )
    rows.forEachIndexed { index, (name, value) ->
        val label = stringResource(name)
        StackCopyableRow(label, value, { onCopy(label, value) }, position = RowPosition(index, rows.size))
    }
}

@Composable
private fun Facts(event: AuditEvent, state: EventState) = Column {
    StackSectionHeader(stringResource(Res.string.summary))
    val rows = listOfNotNull(
        Res.string.date_and_time to event.date.asExactTime(),
        event.durationMillis?.let { Res.string.duration to stringResource(Res.string.android_milliseconds, it) },
        Res.string.sent_c16b to sizeText(event.bytesSent, event.wireBytesSent),
        Res.string.received to sizeText(event.bytesReceived, event.wireBytesReceived),
        event.connection?.let { Res.string.connection to it },
        event.errorDescription?.let { Res.string.error to it },
        state.expiry?.let { expiry ->
            Res.string.removed_from_the_log to "${expiry.asDate()} · ${stringResource(Res.string.days, state.retentionDays)}"
        },
    )
    rows.forEachIndexed { index, (name, value) ->
        StackListRow(value, overline = stringResource(name), position = RowPosition(index, rows.size))
    }
}

/** With the size on the network when it was compressed. */
@Composable
private fun sizeText(size: Long, onWire: Long?): String =
    if (onWire == null ||
        onWire == size
    ) {
        size.asByteCount()
    } else {
        "${size.asByteCount()} ${stringResource(Res.string.on_the_wire, onWire.asByteCount())}"
    }

@Composable
private fun Traffic(event: AuditEvent, state: EventState, actions: EventActions) {
    var showsResponse by rememberSaveable { mutableStateOf(false) }
    val request = stringResource(Res.string.request_sent)
    val response = stringResource(Res.string.response_received)
    StackSegmentedChoice(listOf(false, true), showsResponse, { if (it) response else request }, { showsResponse = it })
    val headers = if (showsResponse) event.responseHeaders else event.requestHeaders
    if (event.hidesAppData || headers.any { it.isAppData }) {
        StackMessageCard(
            stringResource(Res.string.android_audit_app_values),
            title = stringResource(Res.string.hidden_belongs_to_stackconnect),
            icon = StackIcons.LockFilled,
        )
    }
    Headers(event, headers, isRequest = !showsResponse, state, actions)
    key(showsResponse) { Body(if (showsResponse) event.responseBody else event.requestBody, actions.onCopy) }
}

@Composable
private fun Headers(event: AuditEvent, headers: List<AuditHeader>, isRequest: Boolean, state: EventState, actions: EventActions) = Column {
    val masked = stringResource(Res.string.headers_secrets_masked)
    StackSectionHeader(stringResource(Res.string.headers)) {
        if (headers.isNotEmpty()) {
            StackButton(
                stringResource(Res.string.copy_all),
                // Never in clear, not even after a reveal.
                { actions.onCopy(masked, headers.joinToString("\n") { "${it.name}: ${it.hiddenValue}" }) },
                emphasis = ButtonEmphasis.TEXT,
            )
        }
    }
    if (headers.isEmpty()) StackPlaceholderRow(stringResource(Res.string.no_headers))
    headers.forEachIndexed { index, header ->
        val secret = state.revealed?.get(AuditRecorder.secretKey(isRequest, index))
        HeaderRow(header, secret, event.category, RowPosition(index, headers.size), actions)
    }
    if (state.hasSecrets) {
        if (state.revealed == null) {
            StackButton(
                stringResource(Res.string.android_reveal_with_lock),
                actions.onReveal,
                Modifier.padding(top = Spacing.m),
                emphasis = ButtonEmphasis.TONAL,
                icon = StackIcons.Visibility,
                enabled = state.canReveal,
            )
            if (!state.canReveal) StackSectionFooter(stringResource(Res.string.android_reveal_needs_lock))
        } else {
            StackButton(
                stringResource(Res.string.hide_token),
                actions.onHide,
                Modifier.padding(top = Spacing.m),
                emphasis = ButtonEmphasis.TONAL,
                icon = StackIcons.VisibilityOff,
            )
        }
        StackSectionFooter(stringResource(Res.string.android_audit_tokens_footer))
    }
    if (isRequest && event.source == AuditSource.RUST_CORE) {
        StackSectionFooter(stringResource(Res.string.headers_added_by_the_network_stack_while))
    }
}

private val AuditHeader.hiddenValue: String get() = if (isSecret) maskedPreview ?: value else value

@Composable
private fun HeaderRow(header: AuditHeader, secret: String?, category: AuditCategory, position: RowPosition, actions: EventActions) {
    val colors = AuditColors.current
    val maskedName = stringResource(Res.string.masked, header.name)
    StackRow(
        position = position,
        trailing = {
            StackIconButton(
                StackIcons.ContentCopy,
                stringResource(Res.string.copy) + ": " + header.name,
                {
                    when {
                        secret != null -> actions.onCopySecret(header.name, secret)
                        header.isSecret -> actions.onCopy(maskedName, header.hiddenValue)
                        else -> actions.onCopy(header.name, header.value)
                    }
                },
            )
        },
        supporting = { Text(secret ?: header.hiddenValue, style = MaterialTheme.typography.bodyMedium.monospace()) },
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(header.name, style = MaterialTheme.typography.labelLarge)
            when {
                header.isAppData -> TintedTag(stringResource(Res.string.app_data), colors.purple)
                header.isSecret && category == AuditCategory.TELEMETRY -> TintedTag(stringResource(Res.string.app_secret), colors.purple)
                header.isSecret -> TintedTag(stringResource(Res.string.secret), colors.orange)
            }
        }
    }
}

@Composable
private fun Body(body: AuditBody, onCopy: (String, String) -> Unit) = Column {
    val label = stringResource(Res.string.body)
    val details = body.details
    StackSectionHeader(if (details.isEmpty()) label else "$label · $details")
    val text = body.text
    if (text == null) {
        StackPlaceholderRow(body.note())
        return@Column
    }
    var isWhole by rememberSaveable { mutableStateOf(false) }
    val isLong = remember(text) { text.lineSequence().drop(COLLAPSED_LINES).any() }
    StackCodeBlock(
        text,
        maxLines = if (isWhole) Int.MAX_VALUE else COLLAPSED_LINES,
        onCopy = { onCopy(label, text) },
    )
    if (isLong) {
        StackButton(
            stringResource(if (isWhole) Res.string.show_less else Res.string.view_full_body),
            { isWhole = !isWhole },
            emphasis = ButtonEmphasis.TEXT,
        )
    }
    if (body.isTruncated) StackSectionFooter(stringResource(Res.string.only_the_first_256_kb_of_this_body_were))
    if (body.format == AuditBodyFormat.PROTOBUF) StackSectionFooter(stringResource(Res.string.protobuf_decoded_without_schema))
}

/** `610 B gzip → 1.8 KB JSON`. */
internal val AuditBody.details: String
    get() {
        if (byteCount == 0L) return ""
        val kind = when (format) {
            AuditBodyFormat.JSON -> " JSON"
            AuditBodyFormat.PROTOBUF -> " Protobuf"
            AuditBodyFormat.TEXT, null -> ""
        }
        val decoded = decodedByteCount
        return if (encoding != null && decoded != null) {
            "${byteCount.asByteCount()} $encoding → ${decoded.asByteCount()}$kind"
        } else {
            byteCount.asByteCount() + kind
        }
    }

/** Why there is no text. */
@Composable
private fun AuditBody.note(): String {
    val encoding = encoding
    val decoded = decodedByteCount
    return when (content) {
        AuditBodyContent.NOT_RECORDED -> stringResource(Res.string.not_recorded_full_bodies_was_off)

        AuditBodyContent.UNAVAILABLE -> stringResource(Res.string.not_available_the_request_failed_or_the)

        AuditBodyContent.EMPTY, AuditBodyContent.TEXT -> stringResource(Res.string.no_body)

        AuditBodyContent.BINARY -> when {
            encoding == null -> stringResource(Res.string.binary_content_not_stored)
            decoded == null -> stringResource(Res.string.compressed_not_decoded, encoding)
            else -> stringResource(Res.string.binary_content_after_decompression, decoded.asByteCount())
        }
    }
}

private const val COLLAPSED_LINES = 40
private const val LABEL_LENGTH = 60

internal val previewEvent = AuditEvent(
    id = "1",
    kind = AuditEventKind.HTTP,
    direction = AuditDirection.OUTBOUND,
    category = AuditCategory.APPLE,
    date = Instant.fromEpochSeconds(1_780_000_000),
    durationMillis = 312,
    method = "GET",
    url = "https://api.appstoreconnect.apple.com/v1/apps?limit=200",
    host = "api.appstoreconnect.apple.com",
    path = "/v1/apps",
    statusCode = 200,
    bytesReceived = 1_800,
    wireBytesReceived = 610,
    connection = "TLS 1.3 · HTTP/2",
    origin = "Apps · fetch apps",
    accountName = "Northwind Studio",
    requestHeaders = listOf(
        AuditHeader("Authorization", "[MASKED]", isSecret = true, maskedPreview = "Bearer eyJhbG••••••••"),
        AuditHeader("Accept", "application/json"),
    ),
    requestBody = AuditBody.Empty,
    responseBody = AuditBody(
        AuditBodyContent.TEXT,
        "{\n  \"data\": []\n}",
        610,
        "application/json",
        encoding = "gzip",
        decodedByteCount = 1_800,
        format = AuditBodyFormat.JSON,
    ),
    credential = AuditCredential(AuditCredentialKind.APP_STORE_CONNECT_JWT),
    sealedSecrets = "sealed",
    source = AuditSource.RUST_CORE,
)

@StackScreenPreview
@Composable
private fun EventPreview() = PreviewTheme { EventScreen(EventState(false, previewEvent), EventActions(onBack = {})) }

@StackScreenPreview
@Composable
private fun MissingEventPreview() = PreviewTheme { EventScreen(EventState(false), EventActions(onBack = {})) }
