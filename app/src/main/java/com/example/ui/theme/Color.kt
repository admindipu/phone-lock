package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Mobi World Matte-Black & Metallic Gold Palette
val ObsidianBlack = Color(0xFF0A0A0C)
val MatteCharcoal = Color(0xFF131317)
val GraphiteSurface = Color(0xFF1B1C22)
val ElevatedCarbon = Color(0xFF24262E)
val SubtleBorder = Color(0xFF2F323C)

val MetallicGold = Color(0xFFD4AF37)
val BrushedGoldLight = Color(0xFFF3D578)
val DeepBronzeGold = Color(0xFF9C7A1C)
val GoldContainerDark = Color(0xFF2B2310)

val IvoryPrimary = Color(0xFFF5F3EE)
val SilverSecondary = Color(0xFFB5B7C0)
val SlateMuted = Color(0xFF7D818E)

// Semantic Status Colors
val EmeraldVerified = Color(0xFF2ECC71)
val EmeraldSurface = Color(0xFF12281D)
val AmberDueSoon = Color(0xFFF59E0B)
val AmberSurface = Color(0xFF2B210E)
val CrimsonOverdue = Color(0xFFEF4444)
val CrimsonSurface = Color(0xFF2C1316)
val CobaltInfo = Color(0xFF38BDF8)
val CobaltSurface = Color(0xFF112432)

// Signature Brushes
val GoldMetallicBrush = Brush.linearGradient(
    colors = listOf(BrushedGoldLight, MetallicGold, DeepBronzeGold)
)

val ObsidianCardBrush = Brush.verticalGradient(
    colors = listOf(ElevatedCarbon, GraphiteSurface)
)
