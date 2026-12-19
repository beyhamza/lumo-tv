package tv.lumo.android.feature.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import java.time.Instant
import kotlinx.coroutines.delay
import tv.lumo.android.core.data.R as DataR
import tv.lumo.android.core.data.SourceNotice
import tv.lumo.android.core.data.model.Channel
import tv.lumo.android.core.data.model.ContinueItem
import tv.lumo.android.core.data.model.EpgProgramme
import tv.lumo.android.core.data.model.UnavailableKind
import tv.lumo.android.core.data.model.WatchlistEntry
import tv.lumo.android.core.data.model.WatchlistType
import tv.lumo.android.core.data.wording
import tv.lumo.android.core.designsystem.R as DesignR
import tv.lumo.android.core.designsystem.component.LumoPoster
import tv.lumo.android.core.designsystem.component.LumoTvButton
import tv.lumo.android.core.designsystem.component.LumoTvSourceNotice
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoFocus
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.theme.LumoTvSpacing
import tv.lumo.android.core.designsystem.tv.lumoTvControlFocus
import tv.lumo.android.core.designsystem.tv.lumoTvFocus
import tv.lumo.android.core.designsystem.tv.lumoTvOnControl
import tv.lumo.android.core.designsystem.tv.tvKeyHints
import tv.lumo.android.core.designsystem.tv.tvMenuHint
import tv.lumo.android.core.designsystem.tv.tvOkHint
import tv.lumo.android.core.designsystem.tv.tvOverscanEdges
import tv.lumo.android.feature.home.navigation.HomeActions

/**
 * The home screen, on a television (US-017, design S8-E01 and S8-E02).
 *
 * The focus map for this screen — arrival focus and every direction from every
 * zone — belongs in `docs/design/tv-focus-map.md`, and the rules it follows are
 * the ones written there.
 *
 * <h2>Rails, here and nowhere else on the television</h2>
 *
 * `S2-13` and `S4-08` kept rails **off the catalogue grids**: a grid already has a
 * strip of chips, and a rail above it would have been a second mechanism on a
 * screen that has one. That ruling stands and those grids are untouched. The home
 * screen is not a grid with something added — it *is* three rails, and that layout
 * was validated as such on 19 September 2026. The product owner confirmed the same
 * day that it prevails **for this screen only**.
 *
 * <h2>One gesture per card, and it plays</h2>
 *
 * `OK` on a "Continue" card resumes it; `OK` on a channel starts it. There is no
 * second target on a card: two per card would double the horizontal journey
 * through a rail, which is the argument the channel grid already makes against a
 * heart button. The film or the series behind a "Continue" card, and "Remove from
 * Continue watching" (S12-04), are on a **long press of `OK`** — the gesture the
 * favourites use for their options — so they cost no focus stop and trap nothing,
 * and the rail's heading says they exist.
 *
 * <h2>Where the focus goes, and when it is left alone</h2>
 *
 * [homeFocusTarget] decides, and documents why. This file's part is mechanical:
 * one [FocusRequester], attached to whichever card is the target, and a rail that
 * scrolls that card into being before asking for the focus — a card `LazyRow` has
 * not composed cannot take it.
 */
