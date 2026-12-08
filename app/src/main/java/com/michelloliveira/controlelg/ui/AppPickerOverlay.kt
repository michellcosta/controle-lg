package com.michelloliveira.controlelg.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import com.michelloliveira.controlelg.ui.components.PillButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.michelloliveira.controlelg.AppViewModel
import com.michelloliveira.controlelg.ui.theme.Stroke
import com.michelloliveira.controlelg.ui.theme.buttonGradient

/**
 * Seletor dos apps favoritos da home: lista todos os apps instalados na TV;
 * toque marca/desmarca (máximo 3, ordem = ordem das pílulas).
 */
@Composable
fun AppPickerOverlay(vm: AppViewModel) {
    val apps by vm.apps.collectAsState()
    val selected by vm.pickerSelected.collectAsState()
    val ordem = selected.toList()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
            .padding(top = 6.dp, bottom = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.closeAppPicker() }) {
                Icon(Icons.Filled.Close, contentDescription = "Fechar sem salvar")
            }
            Column(Modifier.weight(1f)) {
                Text("Apps da barra inicial", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Até 3 · o número é a ordem na tela",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF9AA3AE),
                )
            }
            Text(
                "${ordem.size}/3",
                style = MaterialTheme.typography.labelLarge,
                color = if (ordem.size >= 3) Color(0xFF7DFFB3) else Color(0xFF9AA3AE),
                modifier = Modifier.padding(end = 8.dp),
            )
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 8.dp),
        ) {
            itemsIndexed(apps, key = { _, app -> app.id }, contentType = { _, _ -> "app" }) { _, app ->
                val posicao = ordem.indexOf(app.id)
                val isSelected = posicao >= 0
                val forma = RoundedCornerShape(18.dp)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(buttonGradient(), forma)
                        .border(1.dp, Stroke, forma)
                        .clickable { vm.togglePickerApp(app.id) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // ícone quadrado dentro de um quadrado arredondado: nada vaza para fora da moldura
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x14FFFFFF)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(
                            model = app.icon,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(44.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(
                        app.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(12.dp))
                    Box(
                        Modifier
                            .size(28.dp)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                CircleShape,
                            )
                            .border(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else Color(0x33FFFFFF),
                                CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Text(
                                "${posicao + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        PillButton(
            onClick = { if (ordem.isNotEmpty()) vm.savePickerApps() },
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (ordem.isNotEmpty()) 1f else 0.45f),
            heightDp = 52.dp,
        ) {
            Text("Salvar favoritos", style = MaterialTheme.typography.labelLarge, color = Color(0xFFE6EAF0))
        }
    }
}
