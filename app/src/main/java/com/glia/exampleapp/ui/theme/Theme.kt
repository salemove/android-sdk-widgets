package com.glia.exampleapp.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp

/** The colors of the iOS GliaTestApp, including the iOS system colors its controls use. */
object AppColors {
    val primary: Color = Color(0xFF7C19DD)
    val primaryGradient: Brush = Brush.verticalGradient(listOf(primary, Color(0xFF3B0091)))
    val label: Color = Color.Black
    val secondaryLabel: Color = Color(0xFF8A8A8E)
    val placeholder: Color = Color(0xFFC5C5C7)
    val separator: Color = Color(0xFFE1E1E3)
    val fill: Color = Color(0xFFEEEEEF)
    val switchTrack: Color = Color(0xFFC6C6C8)
    val groupedBackground: Color = Color(0xFFF2F2F7)
    val behindSheet: Color = Color(0xFFCCCCCC)
    val blue: Color = Color(0xFF007AFF)
    val green: Color = Color(0xFF34C759)
    val orange: Color = Color(0xFFFF9500)
    val red: Color = Color(0xFFFF3B30)
}

/** Always light and without dynamic colors, like the iOS app. */
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = AppColors.primary,
            background = Color.White,
            surface = Color.White,
            onBackground = AppColors.label,
            onSurface = AppColors.label,
            error = AppColors.red
        ),
        // The text styles of Material add letter spacing, which iOS does not have.
        typography = Typography().run {
            copy(bodyLarge = bodyLarge.copy(letterSpacing = 0.sp), labelLarge = labelLarge.copy(letterSpacing = 0.sp))
        },
        content = content
    )
}
