@file:OptIn(ExperimentalMaterial3Api::class)

package one.zerosixteen.stackconnect.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecureTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.LeftToRight
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.designsystem.theme.monospace
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_decrease
import one.zerosixteen.stackconnect.core.resources.android_paste
import one.zerosixteen.stackconnect.core.resources.cancel
import one.zerosixteen.stackconnect.core.resources.hide
import one.zerosixteen.stackconnect.core.resources.hide_item_action_show
import one.zerosixteen.stackconnect.core.resources.increase
import one.zerosixteen.stackconnect.core.resources.of_characters
import one.zerosixteen.stackconnect.core.resources.ok
import one.zerosixteen.stackconnect.core.resources.password_strength_fair
import one.zerosixteen.stackconnect.core.resources.password_strength_strong
import one.zerosixteen.stackconnect.core.resources.password_strength_weak
import one.zerosixteen.stackconnect.core.resources.remove
import org.jetbrains.compose.resources.stringResource

/**
 * The text field of every form: filled, with its label always visible. An error replaces [supportingText] and says
 * how to fix it. With a [limit] the count shows, and more can be typed: the caller refuses it, so that a pasted
 * text is never cut in silence.
 */
@Composable
fun StackTextField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    errorText: String? = null,
    limit: Int? = null,
    placeholder: String? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    isMonospaced: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = minLines,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onImeAction: (() -> Unit)? = null,
    inputTransformation: InputTransformation? = null,
) {
    val style = MaterialTheme.typography.bodyLarge.let { if (isMonospaced) it.monospace() else it }
    val isTooLong = limit != null && state.text.length > limit
    TextField(
        state = state,
        modifier = modifier.fillMaxWidth().then(if (maxLines == 1) Modifier else Modifier.tabLeavesField(LocalFocusManager.current)),
        enabled = enabled,
        readOnly = readOnly,
        textStyle = style,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, style = style) } },
        leadingIcon = leading,
        trailingIcon = trailing?.let { { CompositionLocalProvider(LocalItemName provides label, content = it) } },
        supportingText = supporting(errorText ?: supportingText, state.text.length, limit),
        isError = errorText != null || isTooLong,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onImeAction?.let { action -> KeyboardActionHandler { action() } },
        lineLimits = if (maxLines == 1) TextFieldLineLimits.SingleLine else TextFieldLineLimits.MultiLine(minLines, maxLines),
        inputTransformation = inputTransformation,
    )
}

/** In a text of several lines Tab writes a tab, and nobody with a keyboard only gets out of the field again. */
private fun Modifier.tabLeavesField(focus: FocusManager): Modifier = onPreviewKeyEvent { event ->
    val isTab = event.key == Key.Tab && !event.isCtrlPressed && !event.isAltPressed
    if (isTab && event.type == KeyEventType.KeyDown) {
        focus.moveFocus(if (event.isShiftPressed) FocusDirection.Previous else FocusDirection.Next)
    }
    isTab
}

private fun supporting(text: String?, count: Int, limit: Int?): (@Composable () -> Unit)? {
    if (text == null && limit == null) return null
    return {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
            Text(text.orEmpty(), Modifier.weight(1f))
            if (limit != null) {
                val description = stringResource(Res.string.of_characters, count, limit)
                Text("$count/$limit", Modifier.semantics { contentDescription = description })
            }
        }
    }
}

/**
 * A password, a token or a key: hidden until the user asks, never learned by the keyboard.
 *
 * @param onToggleReveal the text was shown or hidden, for the analytics
 */
@Composable
fun StackSecretField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    errorText: String? = null,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Default,
    onPaste: (() -> Unit)? = null,
    onToggleReveal: () -> Unit = {},
    onImeAction: (() -> Unit)? = null,
) {
    var isRevealed by rememberSaveable { mutableStateOf(false) }
    PrivateInput {
        SecureTextField(
            state = state,
            modifier = modifier.fillMaxWidth(),
            enabled = enabled,
            textStyle = MaterialTheme.typography.bodyLarge.monospace(),
            label = { Text(label) },
            trailingIcon = {
                Row {
                    if (onPaste != null && !isRevealed && state.text.isEmpty()) {
                        StackIconButton(StackIcons.ContentPaste, stringResource(Res.string.android_paste), onPaste)
                    }
                    StackIconButton(
                        if (isRevealed) StackIcons.VisibilityOff else StackIcons.Visibility,
                        stringResource(if (isRevealed) Res.string.hide else Res.string.hide_item_action_show),
                        onClick = {
                            isRevealed = !isRevealed
                            onToggleReveal()
                        },
                    )
                }
            },
            supportingText = (errorText ?: supportingText)?.let { { Text(it) } },
            isError = errorText != null,
            textObfuscationMode = if (isRevealed) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = imeAction),
            onKeyboardAction = onImeAction?.let { action -> KeyboardActionHandler { action() } },
        )
    }
}

