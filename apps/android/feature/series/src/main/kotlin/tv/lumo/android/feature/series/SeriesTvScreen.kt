package tv.lumo.android.feature.series

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import tv.lumo.android.core.data.EmptyGrid
import tv.lumo.android.core.data.R as DataR
import tv.lumo.android.core.data.SourceNotice
import tv.lumo.android.core.data.emptyGridOf
import tv.lumo.android.core.data.labelRes
import tv.lumo.android.core.data.messageRes
import tv.lumo.android.core.data.model.Category
import tv.lumo.android.core.data.model.DataOrigin
import tv.lumo.android.core.data.model.Series
import tv.lumo.android.core.data.wording
import tv.lumo.android.core.designsystem.component.LumoPoster
import tv.lumo.android.core.designsystem.component.LumoTvSourceNotice
import tv.lumo.android.core.designsystem.component.LumoTvStateMessage
import tv.lumo.android.core.designsystem.effect.PollWhile
import tv.lumo.android.core.designsystem.effect.SOURCE_NOTICE_POLL_MILLIS
import tv.lumo.android.core.designsystem.theme.LumoColors
import tv.lumo.android.core.designsystem.theme.LumoFocus
import tv.lumo.android.core.designsystem.theme.LumoTvShapes
import tv.lumo.android.core.designsystem.theme.LumoTvSpacing
import tv.lumo.android.core.designsystem.tv.lumoTvControlFocus
import tv.lumo.android.core.designsystem.tv.lumoTvFocus
import tv.lumo.android.core.designsystem.tv.tvOverscanEdges

/**
 * The series, on a television (US-15).
 *
 * **`VodTvScreen`, and deliberately not a line of difference in shape**: category
 * strip across the top, one horizontal row of posters below, arrival focus on the
 * first card, `UP` to the strip and `DOWN` back. The arithmetic that fixed one row
 * there — a poster at 2:3 in what is left after overscan, the title and the strip —
 * has not changed, and a poster nobody recognises from three metres is a card that
 * has stopped being a card.
 *
 * The focus map for this screen is `docs/design/tv-focus-map.md`, and it is a
 * deliverable of this task rather than paperwork: the commonest defect in a
 * television application is not a logic error, it is a control no sequence of key
 * presses reaches.
 *
 * <h2>What it does *not* have, and both absences are decisions</h2>
 *
 * **A "continue watching" chip, and it is a chip rather than a rail** (S6-08). The
 * ruling is `S4-08`'s, for the third time: a rail above this grid is a second focus
 * zone, and this strip has no height for a second mechanism. The phone has the room
 * and gets the rail.
 *
 * It filters the grid to the series somebody has started; `OK` on one of those
 * cards opens the series, where the focus now lands on the episode to resume. Two
 * presses, and **no new zone in the focus map** — which is the point.
 *
 * Shown only when there is something in it, which is the film strip's rule and the
 * reason for it: a chip that filters onto nothing leaves a blank grid after an `OK`,
 * and at three metres that reads as a breakage rather than as an empty shelf.
 *
 * **No search.** The phone has a field because it has a keyboard; a television has
 * a D-pad, and an on-screen keyboard is `feature:search`'s problem rather than a
 * second one built here.
 *
 * <h2>An empty catalogue says which kind of empty it is</h2>
 *
 * The same three sentences as the phone. An M3U playlist *cannot* carry series
 * (`adr/0010`) and a panel that offers none simply does not — telling somebody
 * with an Xtream panel that their format cannot do something it can is the worse
 * of the two mistakes, and on a television there is nowhere else to go and check.
 */
