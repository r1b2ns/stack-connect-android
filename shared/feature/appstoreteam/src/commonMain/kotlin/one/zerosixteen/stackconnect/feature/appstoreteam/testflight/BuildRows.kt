package one.zerosixteen.stackconnect.feature.appstoreteam.testflight

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.appstoreui.asDateTime
import one.zerosixteen.stackconnect.core.catalog.Platforms
import one.zerosixteen.stackconnect.core.catalog.StatusLabel
import one.zerosixteen.stackconnect.core.catalog.label
import one.zerosixteen.stackconnect.core.catalog.tone
import one.zerosixteen.stackconnect.core.designsystem.component.RowAction
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackAction
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackListRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackStatusLine
import one.zerosixteen.stackconnect.core.designsystem.icon.StackIcon
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.colors
import one.zerosixteen.stackconnect.core.model.BetaGroupModel
import one.zerosixteen.stackconnect.core.model.BuildModel
import one.zerosixteen.stackconnect.core.model.displayVersion
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.expire
import one.zerosixteen.stackconnect.core.resources.expire_build
import one.zerosixteen.stackconnect.core.resources.expire_build_testers_will_no_longer_be
import one.zerosixteen.stackconnect.core.resources.remove
import one.zerosixteen.stackconnect.core.resources.submit_for_review
import one.zerosixteen.stackconnect.feature.appstoreteam.common.ActionRow
import one.zerosixteen.stackconnect.feature.appstoreteam.users.remove
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

/** What can be done with a build from a row. */
internal class BuildActions(
    val onOpen: (BuildModel) -> Unit = {},
    val onExpire: (BuildModel) -> Unit = {},
    val onSubmit: (BuildModel) -> Unit = {},
    val onRemove: (BuildModel) -> Unit = {},
)

/** What the account and the state of a build allow. */
@Immutable
internal data class BuildRights(val canExpire: Boolean = false, val canSubmit: Boolean = false, val canRemove: Boolean = false)

@Composable
internal fun BuildItem(
    build: BuildModel,
    position: RowPosition,
    rights: BuildRights,
    actions: BuildActions,
    label: StatusLabel = build.label,
    title: String = build.displayVersion,
    showsPlatform: Boolean = false,
    isBusy: Boolean = false,
    isSelected: Boolean? = null,
) {
    val submit = StackAction(stringResource(Res.string.submit_for_review), StackIcons.Send) { actions.onSubmit(build) }
    val expire = StackAction(stringResource(Res.string.expire), StackIcons.Block, isDestructive = true) { actions.onExpire(build) }
    val remove = StackAction(stringResource(Res.string.remove), StackIcons.Delete, isDestructive = true) { actions.onRemove(build) }
    val menu = listOfNotNull(
        submit.takeIf { rights.canSubmit },
        remove.takeIf { rights.canRemove },
        expire.takeIf { rights.canExpire && !build.isExpired },
    )
    ActionRow(
        actions = if (isBusy) emptyList() else menu,
        swipe = if (rights.canRemove) remove else expire,
        action = RowAction.Click(isSelected) { actions.onOpen(build) },
        position = position,
        name = title,
        isBusy = isBusy,
        supporting = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                StatusLabelLine(label)
                val platform = Platforms.name(build.platform).asString().takeIf { showsPlatform }
                val facts = listOfNotNull(platform, build.uploadedDate?.asDateTime())
                if (facts.isNotEmpty()) Text(facts.joinToString(" · "))
            }
        },
    ) { Text(title, maxLines = 1, overflow = TextOverflow.MiddleEllipsis) }
}

/** The state of something under its name. */
@Composable
internal fun StatusLabelLine(
    label: StatusLabel,
    detail: String? = null,
) = StackStatusLine(label.text.asString(), label.tone, detail = detail)

/** @param message what the question says instead of the short text of the lists */
@Composable
internal fun ExpiryDialog(viewModel: ExpiringViewModel, message: String? = null) {
    val expiry by viewModel.expiry.collectAsStateWithLifecycle()
    expiry.prompt?.let { ExpireDialog(it, viewModel::confirmExpiry, viewModel::closeExpiry, message) }
}

@Composable
internal fun ExpireDialog(build: BuildModel, onConfirm: () -> Unit, onClose: () -> Unit, message: String? = null) = StackConfirmDialog(
    title = stringResource(Res.string.expire_build),
    message = message ?: stringResource(Res.string.expire_build_testers_will_no_longer_be, build.displayVersion),
    confirmText = stringResource(Res.string.expire),
    onConfirm = onConfirm,
    onDismiss = onClose,
    isDestructive = true,
)

/** A row that opens another screen of TestFlight. */
@Composable
internal fun PlaceRow(
    title: String,
    icon: DrawableResource,
    position: RowPosition,
    onClick: () -> Unit,
    value: String? = null,
    warning: String? = null,
) = StackListRow(
    title,
    subtitle = warning,
    value = value,
    leading = { StackIcon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
    trailing = if (warning == null) {
        null
    } else {
        { StackIcon(StackIcons.WarningFilled, contentDescription = null, tint = StatusTone.WARNING.colors.color) }
    },
    onClick = onClick,
    position = position,
)

internal val previewBuilds = listOf(
    BuildModel(
        "b1",
        "1240",
        "3.1.0",
        "VALID",
        Instant.parse("2026-01-09T10:00:00Z"),
        platform = "IOS",
        externalBuildState = "IN_BETA_TESTING",
    ),
    BuildModel(
        "b2",
        "1236",
        "3.1.0",
        "VALID",
        Instant.parse("2026-01-07T10:00:00Z"),
        platform = "IOS",
        externalBuildState = "READY_FOR_BETA_SUBMISSION",
    ),
    BuildModel("b3", "1232", "3.0.0", "PROCESSING", Instant.parse("2026-01-02T10:00:00Z"), platform = "MAC_OS"),
    BuildModel("b4", "1201", "2.9.0", "VALID", Instant.parse("2025-10-02T10:00:00Z"), platform = "IOS", isExpired = true),
)

internal val previewGroups = listOf(
    BetaGroupModel("g1", "Team", isInternalGroup = true, isFeedbackEnabled = true, testerCount = 8),
    BetaGroupModel(
        "g2",
        "Hikers",
        createdDate = Instant.parse("2025-11-02T10:00:00Z"),
        isPublicLinkEnabled = true,
        publicLink = "https://testflight.apple.com/join/EXAMPLE1",
        isFeedbackEnabled = true,
        testerCount = 214,
    ),
    BetaGroupModel("g3", "Press"),
)
