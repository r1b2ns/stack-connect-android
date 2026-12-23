@file:Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")

package one.zerosixteen.stackconnect.core.billing

import android.app.Activity
import com.android.billingclient.api.AlternativeBillingOnlyAvailabilityListener
import com.android.billingclient.api.AlternativeBillingOnlyInformationDialogListener
import com.android.billingclient.api.AlternativeBillingOnlyReportingDetailsListener
import com.android.billingclient.api.BillingChoiceInfoResponseListener
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingConfigResponseListener
import com.android.billingclient.api.BillingProgramAvailabilityListener
import com.android.billingclient.api.BillingProgramInformationDialogListener
import com.android.billingclient.api.BillingProgramInformationDialogParams
import com.android.billingclient.api.BillingProgramReportingDetailsListener
import com.android.billingclient.api.BillingProgramReportingDetailsParams
import com.android.billingclient.api.ExternalOfferAvailabilityListener
import com.android.billingclient.api.ExternalOfferInformationDialogListener
import com.android.billingclient.api.ExternalOfferReportingDetailsListener
import com.android.billingclient.api.GetBillingChoiceInfoParams
import com.android.billingclient.api.GetBillingConfigParams
import com.android.billingclient.api.InAppMessageParams
import com.android.billingclient.api.InAppMessageResponseListener
import com.android.billingclient.api.LaunchExternalLinkParams
import com.android.billingclient.api.LaunchExternalLinkResponseListener
import com.android.billingclient.api.SubscriptionManagementActionFlowParams
import com.android.billingclient.api.SubscriptionManagementActionFlowResponseListener

/** The parts of the library the app does not use: calling one is a mistake. */
abstract class ClientBase : BillingClient() {
    private fun unused(): Nothing = error("The app does not use this")

    override fun getConnectionState(): Int = unused()

    override fun isFeatureSupported(feature: String) = unused()

    override fun endConnection() = unused()

    override fun getSupportedSubscriptionManagementActions() = unused()

    override fun launchSubscriptionManagementActionFlow(
        activity: Activity,
        params: SubscriptionManagementActionFlowParams,
        listener: SubscriptionManagementActionFlowResponseListener,
    ) = unused()

    override fun showInAppMessages(activity: Activity, params: InAppMessageParams, listener: InAppMessageResponseListener) = unused()

    override fun getBillingConfigAsync(params: GetBillingConfigParams, listener: BillingConfigResponseListener) = unused()

    override fun isAlternativeBillingOnlyAvailableAsync(listener: AlternativeBillingOnlyAvailabilityListener) = unused()

    override fun createAlternativeBillingOnlyReportingDetailsAsync(listener: AlternativeBillingOnlyReportingDetailsListener) = unused()

    override fun showAlternativeBillingOnlyInformationDialog(
        activity: Activity,
        listener: AlternativeBillingOnlyInformationDialogListener,
    ) = unused()

    override fun isExternalOfferAvailableAsync(listener: ExternalOfferAvailabilityListener) = unused()

    override fun createExternalOfferReportingDetailsAsync(listener: ExternalOfferReportingDetailsListener) = unused()

    override fun showExternalOfferInformationDialog(activity: Activity, listener: ExternalOfferInformationDialogListener) = unused()

    override fun isBillingProgramAvailableAsync(program: Int, listener: BillingProgramAvailabilityListener) = unused()

    override fun createBillingProgramReportingDetailsAsync(
        params: BillingProgramReportingDetailsParams,
        listener: BillingProgramReportingDetailsListener,
    ) = unused()

    override fun launchExternalLink(activity: Activity, params: LaunchExternalLinkParams, listener: LaunchExternalLinkResponseListener) =
        unused()

    override fun showBillingProgramInformationDialog(
        activity: Activity,
        params: BillingProgramInformationDialogParams,
        listener: BillingProgramInformationDialogListener,
    ) = unused()

    override fun getBillingChoiceInfoAsync(params: GetBillingChoiceInfoParams, listener: BillingChoiceInfoResponseListener) = unused()
}
