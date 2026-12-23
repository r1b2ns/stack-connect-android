package one.zerosixteen.stackconnect.feature.appstoreteam.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import one.zerosixteen.stackconnect.core.appstoreui.ScreenScope
import one.zerosixteen.stackconnect.core.designsystem.adaptive.StackListDetail
import one.zerosixteen.stackconnect.core.designsystem.adaptive.WidthClass
import one.zerosixteen.stackconnect.core.designsystem.adaptive.currentWidthClass
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.Route

/** A list with its detail beside it on a wide window, and over it on a narrow one. */
@Composable
internal fun Panes(
    navigator: Navigator,
    route: (String) -> Route,
    list: @Composable (selectedId: String?, onOpen: (String) -> Unit) -> Unit,
    detail: @Composable (id: String, onBack: (() -> Unit)?) -> Unit,
) {
    if (currentWidthClass() >= WidthClass.EXPANDED) {
        StackListDetail(list, { id, onBack -> key(id) { ScreenScope { detail(id, onBack) } } })
    } else {
        list(null) { navigator.open(route(it)) }
    }
}
