package tv.lumo.android.feature.live

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.SubcomposeAsyncImage
import kotlinx.coroutines.delay
import tv.lumo.android.core.data.model.Category
import tv.lumo.android.core.data.model.Channel
import tv.lumo.android.core.data.model.EpgProgramme
import tv.lumo.android.core.data.model.FavoriteGroup
import tv.lumo.android.core.designsystem.theme.LumoBrush
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoFocus
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.theme.LumoTvSpacing
import tv.lumo.android.core.designsystem.theme.LumoMotion
import tv.lumo.android.core.designsystem.tv.TvKeyHint
import tv.lumo.android.core.designsystem.tv.lumoTvControlFocus
import tv.lumo.android.core.designsystem.tv.lumoTvOnControl
import tv.lumo.android.core.designsystem.tv.tvHoldOkHint
import tv.lumo.android.core.designsystem.tv.tvKeyHints
import tv.lumo.android.core.designsystem.tv.tvMenuHint
import tv.lumo.android.core.designsystem.tv.tvOkHint
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.absoluteValue
import tv.lumo.android.core.designsystem.R as DesignR

// ---- the categories, in the prototype's order (pure) --------------------------

/**
 * One entry of the Direct's category column (S19-01, `.live-cats`).
 *
 * @param count drawn on the right, when known.
 */
@Immutable
internal sealed interface LiveCategory {
    val key: String
    val filter: CatalogueFilter
    val count: Int?

    data class Favorites(val group: FavoriteGroup, override val count: Int) : LiveCategory {
        override val key: String get() = "group:${group.id}"
        override val filter: CatalogueFilter get() = CatalogueFilter.Group(group.id)
    }

    data class Recent(override val count: Int) : LiveCategory {
        override val key: String get() = "recent"
        override val filter: CatalogueFilter get() = CatalogueFilter.Recent
    }

    data class All(override val count: Int?) : LiveCategory {
        override val key: String get() = "all"
        override val filter: CatalogueFilter get() = CatalogueFilter.All
    }

    data class Source(val category: Category) : LiveCategory {
        override val key: String get() = "category:${category.id}"
        override val filter: CatalogueFilter get() = CatalogueFilter.Category(category.id)
        override val count: Int? get() = category.channelCount
    }
}

/**
 * The column, top to bottom, as the prototype orders it: **favourites first**
 * (each group of the account that holds a channel), **Recent** when there is
 * any, **All channels**, then **the source's categories** with their count.
 *
 * "All" is counted only when every category is: a sum with a hole in it would
 * be a wrong number on the one line that claims to be the total.
 */
internal fun liveCategoriesOf(state: LiveState): List<LiveCategory> = buildList {
    state.groupsWithChannels.forEach { group ->
        add(LiveCategory.Favorites(group, state.favorites.count { it.groupId == group.id }))
    }
    if (state.recent.isNotEmpty()) add(LiveCategory.Recent(state.recent.size))
    val counts = state.categories.map { it.channelCount }
    add(LiveCategory.All(if (counts.isNotEmpty() && counts.all { it != null }) counts.sumOf { it ?: 0 } else null))
    state.categories.forEach { add(LiveCategory.Source(it)) }
}

/**
 * The first visible row that keeps the focused one **fourth** in the list
 * (`scrollList` in `live.js`): three channels above it say where one is, the
 * rest of the column what comes next.
 */
internal fun listTopFor(focusedIndex: Int): Int = (focusedIndex - ROWS_ABOVE_FOCUS).coerceAtLeast(0)

/** The programmes after the one on at [now], earliest first: the preview's "next" lines. */
internal fun upcomingProgrammes(programmes: List<EpgProgramme>, now: Instant, count: Int = 2): List<EpgProgramme> =
    programmes.filter { it.startsAt >= now }.sortedBy { it.startsAt }.take(count)

