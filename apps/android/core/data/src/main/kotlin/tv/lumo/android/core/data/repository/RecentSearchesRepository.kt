package tv.lumo.android.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import tv.lumo.android.core.data.di.RecentSearchPreferences

/**
 * The searches recently opened on this device (S21-01, prototype `tv/lib.js`).
 *
 * A search is remembered when one of its results is opened, not at every letter:
 * what is kept is what led somewhere. Lower case, at least two characters, the
 * newest first, six at most, one list per account and source — a query typed
 * against one playlist means nothing against another.
 *
 * **On this device only, never synchronised**, like the playback settings: the
 * contract has no field for it, and a list of what somebody typed is not worth
 * sending to a server (AGENTS.md §3, on n'invente rien).
 */
interface RecentSearchesRepository {

    fun recent(accountId: String?, sourceId: String): Flow<List<String>>

    suspend fun remember(accountId: String?, sourceId: String, query: String)

    companion object {
        const val MAX = 6
        const val MIN_LENGTH = 2

        /** The rule, in one place: what [remember] keeps, newest first. */
        fun merged(current: List<String>, query: String): List<String> {
            val kept = query.trim().lowercase(Locale.ROOT)
            if (kept.codePointCount(0, kept.length) < MIN_LENGTH) return current
            return (listOf(kept) + current.filter { it != kept }).take(MAX)
        }
    }
}

@Singleton
internal class DataStoreRecentSearchesRepository @Inject constructor(
    @RecentSearchPreferences private val store: DataStore<Preferences>,
) : RecentSearchesRepository {

    override fun recent(accountId: String?, sourceId: String): Flow<List<String>> =
        store.data.map { it[key(accountId, sourceId)].asList() }.distinctUntilChanged()

    override suspend fun remember(accountId: String?, sourceId: String, query: String) {
        store.edit { prefs ->
            val key = key(accountId, sourceId)
            val next = RecentSearchesRepository.merged(prefs[key].asList(), query)
            prefs[key] = next.joinToString(SEPARATOR)
        }
    }

    private fun key(accountId: String?, sourceId: String) =
        stringPreferencesKey("recent:${accountId.orEmpty()}:$sourceId")

    private fun String?.asList(): List<String> =
        this?.split(SEPARATOR)?.filter { it.isNotEmpty() }.orEmpty()

    private companion object {
        /** A line break cannot be typed on the keyboard, so it cannot be in a query. */
        const val SEPARATOR = "\n"
    }
}

/** A [RecentSearchesRepository] in memory, for tests and previews. */
class InMemoryRecentSearchesRepository : RecentSearchesRepository {

    private val lists = MutableStateFlow<Map<String, List<String>>>(emptyMap())

    override fun recent(accountId: String?, sourceId: String): Flow<List<String>> =
        lists.map { it["$accountId:$sourceId"].orEmpty() }.distinctUntilChanged()

    override suspend fun remember(accountId: String?, sourceId: String, query: String) {
        val key = "$accountId:$sourceId"
        lists.update { it + (key to RecentSearchesRepository.merged(it[key].orEmpty(), query)) }
    }
}
