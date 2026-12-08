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
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.michelloliveira.controlelg.ui.components.CircleButton
import com.michelloliveira.controlelg.ui.components.PressGlow
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Brush
import com.michelloliveira.controlelg.ProgramaTv
import com.michelloliveira.controlelg.EpgCanal
import com.michelloliveira.controlelg.CanalTv
import kotlinx.coroutines.delay
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    return ligada || fg == "com.nxconnect.tv" || apps.any { it.id == "com.nxconnect.tv" }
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
    val temSaimo = ligada || fg == "com.nxconnect.tv" || apps.any { it.id == "com.nxconnect.tv" }
    // o Início já mora na home do Saimo (card); aqui ficam Buscar, Ao vivo, Jogos e Lista (índices 1..4)
    val abas = listOf("Buscar", "Ao vivo", "Jogos", "On Demand", "Favoritos", "Rádios")
    // posição da pílula -> número da aba (On Demand é a 5, Favoritos segue 4, Rádios é a 6)
    val abaIds = listOf(1, 2, 3, 5, 4, 6)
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
            5 -> vm.vitrineCarregarDescobrir()
            6 -> vm.vitrineCarregarRadios()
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
                if (temSaimo) abas.getOrElse(abaIds.indexOf(aba)) { "Catálogo" } else "Buscar",
                style = MaterialTheme.typography.titleLarge, color = Texto,
            )
        }
        if (temSaimo) Abas(abas, abaIds.indexOf(aba).coerceAtLeast(0)) { vm.vitrineAba.value = abaIds[it] }
        // faixa fixa de 3dp: o conteúdo não pula quando o carregamento liga/desliga
        Box(Modifier.fillMaxWidth().height(3.dp)) {
            if (carregando) LinearProgressIndicator(
                Modifier.fillMaxWidth(),
                color = Color.White,
                trackColor = Color(0x1AFFFFFF),
            )
        }
        val aviso = when {
            temSaimo && !ligada -> "Conectando ao NX… abra o NX na TV se não aparecer."
            else -> msg
        }
        if (aviso != null) Text(aviso, style = MaterialTheme.typography.bodySmall, color = TextoSuave)
        // corpo: rola sem arrastar o card; o topo (título e abas) continua puxando o card
        Box(Modifier.fillMaxSize().semPuxarSheet()) {
            when (if (temSaimo) aba else 1) {
                1, 0 -> AbaBusca(vm, temSaimo)
                2 -> AbaAoVivo(vm)
                3 -> AbaJogos(vm)
                5 -> AbaInicio(vm)
                6 -> AbaRadios(vm)
                else -> AbaLista(vm)
            }
        }
    }
}

