package com.example.localappfirewall

import android.app.Activity
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class InstalledApp(val label: String, val packageName: String)

class MainActivity : ComponentActivity() {
    private var pendingStart by mutableStateOf(false)

    private val vpnConsent = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && pendingStart) {
            startFirewall()
        }
        pendingStart = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                FirewallScreen(
                    apps = remember { loadApps() },
                    onApply = { selected ->
                        FirewallPrefs.save(this, selected)
                        if (selected.isEmpty()) {
                            stopService(Intent(this, FirewallVpnService::class.java))
                        } else {
                            val consent = VpnService.prepare(this)
                            if (consent == null) startFirewall()
                            else {
                                pendingStart = true
                                vpnConsent.launch(consent)
                            }
                        }
                    }
                )
            }
        }
    }

    private fun startFirewall() {
        val intent = Intent(this, FirewallVpnService::class.java)
            .setAction(FirewallVpnService.ACTION_START)
        startForegroundService(intent)
    }

    @Suppress("DEPRECATION")
    private fun loadApps(): List<InstalledApp> {
        return packageManager.getInstalledApplications(0)
            .filter { it.packageName != packageName }
            .map {
                InstalledApp(
                    label = packageManager.getApplicationLabel(it).toString(),
                    packageName = it.packageName
                )
            }
            .sortedBy { it.label.lowercase() }
    }
}

@Composable
fun FirewallScreen(apps: List<InstalledApp>, onApply: (Set<String>) -> Unit) {
    var selected by remember { mutableStateOf(setOf<String>()) }
    var query by remember { mutableStateOf("") }
    val visible = apps.filter { it.label.contains(query, true) || it.packageName.contains(query, true) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Local App Firewall") }) }
    ) { padding ->
        Column(Modifier.padding(padding).padding(16.dp)) {
            Text("Choose apps whose internet traffic should be blocked.",
                style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                label = { Text("Search installed apps") },
                modifier = Modifier.fillMaxWidth(), singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            Text("${selected.size} app(s) selected to block")
            LazyColumn(Modifier.weight(1f)) {
                items(visible, key = { it.packageName }) { app ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(app.label, style = MaterialTheme.typography.bodyLarge)
                            Text(app.packageName, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Checkbox(
                            checked = app.packageName in selected,
                            onCheckedChange = { checked ->
                                selected = if (checked) selected + app.packageName
                                    else selected - app.packageName
                            }
                        )
                    }
                    HorizontalDivider()
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(onClick = { onApply(selected) }, modifier = Modifier.fillMaxWidth()) {
                Text(if (selected.isEmpty()) "Stop blocking" else "Apply blocking")
            }
            Spacer(Modifier.height(6.dp))
            Text("Selected apps are routed into a local VPN tunnel and their packets are dropped.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
