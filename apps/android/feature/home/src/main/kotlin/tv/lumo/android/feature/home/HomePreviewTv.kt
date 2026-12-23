package tv.lumo.android.feature.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import tv.lumo.android.core.data.model.Channel
import tv.lumo.android.core.data.model.ContinueItem
import tv.lumo.android.core.data.model.EpgProgramme
import tv.lumo.android.core.data.model.Series
import tv.lumo.android.core.data.model.VodItem
import tv.lumo.android.core.data.model.WatchlistEntry
import tv.lumo.android.core.data.model.WatchlistType
import tv.lumo.android.core.designsystem.theme.LumoBrush
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoMotion
import tv.lumo.android.core.designsystem.theme.LumoTvSpacing
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * What the preview zone at the head of the television's home says about the
 * card under the remote (S18-05, `.preview` in `docs/design/prototypes/tv/`).
 *
 * Built from what the card already holds — no request per card. A listing has no
 * synopsis (`VodItem.plot` is null until a film is opened), so [synopsis] is often
 * absent, and the zone simply has one line less: never a placeholder.
 *
 * @param kicker the line above the title: what it is, and its year.
 * @param live a channel: the kicker carries the live badge.
 * @param line under the title: the episode, the channel and its time slot.
 * @param fraction how far in, for a bar; null for none.
 * @param progressLabel beside the bar: what is left.
 * @param artUrl drawn faded behind the right of the zone, when there is one.
 */
@Immutable
internal data class HomePreview(
    val key: String,
    val title: String,
    val kicker: String? = null,
    val live: Boolean = false,
    val line: String? = null,
    val fraction: Float? = null,
    val progressLabel: String? = null,
    val synopsis: String? = null,
    val artUrl: String? = null,
)

@Composable
internal fun continuePreviewOf(item: ContinueItem): HomePreview {
    val view = continueCardOf(item)
    return when (item) {
        is ContinueItem.Film -> {
            val film = item.resume.film
            val progress = item.resume.progress
            HomePreview(
                key = item.key,
                title = film.name,
                kicker = kickerOf(stringResource(R.string.feature_home_preview_film), film.year),
                line = film.rating,
                fraction = view.fraction,
                progressLabel = remainingLabel(progress.positionMs, progress.durationMs),
                synopsis = film.plot,
                artUrl = film.posterUrl,
            )
        }

        is ContinueItem.Show -> {
            val series = item.resume.series
            val episode = item.resume.episode
            HomePreview(
                key = item.key,
                title = series.name,
                kicker = kickerOf(stringResource(R.string.feature_home_preview_series), series.year),
                line = listOfNotNull(view.subtitle, episode.name).joinToString(" · ").ifEmpty { null },
                fraction = view.fraction,
                progressLabel = remainingLabel(
                    item.resume.positionMs,
                    episode.durationSeconds?.let { it * MILLIS_PER_SECOND },
                ),
                synopsis = episode.plot ?: series.plot,
                artUrl = series.posterUrl,
            )
        }

        is ContinueItem.Unavailable -> HomePreview(
            key = item.key,
            title = view.title,
            line = view.subtitle,
        )
    }
}

@Composable
internal fun watchlistPreviewOf(entry: WatchlistEntry): HomePreview = HomePreview(
    key = watchlistKey(entry.id),
    title = entry.title,
    kicker = stringResource(
        when (entry.type) {
            WatchlistType.Film -> R.string.feature_home_preview_film
            WatchlistType.Series -> R.string.feature_home_preview_series
        },
    ),
    line = if (entry.available) {
        stringResource(R.string.feature_home_preview_in_list)
    } else {
        stringResource(R.string.feature_home_preview_unavailable)
    },
    artUrl = entry.posterUrl,
)

/** A film or a series of the catalogue rails (S18-05): what a listing says of it. */
@Composable
internal fun filmPreviewOf(film: VodItem): HomePreview = HomePreview(
    key = filmKey(film.id),
    title = film.name,
    kicker = kickerOf(stringResource(R.string.feature_home_preview_film), film.year),
    line = film.rating,
    synopsis = film.plot,
    artUrl = film.posterUrl,
)

@Composable
internal fun seriesPreviewOf(series: Series): HomePreview = HomePreview(
    key = seriesKey(series.id),
    title = series.name,
    kicker = kickerOf(stringResource(R.string.feature_home_preview_series), series.year),
    line = series.rating,
    synopsis = series.plot,
    artUrl = series.posterUrl,
)

@Composable
internal fun channelPreviewOf(key: String, channel: Channel, onAir: EpgProgramme?, now: Instant): HomePreview {
    val number = channel.number?.let { "%03d".format(it) }
    if (onAir == null) {
        return HomePreview(key = key, title = channel.name, kicker = number, live = true)
    }
    val slot = stringResource(R.string.feature_home_preview_until, clockOf(onAir.endsAt))
    return HomePreview(
        key = key,
        title = onAir.title,
        kicker = listOfNotNull(number, onAir.category).joinToString(" · ").ifEmpty { null },
        live = true,
        line = "${channel.name} · $slot",
        fraction = programmeFraction(onAir, now),
        synopsis = onAir.description,
    )
}

