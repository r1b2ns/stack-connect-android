package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.BetaAppLocalizationInfo
import io.github.r1b2ns.stackcore.BetaAppReviewDetailInfo
import io.github.r1b2ns.stackcore.BetaBuildLocalizationInfo
import io.github.r1b2ns.stackcore.BetaGroupInfo
import io.github.r1b2ns.stackcore.BetaTesterInfo
import one.zerosixteen.stackconnect.core.fakedata.AscAppSeed
import one.zerosixteen.stackconnect.core.fakedata.AscCatalog
import one.zerosixteen.stackconnect.core.fakedata.AscTestFlightSeed
import one.zerosixteen.stackconnect.core.fakedata.slug

internal class FakeTester(val first: String, val last: String, val email: String)

internal val externalTesters = listOf(
    FakeTester("Maya", "Lindqvist", "maya.lindqvist@mail.example"),
    FakeTester("Diego", "Santos", "diego.santos@mail.example"),
    FakeTester("Chloé", "Martin", "chloe.martin@mail.example"),
    FakeTester("Kenji", "Watanabe", "kenji.watanabe@mail.example"),
    FakeTester("Amara", "Okafor", "amara.okafor@mail.example"),
    FakeTester("Felix", "Wagner", "felix.wagner@mail.example"),
    FakeTester("Isabela", "Costa", "isabela.costa@mail.example"),
    FakeTester("Theo", "Novak", "theo.novak@mail.example"),
    FakeTester("Grace", "Kim", "grace.kim@mail.example"),
    FakeTester("Ravi", "Menon", "ravi.menon@mail.example"),
)

/** Who sent the feedback number [index] of an app. The stored feedback of the seed names the same person. */
internal fun feedbackTester(index: Int, appName: String): FakeTester =
    externalTesters[(index * 3 + appName.length) % externalTesters.size]

private val testerStates =
    listOf("INSTALLED", "INSTALLED", "ACCEPTED", "INVITED", "INSTALLED", "ACCEPTED", "INSTALLED", "INVITED", "INSTALLED", "ACCEPTED")

internal fun publicLink(code: String) = "https://testflight.fakedata.example/join/$code"

/** An internal group for every app; the apps in beta also have external testers and a group for the press. */
internal fun AscState.addTestFlight(catalog: AscCatalog, app: AscAppSeed) {
    addInternalGroup(catalog, app)
    app.testFlight?.let { addExternalTesting(catalog, app, it) }
}

private fun AscState.addInternalGroup(catalog: AscCatalog, app: AscAppSeed) {
    val id = "group-${slug(app.name)}-internal"
    betaGroups.append(
        app.id,
        BetaGroupInfo(
            id = id,
            appId = app.id,
            name = "${teamName.substringBefore(' ')} QA",
            createdDate = clock.daysAgo(300.0).iso,
            isInternalGroup = true,
            hasAccessToAllBuilds = true,
            publicLinkEnabled = false,
            publicLink = null,
            feedbackEnabled = true,
        ),
    )
    groupTesters[id] = catalog.team.people.filter { it.isTester && !it.isPending }.mapIndexed { index, person ->
        BetaTesterInfo(
            id = "tester-${slug(teamName)}-$index-${slug(app.name)}",
            firstName = person.firstName,
            lastName = person.lastName,
            email = person.email,
            inviteType = "EMAIL",
            state = if (index % 3 == 0) "ACCEPTED" else "INSTALLED",
        )
    }
    groupBuildIds[id] = builds.of(app.id).filter { it.expired != true && it.processingState == "VALID" }.map { it.id }
}

private fun AscState.addExternalTesting(catalog: AscCatalog, app: AscAppSeed, seed: AscTestFlightSeed) {
    val slug = slug(app.name)
    val beta = builds.of(app.id).filter { it.marketingVersion == seed.version && it.version in seed.builds }
    beta.forEach { build ->
        buildLocalizations[build.id] = listOf(BetaBuildLocalizationInfo("bbl-${build.id}", "en-US", seed.whatToTest))
    }
    val approved = beta.filter { it.betaReviewState == "APPROVED" }.map { it.id }
    val external = BetaGroupInfo(
        id = "group-$slug-external",
        appId = app.id,
        name = seed.externalGroupName,
        createdDate = clock.daysAgo(190.0).iso,
        isInternalGroup = false,
        hasAccessToAllBuilds = false,
        publicLinkEnabled = true,
        publicLink = publicLink(slug.take(4) + app.id.takeLast(4)),
        feedbackEnabled = true,
    )
    val partners = external.copy(
        id = "group-$slug-partners",
        name = "Press & Partners",
        createdDate = clock.daysAgo(95.0).iso,
        publicLinkEnabled = false,
        publicLink = null,
        feedbackEnabled = false,
    )
    betaGroups.append(app.id, external, partners)
    groupTesters[external.id] = externalTesters.mapIndexed { index, person ->
        person.record("tester-$slug-ext-$index", if (index % 3 == 0) "PUBLIC_LINK" else "EMAIL", testerStates[index])
    }
    groupTesters[partners.id] = externalTesters.takeLast(3).mapIndexed { index, person ->
        person.record("tester-$slug-press-$index", "EMAIL", if (index == 0) "INVITED" else "ACCEPTED")
    }
    groupBuildIds[external.id] = approved
    groupBuildIds[partners.id] = approved.takeLast(1)
    addBetaTexts(catalog, app, seed)
}

private fun FakeTester.record(id: String, inviteType: String, state: String) = BetaTesterInfo(id, first, last, email, inviteType, state)

private fun AscState.addBetaTexts(catalog: AscCatalog, app: AscAppSeed, seed: AscTestFlightSeed) {
    val slug = slug(app.name)
    val owner = catalog.team.people.firstOrNull()
    betaAppLocalizations[app.id] = listOf(
        BetaAppLocalizationInfo(
            id = "bal-$slug-en",
            locale = "en-US",
            feedbackEmail = "beta@$slug.northwind.example",
            description = "Thanks for testing ${app.name}! Builds land here a few days before they reach the App Store. " +
                "Shake the device or take a screenshot to send feedback.",
        ),
    )
    betaReviewDetails[app.id] = BetaAppReviewDetailInfo(
        id = "bard-$slug",
        contactFirstName = owner?.firstName,
        contactLastName = owner?.lastName,
        contactEmail = "beta-review@northwind.example",
        contactPhone = CONTACT_PHONE,
        demoAccountName = "beta@$slug.example",
        demoAccountPassword = "Beta-2026!",
        isDemoAccountRequired = true,
        notes = "The beta adds ${seed.whatToTest.substringBefore(':')}. Use the demo account to skip onboarding.",
    )
}
