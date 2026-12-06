package com.clearshot.ai.camera

import android.hardware.camera2.CaptureRequest

/**
 * White Balance Kelvin Reference Presets from the Samsung Galaxy M15 5G
 * Pro Photography Guide (Section 5).
 */
data class WhiteBalanceKelvinPreset(
    val id: String,
    val label: String,
    val kelvin: Int?,
    val rangeLabel: String,
    val awbMode: Int
)

/**
 * DSLR-style Pro Mode shooting condition presets from the Samsung Galaxy M15 5G
 * Pro Photography Guide (Sections 3 & 9).
 */
data class ProShootingPreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val iso: Int,
    val isoRangeLabel: String,
    val shutterNanos: Long,
    val shutterLabel: String,
    val shutterRangeLabel: String,
    val ev: Float = 0.0f,
    val whiteBalanceKelvin: Int?,
    val wbLabel: String,
    val awbMode: Int,
    val useManualDistantFocus: Boolean = false,
    val preferredAspectRatio: String? = null,
    val practicalTip: String
)

object GalaxyM15ProPresets {

    val kelvinPresets: List<WhiteBalanceKelvinPreset> = listOf(
        WhiteBalanceKelvinPreset(
            id = "auto",
            label = "Auto",
            kelvin = null,
            rangeLabel = "Auto WB",
            awbMode = CaptureRequest.CONTROL_AWB_MODE_AUTO
        ),
        WhiteBalanceKelvinPreset(
            id = "candle",
            label = "Candle",
            kelvin = 2300,
            rangeLabel = "2000–2500 K",
            awbMode = CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT
        ),
        WhiteBalanceKelvinPreset(
            id = "warm_indoor",
            label = "Warm",
            kelvin = 3200,
            rangeLabel = "3000–3500 K",
            awbMode = CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT
        ),
        WhiteBalanceKelvinPreset(
            id = "fluorescent",
            label = "Mixed",
            kelvin = 4200,
            rangeLabel = "4000–4500 K",
            awbMode = CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT
        ),
        WhiteBalanceKelvinPreset(
            id = "daylight",
            label = "Daylight",
            kelvin = 5500,
            rangeLabel = "5200–5600 K",
            awbMode = CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT
        ),
        WhiteBalanceKelvinPreset(
            id = "cloudy",
            label = "Cloudy",
            kelvin = 6200,
            rangeLabel = "6000–6500 K",
            awbMode = CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT
        ),
        WhiteBalanceKelvinPreset(
            id = "shade",
            label = "Shade",
            kelvin = 7000,
            rangeLabel = "6500–7500 K",
            awbMode = CaptureRequest.CONTROL_AWB_MODE_SHADE
        )
    )

