package one.zerosixteen.stackconnect.feature.appstore

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import one.zerosixteen.stackconnect.core.model.AppPlatform
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.providers.AccountIssue
import one.zerosixteen.stackconnect.core.sync.data.AccountAttention
import one.zerosixteen.stackconnect.feature.appstore.common.AccountHealth
import one.zerosixteen.stackconnect.feature.appstore.list.AppListViewModel
import one.zerosixteen.stackconnect.feature.appstore.list.HiddenAppsViewModel
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppListViewModelTest {
    private fun Demo.list() = keep(koin.get<AppListViewModel> { parametersOf(STUDIO) })

    @Test
    fun appsShowTheStateOfEachPlatform() = demoTest {
        val state = list().state.until { !it.isLoading && it.apps.isNotEmpty() }
        val ledger = state.apps.first { it.id == LEDGER }
        assertEquals(listOf(AppPlatform.IOS, AppPlatform.MAC_OS), ledger.lines.map { it.platform })
        assertTrue(state.canViewUsers)
        assertNull(state.issue)
    }

    /** The user is not asked to sign in while the app does it. */
    @Test
    fun anAccountTheAppSignsInAgainIsReconnecting() = demoTest {
        val attention = object : AccountAttention {
            override val accountIds = flowOf(emptySet<String>())
            override val issues = flowOf(mapOf(STUDIO to AccountIssue.RECONNECTING))
        }
        assertEquals(
            listOf(AccountIssue.RECONNECTING),
            AccountHealth(koin.get(), koin.get(), koin.get(), attention).observe(STUDIO).first(),
        )
        assertEquals(emptyList(), AccountHealth(koin.get(), koin.get(), koin.get(), attention = null).observe(STUDIO).first())
    }

    @Test
    fun aHiddenAppLeavesTheListAndUndoBringsItBack() = demoTest {
        val list = list()
        list.state.until { state -> state.apps.any { it.id == LEDGER } }
        list.hide(LEDGER)
        list.state.until { state -> state.apps.isNotEmpty() && state.apps.none { it.id == LEDGER } }
        val hidden = keep(koin.get<HiddenAppsViewModel> { parametersOf(STUDIO, ProviderType.APPLE) })
        hidden.state.until { state -> state.apps.any { it.id == LEDGER } }

        list.notices.first().onAction()

        list.state.until { state -> state.apps.any { it.id == LEDGER } }
        hidden.state.until { state -> state.apps.none { it.id == LEDGER } }
    }

    @Test
    fun aPinnedAppIsFirst() = demoTest {
        val list = list()
        val before = list.state.until { it.apps.size > 1 }
        val last = before.others.last()
        list.togglePin(last.id)
        val after = list.state.until { state -> state.pinned.any { it.id == last.id } }
        assertTrue(after.others.none { it.id == last.id })
    }
}
