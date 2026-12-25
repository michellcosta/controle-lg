package com.michelloliveira.controlelg.ui

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.michelloliveira.controlelg.AppViewModel
import com.michelloliveira.controlelg.DetalheTv
import com.michelloliveira.controlelg.EpisodioTv
import com.michelloliveira.controlelg.ui.components.CircleButton
import com.michelloliveira.controlelg.ui.components.PillButton
import com.michelloliveira.controlelg.ui.components.pressScale
import com.michelloliveira.controlelg.ui.theme.EaseOut
import com.michelloliveira.controlelg.ui.theme.Stroke

private val Texto = Color(0xFFE6EAF0)
private val TextoSuave = Color(0xFF9AA3AE)
private val Mint = Color(0xFF7DFFB3)

/**
 * Ficha do filme/série no celular: sinopse, versão (dublado/legendado), temporadas e
 * episódios. A pessoa escolhe aqui e só então manda tocar na TV.
 */
@Composable
fun DetalheContent(vm: AppViewModel, d: DetalheTv) {
    val carregando by vm.vitrineDetalheCarregando.collectAsState()
    val ehSerie = d.tipo == "series"
    val temporadas = remember(d.episodios) { d.episodios.map { it.temporada }.distinct().sorted() }
    var temp by remember(d.titulo, d.episodios) { mutableIntStateOf(temporadas.firstOrNull() ?: 0) }
    var audio by remember(d.titulo, d.audios) {
        mutableStateOf(if ("DUB" in d.audios) "DUB" else d.audios.firstOrNull())
    }
    val doTemp = remember(d.episodios, temp) { d.episodios.filter { it.temporada == temp } }
    val rotuloAudio = { a: String -> if (a == "LEG") "Legendado" else if (a == "DUB") "Dublado" else a }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.semantics { contentDescription = "Voltar" }) {
                CircleButton(sizeDp = 44.dp, onClick = { vm.vitrineFecharDetalhe() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Texto, modifier = Modifier.size(22.dp))
                }
            }
            Text(
                if (ehSerie) "Série" else "Filme",
                style = MaterialTheme.typography.titleLarge, color = Texto,
                modifier = Modifier.weight(1f),
            )
            // adiciona/retira da Minha lista (que mora na TV)
            Box(Modifier.semantics { contentDescription = if (d.favorito) "Remover da minha lista" else "Adicionar à minha lista" }) {
                CircleButton(sizeDp = 44.dp, onClick = { vm.vitrineMarcarFavorito(d, !d.favorito) }) {
                    Icon(
                        if (d.favorito) Icons.Filled.Star else Icons.Filled.StarBorder,
                        null,
                        tint = if (d.favorito) Color(0xFFF5C518) else Texto,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Capa(d.capa, 104.dp, 150.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(d.titulo, style = MaterialTheme.typography.titleMedium, color = Texto, maxLines = 3)
                        val meta = listOfNotNull(
                            d.ano.takeIf { it > 0 }?.toString(),
                            d.classificacao.takeIf { it.isNotBlank() },
                            d.generos.takeIf { it.isNotBlank() },
                        ).joinToString(" · ")
                        if (meta.isNotBlank()) {
                            Text(meta, style = MaterialTheme.typography.bodySmall, color = TextoSuave)
                        }
                        if (ehSerie && temporadas.isNotEmpty()) {
                            Text(
                                "${temporadas.size} ${if (temporadas.size == 1) "temporada" else "temporadas"} · ${d.episodios.size} episódios",
                                style = MaterialTheme.typography.bodySmall, color = TextoSuave,
                            )
                        }
                    }
                }
            }
            item {
                val texto = when {
                    d.sinopse.isNotBlank() -> d.sinopse
                    carregando -> "Carregando a ficha…"
                    else -> "Sinopse indisponível."
                }
                Text(texto, style = MaterialTheme.typography.bodyMedium, color = TextoSuave)
            }
            if (!ehSerie) {
                item {
                    val semFonte = d.carregado && d.fontes == 0
                    PillButton(
                        onClick = { vm.saimoAssistir(d) },
                        modifier = Modifier.fillMaxWidth(),
                        heightDp = 56.dp,
                    ) {
                        BotaoAssistir(
                            when {
                                carregando && !d.carregado -> "Assistir na TV"
                                semFonte -> "Tentar assistir na TV"
                                else -> "Assistir na TV"
                            },
                        )
                    }
                }
                if (d.audios.size > 1) {
                    item { Text("Versão", style = MaterialTheme.typography.labelMedium, color = TextoSuave) }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(d.audios) { a ->
                                Chip(rotuloAudio(a), a == audio) { audio = a }
                            }
                        }
                    }
                }
            } else {
                if (d.audios.size > 1) {
                    item { Text("Versão", style = MaterialTheme.typography.labelMedium, color = TextoSuave) }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(d.audios) { a ->
                                Chip(rotuloAudio(a), a == audio) { audio = a }
                            }
                        }
                    }
                }
                if (carregando && d.episodios.isEmpty()) {
                    item { Text("Buscando os episódios…", style = MaterialTheme.typography.bodyMedium, color = TextoSuave) }
                } else if (d.episodios.isEmpty()) {
                    item {
                        Text(
                            "Os episódios não chegaram. Toque em Assistir para abrir a série na TV.",
                            style = MaterialTheme.typography.bodyMedium, color = TextoSuave,
                        )
                    }
                    item {
                        PillButton(onClick = { vm.saimoAbrirTitulo(d.titulo, d.tipo) }, modifier = Modifier.fillMaxWidth()) {
                            BotaoAssistir("Abrir na TV")
                        }
                    }
                } else {
                    val primeiro = doTemp.firstOrNull() ?: d.episodios.first()
                    item {
                        PillButton(
                            onClick = { vm.saimoAssistir(d, primeiro.i, audio) },
                            modifier = Modifier.fillMaxWidth(),
                            heightDp = 56.dp,
                        ) {
                            BotaoAssistir("Assistir T${primeiro.temporada} E${primeiro.numero}")
                        }
                    }
                    if (temporadas.size > 1) {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(temporadas) { t ->
                                    Chip("T$t", t == temp) { temp = t }
                                }
                            }
                        }
                    }
                    items(doTemp, key = { it.i }) { e ->
                        LinhaEp(e) { vm.saimoAssistir(d, e.i, audio) }
                    }
                }
            }
        }
    }
}

