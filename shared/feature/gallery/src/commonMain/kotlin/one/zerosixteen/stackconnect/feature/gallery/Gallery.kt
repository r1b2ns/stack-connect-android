package one.zerosixteen.stackconnect.feature.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.component.ScreenKind
import one.zerosixteen.stackconnect.core.designsystem.component.StackLargeTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.kind
import org.jetbrains.compose.resources.DrawableResource

/** One kind of component, with everything it can look like. Fictional names only. */
@Immutable
class Sample(val name: String, val icon: DrawableResource, val isWholeScreen: Boolean = false, val content: @Composable () -> Unit)

val gallerySamples: List<Sample> = controlSamples + markSamples + contentSamples + stateSamples + dataSamples

/**
 * Every component of the design system on a device, for debug builds: to look at it in light and dark, with large
 * text, on any window. Screenshot tests draw the same samples.
 *
 * @param openedSample the name of a sample to start with.
 */
@Composable
fun ComponentGallery(openedSample: String? = null) {
    val single = gallerySamples.firstOrNull { it.name == openedSample }
    if (single != null) return SampleScreen(single, onBack = null)
    StackListDetail(
        list = { selected, onOpen -> SampleList(selected, onOpen) },
        detail = { name, onBack -> SampleScreen(gallerySamples.first { it.name == name }, onBack) },
    )
}

@Composable
private fun SampleList(selected: String?, onOpen: (String) -> Unit) {
    StackScaffold(topBar = { StackLargeTopAppBar("Components", it) }, kind = ScreenKind.TOP_LEVEL) { padding ->
        LazyColumn(contentPadding = padding) {
            stackGroup(gallerySamples, key = { it.name }) { sample, position ->
                StackListRow(
                    sample.name,
                    leading = { StackIcon(sample.icon, contentDescription = null) },
                    onClick = { onOpen(sample.name) },
                    isSelected = sample.name == selected,
                    position = position,
                )
            }
        }
    }
}

@Composable
private fun SampleScreen(sample: Sample, onBack: (() -> Unit)?) {
    if (sample.isWholeScreen) return sample.content()
    StackScaffold(topBar = { StackTopAppBar(sample.name, onBack = onBack, scrollBehavior = it) }) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(vertical = Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) { sample.content() }
    }
}

/** Components that reach the edges stay outside of this. */
@Composable
internal fun Inset(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.padding(horizontal = screenMargin()), verticalArrangement = Arrangement.spacedBy(Spacing.m), content = content)
}
