package one.zerosixteen.stackconnect.feature.now.homescreen

import android.content.Intent
import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.glance.ColorFilter.Companion.tint
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.components.Scaffold
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import one.zerosixteen.stackconnect.core.designsystem.component.PlatformGlyph
import one.zerosixteen.stackconnect.core.designsystem.theme.StatusTone
import one.zerosixteen.stackconnect.core.model.HomeWidgetKind
import one.zerosixteen.stackconnect.core.now.pinsFirebaseProject
import one.zerosixteen.stackconnect.feature.now.R

/** The sizes a widget is drawn for. Android picks the largest that fits, and again when the user resizes it. */
internal object WidgetSizes {
    val small = DpSize(110.dp, 110.dp)
    val medium = DpSize(250.dp, 110.dp)
    val large = DpSize(250.dp, 250.dp)

    fun of(kind: HomeWidgetKind): Set<DpSize> = if (kind.pinsFirebaseProject) setOf(small, medium) else setOf(medium, large)
}

/**
 * What a widget shows, whatever its size.
 *
 * @param onChoose opens the settings of this widget
 */
@Composable
internal fun WidgetContent(card: HomeScreenCard, icons: Map<HomeScreenApp, Bitmap>, onChoose: Action) = WidgetTheme {
    val size = LocalSize.current
    val isLarge = size.height >= WidgetSizes.large.height
    val isSmall = size.width < WidgetSizes.medium.width
    val tap = when (val tap = card.tap) {
        is HomeScreenTap.Open -> open(tap)
        HomeScreenTap.ChooseProject -> onChoose
    }
    Scaffold(
        modifier = GlanceModifier.clickable(tap),
        titleBar = { WidgetHeader(card, isSmall) },
        horizontalPadding = 12.dp,
    ) {
        // Without room for everything, the number goes first.
        val hasRoom = isLarge || (card.kind.pinsFirebaseProject && !(isSmall && isTextLarge()))
        val hasFooter = card.updated != null && hasRoom
        // A list goes on to the edge, where it is cut: there is more below.
        val isList = card.body is HomeScreenBody.Releases || card.body is HomeScreenBody.Reviews
        Column(GlanceModifier.fillMaxSize().padding(bottom = if (isList && !hasFooter) 0.dp else 12.dp)) {
            Box(GlanceModifier.fillMaxWidth().defaultWeight(), contentAlignment = Alignment.CenterStart) {
                when (val body = card.body) {
                    is HomeScreenBody.Message -> MessageBody(body, card.kind)
                    is HomeScreenBody.Releases -> ReleasesBody(body, icons, tap)
                    is HomeScreenBody.Reviews -> ReviewsBody(body, icons)
                    is HomeScreenBody.Realtime -> RealtimeBody(body, card.kind)
                    is HomeScreenBody.ActiveUsers -> ActiveUsersBody(body, card.kind)
                    is HomeScreenBody.Stability -> StabilityBody(body)
                }
            }
            if (hasFooter) SmallText(card.updated, GlanceModifier.padding(top = 4.dp))
        }
    }
}

/** Out of the composition too, for the rows. */
@Composable
internal fun open(tap: HomeScreenTap.Open): Action =
    actionStartActivity(Intent(Intent.ACTION_VIEW, tap.url.toUri()).setPackage(LocalContext.current.packageName))

@Composable
private fun WidgetHeader(card: HomeScreenCard, isSmall: Boolean) = Row(
    GlanceModifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (!isSmall || !card.kind.pinsFirebaseProject) {
        Icon(card.kind.picture, card.kind.color, 20.dp)
        Spacer(GlanceModifier.width(8.dp))
    }
    Column(GlanceModifier.defaultWeight()) {
        Text(card.title, style = TextStyle(card.kind.color, 14.sp, FontWeight.Medium), maxLines = if (isTextLarge()) 2 else 1)
        if (card.subject != null) SmallText(card.subject)
    }
    if (card.count != null) SmallText(card.count)
}

@Composable
private fun MessageBody(message: HomeScreenBody.Message, kind: HomeWidgetKind) = Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(message.icon.picture, kind.color, 24.dp)
    Spacer(GlanceModifier.width(8.dp))
    Text(message.text, style = TextStyle(GlanceTheme.colors.onSurface, 14.sp), maxLines = 4)
}

