package dev.rttf.hausmeister.android.plans

import dev.rttf.hausmeister.android.R
import dev.rttf.hausmeister.android.capture
import dev.rttf.hausmeister.android.items.NOW
import dev.rttf.hausmeister.android.items.ReadState
import dev.rttf.hausmeister.android.items.Tab
import dev.rttf.hausmeister.android.items.Tabs
import dev.rttf.hausmeister.android.sign.QueueState
import dev.rttf.hausmeister.android.sign.Verdict
import dev.rttf.hausmeister.core.Plans
import dev.rttf.hausmeister.core.Queue
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val LIGHT = 0xFFFAF6EF.toInt()
private const val DARK = 0xFF1C1916.toInt()

private val page =
    ReadState.Shown(
        PlansPage(
            Queue(
                1u,
                listOf(
                    queueRow("Water the plants"),
                    queueRow("Paint the fence", "p2", held = true, waits = "waits for the gate"),
                ),
            ),
            Plans(
                1u,
                listOf(
                    planRow("Water the plants"),
                    planRow("Mow the lawn", "planned"),
                    planRow("Mend the roof", "blocked"),
                    planRow("Fix the gate", "done"),
                ),
                listOf("One plan file could not be read"),
            ),
        ),
        NOW,
    )
private val moved = QueueState.Answered("Water the plants", R.string.queue_is_next, Verdict(null))
private val refused =
    QueueState.Answered("Water the plants", R.string.queue_is_held, Verdict(R.string.sign_changed, "not queued"))

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
public class PlansScreenshotTest {
    @Test
    public fun aMoveInLight() {
        assertEquals(LIGHT, render("plans-moved-light", moved))
    }

    @Test
    @Config(qualifiers = "+night")
    public fun aMoveInDark() {
        assertEquals(DARK, render("plans-moved-dark", moved))
    }

    @Test
    public fun aRefusalInLight() {
        assertEquals(LIGHT, render("plans-refused-light", refused))
    }

    @Test
    @Config(qualifiers = "+night")
    public fun aRefusalInDark() {
        assertEquals(DARK, render("plans-refused-dark", refused))
    }

    /** Writes the picture and returns the colour at its bottom, beside everything. */
    private fun render(
        name: String,
        moving: QueueState,
    ): Int {
        val picture =
            capture(name) {
                PlansScreen(page, false, {}, Ordering(moving) { _, _ -> }, {}, { Tabs(Tab.Plans) {} })
            }
        return picture.getPixel(0, picture.height - 1)
    }
}
