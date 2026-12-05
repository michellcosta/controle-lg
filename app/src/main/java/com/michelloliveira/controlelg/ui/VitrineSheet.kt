package com.michelloliveira.controlelg.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.IconButton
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.michelloliveira.controlelg.ui.components.CircleButton
import com.michelloliveira.controlelg.ui.components.PressGlow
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
import com.michelloliveira.controlelg.FilaVitrine
import com.michelloliveira.controlelg.ItemEmAndamento
import com.michelloliveira.controlelg.ItemVitrine
import com.michelloliveira.controlelg.JogoHoje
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
/** O card está em tela cheia (a pessoa puxou até o topo)? Então as outras telas também ocupam a tela toda. */
val LocalCardCheio = androidx.compose.runtime.compositionLocalOf { false }

/** O Saimo está instalado/conectado na TV? Sem ele o card só tem a busca (YouTube e apps). */
@Composable
internal fun rememberTemSaimo(vm: AppViewModel): Boolean {
    val ligada by vm.ponteConectada.collectAsState()
    val apps by vm.apps.collectAsState()
    val fg by vm.tv.foregroundApp.collectAsState()
    return ligada || fg == "com.saimo.tv" || apps.any { it.id == "com.saimo.tv" }
}

@Composable
fun VitrineContent(vm: AppViewModel) {
    val ligada by vm.ponteConectada.collectAsState()
    val carregando by vm.vitrineCarregando.collectAsState()
    val msg by vm.vitrineMsg.collectAsState()
    val aba by vm.vitrineAba.collectAsState()
    val apps by vm.apps.collectAsState()
    val fg by vm.tv.foregroundApp.collectAsState()
    // sem o Saimo na TV só existe a busca (YouTube e apps); as outras abas dependem dele
    val temSaimo = ligada || fg == "com.saimo.tv" || apps.any { it.id == "com.saimo.tv" }
    // o Início já mora na home do Saimo (card); aqui ficam Buscar, Ao vivo, Jogos e Lista (índices 1..4)
    val abas = listOf("Buscar", "Ao vivo", "Jogos", "Favoritos")
    val cheio = LocalCardCheio.current
    val altura = (LocalConfiguration.current.screenHeightDp * 0.78f).dp
    val alturaMod = if (cheio) Modifier.fillMaxHeight() else Modifier.height(altura)
    val detalhe by vm.vitrineDetalhe.collectAsState()

    // ficha aberta: ocupa o lugar das abas (as abas voltam ao tocar em Voltar)
    detalhe?.let { d ->
        Column(Modifier.fillMaxWidth().then(alturaMod).padding(horizontal = 20.dp)) {
            DetalheContent(vm, d)
        }
        return
    }

    // carrega ao entrar na aba (e quando a ponte sobe)
    LaunchedEffect(aba) {
        when (aba) {
            2 -> { vm.vitrineCarregarCanais(); vm.vitrineCarregarLista() }
            3 -> vm.vitrineCarregarJogos()
            4 -> vm.vitrineCarregarLista()
        }
    }

    Column(
        Modifier.fillMaxWidth().then(alturaMod).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (temSaimo) {
                // volta para a home do mesmo card
                Box(Modifier.semantics { contentDescription = "Voltar" }) {
                    CircleButton(sizeDp = 44.dp, onClick = { vm.vitrineAba.value = 0 }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Texto, modifier = Modifier.size(22.dp))
                    }
                }
            }
            Text(
                if (temSaimo) abas.getOrElse((aba - 1).coerceAtLeast(0)) { "Catálogo" } else "Buscar",
                style = MaterialTheme.typography.titleLarge, color = Texto,
            )
        }
        if (temSaimo) Abas(abas, (aba - 1).coerceIn(0, 3)) { vm.vitrineAba.value = it + 1 }
        // faixa fixa de 3dp: o conteúdo não pula quando o carregamento liga/desliga
        Box(Modifier.fillMaxWidth().height(3.dp)) {
            if (carregando) LinearProgressIndicator(
                Modifier.fillMaxWidth(),
                color = Color.White,
                trackColor = Color(0x1AFFFFFF),
            )
        }
        val aviso = when {
            temSaimo && !ligada -> "Conectando ao Saimo… abra o Saimo na TV se não aparecer."
            else -> msg
        }
        if (aviso != null) Text(aviso, style = MaterialTheme.typography.bodySmall, color = TextoSuave)
        // corpo: rola sem arrastar o card; o topo (título e abas) continua puxando o card
        Box(Modifier.fillMaxSize().semPuxarSheet()) {
            when (if (temSaimo) aba else 1) {
                1, 0 -> AbaBusca(vm, temSaimo)
                2 -> AbaAoVivo(vm)
                3 -> AbaJogos(vm)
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
                PressGlow(interacao, Modifier.matchParentSize(), shape = RoundedCornerShape(14.dp))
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
                .then(if (onClick != null) Modifier.pressScale(interacao, 0.97f) else Modifier)
                .background(buttonGradient(), forma)
                .border(1.dp, Stroke, forma)
                .then(
                    if (onClick != null) Modifier.clickable(interactionSource = interacao, indication = null, onClick = onClick)
                    else Modifier,
                )
                .padding(12.dp),
        ) {
            content()
            if (onClick != null) PressGlow(interacao, Modifier.matchParentSize(), shape = forma)
        }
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
                modifier = Modifier.fillMaxSize().then(if (logo) Modifier.padding(if (largura < 32.dp) 2.dp else 6.dp) else Modifier),
            )
        }
    }
}

