package dev.rttf.hausmeister.android.plan

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import dev.rttf.hausmeister.android.ui.theme.HausmeisterTheme
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val SPEC =
    """
    ```toml spec
    size = 160
    needs = ["reading"]

    [[criteria]]
    id = "c1"
    text = "Every pot is wet"
    check = ["sh", "pour"]
    # a comment
    ```
    """.trimIndent()

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h2000dp")
public class BlocksTest {
    @get:Rule
    public val compose: ComposeTestRule = createEmptyComposeRule()

    private fun show(markdown: String) {
        assertFalse(mustBePlain(markdown))
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent { HausmeisterTheme { FormattedSection(markdown) } }
        compose.waitForIdle()
    }

    private fun assertShown(
        text: String,
        times: Int = 1,
    ) {
        compose.onAllNodesWithText(text).assertCountEquals(times)
    }

    @Test
    public fun aSpecBlockIsNotPlainText() {
        show(SPEC)

        listOf("toml spec", "size", "160", "needs", "reading", "CRITERIA · C1", "Every pot is wet", "check")
            .forEach { assertShown(it) }
        assertShown("[\"sh\", \"pour\"]")
        assertShown("# a comment")
        compose.onNodeWithText("```", substring = true).assertDoesNotExist()
    }

    @Test
    public fun theWholeInfoLineIsShown() {
        show("```sh and the cactus\nwater\n```\n\n    indented pot")

        assertShown("sh and the cactus")
        assertShown("water")
        assertShown("indented pot")
    }

    @Test
    public fun aWideTableShowsEveryCell() {
        val rows =
            listOf(
                listOf("a1", "b1", "c1", "d1", "e1"),
                listOf("a2", "b2", "", "d2", "e2"),
                listOf("a3", "b3", "c3", "d3", "e3"),
            )
        val table = rows.joinToString("\n") { row -> row.joinToString("|", "|", "|") }
        show("| one | two | three | four | five |\n|---|---|---|---|---|\n$table")

        rows.flatten().filter { it.isNotEmpty() }.forEach { assertShown(it) }
        assertShown("—")
        listOf("TWO", "THREE", "FOUR", "FIVE").forEach { assertShown(it, times = 3) }
    }

    @Test
    public fun aMissingCellAndABareTableShowWhatThereIs() {
        show("| one | two | three |\n|---|---|---|\n| a1 |\n\n| pot | can | tap |\n|---|---|---|")

        assertShown("a1")
        assertShown("—", times = 2)
        listOf("POT", "CAN", "TAP").forEach { assertShown(it) }
    }

    @Test
    public fun numbersAreAsWrittenAndInlineCodeHasNoSpaces() {
        show("0. fill `the can`\n7. pour\n\n| pot |\n|---|\n| `fern` |")

        assertShown("0.")
        assertShown("7.")
        assertShown("fill the can")
        assertShown("fern")
    }

    @Test
    public fun hiddenCharactersStayVisibleInBlocks() {
        show(
            "```toml spec\nkind = \"a\u202Eb\"\n```\n\n```\nc\u202Ed\n```\n\n" +
                "| one | two | three |\n|---|---|---|\n| x | e\u202Ef | y |",
        )

        listOf("a<U+202E>b", "c<U+202E>d", "e<U+202E>f").forEach { assertShown(it) }
    }
}
