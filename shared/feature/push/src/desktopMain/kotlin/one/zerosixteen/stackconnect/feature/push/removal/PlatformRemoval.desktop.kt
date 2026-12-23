package one.zerosixteen.stackconnect.feature.push.removal

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import org.koin.core.module.Module
import org.koin.dsl.module

internal actual val platformRemovalModule: Module = module {
    single<RemovalRunner> {
        val scope = get<CoroutineScope>(ApplicationScope)
        RemovalRunner { val _ = scope.launch { get<WebhookRemoval>().run() } }
    }
}
