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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.michelloliveira.controlelg.AppViewModel
import com.michelloliveira.controlelg.ui.components.pressScale
import com.michelloliveira.controlelg.ui.theme.Stroke
import com.michelloliveira.controlelg.ui.theme.buttonGradient

/**
 * Bottom sheet "1 2 3": teclado numérico com botões coloridos, todos do
 * mesmo tamanho e na linguagem visual do app (degradê + borda de luz +
 * cantos de 20dp + press scale), alinhados por fileira.
 */
@Composable
fun NumberSheetContent(vm: AppViewModel) {
    val haptic = LocalHapticFeedback.current
    val buzz: () -> Unit = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // fileira 1: 1 2 3 + vermelho
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            NumberKey("1", Modifier.weight(1f)) { buzz(); vm.sendButton("1") }
            NumberKey("2", Modifier.weight(1f)) { buzz(); vm.sendButton("2") }
            NumberKey("3", Modifier.weight(1f)) { buzz(); vm.sendButton("3") }
            ColorKey(Color(0xFFE5484D), Modifier.weight(1f)) { buzz(); vm.sendButton("RED") }
        }
        // fileira 2: 4 5 6 + verde
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            NumberKey("4", Modifier.weight(1f)) { buzz(); vm.sendButton("4") }
            NumberKey("5", Modifier.weight(1f)) { buzz(); vm.sendButton("5") }
            NumberKey("6", Modifier.weight(1f)) { buzz(); vm.sendButton("6") }
            ColorKey(Color(0xFF3DBE5B), Modifier.weight(1f)) { buzz(); vm.sendButton("GREEN") }
        }
        // fileira 3: 7 8 9 + amarelo
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            NumberKey("7", Modifier.weight(1f)) { buzz(); vm.sendButton("7") }
            NumberKey("8", Modifier.weight(1f)) { buzz(); vm.sendButton("8") }
            NumberKey("9", Modifier.weight(1f)) { buzz(); vm.sendButton("9") }
            ColorKey(Color(0xFFF5C518), Modifier.weight(1f)) { buzz(); vm.sendButton("YELLOW") }
        }
        // fileira 4: 0 centralizado + azul
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Spacer(Modifier.weight(1f))
            NumberKey("0", Modifier.weight(1f)) { buzz(); vm.sendButton("0") }
            Spacer(Modifier.weight(1f))
            ColorKey(Color(0xFF4E7CF6), Modifier.weight(1f)) { buzz(); vm.sendButton("BLUE") }
        }
    }
}

/** Tecla numérica: mesma pílula premium do controle (degradê + borda) */
@Composable
private fun NumberKey(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier
            .height(58.dp)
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
        Text(
            label,
            style = MaterialTheme.typography.titleLarge,
            color = Color(0xFFE6EAF0),
        )
    }
}

/** Tecla colorida: mesmo tamanho e formato, preenchida com a cor */
@Composable
private fun ColorKey(color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier
            .height(58.dp)
            .pressScale(interaction, 0.93f)
            .background(color, shape)
            .border(1.dp, Stroke, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {}
}
