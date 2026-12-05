package com.michelloliveira.controlelg.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.michelloliveira.controlelg.AppViewModel
import com.michelloliveira.controlelg.CanalAgora
import com.michelloliveira.controlelg.ItemVitrine
import com.michelloliveira.controlelg.ui.components.StaggerIn
import com.michelloliveira.controlelg.ui.components.pressScale
import com.michelloliveira.controlelg.ui.theme.EaseOut
import com.michelloliveira.controlelg.ui.theme.Stroke
import com.michelloliveira.controlelg.ui.theme.buttonGradient
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Texto = Color(0xFFE6EAF0)
private val TextoSuave = Color(0xFF9AA3AE)
private val Mint = Color(0xFF7DFFB3)
private val Superficie = Color(0xFF141922)

/**
 * Catálogo do Saimo no celular: buscar, o que passa agora, jogos e minha lista.
 * Os dados vêm do Saimo pela ponte; um toque manda a TV abrir.
 */
@Composable
fun VitrineContent(vm: AppViewModel) {
    val ligada by vm.ponteConectada.collectAsState()
    val carregando by vm.vitrineCarregando.collectAsState()
    val msg by vm.vitrineMsg.collectAsState()
    var aba by remember { mutableIntStateOf(0) }
    val abas = listOf("Buscar", "Agora", "Jogos", "Lista")
    val altura = (LocalConfiguration.current.screenHeightDp * 0.78f).dp
    val detalhe by vm.vitrineDetalhe.collectAsState()

    // ficha aberta: ocupa o lugar das abas (as abas voltam ao tocar em Voltar)
    detalhe?.let { d ->
        Column(Modifier.fillMaxWidth().height(altura).padding(horizontal = 20.dp)) {
            DetalheContent(vm, d)
        }
        return
    }

    // carrega ao entrar na aba (e quando a ponte sobe)
    LaunchedEffect(aba) {
        when (aba) {
            1 -> vm.vitrineCarregarAgora()
            2 -> vm.vitrineCarregarJogos()
            3 -> vm.vitrineCarregarLista()
        }
    }

    Column(
        Modifier.fillMaxWidth().height(altura).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Catálogo", style = MaterialTheme.typography.titleLarge, color = Texto)
        Abas(abas, aba) { aba = it }
        // faixa fixa de 3dp: o conteúdo não pula quando o carregamento liga/desliga
        Box(Modifier.fillMaxWidth().height(3.dp)) {
            if (carregando) LinearProgressIndicator(
                Modifier.fillMaxWidth(),
                color = Color.White,
                trackColor = Color(0x1AFFFFFF),
            )
        }
        val aviso = when {
            !ligada -> "Conectando ao Saimo… abra o Saimo na TV se não aparecer."
            else -> msg
        }
        if (aviso != null) Text(aviso, style = MaterialTheme.typography.bodySmall, color = TextoSuave)
        Box(Modifier.fillMaxSize()) {
            when (aba) {
                0 -> AbaBusca(vm)
                1 -> AbaAgora(vm)
                2 -> AbaJogos(vm)
                else -> AbaLista(vm)
            }
        }
    }
}

