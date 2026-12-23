package one.zerosixteen.stackconnect.feature.firebase.config

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.r1b2ns.stackcore.RemoteConfigAuthor
import io.github.r1b2ns.stackcore.RemoteConfigTagColor
import io.github.r1b2ns.stackcore.RemoteConfigValueContent
import io.github.r1b2ns.stackcore.RemoteConfigValueInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueType
import one.zerosixteen.stackconnect.core.appstoreui.MISSING
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIconTile
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.TileColors
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.blue
import one.zerosixteen.stackconnect.core.resources.brown
import one.zerosixteen.stackconnect.core.resources.cyan
import one.zerosixteen.stackconnect.core.resources.deep_orange
import one.zerosixteen.stackconnect.core.resources.green
import one.zerosixteen.stackconnect.core.resources.in_app_default
import one.zerosixteen.stackconnect.core.resources.indigo
import one.zerosixteen.stackconnect.core.resources.lime
import one.zerosixteen.stackconnect.core.resources.orange
import one.zerosixteen.stackconnect.core.resources.pink
import one.zerosixteen.stackconnect.core.resources.purple
import one.zerosixteen.stackconnect.core.resources.remote_config_managed_experiment
import one.zerosixteen.stackconnect.core.resources.remote_config_managed_personalization
import one.zerosixteen.stackconnect.core.resources.remote_config_managed_rollout
import one.zerosixteen.stackconnect.core.resources.remote_config_type_boolean
import one.zerosixteen.stackconnect.core.resources.remote_config_type_number
import one.zerosixteen.stackconnect.core.resources.remote_config_type_string
import one.zerosixteen.stackconnect.core.resources.teal
import one.zerosixteen.stackconnect.core.resources.unknown
import one.zerosixteen.stackconnect.feature.firebase.common.TILE
import org.jetbrains.compose.resources.StringResource

internal val RemoteConfigValueType?.title: UiText
    get() = when (this) {
        null, RemoteConfigValueType.Text -> UiText.of(Res.string.remote_config_type_string)
        RemoteConfigValueType.Number -> UiText.of(Res.string.remote_config_type_number)
        RemoteConfigValueType.Boolean -> UiText.of(Res.string.remote_config_type_boolean)
        RemoteConfigValueType.Json -> UiText.Plain("JSON")
        is RemoteConfigValueType.Unknown -> UiText.Plain(raw)
    }

/** The type is said too: the row has no other word for it. */
@Composable
internal fun ValueTypeTile(type: RemoteConfigValueType?) {
    val name = type.title.asString()
    val (icon, color) = when (type) {
        null, RemoteConfigValueType.Text -> StackIcons.FormatSize to TileColors.blue
        RemoteConfigValueType.Number -> StackIcons.Tag to TileColors.orange
        RemoteConfigValueType.Boolean -> StackIcons.ToggleOn to TileColors.green
        RemoteConfigValueType.Json -> StackIcons.DataObject to TileColors.purple
        is RemoteConfigValueType.Unknown -> StackIcons.QuestionMark to TileColors.gray
    }
    StackIconTile(icon, color, Modifier.semantics { contentDescription = name }, TILE)
}

/** Only the Firebase console edits these values: here they are only named. */
internal val RemoteConfigValueContent.managedTitle: UiText?
    get() = when (this) {
        is RemoteConfigValueContent.Rollout -> UiText.of(Res.string.remote_config_managed_rollout)
        is RemoteConfigValueContent.Personalization -> UiText.of(Res.string.remote_config_managed_personalization)
        is RemoteConfigValueContent.Experiment -> UiText.of(Res.string.remote_config_managed_experiment)
        else -> null
    }

/** The value in one line. */
internal val RemoteConfigValueInfo?.summary: UiText
    get() = when (val content = this?.content) {
        null, is RemoteConfigValueContent.Empty -> UiText.Plain(MISSING)
        is RemoteConfigValueContent.Text -> UiText.Plain(content.value)
        is RemoteConfigValueContent.InAppDefault -> UiText.of(Res.string.in_app_default)
        else -> content.managedTitle ?: UiText.Plain(MISSING)
    }

/** The email tells who it was better than a name, and a service account has nothing else. */
internal val RemoteConfigAuthor.label: String
    get() = when (this) {
        is RemoteConfigAuthor.Person -> email ?: name.orEmpty()
        is RemoteConfigAuthor.ServiceAccount -> email
    }

/** The colors the Firebase console offers. */
internal val conditionColors = listOf(
    RemoteConfigTagColor.Blue,
    RemoteConfigTagColor.Brown,
    RemoteConfigTagColor.Cyan,
    RemoteConfigTagColor.DeepOrange,
    RemoteConfigTagColor.Green,
    RemoteConfigTagColor.Indigo,
    RemoteConfigTagColor.Lime,
    RemoteConfigTagColor.Orange,
    RemoteConfigTagColor.Pink,
    RemoteConfigTagColor.Purple,
    RemoteConfigTagColor.Teal,
)

internal val RemoteConfigTagColor.title: StringResource
    get() = when (this) {
        RemoteConfigTagColor.Blue -> Res.string.blue
        RemoteConfigTagColor.Brown -> Res.string.brown
        RemoteConfigTagColor.Cyan -> Res.string.cyan
        RemoteConfigTagColor.DeepOrange -> Res.string.deep_orange
        RemoteConfigTagColor.Green -> Res.string.green
        RemoteConfigTagColor.Indigo -> Res.string.indigo
        RemoteConfigTagColor.Lime -> Res.string.lime
        RemoteConfigTagColor.Orange -> Res.string.orange
        RemoteConfigTagColor.Pink -> Res.string.pink
        RemoteConfigTagColor.Purple -> Res.string.purple
        RemoteConfigTagColor.Teal -> Res.string.teal
        RemoteConfigTagColor.Unspecified, is RemoteConfigTagColor.Unknown -> Res.string.unknown
    }

internal val RemoteConfigTagColor?.color: Color
    get() = when (this) {
        RemoteConfigTagColor.Blue -> TileColors.blue
        RemoteConfigTagColor.Brown -> Color(0xFF8D6E63)
        RemoteConfigTagColor.Cyan -> Color(0xFF0097A7)
        RemoteConfigTagColor.DeepOrange -> Color(0xFFE64A19)
        RemoteConfigTagColor.Green -> TileColors.green
        RemoteConfigTagColor.Indigo -> TileColors.indigo
        RemoteConfigTagColor.Lime -> Color(0xFF7C8B1A)
        RemoteConfigTagColor.Orange -> TileColors.orange
        RemoteConfigTagColor.Pink -> TileColors.pink
        RemoteConfigTagColor.Purple -> TileColors.purple
        RemoteConfigTagColor.Teal -> TileColors.teal
        null, RemoteConfigTagColor.Unspecified, is RemoteConfigTagColor.Unknown -> TileColors.gray
    }
