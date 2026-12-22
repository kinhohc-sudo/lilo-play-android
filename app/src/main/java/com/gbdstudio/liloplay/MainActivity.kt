package com.gbdstudio.liloplay

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gbdstudio.liloplay.accessibility.LiloAccessibilityService
import com.gbdstudio.liloplay.data.SettingsRepository
import com.gbdstudio.liloplay.ui.theme.LiloPlayTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var accessibilityEnabled by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        accessibilityEnabled = isAccessibilityServiceEnabled()

        setContent {
            LiloPlayTheme {
                val settings = remember { SettingsRepository(this) }
                val monitoringEnabled by settings.monitoringEnabled.collectAsState(initial = false)
                val installedApps = remember { findInstalledStreamingApps(this) }
                val scope = rememberCoroutineScope()

                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text("Lilo Play", style = MaterialTheme.typography.headlineLarge)
                        Text(
                            "Ajuda a continuar a reprodução quando um aviso conhecido de pausa é identificado.",
                            style = MaterialTheme.typography.bodyLarge
                        )

                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(
                                Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(if (accessibilityEnabled) "Acessibilidade ativada" else "Acessibilidade ainda não ativada")
                                Text(
                                    "O serviço precisa da permissão de Acessibilidade para ler controles dos aplicativos de reprodução e agir somente nos alvos reconhecidos."
                                )
                                Button(onClick = {
                                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                }) {
                                    Text("Abrir configurações de Acessibilidade")
                                }
                            }
                        }

                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Monitoramento")
                                    Text(if (monitoringEnabled) "Ativo quando o serviço de Acessibilidade estiver ligado." else "Desligado.")
                                }
                                Switch(
                                    checked = monitoringEnabled,
                                    enabled = accessibilityEnabled,
                                    onCheckedChange = { enabled ->
                                        scope.launch { settings.setMonitoringEnabled(enabled) }
                                    }
                                )
                            }
                        }

                        Text("Aplicativos compatíveis instalados", style = MaterialTheme.typography.titleMedium)
                        if (installedApps.isEmpty()) {
                            Text("Nenhum aplicativo da lista de compatibilidade foi encontrado.")
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(installedApps) { app ->
                                    Card {
                                        Text(app.name, modifier = Modifier.fillMaxWidth().padding(12.dp))
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Text(
                            "A análise ocorre no dispositivo. O Lilo Play não grava nem transmite o vídeo.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        accessibilityEnabled = isAccessibilityServiceEnabled()
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expected = ComponentName(this, LiloAccessibilityService::class.java)
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        return enabledServices.split(':').any { entry ->
            ComponentName.unflattenFromString(entry)?.let { actual ->
                actual.packageName == expected.packageName &&
                    actual.className == expected.className
            } == true
        }
    }
}
