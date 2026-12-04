package com.michelloliveira.controlelg.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.michelloliveira.controlelg.AppViewModel

/**
 * Sheet de ações do Saimo TV: canal ao vivo por nome, ficha de filme/série
 * e busca já digitada — via params do launch do webOS.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaimoSheetContent(vm: AppViewModel) {
    val error by vm.saimoError.collectAsState()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val buzz: () -> Unit = { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove) }

    var canal by remember { mutableStateOf("") }
    var titulo by remember { mutableStateOf("") }
    var tipo by remember { mutableStateOf("series") }
    var busca by remember { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text("Saimo TV", style = MaterialTheme.typography.titleMedium)

        // ------------------------------------------ canal ao vivo por nome
        OutlinedTextField(
            value = canal,
            onValueChange = { canal = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Canal ao vivo") },
            placeholder = { Text("Ex.: Band, Globo, SBT…") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
                onDone = { if (canal.isNotBlank()) vm.saimoAbrirCanal(canal.trim()) },
            ),
        )
        Button(
            onClick = { buzz(); vm.saimoAbrirCanal(canal.trim()) },
            enabled = canal.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Assistir canal")
        }

        // ------------------------------------------ título (filme ou série)
        OutlinedTextField(
            value = titulo,
            onValueChange = { titulo = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Filme ou série") },
            placeholder = { Text("Ex.: VisionQuest") },
            singleLine = true,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = tipo == "movie",
                onClick = { tipo = "movie" },
                label = { Text("Filme") },
            )
            FilterChip(
                selected = tipo == "series",
                onClick = { tipo = "series" },
                label = { Text("Série") },
            )
        }
        Button(
            onClick = { buzz(); vm.saimoAbrirTitulo(titulo.trim(), tipo) },
            enabled = titulo.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Abrir título")
        }

        // ------------------------------------------ busca já digitada
        OutlinedTextField(
            value = busca,
            onValueChange = { busca = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Buscar no Saimo") },
            placeholder = { Text("Ex.: patrulha canina") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Search,
            ),
            keyboardActions = KeyboardActions(
                onSearch = { if (busca.isNotBlank()) vm.saimoBuscar(busca.trim()) },
            ),
        )
        Button(
            onClick = { buzz(); vm.saimoBuscar(busca.trim()) },
            enabled = busca.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Buscar")
        }

        error?.let { msg ->
            Text(
                msg,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Text(
            "Dica: com o Saimo fechado, funciona na versão atual da TV. " +
                "Com o Saimo aberto, requer o Saimo 2.1.4+.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