/**
 * What stands for a channel that advertises no logo: up to two letters of its
 * name. Generated, never a picture — Lumo ships no artwork of its own (AGENTS.md §1).
 */
internal fun channelInitials(name: String): String {
    val words = name.split(' ', '-', '_', '.', '|', ':').filter { word -> word.any { it.isLetterOrDigit() } }
    val letters = when {
        words.size >= 2 -> "${words[0].first { it.isLetterOrDigit() }}${words[1].first { it.isLetterOrDigit() }}"
        words.size == 1 -> words[0].filter { it.isLetterOrDigit() }.take(2)
        else -> "?"
    }
    return letters.uppercase()
}

// ---- the category column -------------------------------------------------------

/**
 * The left column. A category **filters as soon as it holds the focus**, after a
 * short rest so that walking past six of them asks for one list, not six — the
 * prototype's exception to "focus is not selection", for a filter that is cheap
 * to apply. `RIGHT` enters the list; coming back with `LEFT` lands on the open
 * category.
 *
 * @param toList the list's current row, where `RIGHT` goes — not the search
 * field above the list, which is level with the first categories and would open
 * the keyboard. Null while the list has no row: the geometric search applies.
 * @param selectedRequester carried by the open category: the rows send `LEFT`
 * to it, so the column is entered on the open category and not on the one
 * level with the row.
 */
@Composable
internal fun LiveCategoryColumn(
    entries: List<LiveCategory>,
    selected: CatalogueFilter,
    onSelect: (CatalogueFilter) -> Unit,
    toList: FocusRequester?,
    selectedRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.focusGroup(),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        contentPadding = PaddingValues(vertical = LumoTvSpacing.xs, horizontal = LumoTvSpacing.xs),
    ) {
        items(entries, key = { it.key }) { entry ->
            CategoryRow(
                label = entry.label(),
                count = entry.count,
                selected = entry.filter == selected,
                onSelect = { if (entry.filter != selected) onSelect(entry.filter) },
                modifier = Modifier
                    .then(if (entry.filter == selected) Modifier.focusRequester(selectedRequester) else Modifier)
                    .focusProperties { if (toList != null) right = toList },
            )
        }
    }
}

@Composable
internal fun LiveCategory.label(): String = when (this) {
    is LiveCategory.Favorites -> group.displayName()
    is LiveCategory.Recent -> stringResource(R.string.feature_live_recent)
    is LiveCategory.All -> stringResource(R.string.feature_live_all_channels_category)
    is LiveCategory.Source -> category.name
}

/**
 * The preview's picture (S19-02), handed in by the screen so that this file
 * knows nothing of the player: [surface] draws the video, [showing] says a first
 * frame is there and the logo can go.
 */
internal class LivePreviewVideo(
    val showing: Boolean,
    val surface: @Composable (Modifier) -> Unit,
)

/** `.pv-msg` of the prototype: offline, or a preview that could not start. */
@Composable
private fun PreviewMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 11.sp),
        color = LumoColors.OnDarkMuted,
    )
}

/** `.pv-tag` of the prototype: « Aperçu », over the picture, so a muted image is not taken for a frozen one. */
@Composable
private fun PreviewTag(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.feature_live_preview_tag),
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 8.sp),
        color = LumoColors.OnDark,
        modifier = modifier
            .padding(start = 8.dp, top = 7.dp)
            .background(LumoColors.Ink.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

/** `.cat` of the prototype: the open one cyan with the brand bar, the focused one the light fill. */
@Composable
private fun CategoryRow(
    label: String,
    count: Int?,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    LaunchedEffect(focused) {
        if (focused) {
            delay(CATEGORY_FOLLOW_MILLIS)
            onSelect()
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(CATEGORY_HEIGHT)
            .onFocusChanged { focused = it.isFocused }
            .tvKeyHints(
                listOf(
                    TvKeyHint("▲▼", stringResource(DesignR.string.lumo_tv_hint_category)),
                    TvKeyHint("▶", stringResource(DesignR.string.lumo_tv_hint_channels)),
                ),
            )
            .lumoTvControlFocus(
                focused,
                shape = CATEGORY_SHAPE,
                rest = if (selected) LumoColors.Surface else Color.Transparent,
                scale = LumoFocus.RowScale,
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(15.dp)
                .background(if (selected && !focused) LumoBrush.BrandVertical else SolidTransparent, RoundedCornerShape(2.dp)),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.Normal),
            color = when {
                focused -> lumoTvOnControl(true, LumoColors.OnDark)
                selected -> LumoColors.Accent
                else -> LumoColors.OnDarkMuted
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp),
        )
        count?.let {
            Text(
                text = it.toString(),
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace, fontSize = 9.sp),
                color = lumoTvOnControl(focused, LumoColors.OnDarkMuted, muted = true),
                modifier = Modifier.padding(end = 10.dp),
            )
        }
    }
}

