package tv.lumo.android.feature.search

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import java.util.Locale
import tv.lumo.android.core.data.model.Channel
import tv.lumo.android.core.data.model.SearchFilter
import tv.lumo.android.core.data.model.Series
import tv.lumo.android.core.data.model.VodItem
import tv.lumo.android.core.designsystem.R as DesignR
import tv.lumo.android.core.designsystem.component.LumoPoster
import tv.lumo.android.core.designsystem.component.LumoTvButton
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoFocus
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.tv.TvKeyHint
import tv.lumo.android.core.designsystem.tv.lumoTvControlFocus
import tv.lumo.android.core.designsystem.tv.lumoTvFocus
import tv.lumo.android.core.designsystem.tv.lumoTvOnControl
import tv.lumo.android.core.designsystem.tv.tvKeyHints
import tv.lumo.android.core.designsystem.tv.tvOkHint
import tv.lumo.android.core.designsystem.tv.tvOverscanEdges

/**
 * The unified search, on a television, as the prototype draws it (US-021, S21-01,
 * `tv/lib.js`).
 *
 * Same engine as the phone — [SearchViewModel] and `core:data` own every rule,
 * and this file draws and moves the focus.
 *
 * <h2>Two columns</h2>
 *
 * On the left, the field, which is only a display, and the on-screen keyboard:
 * alphabetical on seven columns because, with a remote, an AZERTY order makes
 * one hunt for every letter; digits, a space, a delete; « Dicter » when the box
 * has a speech recogniser; « Tout effacer ». No accented key: the search ignores
 * accents (S21-00). A physical keyboard types too.
 *
 * On the right, the filters with their counts — a filter whose count is zero
 * stays where it is, greyed, so the row does not move while one types — and
 * the results: rows of the grouped view ending in a « Tout voir » card, or the
 * grid of one type. The field empty, the recent searches.
 *
 * <h2>The focus rules</h2>
 *
 * 1. Arrival seats the focus on the first key, `a`.
 * 2. **No arrival steals the focus** (Q9, SR-13): an answer that lands while
 *    somebody types or reads leaves the focus where it was.
 * 3. ▶ from the last column of the keyboard goes to the results; `BACK` from the
 *    results comes back to the last key used; `BACK` from the keyboard is the
 *    shell's (the rail).
 * 4. **A return restores the card it left from** (S10-03): choosing a result
 *    records its key, and coming back puts the focus back on it, once.
 *
 * Opening a result remembers the search among the recent ones (S21-01).
 */
