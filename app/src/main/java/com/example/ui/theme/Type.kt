package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val BodoniModaFamily =
  FontFamily(
    Font(resId = R.font.bodoni_moda, weight = FontWeight.Normal, style = FontStyle.Normal),
    Font(resId = R.font.bodoni_moda, weight = FontWeight.Normal, style = FontStyle.Italic),
  )

val DmSansFamily =
  FontFamily(
    Font(resId = R.font.dm_sans, weight = FontWeight.Normal),
    Font(resId = R.font.dm_sans, weight = FontWeight.Medium),
    Font(resId = R.font.dm_sans, weight = FontWeight.SemiBold),
  )

val DmMonoFamily =
  FontFamily(
    Font(resId = R.font.dm_mono, weight = FontWeight.Normal),
  )

val CallilatheTypography =
  Typography(
    displayLarge =
      TextStyle(
        fontFamily = BodoniModaFamily,
        fontWeight = FontWeight.Normal,
        fontStyle = FontStyle.Italic,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = 2.sp,
      ),
    headlineMedium =
      TextStyle(
        fontFamily = BodoniModaFamily,
        fontWeight = FontWeight.Normal,
        fontStyle = FontStyle.Italic,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = 1.5.sp,
      ),
    titleMedium =
      TextStyle(
        fontFamily = DmSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.6.sp,
      ),
    bodyMedium =
      TextStyle(
        fontFamily = DmSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.15.sp,
      ),
    bodySmall =
      TextStyle(
        fontFamily = DmSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.25.sp,
      ),
    labelLarge =
      TextStyle(
        fontFamily = DmSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 1.6.sp,
      ),
    labelMedium =
      TextStyle(
        fontFamily = DmMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.8.sp,
      ),
    labelSmall =
      TextStyle(
        fontFamily = DmMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.7.sp,
      ),
  )
