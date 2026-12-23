package one.zerosixteen.stackconnect.core.sync.data

import kotlinx.coroutines.flow.Flow
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.common.getOrNull
import one.zerosixteen.stackconnect.core.common.getOrThrow
import one.zerosixteen.stackconnect.core.common.outcomeOf
import one.zerosixteen.stackconnect.core.database.CacheIds
import one.zerosixteen.stackconnect.core.database.CacheStore
import one.zerosixteen.stackconnect.core.database.CacheTypes
import one.zerosixteen.stackconnect.core.model.AccountModel
import one.zerosixteen.stackconnect.core.model.AccountRuleResource
import one.zerosixteen.stackconnect.core.model.AppleSigningAssetsSnapshot
import one.zerosixteen.stackconnect.core.model.BundleCapabilityModel
import one.zerosixteen.stackconnect.core.model.BundleIdentifierModel
import one.zerosixteen.stackconnect.core.model.CertificateModel
import one.zerosixteen.stackconnect.core.model.DeviceModel
import one.zerosixteen.stackconnect.core.model.ProvisioningProfileModel
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.providers.AccountConnections
import one.zerosixteen.stackconnect.core.providers.appstore.AppStoreConnection
import one.zerosixteen.stackconnect.core.providers.appstore.NewCertificate
import one.zerosixteen.stackconnect.core.providers.appstore.NewProfile
import one.zerosixteen.stackconnect.core.providers.appstore.SignedFile
import one.zerosixteen.stackconnect.core.sync.appstore.WriteLocks
import one.zerosixteen.stackconnect.core.sync.appstore.require

/**
 * What a team signs with. The lists are only kept while the app runs; the certificates and profiles also go to the snapshot that
 * warns before they end.
 */
@Suppress("TooManyFunctions")
class AppStoreProvisioningRepository(private val connections: AccountConnections, private val caches: CacheStore) {
    private val locks = WriteLocks()
    private val certificates = LastAnswers<List<CertificateModel>>()
    private val identifiers = LastAnswers<List<BundleIdentifierModel>>()
    private val capabilities = LastAnswers<List<BundleCapabilityModel>>()
    private val devices = LastAnswers<List<DeviceModel>>()
    private val profiles = LastAnswers<List<ProvisioningProfileModel>>()

    fun observeCertificates(accountId: String): Flow<List<CertificateModel>?> = certificates.observe(accountId)

    fun observeIdentifiers(accountId: String): Flow<List<BundleIdentifierModel>?> = identifiers.observe(accountId)

    /** Of one identifier, by its id at Apple. */
    fun observeCapabilities(identifierId: String): Flow<List<BundleCapabilityModel>?> = capabilities.observe(identifierId)

    /** Also those that are turned off. */
    fun observeDevices(accountId: String): Flow<List<DeviceModel>?> = devices.observe(accountId)

    fun observeProfiles(accountId: String): Flow<List<ProvisioningProfileModel>?> = profiles.observe(accountId)

    // Certificates

    suspend fun refreshCertificates(accountId: String): Outcome<Unit> = outcomeOf {
        certificates.save(accountId, connection(accountId).certificates().getOrThrow())
        updateSnapshot(accountId)
    }

    /** The file in Base64: only the public part. `null` when Apple does not give it. */
    suspend fun certificateFile(accountId: String, id: String): Outcome<String?> = outcomeOf {
        connection(accountId).certificateContent(id).getOrThrow()
    }

    suspend fun createCertificate(account: AccountModel, request: NewCertificate): Outcome<SignedFile<CertificateModel>> = outcomeOf {
        account.require(AccountModel::canAdd, AccountRuleResource.PROVISIONING)
        locks.withLock(account.id, "certificate") {
            val connection = connection(account.id)
            val known = certificates.find(account.id)?.mapTo(mutableSetOf()) { it.id }
            val made = connection.createCertificate(request).recover {
                // Without the list from before nobody can tell which one is new.
                known?.let {
                    connection
                        .certificates()
                        .getOrNull()
                        ?.firstOrNull { it.id !in known && it.certificateType == request.certificateType }
                        ?.let { SignedFile(it, null) }
                }
            }
            certificates.change(account.id) { all -> all.filter { it.id != made.item.id } + made.item }
            updateSnapshot(account.id)
            made
        }
    }

