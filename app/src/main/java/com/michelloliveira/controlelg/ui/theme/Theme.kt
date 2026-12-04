package com.michelloliveira.controlelg.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ---------------------------------------------------------------- paleta

val LgRed = Color(0xFFA50034)
val BgDark = Color(0xFF0A0D12)
val SurfaceDark = Color(0xFF141922)

/** tom mais claro do degradê das superfícies (topo) */
val SurfaceTop = Color(0xFF232B37)
/** tom mais escuro do degradê (base) */
val SurfaceBottom = Color(0xFF161B24)

/** traço sutil de 1px nas superfícies (luz de borda) */
val Stroke = Color(0x0DFFFFFF)

// ------------------------------------------------------------- motion
// Curvas próprias (design engineering): ease-out forte para entradas,
// ease-in-out enfático para movimento em tela. Nada de ease-in.

val EaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
val EaseInOut = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)

/** resposta ao toque: rápida, quase sem overshoot */
fun <T> pressSpring() = spring<T>(
    dampingRatio = 0.6f,
    stiffness = Spring.StiffnessMediumLow * 2.2f,
)

/** entrada de elementos: assentamento suave */
fun <T> enterSpring() = spring<T>(
    dampingRatio = 0.85f,
    stiffness = Spring.StiffnessMediumLow,
)

/** degradê vertical padrão dos botões (dá profundidade sem sombra dura) */
fun buttonGradient(): Brush =
    Brush.verticalGradient(listOf(SurfaceTop, SurfaceBottom))

// ---------------------------------------------------------------- tema

private val DarkScheme = darkColorScheme(
    primary = LgRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF7A0027),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFFB0BEC5),
    background = BgDark,
    onBackground = Color(0xFFE6EAF0),
    surface = BgDark,
    onSurface = Color(0xFFE6EAF0),
    surfaceVariant = SurfaceDark,
    onSurfaceVariant = Color(0xFF9AA3AE),
    outline = Color(0xFF3A414C),
)

@Composable
fun ControleLGTheme(content: @Composable () -> Unit) {
    // App sempre escuro — controle de TV fica melhor no escuro
    isSystemInDarkTheme()
    MaterialTheme(colorScheme = DarkScheme, content = content)
}

/** fundo base do app */
@Composable
fun AppBackground(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(BgDark)
    ) { content() }
}
