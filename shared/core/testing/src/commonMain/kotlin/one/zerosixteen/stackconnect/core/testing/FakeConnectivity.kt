package one.zerosixteen.stackconnect.core.testing

import kotlinx.coroutines.flow.MutableStateFlow
import one.zerosixteen.stackconnect.core.common.Connectivity

class FakeConnectivity(isOnline: Boolean = true) : Connectivity {
    override val isOnline = MutableStateFlow(isOnline)
}
