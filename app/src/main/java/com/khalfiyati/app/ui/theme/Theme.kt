package com.khalfiyati.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val TealDeep = Color(0xFF0F4C5C)
private val TealMid = Color(0xFF2A9D8F)
private val TealSoft = Color(0xFF83C5BE)
private val AmberWarm = Color(0xFFE9C46A)
private val CoralAccent = Color(0xFFE76F51)

private val LightColors = lightColorScheme(
    primary = TealDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD0ECF0),
    onPrimaryContainer = Color(0xFF072B35),
    secondary = TealMid,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD7F2EE),
    onSecondaryContainer = Color(0xFF0A3A34),
    tertiary = AmberWarm,
    onTertiary = Color(0xFF332600),
    background = Color(0xFFF6F9FA),
    onBackground = Color(0xFF102026),
    surface = Color.White,
    onSurface = Color(0xFF102026),
    surfaceVariant = Color(0xFFE6EEF0),
    onSurfaceVariant = Color(0xFF425961),
    error = CoralAccent,
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = TealSoft,
    onPrimary = Color(0xFF062933),
    primaryContainer = Color(0xFF144E5D),
    onPrimaryContainer = Color(0xFFCDEFF4),
    secondary = Color(0xFF56C2B5),
    onSecondary = Color(0xFF003732),
    secondaryContainer = Color(0xFF19524B),
    onSecondaryContainer = Color(0xFFD0F5EF),
    tertiary = AmberWarm,
    onTertiary = Color(0xFF3A2B00),
    background = Color(0xFF0B1417),
    onBackground = Color(0xFFE2ECEF),
    surface = Color(0xFF121F24),
    onSurface = Color(0xFFE2ECEF),
    surfaceVariant = Color(0xFF1E3037),
    onSurfaceVariant = Color(0xFFA7BFC7),
    error = Color(0xFFF28B70),
    onError = Color(0xFF3D0C00)
)

@Composable
fun KhalfiyatiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
