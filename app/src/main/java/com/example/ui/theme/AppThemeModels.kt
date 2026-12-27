package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

enum class ThemeSlot(val label: String, val key: String) {
    HOME("Accueil", "home"),
    CATEGORIES("Catégories", "categories"),
    WORSHIP("Culte", "worship"),
    LIBRARY("Bibliothèque", "library"),
    READER("Lecteur", "reader"),
}

enum class ReadingFont(
    val label: String,
    val styleLabel: String,
    val sampleText: String,
    val isSerif: Boolean,
) {
    LORA("Lora", "Serif éditorial", "Yimbila mu Kembisa Nzambi", true),
    LITERATA("Literata", "Serif lecture longue", "Yimbila mu Kembisa Nzambi", true),
    EB_GARAMOND("EB Garamond", "Serif classique", "Yimbila mu Kembisa Nzambi", true),
    MERRIWEATHER("Merriweather", "Serif haute lisibilité", "Yimbila mu Kembisa Nzambi", true),
    CRIMSON_PRO("Crimson Pro", "Serif liturgique", "Yimbila mu Kembisa Nzambi", true),
    PLUS_JAKARTA_SANS("Plus Jakarta", "Sans doux", "Yimbila mu Kembisa Nzambi", false),
    SOURCE_SANS_3("Source Sans 3", "Sans humaniste", "Yimbila mu Kembisa Nzambi", false),
    IBM_PLEX_SANS("IBM Plex Sans", "Sans structuré", "Yimbila mu Kembisa Nzambi", false),
    ;

    val fontFamily: FontFamily
        get() = when (this) {
            LORA -> LoraFontFamily
            LITERATA -> LiterataFontFamily
            EB_GARAMOND -> EbGaramondFontFamily
            MERRIWEATHER -> MerriweatherFontFamily
            CRIMSON_PRO -> CrimsonProFontFamily
            PLUS_JAKARTA_SANS -> PlusJakartaSansFontFamily
            SOURCE_SANS_3 -> SourceSans3FontFamily
            IBM_PLEX_SANS -> IbmPlexSansFontFamily
        }

    companion object {
        fun fromStored(name: String?, fallbackUseSerif: Boolean = true): ReadingFont {
            if (!name.isNullOrBlank()) {
                entries.firstOrNull { it.name == name }?.let { return it }
            }
            return if (fallbackUseSerif) LORA else PLUS_JAKARTA_SANS
        }
    }
}

enum class AppThemePreset(
    val label: String,
    val subtitle: String,
    val lightColorScheme: ColorScheme,
    val darkColorScheme: ColorScheme,
    val refrainAccentLight: Color,
    val refrainAccentDark: Color,
) {
    SANCTUAIRE(
        label = "Sanctuaire",
        subtitle = "Papier ivoire & bordeaux sobre",
        lightColorScheme = SanctuaireLightScheme,
        darkColorScheme = SanctuaireDarkScheme,
        refrainAccentLight = Color(0xFF9C6F21),
        refrainAccentDark = Color(0xFFDAB66E),
    ),
    PAPIER_ENCRE(
        label = "Papier d'encre",
        subtitle = "Pierre chaude & terre cuite",
        lightColorScheme = PapierEncreLightScheme,
        darkColorScheme = PapierEncreDarkScheme,
        refrainAccentLight = Color(0xFF9A4E1C),
        refrainAccentDark = Color(0xFFE0A679),
    ),
    GRAPHITE_COBALT(
        label = "Graphite & Cobalt",
        subtitle = "Neutre technique & cobalt franc",
        lightColorScheme = GraphiteCobaltLightScheme,
        darkColorScheme = GraphiteCobaltDarkScheme,
        refrainAccentLight = Color(0xFF1D4ED8),
        refrainAccentDark = Color(0xFF8FB1FA),
    ),
    MOUSSE_LIN(
        label = "Mousse & Lin",
        subtitle = "Lin écru & vert mousse",
        lightColorScheme = MousseLinLightScheme,
        darkColorScheme = MousseLinDarkScheme,
        refrainAccentLight = Color(0xFF2E5A44),
        refrainAccentDark = Color(0xFF8EC4A8),
    ),
    BRUME_ARDOISE(
        label = "Brume d'Ardoise",
        subtitle = "Gris-bleu minéral & pétrole",
        lightColorScheme = BrumeArdoiseLightScheme,
        darkColorScheme = BrumeArdoiseDarkScheme,
        refrainAccentLight = Color(0xFF2B5B6C),
        refrainAccentDark = Color(0xFF8CC2D4),
    ),
    CRAIE_CARBONE(
        label = "Craie & Carbone",
        subtitle = "Monochrome mat & bronze discret",
        lightColorScheme = CraieCarboneLightScheme,
        darkColorScheme = CraieCarboneDarkScheme,
        refrainAccentLight = Color(0xFF6B5B4B),
        refrainAccentDark = Color(0xFFCBB9A6),
    ),
    ;

    fun colorScheme(darkTheme: Boolean): ColorScheme =
        if (darkTheme) darkColorScheme else lightColorScheme

    fun refrainAccent(darkTheme: Boolean): Color =
        if (darkTheme) refrainAccentDark else refrainAccentLight

    companion object {
        fun fromStored(name: String?): AppThemePreset {
            if (!name.isNullOrBlank()) {
                entries.firstOrNull { it.name == name }?.let { return it }
            }
            return SANCTUAIRE
        }
    }
}

