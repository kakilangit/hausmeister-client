package dev.rttf.hausmeister.android.ui.theme

import androidx.compose.ui.graphics.Color
import dev.rttf.hausmeister.core.ItemKind

/** How strong a tone's soft fill is: behind a pill, and behind a note. */
internal const val PILL_FILL = 0.14f
internal const val NOTE_FILL = 0.12f

/** What a state means to the reader. Its colour is a cue beside the word, never instead of it. */
internal enum class Tone { Yours, Running, Trouble, Done, Quiet }

internal fun toneOf(kind: ItemKind): Tone =
    when (kind) {
        ItemKind.MergeRelease,
        ItemKind.MergeBuild,
        ItemKind.ApproveDeployment,
        ItemKind.ReviewPlan,
        ItemKind.ReviewEpic,
        ItemKind.StartBuild,
        -> Tone.Yours

        ItemKind.Working -> Tone.Running

        ItemKind.Blocked,
        ItemKind.Failed,
        ItemKind.Broken,
        -> Tone.Trouble

        ItemKind.Merged,
        ItemKind.PullOpened,
        ItemKind.Built,
        ItemKind.Deployed,
        -> Tone.Done

        ItemKind.Notice,
        ItemKind.Unknown,
        -> Tone.Quiet
    }

/** The tone of a plan's status word; a word this app does not know is [Tone.Quiet]. */
internal fun toneOfStatus(status: String): Tone =
    when (status) {
        "planned" -> Tone.Yours
        "ready", "in-progress", "in-review" -> Tone.Running
        "blocked" -> Tone.Trouble
        "done" -> Tone.Done
        else -> Tone.Quiet
    }

internal fun Palette.colourOf(tone: Tone): Color =
    when (tone) {
        Tone.Yours -> accent
        Tone.Running -> info
        Tone.Trouble -> error
        Tone.Done -> ok
        Tone.Quiet -> textMuted
    }
