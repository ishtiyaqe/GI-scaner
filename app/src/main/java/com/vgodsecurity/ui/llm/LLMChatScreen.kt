package com.vgodsecurity.ui.llm

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import android.content.ContentResolver
import android.net.Uri
import androidx.compose.foundation.local.LocalContext

class LlamaChatViewModel(
    private val context: Context
) : ViewModel() {

    private val llamaHelper: LlamaHelper

    init {
        llamaHelper = LlamaHelper(
            context = context,
            contentResolver = context.contentResolver,
            scope = CoroutineScope(Dispatchers.Main)
        )
    }

    val llamaHelperInstance: LlamaHelper
        get() = llamaHelper

    var messages by mutableStateOf<MutableList<String>>(mutableListOf())
    var userInput by mutableStateOf("")
    var modelUrl by mutableStateOf("")
    var isDownloading by mutableStateOf(false)
    var downloadProgress by mutableStateOf(0f)

    val systemPrompt: String
        get() = llamaHelper.systemPrompt

    fun loadModelFromUrl(url: String) {
        modelUrl = url
        llamaHelper.downloadModel(url)
        isDownloading = true
        downloadProgress = 0f
    }

    fun sendMessage() {
        if (userInput.isBlank()) return
        messages += "User: $userInput"
        messages += "Assistant: "
        llamaHelper.streamChat(userInput)
        userInput = ""
    }
}

@Composable
fun LLMChatScreen(
    viewModel: LlamaChatViewModel = viewModel { LlamaChatViewModel(LocalContext.current) }
) {
    val events by viewModel.llamaHelperInstance.events.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Local LLM Assistant",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Text(
            text = viewModel.systemPrompt,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )

        OutlinedTextField(
            value = viewModel.modelUrl,
            onValueChange = { viewModel.modelUrl = it },
            label = { Text(text = "Model URL (HuggingFace GGUF)") },
            placeholder = { Text(text = "https://huggingface.co/.../resolve/main/model.Q4_K_M.gguf") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = { viewModel.loadModelFromUrl(viewModel.modelUrl) },
            enabled = viewModel.modelUrl.isNotBlank() && !viewModel.isDownloading,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (viewModel.isDownloading) {
                CircularProgressIndicator()
            } else {
                Text(text = "Download Model")
            }
        }

        if (viewModel.isDownloading) {
            LinearProgressIndicator(
                progress = viewModel.downloadProgress,
                modifier = Modifier.fillMaxWidth()
            )
        }

        when (events) {
            is LLMEvent.Ongoing -> {
                Text(
                    text = events.token,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            is LLMEvent.Error -> {
                Text(
                    text = "Error: ${events.message}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
            is LLMEvent.ModelLoaded -> {
                Text(
                    text = "Model loaded: ${events.path}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.success
                )
            }
            else -> Unit
        }

        OutlinedTextField(
            value = viewModel.userInput,
            onValueChange = { viewModel.userInput = it },
            label = { Text(text = "Message") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = { viewModel.sendMessage() },
            enabled = viewModel.userInput.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = "Send")
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            viewModel.messages.forEach { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
