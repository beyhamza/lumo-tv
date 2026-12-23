package tv.lumo.android.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import tv.lumo.android.core.common.playback.SubtitleSize
import tv.lumo.android.core.common.playback.TrackPreferences

/**
 * Playback preferences, local to this device and never synchronised (S13-02/03/05, Q6).
 *
 * <h2>Two scopes in one file</h2>
 *
 * - **Per account on this device**: audio language, subtitles on/off and their
 *   language, subtitle size on a television (S21-03), next episode automatically,
 *   floating window on leaving (S15-02). Account A's choices are never applied
 *   to account B, and A finds them again on coming back (PS-02).
 * - **Per installation**: playback on mobile data (Q7). Kept across a change of
 *   account — it is about the phone's data plan, not about a person. The Direct's
 *   video preview on a television too (S21-03): it is about what the box can decode.
 *
 * <h2>Initial values (Q6)</h2>
 *
 * The first time an account plays something here, its audio and subtitle
 * languages are seeded from the interface language and **written**, so changing
 * the interface language later does not move them (PS-01). Subtitles start off,
 * the next episode starts automatically, mobile data is allowed, and leaving the
 * application during a playback opens the floating window.
 *
 * <h2>Writes say whether they happened</h2>
 *
 * Every setter returns false when the file could not be written, so a screen can
 * say "applied for this playback, preference not saved" instead of announcing a
 * saved preference that is not (PS-07).
 */
interface PlaybackPreferencesRepository {

    /**
     * The settings screen's view, for the current account: languages, next
     * episode and mobile data (S13-04). Languages not seeded yet are shown as
     * they would be seeded — the interface language, subtitles off — without
     * being written: reading the screen is not a first use.
     */
    val settings: Flow<PlaybackSettings>

    /** The languages to open the next stream with, seeding them on first use. */
    suspend fun trackPreferences(): TrackPreferences

    suspend fun saveTrackPreferences(preferences: TrackPreferences): Boolean

    suspend fun autoplayNext(): Boolean

    suspend fun setAutoplayNext(enabled: Boolean): Boolean

    /**
     * "Floating window when leaving the application" (S15-02), Android mobile only.
     * On by default. The player's button opens the window whatever this says: the
     * setting is about leaving, not about the window.
     */
    val floatingWindowOnLeave: Flow<Boolean>

    suspend fun setFloatingWindowOnLeave(enabled: Boolean): Boolean

    /** Android mobile only; a television never reads it. */
    suspend fun mobileDataAllowed(): Boolean

    val mobileDataAllowedChanges: Flow<Boolean>

    suspend fun setMobileDataAllowed(allowed: Boolean): Boolean

    /** How big a television draws subtitles (S21-03). Per account; [SubtitleSize.Medium] until chosen. */
    val subtitleSize: Flow<SubtitleSize>

    suspend fun setSubtitleSize(size: SubtitleSize): Boolean

    /**
     * "Video preview in the Direct" (S21-03), television only. On by default, and
     * per installation: a box that cannot decode a preview cannot for anybody.
     */
    val livePreviewEnabled: Flow<Boolean>

    suspend fun setLivePreviewEnabled(enabled: Boolean): Boolean
}

data class PlaybackSettings(
    /** Audio language, subtitles on/off and their language — the store the player opens streams with. */
    val tracks: TrackPreferences = TrackPreferences.NONE,
    val autoplayNext: Boolean = true,
    val mobileDataAllowed: Boolean = true,
    /** S15-02: leaving the application during a playback opens the floating window. */
    val floatingWindowOnLeave: Boolean = true,
    /** S21-03, television only: how big subtitles are drawn. */
    val subtitleSize: SubtitleSize = SubtitleSize.Medium,
    /** S21-03, television only: the focused channel plays, muted, beside the Direct's list. */
    val livePreviewEnabled: Boolean = true,
)

/**
 * [PlaybackPreferencesRepository] over one Preferences DataStore.
 *
 * @param accountId the signed-in account, or null. Without one nothing is
 *   written and the defaults are answered: a preference belongs to somebody.
 * @param interfaceLanguage the language the interface is shown in, read at the
 *   moment of the first seeding only.
 */
