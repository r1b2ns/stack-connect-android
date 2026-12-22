@file:Suppress("ktlint:standard:max-line-length")

package one.zerosixteen.stackconnect.core.fakedata

import one.zerosixteen.stackconnect.core.model.GooglePlayCountryTargetingModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseModel
import one.zerosixteen.stackconnect.core.model.GooglePlayReleaseStatus
import one.zerosixteen.stackconnect.core.model.GooglePlayStoreListingModel
import one.zerosixteen.stackconnect.core.model.GooglePlayTrackModel

internal val playTrailhead = PlayAppSeed(
    packageName = "com.northwind.trailhead",
    name = "Trailhead",
    symbol = "mountain.2.fill",
    color = "2E7D5B",
    website = "https://trailhead.northwind.example",
    listings = listOf(
        GooglePlayStoreListingModel(
            language = "en-US",
            title = "Trailhead: Offline Hiking Maps",
            shortDescription = "Offline topo maps, route planning and GPS tracking for every trail.",
            fullDescription = "Trailhead is the hiking companion that keeps working when the signal doesn't.\n\n• Download topographic maps for whole regions\n• Plan routes with live elevation profiles\n• Track pace, splits and ascent with battery-friendly GPS\n• See trail conditions reported by the community\n• Wear OS companion with haptic turn alerts",
            video = "https://video.fakedata.example/trailhead-trailer",
        ),
        GooglePlayStoreListingModel(
            language = "pt-BR",
            title = "Trailhead: Mapas de Trilha",
            shortDescription = "Mapas topográficos offline, rotas e GPS para todas as trilhas.",
            fullDescription = "O Trailhead continua funcionando quando o sinal some.\n\n• Baixe mapas topográficos de regiões inteiras\n• Planeje rotas com perfil de elevação\n• Acompanhe ritmo e subida com GPS econômico",
            video = null,
        ),
        GooglePlayStoreListingModel(
            language = "de-DE",
            title = "Trailhead: Offline-Wanderkarten",
            shortDescription = "Topografische Offline-Karten, Tourenplanung und GPS-Tracking.",
            fullDescription = "Trailhead funktioniert auch ohne Netz.\n\n• Topografische Karten ganzer Regionen\n• Tourenplanung mit Höhenprofil\n• Akkuschonendes GPS-Tracking",
            video = null,
        ),
        GooglePlayStoreListingModel(
            language = "es-419",
            title = "Trailhead: Mapas de Senderismo",
            shortDescription = "Mapas topográficos sin conexión, rutas y GPS.",
            fullDescription = "Trailhead sigue funcionando cuando no hay señal: mapas topográficos, planificador de rutas y seguimiento GPS.",
            video = null,
        ),
        GooglePlayStoreListingModel(
            language = "ja-JP",
            title = "Trailhead：オフライン登山地図",
            shortDescription = "オフライン地形図、ルート計画、GPS記録。",
            fullDescription = "電波が届かない場所でも使える登山アプリ。地形図のダウンロード、標高グラフ付きのルート計画、GPS記録に対応。",
            video = null,
        ),
    ),
    tracks = listOf(
        GooglePlayTrackModel(
            track = "production",
            releases = listOf(
                GooglePlayReleaseModel(
                    name = "4.2.0 (4210)",
                    status = GooglePlayReleaseStatus.IN_PROGRESS,
                    versionCodes = listOf("4210"),
                    userFraction = 0.2,
                    releaseNotes = notes(
                        listOf(
                            Pair("en-US", "• Shade forecast along every route\n• Up to 2× faster offline map downloads\n• Fixed elevation profile glitches"),
                            Pair("pt-BR", "• Previsão de sombra ao longo da rota\n• Downloads de mapas até 2× mais rápidos"),
                            Pair("de-DE", "• Schattenprognose entlang der Route\n• Schnellere Offline-Downloads"),
                        ),
                    ),
                    inAppUpdatePriority = 2,
                    countryTargeting = null,
                ),
                GooglePlayReleaseModel(
                    name = "4.1.2 (4122)",
                    status = GooglePlayReleaseStatus.COMPLETED,
                    versionCodes = listOf("4122"),
                    userFraction = null,
                    releaseNotes = notes(
                        listOf(
                            Pair("en-US", "Bug fixes and stability improvements."),
                            Pair("pt-BR", "Correções de bugs e melhorias de estabilidade."),
                        ),
                    ),
                    inAppUpdatePriority = 0,
                    countryTargeting = null,
                ),
            ),
        ),
        GooglePlayTrackModel(
            track = "beta",
            releases = listOf(
                GooglePlayReleaseModel(
                    name = "4.3.0-beta2 (4302)",
                    status = GooglePlayReleaseStatus.COMPLETED,
                    versionCodes = listOf("4302"),
                    userFraction = null,
                    releaseNotes = notes(listOf(Pair("en-US", "Beta: low-power tracking mode and dark map style. Tell us how the battery holds up!"))),
                    inAppUpdatePriority = 1,
                    countryTargeting = null,
                ),
            ),
        ),
        GooglePlayTrackModel(
            track = "internal",
            releases = listOf(
                GooglePlayReleaseModel(
                    name = "4.3.0 (4305)",
                    status = GooglePlayReleaseStatus.DRAFT,
                    versionCodes = listOf("4305"),
                    userFraction = null,
                    releaseNotes = notes(listOf(Pair("en-US", "Internal build: offline search and the new trail cards."))),
                    inAppUpdatePriority = null,
                    countryTargeting = null,
                ),
                GooglePlayReleaseModel(
                    name = "4.3.0 (4303)",
                    status = GooglePlayReleaseStatus.COMPLETED,
                    versionCodes = listOf("4303"),
                    userFraction = null,
                    releaseNotes = notes(listOf(Pair("en-US", "Internal build: release candidate for 4.3.0."))),
                    inAppUpdatePriority = null,
                    countryTargeting = null,
                ),
            ),
        ),
    ),
    lifecycles = mapOf("4302" to "RELEASE_LIFECYCLE_STATE_IN_REVIEW"),
    unreleasedBundles = listOf("4306"),
    reviews = listOf(
        PlayReviewSeed(rating = 5, body = "Funciona perfeitamente offline. Fiz a travessia da Serra Fina sem sinal e o mapa não falhou nenhuma vez.", author = "Camila Ferreira", daysAgo = 0.2),
        PlayReviewSeed(rating = 4, body = "Great maps and the Wear OS app is handy. Battery use is a bit high during long hikes.", author = "Marcus Bell", daysAgo = 0.9, reply = "Thanks Marcus! A low-power tracking mode is in our beta right now — join from the Play Store listing to try it."),
        PlayReviewSeed(rating = 5, body = "Die beste Wander-App, die ich kenne. Höhenprofil und Zeitangaben stimmen sehr genau.", author = "Jonas Keller", daysAgo = 1.4),
        PlayReviewSeed(rating = 2, body = "La descarga de mapas grandes se detiene en mi Pixel 7. Tuve que reintentar varias veces.", author = "Lucía Romero", daysAgo = 2.1, reply = "¡Lo sentimos! La versión 4.2.0 reanuda las descargas grandes automáticamente. ¿Puedes actualizar y contarnos?"),
        PlayReviewSeed(rating = 5, body = "Planned a whole week in the Dolomites with it. Water sources and huts are spot on.", author = "Priyanka Das", daysAgo = 3.0),
        PlayReviewSeed(rating = 3, body = "Bom app, mas sinto falta de compartilhar rotas com quem usa iPhone.", author = "Rafael Souza", daysAgo = 4.2),
        PlayReviewSeed(rating = 1, body = "App crashes when I open a downloaded region on my Galaxy A54.", author = "Tom Hughes", daysAgo = 5.0, reply = "Sorry Tom — this crash is fixed in 4.2.0, which is rolling out now. Please update when it reaches you."),
        PlayReviewSeed(rating = 5, body = "Super appli, cartes très lisibles même en plein soleil.", author = "Élise Moreau", daysAgo = 6.1),
    ),
)

