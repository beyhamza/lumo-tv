package tv.lumo.android.feature.home

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.util.UUID
import org.junit.Test
import tv.lumo.android.core.data.ActiveSourceState
import tv.lumo.android.core.data.LumoError
import tv.lumo.android.core.data.LumoResult
import tv.lumo.android.core.data.SourceNotice
import tv.lumo.android.core.data.model.Channel
import tv.lumo.android.core.data.model.ContinueItem
import tv.lumo.android.core.data.model.EpgProgramme
import tv.lumo.android.core.data.model.FavoriteChannel
import tv.lumo.android.core.data.model.FavoriteGroup
import tv.lumo.android.core.data.model.HOME_RAIL_SIZE
import tv.lumo.android.core.data.model.ResumableFilm
import tv.lumo.android.core.data.model.Series
import tv.lumo.android.core.data.model.UnavailableKind
import tv.lumo.android.core.data.model.VodItem
import tv.lumo.android.core.data.model.WatchProgress
import tv.lumo.android.core.data.model.WatchlistEntry
import tv.lumo.android.core.data.model.WatchlistType
import tv.lumo.android.network.generated.model.IngestionErrorCode
import tv.lumo.android.network.generated.model.Source
import tv.lumo.android.network.generated.model.SourceKind
import tv.lumo.android.network.generated.model.SourceStatus
import tv.lumo.android.network.generated.model.SyncStep

/**
 * What the home screen shows, and when it says there is nothing to show (US-017).
 *
 * <h2>What would be invisible until it was wrong</h2>
 *
 * **The order of the rails.** Continue, Favourites, Live was validated as a
 * layout; a list built in any other order compiles, renders and looks deliberate.
 *
 * **An empty rail.** Hiding it is an acceptance criterion, and the failure mode is
 * a heading over nothing — which nobody notices on an account that has everything.
 *
 * **"Nothing here yet", said too early.** The three reads settle at different
 * speeds. An invitation to explore drawn before the slowest one has answered is a
 * sentence that is false for a second on every launch, on exactly the accounts
 * that have the most to show.
 *
 * **The source.** With one source every filter is a no-op (US-018).
 *
 * Everything here is fictional: no real title, no real channel (AGENTS.md §1).
 */
class HomeStateTest {

    // ---- sections ------------------------------------------------------------

    @Test
    fun `the rails come in the validated order`() {
        val state = browsing(
            continueWatching = listOf(film("film-a")),
            favorites = listOf(favorite("channel-a")),
            recent = listOf(channel("channel-b")),
        )

        assertThat(state.sections.map { it::class }).containsExactly(
            HomeSection.Continue::class,
            HomeSection.Favorites::class,
            HomeSection.Live::class,
        ).inOrder()
    }

    @Test
    fun `a rail with nothing in it is not there at all`() {
        val state = browsing(recent = listOf(channel("channel-b")))

        assertThat(state.sections).hasSize(1)
        assertThat(state.sections.single()).isInstanceOf(HomeSection.Live::class.java)
        assertThat(state.blank).isFalse()
    }

    @Test
    fun `favourites and recent channels are the active source's, and capped`() {
        val mine = (1..HOME_RAIL_SIZE + 3).map { favorite("channel-$it", position = it) }
        val theirs = favorite("channel-other", source = OTHER, position = 0)
        val watched = (1..HOME_RAIL_SIZE + 3).map { channel("recent-$it") } +
            channel("recent-other", source = OTHER)

        val state = browsing(favorites = listOf(theirs) + mine, recent = watched)

        val favorites = state.sections.filterIsInstance<HomeSection.Favorites>().single()
        assertThat(favorites.channels).hasSize(HOME_RAIL_SIZE)
        assertThat(favorites.channels.map { it.channel.sourceId }.toSet()).containsExactly(SOURCE)
        // The cap cuts the end of the user's own order, never the beginning.
        assertThat(favorites.channels.first().channel.id).isEqualTo("channel-1")

        val live = state.sections.filterIsInstance<HomeSection.Live>().single()
        assertThat(live.channels).hasSize(HOME_RAIL_SIZE)
        assertThat(live.channels.map { it.sourceId }.toSet()).containsExactly(SOURCE)
        assertThat(live.channels.first().id).isEqualTo("recent-1")
    }

