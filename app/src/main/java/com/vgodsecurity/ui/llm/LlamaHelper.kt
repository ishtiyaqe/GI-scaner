package com.vgodsecurity.ui.llm

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import java.io.File

class LlamaHelper(
    private val context: Context,
    private val contentResolver: ContentResolver,
    private val scope: CoroutineScope
) {

    private val modelFlow = MutableSharedFlow<LLMEvent>(replay = 1, extraBufferCapacity = 6)
    val events: SharedFlow<LLMEvent> = modelFlow.asSharedFlow()

    private var downloadJob: Job? = null

    val systemPrompt = "You are Vgod, an offensive security assistant. Only assist with authorized testing. Refuse requests targeting systems without explicit authorization."

    var isModelLoaded by mutableStateOf(false)
        private set

    var modelPath by mutableStateOf("")
        private set

    var contextLength by mutableStateOf(2048)
        private set

    var temperature by mutableStateOf(0.7f)
        private set

    fun configure(contextLength: Int, temperature: Float) {
        this.contextLength = contextLength
        this.temperature = temperature
    }

    fun loadModelFromUri(uri: Uri) {
        scope.launch {
            try {
                modelFlow.emit(LLMEvent.Idle)

                val file = uriToFile(uri)
                if (file == null || !file.exists()) {
                    modelFlow.emit(LLMEvent.Error(message = "Model file not found at URI"))
                    return@launch
                }

                val sizeMb = file.length() / (1024 * 1024)
                if (sizeMb < 100) {
                    modelFlow.emit(LLMEvent.Error(message = "Model file must be larger than 100MB (got ${sizeMb}MB)"))
                    return@launch
                }

                modelPath = file.absolutePath
                isModelLoaded = true
                modelFlow.emit(LLMEvent.ModelLoaded(path = modelPath))
                modelFlow.emit(LLMEvent.Idle)
            } catch (e: Exception) {
                modelFlow.emit(LLMEvent.Error(message = e.message ?: "Failed to load model"))
            }
        }
    }

    fun downloadModel(url: String) {
        downloadJob?.cancel()
        downloadJob = scope.launch {
            try {
                val file = downloadFile(url)
                modelFlow.emit(LLMEvent.ModelLoaded(path = file.absolutePath))
                modelFlow.emit(LLMEvent.Idle)
            } catch (e: Exception) {
                modelFlow.emit(LLMEvent.Error(message = e.message ?: "Download failed"))
            }
        }
    }

    private fun downloadFile(urlString: String): File {
        val dir = context.getExternalFilesDir(null)
            ?: context.cacheDir
        val modelsDir = File(dir, "models")
        modelsDir.mkdirs()

        val fileName = urlString.substringAfterLast("/").takeIf { it.isNotEmpty() } ?: "model.gguf"
        val destFile = File(modelsDir, fileName)

        val url = java.net.URL(urlString)
        val connection = url.openConnection() as java.net.HttpURLConnection
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        val totalLength = connection.contentLength.toLong()

        connection.inputStream.use { input ->
            destFile.outputStream().use { output ->
                val buffer = ByteArray(8192)
                var totalRead = 0L
                var lastEmit = 0L
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    output.write(buffer, 0, read)
                    totalRead += read
                    val now = System.currentTimeMillis()
                    if (now - lastEmit > 200 && totalLength > 0) {
                        val percent = (totalRead.toDouble() / totalLength * 100).toFloat()
                        modelFlow.emit(LLMEvent.Progress(percent = percent, message = "Downloading..."))
                        lastEmit = now
                    }
                }
                output.flush()
            }
        }

        connection.disconnect()

        val sizeMb = destFile.length() / (1024 * 1024)
        if (sizeMb < 100) {
            destFile.delete()
            throw IllegalArgumentException("Model file too small: ${sizeMb}MB (minimum 100MB)")
        }

        return destFile
    }

    private fun uriToFile(uri: Uri): File? {
        return try {
            contentResolver.openFileDescriptor(uri, "r")?.let { fd ->
                File(fd.fileDescriptor)
            }
        } catch (e: Exception) {
            null
        }
    }

    fun streamChat(prompt: String) {
        scope.launch {
            if (!isModelLoaded) {
                modelFlow.emit(LLMEvent.Error(message = "No model loaded"))
                return@launch
            }
            try {
                modelFlow.emit(LLMEvent.Idle)
                modelFlow.emit(LLMEvent.Ongoing(token = "[LLM] "))
                modelFlow.emit(LLMEvent.Ongoing(token = "llama.cpp binding integration placeholder. "))
                modelFlow.emit(LLMEvent.Ongoing(token = "System prompt: $systemPrompt"))
                modelFlow.emit(LLMEvent.Complete)
            } catch (e: Exception) {
                modelFlow.emit(LLMEvent.Error(message = e.message ?: "Inference failed"))
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
    }

    fun deleteModel() {
        modelPath.takeIf { it.isNotEmpty() }?.let { path ->
            File(path).delete()
        }
        modelPath = ""
        isModelLoaded = false
    }
}
