package com.clearshot.ai.camera

/**
 * Vivo X200-inspired ZEISS Color Science Profiles.
 */
enum class ZeissColorStyle(
    val label: String,
    val shortLabel: String,
    val description: String
) {
    ZEISS_NATURAL(
        label = "ZEISS Natural",
        shortLabel = "ZEISS Nat",
        description = "True-to-life neutral color, accurate skin tones & zero oversaturation"
    ),
    VIVID(
        label = "Vivid",
        shortLabel = "Vivid",
        description = "Punchy contrast & vibrant color for landscapes and social shots"
    ),
    ZEISS_TEXTURED(
        label = "ZEISS Textured",
        shortLabel = "Textured",
        description = "Filmic micro-contrast, rich shadows & subtle optical vignette"
    ),
    ZEISS_BW(
        label = "ZEISS B&W",
        shortLabel = "B&W",
        description = "Classic high-acutance monochrome with silver-halide tone curve"
    );

    companion object {
        fun fromLabel(label: String): ZeissColorStyle {
            return entries.find {
                it.label.equals(label, ignoreCase = true) ||
                    it.name.equals(label, ignoreCase = true)
            } ?: ZEISS_NATURAL
        }
    }
}

/**
 * Vivo X200-inspired ZEISS Multifocal Portrait Bokeh Lens Styles.
 */
enum class ZeissBokehStyle(
    val label: String,
    val focalEquiv: String,
    val description: String
) {
    PLANAR(
        label = "Planar",
        focalEquiv = "50mm",
        description = "Creamy circular disc bokeh with balanced subject separation"
    ),
    BIOTAR(
        label = "Biotar",
        focalEquiv = "58mm",
        description = "Classic swirly cat-eye bokeh highlights around the subject"
    ),
    DISTAGON(
        label = "Distagon",
        focalEquiv = "35mm",
        description = "Environmental portrait bokeh with crisp edge & subtle blade geometry"
    ),
    SONNAR(
        label = "Sonnar",
        focalEquiv = "85mm",
        description = "Ultra-shallow dreamy falloff with smooth highlight roll-off"
    ),
    CINE_FLARE(
        label = "Cine-flare",
        focalEquiv = "50mm",
        description = "Anamorphic oval bokeh with subtle cinematic highlight flare"
    )
}
