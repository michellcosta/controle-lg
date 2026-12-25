package com.michelloliveira.controlelg.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.michelloliveira.controlelg.AppViewModel
import com.michelloliveira.controlelg.tv.TvConnectionState
import com.michelloliveira.controlelg.ui.components.PillButton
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
                    .height(40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Keyboard, contentDescription = null, tint = Color(0xFF9AA3AE), modifier = Modifier.padding(end = 10.dp))
                Text(
                    "Digitar na TV",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFE6EAF0),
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
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color(0xFF141922),
                unfocusedContainerColor = Color(0xFF141922),
                disabledContainerColor = Color(0xFF141922),
                focusedBorderColor = Color(0x33FFFFFF),
                unfocusedBorderColor = Color(0x14FFFFFF),
                cursorColor = Color.White,
                focusedTextColor = Color(0xFFE6EAF0),
                unfocusedTextColor = Color(0xFFE6EAF0),
            ),
            placeholder = { Text("O texto aparece na TV ao digitar…", color = Color(0xFF9AA3AE)) },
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
                        tint = Color(0xFF9AA3AE),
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
            PillButton(
                onClick = { if (connected) { buzz(); onEnter() } },
                modifier = Modifier.weight(1f).alpha(if (connected) 1f else 0.4f),
                heightDp = 52.dp,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = Color(0xFFE6EAF0), modifier = Modifier.size(20.dp))
                    Text("Enter na TV", style = MaterialTheme.typography.labelLarge, color = Color(0xFFE6EAF0))
                }
            }
        }
        Text(
            "Dica: abra um campo de busca na TV (YouTube, NX Connect…) e digite aqui — o texto entra ao vivo.",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF9AA3AE),
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}