@Composable
private fun BotaoAssistir(texto: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Filled.PlayArrow, null, tint = Texto, modifier = Modifier.size(24.dp))
        Box(Modifier.width(8.dp))
        Text(texto, style = MaterialTheme.typography.labelLarge, color = Texto, maxLines = 1)
    }
}

@Composable
private fun LinhaEp(e: EpisodioTv, onClick: () -> Unit) {
    PillButton(onClick = onClick, modifier = Modifier.fillMaxWidth(), heightDp = 58.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "E${e.numero}",
                style = MaterialTheme.typography.labelLarge,
                color = TextoSuave,
                modifier = Modifier.width(36.dp),
            )
            Text(
                e.titulo.ifBlank { "Episódio ${e.numero}" },
                style = MaterialTheme.typography.bodyMedium, color = Texto, maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Filled.PlayArrow, null, tint = TextoSuave, modifier = Modifier.size(20.dp))
        }
    }
}

/** Pílula de seleção (temporada, versão): a ativa fica mais clara, igual às abas da vitrine. */
@Composable
private fun Chip(texto: String, ativa: Boolean, onClick: () -> Unit) {
    val interacao = remember { MutableInteractionSource() }
    val fundo by animateColorAsState(if (ativa) Color(0xFF2A3342) else Color(0xFF141922), tween(150, easing = EaseOut), label = "chipFundo")
    val cor by animateColorAsState(if (ativa) Texto else TextoSuave, tween(150, easing = EaseOut), label = "chipCor")
    val forma = RoundedCornerShape(14.dp)
    Box(
        Modifier
            .height(38.dp)
            .pressScale(interacao, 0.96f)
            .clip(forma)
            .background(fundo, forma)
            .border(1.dp, Stroke, forma)
            .clickable(interactionSource = interacao, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(texto, style = MaterialTheme.typography.labelLarge, color = cor, maxLines = 1)
    }
}
