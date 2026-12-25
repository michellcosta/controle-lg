package com.michelloliveira.controlelg.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.michelloliveira.controlelg.AppViewModel
import com.michelloliveira.controlelg.tv.TvConnectionState
import com.michelloliveira.controlelg.ui.components.hapticTap
import com.michelloliveira.controlelg.ui.components.pressScale
import com.michelloliveira.controlelg.ui.theme.Stroke
import com.michelloliveira.controlelg.ui.theme.buttonGradient

/**
 * Tela de conexão. Estados:
 * - código PIN na TV → tela "Digite o Código" (gradiente azul, igual à referência)
 * - TV já pareada desligada → botão "Ligar TV" (WOL)
 * - sem TV → descoberta SSDP + IP manual
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectScreen(vm: AppViewModel) {
    val conn by vm.tv.state.collectAsState()
    val waking by vm.waking.collectAsState()

    when {
        conn is TvConnectionState.WaitingPin -> PinEntryScreen(vm)
        waking -> WakingScreen(vm)
        else -> RegularConnectScreen(vm)
    }
}

// --------------------------------------------------------- ligando a TV

@Composable
private fun WakingScreen(vm: AppViewModel) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Filled.PowerSettingsNew,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
        )
        Text(
            "Ligando a TV…",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(top = 16.dp),
        )
        Text(
            "Enviando o comando de acordar pela rede.\nA TV demora alguns segundos para responder.",
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        Spacer(Modifier.height(28.dp))
        CircularProgressIndicator()
        Spacer(Modifier.height(32.dp))
        OutlinedButton(onClick = { vm.cancelWaking() }) {
            Text("Cancelar")
        }
        Text(
            "Dica: se nunca ligar, ative o “Quick Start+” na TV\n" +
                "(Configurações → Geral → Sistema) e tente de novo.",
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 28.dp),
        )
    }
}

// --------------------------------------------------------- código PIN na TV

@Composable
private fun PinEntryScreen(vm: AppViewModel) {
    val pinError by vm.tv.pinError.collectAsState()
    var pin by remember { mutableStateOf("") }
    val valid = pin.length == 8 && pin.all { it.isDigit() }

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A0D12), Color(0xFF141A24), Color(0xFF08090D))
                )
            )
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(28.dp)
        ) {
            Spacer(Modifier.weight(1.1f))
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = Color.White)) { append("Digite o ") }
                    withStyle(SpanStyle(color = Color(0xFFFF6B7A))) { append("Código") }
                    withStyle(SpanStyle(color = Color.White)) { append("\nmostrado na sua TV") }
                },
                fontSize = 30.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 40.dp),
            )
            Spacer(Modifier.height(44.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = { value ->
                    if (value.length <= 8 && value.all { it.isDigit() }) pin = value
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color(0x1AE5484D),
                    unfocusedContainerColor = Color(0x14FFFFFF),
                    focusedBorderColor = Color(0x99E5484D),
                    unfocusedBorderColor = Color(0x29FFFFFF),
                    cursorColor = Color(0xFFE5484D),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                ),
                textStyle = MaterialTheme.typography.headlineMedium.copy(
                    textAlign = TextAlign.Center,
                    letterSpacing = 6.sp,
                ),
            )
            pinError?.let { msg ->
                Text(
                    msg,
                    color = Color(0xFFF2B8B5),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                )
            }
            Spacer(Modifier.weight(1.4f))
            Button(
                onClick = { vm.submitPin(pin) },
                enabled = valid,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFA50034),
                    contentColor = Color.White,
                    disabledContainerColor = Color(0xFF1B212B),
                    disabledContentColor = Color(0x66FFFFFF),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
            ) {
                Text("Continuar", fontSize = 17.sp)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ------------------------------------------------------------------- padrão

@Composable
private fun RegularConnectScreen(vm: AppViewModel) {
    val conn by vm.tv.state.collectAsState()
    val discovering by vm.discovering.collectAsState()
    val found by vm.discovered.collectAsState()
    val waking by vm.waking.collectAsState()
    val view = LocalView.current

    var manualIp by remember { mutableStateOf("") }

    // sem TV pareada, procura TVs na rede ao abrir
    LaunchedEffect(Unit) {
        if (!vm.isPaired && vm.perfis.value.isEmpty()) vm.discover()
    }

    val temPerfis = vm.perfis.collectAsState().value.isNotEmpty()
    val pairedWithSaved = !temPerfis && vm.isPaired && vm.savedIp != null

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0A0D12), Color(0xFF101826)))
            )
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // badge da TV
            Box(
                Modifier
                    .size(84.dp)
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFF232B37), Color(0xFF161B24))),
                        CircleShape,
                    )
                    .border(1.dp, Color(0x14000000), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Tv,
                    contentDescription = null,
                    tint = Color(0xFFE5484D),
                    modifier = Modifier.size(40.dp),
                )
            }
            Text(
                "Controle LG",
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                modifier = Modifier.padding(top = 14.dp),
            )

        when (conn) {
            is TvConnectionState.Connecting -> {
                Spacer(Modifier.height(28.dp))
                CircularProgressIndicator()
                Text(
                    "Conectando à TV…",
                    modifier = Modifier.padding(top = 14.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFFC9D1DC),
                )
            }

            is TvConnectionState.WaitingPairing -> {
                Spacer(Modifier.height(28.dp))
                CircularProgressIndicator()
                Text(
                    "Confirme na TV",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 14.dp),
                )
                Text(
                    "Um diálogo apareceu na tela da TV.\nToque em “Sim” para parear este celular.",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFC9D1DC),
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            is TvConnectionState.Failed -> {
                val failure = conn as TvConnectionState.Failed
                Spacer(Modifier.height(26.dp))
                Text(
                    failure.message,
                    color = Color(0xFFF2B8B5),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { vm.connectToSaved() },
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF1B212B),
                            contentColor = Color(0xFFE6EAF0),
                        ),
                    ) {
                        Text("Tentar de novo")
                    }
                    OutlinedButton(
                        onClick = { vm.forgetTv() },
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Text("Trocar de TV")
                    }
                }
            }

            TvConnectionState.Connected -> Unit
            TvConnectionState.WaitingPin -> Unit
            TvConnectionState.Disconnected -> {
                Spacer(Modifier.height(28.dp))
                if (pairedWithSaved) {
                    Text(
                        "TV desligada",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFC9D1DC),
                    )
                    Button(
                        onClick = {
                            view.hapticTap()
                            vm.powerOn()
                        },
                        enabled = !waking,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFA50034),
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(top = 14.dp),
                    ) {
                        if (waking) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (waking) "Ligando a TV…" else "Ligar TV", fontSize = 16.sp)
                    }
                    TextButton(
                        onClick = { vm.forgetTv() },
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Text("Trocar de TV", color = Color(0xFF8B96A5))
                    }
                    Text(
                        "Se não ligar: na TV, ative “Inicialização rápida (Quick Start+)”\n" +
                            "em Configurações → Geral → Sistema. Sem ela a TV dorme\n" +
                            "profundo e nenhum app consegue acordá-la pela rede.",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF6B7480),
                        modifier = Modifier.padding(top = 26.dp),
                    )
                } else {
                    TvsSalvasLista(vm)
                    DiscoverySection(
                        vm = vm,
                        discovering = discovering,
                        found = found.filter { vm.perfilDa(it) == null },
                        soSalvas = found.isNotEmpty(),
                        manualIp = manualIp,
                        onManualIpChange = { manualIp = it },
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun DiscoverySection(
    vm: AppViewModel,
    discovering: Boolean,
    /** TVs novas (as salvas aparecem na lista de cima) */
    found: List<com.michelloliveira.controlelg.tv.DiscoveredTv>,
    /** alguma TV respondeu, mesmo que já salva */
    soSalvas: Boolean,
    manualIp: String,
    onManualIpChange: (String) -> Unit,
) {
    val erro by vm.erroBusca.collectAsState()
    if (discovering) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 14.dp)) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(12.dp))
            Text(
                "Procurando TVs na rede…",
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFFC9D1DC),
            )
        }
    } else if (found.isEmpty()) {
        Text(
            erro ?: if (soSalvas) {
                "Nenhuma TV nova encontrada.\nSó respondeu TV que você já salvou."
            } else {
                "Nenhuma TV encontrada.\nVerifique se a TV está ligada e na mesma Wi-Fi do celular.\n" +
                    "O app controla só TVs LG com webOS."
            },
            modifier = Modifier.padding(top = 14.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFC9D1DC),
        )
        OutlinedButton(onClick = { vm.discover() }, modifier = Modifier.padding(top = 12.dp)) {
            Text("Procurar de novo")
        }
    }
    // cada TV aparece assim que responde, mesmo com a busca ainda rodando
    if (found.isNotEmpty()) {
        Text(
            "TVs encontradas",
            style = MaterialTheme.typography.titleMedium,
            color = Color(0xFFC9D1DC),
            modifier = Modifier.padding(top = 8.dp),
        )
        found.forEach { tvFound ->
            val interaction = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .pressScale(interaction, 0.97f)
                    .background(buttonGradient(), RoundedCornerShape(20.dp))
                    .border(1.dp, Stroke, RoundedCornerShape(20.dp))
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                    ) {
                        vm.connectTo(tvFound.ip)
                    }
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Tv,
                        contentDescription = null,
                        tint = Color(0xFFE5484D),
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            tvFound.nome ?: "TV LG webOS",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                        )
                        Text(
                            tvFound.ip,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF9AA3AE),
                        )
                    }
                }
            }
        }
        if (!discovering) {
            TextButton(onClick = { vm.discover() }, modifier = Modifier.padding(top = 8.dp)) {
                Text("Procurar de novo", color = Color(0xFF8B96A5))
            }
        }
    }

    Spacer(Modifier.height(26.dp))
    Text(
        "Ou informe o IP da TV",
        style = MaterialTheme.typography.bodyMedium,
        color = Color(0xFF8B96A5),
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 8.dp),
    ) {
        OutlinedTextField(
            value = manualIp,
            onValueChange = onManualIpChange,
            modifier = Modifier.weight(1f),
            placeholder = { Text("192.168.0.10") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
        )
        Spacer(Modifier.width(10.dp))
        Button(
            onClick = { if (manualIp.isNotBlank()) vm.connectTo(manualIp) },
            enabled = manualIp.isNotBlank(),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF1B212B),
                contentColor = Color(0xFFE6EAF0),
            ),
        ) {
            Text("Conectar")
        }
    }
}
