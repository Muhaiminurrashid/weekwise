package com.weekwise.app.domain.model

enum class ThemeMode(val displayName: String, val description: String) {
    SYSTEM("System", "Match device setting"),
    LIGHT("Light", "Bright & crisp"),
    DARK("Dark", "Low-light comfort")
}

enum class ThemeCategory(val label: String) {
    CLASSIC("Classic & Balanced"),
    SOFT_WARM("Soft & Warm"),
    BOLD_SLEEK("Bold & Sleek")
}

enum class AppThemePalette(
    val displayName: String,
    val subtitle: String,
    val category: ThemeCategory
) {
    OCEAN_BLUE("Ocean Blue", "Crisp cobalt & teal", ThemeCategory.CLASSIC),
    EMERALD_MINT("Emerald Mint", "Fresh wealth & calm", ThemeCategory.CLASSIC),
    ROSE_QUARTZ("Rose Quartz", "Dusty rose & warm oat", ThemeCategory.SOFT_WARM),
    LAVENDER_MIST("Lavender Mist", "Soft lilac & iris", ThemeCategory.SOFT_WARM),
    PEACH_BLOSSOM("Peach Blossom", "Warm coral & cream", ThemeCategory.SOFT_WARM),
    SAGE_BOTANICAL("Sage Botanical", "Organic olive & linen", ThemeCategory.SOFT_WARM),
    MIDNIGHT_SLATE("Midnight Slate", "Steel sky & deep navy", ThemeCategory.BOLD_SLEEK),
    EXECUTIVE_GOLD("Executive Gold", "Champagne gold & obsidian", ThemeCategory.BOLD_SLEEK),
    WARM_CHARCOAL("Warm Charcoal", "Burnt amber & stone", ThemeCategory.BOLD_SLEEK),
    CRIMSON_CARBON("Crimson Carbon", "Bold crimson & graphite", ThemeCategory.BOLD_SLEEK)
}

enum class CornerStyle(
    val displayName: String,
    val extraSmallDp: Int,
    val smallDp: Int,
    val mediumDp: Int,
    val largeDp: Int,
    val extraLargeDp: Int
) {
    SHARP("Sharp", 4, 6, 8, 12, 16),
    BALANCED("Balanced", 8, 12, 16, 22, 28),
    ROUNDED("Soft", 12, 16, 22, 28, 32),
    PILL("Extra Round", 16, 20, 28, 32, 36)
}

enum class FontStyle(val displayName: String, val sampleText: String) {
    SANS("Modern Sans", "Aa"),
    SERIF("Editorial Serif", "Aa"),
    MONO("Tabular Mono", "01")
}
