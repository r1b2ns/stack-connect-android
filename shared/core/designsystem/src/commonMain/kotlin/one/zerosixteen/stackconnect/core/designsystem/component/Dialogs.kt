@file:OptIn(ExperimentalMaterial3Api::class)

package one.zerosixteen.stackconnect.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.LocalWideMargin
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.isLargeText
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_discard_changes_message
import one.zerosixteen.stackconnect.core.resources.back
import one.zerosixteen.stackconnect.core.resources.cancel
import one.zerosixteen.stackconnect.core.resources.close
import one.zerosixteen.stackconnect.core.resources.discard
import one.zerosixteen.stackconnect.core.resources.discard_changes_cd26
import one.zerosixteen.stackconnect.core.resources.keep_editing
import one.zerosixteen.stackconnect.core.resources.ok
import one.zerosixteen.stackconnect.core.resources.required
import one.zerosixteen.stackconnect.core.resources.save
import one.zerosixteen.stackconnect.core.resources.share_error
import org.jetbrains.compose.resources.stringResource

/**
 * Asks before something that matters. The title is the question, [confirmText] says what happens: "Delete", never
 * "OK" or "Yes".
 */
@Composable
fun StackConfirmDialog(
    title: String,
    message: String?,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isDestructive: Boolean = false,
    dismissText: String = stringResource(Res.string.cancel),
) {
    CountsAsOpenWindow()
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { StackButton(confirmText, onConfirm, emphasis = ButtonEmphasis.TEXT, isDestructive = isDestructive) },
        modifier = modifier,
        dismissButton = { StackButton(dismissText, onDismiss, emphasis = ButtonEmphasis.TEXT) },
        title = { Text(title) },
        text = message?.let { { Text(it, Modifier.verticalScroll(rememberScrollState())) } },
    )
}

/** A question with more than one way on, one under the other. */
@Composable
fun StackChoiceDialog(
    title: String,
    message: String,
    choices: List<Pair<String, () -> Unit>>,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CountsAsOpenWindow()
    AlertDialog(
        onDismissRequest = onCancel,
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                choices.forEach { (text, onClick) -> StackButton(text, onClick, emphasis = ButtonEmphasis.TEXT) }
                StackButton(stringResource(Res.string.cancel), onCancel, emphasis = ButtonEmphasis.TEXT)
            }
        },
        modifier = modifier,
        title = { Text(title) },
        text = { Text(message, Modifier.verticalScroll(rememberScrollState())) },
    )
}

/** An action failed and the user has to know. [onShare] sends the report. */
@Composable
fun StackErrorDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onShare: (() -> Unit)? = null,
) {
    CountsAsOpenWindow()
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { StackButton(stringResource(Res.string.ok), onDismiss, emphasis = ButtonEmphasis.TEXT) },
        modifier = modifier,
        dismissButton = onShare?.let { { StackButton(stringResource(Res.string.share_error), it, emphasis = ButtonEmphasis.TEXT) } },
        title = { Text(title) },
        text = { Text(message, Modifier.verticalScroll(rememberScrollState())) },
    )
}

/** Names or renames something. An empty name is refused when the user confirms. */
@Composable
fun StackNameDialog(
    title: String,
    label: String,
    initialName: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    limit: Int? = null,
    confirmText: String = stringResource(Res.string.save),
) {
    val name = rememberTextFieldState(initialName)
    var isMissing by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val requiredText = stringResource(Res.string.required)
    val save = {
        val trimmed = name.text.toString().trim()
        isMissing = trimmed.isEmpty()
        if (!isMissing) onSave(trimmed)
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
    CountsAsOpenWindow()
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { StackButton(confirmText, save, emphasis = ButtonEmphasis.TEXT) },
        modifier = modifier,
        dismissButton = { StackButton(stringResource(Res.string.cancel), onDismiss, emphasis = ButtonEmphasis.TEXT) },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
                if (message != null) Text(message)
                StackTextField(
                    name,
                    label,
                    Modifier.focusRequester(focus),
                    errorText = requiredText.takeIf { isMissing && name.text.isBlank() },
                    limit = limit,
                    keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    onImeAction = save,
                )
            }
        },
    )
}

