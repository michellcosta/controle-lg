package com.michelloliveira.controlelg.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.michelloliveira.controlelg.AppViewModel
import com.michelloliveira.controlelg.ui.components.PillButton
import com.michelloliveira.controlelg.ui.theme.EaseOut
import com.michelloliveira.controlelg.ui.theme.Stroke
import com.michelloliveira.controlelg.ui.theme.buttonGradient

private val Texto = Color(0xFFE6EAF0)
private val TextoSuave = Color(0xFF9AA3AE)
private val Verde = Color(0xFF7DFFB3)

/**
 * Ajustes em blocos: cada assunto é um cartão com a mesma superfície dos botões do controle.
 * O que se usa pouco (como ligar a TV, testes) fica recolhido para a tela não virar um paredão de texto.
 */
@Composable
fun SettingsScreen(vm: AppViewModel) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        // ---------------------------------------------------------- TVs
        Secao("Minhas TVs") {
            GerenciarTvs(vm)
            PillButton(
                onClick = { vm.forgetTv() },
                modifier = Modifier.fillMaxWidth(),
                heightDp = 48.dp,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Add, null, tint = Texto, modifier = Modifier.size(20.dp))
                    Text("Adicionar outra TV", style = MaterialTheme.typography.labelLarge, color = Texto)
                }
            }
        }

        Secao("TV em uso") {
            DadoLinha("Modelo", vm.savedModelName ?: "—")
            DadoLinha("IP", vm.savedIp ?: "—")
            DadoLinha(
                "MACs (ligar por rede)",
                vm.savedMacs.joinToString("\n").ifEmpty { "não detectado" },
            )
        }

        // --------------------------------------------------------- apps
        Secao("Início") {
            LinhaToque(
                titulo = "Apps da barra inicial",
                detalhe = "Escolha até 3 apps favoritos",
                onClick = { vm.openAppPicker() },
            )
        }

        // ------------------------------------------------ ligar a TV
        Recolhivel("Como ligar a TV pelo celular") {
            Text(
                "Na TV, ative o modo de espera por rede:",
                style = MaterialTheme.typography.bodyMedium,
                color = Texto,
            )
            Passo("Configurações → Geral → Sistema → Configurações adicionais → Inicialização rápida (Quick Start+) = Ativado")
            Passo("Se houver “Mobile TV On” ou “Ligar via Wi-Fi”, deixe ativada (o nome varia conforme o modelo)")
            Text(
                "Com o Quick Start+ ativo, a TV acorda pelo Wake-on-LAN em segundos. " +
                    "Em desligamento profundo (deep sleep) nenhum app consegue ligá-la pela rede.",
                style = MaterialTheme.typography.bodySmall,
                color = TextoSuave,
            )
        }

        // --------------------------------------------- atualizações
        val updates by vm.updatesState.collectAsState()
        Secao("Atualizações") {
            DadoLinha("Versão atual", vm.installedVersion())
            PillButton(
                onClick = { vm.checkUpdates() },
                modifier = Modifier.fillMaxWidth(),
                heightDp = 48.dp,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (updates.checking) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        if (updates.checking) "Procurando…" else "Procurar atualizações",
                        style = MaterialTheme.typography.labelLarge,
                        color = Texto,
                    )
                }
            }

            updates.available?.let { release ->
                val progress = updates.progress
                Text(
                    "Nova versão ${release.version} disponível",
                    style = MaterialTheme.typography.titleSmall,
                    color = Verde,
                )
                when {
                    progress in 0..100 -> {
                        Text("Baixando… $progress%", style = MaterialTheme.typography.bodySmall, color = TextoSuave)
                        LinearProgressIndicator(
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                            progress = { progress / 100f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    progress == 101 -> Text(
                        "Confirme a instalação na janela do Android…",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextoSuave,
                    )
                    else -> PillButton(
                        onClick = { vm.installUpdate() },
                        modifier = Modifier.fillMaxWidth(),
                        heightDp = 48.dp,
                    ) {
                        Text("Baixar e instalar", style = MaterialTheme.typography.labelLarge, color = Texto)
                    }
                }
            }
            updates.message?.let { msg ->
                Text(msg, style = MaterialTheme.typography.bodySmall, color = Color(0xFF3DBE5B))
            }
            updates.error?.let { msg ->
                Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }

        Text(
            "Controle LG · ${vm.installedVersion()}",
            style = MaterialTheme.typography.bodySmall,
            color = TextoSuave,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}

// ------------------------------------------------------------------ blocos

/** Rótulo pequeno em cima e um cartão com a superfície dos botões do controle. */
@Composable
private fun Secao(titulo: String, conteudo: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            titulo.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = TextoSuave,
            letterSpacing = androidx.compose.ui.unit.TextUnit(1.2f, androidx.compose.ui.unit.TextUnitType.Sp),
            modifier = Modifier.padding(start = 4.dp),
        )
        CartaoAjuste { conteudo() }
    }
}

@Composable
private fun CartaoAjuste(conteudo: @Composable () -> Unit) {
    val forma = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .background(buttonGradient(), forma)
            .border(1.dp, Stroke, forma)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { conteudo() }
}

/** Cartão que abre e fecha: assuntos usados raramente não ocupam a tela. */
@Composable
private fun Recolhivel(titulo: String, conteudo: @Composable () -> Unit) {
    var aberto by remember { mutableStateOf(false) }
    val forma = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .background(buttonGradient(), forma)
            .border(1.dp, Stroke, forma),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { aberto = !aberto }
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                titulo,
                style = MaterialTheme.typography.titleSmall,
                color = Texto,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                Icons.Filled.ExpandMore,
                contentDescription = if (aberto) "Recolher" else "Abrir",
                tint = TextoSuave,
                modifier = Modifier.rotate(if (aberto) 180f else 0f),
            )
        }
        AnimatedVisibility(
            visible = aberto,
            enter = expandVertically(tween(220, easing = EaseOut)) + fadeIn(tween(180, easing = EaseOut)),
            exit = shrinkVertically(tween(160, easing = EaseOut)) + fadeOut(tween(120, easing = EaseOut)),
        ) {
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) { conteudo() }
        }
    }
}

@Composable
private fun LinhaToque(titulo: String, detalhe: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.titleSmall, color = Texto)
            Text(detalhe, style = MaterialTheme.typography.bodySmall, color = TextoSuave)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = TextoSuave)
    }
}

/** Rótulo em cima, valor embaixo: não depende de uma coluna de largura fixa. */
@Composable
private fun DadoLinha(rotulo: String, valor: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(rotulo, style = MaterialTheme.typography.labelMedium, color = TextoSuave)
        Text(valor, style = MaterialTheme.typography.bodyMedium, color = Texto, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun Passo(texto: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier
                .padding(top = 7.dp)
                .size(5.dp)
                .background(TextoSuave, androidx.compose.foundation.shape.CircleShape),
        )
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = Texto)
    }
}
