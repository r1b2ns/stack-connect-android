package one.zerosixteen.stackconnect.feature.code.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.Page
import one.zerosixteen.stackconnect.feature.code.diff.change
import one.zerosixteen.stackconnect.feature.code.home.shown

/** A list that is read page by page. What was read stays when a later page, or a new first one, fails. */
@Immutable
data class Paged<T>(
    /** `null` until the first page is here. */
    val items: List<T>? = null,
    val isLoading: Boolean = true,
    val problem: Problem? = null,
    val isLoadingMore: Boolean = false,
    val moreProblem: Problem? = null,
    val hasMore: Boolean = false,
) {
    val asPart: Part<List<T>> get() = Part(items, isLoading, problem)
}

/**
 * Reads the pages of a list, one at a time.
 *
 * @param key two pages may bring the same item, when something was added in between.
 * @param onPage what is read about the items of a page once they show, such as their pipelines.
 */
class Pager<T>(
    private val scope: CoroutineScope,
    private val host: CodeHostKind,
    private val key: (T) -> Any,
    private val load: suspend (cursor: String?) -> Outcome<Page<T>>,
    private val onPage: suspend Pager<T>.(List<T>) -> Unit = {},
) {
    private val current = MutableStateFlow(Paged<T>())
    private var next: String? = null
    private var job: Job? = null
    val state: StateFlow<Paged<T>> = current.asStateFlow()

    /** Starts again at the first page. */
    fun reload(clears: Boolean = false): Job {
        job?.cancel()
        current.update { if (clears) Paged() else it.copy(isLoading = true, problem = null, isLoadingMore = false, moreProblem = null) }
        return scope.launch { first() }.also { job = it }
    }

    private suspend fun first() = when (val page = load(null)) {
        is Outcome.Success -> {
            next = page.value.nextPageToken
            current.value = Paged(page.value.items.distinctBy(key), isLoading = false, hasMore = next != null)
            onPage(page.value.items)
        }

        is Outcome.Failure -> {
            current.update { it.copy(isLoading = false, problem = page.error.toProblem(host)) }
        }
    }

    /** Reads the next page. Asked again while one is on its way, it does nothing. */
    fun more() {
        val cursor = next ?: return
        val before = current.value
        if (before.isLoading || before.isLoadingMore) return
        current.update { it.copy(isLoadingMore = true, moreProblem = null) }
        job = scope.launch {
            when (val page = load(cursor)) {
                is Outcome.Success -> {
                    next = page.value.nextPageToken
                    current.update {
                        it.copy(
                            (it.items.orEmpty() + page.value.items).distinctBy(key),
                            isLoadingMore = false,
                            hasMore = next != null,
                        )
                    }
                    onPage(page.value.items)
                }

                is Outcome.Failure -> {
                    current.update { it.copy(isLoadingMore = false, moreProblem = page.error.toProblem(host)) }
                }
            }
        }
    }

    /**
     * Reads the first page again without a sign of it. What it has replaces what was shown, and the later pages stay. It
     * gives way to any other read, and says nothing when it fails.
     */
    fun renew() {
        val before = current.value
        if (before.items == null || before.isLoading || before.isLoadingMore) return
        job = scope.launch {
            val page = (load(null) as? Outcome.Success)?.value ?: return@launch
            val fresh = page.items.distinctBy(key)
            val keys = fresh.map(key).toSet()
            val shown = current.value.items.orEmpty()
            val last = shown.indexOfLast { key(it) in keys }
            // Without anything in common there may be runs in between: the next pages are read again.
            val later = if (last < 0) emptyList() else shown.drop(last + 1).takeIf { shown.size > page.items.size }.orEmpty()
            if (later.isEmpty()) next = page.nextPageToken
            current.update { it.copy(items = fresh + later, problem = null, hasMore = next != null) }
            onPage(page.items)
        }
    }

    fun change(change: (List<T>) -> List<T>) = current.update { it.copy(items = it.items?.let(change)) }
}

/** The end of a paged list: loads the next page when it shows, or says why it did not. */
@Composable
internal fun PageEnd(list: Paged<*>, onMore: () -> Unit, modifier: Modifier = Modifier) {
    val shown = list.items?.size
    if (list.moreProblem != null) {
        ProblemRow(list.moreProblem, modifier.padding(horizontal = screenMargin()), onMore)
    } else if (list.hasMore) {
        LaunchedEffect(shown) { onMore() }
        StackLoading(modifier.fillMaxWidth().padding(Spacing.l))
    }
}