internal val playLedger = PlayAppSeed(
    packageName = "com.northwind.ledger",
    name = "Ledger Pocket",
    symbol = "chart.pie.fill",
    color = "3558C9",
    website = "https://ledger.northwind.example",
    listings = listOf(
        GooglePlayStoreListingModel(
            language = "en-US",
            title = "Ledger Pocket: Budget & Bills",
            shortDescription = "Envelope budgets, bill reminders and shared expenses in one place.",
            fullDescription = "Ledger Pocket turns your spending into a plan you can keep.\n\n• Envelope budgets that roll over\n• Bill calendar with reminders\n• Shared ledgers for trips and households\n• Import CSV statements from any bank",
            video = null,
        ),
        GooglePlayStoreListingModel(
            language = "pt-BR",
            title = "Ledger Pocket: Orçamento",
            shortDescription = "Orçamentos por envelope, lembretes de contas e despesas divididas.",
            fullDescription = "Transforme seus gastos em um plano possível de cumprir, com orçamentos por envelope e despesas compartilhadas.",
            video = null,
        ),
        GooglePlayStoreListingModel(
            language = "fr-FR",
            title = "Ledger Pocket : Budget",
            shortDescription = "Budgets par enveloppe, rappels de factures et dépenses partagées.",
            fullDescription = "Ledger Pocket transforme vos dépenses en un plan que vous pouvez tenir.",
            video = null,
        ),
    ),
    tracks = listOf(
        GooglePlayTrackModel(
            track = "production",
            releases = listOf(
                GooglePlayReleaseModel(
                    name = "2.8.1 (2811)",
                    status = GooglePlayReleaseStatus.COMPLETED,
                    versionCodes = listOf("2811"),
                    userFraction = null,
                    releaseNotes = notes(
                        listOf(
                            Pair("en-US", "• Multi-currency ledgers\n• Faster bank sync"),
                            Pair("pt-BR", "• Livros-caixa em várias moedas\n• Sincronização bancária mais rápida"),
                        ),
                    ),
                    inAppUpdatePriority = 2,
                    countryTargeting = null,
                ),
                GooglePlayReleaseModel(
                    name = "2.7.0 (2704)",
                    status = GooglePlayReleaseStatus.HALTED,
                    versionCodes = listOf("2704"),
                    userFraction = 0.1,
                    releaseNotes = notes(
                        listOf(
                            Pair("en-US", "• Settle up shared ledgers in one tap\n• Monthly report with category trends"),
                            Pair("pt-BR", "• Acerto de contas com um toque\n• Novo relatório mensal"),
                        ),
                    ),
                    inAppUpdatePriority = 1,
                    countryTargeting = null,
                ),
                GooglePlayReleaseModel(
                    name = "2.6.3 (2631)",
                    status = GooglePlayReleaseStatus.COMPLETED,
                    versionCodes = listOf("2631"),
                    userFraction = null,
                    releaseNotes = notes(listOf(Pair("en-US", "Sync status is clearer and CSV import supports more banks."))),
                    inAppUpdatePriority = 0,
                    countryTargeting = null,
                ),
            ),
        ),
        GooglePlayTrackModel(
            track = "alpha",
            releases = listOf(
                GooglePlayReleaseModel(
                    name = "2.8.0 (2801)",
                    status = GooglePlayReleaseStatus.COMPLETED,
                    versionCodes = listOf("2801"),
                    userFraction = null,
                    releaseNotes = notes(listOf(Pair("en-US", "Closed test: multi-currency ledgers."))),
                    inAppUpdatePriority = null,
                    countryTargeting = null,
                ),
            ),
        ),
        GooglePlayTrackModel(
            track = "internal",
            releases = listOf(
                GooglePlayReleaseModel(
                    name = "2.8.0 (2802)",
                    status = GooglePlayReleaseStatus.COMPLETED,
                    versionCodes = listOf("2802"),
                    userFraction = null,
                    releaseNotes = notes(listOf(Pair("en-US", "Internal: fixes rounding in converted totals."))),
                    inAppUpdatePriority = null,
                    countryTargeting = null,
                ),
            ),
        ),
    ),
    lifecycles = mapOf("2811" to "RELEASE_LIFECYCLE_STATE_APPROVED_NOT_PUBLISHED"),
    unreleasedBundles = listOf("2812"),
    reviews = listOf(
        PlayReviewSeed(rating = 5, body = "Finally an app that makes envelope budgeting easy. The rollover is genius.", author = "Hannah Price", daysAgo = 0.5),
        PlayReviewSeed(rating = 1, body = "Depois da atualização meus lançamentos sumiram! Já é a segunda vez.", author = "Patrícia Lima", daysAgo = 1.1, reply = "Oi Patrícia, seus dados estão seguros: pausamos a versão 2.7.0 enquanto corrigimos a sincronização. Puxe para atualizar na aba Lançamentos."),
        PlayReviewSeed(rating = 4, body = "Sehr übersichtlich. Ein Widget mit dem Restbudget wäre toll.", author = "Lena Hoffmann", daysAgo = 2.6),
        PlayReviewSeed(rating = 3, body = "CSV import didn't recognise my bank's date format.", author = "Kwame Mensah", daysAgo = 3.8),
        PlayReviewSeed(rating = 5, body = "On partage toutes les dépenses de la coloc avec, plus aucune dispute !", author = "Inès Laurent", daysAgo = 5.5),
    ),
)

