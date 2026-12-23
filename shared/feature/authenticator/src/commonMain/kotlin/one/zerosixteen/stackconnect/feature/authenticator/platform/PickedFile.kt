package one.zerosixteen.stackconnect.feature.authenticator.platform

/** A picture or a file that the user chose. It is read where it is: the app never keeps a copy, nor its name. */
interface PickedFile {
    /** Everything in it, `null` when it cannot be read or is larger than [limit] bytes. */
    suspend fun read(limit: Int): ByteArray?

    /** The text of every QR code in the picture. None also when it is no picture. */
    suspend fun qrCodes(): List<String>
}
