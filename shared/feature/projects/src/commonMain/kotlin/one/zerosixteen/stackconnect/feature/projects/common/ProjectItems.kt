package one.zerosixteen.stackconnect.feature.projects.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackRepositoryName
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.icon.StackAppIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.StackProviderTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.core.navigation.AppStoreAppRoute
import one.zerosixteen.stackconnect.core.navigation.FirebaseProjectRoute
import one.zerosixteen.stackconnect.core.navigation.GooglePlayAppRoute
import one.zerosixteen.stackconnect.core.navigation.RepositoryRoute
import one.zerosixteen.stackconnect.core.navigation.Route
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_more_options
import one.zerosixteen.stackconnect.core.resources.code
import one.zerosixteen.stackconnect.core.resources.items
import one.zerosixteen.stackconnect.core.resources.no_items
import one.zerosixteen.stackconnect.core.resources.open_this_account_once_to_load_its
import one.zerosixteen.stackconnect.core.sync.data.ProjectCandidate
import one.zerosixteen.stackconnect.core.sync.data.ProjectItemKind
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The name of one part of a project. Product names are not translated. */
internal val ProjectItemKind.title: String
    @Composable
    get() = when (this) {
        ProjectItemKind.APP_STORE -> ProviderType.APPLE.style.name
        ProjectItemKind.GOOGLE_PLAY -> ProviderType.GOOGLE_PLAY.style.name
        ProjectItemKind.FIREBASE -> ProviderType.FIREBASE.style.name
        ProjectItemKind.CODE -> stringResource(Res.string.code)
    }

internal val ProjectItemKind.icon: DrawableResource
    get() = when (this) {
        ProjectItemKind.APP_STORE -> StackIcons.AppsFilled
        ProjectItemKind.GOOGLE_PLAY -> StackIcons.PlayArrowFilled
        ProjectItemKind.FIREBASE -> StackIcons.LocalFireDepartmentFilled
        ProjectItemKind.CODE -> StackIcons.Code
    }

/** `4 items`. */
@Composable
internal fun itemCount(count: Int): String =
    if (count == 0) stringResource(Res.string.no_items) else pluralStringResource(Res.plurals.items, count, count)

/** One linked item. Its account shows because two accounts can hold the same name. */
@Composable
internal fun ProjectItemRow(
    candidate: ProjectCandidate,
    position: RowPosition,
    modifier: Modifier = Modifier,
    action: RowAction = RowAction.None,
    onLongClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) = StackRow(
    modifier,
    action,
    position,
    leading = { ProjectItemIcon(candidate) },
    trailing = trailing,
    supporting = {
        Column {
            Text(listOfNotNull(candidate.account.name, candidate.detail).joinToString(" · "))
            if (candidate.isMissing) Text(stringResource(Res.string.open_this_account_once_to_load_its))
        }
    },
    onLongClick = onLongClick,
    onLongClickLabel = stringResource(Res.string.android_more_options),
) { StackRepositoryName(candidate.title, candidate.isPrivate) }

/** The screen of a repository needs what its host said of it. Those of the others start from the link. */
internal val ProjectCandidate.isAvailable: Boolean get() = !isMissing || item !is StackProjectItem.Repository

@Composable
internal fun ProjectItemIcon(candidate: ProjectCandidate) {
    if (candidate.item is StackProjectItem.AppStoreApp || candidate.item is StackProjectItem.GooglePlayApp) {
        StackAppIcon(candidate.iconUrl)
    } else {
        StackProviderTile(candidate.account.providerType, size = Spacing.xxxl)
    }
}

/** The screen of an item. */
internal val StackProjectItem.route: Route?
    get() = when (this) {
        is StackProjectItem.AppStoreApp -> AppStoreAppRoute(accountId, appId)
        is StackProjectItem.GooglePlayApp -> GooglePlayAppRoute(accountId, packageName)
        is StackProjectItem.FirebaseProject -> FirebaseProjectRoute(accountId, projectId)
        is StackProjectItem.Repository -> RepositoryRoute(accountId, "${host.raw}:$path")
        is StackProjectItem.Unknown -> null
    }
