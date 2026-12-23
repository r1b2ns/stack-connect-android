package one.zerosixteen.stackconnect.feature.settings.backup

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import one.zerosixteen.stackconnect.core.backup.BackupDataItem
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.backup_export_data_authenticator
import one.zerosixteen.stackconnect.core.resources.backup_export_data_authenticator_summary
import one.zerosixteen.stackconnect.core.resources.backup_export_data_favorites
import one.zerosixteen.stackconnect.core.resources.backup_export_data_favorites_summary
import one.zerosixteen.stackconnect.core.resources.backup_export_data_home
import one.zerosixteen.stackconnect.core.resources.backup_export_data_home_summary
import one.zerosixteen.stackconnect.core.resources.backup_export_data_preferences
import one.zerosixteen.stackconnect.core.resources.backup_export_data_preferences_summary
import one.zerosixteen.stackconnect.core.resources.backup_export_data_projects
import one.zerosixteen.stackconnect.core.resources.backup_export_data_projects_summary
import one.zerosixteen.stackconnect.core.resources.backup_export_data_push
import one.zerosixteen.stackconnect.core.resources.backup_export_data_push_summary
import one.zerosixteen.stackconnect.core.resources.backup_export_deselect_all
import one.zerosixteen.stackconnect.core.resources.backup_export_select_all
import one.zerosixteen.stackconnect.core.resources.backup_profile_title
import one.zerosixteen.stackconnect.core.resources.onboarding_profile_admin
import one.zerosixteen.stackconnect.core.resources.onboarding_profile_developer
import one.zerosixteen.stackconnect.core.resources.onboarding_profile_manager
import one.zerosixteen.stackconnect.core.resources.onboarding_profile_marketing
import one.zerosixteen.stackconnect.core.resources.onboarding_profile_other
import one.zerosixteen.stackconnect.core.resources.onboarding_profile_support
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** How a part of a backup looks in the export, the preview and the result. */
internal class DataItemStyle(val title: StringResource, val summary: StringResource, val icon: DrawableResource, val color: Color)

internal val BackupDataItem.style: DataItemStyle
    get() = when (this) {
        BackupDataItem.PROJECTS -> DataItemStyle(
            Res.string.backup_export_data_projects,
            Res.string.backup_export_data_projects_summary,
            StackIcons.StacksFilled,
            TileColors.blue,
        )

        BackupDataItem.HOME -> DataItemStyle(
            Res.string.backup_export_data_home,
            Res.string.backup_export_data_home_summary,
            StackIcons.HomeFilled,
            TileColors.teal,
        )

        BackupDataItem.FAVORITES -> DataItemStyle(
            Res.string.backup_export_data_favorites,
            Res.string.backup_export_data_favorites_summary,
            StackIcons.StarFilled,
            TileColors.yellow,
        )

        BackupDataItem.PUSH -> DataItemStyle(
            Res.string.backup_export_data_push,
            Res.string.backup_export_data_push_summary,
            StackIcons.NotificationsFilled,
            TileColors.red,
        )

        BackupDataItem.AUTHENTICATOR -> DataItemStyle(
            Res.string.backup_export_data_authenticator,
            Res.string.backup_export_data_authenticator_summary,
            StackIcons.ShieldLockFilled,
            TileColors.indigo,
        )

        BackupDataItem.PREFERENCES -> DataItemStyle(
            Res.string.backup_export_data_preferences,
            Res.string.backup_export_data_preferences_summary,
            StackIcons.SettingsFilled,
            TileColors.gray,
        )
    }

/** What the user answered to "What do you do?", which goes with every backup. */
internal fun profileTitle(profile: String): StringResource = when (profile) {
    "developer" -> Res.string.onboarding_profile_developer
    "marketing" -> Res.string.onboarding_profile_marketing
    "manager" -> Res.string.onboarding_profile_manager
    "support" -> Res.string.onboarding_profile_support
    "admin" -> Res.string.onboarding_profile_admin
    else -> Res.string.onboarding_profile_other
}

@Composable
internal fun ProfileRow(profile: String, note: StringResource, position: RowPosition) = StackListRow(
    stringResource(Res.string.backup_profile_title, stringResource(profileTitle(profile))),
    subtitle = stringResource(note),
    leading = { StackIconTile(StackIcons.PersonFilled, TileColors.gray) },
    position = position,
)

/** The header of a list where all or nothing can be chosen at once. */
@Composable
internal fun SelectionHeader(title: String, areAllSelected: Boolean, onSelectAll: (Boolean) -> Unit) = StackSectionHeader(title) {
    StackButton(
        stringResource(if (areAllSelected) Res.string.backup_export_deselect_all else Res.string.backup_export_select_all),
        { onSelectAll(!areAllSelected) },
        emphasis = ButtonEmphasis.TEXT,
    )
}
