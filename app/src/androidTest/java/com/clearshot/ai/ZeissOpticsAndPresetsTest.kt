package com.clearshot.ai

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.clearshot.ai.camera.GalaxyM15ProPresets
import com.clearshot.ai.camera.ZeissBokehStyle
import com.clearshot.ai.camera.ZeissColorStyle
import com.clearshot.ai.processing.color.TrueColorEngine
import com.clearshot.ai.processing.modes.PortraitBokehProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.opencv.android.OpenCVLoader
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.imgproc.Imgproc

@RunWith(AndroidJUnit4::class)
class ZeissOpticsAndPresetsTest {

    @Before
    fun initOpenCv() {
        assertTrue("OpenCV must initialize on Galaxy M15 5G", OpenCVLoader.initLocal())
    }

    @Test
    fun testPdfPresetsAndKelvinReferenceCompleteness() {
        assertEquals(9, GalaxyM15ProPresets.shootingPresets.size)
        assertEquals(7, GalaxyM15ProPresets.kelvinPresets.size)

        val quickDaylight = GalaxyM15ProPresets.shootingPresets.find { it.id == "quick_daylight_test" }
        assertNotNull(quickDaylight)
        assertEquals(100, quickDaylight?.iso)
        assertEquals(5500, quickDaylight?.whiteBalanceKelvin)
        assertEquals("3:4", quickDaylight?.preferredAspectRatio)
    }

    @Test
    fun testAllZeissColorStylesAndTStarCoating() {
        val src = Mat(480, 640, CvType.CV_8UC3, Scalar(90.0, 120.0, 150.0))
        Imgproc.rectangle(src, Point(100.0, 100.0), Point(320.0, 320.0), Scalar(40.0, 180.0, 220.0), -1)

        ZeissColorStyle.entries.forEach { style ->
            val dst = Mat()
            val diag = TrueColorEngine().process(
                srcBgr = src,
                dstBgr = dst,
                activeCameraId = "0",
                colorStyle = style,
                isZeissTStarEnabled = true,
                targetKelvin = 5500
            )
            assertEquals(src.size(), dst.size())
            assertEquals(5500, diag.estimatedColorTempK)

            if (style == ZeissColorStyle.ZEISS_BW) {
                // Verify monochrome output has equal B, G, R channels
                val planes = mutableListOf<Mat>()
                Core.split(dst, planes)
                val diffBG = Core.norm(planes[0], planes[1], Core.NORM_L1)
                val diffGR = Core.norm(planes[1], planes[2], Core.NORM_L1)
                assertTrue("ZEISS B&W must be neutral monochrome", diffBG < 1.0 && diffGR < 1.0)
                planes.forEach { it.release() }
            }
            dst.release()
        }
        src.release()
    }

    @Test
    fun testAllZeissMultifocalPortraitBokehStyles() {
        val src = Mat(480, 640, CvType.CV_8UC3, Scalar(60.0, 80.0, 100.0))
        Imgproc.circle(src, Point(320.0, 220.0), 90, Scalar(120.0, 160.0, 210.0), -1)
        Imgproc.circle(src, Point(80.0, 80.0), 12, Scalar(255.0, 255.0, 255.0), -1)

        val processor = PortraitBokehProcessor()
        ZeissBokehStyle.entries.forEach { bokehStyle ->
            val dst = Mat()
            processor.process(
                srcBgr = src,
                dstBgr = dst,
                blurStrength = 0.80f,
                bokehStyle = bokehStyle
            )
            assertEquals(src.size(), dst.size())
            assertEquals(CvType.CV_8UC3, dst.type())
            dst.release()
        }
        src.release()
    }
}
