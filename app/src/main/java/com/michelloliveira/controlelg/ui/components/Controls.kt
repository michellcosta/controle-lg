package com.michelloliveira.controlelg.ui.components

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.michelloliveira.controlelg.ui.theme.EaseOut
import com.michelloliveira.controlelg.ui.theme.Stroke
import com.michelloliveira.controlelg.ui.theme.buttonGradient
import kotlinx.coroutines.delay

// ------------------------------------------------------- resposta ao toque

/**
 * Vibração no toque: `View.performHapticFeedback(VIRTUAL_KEY)` — o mesmo
 * efeito dos botões nativos do Android (padrão recomendado na doc oficial
 * de haptics). Respeita a configuração "feedback de toque" do usuário e
 * dispensa a permissão VIBRATE.
 */
fun View.hapticTap() {
    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
}

/** Vibra no toque — para componentes com animação de press própria (OK, setas). */
@Composable
fun pressHaptic(interactionSource: MutableInteractionSource) {
    val view = LocalView.current
    val pressed by interactionSource.collectIsPressedAsState()
    LaunchedEffect(pressed) {
        if (pressed) view.hapticTap()
    }
}

/**
 * Tempo ÚNICO de toda resposta ao toque do app (escala, brilho, quadrante do D-pad).
 * Entra rápido (90 ms) para o botão "agarrar" no dedo na hora e volta mais devagar
 * (200 ms), sempre com ease-out forte. Sem mola: em botão que se repete (volume, canal,
 * setas) quicar cansa e atrasa o próximo toque.
 */
fun pressSpec(pressed: Boolean): androidx.compose.animation.core.AnimationSpec<Float> =
    tween(if (pressed) 90 else 200, easing = EaseOut)

/**
 * Pressionado "para os olhos": um toque rápido solta em ~60 ms, antes de a animação de 90 ms
 * chegar ao fim — o botão mal se mexia. Segura o estado por mais um instante depois de soltar.
 */
@Composable
fun pressedVisivel(interactionSource: MutableInteractionSource): Boolean {
    val pressed by interactionSource.collectIsPressedAsState()
    var segurando by remember { mutableStateOf(false) }
    LaunchedEffect(pressed) {
        if (pressed) {
            segurando = true
        } else {
            delay(90)
            segurando = false
        }
    }
    return pressed || segurando
}

/**
 * Feedback de pressão: o elemento encolhe quando pressionado e volta suave
 * — e dispara a vibração nativa de botão.
 */
@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f,
    hapticOnPress: Boolean = true,
): Modifier {
    if (hapticOnPress) pressHaptic(interactionSource)
    val pressed = pressedVisivel(interactionSource)
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = pressSpec(pressed),
        label = "pressScale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Intensidade ÚNICA do brilho de toque: igual em volume, canal, D-pad, pílulas… */
const val PressGlowAlpha = 0.16f

/**
 * Brilho branco ao pressionar: overlay animado (alpha 0 → maxAlpha em 100ms)
 * — o botão "acende" em branco sob o dedo e apaga ao soltar.
 * O shape acompanha o botão (círculo, pílula…).
 */
@Composable
fun PressGlow(
    interactionSource: MutableInteractionSource,
    modifier: Modifier = Modifier,
    maxAlpha: Float = PressGlowAlpha,
    shape: Shape = CircleShape,
) {
    val pressed = pressedVisivel(interactionSource)
    val alpha by animateFloatAsState(
        targetValue = if (pressed) maxAlpha else 0f,
        animationSpec = pressSpec(pressed),
        label = "pressGlow",
    )
    Box(modifier.background(Color.White.copy(alpha = alpha), shape))
}

/**
 * Botão circular premium: degradê vertical + traço de borda de 1px +
 * press scale + haptics. `indication = null` porque o feedback é o scale.
 */
@Composable
fun CircleButton(
    sizeDp: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pressedScale: Float = 0.94f,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = CircleShape
    Box(
        modifier
            .size(sizeDp)
            .pressScale(interaction, pressedScale)
            .background(buttonGradient(), shape)
            .border(1.dp, Stroke, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
            ) {
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        PressGlow(interaction, Modifier.matchParentSize(), shape = shape)
        content()
    }
}

/** Pílula premium (largura flexível) com o mesmo acabamento. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun PillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    heightDp: Dp = 56.dp,
    pressedScale: Float = 0.97f,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(20.dp)
    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = interaction,
            indication = null,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        Modifier.clickable(
            interactionSource = interaction,
            indication = null,
            onClick = onClick,
        )
    }
    Box(
        modifier
            .height(heightDp)
            .pressScale(interaction, pressedScale)
            .background(buttonGradient(), shape)
            .border(1.dp, Stroke, shape)
            .then(clickModifier),
        contentAlignment = Alignment.Center,
    ) {
        PressGlow(interaction, Modifier.matchParentSize(), shape = shape)
        content()
    }
}

// ----------------------------------------------------- entrada em cascata

/**
 * Entrada em cascata: alpha 0→1 + translateY sutil, com atraso crescente
 * por item (30–60ms). Decoração — nunca bloqueia interação.
 */
@Composable
fun StaggerIn(index: Int, content: @Composable () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((index * 45).coerceAtMost(240).toLong())
        shown = true
    }
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(280, easing = EaseOut),
        label = "stagger",
    )
    Box(
        Modifier
            .graphicsLayer {
                alpha = progress
                translationY = (1f - progress) * 10f
            }
    ) { content() }
}

// -------------------------------------------------------- marcas vetoriais

/** NETFLIX: tipografia condensada pesada no vermelho da marca. */
@Composable
fun BrandNetflix(fontSize: Float = 17f) {
    Text(
        "NETFLIX",
        color = Color(0xFFE50914),
        fontWeight = FontWeight.Black,
        letterSpacing = 1.2.sp,
        fontSize = fontSize.sp,
    )
}

/** prime video: "prime" ciano + "video" claro + sorriso da marca desenhado. */
@Composable
fun BrandPrime() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row {
            Text("prime", color = Color(0xFF33B1E7), fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.width(3.dp))
            Text("video", color = Color(0xFFDCE4F0), fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        Canvas(Modifier.size(width = 52.dp, height = 9.dp)) {
            val w = size.width
            val h = size.height
            val smile = Path().apply {
                moveTo(w * 0.06f, h * 0.15f)
                quadraticBezierTo(w * 0.42f, h * 1.5f, w * 0.88f, h * 0.35f)
            }
            drawPath(
                smile,
                color = Color(0xFF33B1E7),
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
            )
            // ponta do sorriso (setinha subindo)
            val tip = Path().apply {
                moveTo(w * 0.88f, h * 0.35f)
                quadraticBezierTo(w * 0.95f, h * 0.22f, w * 0.97f, h * 0.1f)
            }
            drawPath(
                tip,
                color = Color(0xFF33B1E7),
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
}

/** YouTube: badge de play vermelho + wordmark. */
@Composable
fun BrandYouTube() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(width = 26.dp, height = 18.dp)
                .background(
                    Color(0xFFE62117),
                    RoundedCornerShape(5.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            // triângulo do play
            Canvas(Modifier.size(8.dp, 9.dp)) {
                val path = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, size.height / 2f)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(path, Color.White)
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(
            "YouTube",
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
        )
    }
}
