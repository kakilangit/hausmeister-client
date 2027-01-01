package dev.rttf.hausmeister.android.items

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.rttf.hausmeister.android.R
import dev.rttf.hausmeister.android.notify.Tap
import dev.rttf.hausmeister.android.plan.PlanScreen
import dev.rttf.hausmeister.android.plan.PlanViewModel
import dev.rttf.hausmeister.android.plans.Ordering
import dev.rttf.hausmeister.android.plans.PlansScreen
import dev.rttf.hausmeister.android.plans.PlansViewModel
import dev.rttf.hausmeister.android.sign.QueueViewModel
import dev.rttf.hausmeister.android.sign.SignPanel
import dev.rttf.hausmeister.android.sign.SignViewModel
import dev.rttf.hausmeister.android.sign.Signing
import dev.rttf.hausmeister.android.ui.theme.LocalPalette
import dev.rttf.hausmeister.android.ui.theme.Sizes
import dev.rttf.hausmeister.android.ui.theme.colourOf
import dev.rttf.hausmeister.android.ui.theme.toneOf
import dev.rttf.hausmeister.core.HausmeisterApi
import dev.rttf.hausmeister.core.Item
import dev.rttf.hausmeister.core.Items
import dev.rttf.hausmeister.core.Outcome
import dev.rttf.hausmeister.core.visible
import java.time.Instant

private data object ListKey

private data class PlanKey(
    val id: String,
)

/** What notifications bring to the screens: [silent] when none would be shown, and a [tapped] one. */
internal class Notices(
    val silent: Boolean = false,
    val tapped: Tap? = null,
    val taken: () -> Unit = {},
)

/** The list and the plan opened from it, side by side when there is room. */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
internal fun MachineScreens(
    api: HausmeisterApi,
    signing: Signing,
    notices: Notices = Notices(),
    footer: @Composable () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    // The plans and the other tabs each keep their place while the other is shown.
    val places = rememberSaveableStateHolder()
    val openPlan: (Item) -> Unit = { open = it.plan }
    LaunchedEffect(notices.tapped) {
        notices.tapped?.let {
            open = it.plan
            notices.taken()
        }
    }
    val openUrl = rememberOpenUrl()
    NavDisplay(
        backStack = listOfNotNull(ListKey, open?.let(::PlanKey)),
        onBack = { open = null },
        entryDecorators =
            listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
        sceneStrategies = listOf(rememberListDetailSceneStrategy()),
        entryProvider =
            entryProvider {
                entry<ListKey>(
                    metadata =
                        ListDetailSceneStrategy
                            .listPane(detailPlaceholder = {
                                Scaffold { Muted(stringResource(R.string.no_plan), Modifier.padding(it)) }
                            }),
                ) {
                    // Beside an open plan, back closes the plan first.
                    BackHandler(enabled = tab != Tab.Home && open == null) { tab = Tab.Home }
                    val choose: (Tab) -> Unit = { tab = it }
                    places.SaveableStateProvider(tab == Tab.Plans) {
                        when (tab) {
                            Tab.Home, Tab.History -> {
                                val model = viewModel { ItemsViewModel(api) }
                                val (state, refreshing) = watch(model)
                                val silent = notices.silent
                                ItemsScreen(
                                    state,
                                    refreshing,
                                    model::refresh,
                                    openPlan,
                                    openUrl,
                                    silent,
                                    tab,
                                    choose,
                                    footer,
                                )
                            }

                            Tab.Plans -> {
                                PlansRoute(api, signing, { open = it }, { Tabs(tab, choose) }, footer)
                            }
                        }
                    }
                }
                entry<PlanKey>(metadata = ListDetailSceneStrategy.detailPane()) { key ->
                    val model = viewModel { PlanViewModel(api, key.id) }
                    val (state, refreshing) = watch(model)
                    val signer = viewModel { SignViewModel(signing, model::refresh) }
                    PlanScreen(state, refreshing, model::refresh) { plan ->
                        SignPanel(plan, signer.state.collectAsStateWithLifecycle().value, signer)
                    }
                }
            },
    )
}

@Composable
private fun PlansRoute(
    api: HausmeisterApi,
    signing: Signing,
    openPlan: (String) -> Unit,
    tabs: @Composable () -> Unit,
    footer: @Composable () -> Unit,
) {
    val model = viewModel { PlansViewModel(api) }
    val (state, refreshing) = watch(model)
    val queue = viewModel { QueueViewModel(signing, model::reread) }
    val moving = queue.state.collectAsStateWithLifecycle().value
    val ordering = Ordering(moving, queue::move)
    PlansScreen(state, refreshing, model::refresh, ordering, openPlan, tabs, footer)
}

