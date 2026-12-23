package one.zerosixteen.stackconnect.feature.firebase.messaging

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.error
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsButton
import one.zerosixteen.stackconnect.core.appstoreui.FeatureScreen
import one.zerosixteen.stackconnect.core.designsystem.component.ButtonEmphasis
import one.zerosixteen.stackconnect.core.designsystem.component.RowPosition
import one.zerosixteen.stackconnect.core.designsystem.component.StackButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackCard
import one.zerosixteen.stackconnect.core.designsystem.component.StackCardSection
import one.zerosixteen.stackconnect.core.designsystem.component.StackCheckRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackConfirmDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormColumn
import one.zerosixteen.stackconnect.core.designsystem.component.StackFormDialog
import one.zerosixteen.stackconnect.core.designsystem.component.StackIconButton
import one.zerosixteen.stackconnect.core.designsystem.component.StackInlineError
import one.zerosixteen.stackconnect.core.designsystem.component.StackLoading
import one.zerosixteen.stackconnect.core.designsystem.component.StackNotificationPreview
import one.zerosixteen.stackconnect.core.designsystem.component.StackPlaceholderRow
import one.zerosixteen.stackconnect.core.designsystem.component.StackSegmentedChoice
import one.zerosixteen.stackconnect.core.designsystem.component.StackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.component.StackTextField
import one.zerosixteen.stackconnect.core.designsystem.component.rememberStackSnackbarState
import one.zerosixteen.stackconnect.core.designsystem.draft.KeepsForm
import one.zerosixteen.stackconnect.core.designsystem.icon.generated.StackIcons
import one.zerosixteen.stackconnect.core.designsystem.theme.PreviewTheme
import one.zerosixteen.stackconnect.core.designsystem.theme.Spacing
import one.zerosixteen.stackconnect.core.designsystem.theme.StackScreenPreview
import one.zerosixteen.stackconnect.core.model.CampaignTarget
import one.zerosixteen.stackconnect.core.model.FirebaseAppModel
import one.zerosixteen.stackconnect.core.model.FirebaseAppPlatform
import one.zerosixteen.stackconnect.core.model.displayName
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.add_custom_data
import one.zerosixteen.stackconnect.core.resources.analytics_label
import one.zerosixteen.stackconnect.core.resources.android_fcm_already_sent
import one.zerosixteen.stackconnect.core.resources.android_fcm_remove_data
import one.zerosixteen.stackconnect.core.resources.android_fcm_send_apps
import one.zerosixteen.stackconnect.core.resources.android_fcm_send_condition
import one.zerosixteen.stackconnect.core.resources.android_fcm_send_title
import one.zerosixteen.stackconnect.core.resources.android_fcm_send_topic
import one.zerosixteen.stackconnect.core.resources.android_fcm_user_segment
import one.zerosixteen.stackconnect.core.resources.apps_89dd
import one.zerosixteen.stackconnect.core.resources.asString
import one.zerosixteen.stackconnect.core.resources.attach_a_label_to_track_this_campaign_in
import one.zerosixteen.stackconnect.core.resources.body
import one.zerosixteen.stackconnect.core.resources.boolean_expression_combining_topics_max
import one.zerosixteen.stackconnect.core.resources.code_new_release_link_invalid
import one.zerosixteen.stackconnect.core.resources.condition
import one.zerosixteen.stackconnect.core.resources.custom_data
import one.zerosixteen.stackconnect.core.resources.each_app_receives_a_message_via_its
import one.zerosixteen.stackconnect.core.resources.https
import one.zerosixteen.stackconnect.core.resources.image_url
import one.zerosixteen.stackconnect.core.resources.key
import one.zerosixteen.stackconnect.core.resources.key_value_pairs_delivered_as_a_data
import one.zerosixteen.stackconnect.core.resources.new_campaign
import one.zerosixteen.stackconnect.core.resources.no_apps_found
import one.zerosixteen.stackconnect.core.resources.notification
import one.zerosixteen.stackconnect.core.resources.notification_body
import one.zerosixteen.stackconnect.core.resources.notification_title
import one.zerosixteen.stackconnect.core.resources.optional
import one.zerosixteen.stackconnect.core.resources.options
import one.zerosixteen.stackconnect.core.resources.push_onb_now
import one.zerosixteen.stackconnect.core.resources.select_one_or_more_apps_below_a_message
import one.zerosixteen.stackconnect.core.resources.selected
import one.zerosixteen.stackconnect.core.resources.send
import one.zerosixteen.stackconnect.core.resources.send_to_all_devices_subscribed_to_this
import one.zerosixteen.stackconnect.core.resources.target
import one.zerosixteen.stackconnect.core.resources.title
import one.zerosixteen.stackconnect.core.resources.topic
import one.zerosixteen.stackconnect.core.resources.topic_fbf2
import one.zerosixteen.stackconnect.core.resources.value
import one.zerosixteen.stackconnect.feature.firebase.common.PlatformTile
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

