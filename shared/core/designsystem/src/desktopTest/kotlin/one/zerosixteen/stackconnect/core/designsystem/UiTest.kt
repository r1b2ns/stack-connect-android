package one.zerosixteen.stackconnect.core.designsystem

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.v2.runSkikoComposeUiTest

/** A window of [width] by [height] dp. */
@OptIn(ExperimentalTestApi::class)
internal fun stackUiTest(width: Float = 412f, height: Float = 915f, block: suspend SkikoComposeUiTest.() -> Unit) =
    runSkikoComposeUiTest(size = Size(width, height)) { block() }
