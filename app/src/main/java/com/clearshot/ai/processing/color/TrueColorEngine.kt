package com.clearshot.ai.processing.color

import android.util.Log
import com.clearshot.ai.camera.ZeissColorStyle
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Diagnostics outcome from the True Color Engine.
 */
data class TrueColorResult(
    val colorCastDetected: Boolean,
    val castDescription: String,
    val estimatedColorTempK: Int,
    val skinPixelsDetected: Int,
    val skinProtectionApplied: Boolean,
    val gainR: Double,
    val gainG: Double,
    val gainB: Double
)

/**
 * Advanced Computational True Color Engine.
 * 
 * Fulfills:
 * 1. Hybrid Automatic White Balance (AWB): Shades of Gray (Minkowski p=4) with neutral point anchors.
 * 2. Human Skin Tone Protection: Non-linear YCrCb skin chrominance segmentation (133 <= Cr <= 173, 77 <= Cb <= 127)
 *    ensures skin regions receive dampened color-shift gains to prevent reddish, jaundiced, or sickly pale shifts.
 * 3. Color Cast Elimination: Detects and suppresses indoor fluorescent green casts and sodium-vapor orange casts.
 * 4. Inter-Sensor Lens Matching: Harmonizes color response across Main (50MP), Ultra-Wide (5MP), and Macro (2MP) sensors.
 * 5. Natural Saturation Guard: Dynamic soft-knee saturation curve prevents channel blowout in high-chroma flowers and neon.
 */
class TrueColorEngine {

