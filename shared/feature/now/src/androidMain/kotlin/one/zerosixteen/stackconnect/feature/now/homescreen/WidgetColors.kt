package one.zerosixteen.stackconnect.feature.now.homescreen

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.glance.GlanceTheme
import androidx.glance.color.ColorProvider
import androidx.glance.material3.ColorProviders
import androidx.glance.unit.ColorProvider
import one.zerosixteen.stackconnect.core.designsystem.theme.BrandDarkColorScheme
import one.zerosixteen.stackconnect.core.designsystem.theme.BrandLightColorScheme
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.designsystem.theme.extendedColors
import one.zerosixteen.stackconnect.core.model.HomeWidgetKind

private val lightStatus = extendedColors(BrandLightColorScheme.primary, isDark = false)
private val darkStatus = extendedColors(BrandDarkColorScheme.primary, isDark = true)

/** Before Android 12 there are no colors of the device: those of the app. */
private val brandColors = ColorProviders(light = BrandLightColorScheme, dark = BrandDarkColorScheme)

@Composable
internal fun WidgetTheme(content: @Composable () -> Unit) =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) GlanceTheme(content = content) else GlanceTheme(brandColors, content)

/** The same on every wallpaper: a color that means something must not follow it. */
internal val StatusTone.provider: ColorProvider
    @Composable get() = when (this) {
        StatusTone.SUCCESS -> ColorProvider(lightStatus.success.color, darkStatus.success.color)
        StatusTone.WARNING -> ColorProvider(lightStatus.warning.color, darkStatus.warning.color)
        StatusTone.INFO -> ColorProvider(lightStatus.info.color, darkStatus.info.color)
        StatusTone.MERGED -> ColorProvider(lightStatus.merged.color, darkStatus.merged.color)
        StatusTone.ERROR -> GlanceTheme.colors.error
        StatusTone.NEUTRAL -> GlanceTheme.colors.onSurfaceVariant
    }

internal val ProgressItem.Kind.color: ColorProvider
    get() = when (this) {
        ProgressItem.Kind.PHASED -> ColorProvider(Color(0xFF00796B), Color(0xFF5FD6C4))
        ProgressItem.Kind.ROLLOUT -> ColorProvider(lightStatus.info.color, darkStatus.info.color)
        ProgressItem.Kind.STOPPED -> ColorProvider(lightStatus.warning.color, darkStatus.warning.color)
    }

internal val starColor = ColorProvider(Color(0xFFB26A00), Color(0xFFFFC857))

/** Of the title and the picture of each widget, so that they are told apart on a home screen. */
internal val HomeWidgetKind.color: ColorProvider
    get() = when (this) {
        HomeWidgetKind.IN_REVIEW -> ColorProvider(Color(0xFF8A4300), Color(0xFFFFB782))
        HomeWidgetKind.AWAITING_RELEASE, HomeWidgetKind.FIREBASE_REALTIME -> ColorProvider(Color(0xFF0B57B5), Color(0xFFA9C7FF))
        HomeWidgetKind.RECENT_REVIEWS -> ColorProvider(Color(0xFF5F5700), Color(0xFFD5C94F))
        HomeWidgetKind.FIREBASE_ACTIVE_USERS -> ColorProvider(Color(0xFF7333B8), Color(0xFFDDB8FF))
        else -> ColorProvider(Color(0xFF146C2E), Color(0xFF80DA88))
    }
