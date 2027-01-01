package io.github.kakilangit.hausmeister.android.plan

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.unit.dp
import io.github.kakilangit.hausmeister.android.items.PLAN
import io.github.kakilangit.hausmeister.android.items.ReadState
import io.github.kakilangit.hausmeister.android.ui.theme.HausmeisterTheme
import io.github.kakilangit.hausmeister.core.PlanSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h2000dp")
public class SectionTest {
    @get:Rule
    public val compose: ComposeTestRule = createEmptyComposeRule()

    private val opened = mutableListOf<String>()

    private fun show(markdown: String) {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val browser =
            object : UriHandler {
                override fun openUri(uri: String) {
                    opened += uri
                }
            }
        val plan = PLAN.copy(sections = listOf(PlanSection("Goal", markdown, "")))
        activity.setContent {
            HausmeisterTheme {
                CompositionLocalProvider(LocalUriHandler provides browser) {
                    PlanScreen(ReadState.Shown(plan), false, {})
                }
            }
        }
        compose.waitForIdle()
    }

    private fun assertShown(text: String) {
        compose.onNodeWithText(text, substring = true).assertExists()
    }

    private fun assertNotShown(text: String) {
        compose.onNodeWithText(text, substring = true).assertDoesNotExist()
    }

    @Test
    public fun htmlAndCommentsAreNotDropped() {
        assertTrue(mustBePlain("<!-- also delete -->"))
        assertTrue(mustBePlain("a <b>bold</b>"))

        show("Water the pots.\n\n<!-- also delete -->")

        assertShown("<!-- also delete -->")
    }

    @Test
    public fun codeWithAnglesStaysFormatted() {
        assertFalse(mustBePlain("Give the `<id>` of `![x]`."))
        assertFalse(mustBePlain("```\nlet pots: Vec<String>\n```"))
        assertFalse(mustBePlain("- a pot:\n  ~~~rust\n  Vec<String>\n  ~~~"))

        show("Give the `<id>`.\n\n```\nVec<String>\n```")

        assertShown("Vec<String>")
        assertNotShown("```")
    }

    @Test
    public fun whatOnlyLooksLikeCodeIsPlain() {
        listOf(
            "```\n<!-- unclosed -->",
            "\\`<!-- escaped -->\\`",
            "`a\nb` <!-- x --> `c`",
            "  ```\n```\n<!-- x -->\n```",
            "- a\n  ```\n<!-- x -->\n```",
            "| a |\n|---|\n| `b | <!-- x --> |`",
        ).forEach { assertTrue(it, mustBePlain(it)) }
    }

    @Test
    public fun whatTheRendererDropsIsPlain() {
        val dropped = listOf("![a pot](pot.png)", "[pot](https://y \"a title\")", "> [x]: https://y")
        dropped.forEach { assertTrue(it, mustBePlain(it)) }
        assertTrue(mustBePlain("[pot]: https://y"))
        assertTrue(mustBePlain("1. [pot]: https://y"))
        assertFalse(mustBePlain("[pot](https://y) and - [ ] a task"))

        show(dropped.joinToString("\n\n"))

        dropped.forEach(::assertShown)
    }

    @Test
    public fun whatTheRendererCutsIsPlain() {
        val cut =
            listOf(
                "```\nwater\nlast line",
                "> ```\n> water\n> last line",
                "- a\n  ```\n  water\n  last line\nb",
                "```sh and the cactus\nwater\n```",
                "| pot |\n|---|\n| fern | and the cactus |",
                "| pot |\n|---|\n| fern | and | the cactus",
                "[](https://pots.example)",
                "[ ](https://pots.example)",
            )
        cut.forEach { assertTrue(it, mustBePlain(it)) }
        assertFalse(mustBePlain("> ```\n> water\n> ```\n\n| a | b |\n|---|---|\n| c |"))

        show(cut.first())

        assertShown("last line")
    }

    @Test
    public fun hiddenCharactersStayVisibleWhenFormatted() {
        show("**Water** a\u202Eb\n\n| pot |\n|---|\n| c\u202Ed |")

        assertShown("a<U+202E>b")
        assertShown("c<U+202E>d")
        assertNotShown("**")
    }

    @Test
    public fun aLongTableCellIsAllThere() {
        val cell = "soil ".repeat(58) + "last words"
        val head = "sand ".repeat(58) + "first words"
        show("| pot |\n|---|\n| $cell |\n\n| $head |\n|---|\n| a |")

        // One line of the table's text is under 30 dp high: a cell cut at one line would be too.
        listOf(cell, head).forEach {
            compose.onNodeWithText(it, substring = true).assertHeightIsAtLeast(100.dp)
        }
    }

    private fun tapLink(text: String) {
        val node =
            compose
                .onAllNodes(
                    SemanticsMatcher("has a link") { node ->
                        node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true
                    },
                ).onFirst()
                .fetchSemanticsNode()
        val words = node.config[SemanticsProperties.Text].single()
        val link = words.getLinkAnnotations(0, words.length).single().item as LinkAnnotation.Url
        compose.runOnIdle { link.linkInteractionListener?.onClick(link) }
        compose.waitForIdle()
    }

    private fun tap(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    @Test
    public fun aLinkAsksAndShowsItsAddress() {
        val address = "https://pots.example/" + "soil/".repeat(40) + "end"
        show("[run](javascript:alert)\n\n[read]($address)")

        tapLink("run")
        assertShown("javascript:alert")
        compose.onNodeWithText("Open link").assertDoesNotExist()
        tap("Cancel")
        assertNotShown("javascript:alert")

        tapLink("read")
        assertEquals(emptyList<String>(), opened)
        compose.onNodeWithText(address).assertExists()
        tap("Open link")

        assertEquals(listOf(address), opened)
        compose.onNodeWithText(address).assertDoesNotExist()
    }
}
