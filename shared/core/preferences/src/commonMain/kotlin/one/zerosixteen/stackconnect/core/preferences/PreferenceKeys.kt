package one.zerosixteen.stackconnect.core.preferences

/** Every preference of the app. Names match iOS and are never renamed. Dates are epoch milliseconds, 0 = never. */
object PreferenceKeys {
    // User settings
    val preReviewChecklistEnabled = PreferenceKey.boolean("appSetting.preReviewChecklistEnabled", default = true)
    val analyticsEnabled = PreferenceKey.boolean("appSetting.analyticsEnabled", default = true)

    /** The colors of the wallpaper instead of the brand's. Only Android has it. */
    val usesDynamicColor = PreferenceKey.boolean("appearance.dynamicColor")
    val appLockEnabled = PreferenceKey.boolean("appLock.enabled")

    /** Seconds in the background before the app locks: 0, 60, 300, 900 or 3600. */
    val appLockInterval = PreferenceKey.int("appLock.interval")
    val authenticatorHideCodes = PreferenceKey.boolean("authenticator.hideCodes")
    val authenticatorGroupByLinkedAccount = PreferenceKey.boolean("authenticator.groupByLinkedAccount", default = true)

    /** 7, 15 or 30. */
    val networkAuditRetentionDays = PreferenceKey.int("networkAudit.retentionDays", default = 15)
    val networkAuditFullBodies = PreferenceKey.boolean("networkAudit.fullBodies", default = true)

    /** Home board layout, JSON. */
    val homeWidgetConfigurations = PreferenceKey.string("home.widget.configurations")

    /** `NowWidgetLayout`, JSON. */
    val nowWidgetLayout = PreferenceKey.string("now.widgetLayout")

    /** The installation and the language that the previews in the widget picker of Android were made for. */
    val widgetPreviews = PreferenceKey.string("homeScreen.widgetPreviews")
    val collapsedAccountGroupIds = PreferenceKey.stringSet("accountsList.collapsedGroupIds")

    fun analyticsFavorites(appId: String) = PreferenceKey.stringSet("analytics.favorites.$appId")

    fun analyticsHidden(appId: String) = PreferenceKey.stringSet("analytics.hidden.$appId")

    /** When the reports of the app were asked for from this device. */
    fun analyticsRequestedAt(appId: String) = PreferenceKey.long("analytics.requestedAt.$appId")

    /** Absent means "on by default for the category", so read it with that default. */
    fun pushAlertCategory(category: String, default: Boolean) = PreferenceKey.boolean("pushalert.preferences.$category", default)

    /** `on`, `off` or empty for no override. Read by debug builds only. */
    fun featureFlagOverride(flag: String) = PreferenceKey.string("$FEATURE_FLAG_PREFIX$flag")

    // Seen and one-shot markers
    val hasSeenWelcome = PreferenceKey.boolean("hasSeenWelcome")
    val lastSeenReleaseNotesVersion = PreferenceKey.string("lastSeenReleaseNotesVersion")

    fun hasSeenOnboarding(feature: String) = PreferenceKey.boolean("$ONBOARDING_SEEN_PREFIX$feature")

    val onboardingSession = PreferenceKey.string("onboarding.session")

    /** `OnboardingBackup`, JSON. */
    val onboardingImportedBackup = PreferenceKey.string("onboarding.importedBackup")
    val onboardingProfile = PreferenceKey.string("onboarding.profile")
    val projectsIntroSeen = PreferenceKey.boolean("projectsIntro.seen")

    /** The tip about moving and deleting projects was closed, or one of both was used. */
    val projectsTipDone = PreferenceKey.boolean("projectsTip.done")
    val authenticatorIntroSeen = PreferenceKey.boolean("authenticatorIntro.seen")
    val submissionsIntroSeen = PreferenceKey.boolean("submissionsIntro.seen")
    val connectionGuideShownAutomatically = PreferenceKey.boolean("connectionGuide.hasShownAutomatically")
    val pushUpdatePromptShown = PreferenceKey.boolean("pushUpdatePrompt.shown")

    /** How the removal of all webhooks goes, until the user closes it. JSON. */
    val pushWebhookRemoval = PreferenceKey.string("push.webhookRemoval")
    val pushLapsePromptShownAt = PreferenceKey.long("pushSettings.lapsePromptShownAt")
    val accountExpiryWarnedExpiringSoon = PreferenceKey.stringSet("accountExpiry.warnedExpiringSoon")

