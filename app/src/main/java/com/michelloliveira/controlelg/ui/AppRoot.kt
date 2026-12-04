package com.michelloliveira.controlelg.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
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
    val connected = conn is TvConnectionState.Connected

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
        }
    }

    if (keyboard) {
        ModalBottomSheet(onDismissRequest = { vm.closeKeyboardSheet() }) {
            KeyboardSheetContent(vm)
        }
    }

    if (numberSheet && connected) {
        ModalBottomSheet(onDismissRequest = { vm.closeNumberSheet() }) {
            NumberSheetContent(vm)
        }
    }
}
