package org.yaziokuyucu.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val YaziOkuyucuColorScheme = lightColorScheme(
    primary = PrimaryActionBlue,
    onPrimary = CardWhite,
    secondary = AccentYellow,
    onSecondary = InkText,
    tertiary = ConfirmationGreen,
    onTertiary = CardWhite,
    background = PaperBackground,
    onBackground = InkText,
    surface = CardWhite,
    onSurface = InkText,
    surfaceVariant = PaperBackground,
    onSurfaceVariant = MutedInk,
    outline = CardBorderBeige,
    error = WarningOrange,
    onError = CardWhite,
    errorContainer = WarningSurface,
    onErrorContainer = InkText,
)

@Composable
fun YaziOkuyucuTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = YaziOkuyucuColorScheme,
        typography = YaziOkuyucuTypography,
        content = content,
    )
}
