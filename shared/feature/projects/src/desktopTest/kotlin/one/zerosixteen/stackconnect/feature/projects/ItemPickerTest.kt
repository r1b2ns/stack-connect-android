package one.zerosixteen.stackconnect.feature.projects

import one.zerosixteen.stackconnect.core.fakedata.FakeAccountIds
import one.zerosixteen.stackconnect.core.fakedata.FakeDataMode
import one.zerosixteen.stackconnect.core.model.ProviderType
import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.model.providerType
import one.zerosixteen.stackconnect.feature.projects.picker.ItemPickerViewModel
import one.zerosixteen.stackconnect.feature.projects.picker.PickerSection
import org.koin.core.parameter.parametersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val linked = StackProjectItem.AppStoreApp(FakeAccountIds.APP_STORE, "6479201101")

class ItemPickerTest {
    private fun Demo.picker(
        initial: List<StackProjectItem> = listOf(linked),
    ) = keep(koin.get<ItemPickerViewModel> { parametersOf(initial) })

    @Test
    fun everyAccountHasItsItems() = demoTest {
        val state = picker().state.until { state ->
            state.sections.isNotEmpty() && state.sections.all { it.status == PickerSection.Status.Loaded && it.rows.isNotEmpty() }
        }
        assertEquals(
            ProviderType.APPLE,
            state.sections
                .first()
                .account.providerType,
        )
        assertTrue(state.sections.any { it.account.providerType == ProviderType.FIREBASE })
        assertFalse(state.hasChanges)
    }

    @Test
    fun whatIsPickedKeepsTheOrder() = demoTest {
        val picker = picker()
        val other = StackProjectItem.AppStoreApp(FakeAccountIds.APP_STORE, "6479201102")
        picker.toggle(other)
        assertEquals(listOf(linked, other), picker.state.until { it.hasChanges }.picked)
        picker.toggle(other)
        picker.state.until { !it.hasChanges }
        // The same items in another order are no change.
        val both = picker(listOf(linked, other))
        both.toggle(linked)
        both.state.until { it.hasChanges }
        both.toggle(linked)
        assertEquals(listOf(other, linked), both.state.until { !it.hasChanges }.picked)
    }

    @Test
    fun aLinkThatIsNotInTheListAnyMoreCanStillBeTakenOut() = demoTest {
        val gone = StackProjectItem.AppStoreApp(FakeAccountIds.APP_STORE, "1")
        val state = picker(listOf(gone)).state.until { state -> state.sections.any { it.rows.any { row -> row.item == gone } } }
        assertTrue(
            state.sections
                .flatMap { it.rows }
                .single { it.item == gone }
                .isMissing,
        )
    }

    @Test
    fun withoutAccountsThereIsNothingToPick() = demoTest(FakeDataMode(isEnabled = true, startsEmpty = true)) {
        assertTrue(
            picker(emptyList())
                .state
                .until { !it.isLoading }
                .sections
                .isEmpty(),
        )
    }
}
