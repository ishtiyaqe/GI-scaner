package com.vgodsecurity.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vgodsecurity.data.settings.AppSettings
import androidx.datastore.preferences.context.createDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import android.content.Context

class SettingsViewModel : ViewModel() {
    private var store: androidx.datastore.preferences.core.DataStore<androidx.datastore.preferences.core.Preferences>? = null

    fun initStore(context: Context) {
        if (store == null) {
            store = context.createAppSettingsStore()
        }
    }

    val store: androidx.datastore.preferences.core.DataStore<androidx.datastore.preferences.core.Preferences>
        get() = value ?: error("Store not initialized")
    private var value: androidx.datastore.preferences.core.DataStore<androidx.datastore.preferences.core.Preferences>? = null

    fun setStore(s: androidx.datastore.preferences.core.DataStore<androidx.datastore.preferences.core.Preferences>) {
        value = s
    }
}

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val store by remember { mutableStateOf(context.createAppSettingsStore()) }

    var modelUrl by remember { mutableStateOf("") }
    var contextLength by remember { mutableStateOf(2048f) }
    var temperature by remember { mutableStateOf(0.7f) }
    var requireAuth by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        val scope = CoroutineScope(Dispatchers.Default)
        scope.launch {
            val url = store.llmModelUrl().first()
            val ctxLen = store.llmContextLength().first()
            val temp = store.llmTemperature().first()
            val req = store.requireAuth().first()
            modelUrl = url ?: ""
            contextLength = ctxLen.toFloat()
            temperature = temp
            requireAuth = req
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        OutlinedTextField(
            value = modelUrl,
            onValueChange = { modelUrl = it },
            label = { Text(text = "LLM Model URL (HuggingFace GGUF)") },
            placeholder = { Text(text = "https://huggingface.co/.../resolve/main/model.Q4_K_M.gguf") },
            singleLine = false,
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        Slider(
            value = contextLength,
            onValueChange = { contextLength = it },
            valueRange = 1024f..4096f,
            onValueChangeFinished = {
                val s = CoroutineScope(Dispatchers.Default)
                s.launch { store.saveLlmContextLength(contextLength.toInt()) }
            },
            modifier = Modifier.fillMaxWidth(),
            label = {
                Text(text = "Context Length: ${contextLength.toInt()}")
            }
        )

        Slider(
            value = temperature,
            onValueChange = { temperature = it },
            valueRange = 0.1f..1.0f,
            onValueChangeFinished = {
                val s = CoroutineScope(Dispatchers.Default)
                s.launch { store.saveLlmTemperature(temperature) }
            },
            modifier = Modifier.fillMaxWidth(),
            label = {
                Text(text = "Temperature: ${String.format("%.2f", temperature)}")
            }
        )

        var requireAuthChecked by remember { mutableStateOf(requireAuth) }
        Switch(
            checked = requireAuthChecked,
            onCheckedChange = {
                requireAuthChecked = it
                val s = CoroutineScope(Dispatchers.Default)
                s.launch { store.saveRequireAuth(it) }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = "Require authorization confirmation", style = MaterialTheme.typography.bodyMedium)
        }

        Button(
            onClick = {
                val s = CoroutineScope(Dispatchers.Default)
                s.launch { store.saveLlmModelUrl(modelUrl) }
            }
        ) {
            Text(text = "Save Model URL")
        }

        Button(
            onClick = {
                val s = CoroutineScope(Dispatchers.Default)
                s.launch { store.saveLlmModelUrl("") }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError
            )
        ) {
            Text(text = "Clear Cached Models")
        }
    }
}
