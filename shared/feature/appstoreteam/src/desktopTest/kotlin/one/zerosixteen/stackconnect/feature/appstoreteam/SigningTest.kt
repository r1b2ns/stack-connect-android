package one.zerosixteen.stackconnect.feature.appstoreteam

import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.first
import one.zerosixteen.stackconnect.core.analytics.generated.AnalyticsAction
import one.zerosixteen.stackconnect.core.catalog.CertificateKind
import one.zerosixteen.stackconnect.core.catalog.CertificateTypes
import one.zerosixteen.stackconnect.core.catalog.ProfileKind
import one.zerosixteen.stackconnect.core.common.Outcome
import one.zerosixteen.stackconnect.core.files.ChosenFile
import one.zerosixteen.stackconnect.core.model.AccountPermission
import one.zerosixteen.stackconnect.core.model.canAdd
import one.zerosixteen.stackconnect.core.model.canDelete
import one.zerosixteen.stackconnect.core.model.canEdit
import one.zerosixteen.stackconnect.core.model.kind
import one.zerosixteen.stackconnect.core.providers.capabilities
import one.zerosixteen.stackconnect.core.sync.data.AccountRepository
import one.zerosixteen.stackconnect.core.sync.data.AppStoreProvisioningRepository
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.CertificateViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.CertificatesViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.CreateCertificateViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.CreateProfileViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.DeviceViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.DevicesViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.IdentifierViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.IdentifiersViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.ImportDevicesState
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.ImportDevicesViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.NewDeviceViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.NewIdentifierViewModel
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.ProfileStep
import one.zerosixteen.stackconnect.feature.appstoreteam.signing.RowIssue
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A file in memory. */
class TextFile(private val name: String, private val content: String) : ChosenFile {
    override suspend fun name() = name

    override suspend fun read(limit: Int, onTooLarge: () -> Unit): ByteArray? = content.encodeToByteArray().takeIf { it.size <= limit }
}

class SigningTest {
    private suspend inline fun <reified T : ViewModel> Demo.open(vararg ids: String): T =
        keep(koin.get<T> { parametersOf(STUDIO, *ids) })

    private val Demo.provisioning get() = koin.get<AppStoreProvisioningRepository>()

    private suspend fun Demo.certificates() = open<CertificatesViewModel>().also { list -> list.state.until { it.items.isNotEmpty() } }

    private suspend fun Demo.devices() = open<DevicesViewModel>()
        .also { list -> list.state.until { it.items.isNotEmpty() } }
        .state.value.items

    private suspend fun Demo.identifiers() = open<IdentifiersViewModel>()
        .also { list -> list.state.until { it.items.isNotEmpty() } }
        .state.value.items

    // Certificates

    @Test
    fun aCertificateIsRevokedOnceAfterAYes() = demoTest {
        val list = certificates()
        val id = list.state.value.items
            .first()
            .id
        val detail = open<CertificateViewModel>(id)
        detail.state.until { it.item != null }
        detail.confirm()
        assertEquals(0, tracker.count(AnalyticsAction.REVOKE_CERTIFICATE), "without a question")
        detail.askToDelete()
        detail.state.until { it.prompt != null }
        detail.confirm()
        detail.confirm()
        detail.state.until { it.isDeleted }
        list.state.until { state -> state.items.none { it.id == id } }
        assertEquals(1, tracker.count(AnalyticsAction.REVOKE_CERTIFICATE))
    }

    @Test
    fun theFileOfACertificateIsWritten() = demoTest {
        val certificate = certificates()
            .state.value.items
            .first()
        val detail = open<CertificateViewModel>(certificate.id)
        detail.state.until { it.item != null }
        detail.download(saves = true)
        val export = detail.exports.first()
        assertTrue(export.saves)
        assertTrue(export.file.length() > 0)
        assertEquals("cer", export.file.extension)
        val _ = export.file.parentFile.deleteRecursively()
    }