    @Test
    fun `a channel filed in two groups is one card of the rail`() {
        val state = browsing(
            favorites = listOf(
                favorite("channel-a", group = "group-1", favoriteId = "f1"),
                favorite("channel-a", group = "group-2", favoriteId = "f2"),
            ),
        )

        val favorites = state.sections.filterIsInstance<HomeSection.Favorites>().single()
        assertThat(favorites.channels.map { it.channel.id }).containsExactly("channel-a")
    }

    @Test
    fun `nothing is drawn as a rail while there is no source to browse`() {
        val state = browsing(favorites = listOf(favorite("channel-a")))
            .copy(step = HomeStep.NeedsChoice)

        assertThat(state.sections).isEmpty()
        assertThat(state.blank).isFalse()
    }

    // ---- the invitation to explore -------------------------------------------

    @Test
    fun `a source with no activity invites to explore, once every read has answered`() {
        val state = browsing()

        // The invitation, plus the two ways into Direct it now carries
        // (S9-04-04) — and no content rail.
        assertThat(state.sections).containsExactly(HomeSection.LiveEntries)
        assertThat(state.blank).isTrue()
        assertThat(state.waiting).isFalse()
    }

    @Test
    fun `a fresh account still gets the two ways into Direct`() {
        val state = browsing()

        assertThat(state.sections.filterIsInstance<HomeSection.LiveEntries>()).hasSize(1)
        assertThat(state.blank).isTrue()
    }

    @Test
    fun `favourites without a watched channel still get the two ways into Direct`() {
        val state = browsing(favorites = listOf(favorite("channel-a")))

        assertThat(state.sections.filterIsInstance<HomeSection.Favorites>()).hasSize(1)
        assertThat(state.sections.filterIsInstance<HomeSection.LiveEntries>()).hasSize(1)
        assertThat(state.blank).isFalse()
    }

    @Test
    fun `nothing is concluded while the progress list has not answered`() {
        val state = browsing().copy(continueLoaded = false)

        assertThat(state.blank).isFalse()
        assertThat(state.waiting).isTrue()
    }

    @Test
    fun `a rail that is already there is shown without waiting for the others`() {
        val state = browsing(recent = listOf(channel("channel-b"))).copy(continueLoaded = false)

        assertThat(state.waiting).isFalse()
        assertThat(state.sections).hasSize(1)
    }

    // ---- following the active source -----------------------------------------

    @Test
    fun `another source drops the progress cards and keeps the account's lists`() {
        val onA = browsing(
            continueWatching = listOf(film("film-a")),
            favorites = listOf(favorite("channel-a"), favorite("channel-b", source = OTHER)),
        )

        val onB = onA.showing(HomeSource(HomeStep.Browsing, sourceId = OTHER))

        assertThat(onB.continueWatching).isEmpty()
        assertThat(onB.continueLoaded).isFalse()
        // Filtered on the way out, never deleted: the other source's favourite
        // was there all along, and is what the rail now shows.
        val favorites = onB.sections.filterIsInstance<HomeSection.Favorites>().single()
        assertThat(favorites.channels.map { it.channel.id }).containsExactly("channel-b")
    }

    @Test
    fun `the same source changing status keeps its rails on screen`() {
        val importing = browsing(continueWatching = listOf(film("film-a")))
            .copy(notice = SourceNotice.Refreshing(SyncStep.PARSING_CHANNELS))

        val ready = importing.showing(HomeSource(HomeStep.Browsing, sourceId = SOURCE))

        assertThat(ready.notice).isNull()
        assertThat(ready.continueWatching).hasSize(1)
        assertThat(ready.continueLoaded).isTrue()
    }

    // ---- reading the active source -------------------------------------------

