package ca.yashjani.ember

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import ca.yashjani.ember.work.AlarmScheduler
import ca.yashjani.ember.work.BackgroundScheduler
import ca.yashjani.ember.work.Notifications
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp
class EmberApplication :
    Application(),
    Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory

    @Inject lateinit var alarms: AlarmScheduler

    @Inject lateinit var background: BackgroundScheduler

    /** App-lifetime scope for fire-and-forget housekeeping. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        appScope.launch {
            alarms.rescheduleAll()
            background.ensureScheduled()
        }
    }
}
