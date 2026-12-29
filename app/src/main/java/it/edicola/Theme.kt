package it.edicola

import android.app.Activity
import android.graphics.Typeface
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Typeface as ComposeTypeface
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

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

/** [ink], [mid] e [accent] fanno la sfumatura della testata; gli altri sono accento e fondi. */
enum class Palette(
    val label: String, val ink: Color, val mid: Color, val accent: Color,
    val primary: Color, val primaryDark: Color,
    val tint: Color, val tintDark: Color,
    val paper: Color, val night: Color, val card: Color,
) {
    TIMELINE("Timeline", Color(0xFF12234D), Color(0xFF1F6396), Color(0xFFE8703A),
        Color(0xFF1C5D94), Color(0xFF7CC4F0), Color(0xFFD6E8F7), Color(0xFF17405F),
        Color(0xFFF0F4F9), Color(0xFF0B1220), Color(0xFF172135)),
    EDICOLA("Edicola", Color(0xFF14213D), Color(0xFF5B2340), Color(0xFFD1432A),
        Color(0xFFC23A22), Color(0xFFFF8A70), Color(0xFFFBDDD3), Color(0xFF5A2A20),
        Color(0xFFF4F1EA), Color(0xFF0E1118), Color(0xFF191E29)),
    PRISMA("Prisma", Color(0xFF241457), Color(0xFF5A2E91), Color(0xFFD9578B),
        Color(0xFF6A3AB2), Color(0xFFC6A6FF), Color(0xFFE9DDFB), Color(0xFF432A70),
        Color(0xFFF6F3FB), Color(0xFF120E1C), Color(0xFF1F1930)),
    BOSCO("Bosco", Color(0xFF0F2E27), Color(0xFF1D6653), Color(0xFF9BB53C),
        Color(0xFF1F6B52), Color(0xFF7FD8B4), Color(0xFFD5ECDF), Color(0xFF1F4C3C),
        Color(0xFFF2F5EF), Color(0xFF0C1410), Color(0xFF17221C)),
    TRAMONTO("Tramonto", Color(0xFF4A1740), Color(0xFFB5364B), Color(0xFFF2A03D),
        Color(0xFFB03A52), Color(0xFFFFA48C), Color(0xFFFFDFD2), Color(0xFF6A2A33),
        Color(0xFFFBF3EC), Color(0xFF180E12), Color(0xFF261820)),
    CARBONE("Carbone", Color(0xFF0D0D0F), Color(0xFF26272C), Color(0xFF4A4C55),
        Color(0xFF33353D), Color(0xFFD5D7E0), Color(0xFFE2E3E8), Color(0xFF3A3C45),
        Color(0xFFF3F3F4), Color(0xFF000000), Color(0xFF121214)),
    OCEANO("Oceano", Color(0xFF06283D), Color(0xFF0B6E8A), Color(0xFF17A2A2),
        Color(0xFF0A6C80), Color(0xFF6FD6E0), Color(0xFFD3EFF2), Color(0xFF11505C),
        Color(0xFFEEF7F8), Color(0xFF071418), Color(0xFF102329)),
    GRANATA("Granata", Color(0xFF2E0A10), Color(0xFF6E1423), Color(0xFFA4343A),
        Color(0xFF8A1C2B), Color(0xFFFF9AA2), Color(0xFFF6DADD), Color(0xFF5E1F28),
        Color(0xFFF8F1F1), Color(0xFF140A0C), Color(0xFF231317)),
    CILIEGIA("Ciliegia", Color(0xFF3D0A2B), Color(0xFF96174F), Color(0xFFE0487A),
        Color(0xFFA81B59), Color(0xFFFF9CC0), Color(0xFFFBD9E6), Color(0xFF6B1F42),
        Color(0xFFFCF1F5), Color(0xFF170A11), Color(0xFF27131D)),
    LAVANDA("Lavanda", Color(0xFF2E2A55), Color(0xFF5F5796), Color(0xFF9C8FD1),
        Color(0xFF5B519C), Color(0xFFC3BBF2), Color(0xFFE6E3F7), Color(0xFF433D70),
        Color(0xFFF5F4FB), Color(0xFF111019), Color(0xFF1D1B29)),
    MENTA("Menta", Color(0xFF093A3A), Color(0xFF127A6B), Color(0xFF3DB58F),
        Color(0xFF0F7360), Color(0xFF79E0C0), Color(0xFFD2F1E6), Color(0xFF175045),
        Color(0xFFF0F8F5), Color(0xFF09150F), Color(0xFF13231C)),
    SOLE("Sole", Color(0xFF3B2300), Color(0xFF9A5B00), Color(0xFFD99100),
        Color(0xFF8A5300), Color(0xFFFFCB66), Color(0xFFFCEBC4), Color(0xFF6A4700),
        Color(0xFFFCF7EA), Color(0xFF161005), Color(0xFF261D0D)),
    MEZZANOTTE("Mezzanotte", Color(0xFF050816), Color(0xFF141B4D), Color(0xFF3B3F9E),
        Color(0xFF2D348F), Color(0xFFA9B1FF), Color(0xFFDEE1FA), Color(0xFF2B3170),
        Color(0xFFF1F2FA), Color(0xFF03040C), Color(0xFF0E1126)),
    SEPPIA("Seppia", Color(0xFF33261A), Color(0xFF6B5138), Color(0xFFA58361),
        Color(0xFF6F5233), Color(0xFFE3C49C), Color(0xFFEFE1CC), Color(0xFF594329),
        Color(0xFFF5EEDF), Color(0xFF16110B), Color(0xFF251D14)),
    NEON("Neon", Color(0xFF14002E), Color(0xFF6A00A8), Color(0xFFD6007F),
        Color(0xFF8B00B8), Color(0xFFF27CFF), Color(0xFFF3D7FA), Color(0xFF5E1470),
        Color(0xFFFAF2FC), Color(0xFF0B0014), Color(0xFF180A24)),
    ARDESIA("Ardesia", Color(0xFF1C2730), Color(0xFF3E5566), Color(0xFF6E8CA0),
        Color(0xFF3F5C70), Color(0xFFA9CBE0), Color(0xFFDCE8F0), Color(0xFF31485A),
        Color(0xFFF1F4F6), Color(0xFF0E1316), Color(0xFF1A2227));

    val header get() = listOf(ink, mid, accent)

    fun colors(dark: Boolean) = if (dark) darkColorScheme(
        primary = primaryDark, onPrimary = Color(0xFF10131A), secondary = primaryDark,
        primaryContainer = tintDark, onPrimaryContainer = Color.White,
        secondaryContainer = tintDark, onSecondaryContainer = Color.White,
        background = night, onBackground = Color(0xFFECE9E4),
        surface = night, onSurface = Color(0xFFECE9E4), onSurfaceVariant = Color(0xFFAAAEBA),
        surfaceContainer = card, surfaceContainerHighest = card,
    ) else lightColorScheme(
        primary = primary, onPrimary = Color.White, secondary = ink,
        primaryContainer = tint, onPrimaryContainer = ink,
        secondaryContainer = tint, onSecondaryContainer = ink,
        background = paper, onBackground = ink,
        surface = paper, onSurface = ink, onSurfaceVariant = Color(0xFF5C6270),
        surfaceContainer = Color.White, surfaceContainerHighest = Color.White,
    )
}

enum class ThemeMode(val label: String) { SISTEMA("Come il telefono"), CHIARO("Chiaro"), SCURO("Scuro") }

val LocalPalette = staticCompositionLocalOf { Palette.TIMELINE }

@Composable
fun KronoNewsTheme(font: FontChoice, textScale: Float, palette: Palette, mode: ThemeMode, content: @Composable () -> Unit) {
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
    val dark = when (mode) {
        ThemeMode.SISTEMA -> isSystemInDarkTheme()
        ThemeMode.CHIARO -> false
        ThemeMode.SCURO -> true
    }
    // Le icone delle barre di sistema seguono il tema scelto, non quello del telefono.
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let { w ->
            WindowCompat.getInsetsController(w, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale * textScale),
        LocalPalette provides palette,
    ) {
        MaterialTheme(palette.colors(dark), typography = typography, content = content)
    }
}
