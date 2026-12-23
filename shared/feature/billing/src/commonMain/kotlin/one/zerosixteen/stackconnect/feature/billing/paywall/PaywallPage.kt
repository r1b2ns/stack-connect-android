package one.zerosixteen.stackconnect.feature.billing.paywall

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.files.rememberLinkOpener
import one.zerosixteen.stackconnect.core.navigation.PushPaywallPage
import one.zerosixteen.stackconnect.core.navigation.PushPaywallResult
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The step of the push flow that sells the subscription. The flow counts it as a screen. */
internal class PaywallPage : PushPaywallPage {
    @Composable
    override fun Content(source: String?, onEnd: (PushPaywallResult) -> Unit) {
        val viewModel = koinViewModel<PaywallViewModel>(key = "paywall.$source") { parametersOf(PaywallSource(source)) }
        val state by viewModel.state.collectAsStateWithLifecycle()
        val end by rememberUpdatedState(onEnd)
        val openLink = rememberLinkOpener()
        LaunchedEffect(state.end) {
            state.end?.let {
                viewModel.onEnded()
                end(it)
            }
        }
        PaywallScreen(
            state,
            PaywallActions(
                onSelect = viewModel::onSelect,
                onBuy = viewModel::onBuy,
                onRetry = viewModel::onRetry,
                onManage = viewModel::onManage,
                onRestore = viewModel::onRestore,
                onRedeem = viewModel::onRedeem,
                onTerms = { openLink(TERMS_URL) },
                onPrivacy = { openLink(PRIVACY_URL) },
                onNotNow = viewModel::onNotNow,
            ),
        )
    }

    private companion object {
        /** Of the store that sells it, until the app has terms of its own. */
        const val TERMS_URL = "https://play.google.com/about/play-terms/"
        const val PRIVACY_URL = "https://stackconnect.016.one/privacy/"
    }
}

/** Koin takes no `null` as a parameter. */
internal class PaywallSource(val value: String?)
