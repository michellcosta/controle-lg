package com.michelloliveira.controlelg.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.michelloliveira.controlelg.AppViewModel
import com.michelloliveira.controlelg.CanalTv
import com.michelloliveira.controlelg.EpgCanal
import com.michelloliveira.controlelg.ProgramaTv
import androidx.compose.runtime.LaunchedEffect
import com.michelloliveira.controlelg.ui.components.CircleButton
import com.michelloliveira.controlelg.ui.components.PillButton
import com.michelloliveira.controlelg.ui.components.PressGlow
import com.michelloliveira.controlelg.ui.components.StaggerIn
import com.michelloliveira.controlelg.ui.components.pressScale
import com.michelloliveira.controlelg.EpisodioTv
import com.michelloliveira.controlelg.ui.theme.EaseOut
import com.michelloliveira.controlelg.ui.theme.Stroke
import com.michelloliveira.controlelg.ui.theme.buttonGradient
import org.json.JSONObject

private val Texto = Color(0xFFE6EAF0)
private val TextoSuave = Color(0xFF9AA3AE)
private val Mint = Color(0xFF7DFFB3)
private val Ambar = Color(0xFFF5C518)

/**
 * Rolar o conteúdo não arrasta mais o card: a sobra do gesto (no topo ou no fim da lista)
 * é consumida aqui, antes de chegar ao ModalBottomSheet. O card ainda fecha pela alça,
 * tocando fora ou pelo voltar.
 */
@Composable
internal fun Modifier.semPuxarSheet(): Modifier {
    val engole = rememberDraggableState { }
    return this
        .nestedScroll(remember {
            object : NestedScrollConnection {
                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                    Offset(0f, available.y)

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
                    Velocity(0f, available.y)
            }
        })
        // arrasto em área que não rola (chips, espaços) também não leva o card junto
        .draggable(engole, Orientation.Vertical)
}

/** Números sem "tremer" quando mudam (tabular). */
private val Tabular = TextStyle(fontFeatureSettings = "tnum")

/**
 * Controle do Saimo TV. Mostra só o que serve para o que está na TV:
 * filme/série (play, ±10 s, episódios, barra) ou canal ao vivo (canais, fonte).
 * Feito com os mesmos componentes do controle: degradê + borda de luz + press scale.
 */
@Composable
fun SaimoSheetContent(vm: AppViewModel) {
    val aba by vm.vitrineAba.collectAsState()
    val detalhe by vm.vitrineDetalhe.collectAsState()
    val temSaimo = rememberTemSaimo(vm)
    // um card só: a home do card e as telas (buscar, ao vivo, jogos, lista, ficha) trocam aqui dentro
    val tela = when {
        detalhe != null -> 100
        !temSaimo -> 1
        else -> aba
    }
    val deslocamento = with(androidx.compose.ui.platform.LocalDensity.current) { 16.dp.roundToPx() }
    AnimatedContent(
        modifier = if (LocalCardCheio.current) Modifier.fillMaxHeight() else Modifier,
        targetState = tela,
        transitionSpec = {
            // direção conta: ficha sobe de baixo; ir adiante entra pela direita; voltar para a home, pela esquerda.
            // Deslocamentos curtos (16 dp) + fade rápido: a troca é sentida, não vista.
            val de = initialState
            val para = targetState
            val entra = tween<Float>(180, delayMillis = 60, easing = EaseOut)
            val sai = tween<Float>(110, easing = EaseOut)
            val mov = tween<androidx.compose.ui.unit.IntOffset>(240, easing = EaseOut)
            val movSai = tween<androidx.compose.ui.unit.IntOffset>(180, easing = EaseOut)
            when {
                para == 100 -> (fadeIn(entra) + androidx.compose.animation.slideInVertically(mov) { 2 * deslocamento }) togetherWith fadeOut(sai)
                de == 100 -> fadeIn(entra) togetherWith (fadeOut(sai) + androidx.compose.animation.slideOutVertically(movSai) { 2 * deslocamento })
                para == 0 -> (fadeIn(entra) + androidx.compose.animation.slideInHorizontally(mov) { -deslocamento }) togetherWith
                    (fadeOut(sai) + androidx.compose.animation.slideOutHorizontally(movSai) { deslocamento })
                else -> (fadeIn(entra) + androidx.compose.animation.slideInHorizontally(mov) { deslocamento }) togetherWith
                    (fadeOut(sai) + androidx.compose.animation.slideOutHorizontally(movSai) { -deslocamento })
            }.using(SizeTransform(clip = true) { _, _ -> tween(220, easing = EaseOut) })
        },
        label = "telaCard",
    ) { t ->
        if (t == 0) SaimoHome(vm) else VitrineContent(vm)
    }
}