/** One value of a list that opens. For two to four short options use [StackSegmentedChoice]. */
@Composable
fun <T> StackDropdownField(
    label: String,
    options: List<T>,
    selected: T?,
    text: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    errorText: String? = null,
    enabled: Boolean = true,
    mark: (@Composable (T) -> Unit)? = null,
) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val shown = selected?.let(text).orEmpty()
    val value = rememberTextFieldState(shown)
    LaunchedEffect(shown) { value.setTextAndPlaceCursorAtEnd(shown) }
    ExposedDropdownMenuBox(isOpen, onExpandedChange = { isOpen = it && enabled }, modifier) {
        TextField(
            state = value,
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled).fillMaxWidth(),
            enabled = enabled,
            readOnly = true,
            label = { Text(label) },
            leadingIcon = if (mark != null && selected != null) ({ mark(selected) }) else null,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(isOpen) },
            supportingText = (errorText ?: supportingText)?.let { { Text(it) } },
            isError = errorText != null,
            // A field on one line scrolls sideways: a long value would be cut without a sign of it.
            lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 3),
        )
        ExposedDropdownMenu(isOpen, onDismissRequest = { isOpen = false }) {
            options.forEach { option ->
                val isSelected = option == selected
                DropdownMenuItem(
                    text = { Text(text(option)) },
                    onClick = {
                        isOpen = false
                        onSelect(option)
                    },
                    modifier = Modifier.semantics { this.selected = isSelected },
                    leadingIcon = mark?.let { { it(option) } },
                    trailingIcon = if (isSelected) ({ StackIcon(StackIcons.Check, contentDescription = null) }) else null,
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}

/** The dot of a color in a [StackDropdownField]. */
@Composable
fun StackColorDot(color: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(Sizes.iconSmall).background(color, CircleShape).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
}

/** A whole number, typed or changed by one. A value out of [range] is not taken. */
@Composable
fun StackStepperField(
    label: String,
    value: Int,
    onChange: (Int) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
) {
    val text = rememberTextFieldState(value.toString())
    val change by rememberUpdatedState(onChange)
    val current by rememberUpdatedState(value)
    LaunchedEffect(value) { if (text.text.toString().toIntOrNull() != value) text.setTextAndPlaceCursorAtEnd(value.toString()) }
    LaunchedEffect(text, range) {
        snapshotFlow { text.text.toString().toIntOrNull() }.collect { typed ->
            if (typed != null && typed in range && typed != current) change(typed)
        }
    }
    val isValid = text.text
        .toString()
        .toIntOrNull()
        ?.let { it in range } == true
    StackTextField(
        text,
        label,
        modifier,
        supportingText = supportingText,
        errorText = if (isValid) null else "${range.first}–${range.last}",
        trailing = {
            Row {
                StackIconButton(
                    StackIcons.Remove,
                    stringResource(Res.string.android_decrease),
                    onClick = { onChange(value - 1) },
                    enabled = value > range.first,
                )
                StackIconButton(
                    StackIcons.Add,
                    stringResource(Res.string.increase),
                    onClick = { onChange(value + 1) },
                    enabled = value < range.last,
                )
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
    )
}

/**
 * Short values typed one by one: Enter or a comma adds what was typed, and pasting `a, b, c` adds each. Every value
 * is a chip with a button that removes it.
 */
@Composable
fun StackTokenField(
    label: String,
    values: List<String>,
    onChange: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    errorText: String? = null,
) {
    val input = rememberTextFieldState()
    val current by rememberUpdatedState(values)
    val change by rememberUpdatedState(onChange)

    fun commit(text: String) {
        val added = text.split(',', '\n').map(String::trim).filter(String::isNotEmpty)
        val all = (current + added).distinct()
        if (all != current) change(all)
        input.clearText()
    }
    LaunchedEffect(input) {
        snapshotFlow { input.text.toString() }.collect { if (',' in it || '\n' in it) commit(it) }
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        StackTextField(
            input,
            label,
            supportingText = supportingText,
            errorText = errorText,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
            onImeAction = { commit(input.text.toString()) },
        )
        if (values.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                values.forEach { value -> StackInputChip(value, onRemove = { onChange(values - value) }) }
            }
        }
    }
}

/** Something the user entered. A tap removes it. */
@Composable
fun StackInputChip(text: String, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    val remove = stringResource(Res.string.remove)
    InputChip(
        selected = false,
        onClick = onRemove,
        label = { Text(text, Modifier.spokenAs(text, "$text, $remove")) },
        modifier = modifier,
        trailingIcon = { StackIcon(StackIcons.Close, contentDescription = null, size = 18.dp) },
    )
}

/** Weak, fair or strong under a password. Nothing before there is one. */
enum class PasswordStrength { WEAK, FAIR, STRONG }

@Composable
fun StackPasswordStrength(strength: PasswordStrength?, modifier: Modifier = Modifier) {
    if (strength == null) return
    val (text, tone) = when (strength) {
        PasswordStrength.WEAK -> Res.string.password_strength_weak to StatusTone.ERROR
        PasswordStrength.FAIR -> Res.string.password_strength_fair to StatusTone.WARNING
        PasswordStrength.STRONG -> Res.string.password_strength_strong to StatusTone.SUCCESS
    }
    Row(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StackProgressBar((strength.ordinal + 1) / PasswordStrength.entries.size.toFloat(), Modifier.weight(1f), tone)
        Text(stringResource(text), style = MaterialTheme.typography.labelMedium, color = tone.colors.color)
    }
}

/** A known amount of something. The caller says it in words next to the bar. */
@Composable
fun StackProgressBar(progress: Float, modifier: Modifier = Modifier, tone: StatusTone? = null) {
    val shown by animateFloatAsState(progress.coerceIn(0f, 1f), MaterialTheme.motionScheme.defaultEffectsSpec(), label = "progress")
    LinearProgressIndicator(
        progress = { shown },
        modifier = modifier.fillMaxWidth().clearAndSetSemantics { },
        color = tone?.colors?.color ?: MaterialTheme.colorScheme.primary,
        drawStopIndicator = { },
    )
}

/**
 * The code a service sent. One real text field drawn as [length] boxes, so pasting, the suggestion of the keyboard
 * and TalkBack work as anywhere else.
 */
@Composable
fun StackCodeField(
    state: TextFieldState,
    length: Int,
    label: String,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        BasicTextField(
            state = state,
            modifier = Modifier.semantics {
                contentDescription = label
                if (errorText != null) error(errorText)
            },
            enabled = enabled,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
            inputTransformation = InputTransformation {
                val digits = asCharSequence().filter(Char::isDigit).take(length)
                if (!digits.contentEquals(asCharSequence())) replace(0, this.length, digits)
            },
            lineLimits = TextFieldLineLimits.SingleLine,
            decorator = {
                LeftToRight {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        repeat(length) { index ->
                            val isCurrent = index == state.text.length
                            val border = when {
                                errorText != null -> scheme.error
                                isCurrent && enabled -> scheme.primary
                                else -> scheme.outline
                            }
                            Box(
                                Modifier
                                    .weight(1f, fill = false)
                                    .widthIn(max = 48.dp)
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .border(if (isCurrent) 2.dp else 1.dp, border, MaterialTheme.shapes.small)
                                    .padding(vertical = Spacing.s),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    state.text
                                        .getOrNull(index)
                                        ?.toString()
                                        .orEmpty(),
                                    style = MaterialTheme.typography.headlineSmall.monospace(),
                                    color = if (enabled) scheme.onSurface else scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
        )
        if (errorText != null) Text(errorText, style = MaterialTheme.typography.bodySmall, color = scheme.error)
    }
}

/** A text to send: a comment, a reply. It grows to six lines. */
@Composable
fun StackComposer(
    state: TextFieldState,
    label: String,
    sendText: String,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
    isSending: Boolean = false,
    limit: Int? = null,
    errorText: String? = null,
    supportingText: String? = null,
) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.s),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.Top,
    ) {
        StackTextField(
            state,
            label,
            Modifier.weight(1f),
            supportingText = supportingText,
            errorText = errorText,
            limit = limit,
            maxLines = 6,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
        )
        Box(Modifier.heightIn(min = 56.dp).widthIn(min = Sizes.minTarget), contentAlignment = Alignment.Center) {
            if (isSending) {
                StackProgress(sendText)
            } else {
                StackIconButton(
                    StackIcons.SendFilled,
                    sendText,
                    onSend,
                    emphasis = IconButtonEmphasis.FILLED,
                    enabled = state.text.isNotBlank(),
                )
            }
        }
    }
}

/** The text of a key file: imported, pasted or typed. The caller opens the file picker and reads the clipboard. */
@Composable
fun StackKeyFileField(
    state: TextFieldState,
    label: String,
    importText: String,
    onImport: () -> Unit,
    onPaste: () -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    errorText: String? = null,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            StackButton(importText, onImport, emphasis = ButtonEmphasis.TONAL, icon = StackIcons.UploadFile)
            StackButton(
                stringResource(Res.string.android_paste),
                onPaste,
                emphasis = ButtonEmphasis.TEXT,
                icon = StackIcons.ContentPaste,
            )
        }
        PrivateInput {
            StackTextField(
                state,
                label,
                Modifier.keyMaterial(),
                supportingText = supportingText,
                errorText = errorText,
                isMonospaced = true,
                minLines = 4,
                maxLines = 10,
                // As a password it gets no suggestions. The text stays visible, to see what was pasted.
                keyboardOptions = KeyboardOptions(
                    KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Password,
                ),
            )
        }
    }
}

/** A day. [epochMillis] is its midnight in UTC, as Material's picker counts; [selectableDates] leaves days out. */
@Composable
fun StackDateDialog(
    epochMillis: Long?,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    selectableDates: SelectableDates = DatePickerDefaults.AllDates,
) {
    val state = rememberDatePickerState(initialSelectedDateMillis = epochMillis, selectableDates = selectableDates)
    CountsAsOpenWindow()
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            StackButton(
                stringResource(Res.string.ok),
                onClick = { state.selectedDateMillis?.let(onPick) ?: onDismiss() },
                emphasis = ButtonEmphasis.TEXT,
            )
        },
        modifier = modifier,
        dismissButton = { StackButton(stringResource(Res.string.cancel), onDismiss, emphasis = ButtonEmphasis.TEXT) },
    ) { DatePicker(state) }
}

