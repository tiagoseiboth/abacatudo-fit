package com.abacatudo.fit.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.abacatudo.fit.domain.model.ThemeMode

val LocalAbacatudoFitColors = staticCompositionLocalOf { AvocadoFitLightExtras }

@Composable
fun AbacatudoFitTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (isDark) AvocadoDarkColors else AvocadoLightColors
    val extras = if (isDark) AvocadoFitDarkExtras else AvocadoFitLightExtras

    CompositionLocalProvider(LocalAbacatudoFitColors provides extras) {
        MaterialTheme(
            colorScheme = colors,
            typography = AbacatudoFitTypography,
            content = content,
        )
    }
}