internal class NewCampaignActions(
    val onToggle: (FirebaseAppModel) -> Unit = {},
    val onReloadApps: () -> Unit = {},
    val onSend: () -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onCancelSending: () -> Unit = {},
    val onClose: () -> Unit = {},
)

/** @param onClose with what was sent, or `null` when the user gave up. */
@Composable
internal fun NewCampaign(accountId: String, projectId: String, onClose: (SendResult?) -> Unit) {
    val viewModel = koinViewModel<NewCampaignViewModel> { parametersOf(accountId, projectId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeepsForm(viewModel, viewModel.form, CampaignForm.texts)
    val snackbar = rememberStackSnackbarState()
    LaunchedEffect(state.isDone) { if (state.isDone) onClose(state.result) }
    FeatureScreen(viewModel, snackbar) {
        NewCampaignScreen(
            state,
            viewModel.form,
            NewCampaignActions(
                viewModel::toggle,
                viewModel::loadApps,
                viewModel::ask,
                viewModel::send,
                viewModel::cancelSending,
                {
                    viewModel.tap(AnalyticsButton.CANCEL)
                    onClose(null)
                },
            ),
            snackbar,
        )
    }
}

@Composable
internal fun NewCampaignScreen(state: NewCampaignState, form: CampaignForm, actions: NewCampaignActions, snackbar: StackSnackbarState) =
    StackFormDialog(
        stringResource(Res.string.new_campaign),
        onClose = { if (!state.isSending) actions.onClose() },
        confirmText = stringResource(Res.string.send),
        onConfirm = actions.onSend,
        hasChanges = form.hasChanges && !state.isDone,
        isSaving = state.isSending,
        snackbar = snackbar,
    ) { padding ->
        StackFormColumn(padding) {
            Notification(form, isEnabled = !state.isSending)
            Target(state, form, actions)
            StackCardSection(
                title = stringResource(Res.string.options),
                footer = stringResource(Res.string.attach_a_label_to_track_this_campaign_in),
            ) {
                StackTextField(
                    form.label,
                    stringResource(Res.string.analytics_label),
                    placeholder = stringResource(Res.string.optional),
                    enabled = !state.isSending,
                    keyboardOptions = codeKeyboard,
                )
            }
            CustomData(form, isEnabled = !state.isSending)
        }
        state.confirming?.let { audience ->
            StackConfirmDialog(
                stringResource(Res.string.android_fcm_send_title),
                audience.question,
                stringResource(Res.string.send),
                actions.onConfirm,
                actions.onCancelSending,
            )
        }
    }

private val Audience.question: String
    @Composable get() = when (this) {
        is Audience.Topic -> stringResource(Res.string.android_fcm_send_topic, topic)
        is Audience.Condition -> stringResource(Res.string.android_fcm_send_condition, condition)
        is Audience.Apps -> pluralStringResource(Res.plurals.android_fcm_send_apps, apps.size, apps.size)
    }

private val codeKeyboard = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next)

@Composable
private fun Notification(form: CampaignForm, isEnabled: Boolean) = StackCardSection(title = stringResource(Res.string.notification)) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.betweenFields)) {
        StackTextField(
            form.title,
            stringResource(Res.string.title),
            errorText = form.errors.title
                ?.takeIf { form.title.text.isBlank() }
                ?.asString(),
            placeholder = stringResource(Res.string.notification_title),
            enabled = isEnabled,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
        )
        StackTextField(
            form.body,
            stringResource(Res.string.body),
            errorText = form.errors.body
                ?.takeIf { form.body.text.isBlank() }
                ?.asString(),
            placeholder = stringResource(Res.string.notification_body),
            enabled = isEnabled,
            minLines = 2,
            maxLines = 6,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
        )
        StackTextField(
            form.imageUrl,
            stringResource(Res.string.image_url),
            supportingText = if (form.isImageWarned) stringResource(Res.string.code_new_release_link_invalid) else null,
            placeholder = stringResource(Res.string.https),
            enabled = isEnabled,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
        )
        if (form.title.text.isNotBlank() || form.body.text.isNotBlank()) {
            StackNotificationPreview(form.title.text.toString(), form.body.text.toString(), stringResource(Res.string.push_onb_now))
        }
    }
}

