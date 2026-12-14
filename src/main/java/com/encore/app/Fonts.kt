package com.encore.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em

// SF Pro Display, the font used in the design (files are in res/font)
private val SfPro = FontFamily(
    Font(R.font.sf_regular, FontWeight.Normal),
    Font(R.font.sf_medium, FontWeight.Medium),
    Font(R.font.sf_semibold, FontWeight.SemiBold),
    Font(R.font.sf_bold, FontWeight.Bold)
)

@Composable
internal fun appFont(): FontFamily = SfPro

// The design is drawn with SF Pro Text. The bundled files are SF Pro Display, which runs about
// 10% narrower at list sizes, so the chat list adds this tracking to get the design's text widths.
// Set both to 0.em if the font files are replaced with a text cut (SF Pro Text, Inter).
internal val appTracking = 0.058.em
internal val appTrackingSemiBold = 0.04.em