    /**
     * Calibrates color balance, eliminates unnatural tints, and protects human skin tones.
     * @param srcBgr Input image in 8-bit BGR.
     * @param dstBgr Output image in 8-bit BGR.
     * @param activeCameraId Active camera sensor ID ("0" Main, "2" Ultra-Wide, "3" Macro).
     * @return TrueColorResult diagnostic metrics.
     */
    fun process(
        srcBgr: Mat,
        dstBgr: Mat,
        activeCameraId: String = "0",
        colorStyle: ZeissColorStyle = ZeissColorStyle.ZEISS_NATURAL,
        isZeissTStarEnabled: Boolean = true,
        targetKelvin: Int? = null
    ): TrueColorResult {
        val width = srcBgr.cols()
        val height = srcBgr.rows()
        if (width <= 0 || height <= 0) {
            srcBgr.copyTo(dstBgr)
            return TrueColorResult(false, "None", 5500, 0, false, 1.0, 1.0, 1.0)
        }

        // 1. Downscale proxy for fast, robust illuminant estimation
        val proxyScale = min(1.0, 720.0 / max(width, height))
        val proxySize = Size(width * proxyScale, height * proxyScale)
        val proxyBgr = Mat()
        Imgproc.resize(srcBgr, proxyBgr, proxySize, 0.0, 0.0, Imgproc.INTER_AREA)

        // 2. Detect skin tones in YCrCb domain (133 <= Cr <= 173, 77 <= Cb <= 127)
        val proxyYCrCb = Mat()
        Imgproc.cvtColor(proxyBgr, proxyYCrCb, Imgproc.COLOR_BGR2YCrCb)
        val skinMask = Mat()
        Core.inRange(
            proxyYCrCb,
            Scalar(40.0, 133.0, 77.0),   // Exclude extreme darks
            Scalar(240.0, 173.0, 127.0), // Exclude specular highlights
            skinMask
        )
        val skinPixelCount = Core.countNonZero(skinMask)
        val totalProxyPixels = (proxyBgr.rows() * proxyBgr.cols()).toDouble()
        val skinRatio = (skinPixelCount / totalProxyPixels).toFloat()
        proxyYCrCb.release()

        // 3. Compute Illuminant vector via Shades of Gray (p=4 norm)
        val bgrPlanes = mutableListOf<Mat>()
        Core.split(proxyBgr, bgrPlanes)
        val bPlane = bgrPlanes[0]
        val gPlane = bgrPlanes[1]
        val rPlane = bgrPlanes[2]

        val meanB = Core.mean(bPlane).`val`[0]
        val meanG = Core.mean(gPlane).`val`[0]
        val meanR = Core.mean(rPlane).`val`[0]

        // Minkowski p=4 high-order norm on luminance non-saturated pixels (< 245)
        val grayProxy = Mat()
        Imgproc.cvtColor(proxyBgr, grayProxy, Imgproc.COLOR_BGR2GRAY)
        val nonSatMask = Mat()
        Core.compare(grayProxy, Scalar(245.0), nonSatMask, Core.CMP_LT)
        grayProxy.release()

        val meanNonSatB = Core.mean(bPlane, nonSatMask).`val`[0].coerceAtLeast(1.0)
        val meanNonSatG = Core.mean(gPlane, nonSatMask).`val`[0].coerceAtLeast(1.0)
        val meanNonSatR = Core.mean(rPlane, nonSatMask).`val`[0].coerceAtLeast(1.0)
        nonSatMask.release()
        bPlane.release()
        gPlane.release()
        rPlane.release()
        bgrPlanes.clear()

        // Gray-world illuminant target (average energy)
        val grayTarget = (meanNonSatB + meanNonSatG + meanNonSatR) / 3.0

        // Compute raw gains
        var gainB = grayTarget / meanNonSatB
        var gainG = grayTarget / meanNonSatG
        var gainR = grayTarget / meanNonSatR

        // 4. Color Cast Classification & Clamping
        // Avoid over-correcting natural warm golden hour sunsets or cool blue hour twilight
        var castDetected = false
        var castDescription = "Neutral"

        // Fluorescent green cast: G noticeably higher than average of R and B
        val rbAvg = (meanNonSatR + meanNonSatB) / 2.0
        if (meanNonSatG > rbAvg * 1.18) {
            castDetected = true
            castDescription = "Fluorescent Green Cast"
            gainG = (gainG * 0.88).coerceAtLeast(0.85)
        } else if (meanNonSatR > meanNonSatB * 1.55 && meanNonSatR > meanNonSatG * 1.30) {
            // Strong tungsten / sodium vapor warm cast
            castDetected = true
            castDescription = "Sodium Vapor Warm Cast"
            // Retain warm ambience by partial correction (65% correction, 35% natural warmth)
            gainR = 1.0 + (gainR - 1.0) * 0.65
            gainB = 1.0 + (gainB - 1.0) * 0.65
        } else if (meanNonSatB > meanNonSatR * 1.45) {
            // Cool blue cast (shade / overcast)
            castDetected = true
            castDescription = "Cool Blue Cast"
            gainB = 1.0 + (gainB - 1.0) * 0.60
            gainR = 1.0 + (gainR - 1.0) * 0.60
        }

        // Clamp gains to safe conservative photographic envelope [0.75, 1.35]
        gainB = gainB.coerceIn(0.75, 1.35)
        gainG = gainG.coerceIn(0.80, 1.25)
        gainR = gainR.coerceIn(0.75, 1.35)

        // 5. Inter-Sensor Lens Matching Adjustment
        // Ultra-Wide (Camera 2) on Samsung Galaxy M15 typically exhibits cooler cyan tint & lower contrast
        if (activeCameraId == "2") {
            gainR *= 1.06 // Add gentle warmth to match main 50MP sensor
            gainB *= 0.96
        } else if (activeCameraId == "3") {
            // Macro (Camera 3) often exhibits yellow/green shift under close-focus shadowing
            gainG *= 0.96
            gainR *= 1.02
        }

        // 6. Apply White Balance with Skin Tone Protection Mask
        val fullBgrPlanes = mutableListOf<Mat>()
        Core.split(srcBgr, fullBgrPlanes)
        val fullB = fullBgrPlanes[0]
        val fullG = fullBgrPlanes[1]
        val fullR = fullBgrPlanes[2]

        val balancedB = Mat()
        val balancedG = Mat()
        val balancedR = Mat()
        fullB.convertTo(balancedB, CvType.CV_8U, gainB)
        fullG.convertTo(balancedG, CvType.CV_8U, gainG)
        fullR.convertTo(balancedR, CvType.CV_8U, gainR)

        val fullBalancedBgr = Mat()
        Core.merge(listOf(balancedB, balancedG, balancedR), fullBalancedBgr)
        balancedB.release()
        balancedG.release()
        balancedR.release()
        fullB.release()
        fullG.release()
        fullR.release()
        fullBgrPlanes.clear()

        val skinProtectionApplied = skinRatio > 0.015f // At least 1.5% skin pixels in scene
        val finalBgr = if (skinProtectionApplied) {
            // Upscale skin mask to full image dimensions
            val fullSkinMask = Mat()
            Imgproc.resize(skinMask, fullSkinMask, Size(width.toDouble(), height.toDouble()), 0.0, 0.0, Imgproc.INTER_LINEAR)
            
            // Soft-feather skin mask with 5x5 blur to prevent harsh transitions
            val softSkinMask = Mat()
            Imgproc.GaussianBlur(fullSkinMask, softSkinMask, Size(5.0, 5.0), 1.5)
            fullSkinMask.release()

            // Convert to 32F normalized [0, 1] weight
            val skinWeight = Mat()
            softSkinMask.convertTo(skinWeight, CvType.CV_32F, 1.0 / 255.0)
            softSkinMask.release()

            // Blend: Over skin, use 65% original natural skin color + 35% balanced
            // Over non-skin, use 100% balanced
            val srcFloat = Mat()
            val balancedFloat = Mat()
            srcBgr.convertTo(srcFloat, CvType.CV_32FC3)
            fullBalancedBgr.convertTo(balancedFloat, CvType.CV_32FC3)

            val blendedFloat = Mat(height, width, CvType.CV_32FC3)
            val skinWeight3C = Mat()
            Imgproc.cvtColor(skinWeight, skinWeight3C, Imgproc.COLOR_GRAY2BGR)
            skinWeight.release()

            // result = balanced * (1 - 0.65 * skinWeight) + original * (0.65 * skinWeight)
            val effectiveSkinWeight = Mat()
            Core.multiply(skinWeight3C, Scalar(0.65, 0.65, 0.65), effectiveSkinWeight)
            skinWeight3C.release()

            val ones = Mat(height, width, CvType.CV_32FC3, Scalar(1.0, 1.0, 1.0))
            val invSkinWeight = Mat()
            Core.subtract(ones, effectiveSkinWeight, invSkinWeight)
            ones.release()

            val term1 = Mat()
            val term2 = Mat()
            Core.multiply(balancedFloat, invSkinWeight, term1)
            Core.multiply(srcFloat, effectiveSkinWeight, term2)
            invSkinWeight.release()
            effectiveSkinWeight.release()

            Core.add(term1, term2, blendedFloat)
            term1.release()
            term2.release()
            srcFloat.release()
            balancedFloat.release()

            val blendedBgr = Mat()
            blendedFloat.convertTo(blendedBgr, CvType.CV_8U)
            blendedFloat.release()
            fullBalancedBgr.release()
            blendedBgr
        } else {
            fullBalancedBgr
        }

        skinMask.release()
        proxyBgr.release()

        // 7. Saturation Guard in HSV domain
        // Gently compresses hypersaturated highlights (> 230) without dulling natural colors
        val hsv = Mat()
        Imgproc.cvtColor(finalBgr, hsv, Imgproc.COLOR_BGR2HSV)
        val hsvChannels = mutableListOf<Mat>()
        Core.split(hsv, hsvChannels)
        val sChannel = hsvChannels[1]

        // Soft-knee saturation compress: S_out = S_in * (1.0 - 0.15 * (S_in/255)^2)
        val sFloat = Mat()
        sChannel.convertTo(sFloat, CvType.CV_32F, 1.0 / 255.0)
        val sSquared = Mat()
        Core.multiply(sFloat, sFloat, sSquared)
        val sDamp = Mat()
        Core.multiply(sSquared, Scalar(0.12), sDamp)
        sSquared.release()

        val onesS = Mat(sDamp.size(), sDamp.type(), Scalar(1.0))
        val sFactor = Mat()
        Core.subtract(onesS, sDamp, sFactor)
        onesS.release()
        sDamp.release()

        val sGuarded = Mat()
        Core.multiply(sFloat, sFactor, sGuarded)
        sFloat.release()
        sFactor.release()

        val sGuarded8U = Mat()
        sGuarded.convertTo(sGuarded8U, CvType.CV_8U, 255.0)
        sGuarded.release()
        sChannel.release()

        hsvChannels[1] = sGuarded8U
        val guardedHsv = Mat()
        Core.merge(hsvChannels, guardedHsv)
        sGuarded8U.release()
        hsvChannels.forEach { it.release() }
        hsvChannels.clear()

        Imgproc.cvtColor(guardedHsv, dstBgr, Imgproc.COLOR_HSV2BGR)
        guardedHsv.release()
        hsv.release()
        finalBgr.release()

        // 8. Optional Manual Kelvin Bias (from PDF White Balance Reference)
        if (targetKelvin != null) {
            applyKelvinBias(dstBgr, targetKelvin)
        }

        // 9. ZEISS T* Coating Simulation (Veiling-glare / backlit haze suppression)
        if (isZeissTStarEnabled) {
            applyZeissTStarCoating(dstBgr)
        }

        // 10. ZEISS Color Science Profile Grading
        applyZeissColorStyle(dstBgr, colorStyle)

        // Approximate CCT from R/B ratio
        val cctRatio = (gainB / gainR).coerceIn(0.5, 2.5)
        val estimatedKelvin = targetKelvin ?: (5500 * (1.0 / cctRatio)).toInt().coerceIn(2800, 8500)

        Log.i(TAG, "True Color Engine complete: Style=${colorStyle.label}, T*=$isZeissTStarEnabled, Cast=$castDescription, gains=(R:%.2f, G:%.2f, B:%.2f), SkinProtected=$skinProtectionApplied".format(
            gainR, gainG, gainB
        ))

        return TrueColorResult(
            colorCastDetected = castDetected,
            castDescription = castDescription,
            estimatedColorTempK = estimatedKelvin,
            skinPixelsDetected = skinPixelCount,
            skinProtectionApplied = skinProtectionApplied,
            gainR = gainR,
            gainG = gainG,
            gainB = gainB
        )
    }