@Composable
fun SearchTvScreen(
    onPlayChannel: (channelId: String, name: String?) -> Unit,
    onOpenFilm: (filmId: String) -> Unit,
    onOpenSeries: (seriesId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The card chosen before leaving for a player or a fiche. Saved with the
    // entry, so a return finds it; consumed the moment the focus is back on it.
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    // The last key the focus sat on, where BACK from the results comes back to.
    var lastKey by rememberSaveable { mutableIntStateOf(0) }
    // Whether this composition is a return: read once, on entry. The card is
    // recorded the moment it is pressed, while the screen is still on display, so
    // the restore must wait for the screen to come back rather than run at once
    // on the card that is already focused, and lose it.
    var returning by remember { mutableStateOf(chosen != null) }
    val keyFocus = remember { List(KEYBOARD_CELLS) { FocusRequester() } }
    val restoreFocus = remember { FocusRequester() }
    var resultsFocused by remember { mutableStateOf(false) }
    // A recent-search chip and « Tout voir » leave the screen the moment they are
    // pressed; the focus they held goes to a filter pill, which stays.
    val pillFocus = remember { SearchFilter.entries.associateWith { FocusRequester() } }
    var focusPill by remember { mutableStateOf<SearchFilter?>(null) }
    LaunchedEffect(focusPill) {
        val target = focusPill ?: return@LaunchedEffect
        repeat(FOCUS_TRIES) {
            if (runCatching { pillFocus.getValue(target).requestFocus() }.getOrDefault(false)) {
                focusPill = null
                return@LaunchedEffect
            }
            withFrameNanos { }
        }
        focusPill = null
    }

    LaunchedEffect(Unit) { viewModel.usePreviewSize(TV_ROW_SIZE) }

    // Arrival focus, once, and not when a return is restoring a card. The
    // shell's focus restorer can take the first request; retry for a few frames.
    LaunchedEffect(Unit) {
        if (chosen != null) return@LaunchedEffect
        repeat(FOCUS_TRIES) {
            if (runCatching { keyFocus[lastKey].requestFocus() }.getOrDefault(false)) return@LaunchedEffect
            withFrameNanos { }
        }
    }

    // The return's own move. It runs only while a return is pending, so an answer
    // that lands later still cannot take the focus (SR-13).
    // A lazy row places its cards after the frame that composed them, so the
    // first request can come too early: retry for a few frames.
    LaunchedEffect(chosen, state, returning) {
        if (!returning || chosen == null) return@LaunchedEffect
        repeat(FOCUS_TRIES) {
            if (runCatching { restoreFocus.requestFocus() }.getOrDefault(false)) {
                chosen = null
                // Restored: the next card pressed is a departure, not a return.
                returning = false
                return@LaunchedEffect
            }
            withFrameNanos { }
        }
    }

    // BACK from the results: the keyboard, on the last key used (prototype).
    BackHandler(enabled = resultsFocused) { runCatching { keyFocus[lastKey].requestFocus() } }

    val type: (String) -> Unit = { text -> viewModel.onQueryChanged(text, composing = false) }
    val open: (String, () -> Unit) -> Unit = { key, go ->
        chosen = key
        viewModel.onResultOpened()
        go()
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(LumoColors.Ink)
            // Not on the leading edge: the rail is there and has already paid for
            // that margin.
            .tvOverscanEdges(top = true, end = true, bottom = true)
            .padding(start = CONTENT_START),
    ) {
        KeyboardColumn(
            query = state.query,
            filter = state.filter,
            tooLong = state.tooLong,
            sourceLabel = state.sourceLabel,
            keyFocus = keyFocus,
            onKeyFocused = { lastKey = it },
            onType = type,
            onDictated = viewModel::onRecentChosen,
        )

        Spacer(Modifier.width(COLUMN_GAP))

        Column(
            modifier = Modifier
                .weight(1f)
                .onFocusChanged { resultsFocused = it.hasFocus },
        ) {
            FilterPills(
                state = state,
                pillFocus = pillFocus,
                onSelect = viewModel::onFilterSelected,
            )
            Spacer(Modifier.height(14.dp))
            Results(
                state = state,
                restoreKey = chosen,
                restoreFocus = restoreFocus,
                onSeeAll = { filter ->
                    viewModel.onFilterSelected(filter)
                    focusPill = filter
                },
                onRetry = viewModel::onRetry,
                onLoadMore = viewModel::onLoadMore,
                onRecent = { query ->
                    viewModel.onRecentChosen(query)
                    focusPill = SearchFilter.All
                },
                onPlayChannel = { channel ->
                    open(resultKey(SearchFilter.Channels, channel.id)) { onPlayChannel(channel.id, channel.name) }
                },
                onOpenFilm = { film -> open(resultKey(SearchFilter.Films, film.id)) { onOpenFilm(film.id) } },
                onOpenSeries = { series ->
                    open(resultKey(SearchFilter.Series, series.id)) { onOpenSeries(series.id) }
                },
            )
        }
    }
}

// ---- the left column ---------------------------------------------------------

/**
 * `.s-left`: the field, the keyboard, « Dicter » and « Tout effacer », the scope.
 *
 * The field is a display only — the keyboard is the input — so nothing here
 * opens the platform's keyboard. A physical keyboard types while the focus is
 * in this column, as on the prototype.
 */
@Composable
private fun KeyboardColumn(
    query: String,
    filter: SearchFilter,
    tooLong: Boolean,
    sourceLabel: String?,
    keyFocus: List<FocusRequester>,
    onKeyFocused: (Int) -> Unit,
    onType: (String) -> Unit,
    onDictated: (String) -> Unit,
) {
    val append: (String) -> Unit = { text -> onType(query + text) }
    val space: () -> Unit = { if (query.isNotEmpty() && !query.endsWith(" ")) onType("$query ") }
    val delete: () -> Unit = {
        if (query.isNotEmpty()) onType(query.substring(0, query.offsetByCodePoints(query.length, -1)))
    }

    Column(
        modifier = Modifier
            .width(LEFT_WIDTH)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (event.key == Key.Backspace) {
                    delete()
                    return@onPreviewKeyEvent true
                }
                val typed = event.utf16CodePoint.takeIf { it > 0 }?.toChar() ?: return@onPreviewKeyEvent false
                when {
                    typed == ' ' -> space()
                    typed.isLetterOrDigit() || typed == '\'' || typed == '-' ->
                        append(typed.toString().lowercase(Locale.ROOT))
                    else -> return@onPreviewKeyEvent false
                }
                true
            },
    ) {
        SearchField(query = query, filter = filter)

        if (tooLong) {
            Text(
                text = stringResource(R.string.feature_search_too_long),
                style = TextStyle(fontSize = 10.5.sp),
                color = LumoColors.Error,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        Spacer(Modifier.height(13.dp))
        Keyboard(
            keyFocus = keyFocus,
            onKeyFocused = onKeyFocused,
            onLetter = append,
            onSpace = space,
            onDelete = delete,
        )

        Spacer(Modifier.height(11.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            DictateButton(onDictated = onDictated)
            LumoTvButton(
                text = stringResource(R.string.feature_search_tv_clear_all),
                onClick = { onType("") },
                modifier = Modifier.tvKeyHints(listOf(tvOkHint(stringResource(R.string.feature_search_tv_hint_validate)))),
            )
        }

        Spacer(Modifier.height(13.dp))
        ScopeLine(sourceLabel)
    }
}

/** `.s-field`: ⌕, the text, or the placeholder of the current filter. */
@Composable
private fun SearchField(query: String, filter: SearchFilter) {
    val description = stringResource(R.string.feature_search_hint)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(LumoColors.Surface)
            .padding(horizontal = 13.dp)
            .semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.feature_search_glyph_search),
            style = TextStyle(fontSize = 17.sp),
            color = LumoColors.OnDarkMuted,
        )
        if (query.isEmpty()) {
            Text(
                text = stringResource(filter.placeholder()),
                style = TextStyle(fontSize = 13.sp),
                color = LumoColors.OnDarkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Text(
                // The end of the text is what one is typing: keep it in view.
                text = query,
                style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
                color = LumoColors.OnDark,
                maxLines = 1,
                overflow = TextOverflow.StartEllipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Box(
                Modifier
                    .width(1.5.dp)
                    .height(18.dp)
                    .background(LumoColors.Accent),
            )
        }
    }
}

/**
 * `.kb`: seven columns of 38 dp, a–z, `'`, `-`, 1–9, 0, then « Espace » and ⌫,
 * each two columns wide. Every key carries its own requester, so `BACK` from the
 * results can come back to the last key used.
 */
@Composable
private fun Keyboard(
    keyFocus: List<FocusRequester>,
    onKeyFocused: (Int) -> Unit,
    onLetter: (String) -> Unit,
    onSpace: () -> Unit,
    onDelete: () -> Unit,
) {
    val typeHint = stringResource(R.string.feature_search_tv_hint_type)
    val resultsHint = stringResource(R.string.feature_search_tv_hint_results)
    val back = stringResource(DesignR.string.lumo_tv_key_back)
    val railHint = stringResource(R.string.feature_search_tv_hint_rail)
    val hints = listOf(tvOkHint(typeHint), TvKeyHint("▶", resultsHint), TvKeyHint(back, railHint))
    val deleteDescription = stringResource(R.string.feature_search_tv_delete)

    Column(verticalArrangement = Arrangement.spacedBy(KEY_GAP)) {
        KEYS.chunked(KEYBOARD_COLUMNS).forEachIndexed { row, letters ->
            Row(horizontalArrangement = Arrangement.spacedBy(KEY_GAP)) {
                letters.forEachIndexed { column, letter ->
                    val index = row * KEYBOARD_COLUMNS + column
                    KeyboardKey(
                        label = letter.toString(),
                        width = KEY_SIZE,
                        focusRequester = keyFocus[index],
                        hints = hints,
                        onFocused = { onKeyFocused(index) },
                        onClick = { onLetter(letter.toString()) },
                    )
                }
                if (letters.length < KEYBOARD_COLUMNS) {
                    val spaceIndex = KEYS.length
                    KeyboardKey(
                        label = stringResource(R.string.feature_search_tv_space),
                        width = WIDE_KEY,
                        focusRequester = keyFocus[spaceIndex],
                        hints = hints,
                        small = true,
                        onFocused = { onKeyFocused(spaceIndex) },
                        onClick = onSpace,
                    )
                    KeyboardKey(
                        label = stringResource(R.string.feature_search_tv_delete_glyph),
                        width = WIDE_KEY,
                        focusRequester = keyFocus[spaceIndex + 1],
                        hints = hints,
                        description = deleteDescription,
                        onFocused = { onKeyFocused(spaceIndex + 1) },
                        onClick = onDelete,
                    )
                }
            }
        }
    }
}

/** `.key`: a 38 dp square at rest on the surface; focused, the light fill, scaled 1.1. */
@Composable
private fun KeyboardKey(
    label: String,
    width: Dp,
    focusRequester: FocusRequester,
    hints: List<TvKeyHint>,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    small: Boolean = false,
    description: String? = null,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(width, KEY_SIZE)
            .focusRequester(focusRequester)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .tvKeyHints(hints)
            .lumoTvControlFocus(focused, shape = RoundedCornerShape(8.dp), scale = KEY_SCALE)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(fontSize = if (small) 11.sp else 13.5.sp, fontWeight = FontWeight.Medium),
            color = lumoTvOnControl(focused, LumoColors.OnDark),
        )
    }
}