    @Test
    fun `each state of the active source has its own face`() {
        assertThat(ActiveSourceState.Loading.asHomeSource().step).isEqualTo(HomeStep.Loading)
        assertThat(ActiveSourceState.None.asHomeSource().step).isEqualTo(HomeStep.NoSource)
        assertThat(ActiveSourceState.NeedsChoice(emptyList()).asHomeSource().step)
            .isEqualTo(HomeStep.NeedsChoice)
        // Not folded into "no source": nothing is known, so nobody is sent to a form.
        assertThat(ActiveSourceState.Unavailable.asHomeSource().step).isEqualTo(HomeStep.Unavailable)
    }

    @Test
    fun `an importing source says which step it is at, and is still browsed`() {
        val home = selected(source(SourceStatus.SYNCING, step = SyncStep.PARSING_VOD)).asHomeSource()

        assertThat(home.step).isEqualTo(HomeStep.Browsing)
        assertThat(home.notice).isEqualTo(SourceNotice.Refreshing(SyncStep.PARSING_VOD))
    }

    @Test
    fun `a source accepted and not started is importing, with no step yet`() {
        val home = selected(source(SourceStatus.PENDING)).asHomeSource()

        assertThat(home.notice).isEqualTo(SourceNotice.Refreshing(null))
    }

    @Test
    fun `a failed source says why, and is still browsed`() {
        val home = selected(
            source(SourceStatus.ERROR, error = IngestionErrorCode.SOURCE_AUTH_FAILED),
        ).asHomeSource()

        assertThat(home.step).isEqualTo(HomeStep.Browsing)
        assertThat(home.notice).isEqualTo(SourceNotice.Failed(IngestionErrorCode.SOURCE_AUTH_FAILED))
    }

    @Test
    fun `a ready source says nothing, and a choice with no list behind it says the server was not reached`() {
        assertThat(selected(source(SourceStatus.READY)).asHomeSource().notice).isNull()

        // Offline: the device knows which source, the server could not be asked.
        // The rails are drawn — and the notice says they may be old, with "try
        // again" and "change source" (US-024, "Indisponibilité et hors ligne").
        val offline = ActiveSourceState.Selected(SOURCE, source = null, sources = emptyList())
        assertThat(offline.asHomeSource())
            .isEqualTo(HomeSource(HomeStep.Browsing, SOURCE, SourceNotice.Unreached))
    }

    @Test
    fun `a sibling source changing does not change what the home screen reads`() {
        val mine = source(SourceStatus.READY)
        val before = ActiveSourceState.Selected(SOURCE, mine, listOf(mine, source(SourceStatus.SYNCING, id = OTHER)))
        val after = ActiveSourceState.Selected(SOURCE, mine, listOf(mine, source(SourceStatus.READY, id = OTHER)))

        // Equal, so `distinctUntilChanged` swallows it and the rails do not reload.
        assertThat(after.asHomeSource()).isEqualTo(before.asHomeSource())
    }

    // ---- partial answers (S11-05) -----------------------------------------------

    @Test
    fun `a failed progress read keeps the cards on screen and says so`() {
        val shown = browsing(continueWatching = listOf(film("film-a")))

        val after = shown.withContinue(SOURCE, LumoResult.Failure(LumoError.Offline(java.io.IOException("down"))))

        assertThat(after.continueWatching.map { it.key }).isEqualTo(shown.continueWatching.map { it.key })
        assertThat(after.continueFailed).isTrue()
        assertThat(after.sections.first()).isInstanceOf(HomeSection.Continue::class.java)
    }

    @Test
    fun `a failed progress read with nothing shown is never the blank invitation`() {
        val after = browsing().withContinue(SOURCE, LumoResult.Failure(LumoError.Unreadable(502, null)))

        assertThat(after.settled).isTrue()
        assertThat(after.blank).isFalse()
        assertThat(after.continueFailed).isTrue()
    }

