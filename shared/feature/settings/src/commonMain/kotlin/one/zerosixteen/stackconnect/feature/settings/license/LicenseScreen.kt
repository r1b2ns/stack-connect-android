package one.zerosixteen.stackconnect.feature.settings.license

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Sizes
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.designsystem.theme.screenMargin
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_source_code
import one.zerosixteen.stackconnect.core.resources.license
import org.jetbrains.compose.resources.stringResource

/** One text of a page. The title says whose it is, where the page has texts of several. */
internal data class LicenseText(val title: String?, val paragraphs: List<String>)

/** Where a page leads on the web: to terms that are only there, or to the source of the library. */
internal data class LicenseLinks(val terms: Pair<String, String>? = null, val source: String? = null)

/** The license of the app, in English only: a translation would not be the license. */
@Composable
internal fun LicenseScreen(text: String, onBack: () -> Unit) =
    LicenseScreen(name = null, license = null, listOf(LicenseText(null, paragraphsOf(text))), LicenseLinks(), onOpenLink = {}, onBack)

/**
 * The license of [name], with the notices of what is inside it. Each paragraph is an item: the notices of one library can
 * be longer than a book, and TalkBack reads one paragraph at a time.
 *
 * @param texts `null` while they load.
 */
@Composable
internal fun LicenseScreen(
    name: String?,
    license: String?,
    texts: List<LicenseText>?,
    links: LicenseLinks,
    onOpenLink: (url: String) -> Unit,
    onBack: () -> Unit,
) = StackScaffold(
    topBar = { StackTopAppBar(stringResource(Res.string.license), onBack = onBack, scrollBehavior = it) },
) { padding ->
    if (texts == null) {
        StackLoading(Modifier.padding(padding))
        return@StackScaffold
    }
    SelectionContainer {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            if (name != null) item { StackSectionHeader(name) }
            links.terms?.let { (title, url) -> item { LinkRow(title, null) { onOpenLink(url) } } }
                ?: license?.let { item { StackSectionFooter(it) } }
            links.source?.let { url -> item { LinkRow(stringResource(Res.string.android_source_code), url) { onOpenLink(url) } } }
            texts.forEach { text ->
                if (text.title != null) item { StackSectionHeader(text.title) }
                items(text.paragraphs) { Paragraph(it) }
            }
        }
    }
}

@Composable
private fun LinkRow(title: String, url: String?, onClick: () -> Unit) = StackListRow(
    title,
    subtitle = url,
    trailing = { StackIcon(StackIcons.OpenInNew, contentDescription = null, size = Sizes.iconSmall) },
    onClick = onClick,
    position = RowPosition(0, 1),
)

@Composable
private fun Paragraph(text: String) = Box(
    Modifier.fillMaxWidth().padding(horizontal = screenMargin(), vertical = Spacing.s),
    contentAlignment = Alignment.TopCenter,
) {
    Text(
        text,
        Modifier.widthIn(max = Sizes.maxContentWidth).fillMaxWidth(),
        style = MaterialTheme.typography.bodySmall,
        fontFamily = FontFamily.Monospace,
    )
}

/** Joins the lines of each paragraph: the file breaks them at 80 columns, the screen where it ends. Lists stay lists. */
internal fun paragraphsOf(text: String): List<String> = text
    .replace(commentMark, "")
    .trim()
    .split(blankLines)
    .map { paragraph ->
        paragraph.lines().map { it.trim() }.reduce { joined, line -> joined + (if (startsLine.containsMatchIn(line)) "\n" else " ") + line }
    }

/** Some files are the comment at the top of a source file. */
private val commentMark = Regex("^// ?", RegexOption.MULTILINE)

private val blankLines = Regex("\n\\s*\n")

/** A copyright line, an item of a list, an address or a rule between two texts. */
private val startsLine =
    Regex("""^(Copyright (\(c\)|©|\d)|\(c\) \d|©|[-*•] |\(?([a-z]|\d{1,2})[.)] |https?://|[-=*_]{4,})""", RegexOption.IGNORE_CASE)

/** The license in the root of the repository. A test compares the two. */
internal val APP_LICENSE =
    """
    MIT License

    Copyright (c) 2026 Rubens Machion

    Permission is hereby granted, free of charge, to any person obtaining a copy
    of this software and associated documentation files (the "Software"), to deal
    in the Software without restriction, including without limitation the rights
    to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
    copies of the Software, and to permit persons to whom the Software is
    furnished to do so, subject to the following conditions:

    The above copyright notice and this permission notice shall be included in all
    copies or substantial portions of the Software.

    THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
    IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
    FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
    AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
    LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
    OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
    SOFTWARE.
    """.trimIndent()

@StackScreenPreview
@Composable
private fun LicensePreview() = PreviewTheme { LicenseScreen(APP_LICENSE, onBack = {}) }

@StackScreenPreview
@Composable
private fun LibraryLicensePreview() = PreviewTheme {
    val texts = listOf(
        LicenseText(null, listOf("Copyright (c) 2026 The Example Authors", "Permission is hereby granted, free of charge.")),
        LicenseText("Example codec", listOf("Copyright (c) 2025 Example Codec", "Redistributions must keep this notice.")),
    )
    val links = LicenseLinks(source = "https://example.com/parser")
    LicenseScreen("example-parser", "MIT License", texts, links, onOpenLink = {}, onBack = {})
}
