package one.zerosixteen.stackconnect.feature.authenticator.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonSize
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackOneTimeCode
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgressBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIssuerTile
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.tabularNumbers
import one.zerosixteen.stackconnect.core.model.OtpAlgorithm
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.algorithm
import one.zerosixteen.stackconnect.core.resources.android_seconds
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.code_not_found
import one.zerosixteen.stackconnect.core.resources.copy_code
import one.zerosixteen.stackconnect.core.resources.date_added
import one.zerosixteen.stackconnect.core.resources.delete_code
import one.zerosixteen.stackconnect.core.resources.details
import one.zerosixteen.stackconnect.core.resources.digits
import one.zerosixteen.stackconnect.core.resources.edit
import one.zerosixteen.stackconnect.core.resources.linked_account
import one.zerosixteen.stackconnect.core.resources.new_code_in_s
import one.zerosixteen.stackconnect.core.resources.period
import one.zerosixteen.stackconnect.core.resources.time_based_totp
import one.zerosixteen.stackconnect.core.resources.type
import one.zerosixteen.stackconnect.feature.authenticator.data.LinkableAccount
import one.zerosixteen.stackconnect.feature.authenticator.list.DeleteCodeDialog
import one.zerosixteen.stackconnect.feature.authenticator.otp.Countdown
import one.zerosixteen.stackconnect.feature.authenticator.otp.LiveCode
import one.zerosixteen.stackconnect.feature.authenticator.otp.displayName
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.time.Instant
import kotlin.time.toJavaInstant

/** @param onBack `null` beside the list. */
@Composable
internal fun CodeDetailScreen(
    state: CodeDetailState,
    live: () -> LiveCode?,
    snackbar: StackSnackbarState,
    onBack: (() -> Unit)?,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val details = (state.content as? CodeDetailContent.Loaded)?.details
    StackScaffold(
        topBar = { behavior ->
            StackTopAppBar(
                details?.name.orEmpty(),
                onBack = onBack,
                actions = listOf(StackAction(stringResource(Res.string.edit), StackIcons.Edit, onClick = onEdit))
                    .takeIf { details != null && !state.isLocked }
                    .orEmpty(),
                scrollBehavior = behavior,
            )
        },
        modifier = modifier,
        snackbar = snackbar,
    ) { padding ->
        val content = state.content
        when {
            content is CodeDetailContent.Loaded -> {
                Details(content.details, live, state.isDeleting, onCopy, onDelete, padding)
            }

            content is CodeDetailContent.Failed -> {
                StackErrorState(content.message.asString(), Modifier.padding(padding), onRetry)
            }

            // The screen is about to close.
            content is CodeDetailContent.Missing && !state.isDeleting && !state.isDeleted -> {
                StackEmptyState(stringResource(Res.string.code_not_found), Modifier.padding(padding), icon = StackIcons.ShieldLock)
            }

            else -> {
                StackLoading(Modifier.padding(padding))
            }
        }
    }
}

@Composable
private fun Details(
    details: CodeDetails,
    live: () -> LiveCode?,
    isDeleting: Boolean,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    padding: PaddingValues,
) {
    var isAsking by rememberSaveable { mutableStateOf(false) }
    StackFormColumn(padding) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            StackIssuerTile(details.name, size = Sizes.iconHero)
            Text(details.name, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            if (details.service.isNotEmpty() && details.account.isNotEmpty()) {
                Text(
                    details.account,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            live()?.let { CodeNow(it) }
            StackButton(
                stringResource(Res.string.copy_code),
                onCopy,
                Modifier.fillMaxWidth(),
                size = ButtonSize.MEDIUM,
                icon = StackIcons.ContentCopy,
            )
        }
        details.linked?.let { account ->
            Column {
                StackSectionHeader(stringResource(Res.string.linked_account))
                StackListRow(
                    account.name,
                    subtitle = account.provider.style.name,
                    leading = { StackProviderTile(account.provider) },
                    position = RowPosition(0, 1),
                )
            }
        }
        Column {
            StackSectionHeader(stringResource(Res.string.details))
            val rows = listOf(
                Res.string.type to stringResource(Res.string.time_based_totp),
                Res.string.algorithm to details.algorithm.displayName,
                Res.string.digits to details.digits.toString(),
                Res.string.period to pluralStringResource(Res.plurals.android_seconds, details.period, details.period),
                Res.string.date_added to details.createdAt.asDate(),
            )
            rows.forEachIndexed { index, (title, value) ->
                StackListRow(stringResource(title), value = value, position = RowPosition(index, rows.size))
            }
        }
        StackButton(
            stringResource(Res.string.delete_code),
            { isAsking = true },
            Modifier.align(Alignment.CenterHorizontally),
            emphasis = ButtonEmphasis.TEXT,
            isBusy = isDeleting,
            isDestructive = true,
        )
    }
    if (isAsking) {
        DeleteCodeDialog(
            details.name,
            onDelete = {
                isAsking = false
                onDelete()
            },
            onDismiss = { isAsking = false },
        )
    }
}

@Composable
private fun CodeNow(code: LiveCode) {
    val isEnding = code.countdown.isEnding
    StackOneTimeCode(code.text, isEnding = isEnding, isHidden = code.isHidden, isProminent = true)
    StackProgressBar(code.countdown.progress, tone = if (isEnding) StatusTone.ERROR else null)
    Text(
        stringResource(Res.string.new_code_in_s, code.countdown.secondsLeft),
        style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
        color = if (isEnding) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun Instant.asDate(): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withZone(ZoneId.systemDefault()).format(toJavaInstant())

private val previewDetails = CodeDetails(
    "Northwind ID",
    "dana@northwind.example",
    OtpAlgorithm.SHA1,
    6,
    30,
    Instant.parse("2026-01-15T12:00:00Z"),
    LinkableAccount("a", "Northwind Studio", ProviderType.APPLE),
)

@Composable
private fun PreviewDetail(content: CodeDetailContent, secondsLeft: Int = 21) = PreviewTheme {
    val live = LiveCode("123456", isHidden = false, Countdown(secondsLeft, 30))
    CodeDetailScreen(CodeDetailState(content), { live }, rememberStackSnackbarState(), {}, {}, {}, {}, {})
}

@StackScreenPreview
@Composable
private fun CodeDetailPreview() = PreviewDetail(CodeDetailContent.Loaded(previewDetails))

@StackScreenPreview
@Composable
private fun EndingCodeDetailPreview() = PreviewDetail(CodeDetailContent.Loaded(previewDetails.copy(linked = null)), secondsLeft = 4)

@StackScreenPreview
@Composable
private fun MissingCodePreview() = PreviewDetail(CodeDetailContent.Missing)
