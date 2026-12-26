package com.vgodsecurity.ui.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.vgodsecurity.ui.settings.SettingsScreen
import com.vgodsecurity.ui.recon.ReconScreen
import com.vgodsecurity.ui.probe.ProbeScreen
import com.vgodsecurity.ui.llm.LLMChatScreen

sealed class Screen {
    object Recon : Screen()
    object Probe : Screen()
    object LLM : Screen()
    object Settings : Screen()
}

@Composable
fun AppNavGraph() {
    var currentScreen by remember { mutableStateOf(Screen.Recon) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = androidx.compose.foundation.layout.Alignment.CenterHorizontally
    ) {
        NavigationBar {
            Screen.values().forEach { screen ->
                val selected = currentScreen === screen
                NavigationBarItem(
                    selected = selected,
                    onClick = { currentScreen = screen },
                    icon = {
                        val iconRes = when (screen) {
                            Screen.Recon -> Icons.Default.Network
                            Screen.Probe -> Icons.Default.Search
                            Screen.LLM -> Icons.Default.SmartToy
                            Screen.Settings -> Icons.Default.Settings
                        }
                        Icon(imageVector = iconRes, contentDescription = null)
                    },
                    label = {
                        Text(text = when (screen) {
                            Screen.Recon -> "Recon"
                            Screen.Probe -> "Probe"
                            Screen.LLM -> "LLM"
                            Screen.Settings -> "Settings"
                        })
                    }
                )
            }
        }

        Divider()

        when (currentScreen) {
            Screen.Recon -> ReconScreen()
            Screen.Probe -> ProbeScreen()
            Screen.LLM -> LLMChatScreen()
            Screen.Settings -> SettingsScreen()
        }
    }
}