@Composable
fun HomeTvScreen(
    actions: HomeActions,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Each `ON_START`: arrival, return from a player, return from the background
    // (S11-05). In place — the focused card keeps the focus if it is still there.
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onShown() }

    val syncing = state.notice is SourceNotice.Refreshing
    LaunchedEffect(syncing) {
        while (syncing) {
            delay(SYNC_POLL_MILLIS)
            viewModel.refreshSource()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LumoColors.Ink)
            // Not on the leading edge: the rail is there and has already paid for
            // that margin.
            .tvOverscanEdges(top = true, end = true, bottom = true),
    ) {
        when (state.step) {
            // No target, and none is needed: this lasts as long as a DataStore
            // read, and the rail beside it is focusable throughout.
            HomeStep.Loading -> Centered {
                Text(
                    text = stringResource(R.string.feature_home_loading),
                    style = MaterialTheme.typography.titleLarge,
                    color = LumoColors.OnDarkMuted,
                )
            }

            // A television never types a source (docs/architecture.md §5): it
            // says where one is added, in the words the source screen uses. The
            // one thing it *can* do is look again, so that is its button — a
            // screen with no target leaves BACK as the only key that works.
            HomeStep.NoSource -> Message(
                title = stringResource(DataR.string.core_data_source_tv_none_title),
                body = stringResource(DataR.string.core_data_source_tv_none_body),
                action = stringResource(R.string.feature_home_check_again),
                onAction = viewModel::refreshSource,
            )

            // The shell's chooser is already open over this screen, and it is a
            // dialog: the focus is inside it and cannot reach here. A button
            // behind it would be a control nobody can press.
            HomeStep.NeedsChoice -> Message(
                title = stringResource(R.string.feature_home_needs_choice_title),
                body = stringResource(R.string.feature_home_needs_choice_body),
            )

            // The two ways on US-024 names for an outage, "try again" taking the
            // focus and "change source" one `RIGHT` away.
            HomeStep.Unavailable -> Message(
                title = stringResource(R.string.feature_home_unavailable_title),
                body = stringResource(R.string.feature_home_unavailable_body),
                action = stringResource(R.string.feature_home_retry),
                onAction = viewModel::refreshSource,
                secondaryAction = stringResource(DataR.string.core_data_notice_change_source),
                onSecondaryAction = actions.onOpenSources,
            )

            HomeStep.Browsing -> Browsing(
                state = state,
                actions = actions,
                onRetry = viewModel::refreshSource,
                onRemove = viewModel::removeFromContinue,
            )
        }
    }
}

