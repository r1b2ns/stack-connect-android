package one.zerosixteen.stackconnect.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.dynamiccolor.DynamicScheme
import com.materialkolor.hct.Hct
import com.materialkolor.scheme.SchemeVibrant
import kotlin.test.Test
import kotlin.test.assertEquals

/** The schemes are written down so that the app starts fast. This makes sure they are what the algorithm gives. */
class BrandColorSchemeTest {
    @Test
    fun lightIsWhatMaterialMakesOfTheBrand() = check(BrandLightColorScheme, isDark = false)

    @Test
    fun darkIsWhatMaterialMakesOfTheBrand() = check(BrandDarkColorScheme, isDark = true)

    private fun check(actual: ColorScheme, isDark: Boolean) {
        val seed = Hct.fromInt(BrandSeed.toArgb())
        val expected = SchemeVibrant(listOf(seed), isDark, 0.0, ColorSpec.SpecVersion.SPEC_2021)
        val different = roles(actual, expected).filter { (_, colors) -> colors.first.hex() != Color(colors.second).hex() }
        assertEquals(emptyMap(), different.mapValues { "${it.value.first.hex()} instead of ${Color(it.value.second).hex()}" })
    }

    private fun roles(a: ColorScheme, e: DynamicScheme): Map<String, Pair<Color, Int>> = mapOf(
        "primary" to (a.primary to e.primary),
        "onPrimary" to (a.onPrimary to e.onPrimary),
        "primaryContainer" to (a.primaryContainer to e.primaryContainer),
        "onPrimaryContainer" to (a.onPrimaryContainer to e.onPrimaryContainer),
        "inversePrimary" to (a.inversePrimary to e.inversePrimary),
        "secondary" to (a.secondary to e.secondary),
        "onSecondary" to (a.onSecondary to e.onSecondary),
        "secondaryContainer" to (a.secondaryContainer to e.secondaryContainer),
        "onSecondaryContainer" to (a.onSecondaryContainer to e.onSecondaryContainer),
        "tertiary" to (a.tertiary to e.tertiary),
        "onTertiary" to (a.onTertiary to e.onTertiary),
        "tertiaryContainer" to (a.tertiaryContainer to e.tertiaryContainer),
        "onTertiaryContainer" to (a.onTertiaryContainer to e.onTertiaryContainer),
        "background" to (a.background to e.background),
        "onBackground" to (a.onBackground to e.onBackground),
        "surface" to (a.surface to e.surface),
        "onSurface" to (a.onSurface to e.onSurface),
        "surfaceVariant" to (a.surfaceVariant to e.surfaceVariant),
        "onSurfaceVariant" to (a.onSurfaceVariant to e.onSurfaceVariant),
        "surfaceTint" to (a.surfaceTint to e.surfaceTint),
        "inverseSurface" to (a.inverseSurface to e.inverseSurface),
        "inverseOnSurface" to (a.inverseOnSurface to e.inverseOnSurface),
        "error" to (a.error to e.error),
        "onError" to (a.onError to e.onError),
        "errorContainer" to (a.errorContainer to e.errorContainer),
        "onErrorContainer" to (a.onErrorContainer to e.onErrorContainer),
        "outline" to (a.outline to e.outline),
        "outlineVariant" to (a.outlineVariant to e.outlineVariant),
        "scrim" to (a.scrim to e.scrim),
        "surfaceBright" to (a.surfaceBright to e.surfaceBright),
        "surfaceDim" to (a.surfaceDim to e.surfaceDim),
        "surfaceContainer" to (a.surfaceContainer to e.surfaceContainer),
        "surfaceContainerHigh" to (a.surfaceContainerHigh to e.surfaceContainerHigh),
        "surfaceContainerHighest" to (a.surfaceContainerHighest to e.surfaceContainerHighest),
        "surfaceContainerLow" to (a.surfaceContainerLow to e.surfaceContainerLow),
        "surfaceContainerLowest" to (a.surfaceContainerLowest to e.surfaceContainerLowest),
        "primaryFixed" to (a.primaryFixed to e.primaryFixed),
        "primaryFixedDim" to (a.primaryFixedDim to e.primaryFixedDim),
        "onPrimaryFixed" to (a.onPrimaryFixed to e.onPrimaryFixed),
        "onPrimaryFixedVariant" to (a.onPrimaryFixedVariant to e.onPrimaryFixedVariant),
        "secondaryFixed" to (a.secondaryFixed to e.secondaryFixed),
        "secondaryFixedDim" to (a.secondaryFixedDim to e.secondaryFixedDim),
        "onSecondaryFixed" to (a.onSecondaryFixed to e.onSecondaryFixed),
        "onSecondaryFixedVariant" to (a.onSecondaryFixedVariant to e.onSecondaryFixedVariant),
        "tertiaryFixed" to (a.tertiaryFixed to e.tertiaryFixed),
        "tertiaryFixedDim" to (a.tertiaryFixedDim to e.tertiaryFixedDim),
        "onTertiaryFixed" to (a.onTertiaryFixed to e.onTertiaryFixed),
        "onTertiaryFixedVariant" to (a.onTertiaryFixedVariant to e.onTertiaryFixedVariant),
    )

    private fun Color.hex(): String = toArgb().toUInt().toString(16)
}