internal val playMosaic = PlayAppSeed(
    packageName = "com.northwind.mosaic",
    name = "Mosaic Notes",
    symbol = "square.grid.2x2.fill",
    color = "8E44AD",
    website = "https://mosaic.northwind.example",
    listings = listOf(
        GooglePlayStoreListingModel(
            language = "en-US",
            title = "Mosaic Notes: Boards & Sketches",
            shortDescription = "Visual notes on infinite boards — sketch, link and outline your ideas.",
            fullDescription = "Mosaic Notes is a canvas for thinking. Pin notes, photos, links and sketches onto boards, connect ideas with arrows and switch to an outline whenever you need structure.\n\n• Infinite boards with smart alignment\n• Stylus sketching\n• Outline view\n• Shared boards with live cursors",
            video = "https://video.fakedata.example/mosaic-tour",
        ),
        GooglePlayStoreListingModel(
            language = "pt-BR",
            title = "Mosaic Notes: Quadros",
            shortDescription = "Notas visuais em quadros infinitos.",
            fullDescription = "Fixe notas, fotos, links e desenhos em quadros e conecte suas ideias.",
            video = null,
        ),
        GooglePlayStoreListingModel(
            language = "es-ES",
            title = "Mosaic Notes: Tableros",
            shortDescription = "Notas visuales en tableros infinitos.",
            fullDescription = "Notas, fotos, enlaces y bocetos conectados en tableros infinitos.",
            video = null,
        ),
        GooglePlayStoreListingModel(
            language = "hi-IN",
            title = "Mosaic Notes: बोर्ड और स्केच",
            shortDescription = "अनंत बोर्ड पर विज़ुअल नोट्स।",
            fullDescription = "नोट्स, फ़ोटो, लिंक और स्केच को बोर्ड पर जोड़ें और विचारों को जोड़ें।",
            video = null,
        ),
    ),
    tracks = listOf(
        GooglePlayTrackModel(
            track = "production",
            releases = listOf(
                GooglePlayReleaseModel(
                    name = "5.2.0 (5206)",
                    status = GooglePlayReleaseStatus.COMPLETED,
                    versionCodes = listOf("5206"),
                    userFraction = null,
                    releaseNotes = notes(listOf(Pair("en-US", "• Tags across boards\n• Handwriting search"))),
                    inAppUpdatePriority = 1,
                    countryTargeting = null,
                ),
                GooglePlayReleaseModel(
                    name = "5.1.0 (5106)",
                    status = GooglePlayReleaseStatus.COMPLETED,
                    versionCodes = listOf("5106"),
                    userFraction = null,
                    releaseNotes = notes(
                        listOf(
                            Pair("en-US", "• 24 new board templates\n• Link previews for videos and maps"),
                            Pair("es-ES", "• 24 plantillas nuevas\n• Vista previa de enlaces"),
                        ),
                    ),
                    inAppUpdatePriority = 0,
                    countryTargeting = null,
                ),
            ),
        ),
        GooglePlayTrackModel(
            track = "beta",
            releases = listOf(
                GooglePlayReleaseModel(
                    name = "5.2.0 (5201)",
                    status = GooglePlayReleaseStatus.DRAFT,
                    versionCodes = listOf("5201"),
                    userFraction = null,
                    releaseNotes = notes(listOf(Pair("en-US", "Open beta: tags across boards."))),
                    inAppUpdatePriority = null,
                    countryTargeting = null,
                ),
            ),
        ),
        GooglePlayTrackModel(
            track = "internal",
            releases = listOf(
                GooglePlayReleaseModel(
                    name = "5.2.0 (5202)",
                    status = GooglePlayReleaseStatus.COMPLETED,
                    versionCodes = listOf("5202"),
                    userFraction = null,
                    releaseNotes = notes(listOf(Pair("en-US", "Internal: tag browser and sync fixes."))),
                    inAppUpdatePriority = null,
                    countryTargeting = null,
                ),
            ),
        ),
    ),
    lifecycles = mapOf("5206" to "RELEASE_LIFECYCLE_STATE_NOT_APPROVED"),
    unreleasedBundles = listOf("5207"),
    reviews = listOf(
        PlayReviewSeed(rating = 5, body = "Best whiteboard app on Android, and the outline view is brilliant for studying.", author = "Aarav Sharma", daysAgo = 0.7, reply = "Thank you Aarav! Tags across boards are coming in 5.2."),
        PlayReviewSeed(rating = 4, body = "Uso com a caneta do meu tablet Samsung e funciona muito bem.", author = "Juliana Alves", daysAgo = 1.9),
        PlayReviewSeed(rating = 2, body = "Sync between my phone and tablet duplicates cards sometimes.", author = "Ben Carter", daysAgo = 3.3),
        PlayReviewSeed(rating = 5, body = "Ideal para preparar mis clases. Las plantillas son geniales.", author = "Marta Gil", daysAgo = 4.4),
        PlayReviewSeed(rating = 5, body = "Wunderbar für Workshops mit Kunden.", author = "Felix Braun", daysAgo = 6.3),
    ),
)

