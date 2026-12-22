package one.zerosixteen.stackconnect.core.testing

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import one.zerosixteen.stackconnect.core.common.AppDispatchers

/** Every dispatcher is [dispatcher], so a test sees work finish in a known order. */
fun testDispatchers(dispatcher: CoroutineDispatcher): AppDispatchers = AppDispatchers(dispatcher, dispatcher, dispatcher)

@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.testDispatchers(): AppDispatchers = testDispatchers(UnconfinedTestDispatcher(testScheduler))
