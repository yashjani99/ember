package ca.yashjani.ember.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

// Placeholders until the recap (Phase 10) and backup (Phase 9) workers land.
@HiltWorker
class RecapWorker
@AssistedInject
constructor(@Assisted context: Context, @Assisted params: WorkerParameters) :
    CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = Result.success()
}

@HiltWorker
class BackupWorker
@AssistedInject
constructor(@Assisted context: Context, @Assisted params: WorkerParameters) :
    CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = Result.success()
}
