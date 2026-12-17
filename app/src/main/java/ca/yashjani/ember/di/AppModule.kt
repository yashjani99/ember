package ca.yashjani.ember.di

import ca.yashjani.ember.core.time.SystemTimeSource
import ca.yashjani.ember.core.time.TimeSource
import ca.yashjani.ember.data.repo.FastChangeListener
import ca.yashjani.ember.data.repo.RewardsRepository
import ca.yashjani.ember.data.repo.ScheduleChangeListener
import ca.yashjani.ember.widget.WidgetUpdater
import ca.yashjani.ember.work.AlarmScheduler
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import dagger.multibindings.Multibinds

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {
    @Binds
    abstract fun bindTimeSource(impl: SystemTimeSource): TimeSource

    @Multibinds
    abstract fun fastChangeListeners(): Set<FastChangeListener>

    @Multibinds
    abstract fun scheduleChangeListeners(): Set<ScheduleChangeListener>

    @Binds
    @IntoSet
    abstract fun alarmsOnFastChange(impl: AlarmScheduler): FastChangeListener

    @Binds
    @IntoSet
    abstract fun rewardsOnFastChange(impl: RewardsRepository): FastChangeListener

    @Binds
    @IntoSet
    abstract fun widgetOnFastChange(impl: WidgetUpdater): FastChangeListener

    @Binds
    @IntoSet
    abstract fun widgetOnScheduleChange(impl: WidgetUpdater): ScheduleChangeListener

    @Binds
    @IntoSet
    abstract fun alarmsOnScheduleChange(impl: AlarmScheduler): ScheduleChangeListener
}
