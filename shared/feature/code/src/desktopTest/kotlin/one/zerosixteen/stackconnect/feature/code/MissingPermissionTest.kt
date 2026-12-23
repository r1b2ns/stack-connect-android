package one.zerosixteen.stackconnect.feature.code

import one.zerosixteen.stackconnect.core.model.CodeHostKind
import one.zerosixteen.stackconnect.core.providers.codehosts.CodeHostWrite
import one.zerosixteen.stackconnect.core.push.approval.PermissionMessage
import one.zerosixteen.stackconnect.feature.code.common.MissingPermission
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MissingPermissionTest {
    private fun request(write: CodeHostWrite, repository: String? = "github:northwind-labs/trailhead") =
        MissingPermission(CodeHostKind.GITHUB, write, repository).request

    @Test
    fun whatSomeoneElseGrantsHasAMessage() {
        val asked = CodeHostWrite.entries.mapNotNull { request(it)?.permission }.toSet()
        assertEquals(PermissionMessage.Permission.entries.toSet() - PermissionMessage.Permission.MANAGE_WEBHOOKS, asked)
    }

    @Test
    fun whatTheOwnerOfTheTokenChoosesHasNone() {
        assertNull(request(CodeHostWrite.DISCOVERY))
        assertNull(request(CodeHostWrite.MERGE, repository = null), "no repository to name")
    }
}