    @Test
    fun `a successful read replaces the cards and lifts the notice`() {
        val failed = browsing(continueWatching = listOf(film("film-a")))
            .withContinue(SOURCE, LumoResult.Failure(LumoError.Unreadable(502, null)))

        val after = failed.withContinue(SOURCE, LumoResult.Success(listOf(film("film-b"))))

        assertThat(after.continueWatching.map { it.key }).containsExactly(film("film-b").key)
        assertThat(after.continueFailed).isFalse()
    }

    @Test
    fun `an answer for a source no longer on screen changes nothing`() {
        val shown = browsing(continueWatching = listOf(film("film-a")))

        assertThat(shown.withContinue("another-source", LumoResult.Success(emptyList()))).isEqualTo(shown)
    }

    // ---- "Remove from Continue watching" (S12-04) ------------------------------

    @Test
    fun `a confirmed removal takes the card out, and only that card`() {
        val shown = browsing(continueWatching = listOf(film("film-a"), film("film-b")))

        val after = shown.afterRemoval(SOURCE, film("film-a").key, LumoResult.Success(Unit))

        assertThat(after.continueWatching.map { it.key }).containsExactly(film("film-b").key)
        assertThat(after.removeFailed).isFalse()
    }

    @Test
    fun `CW-26 a removal not confirmed keeps the card and says so`() {
        val shown = browsing(continueWatching = listOf(film("film-a")))

        val after = shown.afterRemoval(
            SOURCE,
            film("film-a").key,
            LumoResult.Failure(LumoError.Offline(java.io.IOException("down"))),
        )

        assertThat(after.continueWatching.map { it.key }).containsExactly(film("film-a").key)
        assertThat(after.removeFailed).isTrue()
    }

    @Test
    fun `removing the last card removes the rail`() {
        val after = browsing(continueWatching = listOf(film("film-a")))
            .afterRemoval(SOURCE, film("film-a").key, LumoResult.Success(Unit))

        assertThat(after.sections.filterIsInstance<HomeSection.Continue>()).isEmpty()
    }

    @Test
    fun `a removal answered for another source changes nothing`() {
        val shown = browsing(continueWatching = listOf(film("film-a")))

        assertThat(shown.afterRemoval("another-source", film("film-a").key, LumoResult.Success(Unit))).isEqualTo(shown)
    }

    @Test
    fun `changing source forgets a failed removal`() {
        val failed = browsing(continueWatching = listOf(film("film-a")))
            .afterRemoval(SOURCE, film("film-a").key, LumoResult.Failure(LumoError.Unreadable(502, null)))

        assertThat(failed.showing(HomeSource(HomeStep.Browsing, "another-source")).removeFailed).isFalse()
    }

    @Test
    fun `an unresolved favourite stays in the rail, named unavailable`() {
        val state = browsing(
            favorites = listOf(
                favorite("channel-a"),
                favorite("channel-b", position = 1).let { it.copy(resolved = false, channel = it.channel.copy(name = "")) },
            ),
        )

        val rail = state.sections.filterIsInstance<HomeSection.Favorites>().single()

        assertThat(rail.railChannels("Details unavailable").map { it.name })
            .containsExactly("Channel channel-a", "Details unavailable").inOrder()
        assertThat(rail.unresolvedIds).containsExactly("channel-b")
    }

    // ---- content gone (S12-05, CW-28) ----------------------------------------

    @Test
    fun `CW-28 a gone card is part of the rail, and the screen is not blank`() {
        val gone = ContinueItem.Unavailable("film:f2", SOURCE, 0, null, UnavailableKind.FILM, "f2")

        val state = browsing(continueWatching = listOf(film("f1"), gone))

        assertThat(state.sections.filterIsInstance<HomeSection.Continue>().single().items.map { it.key })
            .containsExactly("film:f1", "film:f2").inOrder()
        assertThat(state.blank).isFalse()
    }

    @Test
    fun `CW-28 removing a gone card takes it out once the server confirms`() {
        val gone = ContinueItem.Unavailable("film:f2", SOURCE, 0, "Film f2", UnavailableKind.FILM, "f2")

        val state = browsing(continueWatching = listOf(film("f1"), gone))
            .afterRemoval(SOURCE, gone.key, LumoResult.Success(Unit))

        assertThat(state.continueWatching.map { it.key }).containsExactly("film:f1")
    }