    @Test
    fun onlyASigningRequestIsTaken() = demoTest {
        val flow = open<CreateCertificateViewModel>()
        flow.pick(CertificateTypes.software.first { it.raw == null })
        assertNull(flow.state.value.kind, "only the website makes it")
        flow.pick(CertificateTypes.software.first())
        flow.open(TextFile("notes.txt", "Not a request"))
        flow.state.until { it.error != null }
        flow.create()
        assertEquals(0, tracker.count(AnalyticsAction.CREATE_CERTIFICATE))
    }

    @Test
    fun aCertificateIsMadeForARequest() = demoTest {
        val list = certificates()
        val flow = open<CreateCertificateViewModel>()
        flow.pick(CertificateTypes.services.first { it.needs == CertificateKind.Requirement.PASS_TYPE_ID })
        flow.open(TextFile("request.certSigningRequest", REQUEST))
        flow.state.until { it.request != null }
        flow.create()
        assertNotNull(flow.relation.error, "Apple needs the Pass Type ID")
        flow.relation.state.setTextAndPlaceCursorAtEnd(" PASS1 ")
        flow.create()
        flow.create()
        val made = assertNotNull(flow.state.until { it.created != null }.created)
        flow.isWriting.until { !it }
        flow.create()
        assertFalse(flow.isWriting.value)
        list.state.until { state -> state.items.any { it.id == made.id } }
        assertEquals(1, tracker.count(AnalyticsAction.CREATE_CERTIFICATE))
    }

    // Identifiers

    @Test
    fun aCapabilityIsTurnedOffOnlyAfterAYes() = demoTest {
        val detail = open<IdentifierViewModel>(identifiers().first { it.name == "Trailhead" }.id)
        detail.state.until { it.item != null }
        val on = detail.capabilities
            .until { state -> state.rows.any { it.enabled != null } }
            .rows
            .first { it.enabled != null }
        detail.toggle(on)
        detail.state.until { it.prompt != null }
        assertEquals(0, tracker.count(AnalyticsAction.DISABLE_CAPABILITY))
        detail.confirm()
        val off = detail.capabilities.until { state -> state.rows.any { it.type == on.type && it.enabled == null } }
        detail.isWriting.until { !it }
        detail.toggle(off.rows.first { it.type == on.type })
        detail.capabilities.until { state -> state.rows.any { it.type == on.type && it.enabled != null } }
    }

    @Test
    fun anIdentifierIsTrimmed() = demoTest {
        val form = open<NewIdentifierViewModel>()
        form.create()
        assertNotNull(form.identifier.error)
        form.identifier.state.setTextAndPlaceCursorAtEnd(" com.northwind.lantern ")
        form.name.state.setTextAndPlaceCursorAtEnd("Lantern")
        form.pick("UNIVERSAL")
        form.create()
        form.state.until { it.isDone }
        form.isWriting.until { !it }
        form.create()
        assertFalse(form.isWriting.value)
        assertEquals(1, tracker.count(AnalyticsAction.CREATE_BUNDLE_ID))
        // Nobody read the list before: it has the new one all the same.
        assertTrue(identifiers().any { it.identifier == "com.northwind.lantern" && it.platform == "UNIVERSAL" })
    }

    // Devices

    @Test
    fun aDeviceIsTurnedOffAfterAYesAndComesBack() = demoTest {
        val id = devices().first { it.isEnabled }.id
        val detail = open<DeviceViewModel>(id)
        detail.state.until { it.item != null }
        detail.toggle(false)
        detail.state.until { it.prompt != null }
        assertTrue(devices().first { it.id == id }.isEnabled)
        detail.confirm()
        detail.state.until { it.item?.isEnabled == false }
        detail.isWriting.until { !it }
        detail.toggle(true)
        detail.state.until { it.item?.isEnabled == true }
    }

