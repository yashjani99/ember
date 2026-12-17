package ca.yashjani.ember.work

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Enqueues the periodic WorkManager jobs (widget refresh, weekly recap, backup). Idempotent. */
@Singleton
class BackgroundScheduler
@Inject
constructor(@param:ApplicationContext private val context: Context) {
    suspend fun ensureScheduled() {
        // Filled in by later phases.
        context.packageName
    }
}