/**
 * « 🎤 Dicter »: the platform's speech recogniser, when the box has one. Without
 * one the button is not drawn rather than offered to fail. The text heard is
 * searched at once, as a recent search is.
 */
@Composable
private fun DictateButton(onDictated: (String) -> Unit) {
    val context = LocalContext.current
    val intent = remember {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
    }
    val available = remember { intent.resolveActivity(context.packageManager) != null }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { onDictated(it.lowercase(Locale.getDefault())) }
    }
    if (!available) return
    LumoTvButton(
        text = stringResource(R.string.feature_search_tv_dictate),
        onClick = { runCatching { launcher.launch(intent) } },
        modifier = Modifier.tvKeyHints(listOf(tvOkHint(stringResource(R.string.feature_search_tv_hint_validate)))),
    )
}

/** `.s-scope`: « Dans <source> · les accents ne comptent pas ». */
@Composable
private fun ScopeLine(sourceLabel: String?) {
    val text = if (sourceLabel != null) {
        val template = stringResource(R.string.feature_search_tv_scope, SOURCE_MARK)
        val at = template.indexOf(SOURCE_MARK)
        buildAnnotatedString {
            append(template.substring(0, at))
            withStyle(SpanStyle(color = TEXT_SECONDARY, fontWeight = FontWeight.Medium)) { append(sourceLabel) }
            append(template.substring(at + SOURCE_MARK.length))
        }
    } else {
        buildAnnotatedString { append(stringResource(R.string.feature_search_tv_scope_unknown)) }
    }
    Text(text = text, style = TextStyle(fontSize = 10.sp), color = LumoColors.OnDarkMuted)
}