// 1. Sanctuaire — Warm Sacred Editorial (quiet chrome, single restrained burgundy accent)
private val SanctuaireLightScheme = lightColorScheme(
    primary = BurgundyPrimary,
    onPrimary = BurgundyOnPrimary,
    primaryContainer = BurgundyContainer,
    onPrimaryContainer = BurgundyOnContainer,
    secondary = AntiqueGoldSecondary,
    onSecondary = AntiqueGoldOnSecondary,
    secondaryContainer = AntiqueGoldContainer,
    onSecondaryContainer = AntiqueGoldOnContainer,
    tertiary = SanctuarySageTertiary,
    onTertiary = SanctuarySageOnTertiary,
    tertiaryContainer = SanctuarySageContainer,
    onTertiaryContainer = SanctuarySageOnContainer,
    background = PaperBackgroundLight,
    onBackground = InkOnSurfaceLight,
    surface = PaperSurfaceLight,
    onSurface = InkOnSurfaceLight,
    surfaceVariant = PaperSurfaceContainerLight,
    onSurfaceVariant = InkVariantLight,
    surfaceContainerLowest = PaperSurfaceLowestLight,
    surfaceContainerLow = PaperSurfaceLowLight,
    surfaceContainer = PaperSurfaceContainerLight,
    surfaceContainerHigh = PaperSurfaceHighLight,
    surfaceContainerHighest = PaperSurfaceHighestLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
)

private val SanctuaireDarkScheme = darkColorScheme(
    primary = RoseGoldPrimaryDark,
    onPrimary = RoseGoldOnPrimaryDark,
    primaryContainer = BurgundyContainerDark,
    onPrimaryContainer = BurgundyOnContainerDark,
    secondary = WarmGoldSecondaryDark,
    onSecondary = WarmGoldOnSecondaryDark,
    secondaryContainer = WarmGoldContainerDark,
    onSecondaryContainer = WarmGoldOnContainerDark,
    tertiary = SoftSageTertiaryDark,
    onTertiary = SoftSageOnTertiaryDark,
    tertiaryContainer = SoftSageContainerDark,
    onTertiaryContainer = SoftSageOnContainerDark,
    background = EspressoBackgroundDark,
    onBackground = IvoryOnSurfaceDark,
    surface = EspressoSurfaceDark,
    onSurface = IvoryOnSurfaceDark,
    surfaceVariant = EspressoSurfaceContainerDark,
    onSurfaceVariant = IvoryVariantDark,
    surfaceContainerLowest = EspressoSurfaceLowestDark,
    surfaceContainerLow = EspressoSurfaceLowDark,
    surfaceContainer = EspressoSurfaceContainerDark,
    surfaceContainerHigh = EspressoSurfaceHighDark,
    surfaceContainerHighest = EspressoSurfaceHighestDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
)

