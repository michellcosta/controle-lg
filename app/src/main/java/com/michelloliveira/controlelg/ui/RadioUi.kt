package com.michelloliveira.controlelg.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.michelloliveira.controlelg.AppViewModel
import com.michelloliveira.controlelg.ui.components.CircleButton
import com.michelloliveira.controlelg.ui.theme.Stroke
import kotlinx.coroutines.delay
import org.json.JSONObject

private val Texto = Color(0xFFE6EAF0)
private val TextoSuave = Color(0xFF9AA3AE)
private val Mint = Color(0xFF7DFFB3)
private val Superficie = Color(0xFF141922)
private val Ambar = Color(0xFFFBBF24)

/** Aba Rádios do Catálogo: estilos, busca, favoritas e recentes; um toque toca na TV. */
@Composable
internal fun AbaRadios(vm: AppViewModel) {
    val itens by vm.vitrineRadios.collectAsState()
    val abas by vm.vitrineRadioAbas.collectAsState()
    val abaAtual by vm.vitrineRadioAba.collectAsState()
    val carregando by vm.vitrineCarregando.collectAsState()
    val estado by vm.saimoEstado.collectAsState()
    val tocando = estado?.optJSONObject("radio")
    var filtro by remember { mutableStateOf("") }
    var buscou by remember { mutableStateOf(false) }

    // busca com espera: só pergunta quando a pessoa para de digitar
    LaunchedEffect(filtro) {
        val q = filtro.trim()
        if (q.length >= 2) {
            delay(400)
            buscou = true
            vm.vitrineCarregarRadios(q = q)
        } else if (buscou) {
            buscou = false
            vm.vitrineCarregarRadios(aba = abaAtual)
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (tocando != null) CartaoRadioTocando(vm, tocando)
        TextField(
            value = filtro,
            onValueChange = { filtro = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Buscar rádio", color = TextoSuave) },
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
        if (filtro.trim().length < 2 && abas.isNotEmpty()) {
            LinhaChips {
                items(abas.size, contentType = { "item" }) { i ->
                    ChipVitrine(abas[i], abas[i] == abaAtual) { vm.vitrineCarregarRadios(aba = abas[i]) }
                }
            }
        }
        if (itens.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.TopCenter) {
                Text(
                    when {
                        carregando -> "Carregando as rádios da TV…"
                        filtro.trim().length >= 2 -> "Nenhuma rádio para “$filtro”."
                        abaAtual == "Favoritas" -> "Nenhuma rádio favorita. Toque na estrela de uma rádio."
                        else -> "Nenhuma rádio por aqui. Abra o NX na TV e tente de novo."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextoSuave,
                )
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(itens, key = { "radio-${it.nome}" }) { r ->
                    val ativa = tocando?.optString("nome") == r.nome
                    val forma = RoundedCornerShape(16.dp)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(Superficie, forma)
                            .border(1.dp, Stroke, forma)
                            .clickable { vm.saimoRadioTocar(r.nome) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Capa(r.logo, 48.dp, 48.dp, logo = true, vazio = Icons.Filled.Radio)
                        Column(Modifier.weight(1f)) {
                            Text(r.nome, style = MaterialTheme.typography.titleSmall, color = Texto, maxLines = 1)
                            // a rádio no ar só ganha um pontinho verde; borda e fundo seguem iguais aos outros itens
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (ativa) Box(Modifier.size(7.dp).background(Mint, CircleShape))
                                Text(
                                    if (ativa) "No ar · ${r.estilo}" else r.estilo,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (ativa) Mint else TextoSuave,
                                    maxLines = 1,
                                )
                            }
                        }
                        Box(
                            Modifier
                                .semantics { contentDescription = if (r.fav) "Remover dos favoritos" else "Favoritar" }
                                .size(40.dp)
                                .clickable {
                                    vm.saimoRadioFavoritar(r.nome)
                                    vm.viewModelScopeRecarregarRadios(abaAtual, filtro.trim())
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (r.fav) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                null,
                                tint = if (r.fav) Ambar else TextoSuave,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Rádio tocando agora: logo, nome, estado (reconectando, sem sinal), controles e timer para dormir. */
@Composable
internal fun CartaoRadioTocando(vm: AppViewModel, r: JSONObject) {
    val nome = r.optString("nome")
    val tocando = r.optBoolean("tocando")
    val estado = r.optString("estado")
    val timer = r.optInt("timer")
    val fav = r.optBoolean("fav")
    val forma = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .background(Superficie, forma)
            .border(1.dp, Stroke, forma)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Capa(r.optString("logo"), 56.dp, 56.dp, logo = true, vazio = Icons.Filled.Radio)
            Column(Modifier.weight(1f)) {
                Text("RÁDIO", style = MaterialTheme.typography.labelSmall, color = TextoSuave)
                Text(nome, style = MaterialTheme.typography.titleMedium, color = Texto, maxLines = 1)
                if (estado.isNotBlank()) Text(estado, style = MaterialTheme.typography.bodySmall, color = Ambar)
                else Text(if (tocando) "No ar" else "Pausada", style = MaterialTheme.typography.bodySmall, color = if (tocando) Mint else TextoSuave)
            }
            Box(
                Modifier.semantics { contentDescription = if (fav) "Remover dos favoritos" else "Favoritar" }.size(44.dp).clickable { vm.saimoRadioFavoritar(nome) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (fav) Icons.Filled.Star else Icons.Outlined.StarBorder, null, tint = if (fav) Ambar else TextoSuave, modifier = Modifier.size(24.dp))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            BotaoRadio(Icons.Filled.SkipPrevious, "Rádio anterior", 48.dp) { vm.saimoRadioAnterior() }
            BotaoRadio(if (tocando) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (tocando) "Pausar" else "Tocar", 64.dp) { vm.saimoRadioAlternar() }
            BotaoRadio(Icons.Filled.SkipNext, "Próxima rádio", 48.dp) { vm.saimoRadioProxima() }
            Box(contentAlignment = Alignment.Center) {
                BotaoRadio(Icons.Filled.Bedtime, "Timer para dormir", 48.dp) { vm.saimoRadioTimer() }
                // timer ligado: os minutos aparecem num selo, sem aumentar a altura da fileira
                if (timer > 0) {
                    Text(
                        "$timer",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF0F131A),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .background(Ambar, RoundedCornerShape(8.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }
            BotaoRadio(Icons.Filled.Stop, "Parar", 48.dp) { vm.saimoRadioParar() }
        }
    }
}

@Composable
private fun BotaoRadio(icone: androidx.compose.ui.graphics.vector.ImageVector, descricao: String, tamanho: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    Box(Modifier.semantics { contentDescription = descricao }) {
        CircleButton(sizeDp = tamanho, onClick = onClick) {
            Icon(icone, null, tint = Texto, modifier = Modifier.size(tamanho * 0.5f))
        }
    }
}
