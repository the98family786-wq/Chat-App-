package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import java.util.Calendar

data class ChatThemeExtras(
    val isDark: Boolean = true,
    val chatCanvas: Color = DarkBackground,
    val outgoingBubble: Color = DarkOutgoingBubble,
    val incomingBubble: Color = DarkIncomingBubble,
    val accent: Color = The98Emerald,
    val divider: Color = DarkDivider,
    val secondaryText: Color = DarkTextSecondary
)

val LocalChatThemeExtras = staticCompositionLocalOf { ChatThemeExtras() }

fun resolveDarkTheme(
    themeMode: String,
    darkStartHour: Int,
    darkEndHour: Int,
    systemDark: Boolean
): Boolean {
    return when (themeMode) {
        "DARK" -> true
        "LIGHT" -> false
        "SCHEDULED" -> {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            if (darkStartHour <= darkEndHour) {
                hour in darkStartHour until darkEndHour
            } else {
                hour >= darkStartHour || hour < darkEndHour
            }
        }
        else -> systemDark
    }
}

fun parseHexColorOrDefault(hex: String?, default: Color = The98Emerald): Color {
    if (hex.isNullOrBlank()) return default
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        default
    }
}

@Composable
fun The98ChatTheme(
    themeMode: String = "SYSTEM",
    darkStartHour: Int = 20,
    darkEndHour: Int = 7,
    accentHex: String = "#00A884",
    fontSizeScale: String = "MEDIUM",
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = resolveDarkTheme(themeMode, darkStartHour, darkEndHour, systemDark)
    val accent = parseHexColorOrDefault(accentHex, The98Emerald)

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = The98ForestDark,
            onPrimaryContainer = The98EmeraldBright,
            secondary = The98EmeraldBright,
            onSecondary = DarkBackground,
            secondaryContainer = DarkSurfaceVariant,
            onSecondaryContainer = DarkTextPrimary,
            background = DarkBackground,
            onBackground = DarkTextPrimary,
            surface = DarkSurface,
            onSurface = DarkTextPrimary,
            surfaceVariant = DarkSurfaceVariant,
            onSurfaceVariant = DarkTextSecondary,
            outline = DarkDivider,
            error = MissedCallRed,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = LightOutgoingBubble,
            onPrimaryContainer = The98ForestDark,
            secondary = The98DeepTeal,
            onSecondary = Color.White,
            secondaryContainer = LightSurfaceVariant,
            onSecondaryContainer = LightTextPrimary,
            background = LightBackground,
            onBackground = LightTextPrimary,
            surface = LightSurface,
            onSurface = LightTextPrimary,
            surfaceVariant = LightSurfaceVariant,
            onSurfaceVariant = LightTextSecondary,
            outline = LightDivider,
            error = MissedCallRed,
            onError = Color.White
        )
    }

    val extras = if (darkTheme) {
        ChatThemeExtras(
            isDark = true,
            chatCanvas = DarkBackground,
            outgoingBubble = if (accentHex == "#00A884") DarkOutgoingBubble else accent.copy(alpha = 0.28f),
            incomingBubble = DarkIncomingBubble,
            accent = accent,
            divider = DarkDivider,
            secondaryText = DarkTextSecondary
        )
    } else {
        ChatThemeExtras(
            isDark = false,
            chatCanvas = LightChatCanvas,
            outgoingBubble = if (accentHex == "#00A884") LightOutgoingBubble else accent.copy(alpha = 0.18f),
            incomingBubble = LightIncomingBubble,
            accent = accent,
            divider = LightDivider,
            secondaryText = LightTextSecondary
        )
    }

    val scale = when (fontSizeScale) {
        "SMALL" -> 0.88f
        "LARGE" -> 1.15f
        else -> 1.0f
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalChatThemeExtras provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildThe98Typography(scale),
            content = content
        )
    }
}