@Composable
private fun Browsing(
    state: HomeState,
    actions: HomeActions,
    onRetry: () -> Unit,
    onRemove: (ContinueItem) -> Unit,
) {
    val sections = remember(state) { state.sections }
    val keys = remember(sections) { focusKeysOf(sections) }

    // Survives the trip to a player and back: the composition is discarded while
    // the player is on screen, the back stack entry's saved state is not.
    var returnKey by rememberSaveable { mutableStateOf<String?>(null) }
    var placedKey by remember { mutableStateOf<String?>(null) }
    var focusedKey by remember { mutableStateOf<String?>(null) }

    val focus = remember { FocusRequester() }
    // What a rail is about to ask the focus for. A plain holder and not state:
    // it is written and read inside one focus change, between two compositions.
    val pending = remember { arrayOfNulls<String>(1) }

    val target = homeFocusTarget(keys, returnKey, placedKey, focusedKey)

    // What the zone at the head of the screen describes: the last card the remote
    // was on (S18-05). Kept when the focus goes to a button or the rail, so the
    // zone does not blink out on the way.
    var preview by remember { mutableStateOf<HomePreview?>(null) }
    LaunchedEffect(keys) { if (preview?.key !in keys) preview = null }

    val cards = HomeCardFocus(
        target = target,
        requester = focus,
        onPlacing = { key -> pending[0] = key },
        onFocusChanged = { key, focused ->
            if (focused) {
                focusedKey = key
                if (key == pending[0]) placedKey = key
                // The viewer has walked away from the card they came back to:
                // it has done its job, and must not pull the focus again.
                if (key != returnKey) returnKey = null
            } else if (focusedKey == key) {
                // Left without another card taking over: the focus is in the
                // rail, or on a button. `homeFocusTarget` reads that as "moved".
                focusedKey = null
            }
        },
        onLaunch = { key -> returnKey = key },
        onPreview = { preview = it },
    )

    // Hold OK on a "Continue" card: its options (S12-04), the favourites' pattern.
    var options by remember { mutableStateOf<ContinueItem?>(null) }
    // OK on a card whose content is gone (CW-28): what happened, and the way back
    // to its catalogue.
    var gone by remember { mutableStateOf<ContinueItem?>(null) }
    // A removal asked for: the card, and where the focus goes once it has gone.
    // Applied when the rail no longer holds it; dropped if the server refused.
    var removal by remember { mutableStateOf<Pair<String, String?>?>(null) }
    LaunchedEffect(keys, state.removeFailed) {
        val (removed, neighbour) = removal ?: return@LaunchedEffect
        if (removed !in keys) {
            returnKey = neighbour
            placedKey = null
            removal = null
        } else if (state.removeFailed) {
            // Kept (CW-26): the focus goes back to the card that is still there.
            returnKey = removed
            placedKey = null
            removal = null
        }
    }

    gone?.let { item ->
        ContinueGone(
            item = item,
            onDismiss = {
                gone = null
                // Back on the card it was opened from.
                returnKey = item.key
                placedKey = null
            },
            onCatalogue = { kind ->
                gone = null
                actions.openCatalogueOf(kind)
            },
        )
    }

    options?.let { item ->
        ContinueOptions(
            item = item,
            onDismiss = { options = null },
            onDetails = { open ->
                options = null
                cards.onLaunch(item.key)
                open(actions)
            },
            onRemove = {
                options = null
                val rail = sections.filterIsInstance<HomeSection.Continue>().firstOrNull()
                    ?.items?.map { it.key }.orEmpty()
                removal = item.key to neighbourAfterRemoval(rail, keys, item.key)
                onRemove(item)
            },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // The preview zone stays put while the rails scroll under it: it describes
        // the card the remote is on, wherever that card is (S18-05).
        HomePreviewZone(preview = preview)

        Column(
            modifier = Modifier
                .fillMaxSize()
                // A column that scrolls rather than a lazy one: four rails at most,
                // and every one of them composed means `UP` and `DOWN` always find a
                // card to land on — a rail that is not composed is not in the focus
                // search. Focusing a card scrolls it into view by itself.
                .verticalScroll(rememberScrollState())
                .padding(horizontal = LumoTvSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
        ) {
            state.notice?.let { notice ->
                Notice(notice = notice, onOpenSources = actions.onOpenSources, onRetry = onRetry)
            }

            // A removal the server did not confirm (CW-26): the card is still there.
            if (state.removeFailed) {
                Text(
                    text = stringResource(R.string.feature_home_remove_continue_failed),
                    style = MaterialTheme.typography.bodyLarge,
                    color = LumoColors.OnDarkMuted,
                )
            }

            // Text and not a focus stop, like an import in progress: the next return
            // to this screen asks again by itself (S11-05).
            if (state.continueFailed) {
                Text(
                    text = stringResource(R.string.feature_home_continue_partial),
                    style = MaterialTheme.typography.bodyLarge,
                    color = LumoColors.OnDarkMuted,
                )
            }

            when {
                state.waiting -> Text(
                    text = stringResource(R.string.feature_home_loading),
                    style = MaterialTheme.typography.titleLarge,
                    color = LumoColors.OnDarkMuted,
                )

                state.blank -> Blank(actions)

                else -> sections.forEach { section ->
                    when (section) {
                        is HomeSection.Continue -> ContinueRail(
                            section = section,
                            actions = actions,
                            cards = cards,
                            onOptions = { options = it },
                            onGone = { gone = it },
                        )

                        is HomeSection.Favorites -> ChannelRail(
                            title = stringResource(R.string.feature_home_favorites),
                            action = stringResource(R.string.feature_home_see_all_favorites),
                            onAction = actions.onOpenLibrary,
                            channels = section.railChannels(stringResource(R.string.feature_home_details_unavailable)),
                            keyOf = ::favoriteKey,
                            // Not resolved: nothing to play here; the library is where
                            // it can be removed (S11-05).
                            onPlay = { id, name ->
                                if (id in section.unresolvedIds) actions.onOpenLibrary() else actions.onPlayChannel(id, name)
                            },
                            cards = cards,
                        )

                        is HomeSection.Live -> ChannelRail(
                            title = stringResource(R.string.feature_home_live),
                            action = stringResource(R.string.feature_home_all_channels),
                            onAction = actions.onOpenLiveChannels,
                            secondaryAction = stringResource(R.string.feature_home_tv_guide),
                            onSecondaryAction = actions.onOpenLiveGuide,
                            channels = section.channels,
                            keyOf = ::recentKey,
                            onPlay = actions.onPlayChannel,
                            cards = cards,
                            onAir = state.onAir,
                        )

                        is HomeSection.Watchlist -> WatchlistRail(
                            section = section,
                            actions = actions,
                            cards = cards,
                        )

                        // No card to carry them, but the two ways into Direct are
                        // still there (S9-04-04): the rail head with its two action
                        // tiles and nothing before them.
                        is HomeSection.LiveEntries -> ChannelRail(
                            title = stringResource(R.string.feature_home_live),
                            action = stringResource(R.string.feature_home_all_channels),
                            onAction = actions.onOpenLiveChannels,
                            secondaryAction = stringResource(R.string.feature_home_tv_guide),
                            onSecondaryAction = actions.onOpenLiveGuide,
                            channels = emptyList(),
                            keyOf = ::recentKey,
                            onPlay = actions.onPlayChannel,
                            cards = cards,
                        )
                    }
                }
            }
        }
    }
}

/**
 * The options of a "Continue" card: its sheet, and removing it from the rail.
 *
 * A dialog with a column of buttons, the first focused — the favourites' options,
 * reached by the same gesture. `BACK` closes it.
 */
@Composable
private fun ContinueOptions(
    item: ContinueItem,
    onDismiss: () -> Unit,
    /** Called with the card's own way to its sheet. */
    onDetails: ((HomeActions) -> Unit) -> Unit,
    onRemove: () -> Unit,
) {
    val view = continueCardOf(item)
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { first.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LumoColors.Scrim),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .width(OPTIONS_WIDTH)
                    .clip(LumoTvShapes.large)
                    .background(LumoColors.Surface)
                    .padding(LumoTvSpacing.xl),
                verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.sm),
            ) {
                Text(
                    text = view.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = LumoColors.OnDark,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val open = view.open
                if (open != null) {
                    LumoTvButton(
                        text = stringResource(R.string.feature_home_details),
                        onClick = { onDetails(open) },
                        primary = true,
                        focusRequester = first,
                    )
                }
                // The only option of a card whose content is gone (CW-28).
                LumoTvButton(
                    text = stringResource(R.string.feature_home_remove_continue),
                    onClick = onRemove,
                    primary = open == null,
                    focusRequester = first.takeIf { open == null },
                )
                LumoTvButton(text = stringResource(R.string.feature_home_cancel), onClick = onDismiss)
            }
        }
    }
}

