package com.ultra.blogger.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val BloggerOrange = Color(0xFFFF5722)
val BloggerOrangeDark = Color(0xFFE64A19)
val BloggerOrangeContainer = Color(0xFFFFE4DA)
val SlateSurface = Color(0xFFF6F7F9)
val NavSurfaceLight = Color(0xFFFFFFFF)
val NavSurfaceDark = Color(0xFF181A1F)
val DarkBackground = Color(0xFF111317)
val DarkSurface = Color(0xFF1B1E24)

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
    onPrimaryContainer = Color(0xFF4A1500),
    secondary = Color(0xFF455A64),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4E9ED),
    onSecondaryContainer = Color(0xFF1C262B),
    background = SlateSurface,
    onBackground = Color(0xFF1B1B1F),
    surface = Color.White,
    onSurface = Color(0xFF1B1B1F),
    surfaceVariant = Color(0xFFECEFF3),
    onSurfaceVariant = Color(0xFF525866),
    surfaceContainer = NavSurfaceLight,
    surfaceContainerLow = Color(0xFFFAFBFD),
    surfaceContainerHigh = Color(0xFFF0F2F5),
    outline = Color(0xFFD0D5DD),
    outlineVariant = Color(0xFFE5E7EB)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF8A65),
    onPrimary = Color(0xFF3E1200),
    primaryContainer = Color(0xFF5C1E05),
    onPrimaryContainer = Color(0xFFFFDBCF),
    secondary = Color(0xFF90A4AE),
    onSecondary = Color(0xFF1A2327),
    secondaryContainer = Color(0xFF263036),
    onSecondaryContainer = Color(0xFFDCE3E7),
    background = DarkBackground,
    onBackground = Color(0xFFE6E8EC),
    surface = DarkSurface,
    onSurface = Color(0xFFE6E8EC),
    surfaceVariant = Color(0xFF262A32),
    onSurfaceVariant = Color(0xFFA3AAB7),
    surfaceContainer = NavSurfaceDark,
    surfaceContainerLow = Color(0xFF15171C),
    surfaceContainerHigh = Color(0xFF232730),
    outline = Color(0xFF3B404C),
    outlineVariant = Color(0xFF2C303A)
)

@Composable
fun BloggerStudioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
