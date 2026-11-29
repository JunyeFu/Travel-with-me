package me.travel.journal.ui.theme

import android.animation.ValueAnimator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import me.travel.journal.R
import me.travel.journal.data.DisplayPreferences

object WarmColors {
    val background = Color(0xFFF5F7F6)
    val card = Color(0xFFFFFFFF)
    val dialog = Color(0xFFFFFCF8)
    val primary = Color(0xFFA94D32)
    val text = Color(0xFF30271F)
    val secondaryText = Color(0xFF6F6256)
    val tint = Color(0xFFF4E7DF)
    val line = Color(0xFFE6DED6)
    val success = Color(0xFF466B55)
    val error = Color(0xFFB3261E)
}

val LocalDisplayPreferences = staticCompositionLocalOf { DisplayPreferences() }
val LocalReduceMotion = staticCompositionLocalOf { false }

@OptIn(ExperimentalTextApi::class)
private val WarmFontFamily = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { weight ->
        Font(R.font.u01_noto_sans_sc, weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))
    }
)

fun warmTypography(fontScale: Float): Typography {
    fun text(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
        fontSize = (size * fontScale).sp,
        lineHeight = (line * fontScale).sp,
        fontFamily = WarmFontFamily,
        fontWeight = weight,
        fontFeatureSettings = "tnum",
        lineBreak = LineBreak.Paragraph,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
    val body = text(16, 24)
    val auxiliary = text(14, 20)
    val title = text(20, 28, FontWeight.Bold)
    val emphasis = text(22, 28, FontWeight.SemiBold)
    return Typography(
        displayLarge = emphasis, displayMedium = emphasis, displaySmall = emphasis,
        headlineLarge = emphasis, headlineMedium = emphasis, headlineSmall = emphasis,
        titleLarge = title, titleMedium = title, titleSmall = body.copy(fontWeight = FontWeight.Medium),
        bodyLarge = body, bodyMedium = body, bodySmall = auxiliary,
        labelLarge = body.copy(fontWeight = FontWeight.Medium),
        labelMedium = auxiliary.copy(fontWeight = FontWeight.Medium), labelSmall = auxiliary,
    )
}

/** Root callers supply the observed official value; a nested preview can supply its local draft. */
@Composable
fun WarmTheme(
    preferences: DisplayPreferences,
    reduceMotion: Boolean = !ValueAnimator.areAnimatorsEnabled(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalDisplayPreferences provides preferences, LocalReduceMotion provides reduceMotion,
        LocalContentColor provides WarmColors.text) {
        MaterialTheme(
            colorScheme = lightColorScheme(
                primary = WarmColors.primary, onPrimary = WarmColors.card,
                primaryContainer = WarmColors.tint, onPrimaryContainer = WarmColors.primary,
                secondary = WarmColors.secondaryText, onSecondary = WarmColors.card,
                secondaryContainer = WarmColors.tint, onSecondaryContainer = WarmColors.text,
                tertiary = WarmColors.success, onTertiary = WarmColors.card,
                tertiaryContainer = WarmColors.tint, onTertiaryContainer = WarmColors.success,
                background = WarmColors.background, onBackground = WarmColors.text,
                surface = WarmColors.card, onSurface = WarmColors.text,
                surfaceVariant = WarmColors.tint, onSurfaceVariant = WarmColors.secondaryText,
                outline = WarmColors.line, outlineVariant = WarmColors.line,
                error = WarmColors.error, onError = WarmColors.card,
                surfaceTint = WarmColors.card,
            ),
            typography = warmTypography(preferences.fontScale),
            content = content,
        )
    }
}