@Composable
private fun Target(state: NewCampaignState, form: CampaignForm, actions: NewCampaignActions) {
    val names = mapOf(
        CampaignTarget.TOPIC to stringResource(Res.string.topic),
        CampaignTarget.CONDITION to stringResource(Res.string.condition),
        CampaignTarget.USER_SEGMENT to stringResource(Res.string.android_fcm_user_segment),
    )
    val footer = when (form.target) {
        CampaignTarget.CONDITION -> Res.string.boolean_expression_combining_topics_max
        CampaignTarget.USER_SEGMENT -> Res.string.select_one_or_more_apps_below_a_message
        CampaignTarget.TOPIC, CampaignTarget.UNKNOWN -> Res.string.send_to_all_devices_subscribed_to_this
    }
    StackCardSection(title = stringResource(Res.string.target), footer = stringResource(footer)) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.betweenFields)) {
            StackSegmentedChoice(
                names.keys.toList(),
                form.target,
                names::getValue,
                { form.target = it },
                enabled = !state.isSending,
            )
            val error = form.errors.target?.asString()
            when (form.target) {
                CampaignTarget.CONDITION -> {
                    StackTextField(
                        form.condition,
                        stringResource(Res.string.condition),
                        errorText = error?.takeIf { form.condition.text.isBlank() },
                        placeholder = "'dogs' in topics",
                        enabled = !state.isSending,
                        isMonospaced = true,
                        maxLines = 4,
                        keyboardOptions = codeKeyboard,
                    )
                }

                CampaignTarget.USER_SEGMENT -> {}

                CampaignTarget.TOPIC, CampaignTarget.UNKNOWN -> {
                    StackTextField(
                        form.topic,
                        stringResource(Res.string.topic),
                        errorText = error?.takeIf { form.topic.text.isBlank() },
                        placeholder = "news",
                        enabled = !state.isSending,
                        isMonospaced = true,
                        keyboardOptions = codeKeyboard,
                    )
                }
            }
        }
    }
    if (form.target == CampaignTarget.USER_SEGMENT) SegmentApps(state, form, actions)
}

@Composable
private fun SegmentApps(state: NewCampaignState, form: CampaignForm, actions: NewCampaignActions) = StackCardSection(
    title = stringResource(Res.string.apps_89dd),
    footer = stringResource(Res.string.each_app_receives_a_message_via_its),
    action = { Text(stringResource(Res.string.selected, form.appIds.size), style = MaterialTheme.typography.labelMedium) },
) {
    form.errors.target
        ?.takeIf { form.appIds.isEmpty() }
        ?.let { StackInlineError(it.asString()) }
    when {
        state.appsFailure != null -> StackInlineError(state.appsFailure.asString(), onRetry = actions.onReloadApps)

        state.apps == null -> StackLoading()

        state.apps.isEmpty() -> StackPlaceholderRow(stringResource(Res.string.no_apps_found))

        else -> state.apps.forEachIndexed { index, app ->
            val isSettled = app.topic in state.result.settled
            StackCheckRow(
                app.displayName,
                app.appId in form.appIds,
                { actions.onToggle(app) },
                subtitle = stringResource(Res.string.topic_fbf2, app.topic),
                note = if (isSettled) stringResource(Res.string.android_fcm_already_sent) else null,
                leading = { PlatformTile(app.platform) },
                enabled = !state.isSending && !isSettled,
                position = RowPosition(index, state.apps.size),
            )
        }
    }
}

@Composable
private fun CustomData(form: CampaignForm, isEnabled: Boolean) = StackCardSection(
    title = stringResource(Res.string.custom_data),
    footer = stringResource(Res.string.key_value_pairs_delivered_as_a_data),
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.betweenFields)) {
        form.data.forEachIndexed { index, field ->
            key(field) {
                StackCard(
                    title = "${index + 1}",
                    accessory = {
                        StackIconButton(
                            StackIcons.Delete,
                            stringResource(Res.string.android_fcm_remove_data, index + 1),
                            { val _ = form.data.remove(field) },
                            enabled = isEnabled,
                        )
                    },
                ) {
                    StackTextField(field.key, stringResource(Res.string.key), enabled = isEnabled, keyboardOptions = codeKeyboard)
                    StackTextField(field.value, stringResource(Res.string.value), enabled = isEnabled, maxLines = 4)
                }
            }
        }
        StackButton(
            stringResource(Res.string.add_custom_data),
            { val _ = form.data.add(DataField()) },
            emphasis = ButtonEmphasis.TONAL,
            icon = StackIcons.Add,
            enabled = isEnabled,
        )
    }
}

private val previewApps = listOf(
    FirebaseAppModel("1", FirebaseAppPlatform.IOS, "Trailhead iOS", "com.northwind.trailhead"),
    FirebaseAppModel("2", FirebaseAppPlatform.ANDROID, "Trailhead Android", "com.northwind.trailhead"),
)

@Composable
private fun PreviewCampaign(target: CampaignTarget, state: NewCampaignState) = PreviewTheme {
    NewCampaignScreen(state, remember { CampaignForm().apply { this.target = target } }, NewCampaignActions(), rememberStackSnackbarState())
}

@StackScreenPreview
@Composable
private fun TopicCampaignPreview() = PreviewCampaign(CampaignTarget.TOPIC, NewCampaignState(previewApps))

@StackScreenPreview
@Composable
private fun SegmentCampaignPreview() = PreviewCampaign(CampaignTarget.USER_SEGMENT, NewCampaignState(previewApps))

@StackScreenPreview
@Composable
private fun ConfirmCampaignPreview() =
    PreviewCampaign(CampaignTarget.TOPIC, NewCampaignState(previewApps, confirming = Audience.Topic("news")))
