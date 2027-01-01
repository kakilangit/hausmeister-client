package dev.rttf.hausmeister.android.items

import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.rttf.hausmeister.android.R
import dev.rttf.hausmeister.core.Item
import dev.rttf.hausmeister.core.Items
import androidx.compose.material3.Tab as TabButton

/**
 * What the main screen shows: [Home] what needs the owner and what runs now, [History] what happened, [Plans] the
 * build queue and every plan.
 */
internal enum class Tab { Home, History, Plans }

@Composable
internal fun Tabs(
    chosen: Tab,
    choose: (Tab) -> Unit,
) {
    PrimaryTabRow(chosen.ordinal, Modifier.statusBarsPadding()) {
        Tab.entries.forEach { tab ->
            val words =
                when (tab) {
                    Tab.Home -> R.string.tab_home
                    Tab.History -> R.string.tab_history
                    Tab.Plans -> R.string.tab_plans
                }
            TabButton(tab == chosen, { choose(tab) }, text = { Text(stringResource(words)) })
        }
    }
}

internal fun LazyListScope.home(
    items: Items,
    cards: LazyListScope.(List<Item>) -> Unit,
) {
    if (items.needs.isEmpty() && items.now.isEmpty()) {
        item { Muted(stringResource(R.string.home_empty)) }
        return
    }
    listOf(R.string.section_needs to items.needs, R.string.section_now to items.now).forEach { (title, section) ->
        item { Text(stringResource(title), style = MaterialTheme.typography.titleLarge) }
        if (section.isEmpty()) item { Muted(stringResource(R.string.section_empty)) }
        cards(section)
    }
}

internal fun LazyListScope.history(
    items: Items,
    cards: LazyListScope.(List<Item>) -> Unit,
) {
    if (items.recent.isEmpty()) item { Muted(stringResource(R.string.history_empty)) }
    cards(items.recent)
    if (items.older > 0u) item { Muted(stringResource(R.string.older, items.older.toString())) }
}
