package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = RoseDarkPrimary,
    secondary = RoseDarkSecondary,
    tertiary = RoseDarkTertiary,
    background = RoseDarkBackground,
    surface = RoseDarkSurface,
    onPrimary = RoseDarkBackground,
    onSecondary = RoseDarkBackground,
    onTertiary = RoseDarkBackground,
    onBackground = RoseDarkSecondary,
    onSurface = RoseDarkSecondary
)

private val LightColorScheme = lightColorScheme(
    primary = RosePrimary,
    secondary = RoseSecondary,
    tertiary = RoseTertiary,
    background = RoseBackground,
    surface = RoseSurface,
    onPrimary = RoseSurface,
    onSecondary = CharcoalDark,
    onTertiary = RoseSurface,
    onBackground = CharcoalDark,
    onSurface = CharcoalMedium
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false, // Keep the custom rose wedding theme constant unless dynamic requested
    content: @Composable () -> Unit,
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