/** A few fields and one action, such as renaming something with two names. The errors show on the fields. */
@Composable
fun StackFieldsDialog(
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    CountsAsOpenWindow()
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { StackButton(confirmText, onConfirm, emphasis = ButtonEmphasis.TEXT) },
        modifier = modifier,
        dismissButton = { StackButton(stringResource(Res.string.cancel), onDismiss, emphasis = ButtonEmphasis.TEXT) },
        title = { Text(title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.betweenFields),
                content = content,
            )
        },
    )
}

/** What closing a screen with changes does. */
@Composable
fun StackDiscardDialog(onDiscard: () -> Unit, onKeepEditing: () -> Unit, modifier: Modifier = Modifier) {
    StackConfirmDialog(
        title = stringResource(Res.string.discard_changes_cd26),
        message = stringResource(Res.string.android_discard_changes_message),
        confirmText = stringResource(Res.string.discard),
        onConfirm = onDiscard,
        onDismiss = onKeepEditing,
        modifier = modifier,
        isDestructive = true,
        dismissText = stringResource(Res.string.keep_editing),
    )
}

/**
 * Guards a form: gives the action of its close button. With changes, closing and the back gesture ask first.
 *
 * ```
 * val close = rememberGuardedClose(state.hasChanges, onClose)
 * ```
 */
@Composable
fun rememberGuardedClose(hasChanges: Boolean, onClose: () -> Unit): () -> Unit {
    var isAsking by rememberSaveable { mutableStateOf(false) }
    val mustAsk by rememberUpdatedState(hasChanges)
    val close by rememberUpdatedState(onClose)
    StackBackHandler(isEnabled = hasChanges) { isAsking = true }
    if (isAsking) {
        StackDiscardDialog(
            onDiscard = {
                isAsking = false
                close()
            },
            onKeepEditing = { isAsking = false },
        )
    }
    return remember { { if (mustAsk) isAsking = true else close() } }
}

/**
 * A form or a flow with its own Save: the full screen on a narrow window, a dialog in the middle of a wide one.
 *
 * [confirmText] is disabled only through [isConfirmEnabled]; otherwise validate when it is tapped and show the errors on
 * the fields. A step that ends with a button in [bottomBar] has none.
 *
 * @param isNested the step before it comes back when it closes: an arrow instead of a cross.
 * @param isConfirmEnabled `false` only while a value cannot be sent at all, such as a number outside its range that the
 * field already explains.
 */
@Composable
fun StackFormDialog(
    title: String,
    onClose: () -> Unit,
    confirmText: String?,
    onConfirm: () -> Unit,
    hasChanges: Boolean,
    modifier: Modifier = Modifier,
    isSaving: Boolean = false,
    isNested: Boolean = false,
    isConfirmEnabled: Boolean = true,
    bottomBar: @Composable () -> Unit = {},
    snackbar: StackSnackbarState = rememberStackSnackbarState(),
    content: @Composable (PaddingValues) -> Unit,
) {
    val isCompact = currentWidthClass() == WidthClass.COMPACT
    val noInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp)
    val requestClose = remember { mutableStateOf({}) }
    CountsAsOpenWindow()
    Dialog(
        onDismissRequest = { requestClose.value() },
        properties = fullScreenDialogProperties(),
    ) {
        if (isCompact) FullScreenDialogSystemBars()
        requestClose.value = rememberGuardedClose(hasChanges, onClose)
        val frame = if (isCompact) {
            modifier.fillMaxSize()
        } else {
            modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(Spacing.xl)
                .widthIn(max = Sizes.maxDialogWidth)
                .heightIn(max = Sizes.maxDialogHeight)
                .fillMaxSize()
                .clip(MaterialTheme.shapes.extraLarge)
        }
        val background = MaterialTheme.colorScheme.run { if (isCompact) surface else surfaceContainerHigh }
        Surface(frame.namesPane(title), color = background) {
            val insets = if (isCompact) WindowInsets.safeDrawing else noInsets
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { BarTitle(title, maxLines = if (isLargeText) 1 else 2) },
                        expandedHeight = smallBarHeight(hasSubtitle = false),
                        navigationIcon = {
                            StackIconButton(
                                if (isNested) StackIcons.ArrowBack else StackIcons.Close,
                                stringResource(if (isNested) Res.string.back else Res.string.close),
                                requestClose.value,
                            )
                        },
                        actions = {
                            if (confirmText != null) {
                                StackButton(
                                    confirmText,
                                    onConfirm,
                                    emphasis = ButtonEmphasis.TEXT,
                                    enabled = isConfirmEnabled,
                                    isBusy = isSaving,
                                )
                            }
                        },
                        windowInsets = if (isCompact) TopAppBarDefaults.windowInsets else noInsets,
                        // Not transparent: the fields scroll behind it.
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = background),
                    )
                },
                bottomBar = { BottomBarSlot(background, insets, bottomBar) },
                snackbarHost = { SnackbarHost(snackbar.host) },
                containerColor = Color.Transparent,
                contentWindowInsets = insets,
            ) { padding ->
                CompositionLocalProvider(LocalRowContainer provides Color.Transparent, LocalWideMargin provides null) { content(padding) }
            }
        }
    }
}

