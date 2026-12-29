package it.edicola

import android.graphics.Typeface
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Typeface as ComposeTypeface
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp

/** Caratteri già presenti in Android: non si scarica nulla. */
enum class FontChoice(val label: String) {
    CLASSICO("Classico"), MODERNO("Moderno"), COMPATTO("Compatto"), MACCHINA("Macchina da scrivere");

    val family: FontFamily
        get() = when (this) {
            CLASSICO -> FontFamily.Serif
            MODERNO -> FontFamily.SansSerif
            COMPATTO -> FontFamily(ComposeTypeface(Typeface.create("sans-serif-condensed", Typeface.NORMAL)))
            MACCHINA -> FontFamily.Monospace
        }
}

val Vermiglio = Color(0xFFD1432A)
val Inchiostro = Color(0xFF14213D)

private val Light = lightColorScheme(
    primary = Vermiglio, onPrimary = Color.White, secondary = Inchiostro,
    primaryContainer = Color(0xFFFBDDD3), onPrimaryContainer = Inchiostro,
    secondaryContainer = Color(0xFFFBDDD3), onSecondaryContainer = Inchiostro,
    background = Color(0xFFF4F1EA), onBackground = Inchiostro,
    surface = Color(0xFFF4F1EA), onSurface = Inchiostro, onSurfaceVariant = Color(0xFF5C6270),
    surfaceContainer = Color(0xFFFFFFFF), surfaceContainerHighest = Color.White,
)
private val Dark = darkColorScheme(
    primary = Color(0xFFFF8A70), onPrimary = Inchiostro, secondary = Color(0xFFB9C6E8),
    primaryContainer = Color(0xFF5A2A20), onPrimaryContainer = Color(0xFFFFE3DC),
    secondaryContainer = Color(0xFF5A2A20), onSecondaryContainer = Color(0xFFFFE3DC),
    background = Color(0xFF0E1118), onBackground = Color(0xFFECE8E0),
    surface = Color(0xFF0E1118), onSurface = Color(0xFFECE8E0), onSurfaceVariant = Color(0xFFA6ABB8),
    surfaceContainer = Color(0xFF191E29), surfaceContainerHighest = Color(0xFF1C2230),
)

@Composable
fun KronoNewsTheme(font: FontChoice, textScale: Float, content: @Composable () -> Unit) {
    val base = Typography()
    val family = font.family
    fun title(size: Int, line: Int) = base.titleLarge.copy(
        fontFamily = family, fontWeight = FontWeight.Bold, fontSize = size.sp, lineHeight = line.sp,
    )
    val typography = Typography(
        displaySmall = title(34, 38), headlineSmall = title(22, 28), titleMedium = title(17, 22),
        titleSmall = base.titleSmall.copy(fontFamily = family),
        bodyLarge = base.bodyLarge.copy(fontFamily = family, fontSize = 18.sp, lineHeight = 28.sp),
        bodyMedium = base.bodyMedium.copy(fontFamily = family),
        bodySmall = base.bodySmall.copy(fontFamily = family),
        labelLarge = base.labelLarge.copy(fontFamily = family),
        labelMedium = base.labelMedium.copy(fontFamily = family),
        labelSmall = base.labelSmall.copy(fontFamily = family),
    )
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * textScale)) {
        MaterialTheme(if (isSystemInDarkTheme()) Dark else Light, typography = typography, content = content)
    }
}
