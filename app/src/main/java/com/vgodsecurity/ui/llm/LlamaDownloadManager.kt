package com.vgodsecurity.ui.llm

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class LlamaDownloadManager(
    private val context: Context,
    scope: CoroutineScope
) : ViewModel() {

    private var downloadId: Long = -1

    fun startDownload(url: String, callback: (Long) -> Unit) {
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle("Vgod Security - LLM Model")
            .setDescription("Downloading GGUF model...")
            .setMimeType("application/octet-stream")
            .setDestinationInExternalFilesDir(context, android.os.Environment.DIRECTORY_DOWNLOADS, "model.gguf")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        downloadId = dm.enqueue(request)
        callback(downloadId)
    }

    fun queryStatus(downloadId: Long): DownloadManager.Query {
        val query = DownloadManager.Query().setFilterById(downloadId)
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val cursor = dm.query(query)
        return query
    }

    fun cancelDownload() {
        if (downloadId != -1L) {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.remove(downloadId)
            downloadId = -1
        }
    }
}
