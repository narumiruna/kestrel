package dev.narumi.kestrel.feature.favorites

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

internal val favoritesShape = RoundedCornerShape(18.dp)

private val ColorScheme.lightSurface: Boolean
    get() = surface.luminance() > 0.5f

internal val ColorScheme.favoritesInk: Color
    get() = if (lightSurface) Color(0xFF152235) else onSurface

internal val ColorScheme.favoritesMuted: Color
    get() = if (lightSurface) Color(0xFF53647A) else onSurfaceVariant

internal val ColorScheme.favoritesSoft: Color
    get() = if (lightSurface) Color(0xFFEDF2FA) else surfaceContainerHigh

internal val ColorScheme.favoritesAccent: Color
    get() = if (lightSurface) Color(0xFF174FBC) else primary

internal val ColorScheme.favoritesDivider: Color
    get() = if (lightSurface) Color(0xFFE2E9F2) else outlineVariant