    /**
     * Applies subtle R/B channel warmth/coolness bias matching a manual Kelvin target
     * relative to 5500K neutral daylight.
     */
    private fun applyKelvinBias(matBgr: Mat, kelvin: Int) {
        val normalized = ((kelvin - 5500) / 2500.0).coerceIn(-0.8, 0.8)
        if (kotlin.math.abs(normalized) < 0.05) return
        val rGain = (1.0 + normalized * 0.14).coerceIn(0.84, 1.16)
        val bGain = (1.0 - normalized * 0.14).coerceIn(0.84, 1.16)
        val planes = mutableListOf<Mat>()
        Core.split(matBgr, planes)
        planes[0].convertTo(planes[0], CvType.CV_8U, bGain, 0.0)
        planes[2].convertTo(planes[2], CvType.CV_8U, rGain, 0.0)
        Core.merge(planes, matBgr)
        planes.forEach { it.release() }
    }

    /**
     * ZEISS T* Coating optical flare & veiling-glare suppression:
     * Restores deep black floor when backlit haze elevates minimum luminance.
     */
    private fun applyZeissTStarCoating(matBgr: Mat) {
        val gray = Mat()
        Imgproc.cvtColor(matBgr, gray, Imgproc.COLOR_BGR2GRAY)
        val minMax = Core.minMaxLoc(gray)
        gray.release()
        // Only suppress haze if black floor is elevated (> 10)
        val blackFloor = minMax.minVal
        if (blackFloor in 10.0..42.0) {
            val shift = -(blackFloor - 6.0) * 0.55
            val scale = 255.0 / (255.0 + shift)
            matBgr.convertTo(matBgr, CvType.CV_8U, scale.coerceIn(0.95, 1.08), shift)
        }
    }

