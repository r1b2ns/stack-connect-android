package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.RemoteConfigAuthor
import io.github.r1b2ns.stackcore.RemoteConfigConditionInfo
import io.github.r1b2ns.stackcore.RemoteConfigGroupInfo
import io.github.r1b2ns.stackcore.RemoteConfigOrigin
import io.github.r1b2ns.stackcore.RemoteConfigParameterInfo
import io.github.r1b2ns.stackcore.RemoteConfigTagColor
import io.github.r1b2ns.stackcore.RemoteConfigTemplateInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueContent
import io.github.r1b2ns.stackcore.RemoteConfigValueInfo
import io.github.r1b2ns.stackcore.RemoteConfigValueType
import io.github.r1b2ns.stackcore.RemoteConfigVariantInfo
import io.github.r1b2ns.stackcore.RemoteConfigVersionInfo
import one.zerosixteen.stackconnect.core.fakedata.FakeClock

// The Remote Config of the demo: a history with every kind of version (console, service account, forced, rollback,
// expired, a field newer than the app) and every kind of change between two of them.

private val mateus = RemoteConfigAuthor.Person("Mateus Rocha", "mateus.rocha@northwind.example")
private val priya = RemoteConfigAuthor.Person("Priya Raman", "priya.raman@northwind.example")
private val releaseBot = RemoteConfigAuthor.ServiceAccount("release-bot@trailhead-prod-4f2a1.iam.gserviceaccount.com")

private fun version(
    number: Int,
    time: String,
    author: RemoteConfigAuthor,
    origin: RemoteConfigOrigin = RemoteConfigOrigin.Console,
    note: String? = null,
) = RemoteConfigVersionInfo(
    number = number.toString(),
    updateTime = time,
    author = author,
    origin = origin,
    isForced = false,
    isRollback = false,
    rollbackSource = null,
    note = note,
    isLegacy = false,
    isFirst = false,
)

private fun condition(name: String, expression: String, color: RemoteConfigTagColor) =
    RemoteConfigConditionInfo(name, expression, color, description = null)

private fun value(text: String) = RemoteConfigValueInfo(RemoteConfigValueContent.Text(text))

private fun parameter(
    name: String,
    value: String,
    type: RemoteConfigValueType = RemoteConfigValueType.Text,
    description: String? = null,
    group: String? = null,
    values: Map<String, String> = emptyMap(),
) = RemoteConfigParameterInfo(name, group, value(value), values.mapValues { value(it.value) }, description, type)

private fun RemoteConfigTemplateInfo.change(name: String, change: (RemoteConfigParameterInfo) -> RemoteConfigParameterInfo) =
    copy(parameters = parameters.map { if (it.name == name) change(it) else it })

/** Newest first. */
internal fun trailheadHistory(clock: FakeClock): List<FakeConfigVersion> {
    val first = trailheadTemplate
    val styled = first
        .change("map_style_config") { it.copy(defaultValue = value(PRETTY_STYLE)) }
        .change("max_offline_regions") { it.copy(conditionalValues = mapOf("Premium" to RemoteConfigValueInfo(offlineExperiment))) }
    val monthly = styled.change("paywall_variant") { it.copy(defaultValue = value("monthly_first")) }
    val premium = styled
        .change("max_offline_regions") { it.copy(defaultValue = value("8"), conditionalValues = mapOf("Premium" to value("50"))) }
        .change("low_power_mode_enabled") { it.copy(defaultValue = RemoteConfigValueInfo(RemoteConfigValueContent.InAppDefault)) }
        .let { template ->
            val expression = "app.userProperty['plan'].exactlyMatches(['premium', 'family'])"
            template.copy(conditions = template.conditions.map { if (it.name == "Premium") it.copy(expression = expression) else it })
        }
    return listOf(
        FakeConfigVersion(
            version(47, clock.hoursAgo(2.0).iso, mateus, note = "Enable the shade forecast for iOS"),
            shadeForecast(premium),
        ),
        FakeConfigVersion(version(46, clock.hoursAgo(3.0).iso, releaseBot, RemoteConfigOrigin.RestApi), premium),
        FakeConfigVersion(
            version(45, clock.daysAgo(2.0).iso, priya, note = "Back to the previous paywall")
                .copy(isRollback = true, rollbackSource = "43"),
            styled,
        ),
        FakeConfigVersion(
            version(44, clock.hoursAgo(49.0).iso, priya, note = "Monthly paywall first").copy(isForced = true),
            monthly,
        ),
        FakeConfigVersion(version(43, clock.daysAgo(7.0).iso, mateus, note = "Map style and limits"), styled),
        FakeConfigVersion(version(42, clock.daysAgo(12.0).iso, priya, note = "Republish"), first),
        FakeConfigVersion(version(41, clock.daysAgo(88.0).iso, releaseBot, RemoteConfigOrigin.AdminSdk), first),
    )
}