/**
 * Busca universal: filmes, séries e canais do Saimo (se instalado), vídeos do YouTube
 * (se a chave estiver configurada) e apps da TV. O microfone fala ou digita pela pessoa.
 */
@Composable
private fun AbaBusca(vm: AppViewModel, temSaimo: Boolean) {
    val itens by vm.vitrineBusca.collectAsState()
    val q by vm.vitrineTexto.collectAsState()
    val yt by vm.vitrineYt.collectAsState()
    val ytBuscando by vm.vitrineYtBuscando.collectAsState()
    val ytChave by vm.ytApiKey.collectAsState()
    val apps by vm.apps.collectAsState()
    val escutar by vm.vitrineEscutar.collectAsState()
    val termo = q.trim().lowercase()
    val appsAchados = remember(apps, termo) {
        if (termo.length < 2) emptyList() else apps.filter { it.title.lowercase().contains(termo) }.take(4)
    }

    val fala = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val dito = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!dito.isNullOrBlank()) vm.handleVoiceCommand(dito)
    }
    val ouvir = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale o que procurar ou “abrir Netflix”")
        }
        try {
            fala.launch(intent)
        } catch (_: ActivityNotFoundException) {
            vm.vitrineMsg.value = "Nenhum serviço de voz instalado neste celular"
        }
    }
    // botão de voz da tela principal: abre aqui já ouvindo
    LaunchedEffect(escutar) {
        if (escutar) {
            vm.vitrineEscutar.value = false
            ouvir()
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextField(
            value = q,
            onValueChange = { vm.vitrineTexto.value = it; vm.vitrineBuscar(it) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(if (temSaimo) "Filme, série, canal, vídeo ou app" else "Vídeo do YouTube ou app da TV", color = TextoSuave) },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = TextoSuave) },
            trailingIcon = {
                CircleButton(sizeDp = 38.dp, onClick = { ouvir() }, modifier = Modifier.padding(end = 6.dp)) {
                    Icon(Icons.Filled.Mic, contentDescription = "Buscar falando", tint = Texto)
                }
            },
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
            // confirmar no teclado também procura vídeos (digitando só procura no catálogo: poupa a cota do YouTube)
            keyboardActions = KeyboardActions(onSearch = { vm.vitrineBuscar(q, completo = true) }),
        )
        val semNada = itens.isEmpty() && yt.isEmpty() && appsAchados.isEmpty()
        if (semNada) {
            Vazio(
                when {
                    q.trim().length < 2 -> "Digite pelo menos 2 letras ou toque no microfone."
                    ytBuscando -> "Procurando…"
                    else -> "Nada encontrado para “${q.trim()}”."
                },
            )
        } else {
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                if (appsAchados.isNotEmpty()) {
                    item { Secao("Apps da TV") }
                    items(appsAchados.size) { i ->
                        val app = appsAchados[i]
                        Cartao(onClick = { vm.abrirAppTv(app) }, index = i) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Capa(app.icon.orEmpty(), 44.dp, 44.dp, logo = true)
                                Text(app.title, style = MaterialTheme.typography.titleSmall, color = Texto, maxLines = 1, modifier = Modifier.weight(1f))
                                Text("Abrir", style = MaterialTheme.typography.labelMedium, color = TextoSuave)
                            }
                        }
                    }
                }
                if (itens.isNotEmpty()) {
                    item { Secao("Filmes, séries e canais") }
                    items(itens.size) { i ->
                        val it = itens[i]
                        Cartao(onClick = { abrirItem(vm, it) }, index = i) { LinhaItem(it) }
                    }
                }
                if (yt.isNotEmpty()) {
                    item { Secao("YouTube") }
                    items(yt.size) { i ->
                        val v = yt[i]
                        Cartao(onClick = { vm.playVideoOnTv(v.videoId); vm.closeVitrine() }, index = i) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Capa(v.thumb, 96.dp, 54.dp)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(v.title, style = MaterialTheme.typography.titleSmall, color = Texto, maxLines = 2)
                                    Text(v.channel, style = MaterialTheme.typography.bodySmall, color = TextoSuave, maxLines = 1)
                                }
                            }
                        }
                    }
                } else if (ytBuscando) {
                    item { Secao("YouTube — procurando…") }
                }
                if (ytChave.isBlank() && q.trim().length >= 2) {
                    item {
                        Text(
                            "Para buscar vídeos, configure a chave do YouTube na tela do YouTube.",
                            style = MaterialTheme.typography.bodySmall, color = TextoSuave,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun Secao(texto: String) {
    Text(texto, style = MaterialTheme.typography.labelMedium, color = TextoSuave, modifier = Modifier.padding(top = 4.dp))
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

/** Início: continuar assistindo e as fileiras da TV (em alta, lançamentos, gêneros) em capas. */
@Composable
private fun AbaInicio(vm: AppViewModel) {
    val filas by vm.vitrineFilas.collectAsState()
    val continuar by vm.vitrineContinuar.collectAsState()
    val carregando by vm.vitrineCarregando.collectAsState()
    if (filas.isEmpty() && continuar == null) {
        Vazio(if (carregando) "Carregando o que está em alta…" else "Nada para mostrar ainda. Abra o Saimo na TV e tente de novo.")
        return
    }
    // On Demand: Tudo, só Filmes ou só Séries (as fileiras ficam só com o tipo escolhido)
    var tipoSel by remember { mutableIntStateOf(0) }
    val filtradas = remember(filas, tipoSel) {
        if (tipoSel == 0) filas else {
            val tipo = if (tipoSel == 1) "movie" else "series"
            filas.map { f -> FilaVitrine(f.titulo, f.itens.filter { it.tipo == tipo }) }.filter { it.itens.size >= 3 }
        }
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ChipVitrine("Tudo", tipoSel == 0) { tipoSel = 0 }
        ChipVitrine("Filmes", tipoSel == 1) { tipoSel = 1 }
        ChipVitrine("Séries", tipoSel == 2) { tipoSel = 2 }
    }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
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
                        }
                    }
                }
            }
        }
        items(filtradas.size) { fi ->
            val fila = filtradas[fi]
            StaggerIn(fi.coerceAtMost(4)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Secao(fila.titulo)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(fila.itens.size) { ii ->
                            val it = fila.itens[ii]
                            PosterCard(it) { abrirItem(vm, it) }
                        }
                    }
                }
            }
        }
    }
    }
}

