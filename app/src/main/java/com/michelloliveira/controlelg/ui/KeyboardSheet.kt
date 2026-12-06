package com.michelloliveira.controlelg.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.michelloliveira.controlelg.AppViewModel
import com.michelloliveira.controlelg.tv.TvConnectionState
import com.michelloliveira.controlelg.ui.components.hapticTap

/** Conteúdo do bottom sheet "Digitar na TV" */
@Composable
fun KeyboardSheetContent(vm: AppViewModel) {
    val conn by vm.tv.state.collectAsState()
    val connected = conn is TvConnectionState.Connected
    val imeFocus by vm.tv.imeFocus.collectAsState()

    KeyboardSheet(
        connected = connected,
        imeFocus = imeFocus,
        onInsert = { vm.insertTvText(it) },
        onDelete = { vm.deleteTvChars(it) },
        onEnter = { vm.submitTvEnter() },
        header = {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(32.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { vm.closeKeyboardSheet() }) {
                    Icon(Icons.Filled.Keyboard, contentDescription = "Fechar teclado")
                }
                Text(
                    "Digitar na TV — ao vivo",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        },
    )
}

/**
 * Digitação AO VIVO: cada caractere digitado no celular aparece na hora no
 * campo em foco da TV (insert/delete incremental). Enter submete a busca.
 */
@Composable
fun KeyboardSheet(
    connected: Boolean,
    imeFocus: Boolean?,
    onInsert: (String) -> Unit,
    onDelete: (Int) -> Unit,
    onEnter: () -> Unit,
    header: @Composable () -> Unit,
) {
    val view = LocalView.current
    val buzz: () -> Unit = { view.hapticTap() }
    var text by remember { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp)
    ) {
        header()
        // banner de foco: mostra em tempo real se há campo de texto ativo na TV
        Row(
            Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val dotColor = when (imeFocus) {
                true -> Color(0xFF3DBE5B)
                false -> Color(0xFFF5C518)
                null -> Color(0xFF6B7480)
            }
            Box(Modifier.size(8.dp).background(dotColor, CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(
                when (imeFocus) {
                    true -> "Campo de texto ativo na TV — pode digitar"
                    false -> "Abra um campo de texto na TV para começar"
                    null -> "Estado do campo na TV desconhecido"
                },
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFC9D1DC),
            )
        }
        OutlinedTextField(
            value = text,
            onValueChange = { new ->
                val old = text
                text = new
                // digitação ao vivo: envia só o delta para a TV
                when {
                    new.length > old.length && new.startsWith(old) ->
                        onInsert(new.substring(old.length))
                    new.length < old.length && old.startsWith(new) ->
                        onDelete(old.length - new.length)
                    else -> {
                        // colagem/substituição: apaga tudo e insere o novo
                        onDelete(old.length)
                        if (new.isNotEmpty()) onInsert(new)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = connected,
            placeholder = { Text("O texto aparece na TV ao digitar…") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    buzz()
                    onEnter()
                }
            ),
            trailingIcon = {
                IconButton(
                    onClick = {
                        buzz()
                        // o texto local acompanha o apagado na TV (sem dessincronizar)
                        if (text.isNotEmpty()) text = text.dropLast(1)
                        onDelete(1)
                    },
                    enabled = connected,
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Backspace,
                        contentDescription = "Apagar 1 letra na TV",
                    )
                }
            },
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // botão Enter
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = connected,
                    ) { buzz(); onEnter() },
            ) {
                Row(
                    Modifier.align(Alignment.CenterVertically),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Enter na TV", color = Color.White)
                }
            }
        }
        Text(
            "Dica: abra um campo de busca na TV (YouTube, NX Connect…) e digite aqui — o texto entra ao vivo.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}
