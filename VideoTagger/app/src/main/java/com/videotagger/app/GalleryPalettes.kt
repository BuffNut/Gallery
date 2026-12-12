package com.videotagger.app

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * One complete visual identity. Every screen reads these tokens through [colorScheme] (Material roles)
 * or [LocalGalleryPalette] (roles Material does not have, such as success, warning and muted text).
 */
data class GalleryPalette(
    val id: String,
    val name: String,
    val description: String,
    val background: Color,
    val surface: Color,
    val card: Color,
    val elevated: Color,
    val border: Color,
    val text: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentPressed: Color,
    val accentContainer: Color,
    val onAccent: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
)

val GalleryPalettes: List<GalleryPalette> = listOf(
    GalleryPalette(
        id = "MIDNIGHT_SLATE", name = "Midnight Slate",
        description = "Professional, balanced, cool and understated.",
        background = Color(0xFF101820), surface = Color(0xFF19232E), card = Color(0xFF24313F), elevated = Color(0xFF2D3C4B),
        border = Color(0xFF344454), text = Color(0xFFF1F4F8), textSecondary = Color(0xFFAAB8C7), textMuted = Color(0xFF788797),
        accent = Color(0xFF8AAED6), accentPressed = Color(0xFF7196C0), accentContainer = Color(0xFF293F56), onAccent = Color(0xFF101820),
        success = Color(0xFF75B89A), warning = Color(0xFFD7AC69), error = Color(0xFFD98282),
    ),
    GalleryPalette(
        id = "CARBON_PLATINUM", name = "Carbon & Platinum",
        description = "Premium, minimal, monochromatic and sophisticated.",
        background = Color(0xFF111213), surface = Color(0xFF1B1D1F), card = Color(0xFF25282B), elevated = Color(0xFF303438),
        border = Color(0xFF3A3E42), text = Color(0xFFF4F4F3), textSecondary = Color(0xFFA9ABAE), textMuted = Color(0xFF777D82),
        accent = Color(0xFFB5BEC8), accentPressed = Color(0xFF929DA9), accentContainer = Color(0xFF30363D), onAccent = Color(0xFF111213),
        success = Color(0xFF83B69A), warning = Color(0xFFD6B77A), error = Color(0xFFD78686),
    ),
    GalleryPalette(
        id = "DEEP_NAVY", name = "Deep Navy",
        description = "Technical, modern and more expressive.",
        background = Color(0xFF0C1420), surface = Color(0xFF131E2D), card = Color(0xFF1C2A3D), elevated = Color(0xFF26364B),
        border = Color(0xFF30445B), text = Color(0xFFEFF4FC), textSecondary = Color(0xFFA6B4C8), textMuted = Color(0xFF74849A),
        accent = Color(0xFF719CE0), accentPressed = Color(0xFF5684CC), accentContainer = Color(0xFF263F60), onAccent = Color(0xFF0C1420),
        success = Color(0xFF72B69A), warning = Color(0xFFD9B36F), error = Color(0xFFD9818B),
    ),
    GalleryPalette(
        id = "OBSIDIAN_CHAMPAGNE", name = "Obsidian & Champagne",
        description = "Warm, refined and luxurious.",
        background = Color(0xFF171512), surface = Color(0xFF211E19), card = Color(0xFF2D2821), elevated = Color(0xFF393228),
        border = Color(0xFF494035), text = Color(0xFFF5F0E7), textSecondary = Color(0xFFB9B0A3), textMuted = Color(0xFF837B70),
        accent = Color(0xFFC5A978), accentPressed = Color(0xFFAA8D5F), accentContainer = Color(0xFF423825), onAccent = Color(0xFF171512),
        success = Color(0xFF83B69A), warning = Color(0xFFD9B36F), error = Color(0xFFD98181),
    ),
    GalleryPalette(
        id = "GRAPHITE_BURGUNDY", name = "Graphite & Burgundy",
        description = "Distinctive, editorial and understated.",
        background = Color(0xFF171417), surface = Color(0xFF211B20), card = Color(0xFF2C242B), elevated = Color(0xFF382D36),
        border = Color(0xFF443540), text = Color(0xFFF4EFF2), textSecondary = Color(0xFFB9AEB5), textMuted = Color(0xFF847781),
        accent = Color(0xFFB77F98), accentPressed = Color(0xFF9D657F), accentContainer = Color(0xFF452E3C), onAccent = Color(0xFF171417),
        success = Color(0xFF83B69A), warning = Color(0xFFD6B477), error = Color(0xFFD98181),
    ),
    GalleryPalette(
        id = "ARCTIC_GRAPHITE", name = "Arctic Graphite",
        description = "Clean, contemporary and cool.",
        background = Color(0xFF101619), surface = Color(0xFF192226), card = Color(0xFF222E33), elevated = Color(0xFF2D3B41),
        border = Color(0xFF35464D), text = Color(0xFFF0F5F6), textSecondary = Color(0xFFA8B8BC), textMuted = Color(0xFF75878C),
        accent = Color(0xFF83B5C4), accentPressed = Color(0xFF659AAA), accentContainer = Color(0xFF29434C), onAccent = Color(0xFF101619),
        success = Color(0xFF7BB49A), warning = Color(0xFFD7B675), error = Color(0xFFD98282),
    ),
)

/** Palette used when nothing valid is saved (including values stored by older accent settings). */
const val DefaultGalleryPaletteId = "MIDNIGHT_SLATE"

fun galleryPaletteFor(id: String?): GalleryPalette =
    GalleryPalettes.firstOrNull { it.id == id } ?: GalleryPalettes.first()

fun isGalleryPaletteId(id: String?): Boolean = GalleryPalettes.any { it.id == id }

/**
 * The AMOLED variant of a palette: true black background with the surfaces stepped down, so the
 * hierarchy (background, surface, card, elevated) stays readable on black.
 */
fun GalleryPalette.amoled(): GalleryPalette = copy(
    background = Color.Black,
    surface = lerp(surface, Color.Black, 0.55f),
    card = lerp(card, Color.Black, 0.35f),
    elevated = lerp(elevated, Color.Black, 0.25f),
    accentContainer = lerp(accentContainer, Color.Black, 0.2f),
)

/** Material roles for this palette. Every Material component in the app follows these. */
fun GalleryPalette.colorScheme(): ColorScheme = darkColorScheme(
    primary = accent,
    onPrimary = onAccent,
    primaryContainer = accentContainer,
    onPrimaryContainer = text,
    inversePrimary = accentPressed,
    surfaceTint = accent,
    secondary = textSecondary,
    onSecondary = background,
    secondaryContainer = elevated,
    onSecondaryContainer = text,
    tertiary = warning,
    onTertiary = background,
    background = background,
    onBackground = text,
    surface = surface,
    onSurface = text,
    surfaceVariant = elevated,
    onSurfaceVariant = textSecondary,
    surfaceContainerLowest = lerp(background, Color.Black, 0.3f),
    surfaceContainerLow = surface,
    surfaceContainer = card,
    surfaceContainerHigh = elevated,
    surfaceContainerHighest = lerp(elevated, text, 0.06f),
    outline = border,
    outlineVariant = border,
    error = error,
    onError = background,
)

/** The palette in effect (already AMOLED-adjusted when AMOLED is on). Provided by the app theme. */
val LocalGalleryPalette = staticCompositionLocalOf { GalleryPalettes.first() }
