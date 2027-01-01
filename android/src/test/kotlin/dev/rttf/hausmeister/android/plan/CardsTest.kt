package dev.rttf.hausmeister.android.plan

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import dev.rttf.hausmeister.android.items.PLAN
import dev.rttf.hausmeister.android.items.ReadState
import dev.rttf.hausmeister.android.ui.theme.HausmeisterTheme
import dev.rttf.hausmeister.android.ui.theme.toneOfStatus
import dev.rttf.hausmeister.core.PlanTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2000dp")
public class CardsTest {
    @get:Rule
    public val compose: ComposeTestRule = createEmptyComposeRule()

    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent { HausmeisterTheme { content() } }
        compose.waitForIdle()
    }

    @Test
    public fun aRepositoryInBracketsIsATag() {
        assertEquals(TaskText("app", "Fill"), taskText("[app] Fill"))
        assertEquals(TaskText("app", "Fill\nmore"), taskText("[app]  Fill\nmore"))
        listOf("Fill [later]", "Fill [app] can", "[a b] Fill", "[app]Fill", "[${"a".repeat(65)}] Fill").forEach {
            assertEquals(TaskText(null, it), taskText(it))
        }
    }

    @Test
    public fun backticksInPairsAreCode() {
        val code = SpanStyle(fontFamily = FontFamily.Monospace)

        val shown = inlineCode("use `a` and `b c`, not ` or ``d``", code)

        assertEquals("use a and b c, not ` or ``d``", shown.text)
        assertEquals(listOf("a", "b c"), shown.spanStyles.map { shown.text.substring(it.start, it.end) })
    }

    @Test
    public fun theWordStaysWithTheColour() {
        val words = listOf("planned", "ready", "in-progress", "in-review", "blocked", "done", "other")

        show { Column { words.forEach { Pill(it, toneOfStatus(it)) } } }

        words.forEach { compose.onNodeWithText(it).assertExists() }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public fun theTagSitsBeforeTheFirstLineOfWrappedWords() {
        val words = "Water every pot in the hall and on the sill, then write down which of them were dry"

        show { TasksCard(listOf(PlanTask(false, "[app] $words"))) }

        val tag = compose.onNodeWithText("app", useUnmergedTree = true).assertIsDisplayed().getBoundsInRoot()
        val text = compose.onNodeWithText(words, useUnmergedTree = true).getBoundsInRoot()
        assertTrue("the tag has no width", tag.width > 0.dp)
        assertTrue("the tag is not at the start of the words", tag.left - text.left in 0.dp..8.dp)
        assertTrue("the tag is not on the first line", tag.top >= text.top && tag.bottom <= text.top + 20.dp)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    public fun aLongTagSitsAboveTheWords() {
        val repo = "a-repository-with-a-very-long-name-indeed"

        show { TasksCard(listOf(PlanTask(false, "[$repo] Fill the can"))) }

        val tag = compose.onNodeWithText(repo, useUnmergedTree = true).assertIsDisplayed().getBoundsInRoot()
        val text = compose.onNodeWithText("Fill the can", useUnmergedTree = true).getBoundsInRoot()
        assertTrue("the tag is not above the words", tag.bottom <= text.top)
    }

    @Test
    public fun onlyAnHttpsPullRequestIsOffered() {
        var pr by mutableStateOf("")
        show { PlanScreen(ReadState.Shown(PLAN.copy(pr = pr)), false, {}) }
        compose.onNodeWithText("Pull request").assertDoesNotExist()

        pr = "http://forge.example/1"
        compose.waitForIdle()
        compose.onNodeWithText("Pull request").assertDoesNotExist()

        pr = "https://forge.example/1"
        compose.waitForIdle()
        compose.onNodeWithText("Pull request").assertExists()
    }
}