// ---- the right column --------------------------------------------------------

/**
 * `.s-filters`: Tout, then the types the source carries, each with its count
 * when an answer gave it. A count of zero greys the pill and keeps it in place.
 */
@Composable
private fun FilterPills(
    state: SearchState,
    pillFocus: Map<SearchFilter, FocusRequester>,
    onSelect: (SearchFilter) -> Unit,
) {
    val hints = listOf(
        tvOkHint(stringResource(R.string.feature_search_tv_hint_filter)),
        TvKeyHint("▼", stringResource(R.string.feature_search_tv_hint_results)),
        TvKeyHint(stringResource(DesignR.string.lumo_tv_key_back), stringResource(R.string.feature_search_tv_hint_keyboard)),
    )
    Row(
        modifier = Modifier.height(42.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        state.filters.forEach { filter ->
            val count = if (state.invitation) null else state.count(filter)
            FilterPill(
                label = filter.label(),
                count = count,
                selected = filter == state.filter,
                focusRequester = pillFocus.getValue(filter),
                hints = hints,
                onClick = { onSelect(filter) },
            )
        }
    }
}

/** `.pill`: the selected one tinted with the accent; the count in mono. */
@Composable
private fun FilterPill(
    label: String,
    count: Long?,
    selected: Boolean,
    focusRequester: FocusRequester,
    hints: List<TvKeyHint>,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val zero = count == 0L && !focused
    Row(
        modifier = Modifier
            .focusRequester(focusRequester)
            .onFocusChanged { focused = it.isFocused }
            .tvKeyHints(hints)
            .lumoTvControlFocus(
                focused,
                rest = if (selected) LumoColors.Accent.copy(alpha = 0.16f) else LumoColors.Surface,
                scale = LumoFocus.ControlScale,
            )
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .height(30.dp)
            .padding(horizontal = 13.dp)
            .then(if (zero) Modifier.alpha(ZERO_ALPHA) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val ink = lumoTvOnControl(focused, if (selected) LumoColors.Accent else LumoColors.OnDark)
        Text(text = label, style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium), color = ink)
        if (count != null) {
            Text(
                text = count.toString(),
                style = TextStyle(fontSize = 9.sp, fontFamily = FontFamily.Monospace),
                color = ink.copy(alpha = 0.7f),
            )
        }
    }
}

/** What fills the right column under the filters, for each state of the search. */
@Composable
private fun Results(
    state: SearchState,
    restoreKey: String?,
    restoreFocus: FocusRequester,
    onSeeAll: (SearchFilter) -> Unit,
    onRetry: (SearchFilter) -> Unit,
    onLoadMore: (SearchFilter) -> Unit,
    onRecent: (String) -> Unit,
    onPlayChannel: (Channel) -> Unit,
    onOpenFilm: (VodItem) -> Unit,
    onOpenSeries: (Series) -> Unit,
) {
    val query = state.query.trim()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        // A partial failure that fell back to the cache: say the data may be old
        // rather than pass it off as the server's answer (S10-04).
        if (state.someFromCache) Notice(stringResource(R.string.feature_search_stale), LumoColors.OnDarkMuted)
        // Nothing answered and there is no cache either: the search could not run,
        // which is not the same as "nothing matched" (S10-04).
        if (state.offline) Notice(stringResource(R.string.feature_search_offline), LumoColors.OnDarkMuted)

        val channelCard: @Composable (Channel, FocusRequester?) -> Unit = { channel, requester ->
            ChannelCard(channel, requester) { onPlayChannel(channel) }
        }
        val filmCard: @Composable (VodItem, FocusRequester?) -> Unit = { film, requester ->
            PosterCard(film.name, film.posterUrl, requester) { onOpenFilm(film) }
        }
        val seriesCard: @Composable (Series, FocusRequester?) -> Unit = { series, requester ->
            PosterCard(series.name, series.posterUrl, requester) { onOpenSeries(series) }
        }

        when {
            state.invitation -> Recent(state.recent, onRecent)
            state.noResults -> NoResults(query = query, source = state.sourceLabel)
            else -> when (state.filter) {
                SearchFilter.All -> {
                    ResultRow(
                        title = stringResource(R.string.feature_search_filter_channels),
                        section = state.channels,
                        query = query,
                        restoreKey = restoreKey,
                        restoreFocus = restoreFocus,
                        keyOf = { resultKey(SearchFilter.Channels, it.id) },
                        wide = true,
                        onSeeAll = { onSeeAll(SearchFilter.Channels) },
                        onRetry = { onRetry(SearchFilter.Channels) },
                        card = channelCard,
                    )
                    ResultRow(
                        title = stringResource(R.string.feature_search_filter_films),
                        section = state.films,
                        query = query,
                        restoreKey = restoreKey,
                        restoreFocus = restoreFocus,
                        keyOf = { resultKey(SearchFilter.Films, it.id) },
                        wide = false,
                        onSeeAll = { onSeeAll(SearchFilter.Films) },
                        onRetry = { onRetry(SearchFilter.Films) },
                        card = filmCard,
                    )
                    ResultRow(
                        title = stringResource(R.string.feature_search_filter_series),
                        section = state.series,
                        query = query,
                        restoreKey = restoreKey,
                        restoreFocus = restoreFocus,
                        keyOf = { resultKey(SearchFilter.Series, it.id) },
                        wide = false,
                        onSeeAll = { onSeeAll(SearchFilter.Series) },
                        onRetry = { onRetry(SearchFilter.Series) },
                        card = seriesCard,
                    )
                }

                SearchFilter.Channels -> ResultGrid(
                    section = state.channels,
                    query = query,
                    restoreKey = restoreKey,
                    restoreFocus = restoreFocus,
                    keyOf = { resultKey(SearchFilter.Channels, it.id) },
                    onRetry = { onRetry(SearchFilter.Channels) },
                    onLoadMore = { onLoadMore(SearchFilter.Channels) },
                    card = channelCard,
                )

                SearchFilter.Films -> ResultGrid(
                    section = state.films,
                    query = query,
                    restoreKey = restoreKey,
                    restoreFocus = restoreFocus,
                    keyOf = { resultKey(SearchFilter.Films, it.id) },
                    onRetry = { onRetry(SearchFilter.Films) },
                    onLoadMore = { onLoadMore(SearchFilter.Films) },
                    card = filmCard,
                )

                SearchFilter.Series -> ResultGrid(
                    section = state.series,
                    query = query,
                    restoreKey = restoreKey,
                    restoreFocus = restoreFocus,
                    keyOf = { resultKey(SearchFilter.Series, it.id) },
                    onRetry = { onRetry(SearchFilter.Series) },
                    onLoadMore = { onLoadMore(SearchFilter.Series) },
                    card = seriesCard,
                )
            }
        }
    }
}