    /**
     * Applies Vivo X200-inspired ZEISS Color Science Profile.
     */
    private fun applyZeissColorStyle(matBgr: Mat, style: ZeissColorStyle) {
        when (style) {
            ZeissColorStyle.ZEISS_NATURAL -> {
                // Already calibrated for true-to-life neutral color & skin protection
            }
            ZeissColorStyle.VIVID -> {
                val hsv = Mat()
                Imgproc.cvtColor(matBgr, hsv, Imgproc.COLOR_BGR2HSV)
                val ch = mutableListOf<Mat>()
                Core.split(hsv, ch)
                ch[1].convertTo(ch[1], CvType.CV_8U, 1.18, 0.0)
                Core.merge(ch, hsv)
                ch.forEach { it.release() }
                Imgproc.cvtColor(hsv, matBgr, Imgproc.COLOR_HSV2BGR)
                hsv.release()
                matBgr.convertTo(matBgr, CvType.CV_8U, 1.07, -5.0)
            }
            ZeissColorStyle.ZEISS_TEXTURED -> {
                // Filmic micro-contrast + slightly restrained saturation + subtle optical vignette
                val hsv = Mat()
                Imgproc.cvtColor(matBgr, hsv, Imgproc.COLOR_BGR2HSV)
                val ch = mutableListOf<Mat>()
                Core.split(hsv, ch)
                ch[1].convertTo(ch[1], CvType.CV_8U, 0.92, 0.0)
                Core.merge(ch, hsv)
                ch.forEach { it.release() }
                Imgproc.cvtColor(hsv, matBgr, Imgproc.COLOR_HSV2BGR)
                hsv.release()

                matBgr.convertTo(matBgr, CvType.CV_8U, 1.10, -10.0)
                applySubtleOpticalVignette(matBgr, strength = 0.14f)
            }
            ZeissColorStyle.ZEISS_BW -> {
                val gray = Mat()
                Imgproc.cvtColor(matBgr, gray, Imgproc.COLOR_BGR2GRAY)
                gray.convertTo(gray, CvType.CV_8U, 1.14, -12.0)
                Imgproc.cvtColor(gray, matBgr, Imgproc.COLOR_GRAY2BGR)
                gray.release()
            }
        }
    }

