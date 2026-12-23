package one.zerosixteen.stackconnect.feature.gallery

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import one.zerosixteen.stackconnect.core.designsystem.component.GuideAction
import one.zerosixteen.stackconnect.core.designsystem.component.GuideBlock
import one.zerosixteen.stackconnect.core.designsystem.component.GuideStep
import one.zerosixteen.stackconnect.core.designsystem.component.StackBulletRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackDoneState
import one.zerosixteen.stackconnect.core.designsystem.component.StackEmptyState
import one.zerosixteen.stackconnect.core.designsystem.component.StackErrorState
import one.zerosixteen.stackconnect.core.designsystem.component.StackFlowActions
import one.zerosixteen.stackconnect.core.designsystem.component.StackGuide
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNoData
import one.zerosixteen.stackconnect.core.designsystem.component.StackOfflineBanner
import one.zerosixteen.stackconnect.core.designsystem.component.StackPageDots
import one.zerosixteen.stackconnect.core.designsystem.component.StackPermissionRequest
import one.zerosixteen.stackconnect.core.designsystem.component.StackScaffold
import one.zerosixteen.stackconnect.core.designsystem.component.StackSkeletonRows
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepHeader
import one.zerosixteen.stackconnect.core.designsystem.component.StackStepProgress
import one.zerosixteen.stackconnect.core.designsystem.component.StackTopAppBar
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons

internal val stateSamples = listOf(
    Sample("Empty", StackIcons.Inbox, isWholeScreen = true) {
        Whole {
            StackEmptyState(
                "No accounts",
                message = "Connect one to see its apps.",
                icon = StackIcons.Inbox,
                actionText = "Add account",
                onAction = {},
            )
        }
    },
    Sample("Error", StackIcons.Error, isWholeScreen = true) {
        Whole { StackErrorState("The server did not answer.", onRetry = {}, onShare = {}) }
    },
    Sample("Loading", StackIcons.HourglassEmpty, isWholeScreen = true) { Whole { StackLoading() } },
    Sample("Permission", StackIcons.Lock, isWholeScreen = true) {
        Whole {
            StackPermissionRequest(
                "You cannot see users",
                "An admin of Northwind Labs can give your key the Admin role.",
                "Ask an admin",
                {},
                secondaryText = "Not now",
                onSecondary = {},
            )
        }
    },
    Sample("Done", StackIcons.CheckCircle, isWholeScreen = true) {
        Whole { StackDoneState("Review sent", "The author gets a notification.", "Done", {}) }
    },
    Sample("Small states", StackIcons.Info) { SmallStates() },
    Sample("Steps", StackIcons.Check) { StepSamples() },
)

@Composable
private fun Whole(content: @Composable () -> Unit) {
    StackScaffold(topBar = { StackTopAppBar("Accounts", scrollBehavior = it) }) { padding ->
        Box(Modifier.padding(padding)) { content() }
    }
}

@Composable
private fun SmallStates() {
    StackOfflineBanner(isOffline = true)
    StackSkeletonRows(count = 3)
    Inset {
        StackInlineError("The last sync failed.", onRetry = {}, onShare = {})
        StackNoData()
    }
}

@Composable
private fun StepSamples() {
    StackStepProgress(2, 5, "Step 2 of 5")
    Inset {
        StackStepHeader("Connect your first account", eyebrow = "Step 2", message = "Your keys stay on this device.")
        StackBulletRow("Alerts when a review changes")
        StackBulletRow("Every build in one place")
        StackGuide(
            listOf(
                GuideBlock(
                    "In the console",
                    StackIcons.Language,
                    listOf(
                        GuideStep(
                            "Open Users and access",
                            action = GuideAction("Open", isExternal = true) {
                            },
                        ),
                        GuideStep("Create a key", "With the Admin role"),
                    ),
                ),
            ),
        )
    }
    StackFlowActions("Continue", {}, secondaryText = "Not now", onSecondary = {}, accessory = { StackPageDots(1, 4) })
}