/** Capa com barra de progresso e "T1 E3 · faltam 20 min" para retomar. */
@Composable
private fun CartaoContinuar(e: ItemEmAndamento, onClick: () -> Unit) {
    val interacao = remember { MutableInteractionSource() }
    val faltam = ((e.dur - e.pos) / 60).coerceAtLeast(1)
    val sub = (if (e.temporada > 0) "T${e.temporada} E${e.episodio} · " else "") + "faltam $faltam min"
    Column(
        Modifier
            .width(104.dp)
            .pressScale(interacao, 0.96f)
            .clickable(interactionSource = interacao, indication = null, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box {
            Capa(e.item.capa, 104.dp, 150.dp)
            PressGlow(interacao, Modifier.matchParentSize(), shape = RoundedCornerShape(10.dp))
            if (e.dur > 0) {
                LinearProgressIndicator(
                    progress = { (e.pos.toFloat() / e.dur).coerceIn(0f, 1f) },
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp),
                    color = Color.White,
                    trackColor = Color(0x66000000),
                )
            }
        }
        Text(e.item.titulo, style = MaterialTheme.typography.labelMedium, color = Texto, maxLines = 1)
        Text(sub, style = MaterialTheme.typography.bodySmall, color = TextoSuave, maxLines = 1)
    }
}