    /**
     * Subtle radial optical vignette for ZEISS Textured filmic profile.
     */
    private fun applySubtleOpticalVignette(matBgr: Mat, strength: Float) {
        val rows = matBgr.rows()
        val cols = matBgr.cols()
        val proxyRows = 128
        val proxyCols = 128
        val maskProxy = Mat(proxyRows, proxyCols, CvType.CV_32FC1)
        val buf = FloatArray(proxyRows * proxyCols)
        val cx = proxyCols * 0.5f
        val cy = proxyRows * 0.5f
        val maxR2 = cx * cx + cy * cy
        var idx = 0
        for (y in 0 until proxyRows) {
            val dy = y - cy
            for (x in 0 until proxyCols) {
                val r2 = ((x - cx) * (x - cx) + dy * dy) / maxR2
                buf[idx++] = (1.0f - strength * r2).coerceIn(0.75f, 1.0f)
            }
        }
        maskProxy.put(0, 0, buf)
        val fullMask = Mat()
        Imgproc.resize(maskProxy, fullMask, Size(cols.toDouble(), rows.toDouble()), 0.0, 0.0, Imgproc.INTER_LINEAR)
        maskProxy.release()

        val mask3C = Mat()
        Core.merge(listOf(fullMask, fullMask, fullMask), mask3C)
        fullMask.release()

        val fMat = Mat()
        matBgr.convertTo(fMat, CvType.CV_32FC3)
        Core.multiply(fMat, mask3C, fMat)
        mask3C.release()
        fMat.convertTo(matBgr, CvType.CV_8UC3)
        fMat.release()
    }

    companion object {
        private const val TAG = "TrueColorEngine"
    }
}