    @Test
    fun aStrangeUdidIsSaidButSent() = demoTest {
        val form = open<NewDeviceViewModel>()
        assertFalse(form.looksWrong)
        form.udid.state.setTextAndPlaceCursorAtEnd("1234")
        form.name.state.setTextAndPlaceCursorAtEnd("Bench phone")
        assertTrue(form.looksWrong)
        form.register()
        form.state.until { it.isDone }
        assertTrue(devices().any { it.udid == "1234" })
    }

    @Test
    fun aFileOfDevicesIsImported() = demoTest {
        val known = devices().first { it.platform == "IOS" }.udid
        val flow = open<ImportDevicesViewModel>()
        flow.open(TextFile("devices.txt", "UDID\tName\tPlatform\n$NEW_1\tOne\tios\n$NEW_2\n$NEW_1\tAgain\nwrong\tWrong\n$known\tKnown\n"))
        val preview = flow.state.until { it is ImportDevicesState.Preview } as ImportDevicesState.Preview
        assertEquals(listOf(null, null, RowIssue.REPEATED, RowIssue.WRONG_UDID, RowIssue.REGISTERED), preview.rows.map { it.issue })
        assertEquals(setOf(0, 1), preview.selected)
        flow.selectAll(false)
        flow.start()
        assertEquals(emptySet(), (flow.state.value as ImportDevicesState.Preview).selected)
        flow.select(preview.rows[3], isSelected = true)
        flow.selectAll(true)
        assertEquals(setOf(0, 1), (flow.state.value as ImportDevicesState.Preview).selected, "only the valid ones")
        flow.start()
        flow.start()
        assertEquals(ImportDevicesState.Finished(2, emptyList()), flow.state.until { it is ImportDevicesState.Finished })
        assertEquals(1, tracker.count(AnalyticsAction.IMPORT_DEVICES))
        assertTrue(devices().map { it.udid }.containsAll(listOf(NEW_1, NEW_2)))
    }

    @Test
    fun anEmptyFileSaysSo() = demoTest {
        val flow = open<ImportDevicesViewModel>()
        flow.open(TextFile("devices.txt", ""))
        flow.state.until { it is ImportDevicesState.Pick && it.error != null }
    }

    // Profiles

    private suspend fun Demo.profileFlow() = open<CreateProfileViewModel>().also { flow -> flow.state.until { !it.isLoading } }

    @Test
    fun aProfileIsMadeStepByStep() = demoTest {
        val flow = profileFlow()
        flow.pick(ProfileKind.IOS_DEVELOPMENT)
        flow.pick(
            flow.state.value.identifiers
                .first(),
        )
        flow.select(
            flow.state.value.certificates
                .first(),
            isSelected = true,
        )
        flow.next()
        assertEquals(ProfileStep.DEVICES, flow.state.value.step)
        val devices = flow.state.value.devices
        flow.selectAllDevices(true)
        assertEquals(devices.map { it.id }.toSet(), flow.state.value.deviceIds)
        flow.selectAllDevices(false)
        assertTrue(
            flow.state.value.deviceIds
                .isEmpty(),
        )
        flow.selectAllDevices(true)
        flow.next()
        flow.create()
        assertNotNull(flow.name.error)
        flow.name.state.setTextAndPlaceCursorAtEnd("Lantern Development")
        flow.create()
        flow.create()
        flow.state.until { it.created != null }
        assertEquals(1, tracker.count(AnalyticsAction.CREATE_PROFILE))
        flow.download(saves = false)
        val file = flow.exports.first().file
        assertEquals("Lantern Development.mobileprovision", file.name)
        val _ = file.parentFile.deleteRecursively()
    }

    @Test
    fun aStoreProfileHasNoDevices() = demoTest {
        val flow = profileFlow()
        flow.pick(ProfileKind.IOS_APP_STORE)
        assertEquals(4, flow.state.value.steps.size)
        flow.pick(
            flow.state.value.identifiers
                .first(),
        )
        flow.next()
        assertEquals(ProfileStep.NAME, flow.state.value.step)
        flow.name.state.setTextAndPlaceCursorAtEnd("Store")
        flow.create()
        assertNotNull(flow.state.value.error, "it has no certificate")
        flow.back()
        assertEquals(ProfileStep.CERTIFICATES, flow.state.value.step)
    }