    val shootingPresets: List<ProShootingPreset> = listOf(
        ProShootingPreset(
            id = "quick_daylight_test",
            name = "Quick Daylight Test",
            subtitle = "Section 9 · Reference",
            iso = 100,
            isoRangeLabel = "ISO 50–100",
            shutterNanos = 4_000_000L, // 1/250 s
            shutterLabel = "1/250 s",
            shutterRangeLabel = "1/250 s",
            ev = 0.0f,
            whiteBalanceKelvin = 5500,
            wbLabel = "5500 K",
            awbMode = CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT,
            preferredAspectRatio = "3:4",
            practicalTip = "4:3 sensor framing · Inspect sky & shadow detail, then fine-tune shutter or ISO."
        ),
        ProShootingPreset(
            id = "bright_daylight",
            name = "Bright Daylight",
            subtitle = "Sunlit outdoor",
            iso = 50,
            isoRangeLabel = "ISO 50–100",
            shutterNanos = 2_000_000L, // 1/500 s
            shutterLabel = "1/500 s",
            shutterRangeLabel = "1/250–1/1000 s",
            whiteBalanceKelvin = 5500,
            wbLabel = "5200–5600 K",
            awbMode = CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT,
            practicalTip = "Keep ISO low to preserve highlights and natural micro-contrast."
        ),
        ProShootingPreset(
            id = "cloudy_weather",
            name = "Cloudy Weather",
            subtitle = "Overcast / diffused",
            iso = 100,
            isoRangeLabel = "ISO 100–200",
            shutterNanos = 4_000_000L, // 1/250 s
            shutterLabel = "1/250 s",
            shutterRangeLabel = "1/125–1/500 s",
            whiteBalanceKelvin = 6200,
            wbLabel = "6000–6500 K",
            awbMode = CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT,
            practicalTip = "Warmer 6200 K balance prevents cool blue cast under overcast skies."
        ),
        ProShootingPreset(
            id = "portrait_still",
            name = "Portrait (Still)",
            subtitle = "Natural skin tones",
            iso = 100,
            isoRangeLabel = "ISO 50–200",
            shutterNanos = 6_250_000L, // 1/160 s
            shutterLabel = "1/160 s",
            shutterRangeLabel = "1/125–1/250 s",
            whiteBalanceKelvin = 5300,
            wbLabel = "5000–5600 K",
            awbMode = CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT,
            practicalTip = "Focus on the nearer eye; keep subject separated from busy backgrounds."
        ),
        ProShootingPreset(
            id = "sunset",
            name = "Sunset",
            subtitle = "Golden hour warmth",
            iso = 100,
            isoRangeLabel = "ISO 50–100",
            shutterNanos = 4_000_000L, // 1/250 s
            shutterLabel = "1/250 s",
            shutterRangeLabel = "1/125–1/500 s",
            whiteBalanceKelvin = 6000,
            wbLabel = "5500–6500 K",
            awbMode = CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT,
            practicalTip = "Use 5500–6500 K to retain rich golden-hour hues without Auto WB cooling."
        ),
        ProShootingPreset(
            id = "indoor_lighting",
            name = "Indoor Lighting",
            subtitle = "Warm / mixed indoor",
            iso = 200,
            isoRangeLabel = "ISO 100–400",
            shutterNanos = 16_666_667L, // 1/60 s
            shutterLabel = "1/60 s",
            shutterRangeLabel = "1/60–1/125 s",
            whiteBalanceKelvin = 3500,
            wbLabel = "3000–4500 K",
            awbMode = CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT,
            practicalTip = "Hold phone steady at 1/60 s; switch to Auto WB under mixed LED/daylight."
        ),
        ProShootingPreset(
            id = "night_city",
            name = "Night City",
            subtitle = "Static urban scene",
            iso = 200,
            isoRangeLabel = "ISO 100–400",
            shutterNanos = 66_666_667L, // 1/15 s
            shutterLabel = "1/15 s",
            shutterRangeLabel = "1/10–1/30 s",
            whiteBalanceKelvin = 3800,
            wbLabel = "3000–4500 K",
            awbMode = CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT,
            practicalTip = "Brace elbows or rest phone on a ledge; take multiple frames for sharpness."
        ),
        ProShootingPreset(
            id = "moving_subject",
            name = "Moving Subject",
            subtitle = "Freeze action",
            iso = 400,
            isoRangeLabel = "ISO 200–800",
            shutterNanos = 2_000_000L, // 1/500 s
            shutterLabel = "1/500 s",
            shutterRangeLabel = "1/500–1/1000 s",
            whiteBalanceKelvin = null,
            wbLabel = "Auto WB",
            awbMode = CaptureRequest.CONTROL_AWB_MODE_AUTO,
            practicalTip = "Fast 1/500 s+ shutter freezes motion; Autofocus tracks moving subjects best."
        ),
        ProShootingPreset(
            id = "night_sky_tripod",
            name = "Night Sky (Tripod)",
            subtitle = "Long exposure stars",
            iso = 800,
            isoRangeLabel = "ISO 400–800",
            shutterNanos = 5_000_000_000L, // 5 s (clamped to hardware max if lower)
            shutterLabel = "5 s (max)",
            shutterRangeLabel = "5–15 s (if supported)",
            whiteBalanceKelvin = 4000,
            wbLabel = "3500–4500 K",
            awbMode = CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT,
            useManualDistantFocus = true,
            practicalTip = "Tripod required. Focus on a distant bright star/edge; do not blindly max infinity."
        )
    )

    /**
     * Standard shutter speed steps for Pro Photo manual selection.
     */
    val shutterSteps: List<Pair<Long?, String>> = listOf(
        null to "Auto",
        1_000_000L to "1/1000",
        2_000_000L to "1/500",
        4_000_000L to "1/250",
        8_000_000L to "1/125",
        16_666_667L to "1/60",
        33_333_333L to "1/30",
        66_666_667L to "1/15",
        100_000_000L to "1/10",
        250_000_000L to "1/4",
        1_000_000_000L to "1s",
        5_000_000_000L to "5s"
    )
}