    suspend fun revokeCertificate(account: AccountModel, id: String): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canDelete, AccountRuleResource.PROVISIONING)
        locks.withLock(account.id, id) {
            connection(account.id).revokeCertificate(id).orGone()
            certificates.change(account.id) { all -> all.filter { it.id != id } }
            updateSnapshot(account.id)
        }
    }

    // Identifiers

    suspend fun refreshIdentifiers(accountId: String): Outcome<Unit> = outcomeOf {
        identifiers.save(accountId, connection(accountId).bundleIds().getOrThrow())
    }

    suspend fun createIdentifier(
        account: AccountModel,
        identifier: String,
        name: String,
        platform: String,
    ): Outcome<BundleIdentifierModel> = outcomeOf {
        account.require(AccountModel::canAdd, AccountRuleResource.PROVISIONING)
        locks.withLock(account.id, identifier) {
            val connection = connection(account.id)
            val made = connection.createBundleId(identifier, name, platform).recover {
                connection.bundleIds().getOrNull()?.firstOrNull { it.identifier == identifier }
            }
            identifiers.change(account.id) { all -> all.filter { it.id != made.id } + made }
            made
        }
    }

    suspend fun renameIdentifier(account: AccountModel, id: String, name: String): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canEdit, AccountRuleResource.PROVISIONING)
        locks.withLock(account.id, id) {
            connection(account.id).updateBundleId(id, name).getOrThrow()
            identifiers.change(account.id) { all -> all.map { if (it.id == id) it.copy(name = name) else it } }
        }
    }

    suspend fun deleteIdentifier(account: AccountModel, id: String): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canDelete, AccountRuleResource.PROVISIONING)
        locks.withLock(account.id, id) {
            connection(account.id).deleteBundleId(id).orGone()
            identifiers.change(account.id) { all -> all.filter { it.id != id } }
        }
    }

    suspend fun refreshCapabilities(accountId: String, identifierId: String): Outcome<Unit> = outcomeOf {
        capabilities.save(identifierId, connection(accountId).capabilitiesOf(identifierId).getOrThrow())
    }

    /** With the settings Apple starts it with. */
    suspend fun enableCapability(account: AccountModel, identifierId: String, type: String): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canEdit, AccountRuleResource.PROVISIONING)
        locks.withLock(account.id, identifierId) {
            val connection = connection(account.id)
            val enabled = connection.enableCapability(identifierId, type).recover {
                connection.capabilitiesOf(identifierId).getOrNull()?.firstOrNull { it.capabilityType == type }
            }
            capabilities.change(identifierId) { all -> all.filter { it.capabilityType != type } + enabled }
        }
    }

    suspend fun disableCapability(account: AccountModel, identifierId: String, capabilityId: String): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canEdit, AccountRuleResource.PROVISIONING)
        locks.withLock(account.id, identifierId) {
            connection(account.id).disableCapability(capabilityId).orGone()
            capabilities.change(identifierId) { all -> all.filter { it.id != capabilityId } }
        }
    }

    // Devices

    suspend fun refreshDevices(accountId: String): Outcome<Unit> = outcomeOf {
        devices.save(accountId, connection(accountId).devices().getOrThrow())
    }

    suspend fun registerDevice(account: AccountModel, name: String, platform: String, udid: String): Outcome<DeviceModel> = outcomeOf {
        account.require(AccountModel::canAdd, AccountRuleResource.PROVISIONING)
        locks.withLock(account.id, udid) {
            val connection = connection(account.id)
            val made = connection.createDevice(name, platform, udid).recover {
                connection.devices().getOrNull()?.firstOrNull { it.udid.equals(udid, ignoreCase = true) }
            }
            devices.change(account.id) { all -> listOf(made) + all.filter { it.id != made.id } }
            made
        }
    }

    suspend fun renameDevice(account: AccountModel, id: String, name: String): Outcome<Unit> =
        changeDevice(account, id, name = name, status = null)

    /** Apple keeps a device forever: it can only be turned off. */
    suspend fun setDeviceEnabled(account: AccountModel, id: String, isEnabled: Boolean): Outcome<Unit> =
        changeDevice(account, id, name = null, status = if (isEnabled) "ENABLED" else "DISABLED")

    private suspend fun changeDevice(account: AccountModel, id: String, name: String?, status: String?): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canEdit, AccountRuleResource.PROVISIONING)
        locks.withLock(account.id, id) {
            connection(account.id).updateDevice(id, name, status).getOrThrow()
            devices.change(account.id) { all ->
                all.map { if (it.id == id) it.copy(name = name ?: it.name, status = status ?: it.status) else it }
            }
        }
    }

    // Profiles

    suspend fun refreshProfiles(accountId: String): Outcome<Unit> = outcomeOf {
        profiles.save(accountId, connection(accountId).profiles().getOrThrow())
        updateSnapshot(accountId)
    }

    /** The file in Base64. `null` when Apple does not give it. */
    suspend fun profileFile(accountId: String, id: String): Outcome<String?> = outcomeOf {
        connection(accountId).profileContent(id).getOrThrow()
    }

    suspend fun createProfile(account: AccountModel, request: NewProfile): Outcome<SignedFile<ProvisioningProfileModel>> = outcomeOf {
        account.require(AccountModel::canAdd, AccountRuleResource.PROVISIONING)
        locks.withLock(account.id, "profile", request.name) {
            val connection = connection(account.id)
            val known = profiles.find(account.id)?.mapTo(mutableSetOf()) { it.id }
            val made = connection.createProfile(request).recover {
                known?.let {
                    connection
                        .profiles()
                        .getOrNull()
                        ?.firstOrNull { it.id !in known && it.name == request.name && it.profileType == request.profileType }
                        ?.let { SignedFile(it, null) }
                }
            }
            profiles.change(account.id) { all -> all.filter { it.id != made.item.id } + made.item }
            updateSnapshot(account.id)
            made
        }
    }

    suspend fun deleteProfile(account: AccountModel, id: String): Outcome<Unit> = outcomeOf {
        account.require(AccountModel::canDelete, AccountRuleResource.PROVISIONING)
        locks.withLock(account.id, id) {
            connection(account.id).deleteProfile(id).orGone()
            profiles.change(account.id) { all -> all.filter { it.id != id } }
            updateSnapshot(account.id)
        }
    }

    /** What was revoked here must not be warned about until the next sync. Without a snapshot the sync makes the first one. */
    private suspend fun updateSnapshot(accountId: String) {
        val id = CacheIds.signingAssets(accountId)
        val before: AppleSigningAssetsSnapshot = caches.find(CacheTypes.signingAssets, id) ?: return
        val after = before.copy(
            certificates = certificates.find(accountId) ?: before.certificates,
            profiles = profiles.find(accountId) ?: before.profiles,
        )
        if (after != before) caches.save(CacheTypes.signingAssets, id, after, accountId)
    }

    private suspend fun connection(accountId: String): AppStoreConnection = connections.appStore(accountId).getOrThrow()
}
