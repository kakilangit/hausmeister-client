package io.github.kakilangit.hausmeister.android.plan

import io.github.kakilangit.hausmeister.android.capture
import io.github.kakilangit.hausmeister.android.items.PLAN
import io.github.kakilangit.hausmeister.android.items.ReadState
import io.github.kakilangit.hausmeister.core.PlanSection
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val LIGHT = 0xFFFAF6EF.toInt()
private const val DARK = 0xFF1C1916.toInt()

private val markdown =
    """
    ## Watering

    Water **every** pot, then check `soil.moisture`. See the [pot list](https://pots.example/list).

    ### By the door

    - Fill the can
    - Start at the door
      1. the fern
      2. the cactus

    | Pot | How much water it needs each week |
    |---|---|
    | Fern | A full can, twice, and a little mist on the leaves when the room is dry |
    | Cactus | A cup |

    ```kotlin
    fun water(pots: List<String>) = pots.forEach(::pour)
    ```
    """.trimIndent()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
public class SectionScreenshotTest {
    @Test
    public fun aSectionInLight() {
        assertEquals(LIGHT, render("section-light"))
    }

    @Test
    @Config(qualifiers = "+night")
    public fun aSectionInDark() {
        assertEquals(DARK, render("section-dark"))
    }

    /** Writes the picture and returns the colour at its bottom, under everything. */
    private fun render(name: String): Int {
        val plan = PLAN.copy(sections = listOf(PlanSection("Goal", markdown, "")))
        val picture = capture(name) { PlanScreen(ReadState.Shown(plan), false, {}) }
        return picture.getPixel(picture.width / 2, picture.height - 1)
    }
}
