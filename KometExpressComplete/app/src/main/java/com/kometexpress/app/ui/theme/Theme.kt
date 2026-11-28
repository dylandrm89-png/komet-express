package com.kometexpress.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val KometColorScheme = darkColorScheme(
    primary = Gold,
    onPrimary = DarkBlue,
    secondary = GoldLight,
    onSecondary = DarkBlue,
    background = DarkBlue,
    onBackground = White,
    surface = DarkBlueLight,
    onSurface = White,
    error = ErrorRed,
    onError = White
)

@Composable
fun KometExpressTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KometColorScheme,
        content = content
    )
}

/** Colores compartidos para todos los campos de texto de la app. */
@Composable
fun kometFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Gold,
    unfocusedBorderColor = GrayText,
    focusedLabelColor = Gold,
    unfocusedLabelColor = GrayText,
    cursorColor = Gold,
    focusedTextColor = White,
    unfocusedTextColor = White
)