/**
 * The empty field: « Recherches récentes », chips that search again, or the
 * invitation when there are none yet. The prototype's « Les films les mieux
 * notés » row waits for a sort in the contract (US-029) and is not drawn.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Recent(recent: List<String>, onRecent: (String) -> Unit) {
    if (recent.isEmpty()) {
        Text(
            text = stringResource(R.string.feature_search_invitation),
            style = TextStyle(fontSize = 13.sp),
            color = TEXT_SECONDARY,
        )
        return
    }
    RowTitle(stringResource(R.string.feature_search_tv_recent), count = null)
    val hints = listOf(tvOkHint(stringResource(R.string.feature_search_tv_hint_rerun)))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(vertical = 4.dp),
    ) {
        recent.forEach { query ->
            var focused by remember { mutableStateOf(false) }
            Text(
                text = "↺  $query",
                style = TextStyle(fontSize = 11.sp),
                color = lumoTvOnControl(focused, TEXT_SECONDARY),
                modifier = Modifier
                    .onFocusChanged { focused = it.isFocused }
                    .tvKeyHints(hints)
                    .lumoTvControlFocus(focused, scale = LumoFocus.ControlScale)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onRecent(query) }
                    .padding(horizontal = 13.dp, vertical = 9.dp),
            )
        }
    }
}

/** `.s-empty`: « Aucun résultat pour « q » », and what that means. */
@Composable
private fun NoResults(query: String, source: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 5.dp)) {
        Text(
            text = stringResource(R.string.feature_search_tv_no_result_title, query),
            style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
            color = LumoColors.OnDark,
        )
        Text(
            text = if (source != null) {
                stringResource(R.string.feature_search_tv_no_result_body, source)
            } else {
                stringResource(R.string.feature_search_tv_no_result_body_unknown)
            },
            style = TextStyle(fontSize = 12.sp),
            color = TEXT_SECONDARY,
        )
    }
}

