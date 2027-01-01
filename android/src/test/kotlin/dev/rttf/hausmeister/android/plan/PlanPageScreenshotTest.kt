package dev.rttf.hausmeister.android.plan

import dev.rttf.hausmeister.android.capture
import dev.rttf.hausmeister.android.items.PLAN
import dev.rttf.hausmeister.android.items.ReadState
import dev.rttf.hausmeister.core.PlanSection
import dev.rttf.hausmeister.core.PlanTask
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val LIGHT = 0xFFFAF6EF.toInt()
private const val DARK = 0xFF1C1916.toInt()

private val plan =
    PLAN.copy(
        tasks =
            listOf(
                PlanTask(true, "Fill the can"),
                PlanTask(false, "[app] Water every pot in `the hall` and on the sill, then write down which were dry"),
            ),
        sections =
            listOf(
                PlanSection("Goal", "No plant is dry.", ""),
                PlanSection("Acceptance", "The soil is wet.", ""),
                PlanSection("Steps", "Start at the door.", ""),
            ),
        missing = listOf("Do not"),
    )

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
public class PlanPageScreenshotTest {
    @Test
    public fun aPlanInLight() {
        assertEquals(LIGHT, render("plan-light"))
    }

    @Test
    @Config(qualifiers = "+night")
    public fun aPlanInDark() {
        assertEquals(DARK, render("plan-dark"))
    }

    /** Writes the picture and returns the colour at its bottom, under everything. */
    private fun render(name: String): Int {
        val picture = capture(name) { PlanScreen(ReadState.Shown(plan), false, {}) }
        return picture.getPixel(picture.width / 2, picture.height - 1)
    }
}
