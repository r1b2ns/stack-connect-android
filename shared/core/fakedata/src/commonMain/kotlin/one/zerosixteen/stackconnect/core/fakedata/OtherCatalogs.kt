package one.zerosixteen.stackconnect.core.fakedata

import one.zerosixteen.stackconnect.core.model.AccountAuthMethod
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRole
import one.zerosixteen.stackconnect.core.model.AuthenticatorAccount
import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackProject
import one.zerosixteen.stackconnect.core.model.StackProjectColor
import one.zerosixteen.stackconnect.core.model.StackProjectIcon
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.model.providerType

/** Ids of the demo accounts, the same as on iOS. */
object FakeAccountIds {
    const val APP_STORE = "fake.asc.northwind"
    const val PERSONAL_APP_STORE = "fake.asc.personal"
    const val FIREBASE = "fake.firebase.northwind"
    const val GOOGLE_PLAY = "fake.play.northwind"

    fun codeHost(host: CodeHostKind): String = "fake.${host.raw.lowercase()}.northwind"
}

internal const val PERSONAL_NAME = "Jordan Avery (Personal)"
private const val NORTHWIND = "Northwind Labs"

internal fun demoAccounts(mode: FakeDataMode, clock: FakeClock): List<AccountModel> {
    val google = if (mode.seedsGoogleLogin) AccountAuthMethod.GOOGLE_SIGN_IN else AccountAuthMethod.KEY_FILE
    val stores = listOf(
        AccountModel(FakeAccountIds.APP_STORE, NORTHWIND, ProviderType.APPLE, clock.daysAgo(420.0), role = AccountRole.ADMIN),
        AccountModel(
            FakeAccountIds.PERSONAL_APP_STORE,
            PERSONAL_NAME,
            ProviderType.APPLE,
            clock.daysAgo(180.0),
            role = AccountRole.APP_MANAGER,
            authMethod = if (mode.seedsAppleIdSession) AccountAuthMethod.APPLE_ID_SIGN_IN else AccountAuthMethod.KEY_FILE,
        ),
        AccountModel(
            FakeAccountIds.FIREBASE,
            NORTHWIND,
            ProviderType.FIREBASE,
            clock.daysAgo(300.0),
            role = AccountRole.ADMIN,
            authMethod = google,
        ),
        AccountModel(
            FakeAccountIds.GOOGLE_PLAY,
            NORTHWIND,
            ProviderType.GOOGLE_PLAY,
            clock.daysAgo(90.0),
            googlePlayDeveloperId = (mode.playDeveloperId ?: PlayCatalog.DEVELOPER_ID).ifEmpty { null },
            authMethod = google,
        ),
    )
    val code = mode.codeHosts.map { host ->
        val id = FakeAccountIds.codeHost(host)
        AccountModel(id, NORTHWIND, host.providerType, clock.daysAgo(30.0), authMethod = AccountAuthMethod.ACCESS_TOKEN)
    }
    return stores + code + extraAccounts(mode, clock)
}

private val extraNames = listOf(
    "Brightline Studio",
    "Cobalt Health",
    "Fernway Travel",
    "Harbor & Pine",
    "Lumen Fitness",
    "Maple Street Bakery",
    "Orbital Games",
    "Quill Notes",
    "Riverstone Credit",
    "Saffron Kitchen",
    "Tidewater Labs",
    "Vantage Mobility",
    "Willow Learning",
    "Zephyr Weather",
    "Aurora Pets",
    "Beacon Transit",
    "Copperleaf Media",
    "Driftwood Audio",
    "Evergreen Clinic",
    "Foxglove Books",
)

private fun extraAccounts(mode: FakeDataMode, clock: FakeClock): List<AccountModel> {
    val types = listOf(ProviderType.APPLE, ProviderType.FIREBASE, ProviderType.GOOGLE_PLAY) + mode.codeHosts.map { it.providerType }
    val withKeyFile = types.take(3)
    return List(mode.extraAccounts) { index ->
        val type = types[index % types.size]
        val round = index / extraNames.size
        AccountModel(
            id = "fake.extra.$index.${type.raw}",
            name = extraNames[index % extraNames.size] + if (round == 0) "" else " ${round + 1}",
            providerType = type,
            createdAt = clock.daysAgo(14.0 + index * 9),
            role = if (type == ProviderType.APPLE || type == ProviderType.FIREBASE) AccountRole.ADMIN else AccountRole.UNSPECIFIED,
            authMethod = if (type in withKeyFile) AccountAuthMethod.KEY_FILE else AccountAuthMethod.ACCESS_TOKEN,
        )
    }
}