/**
 * A card whose film or episode is no longer in the catalogue was pressed (CW-28).
 *
 * The options' dialog shape: one sentence, the way back to the catalogue focused,
 * and Close. `BACK` closes it. Removing the card stays on the long press.
 */
@Composable
private fun ContinueGone(
    item: ContinueItem,
    onDismiss: () -> Unit,
    onCatalogue: (UnavailableKind) -> Unit,
) {
    val view = continueCardOf(item)
    val kind = view.unavailable ?: return
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { first.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LumoColors.Scrim),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .width(OPTIONS_WIDTH)
                    .clip(LumoTvShapes.large)
                    .background(LumoColors.Surface)
                    .padding(LumoTvSpacing.xl),
                verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.sm),
            ) {
                Text(
                    text = view.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = LumoColors.OnDark,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.feature_home_continue_gone_message),
                    style = MaterialTheme.typography.bodyLarge,
                    color = LumoColors.OnDarkMuted,
                )
                LumoTvButton(
                    text = stringResource(goneCatalogueLabel(kind)),
                    onClick = { onCatalogue(kind) },
                    primary = true,
                    focusRequester = first,
                )
                LumoTvButton(text = stringResource(R.string.feature_home_close), onClick = onDismiss)
            }
        }
    }
}

/**
 * What every card needs to take part in the focus rules, passed as one value.
 *
 * @param target the card the screen wants focused, or null to leave the remote be.
 * @param onPlacing called just before the focus is asked for, so that the focus
 * change that follows can be told apart from one the viewer made.
 * @param onLaunch called when a card opens a player or a detail screen, so that
 * `BACK` from there returns to it.
 * @param onPreview called by a card when it takes the focus, with what it is.
 */
private class HomeCardFocus(
    val target: String?,
    val requester: FocusRequester,
    val onPlacing: (String) -> Unit,
    val onFocusChanged: (key: String, focused: Boolean) -> Unit,
    val onLaunch: (String) -> Unit,
    /** A card took the focus: what the preview zone now says (S18-05). */
    val onPreview: (HomePreview) -> Unit,
)

/**
 * The remote's Menu key on a card: its options (S18-05, decided in S18-00).
 *
 * Acted on when the key is released, and both edges consumed, so that the
 * platform does not read the same press as its own.
 */
private fun Modifier.onMenuKey(onMenu: () -> Unit): Modifier = onPreviewKeyEvent { event ->
    if (event.key != Key.Menu) return@onPreviewKeyEvent false
    if (event.type == KeyEventType.KeyUp) onMenu()
    true
}

/** One requester, carried by whichever card is the target and by no other. */
private fun Modifier.focusTargetOf(cards: HomeCardFocus, key: String): Modifier =
    if (key == cards.target) focusRequester(cards.requester) else this