    @Test
    fun `CW-28 a failed lookup keeps the cards as they were`() {
        val gone = ContinueItem.Unavailable("film:f2", SOURCE, 0, null, UnavailableKind.FILM, "f2")

        val state = browsing(continueWatching = listOf(film("f1"), gone))
            .withContinue(SOURCE, LumoResult.Failure(LumoError.Offline(java.io.IOException("offline"))))

        assertThat(state.continueWatching.map { it.key }).containsExactly("film:f1", "film:f2").inOrder()
        assertThat(state.continueFailed).isTrue()
    }

    // ---- My list (S18-05) ----------------------------------------------------

    @Test
    fun `My list is the second rail, right after Continue`() {
        val state = browsing(
            continueWatching = listOf(film("film-a")),
            recent = listOf(channel("c1")),
            watchlist = listOf(saved("w1")),
        )

        assertThat(state.sections.map { it::class }).containsExactly(
            HomeSection.Continue::class,
            HomeSection.Watchlist::class,
            HomeSection.Live::class,
        ).inOrder()
    }

    @Test
    fun `My list shows the active source's titles only, capped to a rail`() {
        val mine = (1..HOME_RAIL_SIZE + 3).map { saved("w$it") }
        val state = browsing(watchlist = mine + saved("other", source = OTHER))

        val rail = state.sections.filterIsInstance<HomeSection.Watchlist>().single()
        assertThat(rail.entries).hasSize(HOME_RAIL_SIZE)
        assertThat(rail.entries.map { it.sourceId }.toSet()).containsExactly(SOURCE)
    }

    @Test
    fun `an empty My list is no rail, and a failed read keeps the one on screen`() {
        assertThat(browsing().sections.none { it is HomeSection.Watchlist }).isTrue()

        val shown = browsing(watchlist = listOf(saved("w1")))
        val after = shown.withWatchlist(SOURCE, LumoResult.Failure(LumoError.Offline(java.io.IOException("down"))))

        assertThat(after.watchlist).isEqualTo(shown.watchlist)
        assertThat(after.watchlistLoaded).isTrue()
    }

    @Test
    fun `the blank invitation waits for My list to answer`() {
        val waiting = browsing().copy(watchlistLoaded = false)
        assertThat(waiting.blank).isFalse()

        val answered = waiting.withWatchlist(SOURCE, LumoResult.Success(emptyList()))
        assertThat(answered.blank).isTrue()
    }

    @Test
    fun `another source drops My list and waits for its own`() {
        val shown = browsing(watchlist = listOf(saved("w1")))

        val switched = shown.showing(HomeSource(HomeStep.Browsing, sourceId = OTHER))
        val late = switched.withWatchlist(SOURCE, LumoResult.Success(listOf(saved("w2"))))

        assertThat(switched.watchlist).isEmpty()
        assertThat(switched.watchlistLoaded).isFalse()
        assertThat(late).isEqualTo(switched)
    }

    // ---- the catalogue, on the television (S18-05) ----------------------------

    @Test
    fun `the catalogue closes the screen, films then series`() {
        val state = browsing(favorites = listOf(favorite("channel-a")), recent = listOf(channel("channel-b")))
            .withFilms(SOURCE, LumoResult.Success(listOf(vod("f1"))))
            .withSeries(SOURCE, LumoResult.Success(listOf(series("s1"))))

        assertThat(state.sections.map { it::class }).containsExactly(
            HomeSection.Favorites::class,
            HomeSection.Live::class,
            HomeSection.Films::class,
            HomeSection.SeriesCatalogue::class,
        ).inOrder()
    }

    @Test
    fun `a source without films has no Films rail, and one with films is never blank`() {
        val state = browsing().withFilms(SOURCE, LumoResult.Success(emptyList()))
        assertThat(state.blank).isTrue()

        val filled = state.withSeries(SOURCE, LumoResult.Success(listOf(series("s1"))))
        assertThat(filled.blank).isFalse()
        assertThat(filled.sections.map { it::class })
            .containsExactly(HomeSection.LiveEntries::class, HomeSection.SeriesCatalogue::class).inOrder()
    }