/** One project with an item of every kind, and on request a second one with a symbol for icon. */
internal fun demoProjects(mode: FakeDataMode, clock: FakeClock): List<StackProject> {
    val app = StackProjectItem.AppStoreApp(FakeAccountIds.APP_STORE, "6479201101")
    val repository = listOf(CodeHostKind.AZURE_DEV_OPS, CodeHostKind.GITHUB, CodeHostKind.GITLAB)
        .firstOrNull { it in mode.codeHosts }
        ?.let { host ->
            val path = when (host) {
                CodeHostKind.AZURE_DEV_OPS -> "northwind/Mobile/Trailhead"
                CodeHostKind.GITHUB -> "northwind-labs/trailhead-ios"
                else -> "northwind/mobile/trailhead-android"
            }
            StackProjectItem.Repository(FakeAccountIds.codeHost(host), host, path)
        }
    val trailhead = StackProject(
        id = "5C0FFEE0-0000-4000-8000-0000000DE770",
        name = "Trailhead",
        items = listOfNotNull(
            app,
            StackProjectItem.GooglePlayApp(FakeAccountIds.GOOGLE_PLAY, "com.northwind.trailhead"),
            StackProjectItem.FirebaseProject(FakeAccountIds.FIREBASE, FirebaseCatalog.trailhead.projectId),
            repository,
        ),
        createdAt = clock.daysAgo(7.0),
        sortIndex = 0,
        icon = StackProjectIcon.App(app),
    )
    if (!mode.seedsProjectIcons) return listOf(trailhead)
    val ledger = StackProject(
        id = "5C0FFEE0-0000-4000-8000-0000000DE771",
        name = "Ledger",
        items = listOf(StackProjectItem.AppStoreApp(FakeAccountIds.APP_STORE, "6479201102")),
        createdAt = clock.daysAgo(5.0),
        sortIndex = 1,
        color = StackProjectColor.PURPLE,
        icon = StackProjectIcon.Symbol("chart.bar.fill"),
    )
    return listOf(trailhead, ledger)
}

/** Invented services with invented setup keys. */
internal fun demoAuthenticatorAccounts(clock: FakeClock): List<AuthenticatorAccount> {
    fun account(index: Int, issuer: String, login: String, key: String, link: String?, daysAgo: Double) = AuthenticatorAccount(
        id = "fake-otp-$index",
        issuer = issuer,
        accountName = login,
        secret = key,
        sortOrder = index,
        linkedAccountId = link,
        createdAt = clock.daysAgo(daysAgo),
    )
    val dana = "dana@northwind.example"
    return listOf(
        account(0, "Northwind ID", dana, "HJ55HYRWBI6ST3VEG36PW7SEY425CF6E", FakeAccountIds.APP_STORE, 410.0),
        account(1, "Kestrel Console", dana, "XPPPUKKQ6SMIF4UVWEUF2T5J33CF7RAU", FakeAccountIds.GOOGLE_PLAY, 295.0),
        account(2, "Sparkhollow", "release-bot@trailhead.example", "MGFYZDPCJR5QH55BKD5JIGIXP52TURV5", FakeAccountIds.FIREBASE, 240.0),
        account(3, "Repovale", "northwind-dana", "YCYBBHMUHHPFP7R46A5L5TF4KL2MTALQ", null, 200.0),
        account(4, "Driftwood Deploy", "dana.whitfield", "DVIHF6EUVHKBELF3GF2WPSUI63VPHSFW", null, 120.0),
        account(5, "Basalt Cloud", "northwind-prod (admin)", "PUKQOKCKK5L4VRVWE4EKJ3YAX7C5NFJF", null, 45.0),
    )
}
