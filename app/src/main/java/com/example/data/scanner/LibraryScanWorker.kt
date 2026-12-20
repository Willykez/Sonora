package com.example.data.scanner

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.SonoraApplication
import com.example.core.permissions.MediaPermissions
import java.util.concurrent.TimeUnit

/**
 * Deferred, battery-friendly local media rescan worker using WorkManager.
 * Strictly offline — never declares network constraints.
 */
class LibraryScanWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!MediaPermissions.hasMediaPermission(applicationContext)) {
            return Result.success()
        }
        val app = applicationContext as? SonoraApplication ?: return Result.success()
        return runCatching {
            app.container.scanner.scanMediaStore()
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "sonora_periodic_library_scan"

        fun schedule(context: Context, intervalHours: Int) {
            val wm = WorkManager.getInstance(context)
            if (intervalHours <= 0) {
                wm.cancelUniqueWork(UNIQUE_WORK_NAME)
                return
            }
            val safeHours = intervalHours.coerceAtLeast(1).toLong()
            val request = PeriodicWorkRequestBuilder<LibraryScanWorker>(safeHours, TimeUnit.HOURS)
                .build()
            wm.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
