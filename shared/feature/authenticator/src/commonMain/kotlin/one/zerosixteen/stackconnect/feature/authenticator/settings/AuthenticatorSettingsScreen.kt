package one.zerosixteen.stackconnect.feature.authenticator.settings

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.authenticator_settings
import one.zerosixteen.stackconnect.core.resources.codes_show_as_dots_until_you_tap_them
import one.zerosixteen.stackconnect.core.resources.group_by_linked_account
import one.zerosixteen.stackconnect.core.resources.hide_codes_until_tapped
import one.zerosixteen.stackconnect.core.resources.list
import one.zerosixteen.stackconnect.core.resources.open_settings
import one.zerosixteen.stackconnect.core.resources.security
import one.zerosixteen.stackconnect.core.resources.your_codes_are_protected_by_the_app_lock
import org.jetbrains.compose.resources.stringResource

/** @param state `null` until the settings were read. */
@Composable
internal fun AuthenticatorSettingsScreen(
    state: AuthenticatorSettingsState?,
    onBack: () -> Unit,
    onHideCodes: (Boolean) -> Unit,
    onGroupByLinkedAccount: (Boolean) -> Unit,
    onSettings: () -> Unit,
) {
    StackScaffold(
        topBar = { StackTopAppBar(stringResource(Res.string.authenticator_settings), onBack = onBack, scrollBehavior = it) },
    ) { padding ->
        if (state == null) return@StackScaffold
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            item { StackSectionHeader(stringResource(Res.string.security)) }
            item {
                StackToggleRow(
                    stringResource(Res.string.hide_codes_until_tapped),
                    state.hidesCodes,
                    onHideCodes,
                    subtitle = stringResource(Res.string.codes_show_as_dots_until_you_tap_them),
                    position = RowPosition(0, 1),
                )
            }
            item {
                StackSectionFooter(stringResource(Res.string.your_codes_are_protected_by_the_app_lock))
                StackButton(
                    stringResource(Res.string.open_settings),
                    onSettings,
                    Modifier.padding(horizontal = screenMargin() - Spacing.s),
                    emphasis = ButtonEmphasis.TEXT,
                )
            }
            item { StackSectionHeader(stringResource(Res.string.list)) }
            item {
                StackToggleRow(
                    stringResource(Res.string.group_by_linked_account),
                    state.groupsByLinkedAccount,
                    onGroupByLinkedAccount,
                    position = RowPosition(0, 1),
                )
            }
        }
    }
}

@StackScreenPreview
@Composable
private fun AuthenticatorSettingsPreview() = PreviewTheme { AuthenticatorSettingsScreen(AuthenticatorSettingsState(), {}, {}, {}, {}) }
