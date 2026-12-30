package io.github.kakilangit.hausmeister.android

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
        assertEquals(0xFFFAF6EF.toInt(), render("empty-light"))
    }

    @Test
    @Config(qualifiers = "+night")
    public fun theEmptyScreenFollowsTheSystemIntoTheDarkBackground() {
        assertEquals(0xFF1C1916.toInt(), render("empty-dark"))
    }

    /** Writes the picture and returns the colour in its middle. */
    private fun render(name: String): Int {
        val picture = capture(name) { EmptyScreen() }
        return picture.getPixel(picture.width / 2, picture.height / 2)
    }
}