private fun shadeForecast(template: RemoteConfigTemplateInfo): RemoteConfigTemplateInfo {
    val brazil = template.conditions.first { it.name == "Brazil" }
    val reordered = (template.conditions - brazil).toMutableList().apply { add(2, brazil) }
    return template
        .copy(conditions = reordered)
        .change("shade_forecast_enabled") {
            it.copy(conditionalValues = mapOf("Beta testers" to value("true"), "iOS users" to value("true")))
        }.change("min_supported_version") { it.copy(defaultValue = value("4.2.0"), description = "Older versions must update") }
        .change("map_style_config") { it.copy(defaultValue = value(SHADE_STYLE)) }
        .change("gps_interval_seconds") { it.copy(group = "Tracking") }
        .let { changed ->
            val engine =
                parameter("offline_maps_v2_enabled", "false", RemoteConfigValueType.Boolean, "New offline maps engine", group = "Maps")
            changed.copy(parameters = changed.parameters.filterNot { it.name == "legacy_banner_text" } + engine)
        }
}

private val offlineExperiment = RemoteConfigValueContent.Experiment(
    experimentId = "offline-limit",
    variants = listOf(
        RemoteConfigVariantInfo("baseline", value = null, noChange = true),
        RemoteConfigVariantInfo("fifty", value = "50", noChange = null),
    ),
    exposurePercent = 20.0,
    json = """{"experimentId":"offline-limit","exposurePercent":20,""" +
        """"variantValue":[{"variantId":"baseline","noChange":true},{"variantId":"fifty","value":"50"}]}""",
)

private const val STYLE = """{"darkMode":"auto","contourInterval":20,"hillshade":true,"layers":["trails","water"],"maxZoom":16}"""
private const val PRETTY_STYLE = "{\n  \"contourInterval\": 20,\n  \"darkMode\": \"auto\",\n  \"hillshade\": true,\n" +
    "  \"layers\": [\"trails\", \"water\"],\n  \"maxZoom\": 16\n}"
private const val SHADE_STYLE = """{"contourInterval":10,"darkMode":"auto","hillshade":true,""" +
    """"layers":["trails","water","shade"],"maxZoom":18,"shadeOpacity":0.6}"""

