package com.michelloliveira.controlelg.ui

import androidx.compose.material.icons.filled.ChevronRight
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.michelloliveira.controlelg.AppViewModel
import com.michelloliveira.controlelg.tv.TvApp
import com.michelloliveira.controlelg.tv.TvConnectionState
import com.michelloliveira.controlelg.ui.components.BrandNetflix
import com.michelloliveira.controlelg.ui.components.BrandPrime
import com.michelloliveira.controlelg.ui.components.BrandYouTube
import com.michelloliveira.controlelg.ui.components.CircleButton
import com.michelloliveira.controlelg.ui.components.PillButton
import com.michelloliveira.controlelg.ui.components.PressGlow
import com.michelloliveira.controlelg.ui.components.StaggerIn
import com.michelloliveira.controlelg.ui.components.hapticTap
import com.michelloliveira.controlelg.ui.components.pressHaptic
import com.michelloliveira.controlelg.ui.components.pressScale
import com.michelloliveira.controlelg.ui.theme.EaseInOut
import com.michelloliveira.controlelg.ui.theme.EaseOut
import com.michelloliveira.controlelg.ui.theme.Stroke
import coil.compose.AsyncImage
import com.michelloliveira.controlelg.ui.theme.buttonGradient
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Controle principal no formato dedicado, com acabamento premium:
 * press scale em todo toque, superfícies em degradê, status animado e
 * pílulas com as marcas desenhadas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteScreen(vm: AppViewModel) {
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val conn by vm.tv.state.collectAsState()
    val waking by vm.waking.collectAsState()
    val apps by vm.apps.collectAsState()
    val volume by vm.tv.volume.collectAsState()
    val magicMode by vm.magicMode.collectAsState()
    val hintsDone by vm.touchpadHintsDone.collectAsState()
    val ytResults by vm.ytResults.collectAsState()
    val voiceStatus by vm.voiceStatus.collectAsState()
    val featuredIds by vm.featuredIds.collectAsState()
    val pillsHintDone by vm.pillsHintDone.collectAsState()

    // voz da home: roteia para YouTube / Saimo / abrir apps
    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val spoken = res.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (!spoken.isNullOrBlank()) vm.handleVoiceCommand(spoken)
    }

    var volumeSheet by remember { mutableStateOf(false) }
    var confirmPowerOff by remember { mutableStateOf(false) }

    // desligar pede confirmação — um toque acidental no botão vermelho não
    // pode apagar a TV (com criança em casa, sempre acontece)
    if (confirmPowerOff) {
        AlertDialog(
            onDismissRequest = { confirmPowerOff = false },
            title = { Text("Desligar a TV?") },
            text = { Text("A TV será desligada agora.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmPowerOff = false
                    vm.powerOff()
                }) { Text("Desligar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmPowerOff = false }) { Text("Cancelar") }
            },
        )
    }

    // dimensionamento responsivo: D-pad e círculos crescem/encolhem com a tela
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val dpadSize = minOf(
            maxWidth * 0.55f,
            maxHeight * 0.30f,
        ).coerceIn(160.dp, 252.dp)
        val maxH = maxHeight
        val gap = (maxWidth * 0.05f).coerceIn(10.dp, 24.dp)
        // 5 círculos (⌨ ▦ 🎙 ▶ ⚙) + 4 espaçamentos + padding horizontal:
        // o tamanho deriva do espaço real, para nunca espremer nem estourar
        val midCircle = ((maxWidth.value - 32f - 4 * gap.value) / 5f).dp.coerceIn(38.dp, 56.dp)
        val sideCircle = (maxWidth * 0.125f).coerceIn(44.dp, 54.dp)
        val mediaCircle = (maxWidth * 0.105f).coerceIn(40.dp, 48.dp)

        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
        // ---------------------------------------------------------- topo
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val powerInteraction = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .size(52.dp)
                    .pressScale(powerInteraction, 0.92f)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                    .border(2.dp, Color(0xFFE5484D), CircleShape)
                    .clickable(
                        interactionSource = powerInteraction,
                        indication = null,
                    ) { confirmPowerOff = true },
                contentAlignment = Alignment.Center,
            ) {
                PressGlow(powerInteraction, Modifier.matchParentSize(), maxAlpha = 0.5f, shape = CircleShape)
                if (waking) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        Icons.Filled.PowerSettingsNew,
                        contentDescription = "Desligar TV",
                        tint = Color(0xFFE5484D),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            // status central: ponto de cor + crossfade entre estados
            Row(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusDot(
                    connected = conn is TvConnectionState.Connected,
                    connecting = conn is TvConnectionState.Connecting,
                )
                val label = when (conn) {
                    is TvConnectionState.Connecting -> "Reconectando o dispositivo..."
                    is TvConnectionState.Disconnected -> "TV desligada"
                    else -> vm.savedModelName ?: "TV LG"
                }
                AnimatedContent(
                    targetState = label,
                    transitionSpec = {
                        fadeIn(tween(180, easing = EaseOut)) togetherWith
                            fadeOut(tween(110, easing = EaseOut))
                    },
                    modifier = Modifier.weight(1f),
                    label = "status",
                ) { text ->
                    Text(
                        text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFC9D1DC),
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            CircleButton(52.dp, onClick = { vm.toggleSettingsOverlay() }) {
                Icon(
                    Icons.Filled.Tune,
                    contentDescription = "Ajustes",
                    tint = Color(0xFFC9D1DC),
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // --------------------------------- teclado / apps / youtube
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
        ) {
            CircleButton(midCircle, onClick = { vm.openKeyboardSheet() }) {
                Icon(
                    Icons.Filled.Keyboard,
                    contentDescription = "Digitar na TV",
                    tint = Color(0xFFE6EAF0),
                    modifier = Modifier.size(midCircle * 0.42f),
                )
            }
            CircleButton(midCircle, onClick = { vm.toggleAppsOverlay() }) {
                Icon(
                    Icons.Filled.Apps,
                    contentDescription = "Apps da TV",
                    tint = Color(0xFFE6EAF0),
                    modifier = Modifier.size(midCircle * 0.42f),
                )
            }
            CircleButton(midCircle, onClick = {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                    putExtra(
                        RecognizerIntent.EXTRA_PROMPT,
                        "Ex.: “patrulha canina no saimo” ou “notícias do flamengo no youtube”",
                    )
                }
                try {
                    speechLauncher.launch(intent)
                } catch (_: ActivityNotFoundException) {
                    // celular sem app de reconhecimento de voz (crashava aqui)
                    vm.voiceStatus.value = "Nenhum serviço de voz instalado neste celular"
                }
            }) {
                Icon(
                    Icons.Filled.Mic,
                    contentDescription = "Buscar falando",
                    tint = Color(0xFFE6EAF0),
                    modifier = Modifier.size(midCircle * 0.42f),
                )
            }
            CircleButton(midCircle, onClick = { vm.toggleYouTubeOverlay() }) {
                Icon(
                    Icons.Filled.SmartDisplay,
                    contentDescription = "YouTube na TV",
                    tint = Color(0xFFE6EAF0),
                    modifier = Modifier.size(midCircle * 0.42f),
                )
            }
            CircleButton(midCircle, onClick = { vm.sendButton("QMENU") }) {
                Icon(
                    Icons.Filled.Settings,
                    contentDescription = "Menu rápido da TV",
                    tint = Color(0xFFE6EAF0),
                    modifier = Modifier.size(midCircle * 0.42f),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // ------------------------------- alternador: Botões │ Mágico
        ModeSegmented(
            selected = magicMode,
            onSelect = { vm.setMagicMode(it) },
        )

        Spacer(Modifier.height(16.dp))

        // ------------------ volume | [D-pad ⇄ touchpad grande] | canais
        Row(
            Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircleButton(sideCircle, pressedScale = 0.9f, onClick = { vm.volumeUp() }) {
                    Text("+", fontSize = 22.sp, color = Color(0xFFE6EAF0))
                }
                Spacer(Modifier.height(10.dp))
                // alto-falante abre o slider de volume
                val spInteraction = remember { MutableInteractionSource() }
                Icon(
                    Icons.Filled.VolumeUp,
                    contentDescription = "Volume",
                    tint = Color(0xFFC9D1DC),
                    modifier = Modifier
                        .size(26.dp)
                        .pressScale(spInteraction, 0.85f)
                        .clickable(
                            interactionSource = spInteraction,
                            indication = null,
                        ) { volumeSheet = true },
                )
                Spacer(Modifier.height(10.dp))
                CircleButton(sideCircle, pressedScale = 0.9f, onClick = { vm.volumeDown() }) {
                    Text("−", fontSize = 22.sp, color = Color(0xFFE6EAF0))
                }
            }

            Spacer(Modifier.width(6.dp))

            AnimatedContent(
                targetState = magicMode,
                transitionSpec = {
                    // novo controle desce do alternador e sai para baixo,
                    // com o contêiner animando a altura junto (SizeTransform)
                    val enter = fadeIn(tween(260, easing = EaseOut)) +
                        slideInVertically(
                            animationSpec = tween(260, easing = EaseInOut),
                            initialOffsetY = { it / 10 },
                        ) +
                        scaleIn(initialScale = 0.96f, animationSpec = tween(260, easing = EaseOut))
                    val exit = fadeOut(tween(140, easing = EaseOut)) +
                        slideOutVertically(
                            animationSpec = tween(140, easing = EaseOut),
                            targetOffsetY = { it / 12 },
                        ) +
                        scaleOut(targetScale = 0.96f, animationSpec = tween(140, easing = EaseOut))
                    (enter togetherWith exit) using SizeTransform { _, _ ->
                        tween(300, easing = EaseInOut)
                    }
                },
                modifier = Modifier.weight(1f),
                label = "controlMode",
            ) { magic ->
                if (magic) {
                    // touchpad flexível: ocupa o espaço restante da tela
                    TouchpadSurface(
                        showHint = !hintsDone,
                        onFirstMove = { vm.markTouchpadHintsLearned() },
                        onMove = { dx, dy -> vm.pointerMove(dx, dy) },
                        onArrow = { name -> vm.sendButton(name) },
                        onClick = { vm.pointerClick() },
                    )
                } else {
                    // o círculo se ajusta ao espaço que sobrou (nunca vira oval)
                    BoxWithConstraints(
                        Modifier
                            .fillMaxSize()
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BigDpad(
                            size = minOf(dpadSize.coerceAtMost(maxH * 0.8f), maxHeight, maxWidth),
                            onButton = { vm.sendButton(it) },
                        )
                    }
                }
            }

            Spacer(Modifier.width(6.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircleButton(sideCircle, pressedScale = 0.9f, onClick = { vm.channelUp() }) {
                    Text("+", fontSize = 22.sp, color = Color(0xFFE6EAF0))
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "CH",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF9AA3AE),
                )
                Spacer(Modifier.height(10.dp))
                CircleButton(sideCircle, pressedScale = 0.9f, onClick = { vm.channelDown() }) {
                    Text("−", fontSize = 22.sp, color = Color(0xFFE6EAF0))
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // ---------------------------------------------- back / home / mute
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f)) {
                StaggerIn(0) {
                    PillButton(
                        modifier = Modifier.fillMaxWidth(),
                        heightDp = 56.dp,
                        onClick = { vm.sendButton("BACK") },
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Voltar",
                            tint = Color(0xFFE6EAF0),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
            Box(Modifier.weight(1f)) {
                StaggerIn(1) {
                    PillButton(
                        modifier = Modifier.fillMaxWidth(),
                        heightDp = 56.dp,
                        onClick = { vm.sendButton("HOME") },
                    ) {
                        Icon(
                            Icons.Filled.Home,
                            contentDescription = "Home",
                            tint = Color(0xFFE6EAF0),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
            Box(Modifier.weight(1f)) {
                StaggerIn(2) {
                    PillButton(
                        modifier = Modifier.fillMaxWidth(),
                        heightDp = 56.dp,
                        onClick = { vm.toggleMute() },
                    ) {
                        Icon(
                            Icons.Filled.VolumeOff,
                            contentDescription = "Mudo",
                            tint = Color(0xFFE6EAF0),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        SaimoAgoraCard(vm)
        // ------------------------------------------------- pílulas de apps
        val featured = remember(apps, featuredIds) { vm.featuredPills() }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            featured.forEachIndexed { i, app ->
                Box(Modifier.weight(1f)) {
                    StaggerIn(3 + i) {
                        PillButton(
                            modifier = Modifier.fillMaxWidth(),
                            heightDp = 52.dp,
                            onClick = { vm.launchApp(app.id) },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                vm.markPillsHintLearned()
                                if (app.id == "com.saimo.tv") {
                                    vm.openSaimoSheet()
                                } else {
                                    vm.openAppPicker()
                                }
                            },
                        ) {
                            AppBrand(app)
                        }
                    }
                }
            }
        }
        if (!pillsHintDone && featured.isNotEmpty()) {
            Text(
                "segure um app para editar os favoritos",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF6B7480),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
            )
        }

        Spacer(Modifier.height(12.dp))

        // ------------------------------------------------ botões coloridos
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
        ) {
            ColorPill(Color(0xFFE5484D), Modifier.size(64.dp, 34.dp), desc = "Botão vermelho") { vm.sendButton("RED") }
            ColorPill(Color(0xFF3DBE5B), Modifier.size(64.dp, 34.dp), desc = "Botão verde") { vm.sendButton("GREEN") }
            ColorPill(Color(0xFFF5C518), Modifier.size(64.dp, 34.dp), desc = "Botão amarelo") { vm.sendButton("YELLOW") }
            ColorPill(Color(0xFF4E7CF6), Modifier.size(64.dp, 34.dp), desc = "Botão azul") { vm.sendButton("BLUE") }
        }

        Spacer(Modifier.height(14.dp))

        // ---------------------------------------------- mídia
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            CircleButton(mediaCircle, pressedScale = 0.88f, onClick = { vm.mediaRewind() }) {
                Icon(
                    Icons.Filled.FastRewind, contentDescription = "Voltar",
                    tint = Color(0xFFE6EAF0), modifier = Modifier.size(mediaCircle * 0.45f),
                )
            }
            CircleButton(mediaCircle, pressedScale = 0.88f, onClick = { vm.mediaPlay() }) {
                Icon(
                    Icons.Filled.PlayArrow, contentDescription = "Play",
                    tint = Color(0xFFE6EAF0), modifier = Modifier.size(mediaCircle * 0.45f),
                )
            }
            CircleButton(mediaCircle, pressedScale = 0.88f, onClick = { vm.mediaPause() }) {
                Icon(
                    Icons.Filled.Pause, contentDescription = "Pause",
                    tint = Color(0xFFE6EAF0), modifier = Modifier.size(mediaCircle * 0.45f),
                )
            }
            CircleButton(mediaCircle, pressedScale = 0.88f, onClick = { vm.mediaForward() }) {
                Icon(
                    Icons.Filled.FastForward, contentDescription = "Avançar",
                    tint = Color(0xFFE6EAF0), modifier = Modifier.size(mediaCircle * 0.45f),
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // voz e resultados permanecem disponíveis no overlay do YouTube (▶)
        if (ytResults.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Resultados no YouTube",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { vm.ytResults.value = emptyList() }) {
                    Text("limpar")
                }
            }
            ytResults.forEach { r ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable {
                            view.hapticTap()
                            vm.playVideoOnTv(r.videoId)
                        }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = r.thumb,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 104.dp, height = 58.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            r.title,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            r.channel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF9AA3AE),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Spacer(Modifier.height(16.dp))
    }

    } // BoxWithConstraints

    // --------------------------------------------------- slider de volume
    if (volumeSheet) {
        ModalBottomSheet(onDismissRequest = { volumeSheet = false }) {
            var dragging by remember { mutableStateOf(false) }
            var localVol by remember { mutableFloatStateOf(0f) }
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "${if (dragging) localVol.roundToInt() else volume.volume}",
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Light,
                )
                Slider(
                    value = if (dragging) localVol else volume.volume.toFloat(),
                    onValueChange = {
                        dragging = true
                        localVol = it
                    },
                    onValueChangeFinished = {
                        dragging = false
                        vm.setVolume(localVol.roundToInt())
                    },
                    valueRange = 0f..100f,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

// ------------------------------------------------------------------ apoio

/** ponto de status: verde = conectado, âmbar pulsando = reconectando */
@Composable
private fun StatusDot(connected: Boolean, connecting: Boolean) {
    val color = when {
        connecting -> Color(0xFFF5C518)
        connected -> Color(0xFF3DBE5B)
        else -> Color(0xFF6B7480)
    }
    if (connecting) {
        val transition = rememberInfiniteTransition(label = "pulse")
        val alpha by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.25f,
            animationSpec = infiniteRepeatable(
                tween(650, easing = LinearEasing),
                RepeatMode.Reverse,
            ),
            label = "pulseAlpha",
        )
        Box(
            Modifier
                .size(9.dp)
                .alpha(alpha)
                .background(color, CircleShape)
        )
    } else {
        Box(
            Modifier
                .size(9.dp)
                .background(color, CircleShape)
        )
    }
    Spacer(Modifier.width(8.dp))
}

// ------------------------------------------------------------------ D-pad

/** D-pad grande, 100% botões: setas dentro do círculo e OK central. */
@Composable
private fun BigDpad(
    size: androidx.compose.ui.unit.Dp,
    onButton: (String) -> Unit,
) {
    Box(
        Modifier
            .size(size)
            .background(
                Brush.verticalGradient(listOf(Color(0xFF1E2531), Color(0xFF141922))),
                CircleShape,
            )
            .border(1.dp, Stroke, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        DPadArrow(
            Icons.Filled.ArrowDropUp, "UP",
            Modifier.align(Alignment.TopCenter).padding(top = 2.dp), onButton,
        )
        DPadArrow(
            Icons.Filled.ArrowDropDown, "DOWN",
            Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp), onButton,
        )
        DPadArrow(
            Icons.Filled.ArrowDropUp, "LEFT",
            Modifier.align(Alignment.CenterStart).padding(start = 2.dp).rotate(-90f), onButton,
        )
        DPadArrow(
            Icons.Filled.ArrowDropUp, "RIGHT",
            Modifier.align(Alignment.CenterEnd).padding(end = 2.dp).rotate(90f), onButton,
        )
        // OK central
        val okInteraction = remember { MutableInteractionSource() }
        pressHaptic(okInteraction)
        val okPressed by okInteraction.collectIsPressedAsState()
        val okScale by animateFloatAsState(
            targetValue = if (okPressed) 0.93f else 1f,
            animationSpec = spring(dampingRatio = 0.6f, stiffness = 900f),
            label = "okScale",
        )
        Box(
            Modifier
                .size((size * 0.485f).coerceIn(84.dp, 128.dp))
                .graphicsLayer {
                    scaleX = okScale
                    scaleY = okScale
                }
                .background(Color(0xFF242B36), CircleShape)
                .border(1.dp, Stroke, CircleShape)
                .clickable(
                    interactionSource = okInteraction,
                    indication = null,
                ) { onButton("ENTER") },
            contentAlignment = Alignment.Center,
        ) {
            PressGlow(okInteraction, Modifier.matchParentSize(), maxAlpha = 0.35f, shape = CircleShape)
            Text(
                "OK",
                fontSize = 30.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun DPadArrow(
    icon: ImageVector,
    name: String,
    modifier: Modifier,
    onButton: (String) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    pressHaptic(interaction)
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.85f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 900f),
        label = "dpadScale",
    )
    val tint by animateFloatAsState(
        targetValue = if (pressed) 1f else 0.62f,
        animationSpec = tween(120, easing = EaseOut),
        label = "dpadTint",
    )
    Box(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
            ) { onButton(name) },
        contentAlignment = Alignment.Center,
    ) {
        // halo branco no toque — o mesmo feedback visual dos outros botões
        PressGlow(interaction, Modifier.size(44.dp), maxAlpha = 0.35f, shape = CircleShape)
        Icon(
            icon,
            contentDescription = name,
            tint = Color.White.copy(alpha = tint),
            modifier = Modifier.size(30.dp),
        )
    }
}

// ------------------------------------------------- pílulas utilitárias

/** Pílula colorida (botões coloridos do controle) */
@Composable
private fun ColorPill(
    color: Color,
    modifier: Modifier = Modifier,
    desc: String = "Botão colorido",
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .semantics { contentDescription = desc }
            .pressScale(interaction, 0.93f)
            .background(color, shape)
            .border(1.dp, Stroke, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        PressGlow(interaction, Modifier.matchParentSize(), maxAlpha = 0.45f, shape = shape)
    }
}

/** Pílula utilitária pequena com rótulo (QMENU, Config, Info…) */
@Composable
private fun UtilityPill(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .height(46.dp)
            .pressScale(interaction, 0.93f)
            .background(buttonGradient(), shape)
            .border(1.dp, Stroke, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        PressGlow(interaction, Modifier.matchParentSize())
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = Color(0xFFE6EAF0),
        )
    }
}

// --------------------------------------------------------------- touchpad

/** velocidade do cursor: fração do movimento do dedo enviada à TV */
private const val TOUCH_SENSITIVITY = 0.5f

/**
 * Superfície dedicada de gestos (estilo Magic Remote / Apple TV Remote):
 * arrastar move o cursor na TV, toque clica (OK), dois dedos rolam.
 * Separada do D-pad para que botões e gestos nunca briguem.
 */
@Composable
private fun TouchpadSurface(
    height: androidx.compose.ui.unit.Dp? = null,
    showHint: Boolean = true,
    onFirstMove: (() -> Unit)? = null,
    onMove: (Int, Int) -> Unit,
    onArrow: (String) -> Unit,
    onClick: () -> Unit,
) {
    val moveAcc = remember { floatArrayOf(0f, 0f) }
    val scrollAcc = remember { floatArrayOf(0f, 0f) }
    var hintVisible by remember { mutableStateOf(showHint) }
    var learnedFired by remember { mutableStateOf(false) }

    // dica some com fade no primeiro arrasto real (progressive disclosure)
    LaunchedEffect(showHint) {
        if (!showHint) hintVisible = false
    }
    val hintAlpha by animateFloatAsState(
        targetValue = if (hintVisible) 1f else 0f,
        animationSpec = tween(300, easing = EaseOut),
        label = "hintAlpha",
    )

    // move o cursor: acumulado enviado a cada 40ms (25 Hz — cursor fluido)
    // TOUCH_SENSITIVITY: fator de velocidade do cursor (0.5 = metade do dedo)
    LaunchedEffect(Unit) {
        while (true) {
            delay(40)
            val dx = (moveAcc[0] * TOUCH_SENSITIVITY).roundToInt()
            val dy = (moveAcc[1] * TOUCH_SENSITIVITY).roundToInt()
            if (dx != 0 || dy != 0) {
                onMove(dx, dy)
                if (!learnedFired) {
                    learnedFired = true
                    hintVisible = false
                    onFirstMove?.invoke()
                }
                moveAcc[0] = 0f
                moveAcc[1] = 0f
            }
        }
    }

    // rolagem: 2 dedos viram 1 seta por ciclo — funciona em qualquer
    // lista/menu/app da TV; direção natural invertida pelo usuário
    LaunchedEffect(Unit) {
        while (true) {
            delay(120)
            val sy = scrollAcc[1]
            if (abs(sy) >= 40f) {
                scrollAcc[1] -= sy.sign * 40f
                onArrow(if (sy < 0) "UP" else "DOWN")
            }
        }
    }

    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .then(if (height != null) Modifier.height(height) else Modifier.fillMaxHeight())
            .background(
                Brush.verticalGradient(listOf(Color(0xFF1E2531), Color(0xFF141922))),
                shape,
            )
            .border(1.dp, Stroke, shape)
            .pointerInput(Unit) {
                detectTapGestures { onClick() }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var twoFinger = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        if (pressed.size >= 2) {
                            if (!twoFinger) {
                                twoFinger = true // descarta o frame de transição
                            } else {
                                val dx = pressed.map { it.positionChange().x }
                                    .average().toFloat()
                                val dy = pressed.map { it.positionChange().y }
                                    .average().toFloat()
                                if (dx != 0f || dy != 0f) {
                                    scrollAcc[0] += dx
                                    scrollAcc[1] += dy
                                }
                            }
                            event.changes.forEach { it.consume() }
                        } else {
                            val ch = pressed.first()
                            val delta = ch.positionChange()
                            if (delta != Offset.Zero) {
                                moveAcc[0] += delta.x
                                moveAcc[1] += delta.y
                            }
                            ch.consume()
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (hintAlpha > 0.01f) {
            Text(
                "arraste = mover · toque = OK · 2 dedos = rolar",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF6B7480),
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(hintAlpha),
            )
        }
    }
}

// ------------------------------------------------------------------- apps

/** marca do app na pílula: texto estilizado como o wordmark oficial */
@Composable
private fun AppBrand(app: TvApp) {
    val id = app.id.lowercase()
    val title = app.title.lowercase()
    when {
        id.contains("netflix") || title.contains("netflix") -> BrandNetflix()
        id.contains("amazon") || id.contains("prime") || title.contains("prime") -> BrandPrime()
        id.contains("youtube") || title.contains("youtube") -> BrandYouTube()
        id.contains("crunchyroll") || title.contains("crunchyroll") -> Text(
            "CRUNCHYROLL",
            color = Color(0xFFF47521),
            fontWeight = FontWeight.Black,
            fontSize = 12.sp,
            letterSpacing = 1.sp,
        )
        id.contains("globoplay") || id.contains("globo") || title.contains("globoplay") -> Text(
            "globoplay",
            color = Color(0xFFF04B4B),
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
        )
        id.contains("disney") || title.contains("disney") -> Text(
            "Disney+",
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = 16.sp,
        )
        id == "max" || id.contains("hbo") || title == "max" || title.contains("hbo max") -> Text(
            "Max",
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = 17.sp,
        )
        id.contains("paramount") || title.contains("paramount") -> Text(
            "Paramount+",
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
        )
        id.contains("saimo") || title.contains("saimo") -> Text(
            "Saimo TV",
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
        )
        else -> Text(
            app.title,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFFE6EAF0),
            maxLines = 1,
        )
    }
}

// ------------------------------------------------- alternador de controle

/**
 * Segmented control "Botões │ Mágico": indicador que desliza (220ms)
 * entre os dois modos do controle.
 */
@Composable
private fun ModeSegmented(selected: Boolean, onSelect: (Boolean) -> Unit) {
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(Color(0xFF1B212B), RoundedCornerShape(22.dp))
            .border(1.dp, Stroke, RoundedCornerShape(22.dp))
    ) {
        val segWidth = maxWidth / 2
        val indicatorX by animateDpAsState(
            targetValue = if (selected) segWidth else 0.dp,
            animationSpec = tween(220, easing = EaseInOut),
            label = "segmentX",
        )
        // pílula deslizante
        Box(
            Modifier
                .offset(x = indicatorX)
                .width(segWidth)
                .fillMaxHeight(1f)
                .padding(3.dp)
                .background(buttonGradient(), RoundedCornerShape(19.dp))
        )
        Row(Modifier.fillMaxSize()) {
            SegmentCell(
                selected = !selected,
                icon = Icons.Filled.Gamepad,
                label = "Botões",
                modifier = Modifier.weight(1f),
            ) { onSelect(false) }
            SegmentCell(
                selected = selected,
                icon = Icons.Filled.TouchApp,
                label = "Touch",
                modifier = Modifier.weight(1f),
            ) { onSelect(true) }
        }
    }
}

@Composable
private fun SegmentCell(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val tint by animateFloatAsState(
        targetValue = if (selected) 1f else 0.55f,
        animationSpec = tween(180, easing = EaseOut),
        label = "segTint",
    )
    Row(
        modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = Color.White.copy(alpha = tint),
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = Color.White.copy(alpha = tint),
        )
    }
}

/** "Agora no Saimo": aparece com o Saimo na TV; toque abre o controle dele. */
@Composable
private fun SaimoAgoraCard(vm: AppViewModel) {
    val fg by vm.tv.foregroundApp.collectAsState()
    val ligada by vm.ponteConectada.collectAsState()
    val estado by vm.saimoEstado.collectAsState()
    if (fg != "com.saimo.tv" && !ligada) return
    val t = estado?.optJSONObject("tocando")
    val serie = t?.optString("serie").orEmpty()
    val titulo = if (serie.isNotEmpty()) serie else t?.optString("titulo").orEmpty()
    val vivo = t?.optBoolean("aoVivo") == true
    val detalhe = when {
        !ligada -> "Conectando…"
        t == null -> "Toque para controlar"
        vivo -> "AO VIVO"
        else -> "${mmss(t.optInt("pos"))} de ${mmss(t.optInt("dur"))}"
    }
    val cor by androidx.compose.animation.animateColorAsState(
        if (ligada) Color(0xFF7DFFB3) else Color(0xFFF5C518),
        androidx.compose.animation.core.tween(200, easing = EaseOut),
        label = "saimoStatus",
    )
    PillButton(
        onClick = { vm.openSaimoSheet() },
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        heightDp = 60.dp,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(8.dp).background(cor, androidx.compose.foundation.shape.CircleShape))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (titulo.isNotEmpty()) titulo else "Saimo TV",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    color = Color(0xFFE6EAF0),
                )
                Text(
                    detalhe,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (vivo) Color(0xFF7DFFB3) else Color(0xFF9AA3AE),
                )
            }
            Icon(
                androidx.compose.material.icons.Icons.Filled.ChevronRight,
                contentDescription = "Abrir controle do Saimo",
                tint = Color(0xFF9AA3AE),
            )
        }
    }
}
