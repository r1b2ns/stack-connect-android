package one.zerosixteen.stackconnect.core.push.hooks

import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.sync.PostSyncStep
import one.zerosixteen.stackconnect.core.sync.data.CodeRepositoryHooks
import one.zerosixteen.stackconnect.core.sync.deletion.AccountHooks
import one.zerosixteen.stackconnect.core.sync.deletion.ResetStep
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module

/** What sends alerts to this device: the webhooks of the hosts and stores, made, kept and removed. */
internal val hooksModule: Module = module {
    single { AlertPreferences(get()) }
    single { PushHookStore(get<StackDatabase>().pushDao(), get<StackDatabase>().accountDao()) }

    single { CodeWebhookRegistrar(CodeWebhookParts(get(), get(), get(), get<StackDatabase>().pushDao(), get(), get(), get())) }
    single { CodePush(get(), get<StackDatabase>().pushDao(), get(), get(), get()) }
    single { AppStoreWebhookRegistrar(get(), get(), get(), get()) }
    single { AppStorePush(get(), get(), get(), get(), get()) }
    single { AppStoreRevenuePush(AppStoreRevenueParts(get(), get(), get(), get(), get())) }
    single { PlayRevenuePush(PlayRevenueParts(get(), get(), get(), get(), get())) }

    single { PushSources(get(), get(), get(), get()) }
    single { HookKeeper(get(), get(), get(), get()) }
    single { PushDevice(get(), get(), get(), get(), get(), get(), get(ApplicationScope)) }
    single { PushReconnection(get(), get(), get(), get(), get()) }

    single { PushAccountHooks(get(), get()) } bind AccountHooks::class
    single { RepositoryPushRemoval(get()) } bind CodeRepositoryHooks::class
    single { PushReset(get(), get()) } bind ResetStep::class
    single { PushSyncStep(get(), get(), get()) } bind PostSyncStep::class
}
