package one.zerosixteen.stackconnect.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import one.zerosixteen.stackconnect.core.designsystem.chart.ChartColors
import one.zerosixteen.stackconnect.core.designsystem.icon.contentColorOn
import one.zerosixteen.stackconnect.core.designsystem.icon.style
import one.zerosixteen.stackconnect.core.model.ProviderType
import kotlin.test.Test
import kotlin.test.assertTrue

/** WCAG AA: 4.5:1 for text, 3:1 for icons and for the marks of a chart. */
class ContrastTest {
    private val schemes = listOf("light" to BrandLightColorScheme, "dark" to BrandDarkColorScheme)

    private fun ColorScheme.surfaces() = listOf(
        surface,
        surfaceContainerLowest,
        surfaceContainerLow,
        surfaceContainer,
        surfaceContainerHigh,
        surfaceContainerHighest,
    )

    @Test
    fun textOfTheSchemeIsReadable() = schemes.forEach { (name, s) ->
        s.surfaces().forEachIndexed { index, surface ->
            check("$name onSurface $index", s.onSurface, surface, TEXT)
            check("$name onSurfaceVariant $index", s.onSurfaceVariant, surface, TEXT)
            check("$name primary $index", s.primary, surface, TEXT)
            check("$name error $index", s.error, surface, TEXT)
        }
        listOf(
            s.onPrimary to s.primary,
            s.onPrimaryContainer to s.primaryContainer,
            s.onSecondary to s.secondary,
            s.onSecondaryContainer to s.secondaryContainer,
            s.onTertiary to s.tertiary,
            s.onTertiaryContainer to s.tertiaryContainer,
            s.onError to s.error,
            s.onErrorContainer to s.errorContainer,
            s.inverseOnSurface to s.inverseSurface,
            s.inversePrimary to s.inverseSurface,
        ).forEachIndexed { index, (text, background) -> check("$name pair $index", text, background, TEXT) }
        check("$name outline", s.outline, s.surface, ICON)
    }

    @Test
    fun meaningsAreReadable() = schemes.forEach { (name, scheme) ->
        val extended = extendedColors(scheme.primary, isDark = name == "dark")
        StatusTone.entries.forEach { tone ->
            val colors = tone.colors(scheme, extended)
            check("$name $tone container", colors.onContainer, colors.container, TEXT)
            if (tone != StatusTone.NEUTRAL) check("$name $tone filled", colors.onColor, colors.color, TEXT)
            // Highest is only behind disabled and tracked parts, never behind a status text.
            scheme.surfaces().dropLast(1).forEachIndexed { index, surface -> check("$name $tone text $index", colors.color, surface, TEXT) }
        }
    }

    @Test
    fun meaningsStayReadableWithTheColorsOfTheDevice() {
        // Wallpapers of every hue: only the primary color matters for the meanings.
        val hues = listOf(0xFFB3261E, 0xFF7D5700, 0xFF386A20, 0xFF006A6A, 0xFF6750A4, 0xFF984061)
        hues.forEach { hue ->
            listOf(false, true).forEach { isDark ->
                val e = extendedColors(Color(hue), isDark)
                listOf(e.success, e.warning, e.info, e.merged).forEachIndexed { index, c ->
                    check("${hue.toString(16)} $index container", c.onContainer, c.container, TEXT)
                    check("${hue.toString(16)} $index filled", c.onColor, c.color, TEXT)
                }
            }
        }
    }

    @Test
    fun linesOfCodeAreReadable() {
        listOf(DiffColors.Light to BrandLightColorScheme, DiffColors.Dark to BrandDarkColorScheme).forEach { (diff, scheme) ->
            listOf(diff.added, diff.removed, diff.hunk, diff.changed).forEachIndexed { index, pair ->
                check("diff mark $index", pair.text, pair.background, TEXT)
                check("diff code $index", scheme.onSurface, pair.background, TEXT)
                check("diff number $index", scheme.onSurfaceVariant, pair.background, TEXT)
            }
        }
        val themes = listOf(
            Triple(CodeColors.Light, DiffColors.Light, BrandLightColorScheme),
            Triple(CodeColors.Dark, DiffColors.Dark, BrandDarkColorScheme),
        )
        for ((code, diff, scheme) in themes) {
            listOf(code.keyword, code.string, code.number, code.comment).forEachIndexed { index, color ->
                for (background in listOf(diff.added.background, diff.removed.background, scheme.surface)) {
                    check("code part $index", color, background, TEXT)
                }
            }
        }
        listOf(AuditColors.Light, AuditColors.Dark).forEach { audit ->
            listOf(audit.blue, audit.orange, audit.purple, audit.green, audit.red).forEachIndexed { index, pair ->
                check("audit $index", pair.text, pair.background, TEXT)
            }
        }
        check("code block", CodeBlockColors.text, CodeBlockColors.background, TEXT)
    }

    @Test
    fun marksOnColoredTilesAreVisible() {
        val tiles = with(TileColors) { listOf(blue, green, orange, red, purple, pink, teal, indigo, yellow, gray) }
        tiles.forEachIndexed { index, tile -> check("tile $index", Color.White, tile, ICON) }
        ProviderType.entries.forEach { check(it.name, Color.White, it.style.color, ICON) }
        val services = listOf("GitHub", "Google", "Heroku", "Stripe", "Example Bank", "Acme", "Zeta", "Contoso", "Fabrikam")
        services.forEach { name -> issuerColor(name).let { check(name, contentColorOn(it), it, TEXT) } }
        with(WorkItemColors) { listOf(bug, story, task, feature, epic) }.forEachIndexed { index, color ->
            check("work item $index", contentColorOn(color), color, ICON)
        }
    }

    @Test
    fun seriesOfAChartAreVisible() {
        listOf(ChartColors.light to BrandLightColorScheme, ChartColors.dark to BrandDarkColorScheme).forEach { (colors, scheme) ->
            colors.forEachIndexed { index, color ->
                check("series $index", color, scheme.surfaceContainerLow, ICON)
                check("series $index on the screen", color, scheme.surface, ICON)
            }
        }
    }

    private fun check(what: String, foreground: Color, background: Color, minimum: Double) {
        val text = foreground.compositeOver(background).luminance() + FLARE
        val behind = background.luminance() + FLARE
        val ratio = maxOf(text, behind) / minOf(text, behind)
        assertTrue(ratio >= minimum, "$what: $ratio, needs $minimum")
    }

    private companion object {
        const val TEXT = 4.5
        const val ICON = 3.0
        const val FLARE = 0.05f
    }
}