private val trailheadTemplate = RemoteConfigTemplateInfo(
    conditions = listOf(
        condition("iOS users", "device.os == 'ios'", RemoteConfigTagColor.Blue),
        condition("Brazil", "device.country in ['BR']", RemoteConfigTagColor.Green),
        condition("Beta testers", "app.userProperty['beta_tester'].exactlyMatches(['true'])", RemoteConfigTagColor.Purple),
        condition("Premium", "app.userProperty['plan'].exactlyMatches(['premium'])", RemoteConfigTagColor.DeepOrange),
    ),
    parameters = listOf(
        parameter(
            "welcome_message",
            "Find your next trail",
            description = "Headline on the Explore tab",
            values = mapOf("Brazil" to "Encontre sua próxima trilha", "Beta testers" to "Try the new trails first"),
        ),
        parameter(
            "shade_forecast_enabled",
            "false",
            RemoteConfigValueType.Boolean,
            "Shows the shade forecast layer on routes",
            values = mapOf("Beta testers" to "true"),
        ),
        parameter("min_supported_version", "4.0.0", description = "Older versions are asked to update"),
        parameter(
            "paywall_variant",
            "annual_first",
            description = "Order of plans on the paywall (A/B test)",
            values = mapOf("Brazil" to "monthly_first"),
        ),
        parameter(
            "gps_interval_seconds",
            "5",
            RemoteConfigValueType.Number,
            "Sampling interval while tracking",
            values = mapOf("Beta testers" to "10"),
        ),
        parameter("legacy_banner_text", "Winter sale"),
        parameter(
            "max_offline_regions",
            "5",
            RemoteConfigValueType.Number,
            "Regions a user can keep offline",
            group = "Maps",
            values = mapOf("Premium" to "50"),
        ),
        parameter("map_style_config", STYLE, RemoteConfigValueType.Json, "Default map style", group = "Maps"),
        parameter(
            "low_power_mode_enabled",
            "false",
            RemoteConfigValueType.Boolean,
            "Battery-saving tracking (beta)",
            group = "Tracking",
            values = mapOf("Beta testers" to "true"),
        ),
    ),
    groups = listOf(
        RemoteConfigGroupInfo("Maps", "Offline maps and rendering"),
        RemoteConfigGroupInfo("Tracking", "Live GPS tracking"),
    ),
    version = null,
)

/** Newest first. The oldest is listed but its content is gone. */
internal fun mosaicHistory(clock: FakeClock): List<FakeConfigVersion> {
    val template = mosaicTemplate
    // A field added to the API after this version of the app.
    val preview = template.change("tags_enabled") { it.copy(extraJson = """{"releaseStage":"PREVIEW"}""") }
    val rollout = template
        .copy(conditions = template.conditions + condition("10% rollout", "percent <= 10", RemoteConfigTagColor.Orange))
        .change("tags_enabled") { it.copy(conditionalValues = mapOf("10% rollout" to value("true"))) }
    val tool = RemoteConfigAuthor.Person(name = null, email = priya.email)
    return listOf(
        FakeConfigVersion(
            version(112, clock.hoursAgo(53.0).iso, priya, RemoteConfigOrigin.RestApi, "Roll out tags to 10%"),
            rollout,
        ),
        FakeConfigVersion(version(111, clock.daysAgo(9.0).iso, tool, RemoteConfigOrigin.Other("TERRAFORM")), preview),
        FakeConfigVersion(version(110, clock.daysAgo(30.0).iso, priya, note = "Catalog 2026.11"), template),
        FakeConfigVersion(version(109, clock.daysAgo(89.0).iso, priya, note = "Catalog 2026.09"), template = null),
    )
}

private val mosaicTemplate = RemoteConfigTemplateInfo(
    conditions = listOf(
        condition("Android", "device.os == 'android'", RemoteConfigTagColor.Green),
        condition("Vision Pro", "app.id == '1:719305846211:ios:6d2b8e4a1c9f7e33'", RemoteConfigTagColor.Indigo),
    ),
    parameters = listOf(
        parameter("templates_catalog_version", "2026.11", description = "Board templates catalog to download"),
        parameter("tags_enabled", "false", RemoteConfigValueType.Boolean, "Tags across boards"),
        parameter(
            "max_board_collaborators",
            "10",
            RemoteConfigValueType.Number,
            "Live collaborators per board",
            values = mapOf("Vision Pro" to "6"),
        ),
        parameter(
            "onboarding_steps",
            """["canvas","pencil","outline","share"]""",
            RemoteConfigValueType.Json,
            "Order of onboarding cards",
            values = mapOf("Android" to """["canvas","stylus","outline","share"]"""),
        ),
    ),
    groups = emptyList(),
    version = null,
)
