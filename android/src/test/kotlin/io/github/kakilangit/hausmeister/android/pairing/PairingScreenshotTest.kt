package io.github.kakilangit.hausmeister.android.pairing

import io.github.kakilangit.hausmeister.android.capture
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val LIGHT = 0xFFFAF6EF.toInt()
private const val DARK = 0xFF1C1916.toInt()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
public class PairingScreenshotTest {
    private val nothing = PairingActions({}, {}, {}, {})

    @Test
    public fun theLinkIsAskedForInLight() {
        assertEquals(LIGHT, render("pairing-link-light", PairingState.NeedsLink()))
    }

    @Test
    @Config(qualifiers = "+night")
    public fun theLinkIsAskedForInDark() {
        assertEquals(DARK, render("pairing-link-dark", PairingState.NeedsLink()))
    }

    @Test
    public fun theCodeIsAskedForInLight() {
        assertEquals(LIGHT, render("pairing-code-light", PairingState.NeedsCode()))
    }

    @Test
    @Config(qualifiers = "+night")
    public fun theCodeIsAskedForInDark() {
        assertEquals(DARK, render("pairing-code-dark", PairingState.NeedsCode()))
    }

    /** Writes the picture and returns the colour at its bottom, under everything. */
    private fun render(
        name: String,
        state: PairingState,
    ): Int {
        val picture = capture(name) { PairingScreen(state, nothing) }
        return picture.getPixel(picture.width / 2, picture.height - 1)
    }
}
