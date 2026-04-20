package com.mesh2ride.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Motorcycle / adventure inspired palette
private val Primary = Color(0xFFFF6B35)       // Vibrant orange
private val OnPrimary = Color(0xFF000000)
private val PrimaryContainer = Color(0xFF3D1E00)
private val OnPrimaryContainer = Color(0xFFFFDBC9)

private val Secondary = Color(0xFF4ECDC4)      // Teal
private val OnSecondary = Color(0xFF003733)
private val SecondaryContainer = Color(0xFF004F49)
private val OnSecondaryContainer = Color(0xFF70F7ED)

private val Tertiary = Color(0xFFFFD600)       // Signal yellow
private val OnTertiary = Color(0xFF3B2F00)

private val Background = Color(0xFF0D1117)     // Deep dark
private val OnBackground = Color(0xFFE6E1E5)
private val Surface = Color(0xFF161B22)        // Slightly lighter dark
private val OnSurface = Color(0xFFE6E1E5)
private val SurfaceVariant = Color(0xFF21262D)
private val OnSurfaceVariant = Color(0xFFCAC4D0)

private val Error = Color(0xFFFF1744)
private val OnError = Color(0xFF690005)

private val DarkColorScheme = darkColorScheme(
    primary = Primary,
    onPrimary = OnPrimary,
    primaryContainer = PrimaryContainer,
    onPrimaryContainer = OnPrimaryContainer,
    secondary = Secondary,
    onSecondary = OnSecondary,
    secondaryContainer = SecondaryContainer,
    onSecondaryContainer = OnSecondaryContainer,
    tertiary = Tertiary,
    onTertiary = OnTertiary,
    background = Background,
    onBackground = OnBackground,
    surface = Surface,
    onSurface = OnSurface,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = OnSurfaceVariant,
    error = Error,
    onError = OnError,
)

private val LightColorScheme = lightColorScheme(
    primary = Primary,
    onPrimary = Color.White,
    secondary = Secondary,
    onSecondary = Color.White,
    tertiary = Tertiary,
)

private val HighContrastDarkColorScheme = darkColorScheme(
    primary = Color(0xFFCCFF00), // Safety Yellow/Green
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF334000),
    onPrimaryContainer = Color(0xFFE6FF80),
    secondary = Color(0xFF00FFFF), // Cyan
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF004040),
    onSecondaryContainer = Color(0xFF80FFFF),
    tertiary = Color(0xFFFF6600), // Bright Orange
    onTertiary = Color.Black,
    background = Color.Black, // Pure Black
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF222222), // High contrast dark grey
    onSurfaceVariant = Color.White,
    error = Color(0xFFFF1744), // Bright Red
    onError = Color.White
)

private val HighContrastLightColorScheme = lightColorScheme(
    primary = Color(0xFFFF1744), // Crimson Red
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDBC9),
    onPrimaryContainer = Color.Black,
    secondary = Color(0xFF448AFF), // Electric Blue
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD0E0FF),
    onSecondaryContainer = Color.Black,
    tertiary = Color(0xFFFF6600), // Bright Orange
    onTertiary = Color.Black,
    background = Color.White, // Pure White
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFEEEEEE), // High contrast light grey
    onSurfaceVariant = Color.Black,
    error = Color(0xFFFF0000), // Pure Red
    onError = Color.White
)


@Composable
fun Mesh2RideTheme(
    themeMode: com.mesh2ride.model.ThemeMode = com.mesh2ride.model.ThemeMode.SYSTEM,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when (themeMode) {
        com.mesh2ride.model.ThemeMode.DARK_HIGH_CONTRAST -> HighContrastDarkColorScheme
        com.mesh2ride.model.ThemeMode.LIGHT_HIGH_CONTRAST -> HighContrastLightColorScheme
        com.mesh2ride.model.ThemeMode.SYSTEM -> {
            if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else if (darkTheme) {
                DarkColorScheme
            } else {
                LightColorScheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}
