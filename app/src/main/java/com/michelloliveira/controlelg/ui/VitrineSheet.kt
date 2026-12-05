package com.michelloliveira.controlelg.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.michelloliveira.controlelg.AppViewModel
import com.michelloliveira.controlelg.CanalAgora
import com.michelloliveira.controlelg.ItemVitrine
import com.michelloliveira.controlelg.JogoHoje
import com.michelloliveira.controlelg.ui.components.hapticTap
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Vitrine do Saimo no celular: busca, o que passa agora, jogos e minha lista.
 * Os dados vêm do próprio Saimo pela ponte local; um toque manda a TV abrir.
 */
@Composable
fun VitrineContent(vm: AppViewModel) {
    val ligada by vm.ponteConectada.collectAsState()
    val carregando by vm.vitrineCarregando.collectAsState()
    val msg by vm.vitrineMsg.collectAsState()
    val view = LocalView.current
    val buzz: () -> Unit = { view.hapticTap() }
    var aba by remember { mutableIntStateOf(0) }
    val abas = listOf("Buscar", "Agora", "Jogos", "Minha lista")

    // carrega ao entrar na aba (e quando a ponte sobe)
    LaunchedEffect(aba, ligada) {
        if (!ligada) return@LaunchedEffect
        when (aba) {
            1 -> vm.vitrineCarregarAgora()
            2 -> vm.vitrineCarregarJogos()
            3 -> vm.vitrineCarregarLista()
        }
    }

    Column(Modifier.fillMaxWidth().height(560.dp)) {
        TabRow(selectedTabIndex = aba) {
            abas.forEachIndexed { i, nome ->
                Tab(selected = aba == i, onClick = { buzz(); aba = i }, text = { Text(nome, maxLines = 1) })
            }
        }
        if (!ligada) {
            Texto("Conectando ao Saimo… abra o Saimo na TV se não aparecer.")
        } else if (carregando) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        msg?.let { Texto(it) }
        Box(Modifier.fillMaxSize()) {
            when (aba) {
                0 -> AbaBusca(vm, buzz)
                1 -> AbaAgora(vm, buzz)
                2 -> AbaJogos(vm, buzz)
                else -> AbaLista(vm, buzz)
            }
        }
    }
}

@Composable
private fun Texto(t: String) {
    Text(
        t,
        modifier = Modifier.padding(16.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Capa(url: String, modifier: Modifier = Modifier.size(width = 54.dp, height = 78.dp)) {
    Box(modifier.clip(RoundedCornerShape(8.dp))) {
        if (url.isNotBlank()) {
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun AbaBusca(vm: AppViewModel, buzz: () -> Unit) {
    val itens by vm.vitrineBusca.collectAsState()
    var q by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = q,
            onValueChange = { q = it; vm.vitrineBuscar(it) },
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            label = { Text("Filme, série ou canal") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { vm.vitrineBuscar(q) }),
        )
        LazyColumn(Modifier.fillMaxSize()) {
            items(itens) { it -> LinhaItem(it) { buzz(); abrirItem(vm, it) } }
        }
    }
}

private fun abrirItem(vm: AppViewModel, it: ItemVitrine) {
    if (it.tipo == "channel") vm.saimoAbrirCanal(it.titulo)
    else vm.saimoAbrirTitulo(it.titulo, it.tipo)
}

@Composable
private fun LinhaItem(it: ItemVitrine, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Capa(it.capa)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(it.titulo, style = MaterialTheme.typography.titleSmall, maxLines = 2)
            val tipo = when (it.tipo) { "movie" -> "Filme"; "series" -> "Série"; else -> "Canal ao vivo" }
            Text(
                listOfNotNull(tipo, it.ano.takeIf { a -> a > 0 }?.toString()).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (it.sinopse.isNotBlank()) Text(it.sinopse, style = MaterialTheme.typography.bodySmall, maxLines = 3)
        }
    }
}

@Composable
private fun AbaAgora(vm: AppViewModel, buzz: () -> Unit) {
    val canais by vm.vitrineAgora.collectAsState()
    LazyColumn(Modifier.fillMaxSize()) {
        items(canais) { c -> LinhaCanal(c) { buzz(); vm.saimoAbrirCanal(c.canal) } }
    }
}

@Composable
private fun LinhaCanal(c: CanalAgora, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Capa(c.logo, Modifier.size(56.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(c.canal, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            if (c.agora.isNotBlank()) {
                Text(c.agora, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                LinearProgressIndicator(progress = { c.progresso }, modifier = Modifier.fillMaxWidth())
            }
            if (c.proximo.isNotBlank()) {
                Text(
                    "A seguir: ${c.proximo}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun AbaJogos(vm: AppViewModel, buzz: () -> Unit) {
    val jogos by vm.vitrineJogos.collectAsState()
    val hora = remember { SimpleDateFormat("HH:mm", Locale("pt", "BR")) }
    LazyColumn(Modifier.fillMaxSize()) {
        items(jogos) { j ->
            val podeAbrir = j.canal.isNotBlank()
            Column(
                Modifier.fillMaxWidth()
                    .clickable(enabled = podeAbrir) { buzz(); vm.saimoAbrirCanal(j.canal) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text("${j.casa}  ${j.placar.ifBlank { "x" }}  ${j.fora}", style = MaterialTheme.typography.titleSmall)
                val quando = when (j.estado) {
                    "in" -> "AO VIVO" + if (j.resumo.isNotBlank()) " · ${j.resumo}" else ""
                    "post" -> "Encerrado"
                    else -> if (j.inicio > 0) hora.format(Date(j.inicio)) else j.resumo
                }
                Text(
                    listOf(quando, j.liga, j.canal.ifBlank { "canal fora da lista" }).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AbaLista(vm: AppViewModel, buzz: () -> Unit) {
    val favoritos by vm.vitrineFavoritos.collectAsState()
    val continuar by vm.vitrineContinuar.collectAsState()
    LazyColumn(Modifier.fillMaxSize()) {
        continuar?.let { c ->
            item {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Continuar assistindo", style = MaterialTheme.typography.labelLarge)
                    Text(c.titulo, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                    if (c.dur > 0) LinearProgressIndicator(progress = { (c.pos.toFloat() / c.dur).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = { buzz(); vm.saimoContinuar() }) { Text("Continuar na TV") }
                }
            }
        }
        item { Text("Favoritos", modifier = Modifier.padding(16.dp, 8.dp), style = MaterialTheme.typography.labelLarge) }
        if (favoritos.isEmpty()) item { Texto("Nenhum favorito ainda.") }
        items(favoritos) { nome ->
            Text(
                nome,
                modifier = Modifier.fillMaxWidth()
                    .clickable { buzz(); vm.saimoAbrirTitulo(nome, "series") }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        item { Spacer(Modifier.height(24.dp).width(1.dp)) }
    }
}