/** Abas em pílulas, iguais ao seletor Botões/Touch do controle. */
@Composable
private fun Abas(nomes: List<String>, selecionada: Int, onSelect: (Int) -> Unit) {
    val trilho = RoundedCornerShape(18.dp)
    val lista = rememberLazyListState()
    // seis abas não cabem juntas: a barra rola e a aba escolhida sempre fica à vista
    LaunchedEffect(selecionada) { lista.animateScrollToItem((selecionada - 1).coerceAtLeast(0)) }
    Box(
        Modifier
            .fillMaxWidth()
            .background(Superficie, trilho)
            .border(1.dp, Stroke, trilho)
            .clip(trilho),
    ) {
    LazyRow(
        Modifier.fillMaxWidth(),
        state = lista,
        contentPadding = PaddingValues(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(nomes.size, contentType = { "aba" }) { i ->
            val nome = nomes[i]
            val ativa = i == selecionada
            val fundo by animateColorAsState(if (ativa) Color(0xFF2A3342) else Color.Transparent, tween(150, easing = EaseOut), label = "abaFundo")
            val cor by animateColorAsState(if (ativa) Texto else TextoSuave, tween(150, easing = EaseOut), label = "abaCor")
            val interacao = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .height(38.dp)
                    .pressScale(interacao, 0.96f, hapticOnPress = true)
                    .background(fundo, RoundedCornerShape(14.dp))
                    .clickable(interactionSource = interacao, indication = null) { onSelect(i) }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                PressGlow(interacao, Modifier.matchParentSize(), shape = RoundedCornerShape(14.dp))
                Text(
                    nome,
                    style = MaterialTheme.typography.labelLarge,
                    color = cor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
    // esmaece a borda onde ainda há abas escondidas: avisa que a barra rola
    val temMaisDepois by remember { derivedStateOf { lista.canScrollForward } }
    val temMaisAntes by remember { derivedStateOf { lista.canScrollBackward } }
    BordaEsmaecida(visivel = temMaisAntes, aEsquerda = true, Modifier.align(Alignment.CenterStart))
    BordaEsmaecida(visivel = temMaisDepois, aEsquerda = false, Modifier.align(Alignment.CenterEnd))
    }
}

@Composable
private fun BordaEsmaecida(visivel: Boolean, aEsquerda: Boolean, modifier: Modifier) {
    val alfa by animateFloatAsState(if (visivel) 1f else 0f, tween(150, easing = EaseOut), label = "abaBorda")
    if (alfa > 0.01f) {
        val cores = if (aEsquerda) listOf(Superficie, Color.Transparent) else listOf(Color.Transparent, Superficie)
        Box(
            modifier
                .width(36.dp)
                .height(46.dp)
                .alpha(alfa)
                .background(Brush.horizontalGradient(cores)),
        )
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

/** Fileira de filtros: rola na horizontal e esmaece a borda onde ainda há itens escondidos. */
@Composable
internal fun LinhaChips(modifier: Modifier = Modifier, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    val st = rememberLazyListState()
    LazyRow(
        modifier.bordasEsmaecidas(st),
        state = st,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
internal fun Modifier.bordasEsmaecidas(state: androidx.compose.foundation.lazy.LazyListState, largura: Dp = 28.dp): Modifier {
    val w = with(androidx.compose.ui.platform.LocalDensity.current) { largura.toPx() }
    return this
        .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            if (state.canScrollForward) {
                drawRect(
                    Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - w, endX = size.width),
                    topLeft = androidx.compose.ui.geometry.Offset(size.width - w, 0f),
                    size = androidx.compose.ui.geometry.Size(w, size.height),
                    blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                )
            }
            if (state.canScrollBackward) {
                drawRect(
                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = 0f, endX = w),
                    size = androidx.compose.ui.geometry.Size(w, size.height),
                    blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                )
            }
        }
}

@Composable
internal fun Capa(url: String, largura: Dp = 54.dp, altura: Dp = 78.dp, logo: Boolean = false, vazio: androidx.compose.ui.graphics.vector.ImageVector? = null) {
    Box(
        Modifier
            .size(largura, altura)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF1C2330)),
    ) {
        if (url.isBlank()) {
            // sem capa ou logo: um ícone discreto no lugar do quadrado vazio
            Icon(vazio ?: if (logo) Icons.Filled.LiveTv else Icons.Filled.Movie, null, tint = Color(0x44FFFFFF), modifier = Modifier.align(Alignment.Center).size((largura.value * 0.4f).dp))
        }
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
 * Busca do Saimo TV: só filmes, séries e canais do catálogo dele (nada de YouTube nem apps).
 * O microfone fala e a busca roda com o que foi dito.
 */
@Composable
private fun AbaBusca(vm: AppViewModel, temSaimo: Boolean) {
    val itens by vm.vitrineBusca.collectAsState()
    val q by vm.vitrineTexto.collectAsState()
    val escutar by vm.vitrineEscutar.collectAsState()

    val fala = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val dito = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!dito.isNullOrBlank()) { vm.vitrineTexto.value = dito; vm.vitrineBuscar(dito, completo = true) }
    }
    val ouvir = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale o filme, série ou canal")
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
            placeholder = { Text("Filme, série ou canal do NX", color = TextoSuave) },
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
        val semNada = itens.isEmpty()
        if (semNada) {
            Vazio(
                when {
                    !temSaimo -> "Abra o NX na TV para buscar filmes, séries e canais."
                    q.trim().length < 2 -> "Digite pelo menos 2 letras ou toque no microfone."
                    else -> "Nada encontrado para “${q.trim()}”."
                },
            )
        } else {
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                if (itens.isNotEmpty()) {
                    item { Secao("No NX Connect") }
                    items(itens.size, contentType = { "item" }) { i ->
                        val it = itens[i]
                        Cartao(onClick = { abrirItem(vm, it) }, index = i) { LinhaItem(it) }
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
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (it.tipo == "channel") Capa(it.capa, 56.dp, 56.dp, logo = true) else Capa(it.capa)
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
        Vazio(if (carregando) "Carregando o que está em alta…" else "Nada para mostrar ainda. Abra o NX na TV e tente de novo.")
        return
    }
    // On Demand: Tudo ou uma categoria da TV (cada uma traz as próprias fileiras)
    val secoes by vm.vitrineSecoes.collectAsState()
    val cats = listOf("Tudo" to "", "Filmes" to "filmes", "Séries" to "series", "Animes" to "animes", "Doramas" to "doramas", "Novelas" to "novelas", "Kids" to "kids")
    var sel by remember { mutableStateOf(vm.vitrineCategoriaOd.value.also { vm.vitrineCategoriaOd.value = "" }) }
    LaunchedEffect(sel) { if (sel.isNotEmpty() && secoes[sel] == null) vm.vitrineCarregarSecao(sel) }
    val filtradas = if (sel.isEmpty()) filas else (secoes[sel] ?: emptyList())
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    LinhaChips {
        items(cats.size, contentType = { "item" }) { i ->
            val (nome, chave) = cats[i]
            ChipVitrine(nome, sel == chave) {
                sel = chave
            }
        }
    }
    if (sel.isNotEmpty() && filtradas.isEmpty()) {
        Vazio(if (carregando) "Carregando ${cats.first { it.second == sel }.first}…" else "Nada para mostrar nesta categoria ainda.")
        return@Column
    }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        continuar?.takeIf { sel.isEmpty() }?.let { c ->
            item {
                Cartao(onClick = { vm.saimoContinuar() }, index = 0) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Continuar assistindo", style = MaterialTheme.typography.labelMedium, color = TextoSuave)
                        Text(c.titulo, style = MaterialTheme.typography.titleSmall, color = Texto, maxLines = 2)
                        if (c.dur > 0) {
                            LinearProgressIndicator(
                                gapSize = 0.dp,
                                drawStopIndicator = {},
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
        items(filtradas.size, contentType = { "item" }) { fi ->
            val fila = filtradas[fi]
            StaggerIn(fi.coerceAtMost(4)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Secao(fila.titulo)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(fila.itens.size, contentType = { "item" }) { ii ->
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

// ------------------------------------------------------------ seções da home do Saimo

/** Home: fileira de títulos em andamento, com progresso. Some quando não há nada para retomar. */
@Composable
internal fun HomeContinuar(vm: AppViewModel) {
    val lista by vm.vitrineContinuarLista.collectAsState()
    if (lista.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Secao("Continuar assistindo")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(lista.size, contentType = { "item" }) { i -> CartaoContinuar(lista[i]) { vm.saimoRetomar(lista[i]) } }
        }
    }
}

/** Home: canais favoritos com o programa de agora, a barra andando e o selo AO VIVO nos jogos. */
@Composable
internal fun HomeAoVivo(vm: AppViewModel) {
    val favItens by vm.vitrineFavItens.collectAsState()
    val epg by vm.vitrineEpg.collectAsState()
    val jogos by vm.vitrineJogos.collectAsState()
    val canais = remember(favItens) { favItens.filter { it.tipo == "channel" }.take(10) }
    var agoraMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            agoraMs = System.currentTimeMillis()
        }
    }
    LaunchedEffect(canais, agoraMs / 60_000) {
        if (canais.isNotEmpty()) vm.vitrineCarregarEpg(canais.map { it.titulo })
    }
    if (canais.isEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Secao("Seus canais")
            Cartao(onClick = { vm.vitrineAba.value = 2 }, index = 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.StarBorder, null, tint = EstrelaOuro)
                    Text(
                        "Favorite canais na aba Ao vivo para vê-los aqui, com o programa de agora.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextoSuave,
                    )
                }
            }
        }
        return
    }
    val comJogo = remember(jogos, agoraMs / 60_000) {
        jogos.filter { aoVivoJogo(it, agoraMs) && it.canal.isNotBlank() }.map { chaveCanal(it.canal) }.toSet()
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Secao("Seus canais")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(canais.size, contentType = { "item" }) { i ->
                val c = canais[i]
                val e = epg[c.titulo]
                val atual = when {
                    e?.agora != null && agoraMs < e.agora.fim -> e.agora
                    e?.seguinte != null && agoraMs in e.seguinte.ini until e.seguinte.fim -> e.seguinte
                    else -> null
                }
                val interacao = remember { MutableInteractionSource() }
                val forma = RoundedCornerShape(18.dp)
                Box(
                    Modifier
                        .width(230.dp)
                        .pressScale(interacao, 0.97f)
                        .clip(forma)
                        .background(Superficie)
                        .border(1.dp, Stroke, forma)
                        .clickable(interactionSource = interacao, indication = null) { vm.saimoAbrirCanal(c.titulo) }
                        .padding(14.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Capa(c.capa, 36.dp, 36.dp, logo = true)
                            Text(c.titulo, style = MaterialTheme.typography.titleSmall, color = Texto, maxLines = 1, modifier = Modifier.weight(1f))
                            if (chaveCanal(c.titulo) in comJogo) {
                                Text(
                                    "AO VIVO", style = MaterialTheme.typography.labelSmall, color = Color.White,
                                    modifier = Modifier.background(Color(0xFFD62828), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(atual?.titulo ?: "Sem guia agora", style = MaterialTheme.typography.bodyMedium, color = if (atual != null) Texto else TextoSuave, maxLines = 1)
                        val prog = if (atual != null) ((agoraMs - atual.ini).toFloat() / (atual.fim - atual.ini).coerceAtLeast(1)).coerceIn(0f, 1f) else 0f
                        LinearProgressIndicator(
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                            progress = { prog },
                            modifier = Modifier.fillMaxWidth().height(3.dp),
                            color = Color.White,
                            trackColor = Color(0x1AFFFFFF),
                        )
                    }
                    PressGlow(interacao, Modifier.matchParentSize(), shape = forma)
                }
            }
        }
    }
}

/** Home: um cartão por categoria do On Demand, com mosaico de capas; toca e abre o On Demand nela. */
@Composable
internal fun HomeCategorias(vm: AppViewModel) {
    val capas by vm.vitrineCapasSecoes.collectAsState()
    val cats = listOf("Filmes" to "filmes", "Séries" to "series", "Animes" to "animes", "Doramas" to "doramas", "Novelas" to "novelas", "Kids" to "kids")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Secao("On Demand")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(cats.size, contentType = { "item" }) { i ->
                val (nome, chave) = cats[i]
                val urls = capas[chave].orEmpty()
                val interacao = remember { MutableInteractionSource() }
                val forma = RoundedCornerShape(16.dp)
                Box(
                    Modifier
                        .size(150.dp, 104.dp)
                        .pressScale(interacao, 0.97f)
                        .clip(forma)
                        .background(Superficie)
                        .border(1.dp, Stroke, forma)
                        .clickable(interactionSource = interacao, indication = null) { vm.abrirOnDemand(chave) },
                ) {
                    if (urls.isNotEmpty()) {
                        Row(Modifier.fillMaxSize()) {
                            urls.take(4).forEach { u ->
                                AsyncImage(model = u, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                            }
                        }
                    }
                    // degradê para o nome ficar legível por cima das capas
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(listOf(Color(0x33000000), Color(0xE60F131A))),
                        ),
                    )
                    Text(
                        nome, style = MaterialTheme.typography.titleSmall, color = Color.White,
                        modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
                    )
                    PressGlow(interacao, Modifier.matchParentSize(), shape = forma)
                }
            }
        }
    }
}

/** Home: o primeiro título "em alta" em destaque, com sinopse e botão para a ficha. */
@Composable
internal fun HomeDestaque(vm: AppViewModel, item: ItemVitrine) {
    val interacao = remember { MutableInteractionSource() }
    val forma = RoundedCornerShape(20.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .pressScale(interacao, 0.98f)
            .clip(forma)
            .background(Superficie)
            .border(1.dp, Stroke, forma)
            .clickable(interactionSource = interacao, indication = null) { vm.vitrineAbrirDetalhe(item) }
            .padding(14.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Capa(item.capa, 104.dp, 150.dp)
            Column(Modifier.weight(1f).height(150.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Destaque", style = MaterialTheme.typography.labelMedium, color = Mint)
                    Text(item.titulo, style = MaterialTheme.typography.titleMedium, color = Texto, maxLines = 2)
                    if (item.sinopse.isNotBlank()) Text(item.sinopse, style = MaterialTheme.typography.bodySmall, color = TextoSuave, maxLines = 4)
                }
                Text("Ver detalhes", style = MaterialTheme.typography.labelLarge, color = Texto)
            }
        }
        PressGlow(interacao, Modifier.matchParentSize(), shape = forma)
    }
}

/**
 * Destaques girando como na TV: até 6 títulos, troca sozinha a cada 9 s, dá para arrastar
 * de lado, e os traços embaixo mostram quantos são e qual está ativo.
 */
@Composable
internal fun HomeDestaques(vm: AppViewModel, itens: List<ItemVitrine>) {
    if (itens.size < 2) {
        itens.firstOrNull()?.let { HomeDestaque(vm, it) }
        return
    }
    val pager = androidx.compose.foundation.pager.rememberPagerState(pageCount = { itens.size })
    val arrastando by pager.interactionSource.collectIsDraggedAsState()
    // gira sozinho; ao arrastar ou tocar, reinicia a contagem dos 9 s
    LaunchedEffect(pager.currentPage, arrastando) {
        if (arrastando) return@LaunchedEffect
        delay(9_000)
        pager.animateScrollToPage((pager.currentPage + 1) % itens.size, animationSpec = tween(350, easing = EaseOut))
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        androidx.compose.foundation.pager.HorizontalPager(
            state = pager,
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth(),
        ) { i -> HomeDestaque(vm, itens[i]) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            itens.indices.forEach { i ->
                val ativo = i == pager.currentPage
                val largura by animateDpAsState(if (ativo) 22.dp else 7.dp, tween(200, easing = EaseOut), label = "ponto")
                val cor by animateColorAsState(if (ativo) Color.White else Color(0x44FFFFFF), tween(200, easing = EaseOut), label = "pontoCor")
                Box(Modifier.padding(horizontal = 3.dp).height(5.dp).width(largura).clip(RoundedCornerShape(3.dp)).background(cor))
            }
        }
    }
}

/** Capa com barra de progresso e "T1 E3 · faltam 20 min" para retomar. */
@Composable
internal fun CartaoContinuar(e: ItemEmAndamento, onClick: () -> Unit) {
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
                    gapSize = 0.dp,
                    drawStopIndicator = {},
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

@Composable
private fun AbaAoVivo(vm: AppViewModel) {
    val canais by vm.vitrineCanais.collectAsState()
    val categorias by vm.vitrineCategorias.collectAsState()
    val carregando by vm.vitrineCarregando.collectAsState()
    val favItens by vm.vitrineFavItens.collectAsState()
    val epg by vm.vitrineEpg.collectAsState()
    val guias by vm.vitrineGuia.collectAsState()
    val programas by vm.vitrineProgramas.collectAsState()
    val jogos by vm.vitrineJogos.collectAsState()
    var cat by remember { mutableStateOf("Favoritos") }
    var filtro by remember { mutableStateOf("") }
    var abertos by remember { mutableStateOf(setOf<String>()) }
    // relógio do cartão: a barra de progresso anda sem perguntar de novo à TV
    var agoraMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        vm.vitrineCarregarJogos()
        while (true) {
            delay(20_000)
            agoraMs = System.currentTimeMillis()
        }
    }
    val termo = filtro.trim().lowercase()
    val favNomes = remember(favItens) { favItens.filter { it.tipo == "channel" }.map { it.titulo }.toSet() }
    val lista = remember(canais, favItens, cat, termo) {
        val base = if (cat == "Favoritos") favItens.filter { it.tipo == "channel" }.map { CanalTv(it.titulo, it.capa, it.categoria) }
        else canais.filter { cat == "Todos" || it.categoria == cat }
        if (termo.length < 2) base else base.filter { it.nome.lowercase().contains(termo) }
    }
    // canais com jogo rolando agora (agenda da aba Jogos)
    val canaisComJogo = remember(jogos, agoraMs / 60_000) {
        jogos.filter { aoVivoJogo(it, agoraMs) && it.canal.isNotBlank() }.map { chaveCanal(it.canal) }.toSet()
    }
    LaunchedEffect(termo) { vm.vitrineBuscarPrograma(termo) }

    val estadoLista = rememberLazyListState()
    // pede o EPG só do que aparece na tela (e um pouco além), em lotes
    LaunchedEffect(lista, agoraMs / 60_000) {
        snapshotFlow {
            val v = estadoLista.layoutInfo.visibleItemsInfo
            if (v.isEmpty()) 0..11 else (v.first().index)..(v.last().index + 6)
        }.collect { faixa ->
            val nomes = faixa.mapNotNull { lista.getOrNull(it)?.nome }
            if (nomes.isNotEmpty()) vm.vitrineCarregarEpg(nomes)
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LinhaChips {
            item { ChipVitrine("Favoritos", cat == "Favoritos") { cat = "Favoritos" } }
            item { ChipVitrine("Todos", cat == "Todos") { cat = "Todos" } }
            items(categorias.size, contentType = { "item" }) { i ->
                val c = categorias[i]
                ChipVitrine(c.nome, cat == c.nome) { cat = c.nome }
            }
        }
        TextField(
            value = filtro,
            onValueChange = { filtro = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Canal ou programa", color = TextoSuave) },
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
        if (lista.isEmpty() && programas.isEmpty()) {
            Vazio(
                when {
                    termo.length >= 2 -> "Nenhum canal ou programa para “$filtro”."
                    cat == "Favoritos" -> "Nenhum canal favorito ainda. Toque na estrela de um canal (em Todos) e ele aparece aqui."
                    canais.isEmpty() -> if (carregando) "Carregando os canais da TV…" else "Nenhum canal por aqui. Abra o NX na TV e tente de novo."
                    else -> "Nenhum canal nesta categoria."
                },
            )
        } else {
            LazyColumn(Modifier.fillMaxSize(), state = estadoLista, verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(lista.size, key = { "canal-${cat}-${lista[it].nome}" }) { i ->
                    val c = lista[i]
                    CartaoCanal(
                        canal = c,
                        epg = epg[c.nome],
                        agoraMs = agoraMs,
                        aoVivoJogo = chaveCanal(c.nome) in canaisComJogo,
                        mostrarCategoria = cat == "Todos",
                        guia = guias[c.nome],
                        aberto = c.nome in abertos,
                        index = i,
                        favorito = c.nome in favNomes,
                        onFavoritar = { vm.vitrineMarcarFavoritoCanal(c, c.nome !in favNomes) },
                        onAbrir = { vm.saimoAbrirCanal(c.nome) },
                        onGuia = {
                            abertos = if (c.nome in abertos) abertos - c.nome else abertos + c.nome
                            if (c.nome in abertos) vm.vitrineCarregarGuia(c.nome)
                        },
                    )
                }
                if (programas.isNotEmpty()) {
                    item(key = "programas") { Secao("Na programação") }
                    items(programas.size, key = { "prog-${programas[it].canal}-${programas[it].ini}" }) { i ->
                        val p = programas[i]
                        Cartao(onClick = { vm.saimoAbrirCanal(p.canal) }, index = i) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Capa(p.logo, 44.dp, 44.dp, logo = true)
                                Column(Modifier.weight(1f)) {
                                    Text(p.titulo, style = MaterialTheme.typography.titleSmall, color = Texto, maxLines = 2)
                                    val agoraNoAr = agoraMs in p.ini until p.fim
                                    Text(
                                        "${p.canal} · " + if (agoraNoAr) "no ar até ${horaCurta(p.fim)}" else "${horaCurta(p.ini)}–${horaCurta(p.fim)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (agoraNoAr) Mint else TextoSuave,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun chaveCanal(nome: String) = nome.lowercase().filter { it.isLetterOrDigit() }

/** O programa que está no ar agora (ou o seguinte, se o atual já acabou e a TV ainda não mandou o novo). */
internal fun programaNoAr(epg: EpgCanal?, agoraMs: Long): ProgramaTv? = when {
    epg?.agora != null && agoraMs < epg.agora.fim -> epg.agora
    epg?.seguinte != null && agoraMs in epg.seguinte.ini until epg.seguinte.fim -> epg.seguinte
    else -> null
}

private val EstrelaOuro = Color(0xFFF5C518)

/** Estrela de favoritar: cheia e dourada quando já é favorito. */
@Composable
internal fun EstrelaFavorito(favorito: Boolean, onClick: () -> Unit) {
    CircleButton(sizeDp = 36.dp, onClick = onClick) {
        Icon(
            if (favorito) Icons.Filled.Star else Icons.Outlined.StarBorder,
            contentDescription = if (favorito) "Tirar dos favoritos" else "Favoritar",
            tint = if (favorito) EstrelaOuro else Texto,
        )
    }
}

internal fun horaCurta(ms: Long): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))

/**
 * Canal com o que passa agora (barra de progresso) e o que vem a seguir; a setinha abre o guia
 * do canal, e o selo vermelho marca jogo ao vivo. Tocar no cartão põe o canal na TV.
 */
@Composable
private fun CartaoCanal(
    canal: CanalTv,
    epg: EpgCanal?,
    agoraMs: Long,
    aoVivoJogo: Boolean,
    mostrarCategoria: Boolean,
    guia: List<ProgramaTv>?,
    aberto: Boolean,
    index: Int,
    favorito: Boolean,
    onFavoritar: () -> Unit,
    onAbrir: () -> Unit,
    onGuia: () -> Unit,
) {
    // o programa que já acabou cede o lugar ao seguinte até a TV mandar o guia novo
    val atual = when {
        epg?.agora != null && agoraMs < epg.agora.fim -> epg.agora
        epg?.seguinte != null && agoraMs in epg.seguinte.ini until epg.seguinte.fim -> epg.seguinte
        else -> null
    }
    val proximo = if (atual != null && atual === epg?.agora) epg.seguinte else null
    Cartao(onClick = onAbrir, index = index) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Capa(canal.logo, 48.dp, 48.dp, logo = true)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(canal.nome, style = MaterialTheme.typography.titleSmall, color = Texto, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                        if (aoVivoJogo) {
                            Text(
                                "AO VIVO", style = MaterialTheme.typography.labelSmall, color = Color.White,
                                modifier = Modifier.background(Color(0xFFD62828), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (atual != null) {
                        Text(atual.titulo, style = MaterialTheme.typography.bodyMedium, color = Texto, maxLines = 1)
                    } else if (mostrarCategoria && canal.categoria.isNotBlank()) {
                        Text(canal.categoria, style = MaterialTheme.typography.bodySmall, color = TextoSuave, maxLines = 1)
                    }
                }
                EstrelaFavorito(favorito, onFavoritar)
                val giro by animateFloatAsState(if (aberto) 180f else 0f, tween(200, easing = EaseOut), label = "giroGuia")
                CircleButton(sizeDp = 36.dp, onClick = onGuia) {
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription = if (aberto) "Fechar guia" else "Ver guia do canal",
                        tint = Texto,
                        modifier = Modifier.graphicsLayer { rotationZ = giro },
                    )
                }
            }
            if (atual != null) {
                val p by animateFloatAsState(((agoraMs - atual.ini).toFloat() / (atual.fim - atual.ini).coerceAtLeast(1)).coerceIn(0f, 1f), tween(400, easing = EaseOut), label = "progCanal")
                LinearProgressIndicator(
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                    progress = { p },
                    modifier = Modifier.fillMaxWidth().height(3.dp),
                    color = Color.White,
                    trackColor = Color(0x1AFFFFFF),
                )
                if (proximo != null) {
                    Text("A seguir · ${horaCurta(proximo.ini)} ${proximo.titulo}", style = MaterialTheme.typography.bodySmall, color = TextoSuave, maxLines = 1)
                }
            }
            AnimatedVisibility(
                visible = aberto,
                enter = expandVertically(tween(220, easing = EaseOut)) + fadeIn(tween(180, easing = EaseOut)),
                exit = shrinkVertically(tween(150, easing = EaseOut)) + fadeOut(tween(120, easing = EaseOut)),
            ) {
                Column(Modifier.fillMaxWidth().padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    when {
                        guia == null -> Text("Carregando o guia…", style = MaterialTheme.typography.bodySmall, color = TextoSuave)
                        guia.isEmpty() -> Text("Este canal não tem guia de programação.", style = MaterialTheme.typography.bodySmall, color = TextoSuave)
                        else -> guia.forEach { g ->
                            val noAr = agoraMs in g.ini until g.fim
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(horaCurta(g.ini), style = MaterialTheme.typography.labelMedium, color = if (noAr) Mint else TextoSuave, modifier = Modifier.width(44.dp))
                                Text(g.titulo, style = MaterialTheme.typography.bodySmall, color = if (noAr) Texto else TextoSuave, maxLines = 2, modifier = Modifier.weight(1f))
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
        items(canais.size, contentType = { "item" }) { i ->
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
                    gapSize = 0.dp,
                    drawStopIndicator = {},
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
            LinhaChips {
                item { ChipVitrine("Todos", esporte == null) { esporte = null; campeonato = null } }
                items(esportes) { (nome, n) ->
                    ChipVitrine("$nome · $n", esporte == nome) { esporte = nome; campeonato = null }
                }
            }
        }
        if (esporte != null && campeonatos.size > 1) {
            LinhaChips {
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
                Text(j.liga.trim().trimEnd('-', ' '), style = MaterialTheme.typography.labelMedium, color = TextoSuave, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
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
        Vazio("Nada por aqui ainda. Favorite algo no NX ou comece um filme.")
        return
    }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        if (emAndamento.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Secao("Continuar assistindo")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(emAndamento.size, contentType = { "item" }) { i ->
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
                                gapSize = 0.dp,
                                drawStopIndicator = {},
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
            // organizados como na TV: Canais, Filmes, Séries, Animes, Doramas, Novelas, Kids
            val ordem = listOf("canais", "filmes", "series", "animes", "doramas", "novelas", "kids")
            val nomes = mapOf(
                "canais" to "Canais", "filmes" to "Filmes", "series" to "Séries", "animes" to "Animes",
                "doramas" to "Doramas", "novelas" to "Novelas", "kids" to "Kids",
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
            items(favoritos.size, contentType = { "item" }) { i ->
                val nome = favoritos[i]
                Cartao(onClick = { vm.vitrineAbrirDetalhe(ItemVitrine(nome, "series", 0, "", "", "")) }, index = i + 1) {
                    Text(nome, style = MaterialTheme.typography.bodyLarge, color = Texto, maxLines = 2, modifier = Modifier.padding(vertical = 4.dp))
                }
            }
        }
    }
}