    @Test
    fun `the catalogue rails keep the source's order, are capped, and leave out what is flagged adult`() {
        val listed = listOf(vod("adult", adult = true)) + (1..CATALOGUE_RAIL_SIZE + 5).map { vod("f$it") }
        val rail = browsing().withFilms(SOURCE, LumoResult.Success(listed))
            .sections.filterIsInstance<HomeSection.Films>().single().films

        assertThat(rail).hasSize(CATALOGUE_RAIL_SIZE)
        assertThat(rail.map { it.id }.take(2)).containsExactly("f1", "f2").inOrder()
    }

    @Test
    fun `a failed catalogue read keeps the rail, and another source's answer changes nothing`() {
        val state = browsing().withFilms(SOURCE, LumoResult.Success(listOf(vod("f1"))))

        assertThat(state.withFilms(SOURCE, LumoResult.Failure(LumoError.Offline(java.io.IOException())))).isEqualTo(state)
        assertThat(state.withFilms(OTHER, LumoResult.Success(listOf(vod("f2"))))).isEqualTo(state)
        assertThat(state.withChannels(OTHER, LumoResult.Success(listOf(channel("c"))))).isEqualTo(state)
        assertThat(state.withSeries(OTHER, LumoResult.Success(listOf(series("s"))))).isEqualTo(state)
    }

    @Test
    fun `the Live rail goes on with what is on air, without the watched and the favourites`() {
        val state = browsing(favorites = listOf(favorite("starred")), recent = listOf(channel("watched")))
            .withChannels(
                SOURCE,
                LumoResult.Success(listOf("starred", "silent", "watched", "on-1", "on-2").map { channel(it) }),
            )
            .copy(onAir = listOf("starred", "watched", "on-1", "on-2").associateWith { programme(it) })

        val live = state.sections.filterIsInstance<HomeSection.Live>().single()
        assertThat(live.channels.map { it.id }).containsExactly("watched", "on-1", "on-2").inOrder()
        assertThat(live.onNow).isTrue()
        // Asked separately: the watched first, the source's channels on their own.
        assertThat(state.liveChannelIds).containsExactly("watched")
        assertThat(state.candidateChannelIds).contains("silent")
    }

    @Test
    fun `without a guide the Live rail is what it was`() {
        val state = browsing(recent = listOf(channel("watched")))
            .withChannels(SOURCE, LumoResult.Success(listOf(channel("other"))))

        val live = state.sections.filterIsInstance<HomeSection.Live>().single()
        assertThat(live.channels.map { it.id }).containsExactly("watched")
        assertThat(live.onNow).isFalse()
    }

    @Test
    fun `the Live rail is capped, and a full one still shows something new`() {
        val state = browsing(recent = (1..HOME_RAIL_SIZE + 3).map { channel("recent-$it") })
            .withChannels(SOURCE, LumoResult.Success((1..30).map { channel("on-$it") }))
            .copy(onAir = (1..30).associate { "on-$it" to programme("on-$it") })

        val live = state.sections.filterIsInstance<HomeSection.Live>().single().channels
        assertThat(live).hasSize(LIVE_RAIL_SIZE)
        assertThat(live.drop(HOME_RAIL_SIZE).map { it.id }).containsExactly("on-1", "on-2", "on-3", "on-4").inOrder()
    }

    @Test
    fun `the television waits for the catalogue before it says there is nothing`() {
        val waiting = browsing().copy(withCatalogue = true)
        assertThat(waiting.blank).isFalse()
        assertThat(waiting.waiting).isTrue()

        assertThat(waiting.copy(catalogueLoaded = true).blank).isTrue()
    }

