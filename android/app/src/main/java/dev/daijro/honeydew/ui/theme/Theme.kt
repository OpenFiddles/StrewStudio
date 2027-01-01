package dev.daijro.honeydew.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.daijro.honeydew.R

// Strewberry Studio fallback palette (Classic Gray slate + warm amber accent)
// Used on Android 11 and below; Android 12+ dynamically adapts to Material You wallpaper colors.
private val StudioDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFFB68B),
    onPrimary = Color(0xFF522300),
    primaryContainer = Color(0xFF743500),
    onPrimaryContainer = Color(0xFFFFDBC7),
    secondary = Color(0xFFE6BEAA),
    onSecondary = Color(0xFF432B1D),
    secondaryContainer = Color(0xFF5C4131),
    onSecondaryContainer = Color(0xFFFFDBC7),
    tertiary = Color(0xFFAACDC9),
    onTertiary = Color(0xFF143633),
    tertiaryContainer = Color(0xFF2C4D49),
    onTertiaryContainer = Color(0xFFC6E9E5),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF181C1F),
    onBackground = Color(0xFFE4E2E1),
    surface = Color(0xFF181C1F),
    onSurface = Color(0xFFE4E2E1),
    surfaceVariant = Color(0xFF394046),
    onSurfaceVariant = Color(0xFFC7CEDA),
    outline = Color(0xFF8E96A0),
    outlineVariant = Color(0xFF434C51),
    surfaceContainerLowest = Color(0xFF121518),
    surfaceContainerLow = Color(0xFF21272B),
    surfaceContainer = Color(0xFF282E33),
    surfaceContainerHigh = Color(0xFF31373B),
    surfaceContainerHighest = Color(0xFF394046),
)

private val StudioLightColorScheme = lightColorScheme(
    primary = Color(0xFFB5560F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDBC7),
    onPrimaryContainer = Color(0xFF351300),
    secondary = Color(0xFF755847),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDBC7),
    onSecondaryContainer = Color(0xFF2B170A),
    tertiary = Color(0xFF436561),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC6E9E5),
    onTertiaryContainer = Color(0xFF00201E),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFBF8F6),
    onBackground = Color(0xFF1E1B19),
    surface = Color(0xFFFBF8F6),
    onSurface = Color(0xFF1E1B19),
    surfaceVariant = Color(0xFFEDE0D8),
    onSurfaceVariant = Color(0xFF50453E),
    outline = Color(0xFF82756D),
    outlineVariant = Color(0xFFD5C4BA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F2EF),
    surfaceContainer = Color(0xFFF0EBE8),
    surfaceContainerHigh = Color(0xFFEAE5E2),
    surfaceContainerHighest = Color(0xFFE4DFDC),
)

val PlusJakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val JetBrainsMono = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold),
)

val StudioTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.25).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp,
    ),
)

val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun StudioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> StudioDarkColorScheme
        else -> StudioLightColorScheme
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content,
    )
}

/**
 * Picks a harmonious Material 3 channel accent color derived from the active ColorScheme
 * so tracks remain visually distinct while respecting Material You dynamic themes.
 */
fun trackAccentColor(channelId: Int, scheme: ColorScheme): Color {
    return when (kotlin.math.abs(channelId) % 5) {
        0 -> scheme.primary
        1 -> scheme.tertiary
        2 -> scheme.secondary
        3 -> scheme.primary.copy(alpha = 0.85f).compositeOverSafe(scheme.tertiary)
        else -> scheme.tertiary.copy(alpha = 0.72f).compositeOverSafe(scheme.secondary)
    }
}

private fun Color.compositeOverSafe(other: Color): Color {
    val a = this.alpha
    return Color(
        red = this.red * a + other.red * (1f - a),
        green = this.green * a + other.green * (1f - a),
        blue = this.blue * a + other.blue * (1f - a),
        alpha = 1f,
    )
}

fun monoLabelStyle(base: TextStyle): TextStyle = base.copy(
    fontFamily = JetBrainsMono,
    fontFeatureSettings = "tnum",
)
