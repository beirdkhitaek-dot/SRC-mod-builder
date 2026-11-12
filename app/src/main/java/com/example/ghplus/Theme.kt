package com.example.ghplus

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// ── Neon dark palette ──────────────────────────────────────────────────────
val Background   = Color(0xFF0A0A0F)
val Surface0     = Color(0xFF12121A)
val Surface1     = Color(0xFF1A1A26)
val Surface2     = Color(0xFF22223A)
val GlassStroke  = Color(0x14FFFFFF)

val Purple       = Color(0xFF7C3AED)
val Blue         = Color(0xFF2563EB)
val Cyan         = Color(0xFF06B6D4)
val NeonGreen    = Color(0xFF10B981)
val NeonRed      = Color(0xFFEF4444)
val NeonYellow   = Color(0xFFF59E0B)

val TextPrimary   = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFF94A3B8)
val TextMuted     = Color(0xFF475569)

val GradientStart = Purple
val GradientEnd   = Cyan

private val DarkColors = darkColorScheme(
    background        = Background,
    surface           = Surface0,
    surfaceVariant    = Surface1,
    primary           = Purple,
    secondary         = Cyan,
    tertiary          = NeonGreen,
    onBackground      = TextPrimary,
    onSurface         = TextPrimary,
    onPrimary         = TextPrimary,
    outline           = GlassStroke,
    error             = NeonRed,
)

@Composable
fun GHPlusTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography  = Typography(),
        content     = content
    )
}