// ---- one row of the channel list -----------------------------------------------

/**
 * `.ch-row` of the prototype: number, logo, name and ★, the programme on air
 * and how far in — or "No programme listed". A null [channel] is a window Paging
 * has not loaded yet: drawn at full height, never a target (S9-04-03).
 *
 * @param dimmed Lumo cannot be reached: the row is greyed, and `OK` explains
 * instead of starting a stream that cannot start.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChannelRow(
    channel: Channel?,
    onAir: EpgProgramme?,
    now: Instant,
    favorited: Boolean,
    dimmed: Boolean,
    onFocused: (Channel) -> Unit,
    onPlay: (Channel) -> Unit,
    onFavorite: (Channel) -> Unit,
    toCategories: FocusRequester?,
    requester: FocusRequester?,
    modifier: Modifier = Modifier,
    onSchedule: ((Channel) -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .focusProperties { if (toCategories != null) left = toCategories }
            // Menu: « Programme de la chaîne » (S19-05).
            .onKeyEvent { event ->
                val schedule = onSchedule
                if (schedule == null || channel == null || event.key != Key.Menu) return@onKeyEvent false
                if (event.type == KeyEventType.KeyUp) schedule(channel)
                true
            }
            .fillMaxWidth()
            .height(ROW_HEIGHT)
            .alpha(if (dimmed) if (focused) 0.8f else 0.45f else 1f)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused && channel != null) onFocused(channel)
            }
            .tvKeyHints(
                listOf(
                    tvOkHint(stringResource(DesignR.string.lumo_tv_hint_watch)),
                    tvHoldOkHint(stringResource(DesignR.string.lumo_tv_hint_favourite_groups)),
                    TvKeyHint("◀", stringResource(DesignR.string.lumo_tv_hint_categories)),
                ) + listOfNotNull(
                    onSchedule?.let { tvMenuHint(stringResource(R.string.feature_live_tv_key_schedule)) },
                ),
            )
            .lumoTvControlFocus(focused, shape = ROW_SHAPE, rest = LumoColors.Surface, scale = LumoFocus.RowScale)
            .then(if (requester != null) Modifier.focusRequester(requester) else Modifier)
            .combinedClickable(
                enabled = channel != null,
                interactionSource = interactionSource,
                indication = null,
                onLongClick = { channel?.let(onFavorite) },
                onLongClickLabel = stringResource(R.string.feature_live_tv_favorite_hint),
            ) { channel?.let(onPlay) }
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = channel?.number?.let { "%03d".format(it) }.orEmpty(),
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp),
            color = lumoTvOnControl(focused, LumoColors.OnDarkMuted, muted = true),
            maxLines = 1,
            modifier = Modifier.width(26.dp),
        )
        channel?.let { ChannelLogo(it, size = ROW_LOGO) } ?: Box(modifier = Modifier.size(ROW_LOGO))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = channel?.name.orEmpty(),
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    color = lumoTvOnControl(focused, LumoColors.OnDark),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (favorited) {
                    Text(
                        text = " ★",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.sp),
                        color = LumoColors.AccentViolet,
                    )
                }
            }
            if (channel != null) {
                Text(
                    text = onAir?.title ?: stringResource(R.string.feature_live_no_programme),
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Normal),
                    color = lumoTvOnControl(focused, LumoColors.OnDarkMuted, muted = true),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            onAir?.let { programme ->
                ProgrammeBar(
                    fraction = fractionOf(programme, now),
                    track = if (focused) LumoColors.OnAccent.copy(alpha = 0.2f) else LumoColors.SurfaceRaised,
                    modifier = Modifier
                        .padding(top = 3.dp)
                        .fillMaxWidth(),
                )
            }
        }
    }
}

// ---- the preview ---------------------------------------------------------------

/**
 * The right column (`.ch-preview`): the picture's place, then the channel's
 * number, category and quality, what is on with its slot and what is left, its
 * summary, and the two programmes after it. The picture is the channel's logo,
 * then its muted video once the focus has rested on it (S19-02).
 */
