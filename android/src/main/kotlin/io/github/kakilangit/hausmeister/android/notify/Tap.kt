package io.github.kakilangit.hausmeister.android.notify

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.kakilangit.hausmeister.android.MainActivity
import java.util.UUID

private const val ACTION = "io.github.kakilangit.hausmeister.android.OPEN"
private const val EXTRA_PLAN = "plan"
private const val EXTRA_REVIEW = "review"
private const val EXTRA_POSTED = "posted"
private const val TAKEN = "taken-taps"

// Restored state is small; an older tap than this many is not one an activity is recreated with.
private const val MAX_TAKEN = 20

/** Where a tapped notification leads: the list, or [plan], to be answered when it asks for [review]. */
internal data class Tap(
    val plan: String?,
    val review: Boolean,
)

/** [key] keeps the intents of two notifications apart. */
internal fun Tap.intent(
    context: Context,
    key: String,
): Intent =
    Intent(context, MainActivity::class.java)
        .setAction(ACTION)
        .setIdentifier(key)
        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        .putExtra(EXTRA_PLAN, plan)
        .putExtra(EXTRA_REVIEW, review)
        // Tells this posting from an earlier one about the same thing.
        .putExtra(EXTRA_POSTED, UUID.randomUUID().toString())

/** Null when [intent] is not from a notification. */
internal fun tapOf(intent: Intent): Tap? =
    if (intent.action == ACTION) {
        Tap(intent.getStringExtra(EXTRA_PLAN), intent.getBooleanExtra(EXTRA_REVIEW, false))
    } else {
        null
    }

/**
 * The tap [waiting] to be opened. Which were opened is in the saved state: a recreated activity may be
 * handed the intent of an opened one again, or that of a new one.
 */
internal class Taps(
    saved: Bundle?,
) {
    private val opened = saved?.getStringArrayList(TAKEN).orEmpty().toMutableList()
    private var posted: String? = null

    var waiting: Tap? by mutableStateOf(null)
        private set

    fun arrived(intent: Intent) {
        val tap = tapOf(intent) ?: return
        val which = intent.getStringExtra(EXTRA_POSTED)
        if (which in opened) return
        posted = which
        waiting = tap
    }

    fun taken() {
        posted?.let { opened += it }
        while (opened.size > MAX_TAKEN) opened.removeAt(0)
        posted = null
        waiting = null
    }

    fun save(out: Bundle) {
        out.putStringArrayList(TAKEN, ArrayList(opened))
    }
}
