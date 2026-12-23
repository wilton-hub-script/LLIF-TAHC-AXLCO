package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Deep Obsidian Dark Surfaces
val ObsidianBg = Color(0xFF090D16)
val ObsidianSurface = Color(0xFF101624)
val ObsidianSurfaceElevated = Color(0xFF161F33)
val ObsidianSurfaceHigh = Color(0xFF1E2A44)
val ObsidianBorder = Color(0xFF25324E)
val ObsidianTextPrimary = Color(0xFFF1F5F9)
val ObsidianTextSecondary = Color(0xFF94A3B8)
val ObsidianTextMuted = Color(0xFF64748B)

// Status & Semantic Colors
val StatusOnlineGreen = Color(0xFF22C55E)
val CheckReadBlue = Color(0xFF38BDF8) // Vibrant double blue check
val CheckGray = Color(0xFF94A3B8)
val DangerRed = Color(0xFFF43F5E)
val WarningAmber = Color(0xFFF59E0B)

enum class AccentTheme(
    val key: String,
    val label: String,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val bubbleOutgoing: Color,
    val bubbleOutgoingEnd: Color
) {
    CYAN(
        key = "cyan",
        label = "Cian Nexo",
        primary = Color(0xFF00E5C3),
        onPrimary = Color(0xFF04211D),
        primaryContainer = Color(0xFF0A3A33),
        onPrimaryContainer = Color(0xFFA7FDE9),
        secondary = Color(0xFF3B82F6),
        bubbleOutgoing = Color(0xFF0C4A46),
        bubbleOutgoingEnd = Color(0xFF0E3A5C)
    ),
    SAPPHIRE(
        key = "sapphire",
        label = "Zafiro",
        primary = Color(0xFF3B82F6),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFF172C54),
        onPrimaryContainer = Color(0xFFBFDBFE),
        secondary = Color(0xFF38BDF8),
        bubbleOutgoing = Color(0xFF1D4ED8),
        bubbleOutgoingEnd = Color(0xFF1E3A8A)
    ),
    EMERALD(
        key = "emerald",
        label = "Esmeralda",
        primary = Color(0xFF10B981),
        onPrimary = Color(0xFF052419),
        primaryContainer = Color(0xFF0D382B),
        onPrimaryContainer = Color(0xFFA7F3D0),
        secondary = Color(0xFF34D399),
        bubbleOutgoing = Color(0xFF065F46),
        bubbleOutgoingEnd = Color(0xFF064E3B)
    ),
    AMETHYST(
        key = "amethyst",
        label = "Amatista",
        primary = Color(0xFFA78BFA),
        onPrimary = Color(0xFF1E103D),
        primaryContainer = Color(0xFF2E1E59),
        onPrimaryContainer = Color(0xFFDDD6FE),
        secondary = Color(0xFFC084FC),
        bubbleOutgoing = Color(0xFF4C1D95),
        bubbleOutgoingEnd = Color(0xFF3B0764)
    ),
    CORAL(
        key = "coral",
        label = "Coral",
        primary = Color(0xFFFB7185),
        onPrimary = Color(0xFF2F0812),
        primaryContainer = Color(0xFF4C1423),
        onPrimaryContainer = Color(0xFFFECDD3),
        secondary = Color(0xFFFDA4AF),
        bubbleOutgoing = Color(0xFF881337),
        bubbleOutgoingEnd = Color(0xFF5B1435)
    ),
    AMBER(
        key = "amber",
        label = "Ámbar",
        primary = Color(0xFFF59E0B),
        onPrimary = Color(0xFF291702),
        primaryContainer = Color(0xFF452807),
        onPrimaryContainer = Color(0xFFFDE68A),
        secondary = Color(0xFFFBBF24),
        bubbleOutgoing = Color(0xFF78350F),
        bubbleOutgoingEnd = Color(0xFF5C280A)
    );

    companion object {
        fun fromKey(key: String?): AccentTheme =
            entries.firstOrNull { it.key == key } ?: CYAN
    }
}

enum class BubbleStyle(
    val key: String,
    val label: String,
    val description: String
) {
    MODERN("modern", "Moderna", "Esquinas suaves con cola sutil"),
    CAPSULE("capsule", "Cápsula", "Bordes muy redondeados"),
    ROUNDED("rounded", "Clásica", "Equilibrada y compacta"),
    SHARP("sharp", "Geométrica", "Estilo minimalista recto");

    companion object {
        fun fromKey(key: String?): BubbleStyle =
            entries.firstOrNull { it.key == key } ?: MODERN
    }
}

enum class NotificationSound(
    val key: String,
    val label: String,
    val description: String
) {
    DEFAULT("default", "Nexo Pulso", "Tono predeterminado del sistema"),
    CRYSTAL("crystal", "Cristal", "Campana suave y limpia"),
    AURORA("aurora", "Aurora", "Timbre cálido ascendente"),
    BRIEF("brief", "Discreto", "Notificación corta y sutil"),
    SILENT("silent", "Silencio", "Solo aviso visual sin sonido");

    companion object {
        fun fromKey(key: String?): NotificationSound =
            entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

enum class ChatWallpaper(
    val key: String,
    val label: String
) {
    OBSIDIAN("obsidian", "Obsidiana"),
    MIDNIGHT("midnight", "Medianoche"),
    GRID("grid", "Retícula"),
    AURORA("aurora", "Aurora");

    companion object {
        fun fromKey(key: String?): ChatWallpaper =
            entries.firstOrNull { it.key == key } ?: OBSIDIAN
    }
}

val AvatarPaletteHex = listOf(
    "#00E5C3", "#3B82F6", "#10B981", "#A78BFA", "#FB7185", "#F59E0B", "#06B6D4", "#6366F1"
)