/** Hours and minutes, with the clock of the user's settings. */
@Composable
fun StackTimeDialog(
    title: String,
    hour: Int,
    minute: Int,
    onPick: (hour: Int, minute: Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = rememberTimePickerState(hour, minute)
    CountsAsOpenWindow()
    TimePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            StackButton(stringResource(Res.string.ok), onClick = { onPick(state.hour, state.minute) }, emphasis = ButtonEmphasis.TEXT)
        },
        title = {
            Text(
                title,
                Modifier.padding(bottom = 20.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
            )
        },
        modifier = modifier,
        dismissButton = { StackButton(stringResource(Res.string.cancel), onDismiss, emphasis = ButtonEmphasis.TEXT) },
    ) { TimePicker(state) }
}

@StackPreview
@Composable
private fun FieldsPreview() = PreviewTheme {
    Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.betweenFields)) {
        StackTextField(rememberTextFieldState("Northwind"), "Name", supportingText = "Only you see it", limit = 40)
        StackTextField(rememberTextFieldState("not a key"), "Issuer ID", errorText = "Copy it from Users and access")
        StackSecretField(rememberTextFieldState("secret"), "Token")
        StackDropdownField("Role", listOf("Admin", "Developer"), "Admin", { it }, onSelect = {})
        StackStepperField("Approvals", 2, onChange = {}, range = 0..5)
        StackTokenField("Countries", listOf("BR", "PT"), onChange = {})
        StackPasswordStrength(PasswordStrength.FAIR)
        StackCodeField(rememberTextFieldState("123"), length = 6, label = "Code")
        StackComposer(rememberTextFieldState("Looks good"), "Comment", "Send", onSend = {})
    }
}
