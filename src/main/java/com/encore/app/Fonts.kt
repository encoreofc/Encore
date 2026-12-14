package com.encore.app

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em

// SF Pro Text, the font used in the design (files are in res/font). The same font is used on
// Android, so the app looks the same on every phone.
internal val SfPro = FontFamily(
    Font(R.font.sf_text_regular, FontWeight.Normal),
    Font(R.font.sf_text_medium, FontWeight.Medium),
    Font(R.font.sf_text_semibold, FontWeight.SemiBold),
    Font(R.font.sf_text_bold, FontWeight.Bold)
)

@Composable
internal fun appFont(): FontFamily = SfPro

// The files are the real text cut, so no extra letter spacing is needed any more.
internal val appTracking = 0.em
internal val appTrackingSemiBold = 0.em

// Every Material text style uses SF Pro, so screens that never set a font get it too.
internal fun appTypography(): Typography {
    val d = Typography()
    return Typography(
        displayLarge = d.displayLarge.copy(fontFamily = SfPro),
        displayMedium = d.displayMedium.copy(fontFamily = SfPro),
        displaySmall = d.displaySmall.copy(fontFamily = SfPro),
        headlineLarge = d.headlineLarge.copy(fontFamily = SfPro),
        headlineMedium = d.headlineMedium.copy(fontFamily = SfPro),
        headlineSmall = d.headlineSmall.copy(fontFamily = SfPro),
        titleLarge = d.titleLarge.copy(fontFamily = SfPro),
        titleMedium = d.titleMedium.copy(fontFamily = SfPro),
        titleSmall = d.titleSmall.copy(fontFamily = SfPro),
        bodyLarge = d.bodyLarge.copy(fontFamily = SfPro),
        bodyMedium = d.bodyMedium.copy(fontFamily = SfPro),
        bodySmall = d.bodySmall.copy(fontFamily = SfPro),
        labelLarge = d.labelLarge.copy(fontFamily = SfPro),
        labelMedium = d.labelMedium.copy(fontFamily = SfPro),
        labelSmall = d.labelSmall.copy(fontFamily = SfPro)
    )
}