@Composable
private fun SaimoHome(vm: AppViewModel) {
    val ligada by vm.ponteConectada.collectAsState()
    val estado by vm.saimoEstado.collectAsState()
    val erro by vm.saimoError.collectAsState()
    val tocando = estado?.optJSONObject("tocando")
    var painel by remember { mutableStateOf<String?>(null) }
    // voltar fecha primeiro o painel de episódios/faixas
    androidx.activity.compose.BackHandler(enabled = painel != null) { painel = null }

    // O topo (título) fica parado: puxar por ali desce o card. O corpo só rola, nunca arrasta o card.
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
    if (painel == null) StaggerIn(0) { Cabecalho(ligada) }
    if (painel == null) {
        // busca fixa no topo: não rola junto com o resto
        PillButton(
            onClick = { vm.abrirCatalogoNaAba(1) },
            modifier = Modifier.fillMaxWidth(),
            heightDp = 52.dp,
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Filled.Search, null, tint = TextoSuave, modifier = Modifier.size(22.dp))
                Text("Buscar filmes, séries e canais", style = MaterialTheme.typography.bodyLarge, color = TextoSuave)
            }
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .semPuxarSheet()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        if (painel == "episodios") {
            PainelEpisodios(vm) { painel = null }
            return@Column
        }
        if (painel == "faixas") {
            PainelFaixas(vm) { painel = null }
            return@Column
        }
        // canal ao vivo na TV: mostra o programa de agora (EPG) e deixa favoritar
        val canalVivo = tocando?.takeIf { it.optBoolean("aoVivo") }?.optString("titulo").orEmpty()
        val epgMapa by vm.vitrineEpg.collectAsState()
        val favItens by vm.vitrineFavItens.collectAsState()
        val guiaMapa by vm.vitrineGuia.collectAsState()
        val emAndamento by vm.vitrineContinuarLista.collectAsState()
        val continuarUm by vm.vitrineContinuar.collectAsState()
        var agoraMs by remember { mutableStateOf(System.currentTimeMillis()) }
        LaunchedEffect(Unit) {
            vm.vitrineCarregarLista()
            while (true) {
                kotlinx.coroutines.delay(20_000)
                agoraMs = System.currentTimeMillis()
            }
        }
        LaunchedEffect(canalVivo, agoraMs / 60_000) {
            if (canalVivo.isNotBlank()) vm.vitrineCarregarEpg(listOf(canalVivo))
        }
        val canalFav = canalVivo.isNotBlank() && favItens.any { it.tipo == "channel" && it.titulo == canalVivo }
        // rádio tocando: o cartão da rádio (abaixo) já diz o que toca; não mostra "Nada tocando no NX"
        val radioNoAr = estado?.optJSONObject("radio") != null
        if (!(tocando == null && radioNoAr)) StaggerIn(1) {
            AgoraTocando(
                tocando, ligada,
                epg = epgMapa[canalVivo], agoraMs = agoraMs,
                favorito = canalFav,
                guia = guiaMapa[canalVivo],
                continuarTitulo = emAndamento.firstOrNull()?.item?.titulo ?: continuarUm?.titulo,
                onContinuar = {
                    val e = emAndamento.firstOrNull()
                    if (e != null) vm.saimoRetomar(e) else vm.saimoContinuar()
                },
                onAbrirGuia = { if (canalVivo.isNotBlank()) vm.vitrineCarregarGuia(canalVivo) },
                onFavoritar = {
                    vm.vitrineMarcarFavoritoCanal(
                        CanalTv(canalVivo, tocando?.optString("logo").orEmpty(), tocando?.optString("categoria").orEmpty()),
                        !canalFav,
                    )
                },
            )
        }

        if (tocando != null) {
            StaggerIn(2) {
                if (tocando.optBoolean("aoVivo")) ControlesAoVivo(vm) else ControlesFilme(vm, tocando) { painel = it }
            }
            StaggerIn(2) { ControlesVolume(vm) }
        }
        val radioTocando = estado?.optJSONObject("radio")
        if (radioTocando != null) {
            StaggerIn(2) { CartaoRadioTocando(vm, radioTocando) }
            StaggerIn(2) { ControlesVolume(vm) }
        }

        // atalhos compactos (Início e Continuar viraram a própria home e a fileira abaixo)
        StaggerIn(3) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                destinos.filter { it.secao in listOf("aovivo", "jogos", "ondemand", "favoritos", "radios") }.forEach { d ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        CircleButton(sizeDp = 54.dp, onClick = { vm.saimoDestino(d) }) {
                            Icon(d.icone, contentDescription = d.rotulo, tint = Texto, modifier = Modifier.size(22.dp))
                        }
                        Text(d.rotulo, style = MaterialTheme.typography.labelSmall, color = TextoSuave, maxLines = 1)
                    }
                }
            }
        }

        val filas by vm.vitrineFilas.collectAsState()
        androidx.compose.runtime.LaunchedEffect(ligada) {
            if (ligada) {
                vm.vitrineCarregarDescobrir()
                vm.vitrineCarregarLista()
                vm.vitrineCarregarJogos()
                vm.vitrineCarregarCapasSecoes()
            }
        }
        StaggerIn(4) { HomeContinuar(vm) }
        StaggerIn(5) { HomeAoVivo(vm) }
        StaggerIn(6) { HomeCategorias(vm) }
        // mesmos destaques da TV: a fileira "Em alta" (ou a primeira com capas), até 6 títulos
        val fila = filas.firstOrNull { it.titulo.contains("alta", ignoreCase = true) && it.itens.count { i -> i.capa.isNotBlank() } >= 2 }
            ?: filas.firstOrNull { f -> f.itens.any { it.capa.isNotBlank() } }
        val destaques = fila?.itens?.filter { it.capa.isNotBlank() }?.take(6).orEmpty()
        if (destaques.isNotEmpty()) StaggerIn(7) { HomeDestaques(vm, destaques) }
        if (filas.isNotEmpty()) {
            StaggerIn(8) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    filas.take(6).forEach { fila ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Secao(fila.titulo)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(fila.itens) { item ->
                                    PosterCard(item) {
                                        vm.vitrineAbrirDetalhe(item)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        erro?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
    }
}

// ----------------------------------------------------------------- partes

@Composable
private fun Rotulo(texto: String) {
    Text(texto, style = MaterialTheme.typography.labelMedium, color = TextoSuave)
}

@Composable
private fun Cabecalho(ligada: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("NX Connect", style = MaterialTheme.typography.titleLarge, color = Texto)
        val cor by androidx.compose.animation.animateColorAsState(
            if (ligada) Mint else Ambar,
            tween(200, easing = EaseOut),
            label = "status",
        )
        Box(Modifier.size(8.dp).background(cor, CircleShape))
        Text(
            if (ligada) "conectado" else "conectando…",
            style = MaterialTheme.typography.labelMedium,
            color = TextoSuave,
        )
    }
}

/** Cartão com o que está na TV: título, detalhe e barra. */
@Composable
private fun AgoraTocando(
    t: JSONObject?,
    ligada: Boolean,
    epg: EpgCanal? = null,
    agoraMs: Long = 0L,
    favorito: Boolean = false,
    onFavoritar: () -> Unit = {},
    guia: List<ProgramaTv>? = null,
    onAbrirGuia: () -> Unit = {},
    continuarTitulo: String? = null,
    onContinuar: () -> Unit = {},
) {
    val shape = RoundedCornerShape(22.dp)
    var aberto by remember { mutableStateOf(false) }
    var programasAbertos by remember { mutableStateOf(setOf<Long>()) }
    val temEpg = t?.optBoolean("aoVivo") == true && programaNoAr(epg, agoraMs) != null
    // trocou de canal: recolhe
    LaunchedEffect(t?.optString("titulo")) { aberto = false; programasAbertos = emptySet() }
    // filme/série: a capa vira o fundo do cartão, escurecida para o texto continuar legível
    val capaFundo = t?.takeIf { !it.optBoolean("aoVivo") }?.optString("logo").orEmpty()
    val ctxCapa = androidx.compose.ui.platform.LocalContext.current
    val capaPainter = coil.compose.rememberAsyncImagePainter(
        model = coil.request.ImageRequest.Builder(ctxCapa)
            .data(capaFundo.ifBlank { null })
            .size(coil.size.Size(600, 900))
            .crossfade(400)
            .build(),
    )
    val capaAlpha = 0.9f
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(buttonGradient())
            .border(1.dp, Stroke, shape)
            .then(
                if (temEpg) Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { aberto = !aberto; if (aberto) onAbrirGuia() } else Modifier,
            ),
    ) {
    if (capaFundo.isNotBlank()) {
        // capa só no lado direito, na altura do cartão; some em degradê para a esquerda (onde fica o texto).
        // sizeToIntrinsics = false: a imagem nunca muda a altura do cartão.
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .matchParentSize()
                .alpha(capaAlpha),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(0.5f)
                    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                    .paint(capaPainter, sizeToIntrinsics = false, contentScale = ContentScale.Crop, alignment = Alignment.Center)
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            Brush.horizontalGradient(0f to Color.Transparent, 0.65f to Color(0x99000000), 1f to Color.Black),
                            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                        )
                    },
            )
        }
    }
    Column(
        Modifier.fillMaxWidth().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (t == null) {
            Text(
                if (ligada) "Nada tocando no NX" else "Procurando o NX na TV…",
                style = MaterialTheme.typography.titleMedium,
                color = Texto,
            )
            Text(
                if (ligada) "Escolha um destino abaixo ou busque um título." else "Abra o NX na TV se não conectar.",
                style = MaterialTheme.typography.bodySmall,
                color = TextoSuave,
            )
            if (ligada && continuarTitulo != null) {
                Spacer(Modifier.height(6.dp))
                PillButton(onClick = onContinuar, modifier = Modifier.fillMaxWidth(), heightDp = 48.dp) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Filled.PlayArrow, null, tint = Mint, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Continuar: $continuarTitulo", style = MaterialTheme.typography.labelLarge, color = Texto, maxLines = 1)
                    }
                }
            }
            return@Column
        }
        val serie = t.optString("serie")
        val titulo = serie.ifEmpty { t.optString("titulo") }
        val vivo = t.optBoolean("aoVivo")
        // altura fixa: sem a etiqueta a linha tinha altura 0, e o "PAUSADO" empurrava tudo para baixo
        Row(
            Modifier.height(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (vivo) Etiqueta("AO VIVO", Mint)
            else if (t.optBoolean("pausado")) Etiqueta("PAUSADO", Ambar)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium, color = Texto, maxLines = 2, modifier = Modifier.weight(1f))
            if (vivo && titulo.isNotBlank()) EstrelaFavorito(favorito, onFavoritar)
        }
        val sub = when {
            vivo -> t.optString("categoria").takeIf { it.isNotBlank() }
            serie.isNotEmpty() -> t.optString("episodio").takeIf { it.isNotBlank() }
            else -> null
        }
        if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = TextoSuave, maxLines = 1)
        // EPG do canal ao vivo: programa de agora, horário, progresso e o seguinte
        val noAr = if (vivo) programaNoAr(epg, agoraMs) else null
        if (noAr != null) {
            Spacer(Modifier.height(4.dp))
            Text(noAr.titulo, style = MaterialTheme.typography.bodyMedium, color = Texto, maxLines = 2)
            Text(
                "${horaCurta(noAr.ini)}–${horaCurta(noAr.fim)}",
                style = MaterialTheme.typography.labelMedium,
                color = TextoSuave,
            )
            val p = ((agoraMs - noAr.ini).toFloat() / (noAr.fim - noAr.ini).coerceAtLeast(1)).coerceIn(0f, 1f)
            androidx.compose.material3.LinearProgressIndicator(
                gapSize = 0.dp,
                drawStopIndicator = {},
                progress = { p },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = Color.White,
                trackColor = Color(0x1AFFFFFF),
            )
            val seguinte = if (noAr === epg?.agora) epg.seguinte else null
            if (seguinte != null) {
                Text(
                    "A seguir · ${horaCurta(seguinte.ini)} ${seguinte.titulo}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextoSuave,
                    maxLines = 1,
                )
            }
            // programação do resto do dia: abre ao tocar no cartão
            val giro by animateFloatAsState(if (aberto) 180f else 0f, tween(200, easing = EaseOut), label = "giro")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Icon(
                    Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (aberto) "Recolher programação" else "Ver programação",
                    tint = TextoSuave,
                    modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = giro },
                )
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = aberto,
                enter = androidx.compose.animation.expandVertically(tween(220, easing = EaseOut)) + fadeIn(tween(220)),
                exit = androidx.compose.animation.shrinkVertically(tween(180, easing = EaseOut)) + fadeOut(tween(120)),
            ) {
                val proximos = remember(guia, noAr, agoraMs / 60_000) {
                    (guia ?: emptyList()).filter { it.fim > agoraMs && it.ini >= noAr.fim - 1000 }.sortedBy { it.ini }.take(16)
                }
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (guia == null) {
                        Text("Carregando programação…", style = MaterialTheme.typography.bodySmall, color = TextoSuave)
                    } else if (proximos.isEmpty()) {
                        Text("Sem mais programas na grade.", style = MaterialTheme.typography.bodySmall, color = TextoSuave)
                    } else {
                        proximos.forEach { p ->
                            val aberta = p.ini in programasAbertos
                            Column(
                                Modifier.fillMaxWidth().clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) { programasAbertos = if (aberta) programasAbertos - p.ini else programasAbertos + p.ini },
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(horaCurta(p.ini), style = MaterialTheme.typography.labelMedium, color = Mint)
                                    Text(p.titulo, style = MaterialTheme.typography.bodySmall, color = Texto, maxLines = if (aberta) 4 else 2, modifier = Modifier.weight(1f))
                                }
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = aberta,
                                    enter = androidx.compose.animation.expandVertically(tween(180, easing = EaseOut)) + fadeIn(tween(180)),
                                    exit = androidx.compose.animation.shrinkVertically(tween(150, easing = EaseOut)) + fadeOut(tween(100)),
                                ) {
                                    Text(
                                        "${horaCurta(p.ini)}–${horaCurta(p.fim)}" + (p.desc.takeIf { it.isNotBlank() }?.let { "\n$it" } ?: "\nSem descrição na grade."),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextoSuave,
                                        modifier = Modifier.padding(start = 46.dp),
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
}

@Composable
private fun Etiqueta(texto: String, cor: Color) {
    Text(
        texto,
        modifier = Modifier
            .background(cor.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.6.sp),
        color = cor,
    )
}

/** Filme / série: barra que o dedo arrasta + transporte. */
@Composable
private fun ControlesFilme(vm: AppViewModel, t: JSONObject, onPainel: (String) -> Unit) {
    val dur = t.optInt("dur")
    val pos = t.optInt("pos")
    val pausado = t.optBoolean("pausado")
    val ehSerie = t.optString("serie").isNotEmpty()
    var arrastando by remember { mutableStateOf(false) }
    var valor by remember { mutableFloatStateOf(0f) }
    val real = if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f
    // constante, sem aceleração: movimento contínuo de barra de progresso
    val suave by animateFloatAsState(real, tween(900, easing = androidx.compose.animation.core.LinearEasing), label = "barra")
    val mostrado = if (arrastando) valor else suave

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column {
            Slider(
                value = mostrado,
                onValueChange = { arrastando = true; valor = it },
                onValueChangeFinished = {
                    arrastando = false
                    vm.saimoIrPara((valor * 100).toInt())
                },
                enabled = dur > 0,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color(0x26FFFFFF),
                    disabledThumbColor = Color(0x33FFFFFF),
                    disabledActiveTrackColor = Color(0x33FFFFFF),
                    disabledInactiveTrackColor = Color(0x14FFFFFF),
                ),
            )
            FaixaMarcas(t.optJSONArray("marcas"), dur)
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                val atual = if (arrastando) (valor * dur).toInt() else pos
                Text(mmss(atual), style = Tabular.merge(MaterialTheme.typography.labelMedium), color = TextoSuave)
                Text("-" + mmss((dur - atual).coerceAtLeast(0)), style = Tabular.merge(MaterialTheme.typography.labelMedium), color = TextoSuave)
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BotaoIcone(Icons.Filled.SkipPrevious, "Episódio anterior", 48.dp, habilitado = ehSerie) { vm.saimoEpisodioAnterior() }
            BotaoIcone(Icons.Filled.Replay10, "Voltar 10 segundos", 56.dp) { vm.saimoPular(-10) }
            BotaoPrincipal(pausado) { vm.saimoPlayPausa() }
            BotaoIcone(Icons.Filled.Forward10, "Avançar 10 segundos", 56.dp) { vm.saimoPular(10) }
            BotaoIcone(Icons.Filled.SkipNext, "Próximo episódio", 48.dp, habilitado = ehSerie) { vm.saimoProximoEpisodio() }
        }
        // O botão fica sempre no lugar (apagado fora da abertura): aparecer de repente empurraria a tela.
        val pular = t.optString("pular")
        if (ehSerie || pular.isNotEmpty()) {
            val ativo = pular.isNotEmpty()
            val brilho by animateFloatAsState(if (ativo) 1f else 0.35f, tween(150, easing = EaseOut), label = "pularAlpha")
            Box(Modifier.alpha(brilho).semantics { contentDescription = if (ativo) pular else "Pular abertura indisponível" }) {
                PillButton(
                    onClick = { if (ativo) vm.saimoPularAbertura() },
                    modifier = Modifier.fillMaxWidth(),
                    heightDp = 52.dp,
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Filled.SkipNext, null, tint = if (ativo) Mint else TextoSuave, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (ativo) pular else "Pular abertura",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (ativo) Texto else TextoSuave,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (ehSerie) AtalhoPainel(Icons.Filled.FormatListNumbered, "Episódios", Modifier.weight(1f)) { onPainel("episodios") }
            AtalhoPainel(Icons.Filled.Subtitles, "Áudio e legenda", Modifier.weight(1f)) { onPainel("faixas") }
        }
    }
}

/**
 * Faixa fina sob a barra com os trechos que dá para pular: abertura, recapitulação e prévia em
 * verde, créditos em âmbar. Usa a mesma largura útil da barra (o botão do Slider tem 10 dp de folga).
 */
@Composable
private fun FaixaMarcas(marcas: org.json.JSONArray?, dur: Int) {
    if (marcas == null || marcas.length() == 0 || dur <= 0) return
    Canvas(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .height(6.dp)
            .semantics { contentDescription = "Trechos que podem ser pulados" },
    ) {
        drawRoundRect(Color(0x14FFFFFF), cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
        for (k in 0 until marcas.length()) {
            val m = marcas.optJSONObject(k) ?: continue
            val ini = m.optInt("i").coerceIn(0, dur)
            val fim = (if (m.optInt("f", -1) < 0) dur else m.optInt("f")).coerceIn(ini, dur)
            if (fim <= ini) continue
            val cor = if (m.optString("t") == "creditos") Ambar else Mint
            val x = size.width * ini / dur
            val w = (size.width * (fim - ini) / dur).coerceAtLeast(4.dp.toPx())
            drawRoundRect(
                cor.copy(alpha = 0.85f),
                topLeft = androidx.compose.ui.geometry.Offset(x, 0f),
                size = androidx.compose.ui.geometry.Size(w, size.height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
            )
        }
    }
}

/** Volume da TV sem sair da home do NX: segurar repete; o mudo mostra o estado. */
@Composable
private fun ControlesVolume(vm: AppViewModel) {
    val vol by vm.tv.volume.collectAsState()
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Top,
    ) {
        BotaoVolume(Icons.Filled.VolumeDown, "Diminuir volume", "Volume −", repetir = true) { vm.volumeDown() }
        BotaoVolume(
            // sempre o alto-falante cortado (igual ao controle principal); âmbar quando está mudo
            Icons.Filled.VolumeOff,
            if (vol.muted) "Tirar do mudo" else "Mudo",
            if (vol.muted) "Sem som" else "Mudo · ${vol.volume}",
            tint = if (vol.muted) Ambar else Texto,
        ) { vm.toggleMute() }
        BotaoVolume(Icons.Filled.VolumeUp, "Aumentar volume", "Volume +", repetir = true) { vm.volumeUp() }
    }
}

/** Botão de volume: toca uma vez e, segurando, repete a cada 120 ms depois de 400 ms. */
@Composable
private fun BotaoVolume(
    icone: ImageVector,
    descricao: String,
    rotulo: String,
    tint: Color = Texto,
    repetir: Boolean = false,
    onClick: () -> Unit,
) {
    val agir by androidx.compose.runtime.rememberUpdatedState(onClick)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier
                .semantics { contentDescription = descricao }
                .then(
                    if (repetir) Modifier.pointerInput(Unit) {
                        coroutineScope {
                            awaitEachGesture {
                                awaitFirstDown(pass = PointerEventPass.Initial)
                                val repete = launch {
                                    delay(400)
                                    while (true) { agir(); delay(120) }
                                }
                                // observa sem consumir: o toque simples continua no CircleButton
                                do {
                                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                                } while (ev.changes.any { it.pressed })
                                repete.cancel()
                            }
                        }
                    } else Modifier,
                ),
        ) {
            CircleButton(sizeDp = 56.dp, onClick = onClick) {
                Icon(icone, null, tint = tint, modifier = Modifier.size(28.dp))
            }
        }
        Text(rotulo, style = MaterialTheme.typography.labelSmall, color = if (tint == Texto) TextoSuave else tint, textAlign = TextAlign.Center)
    }
}

/** Canal ao vivo: sobe/desce de canal, troca de fonte, favorito. */
@Composable
private fun ControlesAoVivo(vm: AppViewModel) {
    // a TV manda qual fonte está tocando: o botão mostra "Fonte 2/3" (só quando há mais de uma)
    val estado by vm.saimoEstado.collectAsState()
    val tocando = estado?.optJSONObject("tocando")
    val fonte = tocando?.optInt("fonte") ?: 0
    val fontes = tocando?.optInt("fontes") ?: 0
    val rotuloFonte = if (fontes > 1 && fonte > 0) "Fonte $fonte/$fontes" else "Fonte"
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Top,
    ) {
        BotaoRotulado(Icons.Filled.KeyboardArrowDown, "Canal anterior", "Canal −", 64.dp) { vm.saimoCanalAnterior() }
        BotaoRotulado(Icons.Filled.Autorenew, "Trocar de fonte", rotuloFonte, 64.dp) { vm.saimoProximaFonte() }
        BotaoRotulado(Icons.Filled.KeyboardArrowUp, "Próximo canal", "Canal +", 64.dp) { vm.saimoCanalProximo() }
    }
}

