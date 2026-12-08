package com.michelloliveira.controlelg.ui

import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.ui.graphics.Color
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.michelloliveira.controlelg.AppViewModel
import com.michelloliveira.controlelg.tv.TvConnectionState
import com.michelloliveira.controlelg.ui.theme.EaseOut

/**
 * Raiz do app, no formato do controle dedicado:
 * - desconectado → tela de conexão/pareamento (descoberta ou código PIN)
 * - conectado → RemoteScreen em tela cheia, com overlays de Apps/Canais/Ajustes
 *
 * Overlays entram com fade + scale(0.96→1) em 220ms e saem em 150ms
 * (saída mais rápida que entrada — design engineering).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot(vm: AppViewModel) {
    val conn by vm.tv.state.collectAsState()
    val keyboard by vm.keyboardSheet.collectAsState()
    val numberSheet by vm.numberSheet.collectAsState()
    val showApps by vm.showApps.collectAsState()
    val showSettings by vm.showSettings.collectAsState()
    val showYouTube by vm.showYouTube.collectAsState()
    val showAppPicker by vm.showAppPicker.collectAsState()
    val showSaimoSheet by vm.showSaimoSheet.collectAsState()
    val connected = conn is TvConnectionState.Connected

    val context = LocalContext.current
    var showExitDialog by remember { mutableStateOf(false) }

    // botão voltar do Android: o handler registrado POR ÚLTIMO tem prioridade,
    // então o "sair" vem primeiro e os overlays por cima — assim o Voltar
    // fecha o overlay aberto antes de perguntar se quer sair
    BackHandler(enabled = connected && !showExitDialog) { showExitDialog = true }
    BackHandler(enabled = showYouTube) { vm.toggleYouTubeOverlay() }
    BackHandler(enabled = showAppPicker) { vm.closeAppPicker() }
    BackHandler(enabled = showApps) { vm.closeAppsOverlay() }
    BackHandler(enabled = showSettings) { vm.closeSettingsOverlay() }

    Surface(modifier = Modifier.fillMaxSize()) {
        // respeita barra de status e barra de gestos (targetSdk 35 desenha
        // edge-to-edge; sem isso o conteúdo fica colado/embaixo do relógio)
        Box(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            if (!connected) {
                ConnectScreen(vm)
            } else {
                RemoteScreen(vm)
            }

            // overlay: apps + canais da TV
            AnimatedVisibility(
                visible = showApps && connected,
                enter = fadeIn(tween(220, easing = EaseOut)) + scaleIn(
                    initialScale = 0.96f,
                    animationSpec = tween(220, easing = EaseOut),
                ),
                exit = fadeOut(tween(150, easing = EaseOut)) + scaleOut(
                    targetScale = 0.96f,
                    animationSpec = tween(150, easing = EaseOut),
                ),
            ) {
                AppsOverlay(vm)
            }

            // overlay: ajustes
            AnimatedVisibility(
                visible = showSettings && connected,
                enter = fadeIn(tween(220, easing = EaseOut)) + scaleIn(
                    initialScale = 0.96f,
                    animationSpec = tween(220, easing = EaseOut),
                ),
                exit = fadeOut(tween(150, easing = EaseOut)) + scaleOut(
                    targetScale = 0.96f,
                    animationSpec = tween(150, easing = EaseOut),
                ),
            ) {
                SettingsOverlay(vm)
            }

            // overlay: YouTube na TV (pareamento funciona mesmo com TV desligada)
            AnimatedVisibility(
                visible = showYouTube,
                enter = fadeIn(tween(220, easing = EaseOut)) + scaleIn(
                    initialScale = 0.96f,
                    animationSpec = tween(220, easing = EaseOut),
                ),
                exit = fadeOut(tween(150, easing = EaseOut)) + scaleOut(
                    targetScale = 0.96f,
                    animationSpec = tween(150, easing = EaseOut),
                ),
            ) {
                YouTubeOverlay(vm)
            }

            // overlay: seletor dos apps favoritos da home
            AnimatedVisibility(
                visible = showAppPicker && connected,
                enter = fadeIn(tween(220, easing = EaseOut)) + scaleIn(
                    initialScale = 0.96f,
                    animationSpec = tween(220, easing = EaseOut),
                ),
                exit = fadeOut(tween(150, easing = EaseOut)) + scaleOut(
                    targetScale = 0.96f,
                    animationSpec = tween(150, easing = EaseOut),
                ),
            ) {
                AppPickerOverlay(vm)
            }

            // sheet: ações do Saimo TV (canal, título, busca)
            if (showSaimoSheet && connected) {
                val aba by vm.vitrineAba.collectAsState()
                val detalhe by vm.vitrineDetalhe.collectAsState()
                val temSaimo = rememberTemSaimo(vm)
                // fora da home do card (buscar, ao vivo, jogos, lista, ficha)?
                val telaInterna = detalhe != null || !temSaimo || aba != 0
                val telaInternaAgora by rememberUpdatedState(telaInterna)
                // só o Voltar (liberado aqui) pode descer o card numa tela interna; o dedo nunca
                var liberarDescida by remember { mutableStateOf(false) }
                // sem estado "metade": o card abre sempre em tela cheia
                val estado = rememberModalBottomSheetState(
                    skipPartiallyExpanded = true,
                    confirmValueChange = { novo ->
                        novo == SheetValue.Expanded || liberarDescida
                    },
                )
                // Se a pessoa puxou o card até o topo, ele continua em tela cheia nas outras telas.
                var cheio by remember { mutableStateOf(false) }
                val limite = with(LocalDensity.current) { (LocalConfiguration.current.screenHeightDp * 0.25f).dp.toPx() }
                LaunchedEffect(estado) {
                    snapshotFlow { runCatching { estado.requireOffset() }.getOrNull() to estado.currentValue }
                        .collect { (deslocamento, valor) ->
                            if (deslocamento == null) return@collect
                            if (valor == SheetValue.Expanded && deslocamento <= limite) cheio = true
                            else if (valor == SheetValue.PartiallyExpanded) cheio = false
                        }
                }
                val escopo = rememberCoroutineScope()
                // telas internas (buscar, ao vivo, jogos, lista, ficha) nunca descem com o dedo: só pelo voltar; só a home do Saimo desce
                val trava = true
                val engole = rememberDraggableState { }
                val travaArrasto = if (trava) Modifier.draggable(engole, Orientation.Vertical) else Modifier
                // em tela cheia o conteúdo nunca puxa o card (nem arrasto na diagonal de uma fileira);
                // na home só a alça desce o card
                val travaConteudo = Modifier.draggable(engole, Orientation.Vertical)
                ModalBottomSheet(
                    onDismissRequest = { },
                    sheetState = estado,
                    // o card não acompanha o dedo em nenhuma direção: só o Voltar o desce
                    sheetGesturesEnabled = false,
                    // o card não reage a arrasto nem a toque fora: só o Voltar o desce
                    containerColor = Color(0xFF0F131A),
                    dragHandle = { Box(travaArrasto) { BottomSheetDefaults.DragHandle(color = Color(0xFF3A414C)) } },
                ) {
                    // Voltar desfaz uma etapa: ficha → tela anterior → home do card → tela cheia encolhe → fecha
                    BackHandler {
                        when {
                            detalhe != null -> vm.vitrineFecharDetalhe()
                            temSaimo && aba != 0 -> vm.vitrineAba.value = 0
                            // desce animado e só então tira o card
                            else -> escopo.launch { liberarDescida = true; estado.hide(); vm.closeSaimoSheet() }
                        }
                    }
                    CompositionLocalProvider(LocalCardCheio provides cheio) {
                        // altura cheia desde o 1º quadro: o card sobe e desce direto, sem a posição final mudar no meio
                        Box(travaConteudo.fillMaxHeight()) { SaimoSheetContent(vm) }
                    }
                }
            }
        }
    }

    if (keyboard) {
        ModalBottomSheet(
            onDismissRequest = { vm.closeKeyboardSheet() },
            containerColor = Color(0xFF0F131A),
            dragHandle = { BottomSheetDefaults.DragHandle(color = Color(0xFF3A414C)) },
        ) {
            KeyboardSheetContent(vm)
        }
    }

    if (numberSheet && connected) {
        ModalBottomSheet(onDismissRequest = { vm.closeNumberSheet() }) {
            NumberSheetContent(vm)
        }
    }

    NomeTvDialog(vm)

    // confirmação de saída
    if (showExitDialog && connected) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("Sair do app?") },
            text = { Text("Deseja realmente sair do Controle LG?") },
            confirmButton = {
                TextButton(onClick = { (context as? Activity)?.finish() }) {
                    Text("Sair")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) {
                    Text("Cancelar")
                }
            },
        )
    }
}
