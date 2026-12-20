package tv.lumo.android.feature.vod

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
import tv.lumo.android.core.data.model.VodItem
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
 * The films, on a television (US-13).
 *
 * The focus map for this screen — arrival focus and every direction from every
 * zone — is `docs/design/tv-focus-map.md`, and it is a deliverable of this task
 * in its own right. The commonest defect in television applications is not a
 * logic error: it is a control no sequence of key presses reaches.
 *
 * <h2>`LiveTvScreen`'s structure, taken as it stands</h2>
 *
 * Category strip across the top, horizontal grid below, arrival focus on the
 * first card, `UP` to the strip and `DOWN` back. **Divergence would be the
 * defect**: a viewer who has learnt the channel screen has learnt this one, and
 * two sets of rules on one remote is two sets to get wrong.
 *
 * <h2>One row, and the arithmetic is the argument</h2>
 *
 * The channel grid has two rows because a channel card is a wide, short strip. A
 * poster is 2:3 in portrait, and that changes the sum entirely.
 *
 * On a 1080p panel at the density Android TV reports, the usable height after
 * overscan is around 480 dp; the title and the category strip take about 150 of
 * it. Two rows of posters in what is left puts each one near 100 dp wide, which
 * is below the size at which somebody recognises a film from three metres — and a
 * poster nobody recognises is a card that has stopped doing its job. One row, and
 * the cards stay legible.
 *
 * That is exactly the trade this task names: **the number of columns is fixed on
 * legibility at three metres, not on what fits.**
 */
@Composable
fun VodTvScreen(
    onOpenFilm: (filmId: String) -> Unit,
    onOpenSources: () -> Unit,
    modifier: Modifier = Modifier,
    returnedFilmId: String? = null,
    onReturnHandled: () -> Unit = {},
    viewModel: VodViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val films = viewModel.films.collectAsLazyPagingItems()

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
            .tvOverscanEdges(top = true, end = state.step != VodStep.Browsing, bottom = true),
    ) {
        when (state.step) {
            VodStep.Loading -> TvCentered {
                Text(
                    text = stringResource(R.string.feature_vod_tv_loading),
                    style = MaterialTheme.typography.titleLarge,
                    color = LumoColors.OnDarkMuted,
                )
            }

            VodStep.NoSource -> TvMessage(
                title = stringResource(R.string.feature_vod_no_source_title),
                body = stringResource(R.string.feature_vod_no_source_body),
            )

            VodStep.NeedsChoice -> TvMessage(
                title = stringResource(R.string.feature_vod_needs_choice_title),
                body = stringResource(R.string.feature_vod_needs_choice_body),
            )

            // The two faces of a first import, which used to share one "not
            // ready" sentence. Each has a button — "My sources" — so that `RIGHT`
            // from the rail lands somewhere while there is no grid to land on.
            VodStep.Importing -> LumoTvStateMessage(
                title = stringResource(DataR.string.core_data_first_import_title),
                detail = stringResource(
                    (state.notice as? SourceNotice.Refreshing)?.step.labelRes(),
                ),
                body = stringResource(DataR.string.core_data_first_import_body),
                actionLabel = stringResource(DataR.string.core_data_notice_open_sources),
                onAction = onOpenSources,
            )

            VodStep.ImportFailed -> LumoTvStateMessage(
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
            VodStep.Unreachable -> LumoTvStateMessage(
                title = stringResource(DataR.string.core_data_unreached_title),
                body = stringResource(DataR.string.core_data_unreached_body),
                actionLabel = stringResource(DataR.string.core_data_catalogue_retry),
                onAction = viewModel::refreshSource,
                secondaryActionLabel = stringResource(DataR.string.core_data_notice_change_source),
                onSecondaryAction = onOpenSources,
            )

            VodStep.Browsing -> VodGridTv(
                state = state,
                films = films,
                viewModel = viewModel,
                onOpenSources = onOpenSources,
                onOpenFilm = onOpenFilm,
                returnedFilmId = returnedFilmId,
                onReturnHandled = onReturnHandled,
            )
        }
    }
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