@Composable
private fun BotaoIcone(
    icone: ImageVector,
    descricao: String,
    tamanho: androidx.compose.ui.unit.Dp,
    habilitado: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .semantics { contentDescription = descricao }
            .alpha(if (habilitado) 1f else 0.35f),
    ) {
        CircleButton(sizeDp = tamanho, onClick = { if (habilitado) onClick() }) {
            Icon(icone, null, tint = Texto, modifier = Modifier.size(tamanho * 0.48f))
        }
    }
}

/** Play/pause grande: o ícone troca com fade + escala curtinha (150 ms). */
@Composable
private fun BotaoPrincipal(pausado: Boolean, onClick: () -> Unit) {
    Box(Modifier.semantics { contentDescription = if (pausado) "Continuar" else "Pausar" }) {
        CircleButton(sizeDp = 76.dp, onClick = onClick, pressedScale = 0.92f) {
            AnimatedContent(
                targetState = pausado,
                transitionSpec = {
                    (fadeIn(tween(150, easing = EaseOut)) + scaleIn(tween(150, easing = EaseOut), initialScale = 0.85f)) togetherWith
                        (fadeOut(tween(100)) + scaleOut(tween(100), targetScale = 0.85f))
                },
                label = "playPausa",
            ) { p ->
                Icon(
                    if (p) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                    contentDescription = null,
                    tint = Texto,
                    modifier = Modifier.size(38.dp),
                )
            }
        }
    }
}

