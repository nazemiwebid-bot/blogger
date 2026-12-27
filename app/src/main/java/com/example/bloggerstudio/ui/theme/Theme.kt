package com.example.bloggerstudio.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BloggerOrange = Color(0xFFFF5722)
val BloggerOrangeContainer = Color(0xFFFFE0D6)
val SlateSurface = Color(0xFFF8F9FA)
val DarkBackground = Color(0xFF121316)
val DarkSurface = Color(0xFF1C1E22)

// Warna editor Mode HTML (IDE Dark Theme)
val HtmlEditorBg = Color(0xFF1E1E2E)
val HtmlEditorGutterBg = Color(0xFF181825)
val HtmlEditorText = Color(0xFFE6EDF3)
val HtmlEditorLineNum = Color(0xFF6E7681)
val HtmlEditorToolbarBg = Color(0xFF252637)
val HtmlEditorAccent = Color(0xFFFF8A65)

private val LightColors = lightColorScheme(
    primary = BloggerOrange,
    onPrimary = Color.White,
    primaryContainer = BloggerOrangeContainer,
    onPrimaryContainer = Color(0xFF3E1200),
    secondary = Color(0xFF37474F),
    onSecondary = Color.White,
    background = SlateSurface,
    surface = Color.White,
    onSurface = Color(0xFF1B1B1F),
    surfaceVariant = Color(0xFFECEFF1)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF8A65),
    onPrimary = Color(0xFF3E1200),
    primaryContainer = Color(0xFF7D2500),
    onPrimaryContainer = Color(0xFFFFDBCF),
    secondary = Color(0xFF90A4AE),
    background = DarkBackground,
    surface = DarkSurface,
    onSurface = Color(0xFFE3E2E6),
    surfaceVariant = Color(0xFF282B30)
)

@Composable
fun BloggerStudioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
