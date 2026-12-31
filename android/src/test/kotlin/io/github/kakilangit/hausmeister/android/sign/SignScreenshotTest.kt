package io.github.kakilangit.hausmeister.android.sign

import io.github.kakilangit.hausmeister.android.R
import io.github.kakilangit.hausmeister.android.capture
import io.github.kakilangit.hausmeister.android.items.PLAN
import io.github.kakilangit.hausmeister.android.items.ReadState
import io.github.kakilangit.hausmeister.android.plan.PlanScreen
import io.github.kakilangit.hausmeister.core.CommandAction
import io.github.kakilangit.hausmeister.core.Link
import io.github.kakilangit.hausmeister.core.Reply
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val LIGHT = 0xFFFAF6EF.toInt()
private const val DARK = 0xFF1C1916.toInt()

private val shown = PLAN.copy(id = SHOWN_PLAN.id, title = SHOWN_PLAN.title, digest = SHOWN_PLAN.digest)
private val confirm = SignState.Step(SHOWN_PLAN, CommandAction.Approve)
private val approved = Verdict(null, "The plan is approved.")
private val changed = Verdict(R.string.sign_changed)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
public class SignScreenshotTest {
    @Test
    public fun theConfirmStepInLight() {
        assertEquals(LIGHT, render("sign-confirm-light", confirm))
    }

    @Test
    @Config(qualifiers = "+night")
    public fun theConfirmStepInDark() {
        assertEquals(DARK, render("sign-confirm-dark", confirm))
    }

    @Test
    public fun anApprovalInLight() {
        assertEquals(LIGHT, render("sign-approved-light", approved))
    }

    @Test
    @Config(qualifiers = "+night")
    public fun anApprovalInDark() {
        assertEquals(DARK, render("sign-approved-dark", approved))
    }

    @Test
    public fun aChangedPlanInLight() {
        assertEquals(LIGHT, render("sign-changed-light", changed))
    }

    @Test
    @Config(qualifiers = "+night")
    public fun aChangedPlanInDark() {
        assertEquals(DARK, render("sign-changed-dark", changed))
    }

    /** Writes the picture and returns the colour at its bottom, under everything. */
    private fun render(
        name: String,
        state: SignState,
    ): Int {
        val link = checkNotNull(Link.parse("https://machine.example/#s3cret"))
        val model = SignViewModel(Signing(link, { Reply.Unreachable }, "phone") { Signed.Cancelled }) {}
        val picture =
            capture(name) {
                PlanScreen(ReadState.Shown(shown), false, {}) { SignPanel(it, state, model) }
            }
        return picture.getPixel(picture.width / 2, picture.height - 1)
    }
}