@Composable
private fun BotaoRotulado(
    icone: ImageVector,
    descricao: String,
    rotulo: String,
    tamanho: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.semantics { contentDescription = descricao }) {
            CircleButton(sizeDp = tamanho, onClick = onClick) {
                Icon(icone, null, tint = Texto, modifier = Modifier.size(tamanho * 0.5f))
            }
        }
        Text(rotulo, style = MaterialTheme.typography.labelSmall, color = TextoSuave, textAlign = TextAlign.Center)
    }
}


// ------------------------------------------------- episódios, áudio e legenda

@Composable
private fun AtalhoPainel(icone: ImageVector, rotulo: String, modifier: Modifier, onClick: () -> Unit) {
    PillButton(onClick = onClick, modifier = modifier, heightDp = 48.dp) {
        Row(
            Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icone, null, tint = Texto, modifier = Modifier.size(20.dp))
            Text(rotulo, style = MaterialTheme.typography.labelLarge, color = Texto, maxLines = 1)
        }
    }
}

/** Cabeçalho dos painéis: voltar + título, no mesmo botão redondo do resto. */
@Composable
private fun CabecalhoPainel(titulo: String, sub: String? = null, onVoltar: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.semantics { contentDescription = "Voltar" }) {
            CircleButton(sizeDp = 44.dp, onClick = onVoltar) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Texto, modifier = Modifier.size(22.dp))
            }
        }
        Column {
            Text(titulo, style = MaterialTheme.typography.titleLarge, color = Texto, maxLines = 1)
            if (!sub.isNullOrBlank()) Text(sub, style = MaterialTheme.typography.labelMedium, color = TextoSuave, maxLines = 1)
        }
    }
}

