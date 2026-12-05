package com.michelloliveira.controlelg.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalView
import com.michelloliveira.controlelg.AppViewModel
import com.michelloliveira.controlelg.ui.components.hapticTap

/**
 * Sheet de ações do Saimo TV: canal ao vivo por nome, ficha de filme/série
 * e busca já digitada — via params do launch do webOS.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaimoSheetContent(vm: AppViewModel) {
    val error by vm.saimoError.collectAsState()
    val ligada by vm.ponteConectada.collectAsState()
    val estado by vm.saimoEstado.collectAsState()
    val view = LocalView.current
    val buzz: () -> Unit = { view.hapticTap() }

    var canal by remember { mutableStateOf("") }
    var titulo by remember { mutableStateOf("") }
    var tipo by remember { mutableStateOf("series") }
    var busca by remember { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text("Saimo TV", style = MaterialTheme.typography.titleMedium)
        AgoraNoSaimo(ligada, estado)
        Button(
            onClick = { buzz(); vm.closeSaimoSheet(); vm.openVitrine() },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Explorar o catálogo no celular")
        }

        // ------------------------------------------ controle do que está tocando
        Text("Reprodução", style = MaterialTheme.typography.labelLarge)
        Linha {
            Botao("⏪ 10s", buzz) { vm.saimoPular(-10) }
            Botao("⏯", buzz) { vm.saimoPlayPausa() }
            Botao("10s ⏩", buzz) { vm.saimoPular(10) }
        }
        Linha {
            Botao("⏮ Ep.", buzz) { vm.saimoEpisodioAnterior() }
            Botao("Ep. ⏭", buzz) { vm.saimoProximoEpisodio() }
            Botao("Fonte", buzz) { vm.saimoProximaFonte() }
        }
        Linha {
            Botao("CH −", buzz) { vm.saimoCanalAnterior() }
            Botao("CH +", buzz) { vm.saimoCanalProximo() }
            Botao("★", buzz) { vm.saimoFavoritar() }
        }
        Linha {
            Botao("30%", buzz) { vm.saimoIrPara(30) }
            Botao("50%", buzz) { vm.saimoIrPara(50) }
            Botao("80%", buzz) { vm.saimoIrPara(80) }
        }

        // ------------------------------------------ ir para uma seção
        Text("Abrir", style = MaterialTheme.typography.labelLarge)
        Linha {
            Botao("Início", buzz) { vm.saimoAbrirSecao("home", "Início") }
            Botao("Ao vivo", buzz) { vm.saimoAbrirSecao("aovivo", "Ao vivo") }
            Botao("Jogos", buzz) { vm.saimoAbrirSecao("jogos", "Jogos") }
        }
        Linha {
            Botao("On Demand", buzz) { vm.saimoAbrirSecao("ondemand", "On Demand") }
            Botao("Favoritos", buzz) { vm.saimoAbrirSecao("favoritos", "Favoritos") }
            Botao("Continuar", buzz) { vm.saimoContinuar() }
        }

        // ------------------------------------------ canal ao vivo por nome
        OutlinedTextField(
            value = canal,
            onValueChange = { canal = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Canal ao vivo") },
            placeholder = { Text("Ex.: Band, Globo, SBT…") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
                onDone = { if (canal.isNotBlank()) vm.saimoAbrirCanal(canal.trim()) },
            ),
        )
        Button(
            onClick = { buzz(); vm.saimoAbrirCanal(canal.trim()) },
            enabled = canal.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Assistir canal")
        }

        // ------------------------------------------ título (filme ou série)
        OutlinedTextField(
            value = titulo,
            onValueChange = { titulo = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Filme ou série") },
            placeholder = { Text("Ex.: VisionQuest") },
            singleLine = true,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = tipo == "movie",
                onClick = { tipo = "movie" },
                label = { Text("Filme") },
            )
            FilterChip(
                selected = tipo == "series",
                onClick = { tipo = "series" },
                label = { Text("Série") },
            )
        }
        Button(
            onClick = { buzz(); vm.saimoAbrirTitulo(titulo.trim(), tipo) },
            enabled = titulo.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Abrir título")
        }

        // ------------------------------------------ busca já digitada
        OutlinedTextField(
            value = busca,
            onValueChange = { busca = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Buscar no Saimo") },
            placeholder = { Text("Ex.: patrulha canina") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Search,
            ),
            keyboardActions = KeyboardActions(
                onSearch = { if (busca.isNotBlank()) vm.saimoBuscar(busca.trim()) },
            ),
        )
        Button(
            onClick = { buzz(); vm.saimoBuscar(busca.trim()) },
            enabled = busca.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Buscar")
        }

        error?.let { msg ->
            Text(
                msg,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Text(
            "Dica: com o Saimo fechado, funciona na versão atual da TV. " +
                "Com o Saimo aberto, requer o Saimo 2.1.4+ (botões de reprodução e seções: 2.1.5+).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Linha(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun RowScope.Botao(texto: String, buzz: () -> Unit, onClick: () -> Unit) {
    OutlinedButton(
        onClick = { buzz(); onClick() },
        modifier = Modifier.weight(1f),
    ) {
        Text(texto, maxLines = 1)
    }
}

private fun mmss(seg: Int): String {
    val s = seg.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val r = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, r) else "%d:%02d".format(m, r)
}

/** Faixa "tocando agora" — vem do Saimo pela ponte local. */
@Composable
private fun AgoraNoSaimo(ligada: Boolean, estado: org.json.JSONObject?) {
    val t = estado?.optJSONObject("tocando")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        when {
            !ligada -> Text(
                "Conectando ao Saimo… (abra o Saimo na TV se não aparecer)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            t == null -> Text(
                "Saimo conectado · tela: ${estado?.optString("tela").orEmpty()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> {
                val serie = t.optString("serie")
                val titulo = if (serie.isNotEmpty()) serie else t.optString("titulo")
                Text(titulo, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                val ep = t.optString("episodio")
                if (serie.isNotEmpty() && ep.isNotEmpty()) {
                    Text(ep, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                }
                val dur = t.optInt("dur")
                val pos = t.optInt("pos")
                val status = when {
                    t.optBoolean("aoVivo") -> "AO VIVO · fonte ${t.optInt("fonte")}/${t.optInt("fontes")}"
                    t.optBoolean("pausado") -> "Pausado · ${mmss(pos)} / ${mmss(dur)}"
                    else -> "${mmss(pos)} / ${mmss(dur)}"
                }
                Text(status, style = MaterialTheme.typography.bodySmall)
                if (!t.optBoolean("aoVivo") && dur > 0) {
                    LinearProgressIndicator(
                        progress = { (pos.toFloat() / dur).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
