package io.github.kakilangit.hausmeister.android.items

import androidx.compose.runtime.Composable
import io.github.kakilangit.hausmeister.android.capture
import io.github.kakilangit.hausmeister.core.Items
import io.github.kakilangit.hausmeister.core.Outcome
import io.github.kakilangit.hausmeister.core.Plan
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val LIGHT = 0xFFFAF6EF.toInt()
private const val DARK = 0xFF1C1916.toInt()

private val full =
    ReadState.Shown(
        read =
            Items(
                version = 1u,
                needs =
                    listOf(
                        item("Water the plants"),
                        item("app 1.2.0", plan = null, url = "https://x", since = "2029-12-31T12:00:00Z"),
                    ),
                now = listOf(item("Paint the fence", repos = listOf("web"), since = "2030-01-02T11:55:00Z")),
                recent = listOf(item("Fix the gate", url = "https://x", repos = emptyList(), since = null)),
                older = 2u,
                warnings = listOf("The releases of one project could not be read"),
            ),
        at = NOW,
        stale = true,
    )
private val empty = ReadState.Shown(Items(1u, emptyList(), emptyList(), emptyList(), 0u, emptyList()), NOW)
private val failed = ReadState.Failed(Outcome.Unreachable)
private val plan =
    ReadState.Shown(
        Plan(
            1u,
            "p1",
            "Water the plants",
            "garden",
            "ready",
            "no",
            "",
            "d",
            "# Water the plants\n\n## Goal\nNo plant is dry.",
            "Checked: nothing found",
        ),
        NOW,
    )

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
public class ItemsScreenshotTest {
    private fun list(state: ReadState<Items>): @Composable () -> Unit = { ItemsScreen(state, false, {}, {}, {}) }

    @Test
    public fun aFullListInLight() {
        assertEquals(LIGHT, render("items-full-light", list(full)))
    }

    @Test
    @Config(qualifiers = "+night")
    public fun aFullListInDark() {
        assertEquals(DARK, render("items-full-dark", list(full)))
    }

    @Test
    public fun anEmptyListInLight() {
        assertEquals(LIGHT, render("items-empty-light", list(empty)))
    }

    @Test
    @Config(qualifiers = "+night")
    public fun anEmptyListInDark() {
        assertEquals(DARK, render("items-empty-dark", list(empty)))
    }

    @Test
    public fun aFailedListInLight() {
        assertEquals(LIGHT, render("items-failed-light", list(failed)))
    }

    @Test
    @Config(qualifiers = "+night")
    public fun aFailedListInDark() {
        assertEquals(DARK, render("items-failed-dark", list(failed)))
    }

    @Test
    public fun aListThatSaysNotificationsAreOff() {
        val content = @Composable { ItemsScreen(empty, false, {}, {}, {}, silent = true) }
        assertEquals(LIGHT, render("items-silent-light", content))
    }

    @Test
    public fun aPlanInLight() {
        assertEquals(LIGHT, render("plan-light") { PlanScreen(plan, false, {}) })
    }

    @Test
    @Config(qualifiers = "+night")
    public fun aPlanInDark() {
        assertEquals(DARK, render("plan-dark") { PlanScreen(plan, false, {}) })
    }

    /** Writes the picture and returns the colour at its bottom, under everything. */
    private fun render(
        name: String,
        content: @Composable () -> Unit,
    ): Int {
        val picture = capture(name, content)
        return picture.getPixel(picture.width / 2, picture.height - 1)
    }
}
