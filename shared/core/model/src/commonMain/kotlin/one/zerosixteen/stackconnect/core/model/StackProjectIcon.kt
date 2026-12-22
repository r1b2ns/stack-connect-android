package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What a project's tile shows. `null` on a project is the default look. */
@Serializable
sealed interface StackProjectIcon {
    @Serializable
    @SerialName("initials")
    data object Initials : StackProjectIcon

    /**
     * [name] is the SF Symbol name iOS stores, kept as is so backups work both ways. The design system maps it
     * to a Material icon.
     */
    @Serializable
    @SerialName("symbol")
    data class Symbol(val name: String) : StackProjectIcon

    /** A photo in the app's private `ProjectIcons` folder. */
    @Serializable
    @SerialName("photo")
    data class Photo(val fileName: String) : StackProjectIcon

    /** The store icon of one of the project's apps. */
    @Serializable
    @SerialName("app")
    data class App(val item: StackProjectItem) : StackProjectIcon
}
