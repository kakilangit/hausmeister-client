package io.github.kakilangit.hausmeister.android

import android.graphics.BitmapFactory
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.kakilangit.hausmeister.android.ui.theme.HausmeisterTheme
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
public class ThemeScreenshotTest {
    @Test
    public fun theEmptyScreenIsDrawnOnTheLightBackground() {
        assertEquals(0xFFFAF6EF.toInt(), render("build/screenshots/empty-light.png"))
    }

    @Test
    @Config(qualifiers = "+night")
    public fun theEmptyScreenFollowsTheSystemIntoTheDarkBackground() {
        assertEquals(0xFF1C1916.toInt(), render("build/screenshots/empty-dark.png"))
    }

    /** Writes the picture and returns the colour in its middle. */
    private fun render(path: String): Int {
        captureRoboImage(path) { HausmeisterTheme { EmptyScreen() } }
        val picture = BitmapFactory.decodeFile(path)
        return picture.getPixel(picture.width / 2, picture.height / 2)
    }
}
