package com.buddyapps.ehreader.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buddyapps.ehreader.domain.model.ThemeFlavor
import com.buddyapps.ehreader.domain.model.ThemeMode

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private val BaseTypography = Typography()

/** Tipografia M3 completa, com alguns ajustes de leitura para telas densas de galeria. */
private val AppTypography = BaseTypography.copy(
    displayLarge = BaseTypography.displayLarge.copy(letterSpacing = (-1).sp),
    displayMedium = BaseTypography.displayMedium.copy(letterSpacing = (-0.5).sp),
    displaySmall = BaseTypography.displaySmall.copy(letterSpacing = 0.sp),
    headlineLarge = BaseTypography.headlineLarge.copy(letterSpacing = (-0.5).sp),
    headlineMedium = BaseTypography.headlineMedium.copy(letterSpacing = 0.sp),
    headlineSmall = BaseTypography.headlineSmall.copy(letterSpacing = 0.sp),
    titleLarge = BaseTypography.titleLarge.copy(letterSpacing = 0.sp),
    titleMedium = BaseTypography.titleMedium.copy(letterSpacing = 0.1.sp),
    titleSmall = BaseTypography.titleSmall.copy(letterSpacing = 0.1.sp),
    bodyLarge = BaseTypography.bodyLarge.copy(lineHeight = 24.sp),
    bodyMedium = BaseTypography.bodyMedium.copy(lineHeight = 20.sp),
    bodySmall = BaseTypography.bodySmall.copy(lineHeight = 16.sp),
    labelLarge = BaseTypography.labelLarge.copy(letterSpacing = 0.1.sp),
    labelMedium = BaseTypography.labelMedium.copy(letterSpacing = 0.5.sp),
    labelSmall = BaseTypography.labelSmall.copy(letterSpacing = 0.5.sp)
)

@Composable
fun EhReaderTheme(
    flavor: ThemeFlavor,
    mode: ThemeMode,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val darkTheme = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = when {
        flavor == ThemeFlavor.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)

        darkTheme -> darkColorScheme()
        else -> lightColorScheme()
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
