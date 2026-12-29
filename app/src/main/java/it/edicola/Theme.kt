package it.edicola

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Vermiglio = Color(0xFFC8381F)
private val Inchiostro = Color(0xFF14213D)

private val Light = lightColorScheme(
    primary = Vermiglio, onPrimary = Color.White, secondary = Inchiostro,
    secondaryContainer = Color(0xFFFBDDD3), onSecondaryContainer = Inchiostro,
    background = Color(0xFFFAF6EF), onBackground = Inchiostro,
    surface = Color(0xFFFAF6EF), onSurface = Inchiostro, onSurfaceVariant = Color(0xFF5C6270),
    surfaceContainer = Color(0xFFF1EBDF), surfaceContainerHighest = Color.White,
)
private val Dark = darkColorScheme(
    primary = Color(0xFFFF8A70), onPrimary = Inchiostro, secondary = Color(0xFFB9C6E8),
    secondaryContainer = Color(0xFF5A2A20), onSecondaryContainer = Color(0xFFFFE3DC),
    background = Color(0xFF10131A), onBackground = Color(0xFFECE8E0),
    surface = Color(0xFF10131A), onSurface = Color(0xFFECE8E0), onSurfaceVariant = Color(0xFFA6ABB8),
    surfaceContainer = Color(0xFF191E28), surfaceContainerHighest = Color(0xFF1E2430),
)

@Composable
fun KronoNewsTheme(content: @Composable () -> Unit) {
    val base = Typography()
    fun serif(size: Int, line: Int) = base.titleLarge.copy(
        fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = size.sp, lineHeight = line.sp,
    )
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = base.copy(
            displaySmall = serif(36, 40), headlineSmall = serif(24, 29), titleMedium = serif(17, 22),
            bodyLarge = base.bodyLarge.copy(fontFamily = FontFamily.Serif, fontSize = 18.sp, lineHeight = 28.sp),
        ),
        content = content,
    )
}