@Composable
private fun ReleasesBody(body: HomeScreenBody.Releases, icons: Map<HomeScreenApp, Bitmap>, onMore: Action) =
    LazyColumn(GlanceModifier.fillMaxSize()) {
        items(body.rows) { row -> ReleaseRow(row, icons[row.app]) }
        if (body.more != null) {
            item {
                Text(
                    body.more,
                    GlanceModifier.fillMaxWidth().clickable(onMore).padding(vertical = 12.dp),
                    TextStyle(GlanceTheme.colors.primary, 14.sp, FontWeight.Medium),
                )
            }
        }
    }

@Composable
private fun ReleaseRow(row: ReleaseItem, icon: Bitmap?) {
    val status = listOfNotNull(row.status, row.version?.let { "($it)" }).joinToString(" ")
    ItemRow(row.app, icon, row.open, listOfNotNull(row.name, row.platform?.spoken, status, row.progress?.day).joinToString(", ")) {
        NameLine(row.name, row.platform)
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (row.progress?.kind == ProgressItem.Kind.STOPPED) {
                Icon(R.drawable.widget_ic_pause_circle, row.progress.kind.color, 12.dp)
            } else {
                Icon(R.drawable.widget_dot, row.tone.provider, 8.dp)
            }
            Spacer(GlanceModifier.width(4.dp))
            SmallText(status, GlanceModifier.defaultWeight(), maxLines = if (isTextLarge()) 2 else 1, color = row.tone.provider)
            row.progress
                ?.day
                ?.takeIf { !isTextLarge() }
                ?.let { SmallText(it, GlanceModifier.padding(start = 4.dp)) }
        }
        row.progress
            ?.day
            ?.takeIf { isTextLarge() }
            ?.let { SmallText(it) }
        row.progress?.let {
            Spacer(GlanceModifier.height(4.dp))
            LinearProgressIndicator(
                it.share,
                GlanceModifier.fillMaxWidth().height(4.dp),
                color = it.kind.color,
                backgroundColor = GlanceTheme.colors.secondaryContainer,
            )
        }
    }
}

@Composable
private fun ReviewsBody(body: HomeScreenBody.Reviews, icons: Map<HomeScreenApp, Bitmap>) = LazyColumn(GlanceModifier.fillMaxSize()) {
    items(body.rows) { row -> ReviewRow(row, icons[row.app]) }
}

@Composable
private fun ReviewRow(row: ReviewItem, icon: Bitmap?) = ItemRow(
    row.app,
    icon,
    row.open,
    listOfNotNull(row.name, row.platform?.spoken, row.rating, row.text, row.reply).joinToString(", "),
) {
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(GlanceModifier.defaultWeight()) { NameLine(row.name, row.platform) }
        if (row.reply != null) {
            Icon(R.drawable.widget_ic_reply, StatusTone.SUCCESS.provider, 16.dp)
            Spacer(GlanceModifier.width(4.dp))
        }
        for (star in 1..STARS) {
            Icon(if (star <= row.stars) R.drawable.widget_ic_star_filled else R.drawable.widget_ic_star, starColor, 12.dp)
        }
    }
    if (row.text != null) SmallText(row.text, maxLines = if (LocalSize.current.height >= WidgetSizes.large.height) 2 else 1)
}

/** One thing to tap. A screen reader hears it as one, with [spoken]. */
@Composable
private fun ItemRow(app: HomeScreenApp, icon: Bitmap?, open: HomeScreenTap.Open, spoken: String, content: @Composable () -> Unit) = Row(
    GlanceModifier
        .fillMaxWidth()
        .clickable(open(open))
        .semantics { contentDescription = spoken }
        .padding(vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (icon == null) {
        Box(
            GlanceModifier
                .size(
                    ICON,
                ).background(ImageProvider(R.drawable.widget_app_icon), colorFilter = tint(GlanceTheme.colors.secondaryContainer)),
            contentAlignment = Alignment.Center,
        ) {
            val picture = if (app.isOfPlay) R.drawable.widget_ic_brand_android else R.drawable.widget_ic_image
            Icon(picture, GlanceTheme.colors.onSecondaryContainer, 20.dp)
        }
    } else {
        Image(ImageProvider(icon), contentDescription = null, GlanceModifier.size(ICON))
    }
    Spacer(GlanceModifier.width(12.dp))
    Column(GlanceModifier.defaultWeight()) { content() }
}

/** A package name has a dot, an id of App Store Connect is a number. */
private val HomeScreenApp.isOfPlay: Boolean get() = '.' in appId

@Composable
private fun NameLine(name: String, platform: PlatformGlyph?) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(name, style = TextStyle(GlanceTheme.colors.onSurface, 14.sp, FontWeight.Medium), maxLines = 1)
    if (platform != null) {
        Spacer(GlanceModifier.width(4.dp))
        Icon(platform.picture, GlanceTheme.colors.onSurfaceVariant, 14.dp)
    }
}