/**
 * Brings the target card into being, then gives it the focus.
 *
 * `scrollToItem` first: on the way back from a player the card may be the ninth of
 * its rail, and `LazyRow` only composes what is near the viewport. Failing to
 * focus is recoverable — the D-pad still works — and throwing would take the
 * screen down, hence `runCatching`.
 */
@Composable
private fun PlaceFocus(
    keys: List<String>,
    cards: HomeCardFocus,
    scrollTo: suspend (index: Int) -> Unit,
) {
    LaunchedEffect(cards.target, keys) {
        val target = cards.target ?: return@LaunchedEffect
        val index = keys.indexOf(target)
        if (index < 0) return@LaunchedEffect

        scrollTo(index)
        cards.onPlacing(target)
        runCatching { cards.requester.requestFocus() }
    }
}

// ---- the source, above the rails -------------------------------------------

/**
 * What the source is doing, over the rails and never instead of them.
 *
 * An import in progress is **text and not a focus stop**: there is nothing to
 * press, and a stop with nothing behind it is a dead end on the way `UP`. A failed
 * one has exactly one control, "My sources" — a television cannot correct a source,
 * but that screen says what is wrong with it and where to fix it. An outage has
 * two, "try again" then "change source", on the notice's one line. Drawn by
 * `LumoTvSourceNotice`, worded by `core:data`, like the three grids' (US-024).
 */
@Composable
private fun Notice(notice: SourceNotice, onOpenSources: () -> Unit, onRetry: () -> Unit) {
    val wording = notice.wording()

    LumoTvSourceNotice(
        title = stringResource(wording.title),
        message = stringResource(wording.message),
        hint = wording.hint?.let { stringResource(it) },
        isError = wording.failed,
        actionLabel = stringResource(wording.action).takeIf { wording.actionable },
        onAction = onOpenSources,
        retryLabel = wording.retry?.let { stringResource(it) },
        onRetry = onRetry,
    )
}

// ---- Continue ---------------------------------------------------------------

@Composable
private fun ContinueRail(
    section: HomeSection.Continue,
    actions: HomeActions,
    cards: HomeCardFocus,
    onOptions: (ContinueItem) -> Unit,
    onGone: (ContinueItem) -> Unit,
) {
    val listState = rememberLazyListState()
    PlaceFocus(keys = section.items.map { it.key }, cards = cards, scrollTo = listState::scrollToItem)

    Column(verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.sm)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
            verticalAlignment = Alignment.Bottom,
        ) {
            RailTitle(stringResource(R.string.feature_home_continue))
        }

        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
            // Room for the focus scale: a lazy row clips to its bounds, and a card
            // that grows by 8 % would otherwise lose its outline on the way.
            contentPadding = RAIL_PADDING,
        ) {
            items(section.items, key = { it.key }) { item ->
                ContinueCard(
                    item = item,
                    actions = actions,
                    cards = cards,
                    onOptions = { onOptions(item) },
                    onGone = { onGone(item) },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContinueCard(
    item: ContinueItem,
    actions: HomeActions,
    cards: HomeCardFocus,
    onOptions: () -> Unit,
    onGone: () -> Unit,
) {
    val view = continueCardOf(item)
    val preview = continuePreviewOf(item)
    var focused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .focusTargetOf(cards, view.key)
            .width(CONTINUE_CARD_WIDTH)
            .onFocusChanged {
                focused = it.isFocused
                cards.onFocusChanged(view.key, it.isFocused)
                if (it.isFocused) cards.onPreview(preview)
            }
            .tvKeyHints(
                listOf(
                    tvOkHint(stringResource(DesignR.string.lumo_tv_hint_details)),
                    tvMenuHint(stringResource(DesignR.string.lumo_tv_hint_options)),
                ),
            )
            .onMenuKey(onOptions)
            .lumoTvFocus(focused)
            .clip(LumoTvShapes.medium)
            // `combinedClickable` alone: it makes the card focusable and binds the
            // centre key, short and long. A `focusable()` beside it would put two
            // targets on one card (AGENTS.md §6).
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onLongClickLabel = stringResource(R.string.feature_home_card_options, view.title),
                // Still there for a remote with no Menu key: the same options.
                onLongClick = onOptions,
                onClick = {
                    // OK opens the sheet (S18-00): its first button resumes at the
                    // stored position, so OK OK still resumes. A card whose content
                    // is gone explains instead (CW-28).
                    val open = view.open
                    when {
                        view.unavailable != null -> onGone()
                        open != null -> {
                            cards.onLaunch(view.key)
                            open(actions)
                        }
                        else -> {
                            cards.onLaunch(view.key)
                            view.resume(actions)
                        }
                    }
                },
            ),
    ) {
        // Landscape, the prototype's `.card.cw`: the poster cropped to 16:9 under a
        // dark foot that carries the title, the episode and how far in.
        LumoPoster(
            posterUrl = view.posterUrl,
            title = view.title,
            ratio = LANDSCAPE_RATIO,
            modifier = Modifier.fillMaxWidth(),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(LumoColors.Ink.copy(alpha = 0f), LumoColors.Ink)))
                .padding(horizontal = LumoTvSpacing.sm, vertical = LumoTvSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = view.title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = LumoColors.OnDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            view.subtitle?.let { subtitle ->
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                    color = LumoColors.OnDarkMuted,
                    maxLines = 1,
                )
            }
            view.fraction?.let { ProgressBar(it, width = CONTINUE_CARD_WIDTH) }
        }
    }
}