/** What was read, or why not, pulled down to read again. [footer] is there in every state. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun <T> ReadScreen(
    state: ReadState<T>,
    refreshing: Boolean,
    refresh: () -> Unit,
    footer: @Composable () -> Unit = {},
    header: @Composable () -> Unit = {},
    list: LazyListState = rememberLazyListState(),
    content: LazyListScope.(ReadState.Shown<T>) -> Unit,
) {
    Scaffold(topBar = header) { insets ->
        PullToRefreshBox(refreshing, refresh, Modifier.fillMaxSize().padding(insets)) {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = list,
                contentPadding = PaddingValues(Sizes.gapLarge),
                verticalArrangement = Arrangement.spacedBy(Sizes.gapMedium),
            ) {
                when (state) {
                    ReadState.Loading -> {
                        item { LoadingIndicator() }
                    }

                    is ReadState.Failed -> {
                        item { Failure(state.why, refresh) }
                    }

                    is ReadState.Shown -> {
                        if (state.stale) item { Warning(stringResource(R.string.stale)) }
                        content(state)
                    }
                }
                item { footer() }
            }
        }
    }
}

@Composable
internal fun ItemsScreen(
    state: ReadState<Items>,
    refreshing: Boolean,
    refresh: () -> Unit,
    openPlan: (Item) -> Unit,
    openUrl: (String) -> Unit,
    silent: Boolean = false,
    tab: Tab = Tab.Home,
    choose: (Tab) -> Unit = {},
    footer: @Composable () -> Unit = {},
) {
    // Each tab keeps its own place.
    val home = rememberLazyListState()
    val history = rememberLazyListState()
    val list =
        when (tab) {
            Tab.Home -> home

            Tab.History -> history

            // [PlansScreen] has its own.
            Tab.Plans -> home
        }
    ReadScreen(state, refreshing, refresh, footer, { Tabs(tab, choose) }, list) { shown ->
        val items = shown.read
        if (silent) item { Warning(stringResource(R.string.notify_off)) }
        items(items.warnings) { Warning(visible(it)) }
        val cards: LazyListScope.(List<Item>) -> Unit = { section ->
            items(section) { ItemCard(it, shown.at, openPlan, openUrl) }
        }
        when (tab) {
            Tab.Home -> home(items, cards)
            Tab.History -> history(items, cards)
            Tab.Plans -> Unit
        }
    }
}

@Composable
internal fun ItemCard(
    item: Item,
    now: Instant,
    openPlan: (Item) -> Unit,
    openUrl: (String) -> Unit,
) {
    val plan = item.plan
    val url = item.url?.takeIf { it.startsWith("https://") }
    val open: (() -> Unit)? = plan?.let { { openPlan(item) } } ?: url?.let { { openUrl(it) } }
    val stripe = LocalPalette.current.colourOf(toneOf(item.kind))
    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .then(if (open == null) Modifier else Modifier.clickable(onClick = open))
                .fillMaxWidth()
                .heightIn(min = Sizes.rowHeight)
                .drawBehind { drawRect(stripe, size = size.copy(width = Sizes.gapSmall.toPx())) }
                .padding(Sizes.gapLarge),
            Arrangement.spacedBy(Sizes.gapSmall),
        ) {
            Muted(visible(item.what))
            Text(visible(item.title), style = MaterialTheme.typography.titleMedium)
            val place = listOf(item.project, item.repos.joinToString()).filter { it.isNotEmpty() }
            Muted(visible(place.joinToString(" / ")))
            if (item.detail.isNotEmpty()) Text(visible(item.detail))
            item.since?.let {
                val (words, count) = age(it, now)
                Muted(stringResource(words, count))
            }
            if (plan != null && url != null) {
                TextButton(onClick = { openUrl(url) }) { Text(stringResource(R.string.open_link)) }
            }
        }
    }
}

@Composable
internal fun Muted(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(text, modifier, MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
}

@Composable
internal fun Warning(text: String) {
    Text(text, color = MaterialTheme.colorScheme.error)
}

@Composable
private fun Failure(
    why: Outcome<*>,
    retry: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Sizes.gapMedium)) {
        Warning(stringResource(wordsOf(why), (why as? Outcome.Failed)?.status ?: 0))
        Button(onClick = retry, modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.controlHeight)) {
            Text(stringResource(R.string.try_again))
        }
    }
}

/** Reads when the screen comes to the front, and gives what to draw: the state, and whether it is being read. */
@Composable
internal fun <T> watch(model: ReadViewModel<T>): Pair<ReadState<T>, Boolean> {
    LifecycleStartEffect(model) {
        model.refresh()
        onStopOrDispose {}
    }
    return model.state.collectAsStateWithLifecycle().value to model.refreshing.collectAsStateWithLifecycle().value
}

/** Opens an address in the browser, and says so when nothing on the phone can. */
@Composable
internal fun rememberOpenUrl(): (String) -> Unit {
    val browser = LocalUriHandler.current
    val context = LocalContext.current
    val noBrowser = stringResource(R.string.no_browser)
    return { url ->
        try {
            browser.openUri(url)
        } catch (_: IllegalArgumentException) {
            // Compose's handler rethrows ActivityNotFoundException as IllegalArgumentException.
            Toast.makeText(context, noBrowser, Toast.LENGTH_LONG).show()
        }
    }
}
