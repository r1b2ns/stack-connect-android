package one.zerosixteen.stackconnect.core.fakedata

import one.zerosixteen.stackconnect.core.model.CodePipelineConclusion
import one.zerosixteen.stackconnect.core.model.CodePipelineJob
import one.zerosixteen.stackconnect.core.model.CodePipelineJobHold
import one.zerosixteen.stackconnect.core.model.CodePipelineRun
import one.zerosixteen.stackconnect.core.model.CodePipelineState
import one.zerosixteen.stackconnect.core.model.CodePipelineTrigger

// Amperia, a white label app built on Azure DevOps: one delivery running, one that reached TestFlight, one failed.

internal val amperiaSeed = amperia("6479201106", "Amperia", "com.northwind.amperia", "2E9E6B", "Charge your EV anywhere")
internal val amperiaQaSeed = amperia("6479201107", "Amperia QA", "com.northwind.amperia.qa", "7A8B99", "Amperia's QA build")
    .let {
        val delivered = AscTestFlightSeed("3.6.0", listOf(AMPERIA_READY_BUILD), "Charging history filters.", "Drivers", deliveredHoursAgo = 0.3)
        it.copy(testFlight = delivered)
    }

internal const val AMPERIA_REPOSITORY = "northwind/Mobile/amperia-ios"
internal const val AMPERIA_READY_BUILD = "2041"
private const val FAILED_JOB = "8102-job-sign"

private fun amperia(id: String, name: String, bundleId: String, color: String, subtitle: String) = AscAppSeed(
    id = id,
    name = name,
    bundleId = bundleId,
    sku = "NW-${name.uppercase().replace(' ', '-')}",
    symbol = "bolt.car.fill",
    color = color,
    primaryCategory = "TRAVEL",
    secondaryCategory = "NAVIGATION",
    hasIPad = false,
    versions = listOf(AscVersionSeed("IOS", "3.5.2", "READY_FOR_SALE", createdDaysAgo = 9.0, build = "2032", submittedDaysAgo = 8.0)),
    texts = listOf(
        "en-US" to AscText(
            name = name,
            subtitle = subtitle,
            description = "Find a charger, start a session and pay from your phone. Amperia shows live availability, prices " +
                "and charging speed for every station on the network.",
            keywords = "ev,charging,electric,car,charger",
            promotionalText = "Charging history now shows every session's cost.",
            whatsNew = "• Charging history\n• Faster station map",
        ),
    ),
    screenshotCaptions = listOf("Find a charger", "Start charging", "Pay in the app"),
    reviews = listOf(
        AscReviewSeed(
            rating = 5,
            title = "Works at every station",
            body = "Started a session in seconds and paid in the app.",
            nickname = "evdriver",
            territory = "USA",
            daysAgo = 2.0,
        ),
    ),
)

internal data class FakePipelines(
    val runs: List<CodePipelineRun>,
    val jobs: Map<String, List<CodePipelineJob>>,
    /** The end of the log of a failed job, by job id. */
    val excerpts: Map<String, String>,
)

internal fun amperiaPipelines(clock: FakeClock): FakePipelines {
    fun run(
        id: String,
        name: String,
        workflowId: String,
        branch: String,
        conclusion: CodePipelineConclusion?,
        hoursAgo: Double,
        duration: Double?,
        title: String,
        author: String,
    ) = CodePipelineRun(
        id = id,
        name = name,
        branch = branch,
        commitSha = fakeSha("delivery#$id"),
        state = if (duration == null) CodePipelineState.RUNNING else CodePipelineState.COMPLETED,
        conclusion = conclusion,
        rawStatus = conclusion?.raw ?: "inProgress",
        startedAt = clock.hoursAgo(hoursAgo),
        finishedAt = duration?.let { clock.hoursAgo(hoursAgo - it) },
        webUrl = "$AZURE_WEB/northwind/Mobile/_build/results?buildId=$id",
        workflowId = workflowId,
        title = title,
        author = author,
        runNumber = id,
        trigger = CodePipelineTrigger.PUSH,
    )

    val succeeded = CodePipelineConclusion.SUCCEEDED
    val live = run("8123", "Deploy QA", "31", "deploy/qa/3.6.1", null, 0.1, null, "Charging history filters", "Jordan Avery")
    val ready = run("8119", "Deploy QA", "31", "deploy/qa/3.6.0", succeeded, 0.7, 0.35, "Bump version to 3.6.0", "Jordan Avery")
    val failed = run(
        "8102",
        "Deploy Production",
        "32",
        "deploy/prod/3.5.3",
        CodePipelineConclusion.FAILED,
        2.2,
        0.15,
        "Retry failed card payments",
        "Mateus Rocha",
    )
    val jobs = mapOf(
        live.id to listOf(
            fakeJob("8123-job-build", live, "Build", clock.hoursAgo(0.1), clock.hoursAgo(0.06), succeeded, stage = "Build")
                .withSteps("Checkout", "Build Amperia QA"),
            fakeJob("8123-job-tests", live, "Run UI tests", clock.hoursAgo(0.06), null, null, stage = "Test")
                .withSteps("Boot simulator", "Run UI tests"),
            fakeJob("8123-job-upload", live, "Archive and upload to TestFlight", null, null, null, stage = "Deploy")
                .copy(hold = CodePipelineJobHold.PREVIOUS_STAGE, isPlaceholder = true),
        ),
        ready.id to listOf(
            fakeJob("8119-job-build", ready, "Build", clock.hoursAgo(0.7), clock.hoursAgo(0.5), succeeded, stage = "Deploy")
                .withSteps("Checkout", "Build Amperia QA"),
            fakeJob("8119-job-upload", ready, "Archive and upload to TestFlight", clock.hoursAgo(0.5), clock.hoursAgo(0.35), succeeded, "Deploy")
                .withSteps("Archive", "Upload to App Store Connect"),
        ),
        failed.id to listOf(
            fakeJob("8102-job-build", failed, "Build", clock.hoursAgo(2.2), clock.hoursAgo(2.12), succeeded, stage = "Deploy")
                .withSteps("Checkout", "Build Amperia"),
            fakeJob(FAILED_JOB, failed, "Sign and archive", clock.hoursAgo(2.12), clock.hoursAgo(2.05), CodePipelineConclusion.FAILED, "Deploy")
                .withSteps("Install certificates", "Archive", skipped = "Upload to App Store Connect"),
        ),
    )
    val excerpt =
        """
        ▸ Signing Amperia.app (in target 'Amperia' from project 'Amperia')
        error: No profile for team 'NW7Q2K9L4M' matching 'Amperia App Store' found
        ** ARCHIVE FAILED **
        ##[error]Process completed with exit code 65.
        """.trimIndent()
    return FakePipelines(listOf(live, ready, failed), jobs, mapOf(FAILED_JOB to excerpt))
}
