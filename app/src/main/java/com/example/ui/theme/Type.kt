package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val AmiriNaskhFamily = FontFamily(
    Font(R.font.amiri_regular, FontWeight.Normal, loadingStrategy = FontLoadingStrategy.Blocking),
    Font(R.font.amiri_regular, FontWeight.Medium, loadingStrategy = FontLoadingStrategy.Blocking),
    Font(R.font.amiri_bold, FontWeight.SemiBold, loadingStrategy = FontLoadingStrategy.Blocking),
    Font(R.font.amiri_bold, FontWeight.Bold, loadingStrategy = FontLoadingStrategy.Blocking),
)

val NotoNaskhArabicFamily = FontFamily(
    Font(R.font.noto_naskh_arabic, FontWeight.Normal, loadingStrategy = FontLoadingStrategy.Blocking),
    Font(R.font.noto_naskh_arabic_medium, FontWeight.Medium, loadingStrategy = FontLoadingStrategy.Blocking),
    Font(R.font.noto_naskh_arabic_semibold, FontWeight.SemiBold, loadingStrategy = FontLoadingStrategy.Blocking),
    Font(R.font.noto_naskh_arabic_bold, FontWeight.Bold, loadingStrategy = FontLoadingStrategy.Blocking),
)

val NotoSansArabicFamily = FontFamily(
    Font(R.font.noto_sans_arabic, FontWeight.Normal, loadingStrategy = FontLoadingStrategy.Blocking),
    Font(R.font.noto_sans_arabic, FontWeight.Medium, loadingStrategy = FontLoadingStrategy.Blocking),
    Font(R.font.noto_sans_arabic_bold, FontWeight.SemiBold, loadingStrategy = FontLoadingStrategy.Blocking),
    Font(R.font.noto_sans_arabic_bold, FontWeight.Bold, loadingStrategy = FontLoadingStrategy.Blocking),
)

val InterFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.Bold),
)

fun buildAppTypography(primaryFont: FontFamily = AmiriNaskhFamily): Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = primaryFont,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 52.sp,
    ),
    displayMedium = TextStyle(
        fontFamily = primaryFont,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 46.sp,
    ),
    displaySmall = TextStyle(
        fontFamily = primaryFont,
        fontWeight = FontWeight.Bold,
        fontSize = 29.sp,
        lineHeight = 41.sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = primaryFont,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 38.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = primaryFont,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 34.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = primaryFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 30.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = primaryFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 29.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = primaryFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.5.sp,
        lineHeight = 26.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = primaryFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 23.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = primaryFont,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 26.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = primaryFont,
        fontWeight = FontWeight.Normal,
        fontSize = 14.5.sp,
        lineHeight = 24.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = primaryFont,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 21.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = primaryFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 22.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = primaryFont,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = primaryFont,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 17.sp,
    ),
)

val Typography: Typography = buildAppTypography(AmiriNaskhFamily)
