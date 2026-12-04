package com.example.discovery

import android.content.Context
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.worker.DownloadAssetWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class DownloadQueueStatus {
    QUEUED,
    DOWNLOADING,
    IMPORTED,
    DUPLICATE,
    FAILED
}

data class DownloadQueueEntry(
    val queueId: String = UUID.randomUUID().toString(),
    val item: RemoteAssetItem,
    val status: DownloadQueueStatus = DownloadQueueStatus.QUEUED,
    val progress: Float = 0f,
    val attempts: Int = 1,
    val message: String = "Queued"
)

class DownloadQueueManager(context: Context) {
    private val appContext = context.applicationContext
    private val workManager: WorkManager by lazy { WorkManager.getInstance(appContext) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _queue = MutableStateFlow<List<DownloadQueueEntry>>(emptyList())
    val queue: StateFlow<List<DownloadQueueEntry>> = _queue.asStateFlow()

    fun enqueue(item: RemoteAssetItem, wifiOnly: Boolean) {
        val existing = _queue.value.firstOrNull {
            it.item.downloadUrl == item.downloadUrl &&
                (it.status == DownloadQueueStatus.QUEUED || it.status == DownloadQueueStatus.DOWNLOADING)
        }
        if (existing != null) return

        val entry = DownloadQueueEntry(item = item)
        _queue.update { listOf(entry) + it }
        launchWork(entry.queueId, item, wifiOnly)
    }

    fun retry(queueId: String, wifiOnly: Boolean) {
        val target = _queue.value.firstOrNull { it.queueId == queueId } ?: return
        _queue.update { list ->
            list.map {
                if (it.queueId == queueId) {
                    it.copy(
                        status = DownloadQueueStatus.QUEUED,
                        progress = 0f,
                        attempts = it.attempts + 1,
                        message = "Retrying (attempt ${it.attempts + 1})..."
                    )
                } else it
            }
        }
        launchWork(queueId, target.item, wifiOnly)
    }

    fun clearCompleted() {
        _queue.update { list ->
            list.filter { it.status == DownloadQueueStatus.QUEUED || it.status == DownloadQueueStatus.DOWNLOADING }
        }
    }

    private fun launchWork(queueId: String, item: RemoteAssetItem, wifiOnly: Boolean) {
        val networkType = if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
        val request = OneTimeWorkRequestBuilder<DownloadAssetWorker>()
            .setInputData(DownloadAssetWorker.buildInput(item))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(networkType).build())
            .build()

        workManager.enqueue(request)

        scope.launch {
            workManager.getWorkInfoByIdFlow(request.id).collect { info ->
                if (info == null) return@collect
                when (info.state) {
                    WorkInfo.State.ENQUEUED -> updateEntry(queueId) {
                        it.copy(status = DownloadQueueStatus.QUEUED, message = "Waiting for network...")
                    }
                    WorkInfo.State.RUNNING -> {
                        val p = info.progress.getFloat(DownloadAssetWorker.KEY_PROGRESS, 0.2f)
                        updateEntry(queueId) {
                            it.copy(
                                status = DownloadQueueStatus.DOWNLOADING,
                                progress = p.coerceIn(0.05f, 0.99f),
                                message = "Downloading original..."
                            )
                        }
                    }
                    WorkInfo.State.SUCCEEDED -> {
                        val resStatus = info.outputData.getString(DownloadAssetWorker.KEY_RESULT_STATUS)
                        val isDup = resStatus == "duplicate_url" || resStatus == "duplicate_hash"
                        updateEntry(queueId) {
                            it.copy(
                                status = if (isDup) DownloadQueueStatus.DUPLICATE else DownloadQueueStatus.IMPORTED,
                                progress = 1f,
                                message = if (isDup) "Duplicate skipped (SHA-256 match)" else "Imported to Assets"
                            )
                        }
                    }
                    WorkInfo.State.FAILED, WorkInfo.State.CANCELLED -> {
                        val err = info.outputData.getString(DownloadAssetWorker.KEY_ERROR) ?: "Download failed"
                        updateEntry(queueId) {
                            it.copy(
                                status = DownloadQueueStatus.FAILED,
                                progress = 0f,
                                message = err
                            )
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun updateEntry(queueId: String, transform: (DownloadQueueEntry) -> DownloadQueueEntry) {
        _queue.update { list -> list.map { if (it.queueId == queueId) transform(it) else it } }
    }
}