@Composable
private fun RealtimeBody(body: HomeScreenBody.Realtime, kind: HomeWidgetKind) {
    val isSmall = LocalSize.current.width < WidgetSizes.medium.width
    val hasBars = body.perMinute.isNotEmpty()
    if (isSmall) {
        Column {
            BigNumber(body.total, GlanceTheme.colors.onSurface)
            SmallText(body.caption, maxLines = 2)
            if (hasBars && !isTextLarge()) {
                Spacer(GlanceModifier.height(4.dp))
                Chart(kind, 18.dp) { width, height, _ -> WidgetCharts.bars(body.perMinute, width, height) }
            }
        }
    } else {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight()) {
                BigNumber(body.total, GlanceTheme.colors.onSurface)
                SmallText(body.caption, maxLines = 2)
            }
            if (hasBars) {
                Spacer(GlanceModifier.width(12.dp))
                Box(GlanceModifier.defaultWeight()) {
                    Chart(kind, 48.dp, part = 2) { width, height, _ -> WidgetCharts.bars(body.perMinute, width, height) }
                }
            }
        }
    }
}

@Composable
private fun ActiveUsersBody(body: HomeScreenBody.ActiveUsers, kind: HomeWidgetKind) = Column {
    val isSmall = LocalSize.current.width < WidgetSizes.medium.width
    if (isSmall) {
        BigNumber(body.daily, GlanceTheme.colors.onSurface)
        SmallText(body.caption, maxLines = 2)
        if (!isTextLarge()) {
            Sparkline(body.series, kind, 16.dp)
            SmallText(body.others, maxLines = 2)
        }
    } else {
        Row(GlanceModifier.fillMaxWidth()) {
            body.columns.forEach { (title, value) ->
                Column(GlanceModifier.defaultWeight().semantics { contentDescription = "$title, $value" }) {
                    SmallText(title)
                    BigNumber(value, kind.color, isMain = false)
                }
            }
        }
        if (!isTextLarge()) Sparkline(body.series, kind, 24.dp)
    }
}

@Composable
private fun Sparkline(series: List<Long>, kind: HomeWidgetKind, height: Dp) {
    if (series.isEmpty()) return
    Spacer(GlanceModifier.height(4.dp))
    Chart(kind, height) { width, pixels, density -> WidgetCharts.line(series, width, pixels, stroke = 2 * density) }
}

@Composable
private fun StabilityBody(body: HomeScreenBody.Stability) = Row(verticalAlignment = Alignment.CenterVertically) {
    val isSmall = LocalSize.current.width < WidgetSizes.medium.width
    val color = body.tone.provider
    val picture = when (body.tone) {
        StatusTone.SUCCESS -> R.drawable.widget_ic_verified_user
        StatusTone.WARNING -> R.drawable.widget_ic_warning
        else -> R.drawable.widget_ic_error
    }
    if (!isSmall) {
        Icon(picture, color, 40.dp)
        Spacer(GlanceModifier.width(12.dp))
    }
    Column {
        BigNumber(body.rate, color)
        SmallText(body.caption, maxLines = 2)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isSmall) {
                Icon(picture, color, 14.dp)
                Spacer(GlanceModifier.width(4.dp))
            }
            Text(body.level, style = TextStyle(color, 12.sp, FontWeight.Medium), maxLines = 1)
        }
    }
}

