package one.zerosixteen.stackconnect.feature.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import one.zerosixteen.stackconnect.core.designsystem.chart.ChartSeries
import one.zerosixteen.stackconnect.core.designsystem.chart.Cohort
import one.zerosixteen.stackconnect.core.designsystem.chart.RankedItem
import one.zerosixteen.stackconnect.core.designsystem.chart.StackBarChart
import one.zerosixteen.stackconnect.core.designsystem.chart.StackCohortGrid
import one.zerosixteen.stackconnect.core.designsystem.chart.StackLineChart
import one.zerosixteen.stackconnect.core.designsystem.chart.StackRankedBars
import one.zerosixteen.stackconnect.core.designsystem.chart.StackSparkline
import one.zerosixteen.stackconnect.core.designsystem.code.DiffHunk
import one.zerosixteen.stackconnect.core.designsystem.code.DiffLine
import one.zerosixteen.stackconnect.core.designsystem.code.DiffRows
import one.zerosixteen.stackconnect.core.designsystem.code.FileChange
import one.zerosixteen.stackconnect.core.designsystem.code.MergeMethod
import one.zerosixteen.stackconnect.core.designsystem.code.StackCodeBlock
import one.zerosixteen.stackconnect.core.designsystem.code.StackDiffLines
import one.zerosixteen.stackconnect.core.designsystem.code.StackDiffPreview
import one.zerosixteen.stackconnect.core.designsystem.code.StackFileChangeBadge
import one.zerosixteen.stackconnect.core.designsystem.code.StackLineCounts
import one.zerosixteen.stackconnect.core.designsystem.code.StackMergeDiagram
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackMessageCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.markdown.StackMarkdown
import one.zerosixteen.stackconnect.core.designsystem.markdown.StackMarkdownEditor
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.model.id

internal val dataSamples = listOf(
    Sample("Charts", StackIcons.TrendingUp) { ChartSamples() },
    Sample("Code", StackIcons.Code) { CodeViewSamples() },
    Sample("Diff", StackIcons.Edit, isWholeScreen = true) { DiffSample() },
    Sample("Merge", StackIcons.Merge) { MergeSamples() },
    Sample("Markdown", StackIcons.Code) { MarkdownSample() },
)

private val days = List(14) { "Dec ${it + 1}" }

private fun wave(seed: Int) = List(14) { 400.0 + 90 * ((it * seed) % 7) }

@Composable
private fun ChartSamples() {
    val number: (Double) -> String = { it.toInt().toString() }
    Inset {
        StackCard(title = "Active users") {
            StackLineChart(listOf(ChartSeries("Users", wave(3))), days, number, "Active users of the last 14 days")
        }
        StackCard(title = "By version") {
            StackLineChart(List(3) { ChartSeries("3.0.$it", wave(it + 2)) }, days, number, "Active users by version")
        }
        StackCard(title = "Downloads") {
            StackBarChart(
                listOf(ChartSeries("App Store", wave(3)), ChartSeries("Google Play", wave(5))),
                days,
                number,
                "Downloads by store",
            )
        }
        StackCard(title = "All six series") {
            StackBarChart(List(6) { ChartSeries("Series ${it + 1}", List(5) { 10.0 }) }, days.take(5), number, "The colors of the series")
        }
        StackCard(title = "Countries") {
            StackRankedBars(
                listOf(RankedItem("Brazil", "1,204", 1f), RankedItem("Portugal", "610", 0.5f), RankedItem("Japan", "31", 0.03f)),
            )
        }
        StackCard(title = "Retention") {
            StackCohortGrid(
                List(6) { "Week $it" },
                List(5) { row -> Cohort("Nov ${row * 7 + 1}", "1,0${row}0", List(6) { if (it + row < 6) 1f / (it + 1) else null }) },
                { "${(it * 100).toInt()}%" },
            )
        }
        Row { StackSparkline(wave(3)) }
        StackCard(title = "Nothing yet") { StackLineChart(emptyList(), emptyList(), number, "Active users") }
    }
}

private val diff = DiffRows.of(
    listOf(
        DiffHunk(
            "@@ -98,4 +98,5 @@ fun start()",
            98,
            listOf(
                DiffLine(DiffLine.Kind.CONTEXT, 98, 98, "val store = Store()"),
                DiffLine(DiffLine.Kind.REMOVED, 99, null, "store.load()"),
                DiffLine(DiffLine.Kind.ADDED, null, 99, "store.load(force = true)"),
                DiffLine(
                    DiffLine.Kind.ADDED,
                    null,
                    100,
                    "store.observe().onEach(::show).launchIn(scope) // a line that is too long for a phone",
                ),
                DiffLine(DiffLine.Kind.CONTEXT, 100, 101, ""),
                DiffLine(DiffLine.Kind.CONTEXT, 101, 102, "return store"),
            ),
        ),
    ),
)

@Composable
private fun CodeViewSamples() {
    Inset {
        StackCodeBlock("{\n  \"status\": 200,\n  \"message\": \"a long line that scrolls sideways on a phone\"\n}", onCopy = {})
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            FileChange.entries.forEach { StackFileChangeBadge(it) }
            StackLineCounts(38, 11)
        }
        StackCard(title = "Store.kt") { StackDiffPreview(diff) }
    }
}

@Composable
private fun DiffSample() {
    var wraps by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Int?>(null) }
    StackScaffold(
        topBar = {
            StackTopAppBar("Store.kt", actions = listOf(StackAction("Wrap lines", StackIcons.Tune) { wraps = !wraps }), scrollBehavior = it)
        },
    ) { padding ->
        StackDiffLines(
            diff,
            wrapsLines = wraps,
            contentPadding = padding,
            selectedId = selected,
            selectLabel = "Comment",
            onSelect = { selected = it.id },
            annotation = { if (it.id == selected) StackMessageCard("A comment under its line", Modifier.padding(Spacing.s)) },
        )
    }
}

@Composable
private fun MergeSamples() {
    Inset { MergeMethod.entries.forEach { StackCard(title = it.name) { StackMergeDiagram(it, "main", "feature/login", it.name) } } }
}

@Composable
private fun MarkdownSample() {
    Inset {
        StackMarkdown(
            """
            # Release 3.0
            New **board**, *faster* sync, ~~bugs~~ and `StackKit` 2. See the [notes](https://example.com).

            ## Steps
            1. Install
            2. Run
               - on a phone
               - on a tablet

            - [x] Tests
            - [ ] Docs

            > Works offline.

            ```kotlin
            val stack = StackConnect()
            ```

            | Store | Status |
            |:--|--:|
            | App Store | Live |
            | Google Play | In review |

            ---
            <p align="center"><b>HTML</b> is &lt;read&gt; too</p>
            """.trimIndent(),
            onCopyCode = {},
        )
        StackMarkdownEditor(rememberTextFieldState("**Bold**"), "Comment")
    }
}
