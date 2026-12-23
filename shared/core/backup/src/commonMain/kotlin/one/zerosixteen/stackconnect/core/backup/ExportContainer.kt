package one.zerosixteen.stackconnect.core.backup

import io.github.r1b2ns.stackcore.ExportFileException
import io.github.r1b2ns.stackcore.ScexportFile
import io.github.r1b2ns.stackcore.decryptScexport
import io.github.r1b2ns.stackcore.encryptScexport
import io.github.r1b2ns.stackcore.openExportContainer
import io.github.r1b2ns.stackcore.sealExportContainer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.security.SecureRandom

/** A file for the user to save or share. The caller writes it where the user says, and deletes any copy it made. */
class ExportedFile(val name: String, val bytes: ByteArray)

/**
 * The encrypted files StackConnect writes on every platform. Both directions take a noticeable time on purpose (the key
 * derivation), so they run on [dispatcher]. Failures are [ExportFileException], which never quotes the content.
 */
interface ExportContainer {
    suspend fun open(file: ByteArray, password: String): ByteArray

    suspend fun seal(content: ByteArray, password: String): ByteArray

    suspend fun openAccount(file: ByteArray, password: String): ScexportFile

    suspend fun sealAccount(account: ScexportFile, password: String): ByteArray
}

class CoreExportContainer(private val dispatcher: CoroutineDispatcher) : ExportContainer {
    override suspend fun open(file: ByteArray, password: String) = withContext(dispatcher) { openExportContainer(file, password) }

    override suspend fun seal(content: ByteArray, password: String) = withContext(dispatcher) { sealExportContainer(content, password) }

    override suspend fun openAccount(file: ByteArray, password: String) = withContext(dispatcher) { decryptScexport(file, password) }

    override suspend fun sealAccount(account: ScexportFile, password: String) =
        withContext(dispatcher) { encryptScexport(account, password) }
}

/** Passwords the user copies to another device: without the characters that look alike. */
object ExportPassword {
    const val LENGTH = 24
    const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%^&*-_=+"
    private val random = SecureRandom()

    fun generate(): String = String(CharArray(LENGTH) { ALPHABET[random.nextInt(ALPHABET.length)] })
}