/** @param part of how many columns it has one. The picture is stretched to the width that is there. */
@Composable
private fun Chart(kind: HomeWidgetKind, height: Dp, part: Int = 1, draw: (width: Int, height: Int, density: Float) -> Bitmap) {
    val density = LocalContext.current.resources.displayMetrics.density
    val width = (LocalSize.current.width - 24.dp) / part
    val picture = draw((width.value * density).toInt(), (height.value * density).toInt(), density)
    Image(
        ImageProvider(picture),
        contentDescription = null,
        GlanceModifier.fillMaxWidth().height(height),
        contentScale = ContentScale.FillBounds,
        colorFilter = tint(kind.color),
    )
}

/** It grows with the text size only as far as there is room: it is large already, and must never be cut. */
@Composable
private fun BigNumber(text: String, color: ColorProvider, isMain: Boolean = true) {
    val isSmall = LocalSize.current.width < WidgetSizes.medium.width
    val size = when {
        !isMain -> 22
        text.length > LONG_NUMBER -> 20
        isSmall -> 28
        else -> 32
    }
    val scale = LocalContext.current.resources.configuration.fontScale
    Text(text, style = TextStyle(color, (size * minOf(scale, MAX_NUMBER_SCALE) / scale).sp, FontWeight.Bold), maxLines = 1)
}

@Composable
private fun isTextLarge() = LocalContext.current.resources.configuration.fontScale > MAX_NUMBER_SCALE

@Composable
private fun SmallText(
    text: String,
    modifier: GlanceModifier = GlanceModifier,
    maxLines: Int = 1,
    color: ColorProvider = GlanceTheme.colors.onSurfaceVariant,
) = Text(text, modifier, TextStyle(color, 12.sp), maxLines)

@Composable
private fun Icon(
    @DrawableRes picture: Int,
    color: ColorProvider,
    size: Dp,
) =
    Image(ImageProvider(picture), contentDescription = null, GlanceModifier.size(size), colorFilter = tint(color))

private val HomeWidgetKind.picture: Int
    get() = when (this) {
        HomeWidgetKind.IN_REVIEW -> R.drawable.widget_ic_search

        HomeWidgetKind.AWAITING_RELEASE -> R.drawable.widget_ic_send

        HomeWidgetKind.RECENT_REVIEWS -> R.drawable.widget_ic_reviews

        HomeWidgetKind.FIREBASE_REALTIME -> R.drawable.widget_ic_sensors

        HomeWidgetKind.FIREBASE_ACTIVE_USERS -> R.drawable.widget_ic_group

        // The shield is the answer, next to the number.
        else -> R.drawable.widget_ic_bar_chart_filled
    }

private val HomeScreenBody.Message.Icon.picture: Int
    get() = when (this) {
        HomeScreenBody.Message.Icon.NOTHING -> R.drawable.widget_ic_check_circle
        HomeScreenBody.Message.Icon.CONNECT -> R.drawable.widget_ic_person_alert
        HomeScreenBody.Message.Icon.OPEN_APP -> R.drawable.widget_ic_open_in_new
        HomeScreenBody.Message.Icon.CHOOSE -> R.drawable.widget_ic_touch_app
        HomeScreenBody.Message.Icon.MISSING -> R.drawable.widget_ic_folder
        HomeScreenBody.Message.Icon.LOCKED -> R.drawable.widget_ic_lock
        HomeScreenBody.Message.Icon.NO_DATA -> R.drawable.widget_ic_bar_chart_filled
    }

private val PlatformGlyph.picture: Int
    get() = when (this) {
        PlatformGlyph.APPLE -> R.drawable.widget_ic_smartphone
        PlatformGlyph.MAC -> R.drawable.widget_ic_desktop_windows
        PlatformGlyph.TV -> R.drawable.widget_ic_tv
        PlatformGlyph.VISION -> R.drawable.widget_ic_head_mounted_device
        PlatformGlyph.ANDROID -> R.drawable.widget_ic_brand_android
    }

/** Names, which no language translates. */
private val PlatformGlyph.spoken: String
    get() = when (this) {
        PlatformGlyph.APPLE -> "iOS"
        PlatformGlyph.MAC -> "macOS"
        PlatformGlyph.TV -> "tvOS"
        PlatformGlyph.VISION -> "visionOS"
        PlatformGlyph.ANDROID -> "Android"
    }

private val ICON = 36.dp
private const val STARS = 5
private const val LONG_NUMBER = 7
private const val MAX_NUMBER_SCALE = 1.3f
