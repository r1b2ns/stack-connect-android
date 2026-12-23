package one.zerosixteen.stackconnect.feature.now.board

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.navigation.Navigator
import one.zerosixteen.stackconnect.core.navigation.NowBanner

/** The banners other features bind, see [NowBanner]. */
internal class NowBanners(private val banners: List<NowBanner>) {
    @Composable
    fun Content(navigator: Navigator) = banners.forEach { banner ->
        key(banner.id) {
            val isShown by banner.isShown.collectAsStateWithLifecycle(initialValue = false)
            if (isShown) banner.Content(navigator, Modifier)
        }
    }
}