// 2. Papier d'encre — Unslop warm stone & restrained terracotta-amber accent
private val PapierEncreLightScheme = lightColorScheme(
    primary = Color(0xFF9A4E1C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF3E2D5),
    onPrimaryContainer = Color(0xFF3E1E08),
    secondary = Color(0xFF5D534A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEAE4DD),
    onSecondaryContainer = Color(0xFF28221D),
    tertiary = Color(0xFF5B6350),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE3E7DC),
    onTertiaryContainer = Color(0xFF21261B),
    background = Color(0xFFF7F5F2),
    onBackground = Color(0xFF1E1B18),
    surface = Color(0xFFF7F5F2),
    onSurface = Color(0xFF1E1B18),
    surfaceVariant = Color(0xFFECE8E2),
    onSurfaceVariant = Color(0xFF5F5851),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2EFEA),
    surfaceContainer = Color(0xFFECE8E2),
    surfaceContainerHigh = Color(0xFFE5E0D9),
    surfaceContainerHighest = Color(0xFFDDD7CE),
    outline = Color(0xFF8B8278),
    outlineVariant = Color(0xFFDAD4CB),
)

private val PapierEncreDarkScheme = darkColorScheme(
    primary = Color(0xFFE0A679),
    onPrimary = Color(0xFF3B1B05),
    primaryContainer = Color(0xFF4A2B16),
    onPrimaryContainer = Color(0xFFF6DEC9),
    secondary = Color(0xFFC2B7AC),
    onSecondary = Color(0xFF2D2721),
    secondaryContainer = Color(0xFF302B27),
    onSecondaryContainer = Color(0xFFE3DBD2),
    tertiary = Color(0xFFB5C2A3),
    onTertiary = Color(0xFF232B1A),
    tertiaryContainer = Color(0xFF303826),
    onTertiaryContainer = Color(0xFFD7E1C8),
    background = Color(0xFF161514),
    onBackground = Color(0xFFEFECE8),
    surface = Color(0xFF161514),
    onSurface = Color(0xFFEFECE8),
    surfaceVariant = Color(0xFF242220),
    onSurfaceVariant = Color(0xFFB3ABA3),
    surfaceContainerLowest = Color(0xFF11100F),
    surfaceContainerLow = Color(0xFF1F1D1B),
    surfaceContainer = Color(0xFF262321),
    surfaceContainerHigh = Color(0xFF2E2B28),
    surfaceContainerHighest = Color(0xFF383430),
    outline = Color(0xFF706860),
    outlineVariant = Color(0xFF35312D),
)

// 3. Graphite & Cobalt — Unslop quiet graphite ramp & crisp cobalt accent
private val GraphiteCobaltLightScheme = lightColorScheme(
    primary = Color(0xFF1D4ED8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDEE7FC),
    onPrimaryContainer = Color(0xFF0C235F),
    secondary = Color(0xFF4B5563),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE6E9EE),
    onSecondaryContainer = Color(0xFF1D222B),
    tertiary = Color(0xFF1E5B70),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDCECF2),
    onTertiaryContainer = Color(0xFF0D2D38),
    background = Color(0xFFF4F5F7),
    onBackground = Color(0xFF14181F),
    surface = Color(0xFFF4F5F7),
    onSurface = Color(0xFF14181F),
    surfaceVariant = Color(0xFFE8EBF0),
    onSurfaceVariant = Color(0xFF525B67),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEEEFF2),
    surfaceContainer = Color(0xFFE8EBF0),
    surfaceContainerHigh = Color(0xFFE1E5EB),
    surfaceContainerHighest = Color(0xFFD8DDE5),
    outline = Color(0xFF7F8896),
    outlineVariant = Color(0xFFD4D9E2),
)

private val GraphiteCobaltDarkScheme = darkColorScheme(
    primary = Color(0xFF8FB1FA),
    onPrimary = Color(0xFF0B2259),
    primaryContainer = Color(0xFF1C3366),
    onPrimaryContainer = Color(0xFFDDE7FD),
    secondary = Color(0xFFB4BDC9),
    onSecondary = Color(0xFF20252E),
    secondaryContainer = Color(0xFF2A2F38),
    onSecondaryContainer = Color(0xFFDCE1E8),
    tertiary = Color(0xFF8AC4D6),
    onTertiary = Color(0xFF0E2C36),
    tertiaryContainer = Color(0xFF1B3B47),
    onTertiaryContainer = Color(0xFFD2EAF2),
    background = Color(0xFF121417),
    onBackground = Color(0xFFEBEEF2),
    surface = Color(0xFF121417),
    onSurface = Color(0xFFEBEEF2),
    surfaceVariant = Color(0xFF20242A),
    onSurfaceVariant = Color(0xFFA4AEBC),
    surfaceContainerLowest = Color(0xFF0D0F12),
    surfaceContainerLow = Color(0xFF1A1D21),
    surfaceContainer = Color(0xFF21252B),
    surfaceContainerHigh = Color(0xFF292E36),
    surfaceContainerHighest = Color(0xFF333942),
    outline = Color(0xFF66707E),
    outlineVariant = Color(0xFF2D333C),
)

