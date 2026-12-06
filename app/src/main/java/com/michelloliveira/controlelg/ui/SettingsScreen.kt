package com.michelloliveira.controlelg.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.michelloliveira.controlelg.AppViewModel

@Composable
fun SettingsScreen(vm: AppViewModel) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text("Minhas TVs", style = MaterialTheme.typography.titleMedium)
        GerenciarTvs(vm)
        Spacer(Modifier.height(16.dp))
        Text("TV em uso", style = MaterialTheme.typography.titleMedium)

        Card(
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        ) {
            Column(Modifier.padding(16.dp)) {
                InfoRow("Modelo", vm.savedModelName ?: "—")
                InfoRow("IP", vm.savedIp ?: "—")
                InfoRow(
                    "MACs (ligar por rede)",
                    vm.savedMacs.joinToString("\n").ifEmpty { "não detectado" },
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Button(onClick = { vm.forgetTv() }, modifier = Modifier.fillMaxWidth()) {
            Text("Adicionar outra TV")
        }

        Spacer(Modifier.height(24.dp))
        Text("Para ligar a TV pelo celular", style = MaterialTheme.typography.titleMedium)
        Text(
            "Na TV, ative o modo de espera por rede:\n\n" +
                "• Configurações → Geral → Sistema → Configurações adicionais → " +
                "Inicialização rápida (Quick Start+) = Ativado\n" +
                "• Se houver a opção “Mobile TV On” / “Ligar via Wi-Fi”, deixe ativada " +
                "(o nome e o menu variam conforme o modelo).\n\n" +
                "Com o Quick Start+ ativo, a TV acorda pelo Wake-on-LAN em segundos. " +
                "Em desligamento profundo (deep sleep) nenhuma app consegue ligá-la pela rede.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp),
        )

        Spacer(Modifier.height(24.dp))

        // ------------------------------------- apps favoritos da home
        Text("Apps da barra inicial", style = MaterialTheme.typography.titleMedium)
        OutlinedButton(
            onClick = { vm.openAppPicker() },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        ) {
            Text("Escolher apps (até 3)")
        }

        Spacer(Modifier.height(24.dp))

        // ------------------------------------------------ testes no navegador
        Text("Testar o app da TV no navegador", style = MaterialTheme.typography.titleMedium)
        Text(
            "Abra o app da TV no navegador do notebook (mesma rede Wi-Fi), abra o console (F12) e cole o comando copiado aqui. " +
                "A página passa a responder a este controle. Porta e senha mudam a cada abertura do app.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        val area = androidx.compose.ui.platform.LocalClipboardManager.current
        var copiado by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Boolean?>(null) }
        OutlinedButton(
            onClick = {
                val cmd = vm.comandoPonteNavegador()
                if (cmd != null) area.setText(androidx.compose.ui.text.AnnotatedString(cmd))
                copiado = cmd != null
            },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        ) {
            Text(when (copiado) { true -> "Comando copiado"; false -> "Sem Wi-Fi"; null -> "Copiar comando de conexão" })
        }

        Spacer(Modifier.height(24.dp))

        // ------------------------------------------------ atualizações
        Text("Atualizações", style = MaterialTheme.typography.titleMedium)
        Text(
            "Versão atual: ${vm.installedVersion()}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )

        val updates by vm.updatesState.collectAsState()

        Button(
            onClick = { vm.checkUpdates() },
            enabled = !updates.checking,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        ) {
            if (updates.checking) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text("Procurar atualizações")
        }

        updates.available?.let { release ->
            val progress = updates.progress
            Card(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "Nova versão ${release.version} disponível!",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    when {
                        progress in 0..100 -> {
                            Text(
                                "Baixando… $progress%",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                            LinearProgressIndicator(
                                progress = { progress / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                            )
                        }
                        progress == 101 -> {
                            Text(
                                "Confirme a instalação na janela do Android…",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                        else -> {
                            Button(
                                onClick = { vm.installUpdate() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                            ) {
                                Text("Baixar e instalar")
                            }
                        }
                    }
                }
            }
        }

        updates.message?.let { msg ->
            Text(
                msg,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF3DBE5B),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        updates.error?.let { msg ->
            Text(
                msg,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        Spacer(Modifier.height(24.dp))
        Text(
            "Controle LG · ${vm.installedVersion()}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.padding(vertical = 4.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(170.dp),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
