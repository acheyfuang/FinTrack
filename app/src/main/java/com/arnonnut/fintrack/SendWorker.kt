package com.arnonnut.fintrack

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.io.IOException

/** Sends one inbox entry to the script. */
class SendWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val inbox = Inbox.get(applicationContext)
        val rules = Rules(applicationContext)
        val entry = inbox.find(inputData.getLong(ENTRY_ID, -1)) ?: return Result.failure()

        // queued again when the connection is saved
        if (!rules.isConnected) return Result.failure()

        val body = messageBody(rules.scriptKey, entry, rules.keywords)
        return try {
            inbox.setReply(entry.id, postToScript(rules.scriptUrl, body))
            Result.success()
        } catch (_: IOException) {
            Result.retry()
        }
    }

    companion object {
        private const val ENTRY_ID = "entryId"

        fun enqueue(context: Context, entryId: Long) {
            val request = OneTimeWorkRequestBuilder<SendWorker>()
                .setInputData(workDataOf(ENTRY_ID to entryId))
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                )
                .build()
            // KEEP: don't queue the same entry twice
            WorkManager.getInstance(context)
                .enqueueUniqueWork("entry-$entryId", ExistingWorkPolicy.KEEP, request)
        }
    }
}