// ---- My list ----------------------------------------------------------------

/**
 * My list on the television (S18-05): its saved films and series as posters,
 * closed by "See all", the list's own screen — the way there since the list
 * left the rail.
 */
@Composable
private fun WatchlistRail(
    section: HomeSection.Watchlist,
    actions: HomeActions,
    cards: HomeCardFocus,
) {
    val listState = rememberLazyListState()
    PlaceFocus(keys = section.entries.map { watchlistKey(it.id) }, cards = cards, scrollTo = listState::scrollToItem)

    Column(verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.sm)) {
        RailTitle(stringResource(R.string.feature_home_watchlist))

        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
            contentPadding = RAIL_PADDING,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(section.entries, key = { watchlistKey(it.id) }) { entry ->
                WatchlistCard(entry = entry, actions = actions, cards = cards)
            }
            item(key = "action") {
                ActionTile(label = stringResource(R.string.feature_home_see_all_watchlist), onClick = actions.onOpenWatchlist)
            }
        }
    }
}

/**
 * One saved title. `OK` opens its sheet; one no longer in the catalogue opens My
 * list instead, where it can be removed — the favourites' rule for an unresolved
 * channel (S11-05).
 */
@Composable
private fun WatchlistCard(entry: WatchlistEntry, actions: HomeActions, cards: HomeCardFocus) {
    val key = watchlistKey(entry.id)
    val preview = watchlistPreviewOf(entry)
    var focused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    LumoPoster(
        posterUrl = entry.posterUrl,
        title = entry.title,
        shape = LumoTvShapes.medium,
        modifier = Modifier
            .focusTargetOf(cards, key)
            .width(POSTER_WIDTH)
            .onFocusChanged {
                focused = it.isFocused
                cards.onFocusChanged(key, it.isFocused)
                if (it.isFocused) cards.onPreview(preview)
            }
            .tvKeyHints(listOf(tvOkHint(stringResource(DesignR.string.lumo_tv_hint_details))))
            .lumoTvFocus(focused)
            .clickable(interactionSource = interactionSource, indication = null) {
                cards.onLaunch(key)
                val id = entry.contentId
                when {
                    !entry.available || id == null -> actions.onOpenWatchlist()
                    entry.type == WatchlistType.Film -> actions.onOpenFilm(id)
                    else -> actions.onOpenSeries(id)
                }
            },
    )
}

// ---- Favourites and Live ----------------------------------------------------

/**
 * A rail of channels, closed by the action that leads to the whole list.
 *
 * **The action is the last tile of the rail, not a button beside the title.** A
 * button on the title's line would be a focus row of its own between two rails:
 * every trip `UP` or `DOWN` the page would stop on it. At the end of the rail it
 * costs nothing to somebody who is not looking for it — and the nav rail's own
 * entries lead to the same two places in fewer presses, so nobody *has* to travel
 * twelve cards to reach it.
 *
 * The Live rail closes with **two** such tiles, in the order *All channels* then
 * *Guide TV* (S9-04-04): two explicit ways into Direct's two views, where the
 * favourites rail keeps its single "See all".
 */
