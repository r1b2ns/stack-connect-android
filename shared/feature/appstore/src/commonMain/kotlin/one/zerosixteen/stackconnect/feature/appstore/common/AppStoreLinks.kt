package one.zerosixteen.stackconnect.feature.appstore.common

/** The pages of the website for what its API does not do. */
internal object AppStoreLinks {
    private const val APPS = "https://appstoreconnect.apple.com/apps"

    fun resolutionCenter(appId: String) = "$APPS/$appId/appstore/resolutioncenter"

    fun distribution(appId: String) = "$APPS/$appId/distribution"

    fun privacy(appId: String) = "$APPS/$appId/distribution/privacy"

    fun storePage(appId: String) = "https://apps.apple.com/app/id$appId"
}
