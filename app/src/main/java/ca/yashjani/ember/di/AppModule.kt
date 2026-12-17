package ca.yashjani.ember.di

import ca.yashjani.ember.core.time.SystemTimeSource
import ca.yashjani.ember.core.time.TimeSource
import ca.yashjani.ember.data.repo.FastChangeListener
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {
    @Binds
    abstract fun bindTimeSource(impl: SystemTimeSource): TimeSource

    /** Widget, alarms and rewards each contribute a listener with @IntoSet. */
    @Multibinds
    abstract fun fastChangeListeners(): Set<FastChangeListener>
}
