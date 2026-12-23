package one.zerosixteen.stackconnect.core.navigation

import java.util.concurrent.atomic.AtomicReference

/** A `.scexport` file that another screen already has, for the wizard that starts with an import. Only in memory. */
class AccountFileInbox {
    /** Not a data class: the content must not end up in a log. */
    class AccountFile(val name: String, val content: ByteArray)

    private val waiting = AtomicReference<AccountFile?>(null)

    fun put(file: AccountFile) = waiting.set(file)

    /** Gives the file once. */
    fun take(): AccountFile? = waiting.getAndSet(null)
}
