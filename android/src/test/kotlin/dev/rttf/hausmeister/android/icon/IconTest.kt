package dev.rttf.hausmeister.android.icon

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import com.github.takahirom.roborazzi.captureRoboImage
import dev.rttf.hausmeister.android.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.hypot

// The adaptive icon's canvas is 108 dp and its mask keeps a circle of 36 dp radius: here at 4 px per dp.
private const val CANVAS = 432
private const val SAFE_RADIUS = 144f

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
public class IconTest {
    @Test
    public fun theIconHasItsThreeLayers() {
        val icon = icon()
        assertNotNull(icon.background)
        assertNotNull(icon.foreground)
        assertNotNull(icon.monochrome)
    }

    @Test
    public fun theBlockIsInsideTheMask() {
        val picture = draw(icon().foreground)
        val pixels = IntArray(CANVAS * CANVAS)
        picture.getPixels(pixels, 0, CANVAS, 0, 0, CANVAS, CANVAS)
        val drawn = pixels.indices.filter { Color.alpha(pixels[it]) > 0 }
        assertTrue("nothing was drawn", drawn.isNotEmpty())
        val centre = CANVAS / 2f
        val outside = drawn.count { hypot(it % CANVAS + 0.5f - centre, it / CANVAS + 0.5f - centre) > SAFE_RADIUS }
        assertEquals(0, outside)
    }

    @Test
    public fun theIconIsRendered() {
        val icon = icon()
        draw(icon.background, icon.foreground).captureRoboImage("build/screenshots/icon.png")
        draw(icon.monochrome).captureRoboImage("build/screenshots/icon-themed.png")
    }

    private fun icon(): AdaptiveIconDrawable {
        val app = RuntimeEnvironment.getApplication()
        return app.getDrawable(R.mipmap.ic_launcher) as AdaptiveIconDrawable
    }

    private fun draw(vararg layers: Drawable?): Bitmap {
        val picture = Bitmap.createBitmap(CANVAS, CANVAS, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture)
        layers.filterNotNull().forEach {
            it.setBounds(0, 0, CANVAS, CANVAS)
            it.draw(canvas)
        }
        return picture
    }
}
