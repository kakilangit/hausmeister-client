package io.github.kakilangit.hausmeister.android.notify

import io.github.kakilangit.hausmeister.core.Item

private const val MAX_SEEN = 500

/** What to [tell] of, and the keys [seen] from now on. */
internal data class News(
    val tell: List<Item>,
    val seen: Set<String>,
)

/** The contract's key of an item that needs the owner: the `id` and the `kind`. */
internal fun keyOf(item: Item): String = "${item.id}|${item.kind.word}"

/**
 * An item is told while its key is not in [seen]; a key that leaves [needs] is forgotten, so it is told
 * again when it returns. Only the first [MAX_SEEN] are looked at, so that none is told over and over.
 */
internal fun news(
    seen: Set<String>,
    needs: List<Item>,
): News {
    val held = needs.distinctBy(::keyOf).take(MAX_SEEN)
    return News(held.filterNot { keyOf(it) in seen }, held.mapTo(linkedSetOf(), ::keyOf))
}