@Composable
private fun Notice(text: String, color: Color) {
    Text(text = text, style = TextStyle(fontSize = 10.5.sp), color = color)
}

/** `.ls-h`: the row's name, and its count in mono. */
@Composable
private fun RowTitle(title: String, count: Long?) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            color = TEXT_SECONDARY,
        )
        if (count != null) {
            Text(
                text = count.toString(),
                style = TextStyle(fontSize = 9.5.sp, fontFamily = FontFamily.Monospace),
                color = LumoColors.OnDarkMuted,
            )
        }
    }
}

/**
 * One row of the grouped view: its cards, then « Tout voir » where the ▶ key
 * naturally arrives, when the type has more than the row shows.
 *
 * An [SearchSection.Idle] section is one this source does not carry, or that
 * the filter did not ask for: it draws nothing rather than a title over
 * emptiness. A type that matched nothing keeps a short line (SR-11).
 */
@Composable
private fun <T> ResultRow(
    title: String,
    section: SearchSection<T>,
    query: String,
    restoreKey: String?,
    restoreFocus: FocusRequester,
    keyOf: (T) -> String,
    wide: Boolean,
    onSeeAll: () -> Unit,
    onRetry: () -> Unit,
    card: @Composable (T, FocusRequester?) -> Unit,
) {
    if (section is SearchSection.Idle) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RowTitle(title, (section as? SearchSection.Loaded)?.totalElements)
        when (section) {
            SearchSection.Idle -> Unit
            SearchSection.Loading -> LoadingLine()
            is SearchSection.Failed -> ErrorLine(onRetry)
            is SearchSection.Loaded ->
                if (section.items.isEmpty()) {
                    EmptyLine(query)
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 11.dp, horizontal = 2.dp),
                    ) {
                        items(section.items, key = keyOf) { item ->
                            val key = keyOf(item)
                            card(item, if (restoreKey != null && key == restoreKey) restoreFocus else null)
                        }
                        if (section.hasMore) {
                            item(key = "see-all") {
                                SeeAllCard(total = section.totalElements, wide = wide, onClick = onSeeAll)
                            }
                        }
                    }
                }
        }
    }
}

