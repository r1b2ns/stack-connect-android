package one.zerosixteen.stackconnect.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.tabularNumbers
import kotlin.math.roundToInt

/**
 * A whole number of [range] where the place matters more than the digit. Offer exact values too: as chips below it, or as
 * a field.
 *
 * @param valueText the value as the user reads it: "20%".
 */
@Composable
fun StackSlider(
    label: String,
    value: Int,
    onChange: (Int) -> Unit,
    range: IntRange,
    valueText: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) = Column(modifier.fillMaxWidth()) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Spacing.s), Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(valueText, style = MaterialTheme.typography.titleMedium.tabularNumbers(), color = MaterialTheme.colorScheme.primary)
    }
    val state = rememberSliderState(value.toFloat(), trackRange = range.first.toFloat()..range.last.toFloat())
    LaunchedEffect(value) { if (state.value.roundToInt() != value) state.value = value.toFloat() }
    Slider(
        state,
        { moved ->
            state.value = moved
            // A drag moves less than a whole number many times.
            if (moved.roundToInt() != value) onChange(moved.roundToInt())
        },
        Modifier.semantics {
            contentDescription = label
            stateDescription = valueText
        },
        enabled = enabled,
    )
}

@StackScreenPreview
@Composable
private fun SliderPreview() = PreviewTheme {
    var value by remember { mutableIntStateOf(20) }
    StackSlider("Users receiving update", value, { value = it }, 1..99, "$value%")
}
