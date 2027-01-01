package io.github.kakilangit.hausmeister.android.items

import io.github.kakilangit.hausmeister.android.capture
import io.github.kakilangit.hausmeister.core.Items
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val LIGHT = 0xFFFAF6EF.toInt()
private const val DARK = 0xFF1C1916.toInt()

private val read =
    ReadState.Shown(
        Items(
            version = 1u,
            needs = listOf(item("Water the plants")),
            now = listOf(item("Paint the fence", since = "2030-01-02T11:55:00Z")),
            recent = listOf(item("Fix the gate", since = "2030-01-01T12:00:00Z")),
            older = 2u,
            warnings = emptyList(),
        ),
        NOW,
    )

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
public class HomeScreenshotTest {
    @Test
    public fun homeInLight() {
        assertEquals(LIGHT, render("home-light", Tab.Home))
    }

    @Test
    @Config(qualifiers = "+night")
    public fun homeInDark() {
        assertEquals(DARK, render("home-dark", Tab.Home))
    }

    @Test
    public fun historyInLight() {
        assertEquals(LIGHT, render("history-light", Tab.History))
    }

    @Test
    @Config(qualifiers = "+night")
    public fun historyInDark() {
        assertEquals(DARK, render("history-dark", Tab.History))
    }

    /** Writes the picture and returns the colour at its bottom, under everything. */
    private fun render(
        name: String,
        tab: Tab,
    ): Int {
        val picture = capture(name) { ItemsScreen(read, false, {}, {}, {}, tab = tab) }
        return picture.getPixel(picture.width / 2, picture.height - 1)
    }
}