@Composable
internal fun ChannelPreview(
    channel: Channel?,
    categoryName: String?,
    onAir: EpgProgramme?,
    upcoming: List<EpgProgramme>,
    now: Instant,
    offline: Boolean,
    modifier: Modifier = Modifier,
    previewUnavailable: Boolean = false,
    video: LivePreviewVideo? = null,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.xs)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(LumoTvShapes.medium)
                .background(LumoColors.Surface),
            contentAlignment = Alignment.Center,
        ) {
            when {
                offline -> PreviewMessage(stringResource(R.string.feature_live_preview_offline))
                previewUnavailable -> PreviewMessage(stringResource(R.string.feature_live_preview_unavailable))
                else -> {
                    // The surface first, under the logo, and kept: it is ready by
                    // the time the first frame arrives, and the logo goes then,
                    // faded as the prototype's `fade` (S19-02).
                    video?.let { it.surface(Modifier.fillMaxSize()) }
                    val showing = video?.showing == true
                    val logoAlpha by animateFloatAsState(
                        targetValue = if (showing) 0f else 1f,
                        animationSpec = tween(LumoMotion.BaseMillis, easing = LumoMotion.Ease),
                        label = "previewLogo",
                    )
                    if (logoAlpha > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(logoAlpha)
                                .background(LumoColors.Surface),
                            contentAlignment = Alignment.Center,
                        ) {
                            channel?.let { ChannelLogo(it, size = PREVIEW_LOGO) }
                        }
                    }
                    if (showing) PreviewTag(Modifier.align(Alignment.TopStart))
                }
            }
        }
        if (channel == null) return@Column

        Text(
            text = listOfNotNull(
                channel.number?.let { "%03d".format(it) },
                channel.name,
                categoryName,
                channel.quality,
            ).joinToString(" · "),
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.sp),
            color = LumoColors.OnDarkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = LumoTvSpacing.sm),
        )
        Text(
            text = onAir?.title ?: channel.name,
            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
            color = LumoColors.OnDark,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (onAir == null) {
            Text(
                text = stringResource(R.string.feature_live_preview_no_guide),
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 11.sp),
                color = LumoColors.OnDarkMuted,
            )
            return@Column
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // One line whatever the clock format: a 12-hour slot is twice as
            // long as a 24-hour one, and the bar is what gives way, not the text.
            Text(
                text = "${clockOf(onAir.startsAt)} – ${clockOf(onAir.endsAt)}",
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp),
                color = LumoColors.OnDarkMuted,
                maxLines = 1,
                softWrap = false,
            )
            ProgrammeBar(
                fraction = fractionOf(onAir, now),
                // The prototype's 80 dp, shortened only when the line is full.
                modifier = Modifier
                    .weight(1f, fill = false)
                    .width(80.dp),
            )
            val left = Duration.between(now, onAir.endsAt).toMinutes().coerceAtLeast(0)
            Text(
                text = stringResource(R.string.feature_live_preview_left, left.toInt()),
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 10.sp),
                color = LumoColors.OnDarkMuted,
                maxLines = 1,
                softWrap = false,
            )
        }
        onAir.description?.takeIf { it.isNotBlank() }?.let { description ->
            Text(
                text = description,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 11.sp, lineHeight = 16.sp),
                color = LumoColors.OnDarkMuted,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        upcoming.forEach { programme ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = clockOf(programme.startsAt),
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp),
                    color = LumoColors.OnDarkMuted,
                )
                Text(
                    text = programme.title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 11.sp),
                    color = LumoColors.OnDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ---- shared pieces ---------------------------------------------------------------