/** Abas em pílulas, iguais ao seletor Botões/Touch do controle. */
@Composable
private fun Abas(nomes: List<String>, selecionada: Int, onSelect: (Int) -> Unit) {
    val trilho = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .background(Superficie, trilho)
            .border(1.dp, Stroke, trilho)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        nomes.forEachIndexed { i, nome ->
            val ativa = i == selecionada
            val fundo by animateColorAsState(if (ativa) Color(0xFF2A3342) else Color.Transparent, tween(150, easing = EaseOut), label = "abaFundo")
            val cor by animateColorAsState(if (ativa) Texto else TextoSuave, tween(150, easing = EaseOut), label = "abaCor")
            val interacao = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .weight(1f)
                    .height(38.dp)
                    .pressScale(interacao, 0.96f, hapticOnPress = true)
                    .background(fundo, RoundedCornerShape(14.dp))
                    .clickable(interactionSource = interacao, indication = null) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(nome, style = MaterialTheme.typography.labelLarge, color = cor, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Vazio(texto: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.TopCenter) {
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = TextoSuave)
    }
}

/** Linha-cartão: degradê + borda de luz + press scale, como os botões do controle. */
@Composable
private fun Cartao(
    onClick: (() -> Unit)?,
    index: Int,
    content: @Composable () -> Unit,
) {
    val interacao = remember { MutableInteractionSource() }
    val forma = RoundedCornerShape(18.dp)
    StaggerIn(index.coerceAtMost(5)) {
        Box(
            Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.pressScale(interacao, 0.98f) else Modifier)
                .background(buttonGradient(), forma)
                .border(1.dp, Stroke, forma)
                .then(
                    if (onClick != null) Modifier.clickable(interactionSource = interacao, indication = null, onClick = onClick)
                    else Modifier,
                )
                .padding(12.dp),
        ) { content() }
    }
}

@Composable
internal fun Capa(url: String, largura: Dp = 54.dp, altura: Dp = 78.dp, logo: Boolean = false) {
    Box(
        Modifier
            .size(largura, altura)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF1C2330)),
    ) {
        if (url.isNotBlank()) {
            // pôster preenche (Crop); logo de canal aparece inteiro (Fit) com respiro, nunca cortado
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = if (logo) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier.fillMaxSize().then(if (logo) Modifier.padding(6.dp) else Modifier),
            )
        }
    }
}

@Composable
private fun AbaBusca(vm: AppViewModel) {
    val itens by vm.vitrineBusca.collectAsState()
    val q by vm.vitrineTexto.collectAsState()
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextField(
            value = q,
            onValueChange = { vm.vitrineTexto.value = it; vm.vitrineBuscar(it) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Filme, série ou canal", color = TextoSuave) },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = TextoSuave) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Superficie,
                unfocusedContainerColor = Superficie,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = Color.White,
                focusedTextColor = Texto,
                unfocusedTextColor = Texto,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { vm.vitrineBuscar(q) }),
        )
        if (itens.isEmpty()) {
            Vazio(if (q.trim().length < 2) "Digite pelo menos 2 letras." else "Nada encontrado para “${q.trim()}”.")
        } else {
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(itens.size) { i ->
                    val it = itens[i]
                    Cartao(onClick = { abrirItem(vm, it) }, index = i) { LinhaItem(it) }
                }
            }
        }
    }
}

/** Canal liga direto na TV; filme e série abrem a ficha aqui no celular (episódios, versão). */
private fun abrirItem(vm: AppViewModel, it: ItemVitrine) {
    if (it.tipo == "channel") vm.saimoAbrirCanal(it.titulo)
    else vm.vitrineAbrirDetalhe(it)
}

@Composable
private fun LinhaItem(it: ItemVitrine) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (it.tipo == "channel") Capa(it.capa, 64.dp, 64.dp, logo = true) else Capa(it.capa)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(it.titulo, style = MaterialTheme.typography.titleSmall, color = Texto, maxLines = 2)
            val tipo = when (it.tipo) { "movie" -> "Filme"; "series" -> "Série"; else -> "Canal ao vivo" }
            Text(
                listOfNotNull(tipo, it.ano.takeIf { a -> a > 0 }?.toString()).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = if (it.tipo == "channel") Mint else TextoSuave,
            )
            if (it.sinopse.isNotBlank()) {
                Text(it.sinopse, style = MaterialTheme.typography.bodySmall, color = TextoSuave, maxLines = 2)
            }
        }
    }
}

@Composable
private fun AbaAgora(vm: AppViewModel) {
    val canais by vm.vitrineAgora.collectAsState()
    if (canais.isEmpty()) {
        Vazio("Carregando a programação dos canais…")
        return
    }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        items(canais.size) { i ->
            val c = canais[i]
            Cartao(onClick = { vm.saimoAbrirCanal(c.canal) }, index = i) { LinhaCanal(c) }
        }
    }
}