/** The content of a window over the screen: the margin of the screen under it says nothing about it. */
@Composable
internal fun OwnWindow(content: @Composable () -> Unit) = CompositionLocalProvider(LocalWideMargin provides null, content)

/** Fills the window, above everything that was open before it: a camera, the lock of the app. Back calls [onBack]. */
@Composable
fun StackCover(onBack: () -> Unit, modifier: Modifier = Modifier, title: String? = null, content: @Composable () -> Unit) {
    CountsAsOpenWindow()
    Dialog(onBack, fullScreenDialogProperties()) {
        FullScreenDialogSystemBars()
        val frame = if (title == null) modifier else modifier.namesPane(title)
        Surface(frame.fillMaxSize(), color = MaterialTheme.colorScheme.surface) { OwnWindow(content) }
    }
}

/**
 * More about something, or choices. Not for the main content or a long form.
 *
 * @param opensFully for a sheet whose buttons are at its end: never half open.
 */
@Composable
fun StackBottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    opensFully: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sizes = if (opensFully) setOf(SheetValue.Hidden, SheetValue.Expanded) else SheetValue.entries.toSet()
    CountsAsOpenWindow()
    ModalBottomSheet(onDismiss, modifier, rememberBottomSheetState(SheetValue.Hidden, sizes)) {
        if (title != null) {
            Text(
                title,
                Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
        }
        CompositionLocalProvider(LocalRowContainer provides Color.Transparent, LocalWideMargin provides null) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(bottom = Spacing.l), content = content)
        }
    }
}

/**
 * What the app shows on its own and the user has to answer with a button: no handle, no swipe, no tap outside. A sheet on
 * a narrow window, a dialog in the middle of a wide one.
 *
 * @param onBack `null` when back does nothing.
 * @param footer stays at the bottom while [content] scrolls.
 */
@Composable
fun StackNoticeSheet(
    onBack: (() -> Unit)?,
    footer: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    CountsAsOpenWindow()
    val body = @Composable {
        CompositionLocalProvider(LocalRowContainer provides Color.Transparent, LocalWideMargin provides null) {
            Column {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), content = content)
                footer()
            }
        }
    }
    if (currentWidthClass() == WidthClass.COMPACT) {
        val state = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
        ModalBottomSheet(
            onDismissRequest = {},
            modifier = modifier,
            sheetState = state,
            sheetGesturesEnabled = false,
            dragHandle = null,
            properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false, shouldDismissOnClickOutside = false),
        ) {
            StackBackHandler { onBack?.invoke() }
            body()
        }
    } else {
        Dialog({ onBack?.invoke() }, DialogProperties(dismissOnClickOutside = false)) {
            Surface(
                modifier.widthIn(max = Sizes.maxDialogWidth).heightIn(max = Sizes.maxDialogHeight),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                content = body,
            )
        }
    }
}

/** Several things to do with one item. */
@Composable
fun StackActionSheet(title: String?, actions: List<StackAction>, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    StackBottomSheet(onDismiss, modifier, title) {
        actions.forEach { action ->
            val color = if (action.isDestructive) MaterialTheme.colorScheme.error else Color.Unspecified
            ListItem(
                onClick = {
                    onDismiss()
                    action.onClick()
                },
                enabled = action.isEnabled,
                leadingContent = action.icon?.let {
                    {
                        StackIcon(
                            it,
                            contentDescription = null,
                            tint = color.takeOrElse { LocalContentColor.current },
                        )
                    }
                },
                trailingContent = if (action.isChecked == true) ({ StackIcon(StackIcons.Check, contentDescription = null) }) else null,
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            ) { Text(action.label, color = color) }
        }
    }
}
