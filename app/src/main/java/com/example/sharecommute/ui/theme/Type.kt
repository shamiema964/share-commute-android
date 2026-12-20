@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.example.sharecommute.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.sharecommute.R

// Style guide: Poppins for headings (600/700), Inter for body (400/500)
val Display: FontFamily get() = Body
private fun inter(w: FontWeight) = Font(R.font.inter, w, variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)))
val Body = FontFamily(listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { inter(it) })

private fun head(size: Int, line: Int, w: FontWeight = FontWeight.Bold) =
    TextStyle(fontFamily = Display, fontWeight = w, fontSize = size.sp, lineHeight = line.sp, letterSpacing = (-0.4).sp)
private fun sans(size: Int, line: Int, w: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Body, fontWeight = w, fontSize = size.sp, lineHeight = line.sp)

val Typography = Typography(
    displayLarge = head(34, 42),
    displayMedium = head(30, 38),
    displaySmall = head(26, 34),
    headlineLarge = head(26, 34),
    headlineMedium = head(24, 32),
    headlineSmall = head(20, 28, FontWeight.SemiBold),
    titleLarge = head(20, 28, FontWeight.SemiBold),
    titleMedium = sans(16, 22, FontWeight.SemiBold),
    titleSmall = sans(14, 20, FontWeight.SemiBold),
    bodyLarge = sans(16, 24),
    bodyMedium = sans(14, 20),
    bodySmall = sans(12, 17),
    labelLarge = sans(15, 20, FontWeight.SemiBold),
    labelMedium = sans(12, 16, FontWeight.Medium),
    labelSmall = sans(11, 15, FontWeight.Medium),
)