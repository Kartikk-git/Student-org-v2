package com.kartik.studentorganizer.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/*
 * "Paper & Ink" palette.
 *
 * The app is meant to feel like a well-kept notebook: warm paper backgrounds,
 * ink-dark text, one gold accent. Nothing neon, nothing gradient-heavy.
 *
 * Material roles handle the basics; OrganizerColors carries the extra tokens the
 * app needs for decorative gradients, glass surfaces and status accents. Screens
 * should use MaterialTheme.colorScheme or MaterialTheme.organizerColors - never
 * raw hex.
 */

// ---- Light: paper and ink ---------------------------------------------------

internal val PaperBackground = Color(0xFFFFFDF5)
internal val PaperSurface = Color(0xFFFFFDF5)
internal val PaperSurfaceVariant = Color(0xFFF3ECDA)
internal val PaperSurfaceContainerLowest = Color(0xFFFFFFFF)
internal val PaperSurfaceContainerLow = Color(0xFFFFFBEF)
internal val PaperSurfaceContainer = Color(0xFFFBF5E6)
internal val PaperSurfaceContainerHigh = Color(0xFFF6EFDD)
internal val PaperSurfaceContainerHighest = Color(0xFFF1E9D4)
internal val PaperSurfaceDim = Color(0xFFEFE8D6)
internal val PaperInk = Color(0xFF3B3A36)
internal val PaperOnInk = Color(0xFFFFFDF5)
internal val PaperInkContainer = Color(0xFFF7E7A6)
internal val PaperOnInkContainer = Color(0xFF2A2822)
internal val PaperSecondary = Color(0xFF6E6653)
internal val PaperOnSecondary = Color(0xFFFFFDF5)
internal val PaperSecondaryContainer = Color(0xFFEFE7D2)
internal val PaperOnSecondaryContainer = Color(0xFF2E2B22)
internal val PaperTertiary = Color(0xFF8A6D00)
internal val PaperOnTertiary = Color(0xFFFFFDF5)
internal val PaperTertiaryContainer = Color(0xFFFFE9A8)
internal val PaperOnTertiaryContainer = Color(0xFF2B2300)
internal val PaperOnBackground = Color(0xFF1F1E1B)
internal val PaperOnSurfaceVariant = Color(0xFF6B6455)
internal val PaperOutline = Color(0xFFC9BFA4)
internal val PaperOutlineVariant = Color(0xFFE4DABA)
internal val PaperError = Color(0xFFDC2626)
internal val PaperOnError = Color(0xFFFFFFFF)
internal val PaperErrorContainer = Color(0xFFFEE2E2)
internal val PaperOnErrorContainer = Color(0xFF7F1D1D)
internal val PaperInverseSurface = Color(0xFF2E2C27)
internal val PaperInverseOnSurface = Color(0xFFFFFDF5)
internal val PaperInversePrimary = Color(0xFFF5C518)
internal val PaperScrim = Color(0xFF000000)

// ---- Dark: ink and candlelight ----------------------------------------------

internal val InkBackground = Color(0xFF161616)
internal val InkSurface = Color(0xFF1C1C1B)
internal val InkSurfaceVariant = Color(0xFF2A2A28)
internal val InkSurfaceContainerLowest = Color(0xFF111111)
internal val InkSurfaceContainerLow = Color(0xFF1A1A19)
internal val InkSurfaceContainer = Color(0xFF1F1F1E)
internal val InkSurfaceContainerHigh = Color(0xFF252523)
internal val InkSurfaceContainerHighest = Color(0xFF2C2C2A)
internal val InkSurfaceDim = Color(0xFF111111)
internal val InkSurfaceBright = Color(0xFF3A3A37)
internal val InkPaper = Color(0xFFE9E8E3)
internal val InkOnPaper = Color(0xFF1B1A17)
internal val InkPaperContainer = Color(0xFF4A3E12)
internal val InkOnPaperContainer = Color(0xFFFFE9A8)
internal val InkSecondary = Color(0xFFC9C2B2)
internal val InkOnSecondary = Color(0xFF2E2B22)
internal val InkSecondaryContainer = Color(0xFF3A372E)
internal val InkOnSecondaryContainer = Color(0xFFE9E5DA)
internal val InkTertiary = Color(0xFFEFC74E)
internal val InkOnTertiary = Color(0xFF2B2300)
internal val InkTertiaryContainer = Color(0xFF5A4700)
internal val InkOnTertiaryContainer = Color(0xFFFFE9A8)
internal val InkOnBackground = Color(0xFFEFEEED)
internal val InkOnSurfaceVariant = Color(0xFFBDB8AC)
internal val InkOutline = Color(0xFF55524A)
internal val InkOutlineVariant = Color(0xFF3A3936)
internal val InkError = Color(0xFFF87171)
internal val InkOnError = Color(0xFF450A0A)
internal val InkErrorContainer = Color(0xFF7F1D1D)
internal val InkOnErrorContainer = Color(0xFFFEE2E2)
internal val InkInverseSurface = Color(0xFFEFEEED)
internal val InkInverseOnSurface = Color(0xFF1F1E1B)
internal val InkInversePrimary = Color(0xFF3B3A36)

