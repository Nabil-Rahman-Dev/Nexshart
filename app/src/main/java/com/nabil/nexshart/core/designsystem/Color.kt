package com.nabil.nexshart.core.designsystem

import androidx.compose.ui.graphics.Color

// Core Obsidian Palette (Deep Black Liquid Glass)
val ObsidianBlack = Color(0xFF05060A)
val ObsidianSurface = Color(0xFF0B0E17)
val ObsidianCard = Color(0xFF101524)
val ObsidianCardElevated = Color(0xFF161D30)
val ObsidianStroke = Color(0x28FFFFFF)
val ObsidianStrokeStrong = Color(0x45FFFFFF)

// Crisp Frost Light Palette
val FrostBackground = Color(0xFFF3F6FC)
val FrostSurface = Color(0xFFFFFFFF)
val FrostCard = Color(0xFFE9EFFA)
val FrostCardElevated = Color(0xFFF9FBFF)
val FrostStroke = Color(0x1F0A1429)

// Primary Brand Accents
val ElectricBlue = Color(0xFF2D8CFF)
val HyperCyan = Color(0xFF00E5FF)
val ElectricViolet = Color(0xFF7C4DFF)
val NeonPurple = Color(0xFFA855F7)

// Semantic Colors
val StatusEmerald = Color(0xFF10E59B)
val StatusAmber = Color(0xFFFFB020)
val StatusCoral = Color(0xFFFF5271)
val StatusSlate = Color(0xFF8B98B8)

// Text Hierarchy
val DarkTextPrimary = Color(0xFFF2F6FF)
val DarkTextSecondary = Color(0xFFA3B1CC)
val DarkTextTertiary = Color(0xFF6B7894)

val LightTextPrimary = Color(0xFF0B1221)
val LightTextSecondary = Color(0xFF475569)
val LightTextTertiary = Color(0xFF64748B)

enum class AccentPreset(
    val id: String,
    val label: String,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color
) {
    ELECTRIC_BLUE("electric_blue", "Electric Blue", ElectricBlue, ElectricViolet, HyperCyan),
    HYPER_VIOLET("hyper_violet", "Hyper Violet", ElectricViolet, ElectricBlue, NeonPurple),
    CYBER_EMERALD("cyber_emerald", "Cyber Emerald", StatusEmerald, HyperCyan, ElectricBlue),
    SOLAR_AMBER("solar_amber", "Solar Amber", StatusAmber, Color(0xFFFF6D3B), ElectricViolet);

    companion object {
        fun fromId(id: String): AccentPreset = entries.firstOrNull { it.id == id } ?: ELECTRIC_BLUE
    }
}
