package io.github.kakilangit.hausmeister.android.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import io.github.kakilangit.hausmeister.android.capture
import io.github.kakilangit.hausmeister.android.items.ItemCard
import io.github.kakilangit.hausmeister.android.items.NOW
import io.github.kakilangit.hausmeister.android.items.item
import io.github.kakilangit.hausmeister.core.ItemKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val cards =
    listOf(
        item("Yours: water the plants", ItemKind.ReviewPlan),
        item("Running: paint the fence", ItemKind.Working),
        item("Trouble: fix the gate", ItemKind.Failed),
        item("Done: mow the lawn", ItemKind.Merged),
        item("Quiet: rain is due", ItemKind.Notice),
    )

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
public class ToneScreenshotTest {
    @Test
    public fun everyToneInLight() {
        assertFalse(render("tones-light"))
    }

    @Test
    @Config(qualifiers = "+night")
    public fun everyToneInDark() {
        assertTrue(render("tones-dark"))
    }

    /** Writes the picture, checks the theme's background is under everything, and says if it was dark. */
    private fun render(name: String): Boolean {
        var background: Int? = null
        var dark = false
        val picture =
            capture(name) {
                dark = isSystemInDarkTheme()
                background = LocalPalette.current.background.toArgb()
                Surface(Modifier.fillMaxSize(), color = LocalPalette.current.background) {
                    Column(Modifier.padding(Sizes.gapLarge), Arrangement.spacedBy(Sizes.gapMedium)) {
                        cards.forEach { ItemCard(it, NOW, {}, {}) }
                    }
                }
            }
        assertEquals(background, picture.getPixel(picture.width / 2, picture.height - 1))
        return dark
    }
}
