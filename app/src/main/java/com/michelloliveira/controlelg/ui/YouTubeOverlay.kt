package com.michelloliveira.controlelg.ui

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.michelloliveira.controlelg.AppViewModel
import com.michelloliveira.controlelg.ui.components.PillButton
import com.michelloliveira.controlelg.ui.components.hapticTap
import com.michelloliveira.controlelg.ui.theme.Stroke
import com.michelloliveira.controlelg.ui.theme.buttonGradient

/**
 * Overlay: YouTube na TV — pareamento por código (Lounge), pesquisa por voz
 * e busca in-app com resultados que tocam na TV com um toque.
 */
@Composable
fun YouTubeOverlay(vm: AppViewModel) {
    val paired by vm.ytPaired.collectAsState()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.closeYouTubeOverlay() }) {
                Icon(Icons.Filled.Close, contentDescription = "Fechar", tint = YtTexto)
            }
            Text("YouTube na TV", style = MaterialTheme.typography.titleLarge, color = YtTexto)
        }

        if (!paired) {
            PairingSection(vm)
        } else {
            VoiceSearchSection(vm)
            Spacer(Modifier.height(18.dp))
            PillButton(onClick = { vm.unpairYouTube() }, modifier = Modifier.fillMaxWidth(), heightDp = 48.dp) {
                Text("Desvincular do YouTube da TV", style = MaterialTheme.typography.labelLarge, color = YtSuave)
            }
        }
    }
}

// --------------------------------------------------------- pareamento

@Composable
private fun PairingSection(vm: AppViewModel) {
    val busy by vm.ytPairingBusy.collectAsState()
    val error by vm.ytError.collectAsState()
    var code by remember { mutableStateOf("") }

    Spacer(Modifier.height(12.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .background(buttonGradient(), RoundedCornerShape(20.dp))
            .border(1.dp, Stroke, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Vincule o app ao YouTube da TV, sem teclado virtual", style = MaterialTheme.typography.titleSmall, color = YtTexto)
        YtPasso(1, "Abra o YouTube na TV")
        YtPasso(2, "Configurações do app → “Vincular com código da TV”")
        YtPasso(3, "Digite aqui o código de 12 dígitos")
    }
    OutlinedTextField(
        value = code,
        onValueChange = { v -> if (v.length <= 12 && v.all { it.isDigit() }) code = v },
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
        placeholder = { Text("123 456 789 012", color = YtSuave) },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        colors = ytCampoCores(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        enabled = !busy,
    )
    val podeVincular = !busy && code.length >= 6
    PillButton(
        onClick = { if (podeVincular) vm.pairYouTube(code) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .alpha(if (podeVincular || busy) 1f else 0.4f),
        heightDp = 52.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            Text("Vincular", style = MaterialTheme.typography.labelLarge, color = YtTexto)
        }
    }
    error?.let { msg ->
        Text(
            msg,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

// ------------------------------------------- voz + busca + resultados

@Composable
private fun VoiceSearchSection(vm: AppViewModel) {
    val loungeConnected by vm.lounge.connected.collectAsState()
    val apiKey by vm.ytApiKey.collectAsState()
    val searching by vm.ytSearching.collectAsState()
    val results by vm.ytResults.collectAsState()
    val error by vm.ytError.collectAsState()
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current

    var query by remember { mutableStateOf("") }
    var keyDraft by remember { mutableStateOf(null as String?) }

    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val spoken = res.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            query = spoken
            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
            vm.searchYouTube(spoken)
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        val dotColor = if (loungeConnected) Color(0xFF3DBE5B) else Color(0xFF6B7480)
        Box(Modifier.size(9.dp).background(dotColor, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(
            if (loungeConnected) "Conectado ao YouTube da TV" else "Aguardando conexão…",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFC9D1DC),
        )
    }

    Spacer(Modifier.height(16.dp))

    // ------------------------------------------------- busca por voz
    PillButton(
        onClick = {
            view.hapticTap()
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale o que procurar no YouTube")
            }
            try {
                speechLauncher.launch(intent)
            } catch (_: android.content.ActivityNotFoundException) {
                // celular sem app de reconhecimento de voz (crashava aqui)
                vm.ytError.value = "Nenhum serviço de voz instalado neste celular"
            }
        },
        modifier = Modifier.fillMaxWidth(),
        heightDp = 56.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Mic, contentDescription = null, tint = YtTexto)
            Text("Buscar falando", style = MaterialTheme.typography.labelLarge, color = YtTexto)
        }
    }

    Spacer(Modifier.height(10.dp))

    // ------------------------------------------------- busca por texto
    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("ou digite o que procurar…", color = YtSuave) },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        colors = ytCampoCores(),
        enabled = !searching,
    )
    val podeBuscar = !searching && query.isNotBlank()
    PillButton(
        onClick = { if (podeBuscar) vm.searchYouTube(query) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .alpha(if (podeBuscar || searching) 1f else 0.4f),
        heightDp = 52.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (searching) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            Text("Buscar", style = MaterialTheme.typography.labelLarge, color = YtTexto)
        }
    }

    // ------------------------------------------ chave da API (uma vez)
    if (apiKey.isEmpty()) {
        val effective = keyDraft ?: ""
        Text(
            "Para buscar, cole sua chave gratuita da YouTube Data API " +
                "(console.cloud.google.com → ativar “YouTube Data API v3” → criar credencial “Chave de API”).",
            style = MaterialTheme.typography.bodySmall,
            color = YtSuave,
            modifier = Modifier.padding(top = 14.dp),
        )
        OutlinedTextField(
            value = effective,
            onValueChange = { keyDraft = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            placeholder = { Text("AIza…", color = YtSuave) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = ytCampoCores(),
        )
        PillButton(
            onClick = { if (effective.isNotBlank()) vm.setYtApiKey(effective) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .alpha(if (effective.isNotBlank()) 1f else 0.4f),
            heightDp = 48.dp,
        ) {
            Text("Salvar chave", style = MaterialTheme.typography.labelLarge, color = YtTexto)
        }
    } else if (!results.isEmpty() || searching) {
        // ---------------------------------------------- resultados
        Text(
            "Toque para tocar na TV:",
            style = MaterialTheme.typography.labelMedium,
            color = YtSuave,
            modifier = Modifier.padding(top = 6.dp),
        )
        results.forEach { r ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable {
                        view.hapticTap()
                        vm.playVideoOnTv(r.videoId)
                    }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = r.thumb,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 96.dp, height = 54.dp)
                        .clip(RoundedCornerShape(8.dp)),
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        r.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = YtTexto,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (r.channel.isNotEmpty()) {
                        Text(
                            r.channel,
                            style = MaterialTheme.typography.labelSmall,
                            color = YtSuave,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    error?.let { msg ->
        Text(
            msg,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
        )
    }
}

private val YtTexto = Color(0xFFE6EAF0)
private val YtSuave = Color(0xFF9AA3AE)

@Composable
private fun ytCampoCores() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Color(0xFF141922),
    unfocusedContainerColor = Color(0xFF141922),
    disabledContainerColor = Color(0xFF141922),
    focusedBorderColor = Color(0x33FFFFFF),
    unfocusedBorderColor = Color(0x14FFFFFF),
    cursorColor = Color.White,
    focusedTextColor = YtTexto,
    unfocusedTextColor = YtTexto,
    disabledTextColor = YtSuave,
)

@Composable
private fun YtPasso(n: Int, texto: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier.size(22.dp).background(Color(0xFF2A3342), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("$n", style = MaterialTheme.typography.labelSmall, color = YtTexto)
        }
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = YtTexto)
    }
}