internal val playHarbor = PlayAppSeed(
    packageName = "com.northwind.harbor",
    name = "Harbor Transit",
    symbol = "tram.fill",
    color = "C0392B",
    website = "https://harbor.northwind.example",
    listings = listOf(
        GooglePlayStoreListingModel(
            language = "en-US",
            title = "Harbor Transit: Live Departures",
            shortDescription = "Real-time buses, trams and ferries with offline timetables.",
            fullDescription = "Harbor Transit shows live departures for buses, trams and ferries, plans door-to-door trips and keeps timetables offline for when you're underground.",
            video = null,
        ),
        GooglePlayStoreListingModel(
            language = "pt-PT",
            title = "Harbor Transit: Partidas",
            shortDescription = "Autocarros, elétricos e ferries em tempo real.",
            fullDescription = "Partidas em tempo real e horários offline.",
            video = null,
        ),
        GooglePlayStoreListingModel(
            language = "nl-NL",
            title = "Harbor Transit: Vertrektijden",
            shortDescription = "Live vertrektijden van bus, tram en veerboot.",
            fullDescription = "Live vertrektijden, reisplanner en offline dienstregelingen.",
            video = null,
        ),
    ),
    tracks = listOf(
        GooglePlayTrackModel(
            track = "production",
            releases = listOf(
                GooglePlayReleaseModel(
                    name = "1.9.0 (190)",
                    status = GooglePlayReleaseStatus.COMPLETED,
                    versionCodes = listOf("190"),
                    userFraction = null,
                    releaseNotes = notes(listOf(Pair("en-US", "• Ferry departures with live positions\n• Offline timetables for 12 more cities"))),
                    inAppUpdatePriority = 0,
                    countryTargeting = null,
                ),
            ),
        ),
        GooglePlayTrackModel(
            track = "city-partners",
            releases = listOf(
                GooglePlayReleaseModel(
                    name = "2.0.0 (200)",
                    status = GooglePlayReleaseStatus.COMPLETED,
                    versionCodes = listOf("200"),
                    userFraction = null,
                    releaseNotes = notes(listOf(Pair("en-US", "Partner preview: accessibility routing and step-free stations."))),
                    inAppUpdatePriority = null,
                    countryTargeting = GooglePlayCountryTargetingModel(countries = listOf("US", "CA"), includeRestOfWorld = false),
                ),
            ),
        ),
        GooglePlayTrackModel(
            track = "internal",
            releases = listOf(
                GooglePlayReleaseModel(
                    name = "2.0.0 (201)",
                    status = GooglePlayReleaseStatus.COMPLETED,
                    versionCodes = listOf("201"),
                    userFraction = null,
                    releaseNotes = notes(listOf(Pair("en-US", "Internal: new map renderer."))),
                    inAppUpdatePriority = null,
                    countryTargeting = null,
                ),
            ),
        ),
    ),
    lifecycles = mapOf("201" to "RELEASE_LIFECYCLE_STATE_NOT_SENT_FOR_REVIEW"),
    unreleasedBundles = listOf("202"),
    reviews = listOf(
        PlayReviewSeed(rating = 4, body = "Live ferry positions are great. Wish it had a home-screen widget.", author = "Sanne de Vries", daysAgo = 1.3),
        PlayReviewSeed(rating = 5, body = "Os horários offline salvam-me no metro todos os dias.", author = "Tiago Mendes", daysAgo = 2.8, reply = "Obrigado, Tiago! Boas viagens."),
        PlayReviewSeed(rating = 3, body = "Departures are sometimes a minute or two off.", author = "Oliver Grant", daysAgo = 5.2),
    ),
)