/** Pílula pequena de seleção (temporadas): ativa fica mais clara, igual às abas da vitrine. */
@Composable
private fun Selo(texto: String, ativa: Boolean, onClick: () -> Unit) {
    val interacao = remember { MutableInteractionSource() }
    val fundo by animateColorAsState(if (ativa) Color(0xFF2A3342) else Color(0xFF141922), tween(150, easing = EaseOut), label = "seloFundo")
    val cor by animateColorAsState(if (ativa) Texto else TextoSuave, tween(150, easing = EaseOut), label = "seloCor")
    val forma = RoundedCornerShape(14.dp)
    Box(
        Modifier
            .height(38.dp)
            .pressScale(interacao, 0.96f)
            .clip(forma)
            .background(fundo, forma)
            .border(1.dp, Stroke, forma)
            .clickable(interactionSource = interacao, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        PressGlow(interacao, Modifier.matchParentSize(), shape = forma)
        Text(texto, style = MaterialTheme.typography.labelLarge, color = cor, maxLines = 1, modifier = Modifier.padding(horizontal = 16.dp))
    }
}

/** Linha de escolha com marca de selecionado (versão, legenda). */
@Composable
private fun LinhaEscolha(texto: String, ativa: Boolean, onClick: () -> Unit) {
    PillButton(onClick = onClick, modifier = Modifier.fillMaxWidth(), heightDp = 52.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(texto, style = MaterialTheme.typography.bodyMedium, color = Texto, maxLines = 1, modifier = Modifier.weight(1f))
            if (ativa) Icon(Icons.Filled.Check, "Selecionado", tint = Mint, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun PainelEpisodios(vm: AppViewModel, onVoltar: () -> Unit) {
    val dados by vm.saimoEpisodios.collectAsState()
    val carregando by vm.saimoCarregando.collectAsState()
    androidx.compose.runtime.LaunchedEffect(Unit) { vm.saimoCarregarEpisodios() }

    CabecalhoPainel("Episódios", dados?.serie, onVoltar)
    val d = dados
    if (d == null || d.lista.isEmpty()) {
        Text(
            if (carregando) "Carregando…" else "Sem resposta do NX. Abra uma série na TV.",
            style = MaterialTheme.typography.bodyMedium, color = TextoSuave,
        )
        return
    }
    val temporadas = d.lista.map { it.temporada }.distinct().sorted()
    val daAtual = d.lista.firstOrNull { it.i == d.atual }?.temporada
    var escolhida by remember(temporadas) { mutableStateOf(daAtual ?: temporadas.first()) }
    if (temporadas.size > 1) {
        LinhaChips {
            items(temporadas) { t -> Selo(if (t > 0) "Temporada $t" else "Episódios", t == escolhida) { escolhida = t } }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        d.lista.filter { it.temporada == escolhida }.forEach { e -> LinhaEpisodio(e, e.i == d.atual) { vm.saimoEscolherEpisodio(e) } }
    }
}

@Composable
private fun LinhaEpisodio(e: EpisodioTv, atual: Boolean, onClick: () -> Unit) {
    PillButton(onClick = onClick, modifier = Modifier.fillMaxWidth(), heightDp = 58.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "E${e.numero}",
                style = Tabular.merge(MaterialTheme.typography.labelLarge),
                color = if (atual) Mint else TextoSuave,
                modifier = Modifier.width(36.dp),
            )
            Text(
                e.titulo.ifBlank { "Episódio ${e.numero}" },
                style = MaterialTheme.typography.bodyMedium, color = Texto, maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            if (atual) Etiqueta("TOCANDO", Mint)
        }
    }
}

@Composable
private fun PainelFaixas(vm: AppViewModel, onVoltar: () -> Unit) {
    val dados by vm.saimoFaixas.collectAsState()
    val carregando by vm.saimoCarregando.collectAsState()
    androidx.compose.runtime.LaunchedEffect(Unit) { vm.saimoCarregarFaixas() }

    CabecalhoPainel("Áudio e legenda", null, onVoltar)
    val d = dados
    if (d == null) {
        Text(
            if (carregando) "Carregando…" else "Sem resposta do NX. Abra um filme ou série na TV.",
            style = MaterialTheme.typography.bodyMedium, color = TextoSuave,
        )
        return
    }
    if (d.fontes.size > 1) {
        Rotulo("Versão e áudio")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            d.fontes.forEach { f -> LinhaEscolha(f.rotulo, f.ativa) { vm.saimoEscolherFonte(f) } }
        }
    }
    if (d.podeLegenda) {
        Rotulo("Legenda")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LinhaEscolha("Desligada", !d.legendaLigada) { vm.saimoDesligarLegenda() }
            d.legendas.forEach { l -> LinhaEscolha(l.rotulo, l.ativa) { vm.saimoEscolherLegenda(l) } }
            if (carregando && d.legendas.isEmpty()) Text("Buscando legendas…", style = MaterialTheme.typography.bodySmall, color = TextoSuave)
            if (!carregando && d.legendas.isEmpty()) Text("Nenhuma legenda encontrada para este título.", style = MaterialTheme.typography.bodySmall, color = TextoSuave)
        }
        if (d.legendaLigada) {
            Rotulo("Atraso da legenda")
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AtalhoAtraso("−0,5 s", Modifier.weight(1f)) { vm.saimoAtrasoLegenda(-0.5) }
                Text(
                    (if (d.atraso > 0) "+" else "") + "%.1f s".format(d.atraso),
                    style = Tabular.merge(MaterialTheme.typography.titleSmall), color = Texto,
                    textAlign = TextAlign.Center, modifier = Modifier.width(72.dp),
                )
                AtalhoAtraso("+0,5 s", Modifier.weight(1f)) { vm.saimoAtrasoLegenda(0.5) }
            }
        }
    } else if (d.fontes.size <= 1) {
        Text("Este vídeo não tem opções de áudio ou legenda.", style = MaterialTheme.typography.bodyMedium, color = TextoSuave)
    }
}

@Composable
private fun AtalhoAtraso(rotulo: String, modifier: Modifier, onClick: () -> Unit) {
    PillButton(onClick = onClick, modifier = modifier, heightDp = 48.dp) {
        Text(rotulo, style = MaterialTheme.typography.labelLarge, color = Texto)
    }
}

// ---------------------------------------------------------------- destinos

class DestinoSaimo(val secao: String, val rotulo: String, val icone: ImageVector)

private val destinos = listOf(
    DestinoSaimo("home", "Início", Icons.Filled.Home),
    DestinoSaimo("aovivo", "Ao vivo", Icons.Filled.LiveTv),
    DestinoSaimo("jogos", "Jogos", Icons.Filled.SportsSoccer),
    DestinoSaimo("ondemand", "On Demand", Icons.Filled.VideoLibrary),
    DestinoSaimo("favoritos", "Favoritos", Icons.Filled.Favorite),
    DestinoSaimo("radios", "Rádios", Icons.Filled.Radio),
    DestinoSaimo("continuar", "Continuar", Icons.Filled.History),
)

private fun AppViewModel.saimoDestino(d: DestinoSaimo) {
    // Ao vivo, Jogos, On Demand e Favoritos aparecem aqui no celular (Catálogo); o resto vai para a TV.
    val aba = when (d.secao) {
        "aovivo" -> 2
        "jogos" -> 3
        "favoritos" -> 4
        "ondemand" -> 5
        "radios" -> 6
        else -> -1
    }
    when {
        d.secao == "continuar" -> saimoContinuar()
        aba >= 0 -> abrirCatalogoNaAba(aba)
        else -> saimoAbrirSecao(d.secao, d.rotulo)
    }
}

internal fun mmss(seg: Int): String {
    val s = seg.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val r = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, r) else "%d:%02d".format(m, r)
}
