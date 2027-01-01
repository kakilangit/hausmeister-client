package dev.rttf.hausmeister.android.plan

import dev.rttf.hausmeister.android.capture
import dev.rttf.hausmeister.android.items.PLAN
import dev.rttf.hausmeister.android.items.ReadState
import dev.rttf.hausmeister.core.PlanSection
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

    ```toml spec
    spec = 1
    needs = ["cards"]
    touches = ["pots/**", "cans/**", "a/rather/long/path/to/the/watering/cans/**"]
    size = 400

    [[criteria]]
    id = "c1"
    text = "Every pot is watered"
    check = ["sh", "-c", "water --all | grep -q 'ok: every pot is wet'"]
    ```

    | Pot | Where | When | How much | Note |
    |---|---|---|---|---|
    | `fern` | door | Monday | A full can | mist |
    | cactus | window | June | A cup |  |

    0. Fill
    1. Pour
    3. Rest

    ```kotlin
    fun water(pots: List<String>) = pots.forEach(::pour)
    ```
    """.trimIndent()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h2400dp-xhdpi")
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

    /** Writes the picture and returns the colour of the margin at its bottom, beside the cards. */
    private fun render(name: String): Int {
        val plan = PLAN.copy(sections = listOf(PlanSection("Goal", markdown, "")))
        val picture = capture(name) { PlanScreen(ReadState.Shown(plan), false, {}) }
        return picture.getPixel(0, picture.height - 1)
    }
}
