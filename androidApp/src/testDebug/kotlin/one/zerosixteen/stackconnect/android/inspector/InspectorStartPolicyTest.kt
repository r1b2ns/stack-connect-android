package one.zerosixteen.stackconnect.android.inspector

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InspectorStartPolicyTest {
    @Test
    fun itStartsInANormalLaunchOfADebugBuildOnly() {
        assertTrue(InspectorStartPolicy.shouldStart(isDebug = true, isFakeData = false, isTest = false))
        assertFalse(InspectorStartPolicy.shouldStart(isDebug = false, isFakeData = false, isTest = false))
        assertFalse(InspectorStartPolicy.shouldStart(isDebug = true, isFakeData = true, isTest = false))
        assertFalse(InspectorStartPolicy.shouldStart(isDebug = true, isFakeData = false, isTest = true))
    }

    @Test
    fun aTestKnowsThatItIsOne() = assertTrue(isTestProcess())
}
