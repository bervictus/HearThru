package com.bervictus.hearthru.widget

import android.content.Context
import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.unit.ColorProvider
import com.bervictus.hearthru.model.ThemeMode
import com.bervictus.hearthru.ui.theme.BackgroundDark
import com.bervictus.hearthru.ui.theme.BackgroundLight
import com.bervictus.hearthru.ui.theme.ErrorContainerDark
import com.bervictus.hearthru.ui.theme.ErrorContainerLight
import com.bervictus.hearthru.ui.theme.ErrorDark
import com.bervictus.hearthru.ui.theme.ErrorLight
import com.bervictus.hearthru.ui.theme.OnPrimaryDark
import com.bervictus.hearthru.ui.theme.OnPrimaryLight
import com.bervictus.hearthru.ui.theme.OnSurfaceDark
import com.bervictus.hearthru.ui.theme.OnSurfaceLight
import com.bervictus.hearthru.ui.theme.OnSurfaceVariantDark
import com.bervictus.hearthru.ui.theme.OnSurfaceVariantLight
import com.bervictus.hearthru.ui.theme.OutlineVariantDark
import com.bervictus.hearthru.ui.theme.OutlineVariantLight
import com.bervictus.hearthru.ui.theme.PrimaryDark
import com.bervictus.hearthru.ui.theme.PrimaryLight
import com.bervictus.hearthru.ui.theme.SurfaceContainerHighDark
import com.bervictus.hearthru.ui.theme.SurfaceContainerHighLight
import com.bervictus.hearthru.ui.theme.SurfaceContainerLowDark
import com.bervictus.hearthru.ui.theme.SurfaceContainerLowLight
import com.bervictus.hearthru.ui.theme.TertiaryDark
import com.bervictus.hearthru.ui.theme.TertiaryLight

data class WidgetPalette(
    val cardBg: ColorProvider,
    val surfaceLow: ColorProvider,
    val surfaceHigh: ColorProvider,
    val border: ColorProvider,
    val accentBorder: ColorProvider,
    val primary: ColorProvider,
    val onPrimary: ColorProvider,
    val onSurface: ColorProvider,
    val onSurfaceMuted: ColorProvider,
    val tertiary: ColorProvider,
    val error: ColorProvider,
    val errorContainer: ColorProvider
)

private data class RawPalette(
    val cardBg: Color,
    val surfaceLow: Color,
    val surfaceHigh: Color,
    val border: Color,
    val accentBorder: Color,
    val primary: Color,
    val onPrimary: Color,
    val onSurface: Color,
    val onSurfaceMuted: Color,
    val tertiary: Color,
    val error: Color,
    val errorContainer: Color
)

fun resolveWidgetPalette(
    context: Context,
    themeMode: ThemeMode,
    useDynamicColor: Boolean
): WidgetPalette {
    val (light, dark) = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val l = dynamicLightColorScheme(context)
        val d = dynamicDarkColorScheme(context)
        RawPalette(
            cardBg = l.background,
            surfaceLow = l.surfaceContainerLow,
            surfaceHigh = l.surfaceContainerHigh,
            border = l.outlineVariant,
            accentBorder = l.primary.copy(alpha = 0.55f),
            primary = l.primary,
            onPrimary = l.onPrimary,
            onSurface = l.onSurface,
            onSurfaceMuted = l.onSurfaceVariant,
            tertiary = l.tertiary,
            error = l.error,
            errorContainer = l.errorContainer
        ) to RawPalette(
            cardBg = d.background,
            surfaceLow = d.surfaceContainerLow,
            surfaceHigh = d.surfaceContainerHigh,
            border = d.outlineVariant,
            accentBorder = d.primary.copy(alpha = 0.55f),
            primary = d.primary,
            onPrimary = d.onPrimary,
            onSurface = d.onSurface,
            onSurfaceMuted = d.onSurfaceVariant,
            tertiary = d.tertiary,
            error = d.error,
            errorContainer = d.errorContainer
        )
    } else {
        RawPalette(
            cardBg = BackgroundLight,
            surfaceLow = SurfaceContainerLowLight,
            surfaceHigh = SurfaceContainerHighLight,
            border = OutlineVariantLight,
            accentBorder = PrimaryLight.copy(alpha = 0.55f),
            primary = PrimaryLight,
            onPrimary = OnPrimaryLight,
            onSurface = OnSurfaceLight,
            onSurfaceMuted = OnSurfaceVariantLight,
            tertiary = TertiaryLight,
            error = ErrorLight,
            errorContainer = ErrorContainerLight
        ) to RawPalette(
            cardBg = BackgroundDark,
            surfaceLow = SurfaceContainerLowDark,
            surfaceHigh = SurfaceContainerHighDark,
            border = OutlineVariantDark,
            accentBorder = PrimaryDark.copy(alpha = 0.55f),
            primary = PrimaryDark,
            onPrimary = OnPrimaryDark,
            onSurface = OnSurfaceDark,
            onSurfaceMuted = OnSurfaceVariantDark,
            tertiary = TertiaryDark,
            error = ErrorDark,
            errorContainer = ErrorContainerDark
        )
    }

    fun pick(day: Color, night: Color): ColorProvider = when (themeMode) {
        ThemeMode.LIGHT -> ColorProvider(day)
        ThemeMode.DARK -> ColorProvider(night)
        ThemeMode.SYSTEM -> DayNightColorProvider(day = day, night = night)
    }

    return WidgetPalette(
        cardBg = pick(light.cardBg, dark.cardBg),
        surfaceLow = pick(light.surfaceLow, dark.surfaceLow),
        surfaceHigh = pick(light.surfaceHigh, dark.surfaceHigh),
        border = pick(light.border, dark.border),
        accentBorder = pick(light.accentBorder, dark.accentBorder),
        primary = pick(light.primary, dark.primary),
        onPrimary = pick(light.onPrimary, dark.onPrimary),
        onSurface = pick(light.onSurface, dark.onSurface),
        onSurfaceMuted = pick(light.onSurfaceMuted, dark.onSurfaceMuted),
        tertiary = pick(light.tertiary, dark.tertiary),
        error = pick(light.error, dark.error),
        errorContainer = pick(light.errorContainer, dark.errorContainer)
    )
}
