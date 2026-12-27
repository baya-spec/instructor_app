package com.example.du_attendace_system.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val LightColorScheme = lightColorScheme(
    primary = DU_Green_Primary,
    onPrimary = DU_Green_OnPrimary,
    primaryContainer = DU_Green_Container,
    onPrimaryContainer = DU_Green_OnContainer,

    secondary = DU_Gold_Secondary,
    onSecondary = DU_Gold_OnSecondary,
    secondaryContainer = DU_Gold_Container,
    onSecondaryContainer = DU_Gold_OnContainer,

    tertiary = DU_Coffee_Tertiary,
    onTertiary = DU_Coffee_OnTertiary,
    tertiaryContainer = DU_Coffee_Container,
    onTertiaryContainer = DU_Coffee_OnContainer,

    background = DU_Light_Background,
    onBackground = DU_Light_OnSurface,
    surface = DU_Light_Surface,
    onSurface = DU_Light_OnSurface,
    surfaceVariant = DU_Light_SurfaceVariant,
    onSurfaceVariant = DU_Light_OnSurfaceVariant
)

private val DarkColorScheme = darkColorScheme(
    primary = DU_Green_Dark_Primary,
    onPrimary = DU_Green_OnContainer,
    primaryContainer = DU_Green_Dark_Container,
    onPrimaryContainer = DU_Green_Dark_OnContainer,

    secondary = DU_Gold_Dark_Secondary,
    onSecondary = DU_Gold_OnContainer,
    secondaryContainer = DU_Gold_Dark_Container,
    onSecondaryContainer = DU_Gold_Container,

    tertiary = DU_Coffee_Dark_Tertiary,
    onTertiary = DU_Coffee_OnContainer,

    background = DU_Dark_Background,
    onBackground = DU_Dark_OnSurface,
    surface = DU_Dark_Surface,
    onSurface = DU_Dark_OnSurface,
    surfaceVariant = DU_Dark_SurfaceVariant,
    onSurfaceVariant = DU_Dark_OnSurface
)

@Composable
fun Du_Attendace_systemTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is false by default to strictly enforce Dilla University logo brand theme
    dynamicColor: Boolean = false,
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
