package tv.lumo.android.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import tv.lumo.android.core.common.di.Dispatcher
import tv.lumo.android.core.common.di.LumoDispatcher
import tv.lumo.android.core.data.repository.DataStoreRecentSearchesRepository
import tv.lumo.android.core.data.repository.RecentSearchesRepository

/** Names the Preferences DataStore the recent searches live in (S21-01). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
internal annotation class RecentSearchPreferences

@Module
@InstallIn(SingletonComponent::class)
internal object RecentSearchesModule {

    @Provides
    @Singleton
    @RecentSearchPreferences
    fun recentSearchPreferences(
        @ApplicationContext context: Context,
        @Dispatcher(LumoDispatcher.IO) io: CoroutineDispatcher,
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        // Losing this file costs six chips: replaced rather than reported.
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        scope = CoroutineScope(SupervisorJob() + io),
        produceFile = { context.preferencesDataStoreFile(RECENT_SEARCHES_FILE) },
    )

    private const val RECENT_SEARCHES_FILE = "recent_searches"
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class RecentSearchesBindingsModule {

    @Binds
    @Singleton
    abstract fun recentSearches(impl: DataStoreRecentSearchesRepository): RecentSearchesRepository
}
