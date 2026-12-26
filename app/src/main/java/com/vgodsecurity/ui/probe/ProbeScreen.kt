package com.vgodsecurity.ui.probe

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

class ProbeViewModel : ViewModel() {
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
    var headers by mutableStateOf("{}")
    var xss by mutableStateOf(false)
    var sqli by mutableStateOf(false)
    var idor by mutableStateOf(false)
    var ssrf by mutableStateOf(false)
    var xssParam by mutableStateOf("q")
    var sqliParam by mutableStateOf("q")
    var idorParam by mutableStateOf("id")
    var ssrfParam by mutableStateOf("url")
    var authConfirmed by mutableStateOf(false)
    var results by mutableStateOf("")
    var isLoading by mutableStateOf(false)

    fun runProbe() {
        if (target.isBlank()) {
            results = "Error: Please enter a target URL"
            return
        }
        if (!authConfirmed) {
            results = "Error: Authorization not confirmed"
            return
        }
        isLoading = true
        results = ""
        viewModelScope.launch {
            try {
                val python = Python.getInstance()
                val module = python.getModule("probe_module")

                val input = JSONObject()
                input.put("target", target)
                input.put("authorization_confirmed", true)
                input.put("headers", JSONObject(headers))
                input.put("xss", xss)
                input.put("sqli", sqli)
                input.put("idor", idor)
                input.put("ssrf", ssrf)
                input.put("xss_param", xssParam)
                input.put("sqli_param", sqliParam)
                input.put("idor_param", idorParam)
                input.put("ssrf_param", ssrfParam)

                val jsonResult = module.callAttr("run_probe", input.toString()).toString()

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
fun ProbeScreen(
    viewModel: ProbeViewModel = viewModel()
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
            text = "Web/API Probe",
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
            label = { Text(text = "Target URL") },
            placeholder = { Text(text = "https://example.com/page?id=1") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = viewModel.headers,
            onValueChange = { viewModel.headers = it },
            label = { Text(text = "Optional Headers (JSON)") },
            placeholder = { Text(text = "{}") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            Text(
                text = "Probes:",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Checkbox(
                checked = viewModel.xss,
                onCheckedChange = { viewModel.xss = it }
            ) {
                Text(text = "XSS Reflection", style = MaterialTheme.typography.bodyMedium)
            }
            OutlinedTextField(
                value = viewModel.xssParam,
                onValueChange = { viewModel.xssParam = it },
                label = { Text(text = "Param (e.g. q)") },
                modifier = Modifier.width(120.dp)
            )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Checkbox(
                checked = viewModel.sqli,
                onCheckedChange = { viewModel.sqli = it }
            ) {
                Text(text = "SQLi Error-Based", style = MaterialTheme.typography.bodyMedium)
            }
            OutlinedTextField(
                value = viewModel.sqliParam,
                onValueChange = { viewModel.sqliParam = it },
                label = { Text(text = "Param (e.g. q)") },
                modifier = Modifier.width(120.dp)
            )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Checkbox(
                checked = viewModel.idor,
                onCheckedChange = { viewModel.idor = it }
            ) {
                Text(text = "IDOR", style = MaterialTheme.typography.bodyMedium)
            }
            OutlinedTextField(
                value = viewModel.idorParam,
                onValueChange = { viewModel.idorParam = it },
                label = { Text(text = "Param (e.g. id)") },
                modifier = Modifier.width(120.dp)
            )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Checkbox(
                checked = viewModel.ssrf,
                onCheckedChange = { viewModel.ssrf = it }
            ) {
                Text(text = "SSRF", style = MaterialTheme.typography.bodyMedium)
            }
            OutlinedTextField(
                value = viewModel.ssrfParam,
                onValueChange = { viewModel.ssrfParam = it },
                label = { Text(text = "Param (e.g. url)") },
                modifier = Modifier.width(120.dp)
            )
        }

        Text(
            text = "Rate limited: max 5 requests/second per target",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Button(
            onClick = { viewModel.runProbe() },
            enabled = viewModel.authConfirmed && viewModel.target.isNotBlank() && !viewModel.isLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (viewModel.isLoading) {
                CircularProgressIndicator()
            } else {
                Text(text = "Run Probe")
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
