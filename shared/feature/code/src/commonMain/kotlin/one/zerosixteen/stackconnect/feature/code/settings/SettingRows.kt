package one.zerosixteen.stackconnect.feature.code.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.SaveState
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackMenu
import one.zerosixteen.stackconnect.core.designsystem.component.StackProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackToggleRow
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_not_saved
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_off
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_on
import one.zerosixteen.stackconnect.core.resources.code_repo_settings_saving
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The rows of one section, in order: each one learns its place in the group. */
internal class SettingSection {
    val rows = mutableListOf<@Composable (RowPosition) -> Unit>()

    fun row(content: @Composable (RowPosition) -> Unit) {
        rows += content
    }
}

/** One item of the list for a section: they are short, and a row may come and go in the middle of one. */
internal fun LazyListScope.settingSection(
    key: String,
    title: StringResource?,
    footer: (@Composable () -> String)? = null,
    build: SettingSection.() -> Unit,
) {
    val rows = SettingSection().apply(build).rows
    if (rows.isEmpty()) return
    item(key = key, contentType = "section") {
        Column {
            if (title != null) StackSectionHeader(stringResource(title)) else Spacer(Modifier.height(Spacing.l))
            rows.forEachIndexed { index, row -> row(RowPosition(index, rows.size)) }
            if (footer != null) StackSectionFooter(footer())
        }
    }
}

/** A setting that is on or off. What cannot be changed is told in words, not with a control that does not answer. */
@Composable
internal fun SwitchSetting(
    title: String,
    isOn: Boolean,
    key: String,
    state: SettingsState,
    position: RowPosition,
    canEdit: Boolean = state.canEdit(),
    subtitle: String? = null,
    icon: DrawableResource? = null,
    onChange: (Boolean) -> Unit,
) {
    if (canEdit) {
        StackToggleRow(
            title,
            isOn,
            onChange,
            subtitle = subtitle,
            leading = icon?.let { { StackIcon(it, contentDescription = null) } },
            position = position,
            state = state.saveState(key),
        )
    } else {
        LockedSetting(
            title,
            stringResource(if (isOn) Res.string.code_repo_settings_on else Res.string.code_repo_settings_off),
            position,
            subtitle,
            icon,
        )
    }
}

@Composable
internal fun SettingsState.saveState(key: String): SaveState = when (key) {
    in saving -> SaveState.Saving(stringResource(Res.string.code_repo_settings_saving))
    in failed -> SaveState.Failed(stringResource(Res.string.code_repo_settings_not_saved))
    else -> SaveState.Idle
}

@Composable
internal fun LockedSetting(title: String, value: String, position: RowPosition, subtitle: String? = null, icon: DrawableResource? = null) =
    StackListRow(
        title,
        subtitle = subtitle,
        value = value,
        leading = icon?.let { { StackIcon(it, contentDescription = null) } },
        trailing = { StackIcon(StackIcons.Lock, contentDescription = null, size = Sizes.iconSmall) },
        position = position,
    )

/** A setting with an editor of its own. The value is below the title: names and addresses are long. */
@Composable
internal fun EditorSetting(
    title: String,
    value: String,
    key: String,
    state: SettingsState,
    position: RowPosition,
    canEdit: Boolean = state.canEdit(),
    icon: DrawableResource? = null,
    isDestructive: Boolean = false,
    onOpen: () -> Unit,
) {
    val isSaving = key in state.saving
    StackRow(
        action = if (canEdit) RowAction.Click(null, onOpen) else RowAction.None,
        position = position,
        enabled = !isSaving,
        leading = icon?.let { { StackIcon(it, contentDescription = null) } },
        trailing = when {
            isSaving -> ({ StackProgress(stringResource(Res.string.code_repo_settings_saving)) })
            canEdit -> null
            else -> ({ StackIcon(StackIcons.Lock, contentDescription = null, size = Sizes.iconSmall) })
        },
        supporting = {
            Column {
                Text(value, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (key in state.failed) NotSaved()
            }
        },
    ) { Text(title, color = if (isDestructive && canEdit) MaterialTheme.colorScheme.error else Color.Unspecified) }
}

@Composable
private fun NotSaved() = Text(
    stringResource(Res.string.code_repo_settings_not_saved),
    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    color = MaterialTheme.colorScheme.error,
)

/** A setting with a few values: a tap opens them in a menu. */
@Composable
internal fun <T> ChoiceSetting(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    key: String,
    state: SettingsState,
    position: RowPosition,
    onSelect: (T) -> Unit,
) {
    var isOpen by remember { mutableStateOf(false) }
    val value = options.firstOrNull { it.first == selected }?.second.orEmpty()
    Box {
        if (state.canEdit()) {
            val isSaving = key in state.saving
            StackRow(
                action = RowAction.Click(null) { isOpen = true },
                position = position,
                enabled = !isSaving,
                trailing = {
                    if (isSaving) {
                        StackProgress(stringResource(Res.string.code_repo_settings_saving))
                    } else {
                        StackIcon(StackIcons.ExpandMore, contentDescription = null)
                    }
                },
                supporting = {
                    Column {
                        Text(value)
                        if (key in state.failed) NotSaved()
                    }
                },
            ) { Text(title) }
        } else {
            LockedSetting(title, value, position)
        }
        StackMenu(
            isOpen,
            { isOpen = false },
            listOf(
                options.map { (option, text) ->
                    StackAction(text, isChecked = option == selected) { if (option != selected) onSelect(option) }
                },
            ),
        )
    }
}