@Composable
private fun LinhaCanal(c: CanalAgora) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Capa(c.logo, 52.dp, 52.dp, logo = true)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(c.canal, style = MaterialTheme.typography.labelMedium, color = TextoSuave, maxLines = 1)
            if (c.agora.isNotBlank()) {
                Text(c.agora, style = MaterialTheme.typography.titleSmall, color = Texto, maxLines = 1)
                val p by animateFloatAsState(c.progresso, tween(400, easing = EaseOut), label = "prog")
                LinearProgressIndicator(
                    progress = { p },
                    modifier = Modifier.fillMaxWidth().height(3.dp),
                    color = Color.White,
                    trackColor = Color(0x1AFFFFFF),
                )
            }
            if (c.proximo.isNotBlank()) {
                Text("A seguir · ${c.proximo}", style = MaterialTheme.typography.bodySmall, color = TextoSuave, maxLines = 1)
            }
        }
    }
}

@Composable
private fun AbaJogos(vm: AppViewModel) {
    val jogos by vm.vitrineJogos.collectAsState()
    val hora = remember { SimpleDateFormat("HH:mm", Locale("pt", "BR")) }
    if (jogos.isEmpty()) {
        Vazio("Carregando os jogos de hoje…")
        return
    }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        items(jogos.size) { i ->
            val j = jogos[i]
            val podeAbrir = j.canal.isNotBlank()
            Cartao(onClick = if (podeAbrir) ({ vm.saimoAbrirCanal(j.canal) }) else null, index = i) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${j.casa}  ${j.placar.ifBlank { "x" }}  ${j.fora}", style = MaterialTheme.typography.titleSmall, color = Texto)
                    val aoVivo = j.estado == "in"
                    val quando = when (j.estado) {
                        "in" -> "AO VIVO" + if (j.resumo.isNotBlank()) " · ${j.resumo}" else ""
                        "post" -> "Encerrado"
                        else -> if (j.inicio > 0) hora.format(Date(j.inicio)) else j.resumo
                    }
                    Text(quando, style = MaterialTheme.typography.labelMedium, color = if (aoVivo) Mint else TextoSuave)
                    Text(
                        listOf(j.liga, j.canal.ifBlank { "canal fora da lista" }).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextoSuave,
                    )
                }
            }
        }
    }
}

@Composable
private fun AbaLista(vm: AppViewModel) {
    val favoritos by vm.vitrineFavoritos.collectAsState()
    val continuar by vm.vitrineContinuar.collectAsState()
    if (continuar == null && favoritos.isEmpty()) {
        Vazio("Nada por aqui ainda. Favorite algo no Saimo ou comece um filme.")
        return
    }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        continuar?.let { c ->
            item {
                Cartao(onClick = { vm.saimoContinuar() }, index = 0) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Continuar assistindo", style = MaterialTheme.typography.labelMedium, color = TextoSuave)
                        Text(c.titulo, style = MaterialTheme.typography.titleSmall, color = Texto, maxLines = 2)
                        if (c.dur > 0) {
                            LinearProgressIndicator(
                                progress = { (c.pos.toFloat() / c.dur).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(3.dp),
                                color = Color.White,
                                trackColor = Color(0x1AFFFFFF),
                            )
                            Text("${mmss(c.pos)} de ${mmss(c.dur)}", style = MaterialTheme.typography.bodySmall, color = TextoSuave)
                        }
                    }
                }
            }
        }
        if (favoritos.isNotEmpty()) {
            item { Text("Favoritos", style = MaterialTheme.typography.labelMedium, color = TextoSuave, modifier = Modifier.padding(top = 6.dp)) }
            items(favoritos.size) { i ->
                val nome = favoritos[i]
                Cartao(onClick = { vm.vitrineAbrirDetalhe(ItemVitrine(nome, "series", 0, "", "", "")) }, index = i + 1) {
                    Text(nome, style = MaterialTheme.typography.bodyLarge, color = Texto, maxLines = 2, modifier = Modifier.padding(vertical = 4.dp))
                }
            }
        }
    }
}