@Composable
private fun ChannelRail(
    title: String,
    action: String,
    onAction: () -> Unit,
    channels: List<Channel>,
    keyOf: (channelId: String) -> String,
    onPlay: (channelId: String, name: String?) -> Unit,
    cards: HomeCardFocus,
    secondaryAction: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    onAir: Map<String, EpgProgramme> = emptyMap(),
) {
    val listState = rememberLazyListState()
    PlaceFocus(keys = channels.map { keyOf(it.id) }, cards = cards, scrollTo = listState::scrollToItem)

    Column(verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.sm)) {
        RailTitle(title)

        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
            contentPadding = RAIL_PADDING,
        ) {
            items(channels, key = { keyOf(it.id) }) { channel ->
                ChannelCard(
                    channel = channel,
                    onAir = onAir[channel.id],
                    key = keyOf(channel.id),
                    onPlay = onPlay,
                    cards = cards,
                )
            }
            item(key = "action") { ActionTile(label = action, onClick = onAction) }
            if (secondaryAction != null && onSecondaryAction != null) {
                item(key = "action-secondary") {
                    ActionTile(label = secondaryAction, onClick = onSecondaryAction)
                }
            }
        }
    }
}

/**
 * One channel. `OK` starts it — selecting a favourite launches the live player at
 * once (US-020) — and there is no long press: filing a favourite is the channel
 * grid's gesture, and group management is not on this screen.
 *
 * On the Live rail, the programme on air under the number when the guide has
 * one (US-16, S9-03), and nothing when it has not. The card's height does not
 * change with it: a rail of cards of two heights would send `DOWN` further from
 * some than from others.
 */