    @Test
    fun `another source drops the catalogue and waits for its own`() {
        val state = browsing().copy(withCatalogue = true, catalogueLoaded = true)
            .withFilms(SOURCE, LumoResult.Success(listOf(vod("f1"))))
            .withChannels(SOURCE, LumoResult.Success(listOf(channel("c1"))))
            .showing(HomeSource(HomeStep.Browsing, OTHER))

        assertThat(state.films).isEmpty()
        assertThat(state.channels).isEmpty()
        assertThat(state.catalogueLoaded).isFalse()
        assertThat(state.withCatalogue).isTrue()
    }

    // ---- fixtures ------------------------------------------------------------

    private fun vod(id: String, adult: Boolean = false) = VodItem(
        id = id,
        sourceId = SOURCE,
        categoryId = null,
        name = "Film $id",
        posterUrl = null,
        year = null,
        durationSeconds = null,
        rating = null,
        plot = null,
        isAdult = adult,
    )

    private fun series(id: String) = Series(
        id = id,
        sourceId = SOURCE,
        categoryId = null,
        name = "Series $id",
        posterUrl = null,
        year = null,
        episodeRunTime = null,
        rating = null,
        plot = null,
        isAdult = false,
    )

    private fun programme(id: String) = EpgProgramme(
        id = id,
        title = "Programme $id",
        description = null,
        startsAt = Instant.EPOCH,
        endsAt = Instant.EPOCH.plusSeconds(3_600),
        category = null,
    )

    private fun browsing(
        continueWatching: List<ContinueItem> = emptyList(),
        favorites: List<FavoriteChannel> = emptyList(),
        recent: List<Channel> = emptyList(),
        watchlist: List<WatchlistEntry> = emptyList(),
    ) = HomeState(
        step = HomeStep.Browsing,
        sourceId = SOURCE,
        continueWatching = continueWatching,
        groups = listOf(group("group-1", 0), group("group-2", 1)),
        favorites = favorites,
        recent = recent,
        watchlist = watchlist,
        continueLoaded = true,
        favoritesLoaded = true,
        recentLoaded = true,
        watchlistLoaded = true,
    )

    private fun saved(id: String, source: String = SOURCE) = WatchlistEntry(
        id = id,
        sourceId = source,
        type = WatchlistType.Film,
        contentId = "film-$id",
        available = true,
        title = "Saved $id",
        posterUrl = null,
        addedAt = Instant.EPOCH,
    )

    private fun group(id: String, position: Int) =
        FavoriteGroup(id = id, name = id, position = position, isDefault = position == 0)

    private fun channel(id: String, source: String = SOURCE) = Channel(
        id = id,
        sourceId = source,
        categoryId = null,
        name = "Channel $id",
        logoUrl = null,
        number = null,
        quality = null,
        isAdult = false,
    )

    private fun favorite(
        channelId: String,
        source: String = SOURCE,
        group: String = "group-1",
        position: Int = 0,
        favoriteId: String = "favorite-$channelId",
    ) = FavoriteChannel(
        favoriteId = favoriteId,
        groupId = group,
        position = position,
        channel = channel(channelId, source),
    )

    private fun film(id: String) = ContinueItem.Film(
        ResumableFilm(
            film = VodItem(
                id = id,
                sourceId = SOURCE,
                categoryId = null,
                name = "Film $id",
                posterUrl = null,
                year = null,
                durationSeconds = null,
                rating = null,
                plot = null,
                isAdult = false,
            ),
            progress = WatchProgress(SOURCE, id, positionMs = 1_000, durationMs = null),
        ),
    )

    private fun selected(source: Source) =
        ActiveSourceState.Selected(source.id.toString(), source, listOf(source))

    private fun source(
        status: SourceStatus,
        step: SyncStep? = null,
        error: IngestionErrorCode? = null,
        id: String = SOURCE,
    ) = Source(
        id = UUID.fromString(id),
        label = "Test source",
        kind = SourceKind.M3U_URL,
        status = status,
        autoSync = true,
        syncStep = step,
        errorCode = error,
    )

    private companion object {
        const val SOURCE = "00000000-0000-0000-0000-00000000000a"
        const val OTHER = "00000000-0000-0000-0000-00000000000b"
    }
}
