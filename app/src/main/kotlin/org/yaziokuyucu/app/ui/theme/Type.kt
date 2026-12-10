package org.yaziokuyucu.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.yaziokuyucu.app.R

val YaziOkuyucuFontFamily: FontFamily = FontFamily(
    Font(resId = R.font.atkinson_hyperlegible_next_regular, weight = FontWeight.Normal),
    Font(resId = R.font.atkinson_hyperlegible_next_bold, weight = FontWeight.Bold),
    Font(resId = R.font.atkinson_hyperlegible_next_italic, weight = FontWeight.Normal, style = FontStyle.Italic),
)

val YaziOkuyucuTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = YaziOkuyucuFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 38.sp,
        color = InkText,
    ),
    headlineMedium = TextStyle(
        fontFamily = YaziOkuyucuFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        color = InkText,
    ),
    titleLarge = TextStyle(
        fontFamily = YaziOkuyucuFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 28.sp,
        color = InkText,
    ),
    bodyLarge = TextStyle(
        fontFamily = YaziOkuyucuFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 19.sp,
        lineHeight = 28.sp,
        color = InkText,
    ),
    bodyMedium = TextStyle(
        fontFamily = YaziOkuyucuFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        color = InkText,
    ),
    labelLarge = TextStyle(
        fontFamily = YaziOkuyucuFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        color = InkText,
    ),
    labelMedium = TextStyle(
        fontFamily = YaziOkuyucuFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.6.sp,
        color = MutedInk,
    ),
)
