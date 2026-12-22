@file:Suppress("ktlint:standard:max-line-length")

package one.zerosixteen.stackconnect.core.fakedata

internal val ascPersonal = AscTeamSeed(
    issuerId = PERSONAL_ISSUER_ID,
    name = "Jordan Avery",
    teamId = "JA4X8P2R6T",
    apps = listOf(tideTables, haiku),
    people = listOf(
        AscPersonSeed(
            firstName = "Jordan",
            lastName = "Avery",
            email = "jordan.avery@mail.example",
            roles = listOf("ACCOUNT_HOLDER", "ADMIN"),
            provisioningAllowed = true,
        ),
        AscPersonSeed(
            firstName = "Riley",
            lastName = "Park",
            email = "riley.park@mail.example",
            roles = listOf("DEVELOPER"),
            provisioningAllowed = true,
        ),
    ),
    devices = listOf(
        AscDeviceSeed(name = "Jordan's iPhone 17 Pro", platform = "IOS", deviceClass = "IPHONE", model = "iPhone 17 Pro", addedDaysAgo = 52.0),
        AscDeviceSeed(name = "Jordan's iPad Air", platform = "IOS", deviceClass = "IPAD", model = "iPad Air 11-inch (M3)", addedDaysAgo = 260.0),
        AscDeviceSeed(name = "Riley's iPhone 14", platform = "IOS", deviceClass = "IPHONE", model = "iPhone 14", addedDaysAgo = 400.0),
    ),
    certificates = listOf(
        AscCertificateSeed(type = "DISTRIBUTION", owner = "Jordan Avery", expiresInDays = 96.0),
        AscCertificateSeed(type = "DEVELOPMENT", owner = "Jordan Avery", expiresInDays = 240.0),
    ),
)

private val tideTables get() = AscAppSeed(
    id = "6479301201",
    name = "Tide Tables",
    bundleId = "dev.javery.tidetables",
    sku = "JA-TIDES",
    symbol = "water.waves",
    color = "1565C0",
    primaryCategory = "WEATHER",
    secondaryCategory = "TRAVEL",
    versions = listOf(
        AscVersionSeed(platform = "IOS", version = "1.6.0", state = "READY_FOR_SALE", createdDaysAgo = 4.0, build = "160", phasedDay = 2, submittedDaysAgo = 3.0),
        AscVersionSeed(platform = "IOS", version = "1.5.2", state = "REPLACED_WITH_NEW_VERSION", createdDaysAgo = 38.0, build = "152", submittedDaysAgo = 36.0),
    ),
    texts = listOf(
        Pair(
            "en-US",
            AscText(
                name = "Tide Tables",
                subtitle = "Tides, swell & moon phases",
                description = "Accurate tide predictions for 4,000 coastal stations, with swell, wind and moon phases in one glanceable chart. Widgets for your Home Screen and Lock Screen.",
                keywords = "tides,surf,fishing,swell,moon,beach,sailing",
                promotionalText = "Lock Screen widgets now show the next high tide.",
                whatsNew = "• Lock Screen widget with next high and low tide\n• Swell direction arrows",
            ),
        ),
        Pair(
            "pt-BR",
            AscText(
                name = "Tábua de Marés",
                subtitle = "Marés, ondulação e lua",
                description = "Previsão de marés para 4.000 estações costeiras, com ondulação, vento e fases da lua.",
                keywords = "maré,surf,pesca,ondas,lua,praia",
                promotionalText = "Widget na Tela Bloqueada com a próxima maré alta.",
                whatsNew = "• Widget na Tela Bloqueada\n• Direção da ondulação",
            ),
        ),
    ),
    screenshotCaptions = listOf("Tides at a glance", "Plan your session", "Widgets everywhere"),
    reviews = listOf(
        AscReviewSeed(rating = 5, title = "Every surfer needs this", body = "The swell + tide chart is exactly what I check before paddling out.", nickname = "dawnpatrol", territory = "AUS", daysAgo = 0.6),
        AscReviewSeed(rating = 5, title = "Perfeito para pescar", body = "Uso toda semana para planejar a pescaria. Muito preciso.", nickname = "pescador_sc", territory = "BRA", daysAgo = 3.0, reply = "Valeu! Boas pescarias!"),
        AscReviewSeed(rating = 4, title = "Great widgets", body = "Would love tide alerts as notifications.", nickname = "kayak_kate", territory = "USA", daysAgo = 7.0),
        AscReviewSeed(rating = 2, title = "Missing my harbour", body = "My local station isn't listed yet.", nickname = "harbour_master", territory = "IRL", daysAgo = 12.0, reply = "Thanks! Send the station name to tides@mail.example and we'll add it in the next update."),
    ),
    storefrontRatings = mapOf("us" to Pair(4.8, 640), "au" to Pair(4.9, 512), "br" to Pair(4.8, 230)),
)

private val haiku get() = AscAppSeed(
    id = "6479301202",
    name = "Pocket Haiku",
    bundleId = "dev.javery.haiku",
    sku = "JA-HAIKU",
    symbol = "leaf.fill",
    color = "6D8B3A",
    primaryCategory = "BOOKS",
    secondaryCategory = "LIFESTYLE",
    hasIPad = false,
    versions = listOf(
        AscVersionSeed(platform = "IOS", version = "2.0.1", state = "READY_FOR_SALE", createdDaysAgo = 15.0, build = "201", submittedDaysAgo = 13.0),
        AscVersionSeed(platform = "IOS", version = "2.0.0", state = "REPLACED_WITH_NEW_VERSION", createdDaysAgo = 31.0, build = "200", submittedDaysAgo = 29.0),
    ),
    texts = listOf(
        Pair(
            "en-US",
            AscText(
                name = "Pocket Haiku",
                subtitle = "A daily poem, three lines long",
                description = "One haiku every morning, a gentle writing prompt every evening. Keep a private journal of your own poems and share the ones you love as beautiful cards.",
                keywords = "haiku,poetry,journal,writing,mindfulness,daily",
                promotionalText = "Autumn prompts are here.",
                whatsNew = "• Autumn prompt collection\n• Share cards in new paper textures",
            ),
        ),
    ),
    screenshotCaptions = listOf("A poem every morning", "Write your own"),
    reviews = listOf(
        AscReviewSeed(rating = 5, title = "Tiny moment of calm", body = "I read the morning haiku before checking email. Lovely ritual.", nickname = "quiet_reader", territory = "USA", daysAgo = 2.0),
        AscReviewSeed(rating = 5, title = "美しいアプリ", body = "毎朝の俳句が楽しみです。", nickname = "hana_k", territory = "JPN", daysAgo = 9.0),
        AscReviewSeed(rating = 4, title = "Sweet app", body = "Would love a widget with today's haiku.", nickname = "leafy", territory = "GBR", daysAgo = 20.0),
    ),
    storefrontRatings = mapOf("us" to Pair(4.9, 310), "jp" to Pair(4.8, 120)),
)
