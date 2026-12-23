package one.zerosixteen.stackconnect.core.model

import kotlinx.serialization.Serializable
import kotlin.time.Instant

/** A project's color: a palette key, never a raw value. Raw values are persisted and must never change. */
@Serializable(with = StackProjectColor.Serializer::class)
enum class StackProjectColor(override val raw: String) : RawValued {
    BLUE("blue"),
    GREEN("green"),
    ORANGE("orange"),
    PURPLE("purple"),
    PINK("pink"),
    GRAY("gray"),
    ;

    internal object Serializer : RawEnumSerializer<StackProjectColor>("StackProjectColor", entries, BLUE)

    companion object {
        fun fromRaw(raw: String?): StackProjectColor = Serializer.fromRaw(raw)
    }
}

/**
 * A user-made group of items from any of their accounts: e.g. "Contoso" = the iOS app in App Store Connect, the
 * Android app in Google Play and the repository in Azure DevOps.
 */
@Serializable
data class StackProject(
    val id: String,
    val name: String,
    /** The linked items, in the order they were linked. No duplicates. */
    val items: List<StackProjectItem> = emptyList(),
    val createdAt: Instant,
    /** Position in the projects list (lowest first). */
    val sortIndex: Int,
    /** The items pinned to the top of this project's screen, in the order they were favorited. */
    val favoriteItems: List<StackProjectItem> = emptyList(),
    /**
     * The color picked when the project was created (onboarding), null for projects made before colors existed
     * (they keep the default tint).
     */
    val color: StackProjectColor? = null,
    /**
     * What the project is for, as the user wrote it: trimmed, null when empty. Projects saved before
     * descriptions existed decode with none.
     */
    val description: String? = null,
    /**
     * The user-made group (section of the projects list) the project is in, null when ungrouped. Projects saved
     * before groups existed decode with none.
     */
    val groupId: String? = null,
    /** The icon picked in the editor (`StackProjectIcon`), null for the default look. */
    val icon: StackProjectIcon? = null,
) {
    companion object {
        const val MAX_NAME_LENGTH = 40
    }
}

/** A user-made section of the projects list, e.g. "Clients" or "Side projects". */
@Serializable
data class StackProjectGroup(
    val id: String,
    /** Capped like a project name ([StackProject.MAX_NAME_LENGTH]). */
    val name: String,
    val createdAt: Instant,
    /** Position among the groups (lowest first). */
    val sortIndex: Int,
)