@Composable
fun SeriesTvScreen(
    onOpenSeries: (seriesId: String) -> Unit,
    onOpenSources: () -> Unit,
    modifier: Modifier = Modifier,
    returnedSeriesId: String? = null,
    onReturnHandled: () -> Unit = {},
    viewModel: SeriesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val series = viewModel.items.collectAsLazyPagingItems()

    // A refresh on display has to move, and to go away when it ends (US-024).
    PollWhile(
        active = state.notice is SourceNotice.Refreshing,
        everyMillis = SOURCE_NOTICE_POLL_MILLIS,
        onTick = viewModel::refreshSource,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LumoColors.Ink)
            // Not on the leading edge: the rail is there and has already paid for
            // that margin.
            // The grid draws its own end margin, the prototype's `--safe-x`.
            .tvOverscanEdges(top = true, end = state.step != SeriesStep.Browsing, bottom = true),
    ) {
        when (state.step) {
            SeriesStep.Loading -> TvCentered {
                Text(
                    text = stringResource(R.string.feature_series_tv_loading),
                    style = MaterialTheme.typography.titleLarge,
                    color = LumoColors.OnDarkMuted,
                )
            }

            SeriesStep.NoSource -> TvMessage(
                title = stringResource(R.string.feature_series_no_source_title),
                body = stringResource(R.string.feature_series_no_source_body),
            )

            SeriesStep.NeedsChoice -> TvMessage(
                title = stringResource(R.string.feature_series_needs_choice_title),
                body = stringResource(R.string.feature_series_needs_choice_body),
            )

            // The two faces of a first import, which used to share one "not
            // ready" sentence. Each has a button — "My sources" — so that `RIGHT`
            // from the rail lands somewhere while there is no grid to land on.
            SeriesStep.Importing -> LumoTvStateMessage(
                title = stringResource(DataR.string.core_data_first_import_title),
                detail = stringResource(
                    (state.notice as? SourceNotice.Refreshing)?.step.labelRes(),
                ),
                body = stringResource(DataR.string.core_data_first_import_body),
                actionLabel = stringResource(DataR.string.core_data_notice_open_sources),
                onAction = onOpenSources,
            )

            SeriesStep.ImportFailed -> LumoTvStateMessage(
                title = stringResource(DataR.string.core_data_first_import_failed_title),
                detail = stringResource(
                    (state.notice as? SourceNotice.Failed)?.code.messageRes(),
                ),
                isError = true,
                body = stringResource(DataR.string.core_data_first_import_failed_body),
                actionLabel = stringResource(DataR.string.core_data_notice_open_sources),
                onAction = onOpenSources,
            )

            // An outage with nothing cached (US-024, "Indisponibilité et hors
            // ligne"): not "no source", and two targets so that `RIGHT` from
            // the rail lands somewhere — "try again" first, then "change source".
            SeriesStep.Unreachable -> LumoTvStateMessage(
                title = stringResource(DataR.string.core_data_unreached_title),
                body = stringResource(DataR.string.core_data_unreached_body),
                actionLabel = stringResource(DataR.string.core_data_catalogue_retry),
                onAction = viewModel::refreshSource,
                secondaryActionLabel = stringResource(DataR.string.core_data_notice_change_source),
                onSecondaryAction = onOpenSources,
            )

            SeriesStep.Browsing -> SeriesGridTv(
                state = state,
                items = series,
                viewModel = viewModel,
                onOpenSources = onOpenSources,
                onOpenSeries = onOpenSeries,
                returnedSeriesId = returnedSeriesId,
                onReturnHandled = onReturnHandled,
            )
        }
    }
}

@Composable
internal fun TvCategoryChip(label: String, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }

    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = when {
            focused -> LumoColors.OnAccent
            selected -> LumoColors.Accent
            else -> LumoColors.OnDarkMuted
        },
        modifier = Modifier
            .onFocusChanged { focused = it.isFocused }
            .lumoTvControlFocus(
                focused,
                shape = LumoTvShapes.small,
                rest = if (selected) LumoColors.SurfaceRaised else LumoColors.Surface,
                scale = LumoFocus.ControlScale,
            )
            // `clickable` makes it focusable and binds the centre key at once.
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = LumoTvSpacing.md, vertical = LumoTvSpacing.sm),
    )
}

@Composable
internal fun TvMessage(title: String, body: String) {
    Column(
        modifier = Modifier.padding(LumoTvSpacing.xxl),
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
    }
}

@Composable
internal fun TvCentered(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}
