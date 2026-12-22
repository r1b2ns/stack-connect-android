package one.zerosixteen.stackconnect.android

import android.content.Intent
import org.koin.core.Koin
import org.koin.core.module.Module

/** Release builds have no fake data, no overrides and take nothing from the launch intent. */
val buildTypeModules: List<Module> = emptyList()

@Suppress("UnusedParameter")
fun readLaunchOptions(intent: Intent, koin: Koin) = Unit