internal class DataStorePlaybackPreferences(
    private val preferences: DataStore<Preferences>,
    private val accountId: suspend () -> String?,
    accountIds: Flow<String?>,
    private val interfaceLanguage: () -> String?,
) : PlaybackPreferencesRepository {

    private val data: Flow<Preferences> = preferences.data
        .catch { cause -> if (cause is IOException) emit(emptyPreferences()) else throw cause }

    override val settings: Flow<PlaybackSettings> = combine(data, accountIds) { stored, account ->
        PlaybackSettings(
            tracks = account?.let { tracksOf(stored, it) ?: seed() } ?: TrackPreferences.NONE,
            autoplayNext = account?.let { stored[autoplayKey(it)] } ?: true,
            mobileDataAllowed = stored[MOBILE_DATA_ALLOWED] ?: true,
            floatingWindowOnLeave = account?.let { stored[floatingWindowKey(it)] } ?: true,
            subtitleSize = subtitleSizeOf(stored, account),
            livePreviewEnabled = stored[LIVE_PREVIEW] ?: true,
        )
    }

    override val floatingWindowOnLeave: Flow<Boolean> =
        combine(data, accountIds) { stored, account -> account?.let { stored[floatingWindowKey(it)] } ?: true }

    override val mobileDataAllowedChanges: Flow<Boolean> =
        combine(data, accountIds) { stored, _ -> stored[MOBILE_DATA_ALLOWED] ?: true }

    override val subtitleSize: Flow<SubtitleSize> = combine(data, accountIds, ::subtitleSizeOf)

    override val livePreviewEnabled: Flow<Boolean> = data.map { it[LIVE_PREVIEW] ?: true }

    private fun subtitleSizeOf(stored: Preferences, account: String?): SubtitleSize =
        SubtitleSize.fromKey(account?.let { stored[subtitleSizeKey(it)] })

    override suspend fun trackPreferences(): TrackPreferences {
        val account = accountId() ?: return TrackPreferences.NONE
        tracksOf(data.first(), account)?.let { return it }

        // First use on this device: the interface language, subtitles off (Q6).
        val seeded = seed()
        saveTrackPreferences(seeded)
        return seeded
    }

    /** The account's stored languages, or null when they were never seeded here. */
    private fun tracksOf(stored: Preferences, account: String): TrackPreferences? =
        if (stored[seededKey(account)] != true) {
            null
        } else {
            TrackPreferences(
                audioLanguage = stored[audioKey(account)],
                subtitlesEnabled = stored[subtitlesOnKey(account)] ?: false,
                subtitleLanguage = stored[subtitleLanguageKey(account)],
            )
        }

    /** What a first use writes: the interface language for both, subtitles off (Q6). */
    private fun seed(): TrackPreferences {
        val language = interfaceLanguage()?.takeIf { it.isNotBlank() }
        return TrackPreferences(audioLanguage = language, subtitleLanguage = language)
    }

    override suspend fun saveTrackPreferences(preferences: TrackPreferences): Boolean {
        val account = accountId() ?: return false
        return write {
            it[seededKey(account)] = true
            it.setOrRemove(audioKey(account), preferences.audioLanguage)
            it[subtitlesOnKey(account)] = preferences.subtitlesEnabled
            it.setOrRemove(subtitleLanguageKey(account), preferences.subtitleLanguage)
        }
    }

    override suspend fun autoplayNext(): Boolean {
        val account = accountId() ?: return true
        return data.first()[autoplayKey(account)] ?: true
    }

    override suspend fun setAutoplayNext(enabled: Boolean): Boolean {
        val account = accountId() ?: return false
        return write { it[autoplayKey(account)] = enabled }
    }

    override suspend fun setFloatingWindowOnLeave(enabled: Boolean): Boolean {
        val account = accountId() ?: return false
        return write { it[floatingWindowKey(account)] = enabled }
    }

    override suspend fun mobileDataAllowed(): Boolean = data.first()[MOBILE_DATA_ALLOWED] ?: true

    override suspend fun setMobileDataAllowed(allowed: Boolean): Boolean =
        write { it[MOBILE_DATA_ALLOWED] = allowed }

    override suspend fun setSubtitleSize(size: SubtitleSize): Boolean {
        val account = accountId() ?: return false
        return write { it[subtitleSizeKey(account)] = size.key }
    }

    override suspend fun setLivePreviewEnabled(enabled: Boolean): Boolean =
        write { it[LIVE_PREVIEW] = enabled }

    private suspend fun write(change: (androidx.datastore.preferences.core.MutablePreferences) -> Unit): Boolean =
        try {
            preferences.edit(change)
            true
        } catch (_: IOException) {
            false
        }

    private fun androidx.datastore.preferences.core.MutablePreferences.setOrRemove(
        key: Preferences.Key<String>,
        value: String?,
    ) {
        if (value == null) remove(key) else set(key, value)
    }

    private companion object {
        val MOBILE_DATA_ALLOWED = booleanPreferencesKey("mobile_data_allowed")
        val LIVE_PREVIEW = booleanPreferencesKey("live_preview")

        fun seededKey(account: String) = booleanPreferencesKey("$account.seeded")
        fun audioKey(account: String) = stringPreferencesKey("$account.audio_language")
        fun subtitlesOnKey(account: String) = booleanPreferencesKey("$account.subtitles_enabled")
        fun subtitleLanguageKey(account: String) = stringPreferencesKey("$account.subtitle_language")
        fun subtitleSizeKey(account: String) = stringPreferencesKey("$account.subtitle_size")
        fun autoplayKey(account: String) = booleanPreferencesKey("$account.autoplay_next")
        fun floatingWindowKey(account: String) = booleanPreferencesKey("$account.floating_window_on_leave")
    }
}
