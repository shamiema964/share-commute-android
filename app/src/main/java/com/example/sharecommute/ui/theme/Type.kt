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

private fun variable(id: Int, w: FontWeight) = Font(id, w, variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)))
private val weights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)
val Display = FontFamily(weights.map { variable(R.font.playfair, it) })
val Body = FontFamily(weights.map { variable(R.font.dmsans, it) })

private fun head(size: Int, line: Int, w: FontWeight = FontWeight.Bold) =
    TextStyle(fontFamily = Display, fontWeight = w, fontSize = size.sp, lineHeight = line.sp)
private fun sans(size: Int, line: Int, w: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Body, fontWeight = w, fontSize = size.sp, lineHeight = line.sp)

val Typography = Typography(
    displayLarge = head(40, 46),
    displayMedium = head(34, 40),
    displaySmall = head(30, 36),
    headlineLarge = head(30, 36),
    headlineMedium = head(28, 34),
    headlineSmall = head(24, 30),
    titleLarge = head(22, 28, FontWeight.SemiBold),
    titleMedium = sans(16, 22, FontWeight.SemiBold),
    titleSmall = sans(14, 20, FontWeight.SemiBold),
    bodyLarge = sans(16, 23),
    bodyMedium = sans(14, 20),
    bodySmall = sans(12, 17),
    labelLarge = sans(15, 20, FontWeight.SemiBold),
    labelMedium = sans(12, 16, FontWeight.Medium),
    labelSmall = sans(11, 15, FontWeight.Medium),
)