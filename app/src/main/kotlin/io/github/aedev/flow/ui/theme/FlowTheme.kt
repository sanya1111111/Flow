package io.github.aedev.flow.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.aedev.flow.R
import io.github.aedev.flow.data.model.FlowThemeMode

val OutfitFontFamily = FontFamily(Font(R.font.outfit, FontWeight.Normal))
val PlusJakartaFontFamily = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))

val FlowTypography =
    Typography(
        headlineMedium = TextStyle(fontFamily = OutfitFontFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
        titleLarge = TextStyle(fontFamily = OutfitFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
        titleMedium = TextStyle(fontFamily = PlusJakartaFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
        titleSmall = TextStyle(fontFamily = PlusJakartaFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
        bodyLarge = TextStyle(fontFamily = PlusJakartaFontFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontFamily = PlusJakartaFontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = PlusJakartaFontFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
        labelLarge = TextStyle(fontFamily = PlusJakartaFontFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
        labelMedium = TextStyle(fontFamily = PlusJakartaFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
        labelSmall = TextStyle(fontFamily = PlusJakartaFontFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp),
    )

val FlowShapes =
    Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(14.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

private fun flowDarkScheme(
    bg: Color,
    surface: Color,
    surfaceContainer: Color,
    surfaceContainerHigh: Color,
    primary: Color,
    onPrimary: Color,
    secondaryContainer: Color,
    onSecondaryContainer: Color,
): ColorScheme =
    darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = surfaceContainerHigh,
        onPrimaryContainer = Color(0xFFF5F5F5),
        secondary = primary,
        onSecondary = onPrimary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        background = bg,
        onBackground = Color(0xFFF2F2F2),
        surface = surface,
        onSurface = Color(0xFFF2F2F2),
        surfaceVariant = surfaceContainerHigh,
        onSurfaceVariant = Color(0xFFA8A8A8),
        surfaceContainerLowest = bg,
        surfaceContainerLow = surface,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = Color(0xFF282828),
        outline = Color(0xFF3A3A3A),
        outlineVariant = Color(0xFF242424),
        error = Color(0xFFFF5252),
    )

fun colorSchemeFor(mode: FlowThemeMode, systemDark: Boolean): ColorScheme =
    when (mode) {
        FlowThemeMode.OLED_BLACK ->
            flowDarkScheme(
                bg = Color(0xFF000000),
                surface = Color(0xFF080808),
                surfaceContainer = Color(0xFF141414),
                surfaceContainerHigh = Color(0xFF1F1F1F),
                primary = Color(0xFFFFFFFF),
                onPrimary = Color(0xFF000000),
                secondaryContainer = Color(0xFF222222),
                onSecondaryContainer = Color(0xFFFFFFFF),
            )
        FlowThemeMode.DARK ->
            flowDarkScheme(
                bg = Color(0xFF0F0F0F),
                surface = Color(0xFF141414),
                surfaceContainer = Color(0xFF1D1D1D),
                surfaceContainerHigh = Color(0xFF272727),
                primary = Color(0xFFE50914),
                onPrimary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFF2A2A2A),
                onSecondaryContainer = Color(0xFFF2F2F2),
            )
        FlowThemeMode.LIGHT ->
            lightColorScheme(
                primary = Color(0xFFD90429),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFFFFDAD6),
                onPrimaryContainer = Color(0xFF410002),
                secondaryContainer = Color(0xFFEBEBEB),
                onSecondaryContainer = Color(0xFF141414),
                background = Color(0xFFFAFAFA),
                onBackground = Color(0xFF111111),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF111111),
                surfaceContainer = Color(0xFFF2F2F2),
                surfaceContainerHigh = Color(0xFFE8E8E8),
                onSurfaceVariant = Color(0xFF5A5A5A),
                outlineVariant = Color(0xFFE0E0E0),
            )
        FlowThemeMode.OCEAN_BLUE ->
            flowDarkScheme(
                bg = Color(0xFF06111C),
                surface = Color(0xFF0B1929),
                surfaceContainer = Color(0xFF112438),
                surfaceContainerHigh = Color(0xFF1A334D),
                primary = Color(0xFF4FC3F7),
                onPrimary = Color(0xFF042233),
                secondaryContainer = Color(0xFF16324A),
                onSecondaryContainer = Color(0xFFE1F5FE),
            )
        FlowThemeMode.FOREST_GREEN ->
            flowDarkScheme(
                bg = Color(0xFF07130D),
                surface = Color(0xFF0D1D15),
                surfaceContainer = Color(0xFF14291E),
                surfaceContainerHigh = Color(0xFF1C382A),
                primary = Color(0xFF66BB6A),
                onPrimary = Color(0xFF06260A),
                secondaryContainer = Color(0xFF183626),
                onSecondaryContainer = Color(0xFFE8F5E9),
            )
        FlowThemeMode.SUNSET_ORANGE ->
            flowDarkScheme(
                bg = Color(0xFF140B07),
                surface = Color(0xFF1E110C),
                surfaceContainer = Color(0xFF291811),
                surfaceContainerHigh = Color(0xFF362017),
                primary = Color(0xFFFF8A65),
                onPrimary = Color(0xFF331105),
                secondaryContainer = Color(0xFF382016),
                onSecondaryContainer = Color(0xFFFFEDE6),
            )
        FlowThemeMode.PURPLE_NEBULA ->
            flowDarkScheme(
                bg = Color(0xFF0D0816),
                surface = Color(0xFF150E24),
                surfaceContainer = Color(0xFF1E1533),
                surfaceContainerHigh = Color(0xFF2A1E45),
                primary = Color(0xFFCE93D8),
                onPrimary = Color(0xFF2B0B33),
                secondaryContainer = Color(0xFF281D40),
                onSecondaryContainer = Color(0xFFF3E5F5),
            )
        FlowThemeMode.MIDNIGHT_BLACK ->
            flowDarkScheme(
                bg = Color(0xFF05070D),
                surface = Color(0xFF0B0E17),
                surfaceContainer = Color(0xFF131826),
                surfaceContainerHigh = Color(0xFF1B2236),
                primary = Color(0xFF8C9EFF),
                onPrimary = Color(0xFF0C1542),
                secondaryContainer = Color(0xFF1A2238),
                onSecondaryContainer = Color(0xFFE8EAF6),
            )
        FlowThemeMode.ROSE_GOLD ->
            flowDarkScheme(
                bg = Color(0xFF140B0E),
                surface = Color(0xFF1F1217),
                surfaceContainer = Color(0xFF2B1920),
                surfaceContainerHigh = Color(0xFF38222B),
                primary = Color(0xFFF48FB1),
                onPrimary = Color(0xFF360B1A),
                secondaryContainer = Color(0xFF361F28),
                onSecondaryContainer = Color(0xFFFCE4EC),
            )
        FlowThemeMode.ARCTIC_ICE ->
            lightColorScheme(
                primary = Color(0xFF0077B6),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFFD0ECFA),
                onPrimaryContainer = Color(0xFF00253A),
                secondaryContainer = Color(0xFFE1EEF5),
                onSecondaryContainer = Color(0xFF0B2230),
                background = Color(0xFFF2F8FC),
                onBackground = Color(0xFF0A1B26),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF0A1B26),
                surfaceContainer = Color(0xFFE8F1F7),
                surfaceContainerHigh = Color(0xFFDCE9F2),
                onSurfaceVariant = Color(0xFF476273),
                outlineVariant = Color(0xFFC8DCE8),
            )
        FlowThemeMode.CRIMSON_RED ->
            flowDarkScheme(
                bg = Color(0xFF120608),
                surface = Color(0xFF1C0A0E),
                surfaceContainer = Color(0xFF291015),
                surfaceContainerHigh = Color(0xFF38161D),
                primary = Color(0xFFFF5252),
                onPrimary = Color(0xFF3B0509),
                secondaryContainer = Color(0xFF38161C),
                onSecondaryContainer = Color(0xFFFFEBEE),
            )
    }

@Composable
fun FlowTheme(
    themeMode: FlowThemeMode = FlowThemeMode.OLED_BLACK,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val scheme = colorSchemeFor(themeMode, systemDark)
    MaterialTheme(
        colorScheme = scheme,
        typography = FlowTypography,
        shapes = FlowShapes,
        content = content,
    )
}
