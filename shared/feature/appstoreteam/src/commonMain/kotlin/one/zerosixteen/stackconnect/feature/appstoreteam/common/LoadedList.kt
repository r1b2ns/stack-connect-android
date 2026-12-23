package one.zerosixteen.stackconnect.feature.appstoreteam.common

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackPullToRefresh
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.withExtra
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.refresh
import org.jetbrains.compose.resources.stringResource

/** Loading, the failure of the first load, or the rows, with a pull to read again. */
@Composable
internal fun LoadedList(
    load: LoadState,
    padding: PaddingValues,
    onRefresh: () -> Unit,
    /** Shown instead of the rows. */
    empty: (@Composable (Modifier) -> Unit)? = null,
    /** Room for a floating button. */
    bottomSpace: Dp = Spacing.xl,
    rows: LazyListScope.() -> Unit,
) = StackPullToRefresh(load.isRefreshing && load.hasContent, onRefresh) {
    when {
        load.isLoading -> StackSkeletonRows(Modifier.padding(padding))
        !load.hasContent && load.error != null -> StackErrorState(load.error.asString(), Modifier.padding(padding), onRefresh)
        empty != null -> empty(Modifier.padding(padding))
        else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = padding.withExtra(bottom = bottomSpace), content = rows)
    }
}

/** The menu that does what a pull does, for who cannot pull. */
@Composable
internal fun refreshMenu(onRefresh: () -> Unit): List<List<StackAction>> =
    listOf(listOf(StackAction(stringResource(Res.string.refresh), StackIcons.Refresh, onClick = onRefresh)))