/**
 * The preview zone: kicker, title, a line, progress, a synopsis, and the art
 * faded in behind the right two thirds. With nothing focused yet, the screen's
 * title. Cross-fades between cards in `base`, the prototype's timing.
 */
@Composable
internal fun HomePreviewZone(preview: HomePreview?, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = preview,
        transitionSpec = {
            fadeIn(tween(LumoMotion.BaseMillis, easing = LumoMotion.Ease)) togetherWith
                fadeOut(tween(LumoMotion.FastMillis, easing = LumoMotion.Ease))
        },
        contentKey = { it?.key },
        label = "homePreview",
        modifier = modifier
            .fillMaxWidth()
            .height(PREVIEW_HEIGHT),
    ) { shown ->
        Box(modifier = Modifier.fillMaxSize()) {
            shown?.artUrl?.let { art -> PreviewArt(art) }
            if (shown == null) {
                Text(
                    text = stringResource(R.string.feature_home_title),
                    style = MaterialTheme.typography.displayMedium,
                    color = LumoColors.OnDark,
                    modifier = Modifier.padding(start = LumoTvSpacing.lg, top = LumoTvSpacing.lg),
                )
            } else {
                PreviewInfo(shown)
            }
        }
    }
}

@Composable
private fun PreviewArt(url: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(ART_WIDTH_FRACTION),
        ) {
            AsyncImage(
                model = url,
                // Decorative: the title is written beside it.
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            // Ink from the left and from the bottom, so the text reads over any
            // artwork and the rows below start on the canvas, not on a picture.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0f to LumoColors.Ink,
                            0.45f to LumoColors.Ink.copy(alpha = 0.6f),
                            1f to LumoColors.Ink.copy(alpha = 0.15f),
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.55f to LumoColors.Ink.copy(alpha = 0f),
                            1f to LumoColors.Ink,
                        ),
                    ),
            )
        }
    }
}

@Composable
private fun PreviewInfo(preview: HomePreview) {
    Column(
        modifier = Modifier
            .padding(start = LumoTvSpacing.lg, top = LumoTvSpacing.lg)
            .widthIn(max = INFO_WIDTH),
        verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.xs),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (preview.live) {
                Text(
                    text = stringResource(R.string.feature_home_preview_live),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = LumoColors.OnAccent,
                    modifier = Modifier
                        .background(LumoColors.Error, RoundedCornerShape(3.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
            preview.kicker?.let { kicker ->
                Text(
                    text = kicker.uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = LumoColors.OnDarkMuted,
                    maxLines = 1,
                )
            }
        }
        Text(
            text = preview.title,
            style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.SemiBold),
            color = LumoColors.OnDark,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        preview.line?.let { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Normal),
                color = LumoColors.OnDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (preview.fraction != null || preview.progressLabel != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                preview.fraction?.let { ProgressBar(it) }
                preview.progressLabel?.let { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                        color = LumoColors.OnDarkMuted,
                    )
                }
            }
        }
        preview.synopsis?.let { synopsis ->
            Text(
                text = synopsis,
                style = MaterialTheme.typography.bodyLarge,
                color = LumoColors.OnDarkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** How far in: the progress track of the prototype, in the brand gradient (one of its three uses). */
@Composable
internal fun ProgressBar(fraction: Float, modifier: Modifier = Modifier, width: Dp = BAR_WIDTH) {
    Box(
        modifier = modifier
            .width(width)
            .height(BAR_HEIGHT)
            .background(LumoColors.SurfaceRaised, RoundedCornerShape(BAR_HEIGHT)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(LumoBrush.Brand, RoundedCornerShape(BAR_HEIGHT)),
        )
    }
}

private fun kickerOf(kind: String, year: Int?): String = listOfNotNull(kind, year?.toString()).joinToString(" · ")

@Composable
private fun remainingLabel(positionMs: Long, durationMs: Long?): String? {
    if (durationMs == null || durationMs <= positionMs || positionMs <= 0L) return null
    val minutes = ((durationMs - positionMs) / MILLIS_PER_MINUTE).toInt().coerceAtLeast(1)
    return stringResource(R.string.feature_home_preview_remaining, minutes)
}

private fun programmeFraction(programme: EpgProgramme, now: Instant): Float? {
    val total = programme.endsAt.toEpochMilli() - programme.startsAt.toEpochMilli()
    if (total <= 0L) return null
    return ((now.toEpochMilli() - programme.startsAt.toEpochMilli()).toFloat() / total).coerceIn(0f, 1f)
}

private val CLOCK = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

private fun clockOf(instant: Instant): String = CLOCK.format(instant.atZone(ZoneId.systemDefault()))

// The prototype in pixels of a 1080p frame, halved: the zone is 560–640 px tall,
// its text 980 px wide, the art covers the right 70 %, the bar 320 × 6 px.
private val PREVIEW_HEIGHT = 200.dp
private val INFO_WIDTH = 490.dp
private const val ART_WIDTH_FRACTION = 0.7f
private val BAR_WIDTH = 160.dp
private val BAR_HEIGHT = 3.dp
private const val MILLIS_PER_SECOND = 1_000L
private const val MILLIS_PER_MINUTE = 60_000L
