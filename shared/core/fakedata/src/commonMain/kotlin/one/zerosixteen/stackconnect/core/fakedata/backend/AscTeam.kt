package one.zerosixteen.stackconnect.core.fakedata.backend

import io.github.r1b2ns.stackcore.BundleIdCapabilityInfo
import io.github.r1b2ns.stackcore.BundleIdInfo
import io.github.r1b2ns.stackcore.BundleIds
import io.github.r1b2ns.stackcore.CertificateInfo
import io.github.r1b2ns.stackcore.Certificates
import io.github.r1b2ns.stackcore.DeviceInfo
import io.github.r1b2ns.stackcore.Devices
import io.github.r1b2ns.stackcore.NoHandle
import io.github.r1b2ns.stackcore.Profiles
import io.github.r1b2ns.stackcore.ProvisioningProfileInfo
import io.github.r1b2ns.stackcore.TeamMemberInfo
import io.github.r1b2ns.stackcore.UserInfo
import io.github.r1b2ns.stackcore.Users
import one.zerosixteen.stackconnect.core.fakedata.fakeSha
import java.util.UUID
import kotlin.time.Duration.Companion.days

internal class AscUsers(private val team: FakeStore<AscState>) : Users(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchUsers(): List<UserInfo> = team.use { users.toList() }

    override suspend fun fetchTeamMembers(): List<TeamMemberInfo> = team.use { members.toList() }

    override suspend fun fetchUserVisibleApps(id: String): List<String> = team.use { visibleApps.of(id) }

    override suspend fun updateUserVisibleApps(id: String, appIds: List<String>) = team.use { visibleApps[id] = appIds }

    override suspend fun inviteUser(
        email: String,
        firstName: String,
        lastName: String,
        roles: List<String>,
        allAppsVisible: Boolean,
        provisioningAllowed: Boolean,
    ) = team.use<Unit> {
        if (users.any { it.email.equals(email, ignoreCase = true) }) {
            throw FakeErrors.conflict("A user with this email address is already on the team.")
        }
        users += UserInfo(
            id = fakeId("invite"),
            firstName = firstName,
            lastName = lastName,
            email = email,
            roles = roles,
            allAppsVisible = allAppsVisible,
            provisioningAllowed = provisioningAllowed,
            isPending = true,
            expirationDate = (team.now + 30.days).iso,
        )
    }

    override suspend fun updateUser(id: String, roles: List<String>, allAppsVisible: Boolean, provisioningAllowed: Boolean) =
        team.use<Unit> {
            users.change("User $id", { it.id == id }) {
                it.copy(roles = roles, allAppsVisible = allAppsVisible, provisioningAllowed = provisioningAllowed)
            }
        }

    override suspend fun deleteUser(id: String, isPending: Boolean) = team.use<Unit> {
        users.removeAll { it.id == id }
        visibleApps.remove(id)
    }
}

internal class AscDevices(private val team: FakeStore<AscState>) : Devices(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchDevices(): List<DeviceInfo> = team.use { devices.toList() }

    override suspend fun createDevice(name: String, platform: String, udid: String): DeviceInfo = team.use {
        if (devices.any { it.udid == udid }) throw FakeErrors.conflict("A device with this UDID is already registered.")
        DeviceInfo(
            id = fakeId("device"),
            name = name,
            udid = udid,
            platform = platform,
            deviceClass = if (platform == "MAC_OS") "MAC" else "IPHONE",
            model = null,
            status = "ENABLED",
            addedDate = team.now.iso,
        ).also(devices::add)
    }

    override suspend fun updateDevice(id: String, name: String?, status: String?) = team.use<Unit> {
        devices.change("Device $id", { it.id == id }) { it.copy(name = name ?: it.name, status = status ?: it.status) }
    }
}

