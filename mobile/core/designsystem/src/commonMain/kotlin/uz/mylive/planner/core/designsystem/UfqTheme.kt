package uz.mylive.planner.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * "Ufq" design system color tokens (TZ Section 17.1).
 */
object UfqColors {
    val Paper = Color(0xFFF5F3EE)
    val Card = Color(0xFFFFFFFF)
    val Ink = Color(0xFF14202B)
    val Ink2 = Color(0xFF5A6573)
    val Line = Color(0xFFE6E1D8)
    val Night = Color(0xFF12263A)
    val Sun = Color(0xFFE8643C)
    val SunDark = Color(0xFFB9461F)
    val Teal = Color(0xFF1F7A6B)
    val Gold = Color(0xFFF2B33D)
    val Blue = Color(0xFF2F5BD3)
    val Rose = Color(0xFFC8436A)
    val Red = Color(0xFFC23B3B)

    // Dark theme counterparts
    val DarkPaper = Color(0xFF0E1620)
    val DarkCard = Color(0xFF162230)
    val DarkInk = Color(0xFFF2EFE9)
    val DarkInk2 = Color(0xFFA2AEBB)
    val DarkLine = Color(0xFF263547)
}

private val UfqLightScheme = lightColorScheme(
    primary = UfqColors.Night,
    onPrimary = Color.White,
    secondary = UfqColors.Sun,
    onSecondary = Color.White,
    tertiary = UfqColors.Teal,
    onTertiary = Color.White,
    background = UfqColors.Paper,
    onBackground = UfqColors.Ink,
    surface = UfqColors.Card,
    onSurface = UfqColors.Ink,
    surfaceVariant = UfqColors.Paper,
    onSurfaceVariant = UfqColors.Ink2,
    outline = UfqColors.Line,
    error = UfqColors.Red
)

private val UfqDarkScheme = darkColorScheme(
    primary = UfqColors.Sun,
    onPrimary = Color.White,
    secondary = UfqColors.Teal,
    onSecondary = Color.White,
    tertiary = UfqColors.Gold,
    background = UfqColors.DarkPaper,
    onBackground = UfqColors.DarkInk,
    surface = UfqColors.DarkCard,
    onSurface = UfqColors.DarkInk,
    surfaceVariant = UfqColors.DarkPaper,
    onSurfaceVariant = UfqColors.DarkInk2,
    outline = UfqColors.DarkLine,
    error = UfqColors.Red
)

private val UfqTypography = Typography(
    headlineLarge = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold),
    headlineMedium = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
)

private val UfqShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun UfqTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) UfqDarkScheme else UfqLightScheme,
        typography = UfqTypography,
        shapes = UfqShapes,
        content = content
    )
}
