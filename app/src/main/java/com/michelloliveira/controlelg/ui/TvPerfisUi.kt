package com.michelloliveira.controlelg.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.michelloliveira.controlelg.AppViewModel
import com.michelloliveira.controlelg.data.TvRepository

/** Nome obrigatório da TV recém-conectada (não dá para fechar sem salvar). */
@Composable
fun NomeTvDialog(vm: AppViewModel) {
    val pedir by vm.pedirNome.collectAsState()
    if (!pedir) return
    var nome by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { },
        title = { Text("Dê um nome para esta TV") },
        text = {
            Column {
                Text(
                    "Assim o app reconhece a TV sozinho quando você estiver neste local.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = nome,
                    onValueChange = { if (it.length <= 24) nome = it },
                    placeholder = { Text("Ex.: Tv Casa") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                )
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Tv Casa", "Tv Sala", "Tv Quarto").forEach { s ->
                        TextButton(onClick = { nome = s }) { Text(s, style = MaterialTheme.typography.labelMedium) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.confirmarNome(nome) }, enabled = nome.isNotBlank()) { Text("Salvar") }
        },
    )
}

/** Lista das TVs salvas: toque para trocar; "Adicionar TV" procura outra. */
@Composable
fun ListaTvsDialog(vm: AppViewModel, onClose: () -> Unit) {
    val perfis by vm.perfis.collectAsState()
    val atual by vm.perfilAtualId.collectAsState()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Suas TVs") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                perfis.sortedByDescending { it.ultimoUso }.forEach { p ->
                    val ativa = p.id == atual
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(
                                if (ativa) Color(0x22E5484D) else Color(0x14FFFFFF),
                                RoundedCornerShape(14.dp),
                            )
                            .border(1.dp, if (ativa) Color(0x66E5484D) else Color(0x1FFFFFFF), RoundedCornerShape(14.dp))
                            .clickable {
                                onClose()
                                if (!ativa) vm.trocarPara(p.id)
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Tv, null, tint = Color(0xFFE5484D), modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.nome, style = MaterialTheme.typography.titleSmall)
                            Text(
                                (p.modelo ?: "TV LG") + " · " + p.ip,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (ativa) Box(Modifier.size(8.dp).background(Color(0xFF3DDC84), CircleShape))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onClose(); vm.adicionarTv() }) {
                Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Adicionar TV")
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Fechar") } },
    )
}

/** Gerenciar (renomear / apagar) as TVs salvas, em Ajustes. */
@Composable
fun GerenciarTvs(vm: AppViewModel) {
    val perfis by vm.perfis.collectAsState()
    var editando by remember { mutableStateOf<TvRepository.TvPerfil?>(null) }
    var apagando by remember { mutableStateOf<TvRepository.TvPerfil?>(null) }

    val emUso by vm.perfilAtualId.collectAsState()
    perfis.sortedByDescending { it.ultimoUso }.forEach { p ->
        val ativa = p.id == emUso
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.Tv, null,
                tint = if (ativa) Color(0xFFE5484D) else Color(0xFF6B7480),
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(p.nome, style = MaterialTheme.typography.titleSmall, color = Color(0xFFE6EAF0), maxLines = 1)
                    if (ativa) {
                        Spacer(Modifier.width(8.dp))
                        Text("EM USO", style = MaterialTheme.typography.labelSmall, color = Color(0xFF7DFFB3))
                    }
                }
                Text(p.ip, style = MaterialTheme.typography.bodySmall, color = Color(0xFF9AA3AE))
            }
            IconButton(onClick = { editando = p }) { Icon(Icons.Filled.Edit, "Renomear", tint = Color(0xFF9AA3AE), modifier = Modifier.size(20.dp)) }
            IconButton(onClick = { apagando = p }) { Icon(Icons.Filled.Delete, "Apagar", tint = Color(0xFF9AA3AE), modifier = Modifier.size(20.dp)) }
        }
    }

    editando?.let { p ->
        var texto by remember(p.id) { mutableStateOf(p.nome) }
        AlertDialog(
            onDismissRequest = { editando = null },
            title = { Text("Renomear TV") },
            text = {
                OutlinedTextField(
                    value = texto,
                    onValueChange = { if (it.length <= 24) texto = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { vm.renomearPerfil(p.id, texto); editando = null },
                    enabled = texto.isNotBlank(),
                ) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { editando = null }) { Text("Cancelar") } },
        )
    }
    apagando?.let { p ->
        AlertDialog(
            onDismissRequest = { apagando = null },
            title = { Text("Apagar “${p.nome}”?") },
            text = { Text("A TV some da lista e o pareamento é esquecido. Para usar de novo, conecte e pareie outra vez.") },
            confirmButton = {
                TextButton(onClick = { vm.apagarPerfil(p.id); apagando = null }) { Text("Apagar") }
            },
            dismissButton = { TextButton(onClick = { apagando = null }) { Text("Cancelar") } },
        )
    }
}

/** TVs salvas na tela de conexão: online (achada na rede) ou fora de alcance. */
@Composable
fun TvsSalvasLista(vm: AppViewModel) {
    val perfis by vm.perfis.collectAsState()
    val achadas by vm.discovered.collectAsState()
    if (perfis.isEmpty()) return
    Text(
        "Suas TVs",
        style = MaterialTheme.typography.titleMedium,
        color = Color(0xFFC9D1DC),
        modifier = Modifier.padding(top = 8.dp),
    )
    perfis.sortedByDescending { it.ultimoUso }.forEach { p ->
        val hit = achadas.firstOrNull { (p.uuid != null && it.uuid == p.uuid) || it.ip == p.ip }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
                .background(Color(0x14FFFFFF), RoundedCornerShape(18.dp))
                .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(18.dp))
                .clickable { vm.trocarPara(p.id, hit?.ip) }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Tv, null, tint = if (hit != null) Color(0xFFE5484D) else Color(0xFF6B7480), modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(p.nome, style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(
                    if (hit != null) "Na rede agora · ${hit.ip}" else "Fora de alcance · toque para ligar",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hit != null) Color(0xFF3DDC84) else Color(0xFF9AA3AE),
                )
            }
        }
    }
}