/** One type: a grid, twenty a page, « Afficher plus » on demand (Q9, SR-07). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ResultGrid(
    section: SearchSection<T>,
    query: String,
    restoreKey: String?,
    restoreFocus: FocusRequester,
    keyOf: (T) -> String,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    card: @Composable (T, FocusRequester?) -> Unit,
) {
    when (section) {
        SearchSection.Idle, SearchSection.Loading -> LoadingLine()
        is SearchSection.Failed -> ErrorLine(onRetry)
        is SearchSection.Loaded -> {
            if (section.items.isEmpty()) {
                EmptyLine(query)
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(15.dp),
                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                ) {
                    section.items.forEach { item ->
                        val key = keyOf(item)
                        card(item, if (restoreKey != null && key == restoreKey) restoreFocus else null)
                    }
                }
            }
            when {
                // A next page in flight: what is on screen stays, nothing moves.
                section.loadingMore -> LoadingLine()
                // The next page failed: the pages already here stay, and the retry
                // concerns that page alone (SR-07).
                section.pageError != null -> ErrorLine(onRetry, page = true)
                section.hasMore -> LumoTvButton(
                    text = stringResource(R.string.feature_search_show_more),
                    onClick = onLoadMore,
                )
            }
        }
    }
}

/** `.card.channel` of the search: the channel's number and name. */
@Composable
private fun ChannelCard(channel: Channel, focusRequester: FocusRequester?, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .size(CHANNEL_WIDTH, CHANNEL_HEIGHT)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .tvKeyHints(listOf(tvOkHint(stringResource(DesignR.string.lumo_tv_hint_watch))))
            .lumoTvFocus(focused)
            .clip(LumoTvShapes.medium)
            .background(if (focused) LumoColors.SurfaceRaised else LumoColors.Surface)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        channel.number?.let {
            Text(
                text = it.toString(),
                style = TextStyle(fontSize = 9.5.sp, fontFamily = FontFamily.Monospace),
                color = LumoColors.OnDarkMuted,
            )
        }
        Text(
            text = channel.name,
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = LumoColors.OnDark,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** `.ls-track .card.poster`: 85 × 128, the title on the poster when it has no art. */
@Composable
private fun PosterCard(title: String, posterUrl: String?, focusRequester: FocusRequester?, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(POSTER_WIDTH, POSTER_HEIGHT)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .tvKeyHints(listOf(tvOkHint(stringResource(DesignR.string.lumo_tv_hint_open))))
            .lumoTvFocus(focused)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
    ) {
        LumoPoster(posterUrl = posterUrl, title = title, shape = LumoTvShapes.medium, modifier = Modifier.fillMaxSize())
    }
}

/** `.see-all`: dashed, at the end of a row, « Tout voir » and the total. */
@Composable
private fun SeeAllCard(total: Long, wide: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val hints = listOf(
        tvOkHint(stringResource(R.string.feature_search_tv_hint_see_all)),
        TvKeyHint(stringResource(DesignR.string.lumo_tv_key_back), stringResource(R.string.feature_search_tv_hint_keyboard)),
    )
    Column(
        modifier = Modifier
            .size(if (wide) SEE_ALL_WIDE_WIDTH else POSTER_WIDTH, if (wide) CHANNEL_HEIGHT else POSTER_HEIGHT)
            .onFocusChanged { focused = it.isFocused }
            .tvKeyHints(hints)
            .lumoTvControlFocus(focused, shape = LumoTvShapes.medium, scale = LumoFocus.ControlScale)
            .then(
                if (focused) {
                    Modifier
                } else {
                    Modifier.border(BorderStroke(1.dp, LumoColors.SurfaceRaised), LumoTvShapes.medium)
                },
            )
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(6.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.feature_search_tv_see_all),
            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = lumoTvOnControl(focused, LumoColors.OnDark),
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.feature_search_tv_see_all_total, total),
            style = TextStyle(fontSize = 9.5.sp),
            color = lumoTvOnControl(focused, TEXT_SECONDARY, muted = true),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LoadingLine() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        CircularProgressIndicator(modifier = Modifier.size(11.dp), strokeWidth = 1.dp, color = LumoColors.OnDarkMuted)
        Text(
            text = stringResource(R.string.feature_search_loading),
            style = TextStyle(fontSize = 11.sp),
            color = LumoColors.OnDarkMuted,
        )
    }
}

