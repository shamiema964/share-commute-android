package com.example.sharecommute.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val Scheme = lightColorScheme(
    primary = Cocoa700, onPrimary = Cream50,
    secondary = Copper600, onSecondary = Cream50,
    background = Cream50, onBackground = Cocoa900,
    surface = Color.White, onSurface = Cocoa900,
    surfaceVariant = Cream100, onSurfaceVariant = Cocoa500, error = ErrorRed,
)

@Composable
fun ShareTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Scheme,
        typography = Typography,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(12.dp),
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(12.dp),
            large = RoundedCornerShape(20.dp),
        ),
        content = content,
    )
}