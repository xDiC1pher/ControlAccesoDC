package com.datacenter.controlacceso.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/* Tema corporativo oscuro para el Centro de Datos */
private val DarkColorScheme = darkColorScheme(
    primary = CianOperativo,
    secondary = CianOperativo,
    tertiary = VerdeSeguro,
    background = FondoOscuro,
    surface = SuperficieTarjeta,
    surfaceVariant = SuperficieVariante,
    onPrimary = FondoOscuro,
    onSecondary = FondoOscuro,
    onBackground = TextoClaro,
    onSurface = TextoClaro,
    onSurfaceVariant = TextoClaro,
    error = RojoLockdown
)

/* El tema claro se mantiene de forma transitoria aunque se forzara DarkMode */
private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40
)

@Composable
fun ControlAccesoDCTheme(
    darkTheme: Boolean = true, /* Forzado oscuro corporativo por defecto */
    dynamicColor: Boolean = false, /* Desactivado por defecto (identidad estricta) */
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