internal class AscIdentifiers(private val team: FakeStore<AscState>) : BundleIds(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchBundleIds(): List<BundleIdInfo> = team.use { bundleIds.toList() }

    override suspend fun createBundleId(identifier: String, name: String, platform: String): BundleIdInfo = team.use {
        if (bundleIds.any { it.identifier == identifier }) {
            throw FakeErrors.conflict("An App ID with Identifier '$identifier' is not available.")
        }
        BundleIdInfo(fakeId("bundle"), identifier, name, platform, bundleIds.firstOrNull()?.seedId).also(bundleIds::add)
    }

    override suspend fun updateBundleId(id: String, name: String) = team.use<Unit> {
        bundleIds.change("Bundle ID $id", { it.id == id }) { it.copy(name = name) }
    }

    override suspend fun deleteBundleId(id: String) = team.use<Unit> {
        bundleIds.removeAll { it.id == id }
        capabilities.remove(id)
    }

    override suspend fun fetchBundleIdCapabilities(bundleId: String): List<BundleIdCapabilityInfo> =
        team.use { capabilities.of(bundleId) }

    override suspend fun enableCapability(bundleId: String, capabilityType: String): BundleIdCapabilityInfo = team.use {
        val capability = BundleIdCapabilityInfo("${bundleId}_$capabilityType", capabilityType)
        if (capability !in capabilities.of(bundleId)) capabilities.append(bundleId, capability)
        capability
    }

    override suspend fun disableCapability(capabilityId: String) = team.use { capabilities.removeAll { it.id == capabilityId } }
}

internal class AscCertificates(private val team: FakeStore<AscState>) : Certificates(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchCertificates(): List<CertificateInfo> = team.use { certificates.toList() }

    override suspend fun fetchCertificateContent(id: String): String? =
        team.use { certificates.firstOrNull { it.id == id }?.certificateContent }

    override suspend fun createCertificate(
        csrContent: String,
        certificateType: String,
        passTypeId: String?,
        merchantId: String?,
    ): CertificateInfo = team.use {
        val id = fakeId("cert")
        val isMac = certificateType.startsWith("MAC") || certificateType.startsWith("DEVELOPER_ID")
        CertificateInfo(
            id = id,
            displayName = certificateName(certificateType, teamName),
            name = certificateName(certificateType, teamName),
            certificateType = certificateType,
            platform = if (isMac) "MAC_OS" else "IOS",
            serialNumber = fakeSha(id).take(16).uppercase(),
            expirationDate = (team.now + 365.days).iso,
            isActivated = true,
            certificateContent = fakeDer(id),
        ).also(certificates::add)
    }

    override suspend fun revokeCertificate(id: String) = team.use<Unit> { certificates.removeAll { it.id == id } }
}

internal class AscProfiles(private val team: FakeStore<AscState>) : Profiles(NoHandle) {
    override fun close() = Unit

    override suspend fun fetchProfiles(): List<ProvisioningProfileInfo> = team.use { profiles.toList() }

    override suspend fun fetchProfileContent(id: String): String? = team.use { profiles.firstOrNull { it.id == id }?.profileContent }

    override suspend fun createProfile(
        name: String,
        profileType: String,
        bundleIdId: String,
        certificateIds: List<String>,
        deviceIds: List<String>,
    ): ProvisioningProfileInfo = team.use {
        val bundle = bundleIds.firstOrNull { it.id == bundleIdId } ?: throw FakeErrors.notFound("Bundle ID $bundleIdId")
        ProvisioningProfileInfo(
            id = fakeId("profile"),
            name = name,
            profileType = profileType,
            profileState = "ACTIVE",
            platform = bundle.platform,
            uuid = UUID.randomUUID().toString(),
            bundleId = bundle.identifier,
            createdDate = team.now.iso,
            expirationDate = (team.now + 365.days).iso,
            profileContent = fakeDer(name),
        ).also(profiles::add)
    }

    override suspend fun deleteProfile(id: String) = team.use<Unit> { profiles.removeAll { it.id == id } }
}