    @Test
    fun whatIsHiddenAgainIsNotSent() = demoTest {
        val flow = profileFlow()
        flow.pick(ProfileKind.IOS_DEVELOPMENT)
        flow.pick(
            flow.state.value.identifiers
                .first(),
        )
        val fitting = flow.state.value.certificates
        flow.showAll(true)
        val other = (flow.state.value.certificates - fitting.toSet()).first()
        flow.select(other, isSelected = true)
        flow.showAll(false)
        assertTrue(
            flow.state.value.certificateIds
                .isEmpty(),
        )
    }

    // Rights

    @Test
    fun withoutTheRightNothingIsOffered() = demoTest {
        setRules { it.copy(provisioning = listOf(AccountPermission.VIEW)) }
        val list = certificates()
        list.state.until { !it.canAdd }
        val account = assertNotNull(koin.get<AccountRepository>().find(STUDIO))
        assertTrue(provisioning.revokeCertificate(account, "any") is Outcome.Failure)
        val detail = open<DeviceViewModel>(devices().first().id)
        detail.state.until { it.item != null && !it.canEdit && !it.canDelete }
    }

    private companion object {
        const val NEW_1 = "00008120-0A1B2C3D4E5F6071"
        const val NEW_2 = "00008120-0A1B2C3D4E5F6072"

        /** Made for this test: its key was thrown away. */
        val REQUEST =
            """
            -----BEGIN CERTIFICATE REQUEST-----
            MIIChjCCAW4CAQAwQTEeMBwGCSqGSIb3DQEJARYPYW5hQGV4YW1wbGUuY29tMRIw
            EAYDVQQDDAlBbmEgU291emExCzAJBgNVBAYTAlVTMIIBIjANBgkqhkiG9w0BAQEF
            AAOCAQ8AMIIBCgKCAQEAw/wC9BKBtzb7CYUuwnx6XA/VHy3gxcLeiFyPdGtJ7EPj
            Mli8wNxt9w4FZPK4QRgk8Uwp5bwZ9oht9W0OZzzqIJZQJCE4bZgPt5Mk0ShQ83f4
            0O0+akOIBdhzhPLITcPs0bhAcNPr1cBbBUGMjZUXsAp1jE3sZABq7RttirIQGH1D
            5KWXucwyCEUdS7rXQuMK4C6iEaNpgeibLJudkBK/L6FxceXYN0x1sZPgIqUncd/E
            FKF6jCi/hNxzqTSjoFwWjWLPKd0606lokP95sFCfHayHCZfBPGFvya15xJin2x7y
            s/idBL1UDVtbKZvN1w5AnAykC+CWsc8dJepASYjwpQIDAQABoAAwDQYJKoZIhvcN
            AQELBQADggEBADCkrQdW8tV44mu8uRIH5ISnrBAxCOjgJz7qPf3ePEiw15fMtnlV
            9s+OUAmypVKrhIJSaHYom+PDB/OXtLxwbiqVlQFPm82ZBIGnjSbxBth5wZXq4B+r
            48sn2D13QXqcEPsLAtDj3aRrZPPB6WOhoU2D5MoB3adT9Wjxqg723EgGKmNXBXX7
            WNonvLpyTBVcjEO8rXCdjqtBHze9QJiYIBvV9rrjAv/xlP3+GKlgS45AOOWg0qps
            7nweizrTSMNsu8WEhBtntd1BIj5yr7Q00CpAtFSyyvOI4fQS5umeR7wnl2EjCmrm
            ilhk6Khzfdf6q1AaXWNP6mGwEKlgdsGyAiY=
            -----END CERTIFICATE REQUEST-----
            """.trimIndent()
    }
}
