package one.zerosixteen.stackconnect.feature.settings.license

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionFooter
import one.zerosixteen.stackconnect.core.designsystem.component.StackSectionHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.component.stackGroup
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.android_open_source_licenses
import one.zerosixteen.stackconnect.core.resources.android_open_source_message
import org.jetbrains.compose.resources.stringResource

/** What the app is built with. A name opens its license and its copyright notice. */
@Composable
internal fun OpenSourceScreen(
    libraries: Map<String, List<String>>,
    onOpen: (name: String, license: String) -> Unit,
    onBack: () -> Unit,
) = StackScaffold(
    topBar = { StackTopAppBar(stringResource(Res.string.android_open_source_licenses), onBack = onBack, scrollBehavior = it) },
) { padding ->
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        item("message") { StackSectionFooter(stringResource(Res.string.android_open_source_message)) }
        libraries.forEach { (license, names) ->
            item("h-$license") { StackSectionHeader(license) }
            stackGroup(names, key = { "$license-$it" }) { name, position ->
                StackListRow(name, onClick = { onOpen(name, license) }, position = position)
            }
        }
    }
}

/** Terms that are only a web page. Every other license has its text in the app. */
internal fun termsUrl(license: String): String? = termsUrls[license]

private val termsUrls = mapOf(
    "Android Software Development Kit License" to "https://developer.android.com/studio/terms.html",
    "ML Kit Terms of Service" to "https://developers.google.com/ml-kit/terms",
    "Play Integrity API Terms of Service" to "https://developer.android.com/google/play/integrity/overview#tos",
    "Play Core Software Development Kit Terms of Service" to "https://developer.android.com/guide/playcore/license",
)

@StackScreenPreview
@Composable
private fun OpenSourcePreview() = PreviewTheme {
    val libraries = mapOf("MIT License" to listOf("example-parser", "example-http"), "ISC License" to listOf("example-crypto"))
    OpenSourceScreen(libraries, onOpen = { _, _ -> }, onBack = {})
}