    /** The ends of shared accounts a notification told of. */
    val accountExpiryNotified = PreferenceKey.stringSet("accountExpiry.notified")

    /** Android shows its question twice at most and does not say whether it did: afterwards only the settings help. */
    val notificationPermissionAsked = PreferenceKey.boolean("notifications.permissionAsked")
    val analyticsFirstAppsLoadedSent = PreferenceKey.boolean("analytics.firstAppsLoadedSent")
    val tipJarHasTipped = PreferenceKey.boolean("tipJarPrompt.hasTipped")
    val tipJarHasRetiredCard = PreferenceKey.boolean("tipJarPrompt.hasRetiredCard")
    val reviewPromptLaunchCount = PreferenceKey.int("reviewPrompt.launchCount")
    val backupLastExportAt = PreferenceKey.long("backup.lastExportAt")
    val backupRestoredAccounts = PreferenceKey.stringSet("backup.restoredAccounts")

    /** The account that is being deleted, `*` for all of them, empty for none. Left over only when the process died. */
    val pendingAccountDeletion = PreferenceKey.string("accountDeletion.pending")

    // State of services
    val expiredAppleIds = PreferenceKey.stringSet("appleSession.expiredAppleIds")
    val appleAutoReauthAttempts = PreferenceKey.string("appleSession.autoReauthAttempts")
    val expiredGoogleLoginIds = PreferenceKey.stringSet("googleLogin.expiredLoginIds")
    val tipJarReportedTransactionIds = PreferenceKey.stringSet("tipJar.reportedTransactionIDs")
    val pushSubscriptionReportedTransactionIds = PreferenceKey.stringSet("pushSubscription.reportedTransactionIDs")
    val pushEntitlementReportPending = PreferenceKey.boolean("pushEntitlement.reportPending")

    /** The last subscription the push service told of, JSON: what the app goes by without a connection. */
    val pushEntitlementLast = PreferenceKey.string("pushEntitlement.last")

    /** The owner of this device on the push service changed and its hooks still have to be made again. */
    val pushHooksLost = PreferenceKey.boolean("pushRelay.hooksLost")
    val supportSheetsQueue = PreferenceKey.string("supportSheets.queue")
    val supportSheetsRetired = PreferenceKey.stringSet("supportSheets.retired")
    val supportSheetsShownCount = PreferenceKey.int("supportSheets.shownCount")
    val supportSheetsLastShownLaunch = PreferenceKey.int("supportSheets.lastShownLaunch")
    val supportSheetsLastShownAt = PreferenceKey.long("supportSheets.lastShownAt")
    val supportSheetsFirstSeenAt = PreferenceKey.long("supportSheets.launch.firstSeenAt")
    val supportSheetsShownByKind = PreferenceKey.string("supportSheets.shownByKind")
    val supportSheetsUnansweredKind = PreferenceKey.string("supportSheets.unansweredKind")

    // Now: when it was last opened. The cards themselves are in the database.
    val nowLastOpenedAt = PreferenceKey.long("today.readState.lastOpenedAt")

    private const val FEATURE_FLAG_PREFIX = "featureFlag."
    private const val ONBOARDING_SEEN_PREFIX = "hasSeenOnboarding."
    private const val SUPPORT_SHEETS_PREFIX = "supportSheets."

    private val oneShotMarkers: Set<String> = setOf(
        hasSeenWelcome,
        lastSeenReleaseNotesVersion,
        projectsIntroSeen,
        projectsTipDone,
        authenticatorIntroSeen,
        submissionsIntroSeen,
        connectionGuideShownAutomatically,
        pushUpdatePromptShown,
        notificationPermissionAsked,
        analyticsFirstAppsLoadedSent,
        tipJarHasTipped,
        tipJarHasRetiredCard,
        reviewPromptLaunchCount,
        tipJarReportedTransactionIds,
        pushSubscriptionReportedTransactionIds,
        analyticsEnabled,
        // It is what says that the reset has to go on. The reset removes it at the very end.
        pendingAccountDeletion,
    ).mapTo(mutableSetOf()) { it.name }

    /** What "Delete All Accounts" leaves in place. */
    fun survivesFactoryReset(name: String): Boolean = name in oneShotMarkers ||
        listOf(FEATURE_FLAG_PREFIX, ONBOARDING_SEEN_PREFIX, SUPPORT_SHEETS_PREFIX).any(name::startsWith)
}
