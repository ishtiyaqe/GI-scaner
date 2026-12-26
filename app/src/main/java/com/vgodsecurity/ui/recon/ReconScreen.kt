package com.vgodsecurity.ui.recon

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.vgodsecurity.util.AuthorizationGate
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.chaquo.python.Python
import org.json.JSONObject
import androidx.datastore.preferences.context.createDataStore
import androidx.datastore.preferences.core.DataStore
import androidx.datastore.preferences.core.Preferences
import android.content.Context

class ReconViewModel : ViewModel() {
    private var store: DataStore<Preferences>? = null

    fun initStore(context: Context) {
        if (store == null) {
            store = context.createAppSettingsStore()
        }
    }

    val store: DataStore<Preferences>
        get() = value ?: error("Store not initialized")
    private var value: DataStore<Preferences>? = null

    fun setStore(s: DataStore<Preferences>) {
        value = s
    }

    var target by mutableStateOf("")
    var portRange by mutableStateOf("1-1024")
    var results by mutableStateOf("")
    var isLoading by mutableStateOf(false)
    var authConfirmed by mutableStateOf(false)

    fun runScan() {
        if (target.isBlank()) {
            results = "Error: Please enter a target"
            return
        }
        isLoading = true
        results = ""
        viewModelScope.launch {
            try {
                val python = Python.getInstance()
                val module = python.getModule("recon_module")

                val ports = portRange.split("-").map { it.trim().toIntOrNull() }
                val start = ports[0] ?: 1
                val end = ports[1] ?: 1024

                val input = JSONObject()
                input.put("target", target)
                input.put("port_start", start)
                input.put("port_end", end)
                input.put("workers", 50)
                input.put("do_dns", true)
                input.put("do_http", true)

                val jsonResult = module.callAttr("run_recon", input.toString()).toString()

                results = jsonResult
                isLoading = false
            } catch (e: Exception) {
                results = "Error: ${e.message}"
                isLoading = false
            }
        }
    }

    fun confirmAuthorization() {
        viewModelScope.launch {
            store?.saveLastAuthTimestamp(System.currentTimeMillis())
        }
        authConfirmed = true
    }
}

@Composable
fun ReconScreen(
    viewModel: ReconViewModel = viewModel()
) {
    val context = LocalContext.current
    val store by remember { mutableStateOf(context.createAppSettingsStore()) }

    LaunchedEffect(Unit) {
        viewModel.setStore(store)
    }

    var showAuth by remember { mutableStateOf(viewModel.authConfirmed) }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Recon Module",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        AuthorizationGate(
            onConfirmed = {
                showAuth = true
                viewModel.confirmAuthorization()
            },
            onDismiss = {},
            alreadyConfirmed = viewModel.authConfirmed
        )

        OutlinedTextField(
            value = viewModel.target,
            onValueChange = { viewModel.target = it },
            label = { Text(text = "Target IP / Domain / URL") },
            placeholder = { Text(text = "127.0.0.1") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spaceBetween
        ) {
            OutlinedTextField(
                value = viewModel.portRange,
                onValueChange = { viewModel.portRange = it },
                label = { Text(text = "Port range") },
                placeholder = { Text(text = "1-1024") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }

        Button(
            onClick = { viewModel.runScan() },
            enabled = viewModel.authConfirmed && viewModel.target.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (viewModel.isLoading) {
                CircularProgressIndicator()
            } else {
                Text(text = "Scan")
            }
        }

        if (viewModel.results.isNotEmpty()) {
            Text(
                text = "Results",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = viewModel.results,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, roundedCornerShape = RoundedCornerShape(4.dp))
                    .padding(8.dp)
            )
        }
    }
}
