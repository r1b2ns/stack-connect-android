package one.zerosixteen.stackconnect.feature.settings.license

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.copyright
import one.zerosixteen.stackconnect.core.resources.files
import one.zerosixteen.stackconnect.core.resources.license
import org.jetbrains.compose.resources.stringResource

/** The license of the app, in English only: a translation would not be the license. */
@Composable
internal fun LicenseScreen(text: String, onBack: () -> Unit) = StackScaffold(
    topBar = { StackTopAppBar(stringResource(Res.string.license), onBack = onBack, scrollBehavior = it) },
) { padding ->
    StackFormColumn(padding) {
        SelectionContainer {
            Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
        }
    }
}

/** Joins the lines of each paragraph: the file breaks them at 80 columns, the screen where it ends. */
internal fun joinedParagraphs(text: String): String = text
    .replace("\r\n", "\n")
    .trim()
    .split(Regex("\n\\s*\n"))
    .joinToString("\n\n") { paragraph -> paragraph.lines().joinToString(" ") { it.trim() } }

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
private fun LicensePreview() = PreviewTheme { LicenseScreen(joinedParagraphs(APP_LICENSE), onBack = {}) }