// 4. Mousse & Lin — Hallmark calm natural linen & deep moss green
private val MousseLinLightScheme = lightColorScheme(
    primary = Color(0xFF2E5A44),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9EAE0),
    onPrimaryContainer = Color(0xFF102B1D),
    secondary = Color(0xFF5D6659),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE5EAE1),
    onSecondaryContainer = Color(0xFF20261D),
    tertiary = Color(0xFF6E5D40),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEEE6D8),
    onTertiaryContainer = Color(0xFF2A2112),
    background = Color(0xFFF5F4EF),
    onBackground = Color(0xFF1B201C),
    surface = Color(0xFFF5F4EF),
    onSurface = Color(0xFF1B201C),
    surfaceVariant = Color(0xFFEAE8E0),
    onSurfaceVariant = Color(0xFF535B54),
    surfaceContainerLowest = Color(0xFFFCFBF8),
    surfaceContainerLow = Color(0xFFEFECE5),
    surfaceContainer = Color(0xFFEAE8E0),
    surfaceContainerHigh = Color(0xFFE2DFD6),
    surfaceContainerHighest = Color(0xFFD9D6CC),
    outline = Color(0xFF7D857D),
    outlineVariant = Color(0xFFD2CFC6),
)

private val MousseLinDarkScheme = darkColorScheme(
    primary = Color(0xFF8EC4A8),
    onPrimary = Color(0xFF0E2B1C),
    primaryContainer = Color(0xFF1E3E2E),
    onPrimaryContainer = Color(0xFFD0EBDD),
    secondary = Color(0xFFB3BEB0),
    onSecondary = Color(0xFF20271E),
    secondaryContainer = Color(0xFF283028),
    onSecondaryContainer = Color(0xFFD8E0D5),
    tertiary = Color(0xFFD4C19C),
    onTertiary = Color(0xFF2B2212),
    tertiaryContainer = Color(0xFF3A3020),
    onTertiaryContainer = Color(0xFFECDEC4),
    background = Color(0xFF121714),
    onBackground = Color(0xFFE8ECE8),
    surface = Color(0xFF121714),
    onSurface = Color(0xFFE8ECE8),
    surfaceVariant = Color(0xFF1F2722),
    onSurfaceVariant = Color(0xFFA2AEA5),
    surfaceContainerLowest = Color(0xFF0E1210),
    surfaceContainerLow = Color(0xFF1A211D),
    surfaceContainer = Color(0xFF212924),
    surfaceContainerHigh = Color(0xFF29332D),
    surfaceContainerHighest = Color(0xFF323D36),
    outline = Color(0xFF637067),
    outlineVariant = Color(0xFF2B352F),
)

// 5. Brume d'Ardoise — Hallmark cool mineral slate & quiet petrol blue
private val BrumeArdoiseLightScheme = lightColorScheme(
    primary = Color(0xFF2B5B6C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD7E7EC),
    onPrimaryContainer = Color(0xFF0E2A34),
    secondary = Color(0xFF53606D),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2E8EE),
    onSecondaryContainer = Color(0xFF1A232C),
    tertiary = Color(0xFF4F5D75),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE2E6EE),
    onTertiaryContainer = Color(0xFF1B2331),
    background = Color(0xFFF3F5F8),
    onBackground = Color(0xFF161C23),
    surface = Color(0xFFF3F5F8),
    onSurface = Color(0xFF161C23),
    surfaceVariant = Color(0xFFE6EBF0),
    onSurfaceVariant = Color(0xFF505C68),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFECEFF3),
    surfaceContainer = Color(0xFFE6EBF0),
    surfaceContainerHigh = Color(0xFFDFE5EC),
    surfaceContainerHighest = Color(0xFFD6DEE7),
    outline = Color(0xFF7B8794),
    outlineVariant = Color(0xFFD0D8E2),
)

