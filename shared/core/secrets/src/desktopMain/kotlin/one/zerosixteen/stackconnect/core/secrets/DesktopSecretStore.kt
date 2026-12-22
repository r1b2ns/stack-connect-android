package one.zerosixteen.stackconnect.core.secrets

/**
 * Desktop stub, NOT for production: nothing is written to disk. To be replaced by the Windows Credential Manager
 * and the Linux Secret Service when the desktop app is built.
 */
fun createDesktopSecretStore(): SecretStore = InMemorySecretStore()
