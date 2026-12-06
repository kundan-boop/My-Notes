package com.example.data.backup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class BackupRetryWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val service = BackupService.getInstance(applicationContext)
        val ok = service.performBackup(force = false, trigger = "retry_worker")
        return if (ok) Result.success() else Result.retry()
    }
}