private val BrumeArdoiseDarkScheme = darkColorScheme(
    primary = Color(0xFF8CC2D4),
    onPrimary = Color(0xFF0D2A34),
    primaryContainer = Color(0xFF1C3C47),
    onPrimaryContainer = Color(0xFFCDE6EE),
    secondary = Color(0xFFAEBAC6),
    onSecondary = Color(0xFF1D252E),
    secondaryContainer = Color(0xFF252F3A),
    onSecondaryContainer = Color(0xFFD6E0EA),
    tertiary = Color(0xFFAEBBD4),
    onTertiary = Color(0xFF1B2332),
    tertiaryContainer = Color(0xFF263042),
    onTertiaryContainer = Color(0xFFD7E0F0),
    background = Color(0xFF11151B),
    onBackground = Color(0xFFE7ECF2),
    surface = Color(0xFF11151B),
    onSurface = Color(0xFFE7ECF2),
    surfaceVariant = Color(0xFF1E2630),
    onSurfaceVariant = Color(0xFF9EABBA),
    surfaceContainerLowest = Color(0xFF0D1015),
    surfaceContainerLow = Color(0xFF191F28),
    surfaceContainer = Color(0xFF202833),
    surfaceContainerHigh = Color(0xFF28323F),
    surfaceContainerHighest = Color(0xFF313D4D),
    outline = Color(0xFF606E7E),
    outlineVariant = Color(0xFF2A3442),
)

// 6. Craie & Carbone — Hallmark radical monochrome with discreet warm bronze
private val CraieCarboneLightScheme = lightColorScheme(
    primary = Color(0xFF1F2022),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE4E4E1),
    onPrimaryContainer = Color(0xFF141517),
    secondary = Color(0xFF6B5B4B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFECE6DF),
    onSecondaryContainer = Color(0xFF2B221A),
    tertiary = Color(0xFF4F5154),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE7E7E5),
    onTertiaryContainer = Color(0xFF1D1E20),
    background = Color(0xFFF6F6F5),
    onBackground = Color(0xFF181818),
    surface = Color(0xFFF6F6F5),
    onSurface = Color(0xFF181818),
    surfaceVariant = Color(0xFFECECEB),
    onSurfaceVariant = Color(0xFF5A5A58),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F1F0),
    surfaceContainer = Color(0xFFECECEB),
    surfaceContainerHigh = Color(0xFFE5E5E3),
    surfaceContainerHighest = Color(0xFFDDDDDB),
    outline = Color(0xFF838380),
    outlineVariant = Color(0xFFD6D6D3),
)

private val CraieCarboneDarkScheme = darkColorScheme(
    primary = Color(0xFFEAEAE8),
    onPrimary = Color(0xFF161616),
    primaryContainer = Color(0xFF30302E),
    onPrimaryContainer = Color(0xFFF2F2F0),
    secondary = Color(0xFFCBB9A6),
    onSecondary = Color(0xFF2D231A),
    secondaryContainer = Color(0xFF383028),
    onSecondaryContainer = Color(0xFFE8DBD0),
    tertiary = Color(0xFFC2C2C0),
    onTertiary = Color(0xFF222221),
    tertiaryContainer = Color(0xFF2E2E2C),
    onTertiaryContainer = Color(0xFFE4E4E2),
    background = Color(0xFF131313),
    onBackground = Color(0xFFEDEDEB),
    surface = Color(0xFF131313),
    onSurface = Color(0xFFEDEDEB),
    surfaceVariant = Color(0xFF222222),
    onSurfaceVariant = Color(0xFFA8A8A5),
    surfaceContainerLowest = Color(0xFF0E0E0E),
    surfaceContainerLow = Color(0xFF1C1C1C),
    surfaceContainer = Color(0xFF242424),
    surfaceContainerHigh = Color(0xFF2D2D2D),
    surfaceContainerHighest = Color(0xFF363636),
    outline = Color(0xFF696966),
    outlineVariant = Color(0xFF30302E),
)