/** Capa em pé com o título embaixo, para as fileiras horizontais. */
@Composable
internal fun PosterCard(it: ItemVitrine, onClick: () -> Unit) {
    val interacao = remember { MutableInteractionSource() }
    Column(
        Modifier
            .width(104.dp)
            .pressScale(interacao, 0.96f)
            .clickable(interactionSource = interacao, indication = null, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box {
            Capa(it.capa, 104.dp, 150.dp)
            PressGlow(interacao, Modifier.matchParentSize(), shape = RoundedCornerShape(10.dp))
        }
        Text(it.titulo, style = MaterialTheme.typography.labelMedium, color = Texto, maxLines = 2)
    }
}

/**
 * Ao vivo: os canais da TV por categoria para escolher aqui no celular.
 * A primeira opção, "No ar", mostra o que está passando agora nos principais canais.
 */
@Composable
private fun AbaAoVivo(vm: AppViewModel) {
    val canais by vm.vitrineCanais.collectAsState()
    val categorias by vm.vitrineCategorias.collectAsState()
    val carregando by vm.vitrineCarregando.collectAsState()
    var cat by remember { mutableStateOf("Favoritos") }
    val favItens by vm.vitrineFavItens.collectAsState()
    val favCanais = remember(favItens) { favItens.filter { it.tipo == "channel" } }
    var filtro by remember { mutableStateOf("") }
    val doGrupo = remember(canais, cat, filtro) {
        val t = filtro.trim().lowercase()
        canais.filter { (cat == "Todos" || it.categoria == cat) && (t.length < 2 || it.nome.lowercase().contains(t)) }
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { ChipVitrine("Favoritos", cat == "Favoritos") { cat = "Favoritos" } }
            item { ChipVitrine("Todos", cat == "Todos") { cat = "Todos" } }
            items(categorias.size) { i ->
                val c = categorias[i]
                ChipVitrine(c.nome, cat == c.nome) { cat = c.nome }
            }
        }
        if (cat == "Favoritos") {
            if (favCanais.isEmpty()) {
                Vazio("Nenhum canal favorito ainda. Favorite um canal no Saimo e ele aparece aqui.")
            } else {
                LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(favCanais.size) { i ->
                        val c = favCanais[i]
                        Cartao(onClick = { vm.saimoAbrirCanal(c.titulo) }, index = i) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Capa(c.capa, 48.dp, 48.dp, logo = true)
                                Column(Modifier.weight(1f)) {
                                    Text(c.titulo, style = MaterialTheme.typography.titleSmall, color = Texto, maxLines = 1)
                                    if (c.categoria.isNotBlank()) Text(c.categoria, style = MaterialTheme.typography.bodySmall, color = TextoSuave, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        } else if (canais.isEmpty()) {
            Vazio(if (carregando) "Carregando os canais da TV…" else "Nenhum canal por aqui. Abra o Saimo na TV e tente de novo.")
        } else {
            TextField(
                value = filtro,
                onValueChange = { filtro = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Filtrar canais", color = TextoSuave) },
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
            )
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(doGrupo.size) { i ->
                    val c = doGrupo[i]
                    Cartao(onClick = { vm.saimoAbrirCanal(c.nome) }, index = i) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Capa(c.logo, 48.dp, 48.dp, logo = true)
                            Column(Modifier.weight(1f)) {
                                Text(c.nome, style = MaterialTheme.typography.titleSmall, color = Texto, maxLines = 1)
                                if (cat == "Todos") Text(c.categoria, style = MaterialTheme.typography.bodySmall, color = TextoSuave, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Pílula de seleção do Catálogo (categorias, filtros): a ativa fica mais clara. */
@Composable
internal fun ChipVitrine(texto: String, ativa: Boolean, onClick: () -> Unit) {
    val interacao = remember { MutableInteractionSource() }
    val fundo by animateColorAsState(if (ativa) Color(0xFF2A3342) else Superficie, tween(150, easing = EaseOut), label = "chipFundo")
    val cor by animateColorAsState(if (ativa) Texto else TextoSuave, tween(150, easing = EaseOut), label = "chipCor")
    val forma = RoundedCornerShape(14.dp)
    Box(
        Modifier
            .height(36.dp)
            .pressScale(interacao, 0.96f)
            .clip(forma)
            .background(fundo, forma)
            .border(1.dp, Stroke, forma)
            .clickable(interactionSource = interacao, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        PressGlow(interacao, Modifier.matchParentSize(), shape = forma)
        Text(texto, style = MaterialTheme.typography.labelLarge, color = cor, maxLines = 1, modifier = Modifier.padding(horizontal = 14.dp))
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

private val REGRAS_ESPORTE = listOf(
    Regex("\\b(volei|voleibol|volleyball|superliga|vnl)\\b") to "Vôlei",
    Regex("\\b(futsal|lnf)\\b") to "Futsal",
    Regex("\\b(nba|nbb|wnba|basquete|basketball|euroleague|euroliga|fiba|ncaab|ncaaw|acb|lnb)\\b") to "Basquete",
    Regex("\\b(nfl|futebol americano|ncaaf|college football)\\b") to "Futebol americano",
    Regex("\\b(ufc|mma|boxe|boxing|pfl|bellator|luta|lutas|wwe)\\b") to "Lutas",
    Regex("\\b(formula|f1|f2|f3|motogp|nascar|stock car|indy|indycar|rally|wec|automobilismo)\\b") to "Automobilismo",
    Regex("\\b(atp|wta|tenis|tennis|wimbledon|roland garros|copa davis|davis cup)\\b") to "Tênis",
    Regex("\\b(nhl|hoquei|hockey)\\b") to "Hóquei",
    Regex("\\b(mlb|beisebol|baseball)\\b") to "Beisebol",
    Regex("\\b(handebol|handball)\\b") to "Handebol",
    Regex("\\b(golfe|golf|pga|lpga)\\b") to "Golfe",
    Regex("\\b(rugby)\\b") to "Rúgbi",
)

/** A agenda não diz o esporte: sai do campeonato e dos times (o que não se reconhece é futebol). */
private fun esporteDe(j: JogoHoje): String {
    val t = java.text.Normalizer.normalize("${j.liga} ${j.casa} ${j.fora}", java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").lowercase()
    return REGRAS_ESPORTE.firstOrNull { it.first.containsMatchIn(t) }?.second ?: "Futebol"
}

private fun campeonatoDe(j: JogoHoje) = j.liga.trim().ifBlank { "Outros" }

private const val HORA_MS = 3_600_000L
private val GRUPOS_JOGOS = listOf("Ao vivo agora", "Começa em breve", "Hoje mais tarde", "Amanhã", "Próximos dias")

private fun diaDe(t: Long): Int {
    val c = java.util.Calendar.getInstance()
    c.timeInMillis = t
    return c.get(java.util.Calendar.YEAR) * 1000 + c.get(java.util.Calendar.DAY_OF_YEAR)
}

private fun aoVivoJogo(j: JogoHoje, agora: Long) =
    j.estado == "in" || (j.estado != "post" && j.inicio > 0 && agora >= j.inicio && agora <= (if (j.fim > 0) j.fim else j.inicio + 2 * HORA_MS))

private fun acabouJogo(j: JogoHoje, agora: Long) =
    j.estado == "post" || (j.inicio > 0 && agora > (if (j.fim > 0) j.fim else j.inicio + 2 * HORA_MS))

@Composable
private fun AbaJogos(vm: AppViewModel) {
    val jogos by vm.vitrineJogos.collectAsState()
    var esporte by remember { mutableStateOf<String?>(null) }
    var campeonato by remember { mutableStateOf<String?>(null) }
    if (jogos.isEmpty()) {
        Vazio("Buscando os jogos…")
        return
    }
    val agora = remember(jogos) { System.currentTimeMillis() }
    // jogo que já acabou não aparece, como no site
    val abertos = remember(jogos) { jogos.filter { !acabouJogo(it, agora) } }
    val esportes = remember(abertos) {
        abertos.groupingBy { esporteDe(it) }.eachCount().entries.sortedByDescending { it.value }.map { it.key to it.value }
    }
    val doEsporte = remember(abertos, esporte) { abertos.filter { esporte == null || esporteDe(it) == esporte } }
    val campeonatos = remember(doEsporte) {
        doEsporte.groupingBy { campeonatoDe(it) }.eachCount().entries.sortedByDescending { it.value }.map { it.key to it.value }
    }
    val filtrados = remember(doEsporte, campeonato) { doEsporte.filter { campeonato == null || campeonatoDe(it) == campeonato } }
    val grupos = remember(filtrados) {
        val hoje = diaDe(agora)
        val saida = GRUPOS_JOGOS.map { mutableListOf<JogoHoje>() }
        filtrados.sortedBy { it.inicio }.forEach { j ->
            val g = when {
                aoVivoJogo(j, agora) -> 0
                j.inicio - agora <= 2 * HORA_MS -> 1
                diaDe(j.inicio) - hoje <= 0 -> 2
                diaDe(j.inicio) - hoje == 1 -> 3
                else -> 4
            }
            saida[g].add(j)
        }
        saida
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (esportes.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { ChipVitrine("Todos", esporte == null) { esporte = null; campeonato = null } }
                items(esportes) { (nome, n) ->
                    ChipVitrine("$nome · $n", esporte == nome) { esporte = nome; campeonato = null }
                }
            }
        }
        if (esporte != null && campeonatos.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { ChipVitrine("Todos os campeonatos", campeonato == null) { campeonato = null } }
                items(campeonatos) { (nome, n) ->
                    ChipVitrine("$nome · $n", campeonato == nome) { campeonato = nome }
                }
            }
        }
        if (filtrados.isEmpty()) {
            Vazio("Nenhum jogo agora. Volte mais tarde: a agenda é atualizada o tempo todo.")
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            var n = 0
            GRUPOS_JOGOS.forEachIndexed { gi, titulo ->
                val lista = grupos[gi]
                if (lista.isEmpty()) return@forEachIndexed
                item(key = "t_$titulo") { Secao(titulo) }
                val base = n
                items(lista.size, key = { "${titulo}_${lista[it].casa}_${lista[it].fora}_${lista[it].inicio}" }) { i ->
                    val j = lista[i]
                    CartaoJogo(j, agora, index = base + i) { if (j.canal.isNotBlank()) vm.saimoAbrirCanal(j.canal) }
                }
                n += lista.size
            }
        }
    }
}

/** A agenda manda o relógio de esportes de quarto sem os dois pontos ("0831'"): vira "08:31". Minuto de futebol fica como está. */
private fun tempoLegivel(t: String): String {
    val m = Regex("^(\\d{2})(\\d{2})'?$").matchEntire(t.trim()) ?: return t
    return "${m.groupValues[1]}:${m.groupValues[2]}"
}

private val SEMANA = arrayOf("dom", "seg", "ter", "qua", "qui", "sex", "sáb")

/** "21:30", "amanhã 16:00" ou "sáb 16:00". */
private fun quandoJogo(inicio: Long, agora: Long): String {
    val h = SimpleDateFormat("HH:mm", Locale("pt", "BR")).format(Date(inicio))
    val d = diaDe(inicio) - diaDe(agora)
    if (d <= 0) return h
    if (d == 1) return "amanhã $h"
    val c = java.util.Calendar.getInstance()
    c.timeInMillis = inicio
    return "${SEMANA[c.get(java.util.Calendar.DAY_OF_WEEK) - 1]} $h"
}

@Composable
private fun CartaoJogo(j: JogoHoje, agora: Long, index: Int, onAbrir: () -> Unit) {
    val vivo = aoVivoJogo(j, agora)
    val podeAbrir = j.canal.isNotBlank()
    Cartao(onClick = if (podeAbrir) onAbrir else null, index = index) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // campeonato + selo (ao vivo em vermelho, ou o horário)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (j.ligaLogo.isNotBlank()) Capa(j.ligaLogo, 20.dp, 20.dp, logo = true)
                Text(j.liga, style = MaterialTheme.typography.labelMedium, color = TextoSuave, maxLines = 1, modifier = Modifier.weight(1f))
                val selo = if (vivo) "AO VIVO" + if (j.resumo.isNotBlank()) " ${tempoLegivel(j.resumo)}" else ""
                else if (j.inicio > 0) quandoJogo(j.inicio, agora) else j.resumo
                val forma = RoundedCornerShape(10.dp)
                Box(
                    Modifier.background(if (vivo) Color(0xFFE5484D) else Color(0x1FFFFFFF), forma).padding(horizontal = 9.dp, vertical = 2.dp),
                ) {
                    Text(selo, style = MaterialTheme.typography.labelSmall, color = Texto, maxLines = 1)
                }
            }
            // escudos e placar
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Time(j.casa, j.casaLogo, Modifier.weight(1f))
                Text(
                    if (j.placar.isBlank() || j.estado == "pre") "x" else j.placar,
                    style = MaterialTheme.typography.titleLarge,
                    color = if (vivo) Mint else Texto,
                    modifier = Modifier.padding(horizontal = 10.dp),
                )
                Time(j.fora, j.foraLogo, Modifier.weight(1f))
            }
            // canal
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (j.canalLogo.isNotBlank()) Capa(j.canalLogo, 22.dp, 22.dp, logo = true)
                Text(
                    if (podeAbrir) j.canal else "Sem canal",
                    style = MaterialTheme.typography.bodySmall, color = TextoSuave, maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun Time(nome: String, logo: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Capa(logo, 48.dp, 48.dp, logo = true)
        Text(
            nome, style = MaterialTheme.typography.labelMedium, color = Texto, maxLines = 2,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun AbaLista(vm: AppViewModel) {
    val favoritos by vm.vitrineFavoritos.collectAsState()
    val continuar by vm.vitrineContinuar.collectAsState()
    val favItens by vm.vitrineFavItens.collectAsState()
    val emAndamento by vm.vitrineContinuarLista.collectAsState()
    if (continuar == null && emAndamento.isEmpty() && favoritos.isEmpty() && favItens.isEmpty()) {
        Vazio("Nada por aqui ainda. Favorite algo no Saimo ou comece um filme.")
        return
    }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        if (emAndamento.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Secao("Continuar assistindo")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(emAndamento.size) { i ->
                            val e = emAndamento[i]
                            CartaoContinuar(e) { vm.saimoRetomar(e) }
                        }
                    }
                }
            }
        } else continuar?.let { c ->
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
        if (favItens.isNotEmpty()) {
            // organizados como na TV: Canais, Filmes, Séries, Animes, Doramas, Novelas, Kids, Novelinhas
            val ordem = listOf("canais", "filmes", "series", "animes", "doramas", "novelas", "kids", "novelinhas")
            val nomes = mapOf(
                "canais" to "Canais", "filmes" to "Filmes", "series" to "Séries", "animes" to "Animes",
                "doramas" to "Doramas", "novelas" to "Novelas", "kids" to "Kids", "novelinhas" to "Novelinhas",
            )
            val grupos = favItens.groupBy { f ->
                f.secao.ifBlank { when (f.tipo) { "channel" -> "canais"; "movie" -> "filmes"; else -> "series" } }
            }
            ordem.forEach { chave ->
                val itens = grupos[chave].orEmpty()
                if (itens.isEmpty()) return@forEach
                item(key = "cat-$chave") { Secao(nomes.getValue(chave)) }
                items(itens.size, key = { "fav-$chave-${itens[it].titulo}" }) { i ->
                    val it = itens[i]
                    Cartao(onClick = { abrirItem(vm, it) }, index = i + 1) { LinhaItem(it) }
                }
            }
        } else if (favoritos.isNotEmpty()) {
            // TV mais antiga (sem capas): ainda mostra os nomes
            item { Secao("Favoritos") }
            items(favoritos.size) { i ->
                val nome = favoritos[i]
                Cartao(onClick = { vm.vitrineAbrirDetalhe(ItemVitrine(nome, "series", 0, "", "", "")) }, index = i + 1) {
                    Text(nome, style = MaterialTheme.typography.bodyLarge, color = Texto, maxLines = 2, modifier = Modifier.padding(vertical = 4.dp))
                }
            }
        }
    }
}
