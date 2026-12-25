package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RealmColorScheme = darkColorScheme(
    primary = RealmAmber,
    onPrimary = RealmAmberDark,
    primaryContainer = Color(0xFF47300A),
    onPrimaryContainer = RealmAmber,
    secondary = RealmCyan,
    onSecondary = RealmCyanDark,
    secondaryContainer = Color(0xFF0A3938),
    onSecondaryContainer = RealmCyan,
    tertiary = RealmEmerald,
    onTertiary = RealmBgDark,
    error = RealmCoral,
    onError = RealmBgDark,
    background = RealmBgDark,
    onBackground = RealmTextPrimary,
    surface = RealmSurface,
    onSurface = RealmTextPrimary,
    surfaceVariant = RealmSurfaceHigh,
    onSurfaceVariant = RealmTextSecondary,
    outline = RealmSurfaceStroke,
)

private val RealmShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun RealmHuntersTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RealmColorScheme,
        typography = RealmTypography,
        shapes = RealmShapes,
        content = content
    )
}

private fun Color(value: Long) = androidx.compose.ui.graphics.Color(value)
