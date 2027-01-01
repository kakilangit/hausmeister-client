package io.github.kakilangit.hausmeister.android.ui.theme

import io.github.kakilangit.hausmeister.core.ItemKind
import org.junit.Assert.assertEquals
import org.junit.Test

public class ToneTest {
    @Test
    public fun everyKindHasItsTone() {
        val table =
            mapOf(
                ItemKind.MergeRelease to Tone.Yours,
                ItemKind.MergeBuild to Tone.Yours,
                ItemKind.ApproveDeployment to Tone.Yours,
                ItemKind.ReviewPlan to Tone.Yours,
                ItemKind.ReviewEpic to Tone.Yours,
                ItemKind.StartBuild to Tone.Yours,
                ItemKind.Working to Tone.Running,
                ItemKind.Blocked to Tone.Trouble,
                ItemKind.Failed to Tone.Trouble,
                ItemKind.Broken to Tone.Trouble,
                ItemKind.Merged to Tone.Done,
                ItemKind.PullOpened to Tone.Done,
                ItemKind.Built to Tone.Done,
                ItemKind.Deployed to Tone.Done,
                ItemKind.Notice to Tone.Quiet,
                ItemKind.Unknown to Tone.Quiet,
            )

        assertEquals(table, ItemKind.entries.associateWith(::toneOf))
    }

    @Test
    public fun everyStatusHasItsTone() {
        val table =
            mapOf(
                "planned" to Tone.Yours,
                "ready" to Tone.Running,
                "in-progress" to Tone.Running,
                "in-review" to Tone.Running,
                "blocked" to Tone.Trouble,
                "done" to Tone.Done,
            )

        assertEquals(table, table.keys.associateWith(::toneOfStatus))
    }

    @Test
    public fun anUnknownStatusIsQuiet() {
        assertEquals(Tone.Quiet, toneOfStatus("paused"))
    }
}