/**
 * The channel's own logo (`logo_url`), or its initials on a colour drawn from
 * its name — the same channel always gets the same colour.
 */
@Composable
internal fun ChannelLogo(channel: Channel, size: Dp) {
    val shape = RoundedCornerShape(size * LOGO_RADIUS_RATIO)
    val plate: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(plateColourOf(channel.name)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = channelInitials(channel.name),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = (size.value * 0.3f).sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = LumoColors.OnDark,
                maxLines = 1,
            )
        }
    }
    val url = channel.logoUrl
    if (url == null) {
        plate()
        return
    }
    SubcomposeAsyncImage(
        model = url,
        // Decorative: the name is written beside it.
        contentDescription = null,
        contentScale = ContentScale.Fit,
        loading = { plate() },
        error = { plate() },
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(LumoColors.SurfaceRaised),
    )
}

/** The progress of a programme: the brand gradient over a track. */
@Composable
internal fun ProgrammeBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    track: Color = LumoColors.SurfaceRaised,
) {
    Box(
        modifier = modifier
            .height(2.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(track),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .background(LumoBrush.Brand),
        )
    }
}

internal fun fractionOf(programme: EpgProgramme, now: Instant): Float {
    val total = Duration.between(programme.startsAt, programme.endsAt).toMillis()
    if (total <= 0L) return 0f
    return Duration.between(programme.startsAt, now).toMillis().toFloat() / total
}

private val CLOCK = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

private fun clockOf(instant: Instant): String = CLOCK.format(instant.atZone(ZoneId.systemDefault()))

private val PLATE_COLOURS = listOf(
    Color(0xFF3B3561), Color(0xFF29475A), Color(0xFF4A3550),
    Color(0xFF2F4A3E), Color(0xFF4F3F2C), Color(0xFF34405F),
)

private fun plateColourOf(name: String): Color = PLATE_COLOURS[name.hashCode().absoluteValue % PLATE_COLOURS.size]

private val SolidTransparent = androidx.compose.ui.graphics.SolidColor(Color.Transparent)

// The prototype in pixels of a 1080p frame, halved (S18-01).
private val CATEGORY_HEIGHT = 31.dp
private val CATEGORY_SHAPE = RoundedCornerShape(9.dp)
private val ROW_HEIGHT = 48.dp
private val ROW_SHAPE = RoundedCornerShape(10.dp)
private val ROW_LOGO = 30.dp
private val PREVIEW_LOGO = 60.dp
private const val LOGO_RADIUS_RATIO = 0.23f

/** `catTimer` in `live.js`: the list follows the focused category after 0.2 s. */
private const val CATEGORY_FOLLOW_MILLIS = 220L

/** Three rows above the focused one: it stays fourth. */
private const val ROWS_ABOVE_FOCUS = 3

/** `.live-cats { width: 300px }`, halved. */
internal val LIVE_CATEGORY_WIDTH = 150.dp

/** `.ch-vp { width: 640px }`, halved. */
internal val LIVE_LIST_WIDTH = 320.dp

/** Rows of the channel list, and the gap between them (`.ch-list { gap: 8px }`). */
internal val LIVE_ROW_GAP = 4.dp