/**
 * Accent tokens for one Organization portal. Students keep the warm paper/gold
 * identity; Faculty and Administration get their own treatment so the three
 * login screens and shells read differently at a glance.
 */
@Immutable
data class PortalPalette(
    val accent: Color,
    val onAccent: Color,
    val container: Color,
    val onContainer: Color,
)

@Immutable
data class OrganizerColors(
    val gradientStart: Color,
    val gradientMiddle: Color,
    val gradientEnd: Color,
    val onGradient: Color,
    val glow: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val info: Color,
    val glass: Color,
    val glassBorder: Color,
    val glassStrong: Color,
    val studentPortal: PortalPalette,
    val facultyPortal: PortalPalette,
    val adminPortal: PortalPalette,
)

internal val DarkOrganizerColors = OrganizerColors(
    // Candlelight gold on ink. Used for circular accents, rings and avatars.
    gradientStart = Color(0xFFEFC74E),
    gradientMiddle = Color(0xFFE3B22F),
    gradientEnd = Color(0xFFB08A16),
    onGradient = Color(0xFF161616),
    glow = Color(0xFFEFC74E),
    success = Color(0xFF4ADE80),
    warning = Color(0xFFFBBF24),
    danger = Color(0xFFF87171),
    info = Color(0xFF60A5FA),
    glass = Color(0xE0242423),
    glassBorder = Color(0xFF3A3936),
    glassStrong = Color(0xFF2A2A28),
    studentPortal = PortalPalette(
        accent = Color(0xFFEFC74E),
        onAccent = Color(0xFF2B2300),
        container = Color(0xFF4A3E12),
        onContainer = Color(0xFFFFE9A8),
    ),
    facultyPortal = PortalPalette(
        accent = Color(0xFF7FB3F0),
        onAccent = Color(0xFF0B1F36),
        container = Color(0xFF1E344F),
        onContainer = Color(0xFFD8E9FF),
    ),
    adminPortal = PortalPalette(
        accent = Color(0xFFD3A6E0),
        onAccent = Color(0xFF2A1230),
        container = Color(0xFF40254A),
        onContainer = Color(0xFFF5DFFB),
    ),
)

internal val LightOrganizerColors = OrganizerColors(
    // Ink-to-brass gradient: darker than the paper so it reads as a bookmark ribbon.
    gradientStart = Color(0xFF2F2E2A),
    gradientMiddle = Color(0xFF45423A),
    gradientEnd = Color(0xFF6B5B2E),
    onGradient = Color(0xFFFFFDF5),
    glow = Color(0xFFF5C518),
    success = Color(0xFF16A34A),
    warning = Color(0xFFD97706),
    danger = Color(0xFFDC2626),
    info = Color(0xFF2563EB),
    glass = Color(0xEFFFFDF5),
    glassBorder = Color(0xFFE6DCC2),
    glassStrong = Color(0xFFFFFDF5),
    studentPortal = PortalPalette(
        accent = Color(0xFF8A6D00),
        onAccent = Color(0xFFFFFDF5),
        container = Color(0xFFFFF0C7),
        onContainer = Color(0xFF3A2C00),
    ),
    facultyPortal = PortalPalette(
        accent = Color(0xFF1D4E89),
        onAccent = Color(0xFFFFFFFF),
        container = Color(0xFFE3EEF9),
        onContainer = Color(0xFF0F2C50),
    ),
    adminPortal = PortalPalette(
        accent = Color(0xFF5B2A5E),
        onAccent = Color(0xFFFFFFFF),
        container = Color(0xFFF3E6F5),
        onContainer = Color(0xFF321538),
    ),
)

val LocalOrganizerColors = staticCompositionLocalOf { DarkOrganizerColors }

val MaterialTheme.organizerColors: OrganizerColors
    @Composable
    @ReadOnlyComposable
    get() = LocalOrganizerColors.current
