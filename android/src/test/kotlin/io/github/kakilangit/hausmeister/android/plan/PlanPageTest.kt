package io.github.kakilangit.hausmeister.android.plan

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.kakilangit.hausmeister.android.items.PLAN
import io.github.kakilangit.hausmeister.android.items.ReadState
import io.github.kakilangit.hausmeister.android.sign.Answerable
import io.github.kakilangit.hausmeister.android.ui.theme.HausmeisterTheme
import io.github.kakilangit.hausmeister.core.PlanDocument
import io.github.kakilangit.hausmeister.core.PlanSection
import io.github.kakilangit.hausmeister.core.PlanTask
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** A right-to-left override and a zero width space. */
private const val HOSTILE = "a\u202Eb\u200Bc"
private const val SHOWN = "a<U+202E>b<U+200B>c"

private fun section(
    name: String,
    text: String,
) = PlanSection(name, text, "")

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2000dp")
public class PlanPageTest {
    @get:Rule
    public val compose: ComposeTestRule = createEmptyComposeRule()

    private var document by mutableStateOf(PLAN)

    private fun show(plan: PlanDocument) {
        document = plan
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            HausmeisterTheme {
                PlanScreen(ReadState.Shown(document), false, {}) { Text("answer ${it.id} ${it.title} ${it.digest}") }
            }
        }
        compose.waitForIdle()
    }

    private fun assertShown(text: String) {
        compose.onNodeWithText(text).assertExists()
    }

    private fun assertNotShown(text: String) {
        compose.onNodeWithText(text).assertDoesNotExist()
    }

    private fun tap(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    @Test
    public fun hiddenCharactersStayVisibleEverywhere() {
        show(
            PLAN.copy(
                title = "title $HOSTILE",
                project = "project $HOSTILE",
                repos = listOf("repo $HOSTILE"),
                status = "status $HOSTILE",
                approved = "approved $HOSTILE",
                checked = "checked $HOSTILE",
                missing = listOf("missing $HOSTILE"),
                tasks = listOf(PlanTask(false, "task $HOSTILE")),
                sections = listOf(section("name $HOSTILE", "line $HOSTILE")),
                text = "file $HOSTILE",
            ),
        )
        tap("name $SHOWN")

        listOf(
            "title $SHOWN",
            "project $SHOWN / repo $SHOWN",
            "status $SHOWN",
            "Approved: approved $SHOWN",
            "checked $SHOWN",
            "Missing: missing $SHOWN",
            "task $SHOWN",
            "line $SHOWN",
        ).forEach(::assertShown)
        tap("Show the whole file")
        assertShown("file $SHOWN")
    }

    @Test
    public fun theWholeFileIsThere() {
        val text = "+++\ntitle = \"x\"\n+++\nbefore the first section\n## Goal\ngoal text"
        show(PLAN.copy(text = text, sections = listOf(section("Goal", "goal text"))))
        assertNotShown("before the first section")

        tap("Show the whole file")

        listOf("title = \"x\"", "before the first section", "## Goal", "goal text").forEach(::assertShown)
        assertShown("answer p1 Water the plants d")
        tap("Show the formatted plan")
        assertNotShown("before the first section")
        assertShown("goal text")
    }

    @Test
    public fun answerOfferedByThePlanNotTheWayIn() {
        val answer = "answer p1 Water the plants d"
        show(PLAN.copy(approved = "yes"))
        assertNotShown(answer)

        listOf(PLAN.copy(status = "done"), PLAN.copy(epic = true)).forEach {
            document = it
            compose.waitForIdle()
            assertNotShown(answer)
        }
        assertShown("Epic")
        document = PLAN
        compose.waitForIdle()

        assertShown(answer)
        assertNotShown("Epic")
        assertEquals(Answerable("p1", "Water the plants", "d"), PLAN.answerable())
    }

    @Test
    public fun onlyGoalOpensByItself() {
        show(PLAN.copy(sections = listOf(section("Goal", "goal text"), section("Acceptance", "acceptance text"))))
        assertShown("goal text")
        assertNotShown("acceptance text")

        tap("Acceptance")
        tap("Goal")

        assertShown("acceptance text")
        assertNotShown("goal text")
    }

    @Test
    public fun tasksAreTickedOrNotAndCounted() {
        show(PLAN.copy(tasks = listOf(PlanTask(true, "one"), PlanTask(true, "two"), PlanTask(false, "three"))))

        assertShown("2 of 3")
        compose.onNodeWithText("one").assertIsOn()
        compose.onNodeWithText("three").assertIsOff()
    }
}