@Composable
private fun ChannelCard(
    channel: Channel,
    onAir: EpgProgramme?,
    key: String,
    onPlay: (channelId: String, name: String?) -> Unit,
    cards: HomeCardFocus,
) {
    var focused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val preview = channelPreviewOf(key, channel, onAir, Instant.now())

    Column(
        modifier = Modifier
            .focusTargetOf(cards, key)
            .width(CHANNEL_CARD_WIDTH)
            .height(CHANNEL_CARD_HEIGHT)
            .onFocusChanged {
                focused = it.isFocused
                cards.onFocusChanged(key, it.isFocused)
                if (it.isFocused) cards.onPreview(preview)
            }
            .tvKeyHints(listOf(tvOkHint(stringResource(DesignR.string.lumo_tv_hint_watch))))
            .lumoTvFocus(focused)
            .clip(LumoTvShapes.medium)
            .background(if (focused) LumoColors.SurfaceRaised else LumoColors.Surface)
            .clickable(interactionSource = interactionSource, indication = null) {
                cards.onLaunch(key)
                onPlay(channel.id, channel.name)
            }
            .padding(LumoTvSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.xs, Alignment.CenterVertically),
    ) {
        // The channel grid's card, deliberately: a name in two lines and a number
        // in a monospaced face. A logo at this size is a smudge at three metres.
        Text(
            text = channel.name,
            style = MaterialTheme.typography.bodyLarge,
            color = if (focused) LumoColors.OnDark else LumoColors.OnDarkMuted,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        channel.number?.let { number ->
            Text(
                text = "%03d".format(number),
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                color = if (focused) LumoColors.Accent else LumoColors.OnDarkMuted,
            )
        }
        onAir?.let { programme ->
            Text(
                text = programme.title,
                style = MaterialTheme.typography.labelLarge,
                color = LumoColors.OnDarkMuted,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** "See all", "All channels": the tile that closes a rail. Same height as its cards. */
@Composable
private fun ActionTile(label: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .width(CHANNEL_CARD_WIDTH)
            .height(CHANNEL_CARD_HEIGHT)
            .onFocusChanged { focused = it.isFocused }
            .lumoTvControlFocus(
                focused,
                shape = LumoTvShapes.medium,
                rest = LumoColors.Ink,
                scale = LumoFocus.RowScale,
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(LumoTvSpacing.md),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            // Selection-coloured ink at rest: it is a way onward, and it should
            // not read as one more channel. Focused, a control like any other.
            color = lumoTvOnControl(focused, LumoColors.Accent),
            textAlign = TextAlign.Center,
        )
    }
}

// ---- shared pieces ----------------------------------------------------------

@Composable
private fun RailTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        color = LumoColors.OnDark,
    )
}

/**
 * A source, and nothing watched, starred or played yet (S8-E02).
 *
 * Three doors in a row, and the focus on the first: "Live" is what a television is
 * for. They duplicate three entries of the nav rail on purpose — somebody reading
 * "nothing here yet" should be one press from somewhere, not sent looking for a
 * menu.
 */
@Composable
private fun Blank(actions: HomeActions) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }

    Column(
        modifier = Modifier.widthIn(max = MESSAGE_WIDTH),
        verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
    ) {
        Text(
            text = stringResource(R.string.feature_home_blank_title),
            style = MaterialTheme.typography.titleLarge,
            color = LumoColors.OnDark,
        )
        Text(
            text = stringResource(R.string.feature_home_blank_body),
            style = MaterialTheme.typography.bodyLarge,
            color = LumoColors.OnDarkMuted,
        )
        // The two explicit ways into Direct (S9-04-04), on their own line and
        // with the focus on the first: a fresh account must reach the channels
        // and the guide without depending on a rail that has no card. The three
        // catalogue doors stay under them, on a second line so five buttons do
        // not crowd one row.
        Row(
            modifier = Modifier.padding(top = LumoTvSpacing.sm, start = LumoTvSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
        ) {
            LumoTvButton(
                text = stringResource(R.string.feature_home_all_channels),
                onClick = actions.onOpenLiveChannels,
                primary = true,
                focusRequester = first,
            )
            LumoTvButton(
                text = stringResource(R.string.feature_home_tv_guide),
                onClick = actions.onOpenLiveGuide,
            )
        }
        Row(
            modifier = Modifier.padding(start = LumoTvSpacing.xs),
            horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
        ) {
            LumoTvButton(
                text = stringResource(R.string.feature_home_explore_live),
                onClick = actions.onOpenLive,
            )
            LumoTvButton(
                text = stringResource(R.string.feature_home_explore_films),
                onClick = actions.onOpenFilms,
            )
            LumoTvButton(
                text = stringResource(R.string.feature_home_explore_series),
                onClick = actions.onOpenSeriesCatalogue,
            )
        }
    }
}

/**
 * A full-screen message, with its one action when it has one.
 *
 * The action takes the focus on arrival: it is the only thing on the screen that
 * answers a key. A second one, when there is one, sits to its right — `RIGHT`
 * reaches it, and it never takes the focus first.
 */
@Composable
private fun Message(
    title: String,
    body: String,
    action: String? = null,
    onAction: () -> Unit = {},
    secondaryAction: String? = null,
    onSecondaryAction: () -> Unit = {},
) {
    val button = remember { FocusRequester() }
    LaunchedEffect(action) { if (action != null) runCatching { button.requestFocus() } }

    Column(
        modifier = Modifier
            .padding(LumoTvSpacing.xxl)
            .widthIn(max = MESSAGE_WIDTH),
        verticalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.displayMedium,
            color = LumoColors.OnDark,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = LumoColors.OnDarkMuted,
        )
        if (action != null) {
            Row(
                modifier = Modifier.padding(top = LumoTvSpacing.sm, start = LumoTvSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(LumoTvSpacing.md),
            ) {
                LumoTvButton(
                    text = action,
                    onClick = onAction,
                    primary = true,
                    focusRequester = button,
                )
                if (secondaryAction != null) {
                    LumoTvButton(text = secondaryAction, onClick = onSecondaryAction)
                }
            }
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}

/**
 * Poster width, chosen for three metres and for the page.
 *
 * Narrower than the film grid's 100 dp, because that grid is the whole screen and
 * this rail is a third of one: at 2:3 this is a 120 dp poster, which leaves the
 * heading of the next rail on screen under it — and what says "there is more
 * below" on a television is seeing the top of it. (Every TV dimension was halved
 * in S18-01: the figures had been written in pixels of a 1080p frame as dp.)
 */
private val POSTER_WIDTH = 80.dp

/** `.card.cw` of the prototype, 420 × 236 px, halved: a landscape "Continue" card. */
private val CONTINUE_CARD_WIDTH = 210.dp
private const val LANDSCAPE_RATIO = 16f / 9f

/** The favourites' options dialog width, so the two read as one pattern. */
private val OPTIONS_WIDTH = 320.dp

/** The channel grid's card, a little narrower: a rail shows five and the edge of a sixth. */
private val CHANNEL_CARD_WIDTH = 116.dp

/** Two lines of name, the number, and room for the programme on air (S9-03). */
private val CHANNEL_CARD_HEIGHT = 66.dp
private val MESSAGE_WIDTH = 450.dp

private val RAIL_PADDING = PaddingValues(horizontal = LumoTvSpacing.sm, vertical = LumoTvSpacing.md)
