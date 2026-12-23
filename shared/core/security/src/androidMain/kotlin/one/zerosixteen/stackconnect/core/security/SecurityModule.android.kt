package one.zerosixteen.stackconnect.core.security

import android.os.SystemClock
import one.zerosixteen.stackconnect.core.common.AppDispatchers
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import kotlin.time.Duration.Companion.milliseconds

internal actual val platformSecurityModule: Module = module {
    single { AndroidOwnerAuthenticator(androidContext(), get<AppDispatchers>().main) } bind OwnerAuthenticator::class
    single { ElapsedTime { SystemClock.elapsedRealtime().milliseconds } }
    single<SecretClipboard> { AndroidSecretClipboard(androidContext()) }
}