/** A present type that matched nothing — its filter stays (SR-11). */
@Composable
private fun EmptyLine(query: String) {
    Text(
        text = stringResource(R.string.feature_search_empty, query),
        style = TextStyle(fontSize = 11.sp),
        color = LumoColors.OnDarkMuted,
    )
}

@Composable
private fun ErrorLine(onRetry: () -> Unit, page: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(if (page) R.string.feature_search_page_error else R.string.feature_search_error),
            style = TextStyle(fontSize = 11.sp),
            color = LumoColors.Error,
        )
        LumoTvButton(text = stringResource(R.string.feature_search_retry), onClick = onRetry)
    }
}

// ---- labels and keys -------------------------------------------------------

/** The labels, from the filter itself so the call site cannot drift. */
@Composable
private fun SearchFilter.label(): String = stringResource(
    when (this) {
        SearchFilter.All -> R.string.feature_search_tv_filter_all
        SearchFilter.Channels -> R.string.feature_search_filter_channels
        SearchFilter.Films -> R.string.feature_search_filter_films
        SearchFilter.Series -> R.string.feature_search_filter_series
    },
)

/** The field's placeholder follows the filter, as on the prototype. */
private fun SearchFilter.placeholder(): Int = when (this) {
    SearchFilter.All -> R.string.feature_search_tv_placeholder_all
    SearchFilter.Channels -> R.string.feature_search_tv_placeholder_channels
    SearchFilter.Films -> R.string.feature_search_tv_placeholder_films
    SearchFilter.Series -> R.string.feature_search_tv_placeholder_series
}

/** The identity of one card across a return: its filter and its item id. */
private fun resultKey(filter: SearchFilter, itemId: String): String = "${filter.name}:$itemId"

/** The prototype's `KEYS`: alphabetical, then `'`, `-`, and the digits. */
private const val KEYS = "abcdefghijklmnopqrstuvwxyz'-1234567890"
private const val KEYBOARD_COLUMNS = 7

/** Every letter and digit, then « Espace » and ⌫. */
private const val KEYBOARD_CELLS = 40

/** How many hits a row of the grouped view shows on a television (prototype: 8 to 12). */
private const val TV_ROW_SIZE = 12

private const val FOCUS_TRIES = 10
private const val KEY_SCALE = 1.1f
private const val ZERO_ALPHA = 0.45f

/** A mark no source label contains, to style the label inside a translated sentence. */
private const val SOURCE_MARK = "\u0000"

private val CONTENT_START = 16.dp
private val LEFT_WIDTH = 296.dp
private val COLUMN_GAP = 28.dp
private val KEY_SIZE = 38.dp
private val KEY_GAP = 5.dp
private val WIDE_KEY = KEY_SIZE * 2 + KEY_GAP
private val CHANNEL_WIDTH = 150.dp
private val CHANNEL_HEIGHT = 84.dp
private val SEE_ALL_WIDE_WIDTH = 110.dp
private val POSTER_WIDTH = 85.dp
private val POSTER_HEIGHT = 128.dp

/** `--text-2` of the prototype: the light ink, a step back. */
private val TEXT_SECONDARY = LumoColors.OnDark.copy(alpha = 0.78f)
