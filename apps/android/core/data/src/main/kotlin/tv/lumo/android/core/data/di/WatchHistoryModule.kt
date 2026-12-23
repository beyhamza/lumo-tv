package tv.lumo.android.core.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import tv.lumo.android.core.data.repository.DefaultWatchHistoryRepository
import tv.lumo.android.core.data.repository.WatchHistoryRepository

/** The library's History tab (S21-02): an interface so its view model takes a plain fake. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class WatchHistoryModule {

    @Binds
    @Singleton
    abstract fun watchHistoryRepository(impl: DefaultWatchHistoryRepository): WatchHistoryRepository
}
