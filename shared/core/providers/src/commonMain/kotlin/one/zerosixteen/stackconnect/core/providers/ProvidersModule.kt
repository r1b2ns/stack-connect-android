package one.zerosixteen.stackconnect.core.providers

import io.github.r1b2ns.stackcore.NetworkAuditSink
import one.zerosixteen.stackconnect.core.common.AppDispatchers
import one.zerosixteen.stackconnect.core.common.ApplicationScope
import one.zerosixteen.stackconnect.core.common.PrivateConfig
import one.zerosixteen.stackconnect.core.database.StackDatabase
import one.zerosixteen.stackconnect.core.flags.FeatureFlag
import one.zerosixteen.stackconnect.core.flags.FeatureFlags
import one.zerosixteen.stackconnect.core.network.AppStoreRatings
import one.zerosixteen.stackconnect.core.network.HttpClientExtension
import one.zerosixteen.stackconnect.core.network.HttpClientFactory
import one.zerosixteen.stackconnect.core.network.LookupAppStoreRatings
import one.zerosixteen.stackconnect.core.networkaudit.AuditAccountNames
import one.zerosixteen.stackconnect.core.networkaudit.AuditCoreSink
import one.zerosixteen.stackconnect.core.networkaudit.AuditRecorder
import one.zerosixteen.stackconnect.core.networkaudit.AuditRelayMasker
import one.zerosixteen.stackconnect.core.networkaudit.AuditSecretVault
import one.zerosixteen.stackconnect.core.networkaudit.AuditSettings
import one.zerosixteen.stackconnect.core.networkaudit.CoreExchangeObserver
import one.zerosixteen.stackconnect.core.networkaudit.ObservedCoreSink
import one.zerosixteen.stackconnect.core.providers.appstore.AppleAutoSignIn
import one.zerosixteen.stackconnect.core.providers.appstore.ApplePasswordStore
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionReferences
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionRenewal
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSessionStatus
import one.zerosixteen.stackconnect.core.providers.appstore.AppleSignInFactory
import one.zerosixteen.stackconnect.core.providers.appstore.CoreAppleSignInFactory
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostConnections
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostRules
import one.zerosixteen.stackconnect.core.providers.codehosts.StoredCodeHostConnections
import one.zerosixteen.stackconnect.core.providers.codehosts.core.CoreCodeHostRules
import one.zerosixteen.stackconnect.core.providers.google.GoogleAccessTokens
import one.zerosixteen.stackconnect.core.providers.google.GoogleAccountSignIn
import one.zerosixteen.stackconnect.core.providers.google.GoogleAuthorizer
import one.zerosixteen.stackconnect.core.providers.google.GoogleAuthorizerNotConfigured
import one.zerosixteen.stackconnect.core.providers.google.GoogleIdentities
import one.zerosixteen.stackconnect.core.providers.google.GoogleLoginDependencies
import one.zerosixteen.stackconnect.core.providers.google.GoogleLoginStatus
import one.zerosixteen.stackconnect.core.providers.google.GoogleLogins
import one.zerosixteen.stackconnect.core.providers.google.HttpGoogleIdentities
import one.zerosixteen.stackconnect.core.providers.reviews.CustomerReviewsProvider
import one.zerosixteen.stackconnect.core.resources.resolve
import one.zerosixteen.stackconnect.core.rustcore.AppleSessionStore
import org.koin.core.module.Module
import org.koin.core.scope.Scope
import org.koin.dsl.bind
import org.koin.dsl.module

/**
 * The services and the audit of what is sent to them. The app gives an `AuditStore`, an `AuditAppIdentity` and an
 * `AppleAutoSignInHost`; the fake data mode replaces [CoreConnector] and [AppStoreRatings].
 */
val providersModule: Module = module {
    single { AuditSettings(get(), get(ApplicationScope)) }
    single { AuditSecretVault(get()) }
    single { StoredIdentities(get<StackDatabase>().accountDao(), get()) }
    single<AuditAccountNames> { StoredAuditAccountNames(get<StackDatabase>().accountDao(), get()) }
    single { AuditRelayMasker(get<PrivateConfig>().pushRelayUrl) }
    single { AuditRecorder(get(), get(), get(), get(), get(), get(), get(), get(ApplicationScope)) { it.resolve() } }
    single { AuditCoreSink(get(), get()) }

    single {
        val isAudited = auditSwitch()
        val recorder = get<AuditRecorder>()
        HttpClientFactory({ recorder.takeIf { isAudited() } }, extension = getOrNull<HttpClientExtension>())
    }
    single<AppStoreRatings> { LookupAppStoreRatings(get<HttpClientFactory>().create()) }

    single { RustCoreConnector(coreAudit()) } bind CoreConnector::class
    single { AppleSessionStore(get()) }
    single { AppleSessionStatus(get()) }
    single { ApplePasswordStore(get()) }
    single { AppleSessionReferences(get(), get(), get(), get()) }
    single { CoreAppleSignInFactory(coreAudit()) } bind AppleSignInFactory::class
    single { AppleSessionRenewal(get(), get(), get(), get()) }
    single { AppleAutoSignIn(get(), get(), get(), get(), get(), get(), get(ApplicationScope)) }
    // The platform puts its own in place of this one.
    single<GoogleAuthorizer> { GoogleAuthorizerNotConfigured }
    single<GoogleIdentities> { HttpGoogleIdentities(get<HttpClientFactory>().create()) }
    single { GoogleLoginStatus(get()) }
    single { GoogleLogins(GoogleLoginDependencies(get(), get(), get(), get(), get(), get(), get(ApplicationScope))) }
    single<GoogleAccessTokens> { get<GoogleLogins>() }
    single<GoogleAccountSignIn> { get<GoogleLogins>() }

    single { CoreConnectionDependencies(get(), get(), get(), get(), get(), get<AppDispatchers>().io) }
    single<ConnectionFactory> { CoreConnectionFactory(get()) }
    single<AccountConnections> { StoredAccountConnections(get(), get()) }
    single<CodeHostConnections> { StoredCodeHostConnections(get(), get<ConnectionFactory>(), get(ApplicationScope)) }
    single<CodeHostRules> { CoreCodeHostRules(get<AppDispatchers>().default) }
    single { CustomerReviewsProvider(get(), get()) }
}

/** Asked for each connection and request: the flag counts from the next one. */
private fun Scope.auditSwitch(): () -> Boolean {
    val flags = get<FeatureFlags>()
    return { flags.isEnabled(FeatureFlag.NETWORK_AUDIT) }
}

private fun Scope.coreAudit(): () -> NetworkAuditSink? {
    val isAudited = auditSwitch()
    val sink = get<AuditCoreSink>()
    val observer = getOrNull<CoreExchangeObserver>()
    return {
        val audit = sink.takeIf { isAudited() }
        if (observer?.isObserving == true) ObservedCoreSink(audit, observer) else audit
    }
}
