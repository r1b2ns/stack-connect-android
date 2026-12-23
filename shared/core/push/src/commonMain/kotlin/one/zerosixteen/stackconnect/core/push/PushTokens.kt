package one.zerosixteen.stackconnect.core.push

/** The address of this device for messages. */
interface PushTokens {
    /** `false` when this build has no Firebase: alerts cannot arrive. */
    val isAvailable: Boolean

    /** `null` when Google gives none now. */
    suspend fun current(): String?
}

object NoPushTokens : PushTokens {
    override val isAvailable: Boolean = false

    override suspend fun current(): String? = null
}
