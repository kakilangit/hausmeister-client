package io.github.kakilangit.hausmeister.android.notify

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Bundle
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.kakilangit.hausmeister.android.items.FakeTransport
import io.github.kakilangit.hausmeister.android.items.answer
import io.github.kakilangit.hausmeister.android.items.api
import io.github.kakilangit.hausmeister.android.items.item
import io.github.kakilangit.hausmeister.core.Item
import io.github.kakilangit.hausmeister.core.ItemKind
import io.github.kakilangit.hausmeister.core.Reply
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

private fun need(
    id: String,
    kind: ItemKind = ItemKind.ReviewPlan,
): Item = item("Water the plants", kind).copy(id = id)

private fun needs(count: Int) = List(count) { need("plan:$it") }

private class FakeMemory(
    var told: Told = Told(),
) : Memory {
    override fun read() = told

    override fun write(told: Told) {
        this.told = told
    }
}

private class FakeNotifier(
    var allowed: Boolean = true,
    var shows: Boolean = true,
) : Notifier {
    val posted = mutableListOf<String>()

    override fun allowed() = allowed

    override fun item(item: Item) = post(item.id)

    override fun more(count: Int) = post("$count more")

    override fun pairAgain() = post("pair again")

    private fun post(what: String): Boolean {
        if (shows) posted += what
        return shows
    }
}

@RunWith(RobolectricTestRunner::class)
public class NotifyTest {
    private val transport = FakeTransport()
    private val memory = FakeMemory()
    private val notifier = FakeNotifier()

    private suspend fun checked(reply: Reply): List<String> {
        transport.reply = reply
        notifier.posted.clear()
        check(api(transport), memory, notifier)
        return notifier.posted.toList()
    }

    @Test
    public fun anItemIsToldOnceWhileItStays(): Unit =
        runTest {
            assertEquals(listOf("plan:a"), checked(answer(needs = listOf(need("plan:a")))))
            assertEquals(emptyList<String>(), checked(answer(needs = listOf(need("plan:a")))))
        }

    @Test
    public fun anItemThatLeavesAndReturnsIsToldAgain(): Unit =
        runTest {
            checked(answer(needs = listOf(need("plan:a"))))
            checked(answer())

            assertEquals(listOf("plan:a"), checked(answer(needs = listOf(need("plan:a")))))
        }

    @Test
    public fun theSameThingWithAnotherNeedIsNew() {
        val first = news(emptySet(), listOf(need("plan:a")))
        val second = news(first.seen, listOf(need("plan:a"), need("plan:a", ItemKind.Failed)))

        assertEquals(listOf(ItemKind.Failed), second.tell.map { it.kind })
        assertEquals(setOf("plan:a|review-plan", "plan:a|failed"), second.seen)
    }

    @Test
    public fun atMostFiveHundredKeysAreKept() {
        val read = news(emptySet(), needs(501))

        assertEquals(500, read.seen.size)
        assertEquals(500, read.tell.size)
    }

    @Test
    public fun fiveAreToldAndThenHowManyMore(): Unit =
        runTest {
            val told = checked(answer(needs = needs(7)))

            assertEquals(listOf("plan:0", "plan:1", "plan:2", "plan:3", "plan:4", "2 more"), told)
        }

    @Test
    public fun aFailedCheckPostsNothingAndKeepsWhatWasSeen(): Unit =
        runTest {
            checked(answer(needs = listOf(need("plan:a"))))
            val kept = memory.told

            listOf(Reply.Unreachable, Reply.TooLarge, Reply.Answered(500, ""), Reply.Answered(200, "no")).forEach {
                assertEquals(emptyList<String>(), checked(it))
                assertEquals(kept, memory.told)
            }
        }

    @Test
    public fun aRefusedTokenIsToldOnce(): Unit =
        runTest {
            assertEquals(listOf("pair again"), checked(Reply.Answered(401, "")))
            assertEquals(emptyList<String>(), checked(Reply.Answered(401, "")))
        }

    @Test
    public fun nothingCountsAsToldWhileNotificationsAreOff(): Unit =
        runTest {
            notifier.allowed = false
            checked(answer(needs = listOf(need("plan:a"))))
            assertEquals(Told(), memory.told)

            notifier.allowed = true
            assertEquals(listOf("plan:a"), checked(answer(needs = listOf(need("plan:a")))))
        }

    @Test
    public fun whatCouldNotBePostedIsToldTheNextTime(): Unit =
        runTest {
            notifier.shows = false
            checked(answer(needs = needs(7)))
            checked(Reply.Answered(401, ""))
            assertEquals(Told(), memory.told)

            notifier.shows = true
            assertEquals(6, checked(answer(needs = needs(7))).size)
            assertEquals(listOf("pair again"), checked(Reply.Answered(401, "")))
        }

    @Test
    public fun aBlockedChannelCountsAsNotificationsOff() {
        val app = RuntimeEnvironment.getApplication()
        val manager = app.getSystemService(NotificationManager::class.java)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val notifier = AndroidNotifier(app)
        assertTrue(notifier.allowed())

        manager.createNotificationChannel(NotificationChannel("needs", "x", NotificationManager.IMPORTANCE_NONE))

        assertFalse(notifier.allowed())
        assertFalse(notifier.item(need("plan:a")))
        assertEquals(0, manager.activeNotifications.size)
    }

    @Test
    public fun aTapIsOpenedOnceAlsoByARestoredActivity() {
        val app = RuntimeEnvironment.getApplication()
        val first = Tap("p1", review = true).intent(app, "a")
        val second = Tap("p2", review = false).intent(app, "b")

        fun restored(taps: Taps) = Bundle().also(taps::save).let(::Taps)

        val opened = Taps(null).apply { arrived(first) }
        assertEquals("p1", opened.waiting?.plan)
        // Not yet opened, so a restored activity still has to.
        assertEquals("p1", restored(opened).apply { arrived(first) }.waiting?.plan)
        opened.taken()

        assertNull(restored(opened).apply { arrived(first) }.waiting)
        // The process was gone and the activity is recreated by another tap.
        assertEquals("p2", restored(opened).apply { arrived(second) }.waiting?.plan)
    }

    private fun posted(tell: (AndroidNotifier) -> Unit): Notification {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        tell(AndroidNotifier(app))
        val manager = app.getSystemService(NotificationManager::class.java)
        return manager.activeNotifications.single().notification
    }

    private fun Notification.title() = extras.getCharSequence(Notification.EXTRA_TITLE).toString()

    private fun Notification.text() = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()

    @Test
    public fun aNotificationShowsHiddenCharactersAndOnlySaysThatSomethingNeedsYouWhenLocked() {
        val shown = posted { it.item(need("plan:a").copy(what = "Review\u202E", title = "Water\u0007")) }

        assertEquals("Review<U+202E>", shown.title())
        assertEquals("Water<U+0007>", shown.text())
        assertEquals(Notification.VISIBILITY_PRIVATE, shown.visibility)
        assertEquals("Something needs you", shown.publicVersion.title())
        assertNull(shown.publicVersion.text())
    }

    @Test
    public fun aTapOpensThePlanOfTheItemOrElseTheList() {
        val app = RuntimeEnvironment.getApplication()
        val cases =
            listOf(
                need("plan:a") to Tap("p1", review = true),
                need("plan:a", ItemKind.Failed) to Tap("p1", review = false),
                need("release:a").copy(plan = null) to Tap(null, review = false),
            )
        cases.forEach { (item, tap) ->
            val shown = posted { it.item(item) }
            assertEquals(tap, tapOf(shadowOf(shown.contentIntent).savedIntent))
            app.getSystemService(NotificationManager::class.java).cancelAll()
        }
    }

    @Test
    public fun theCheckRunsEveryFifteenMinutesWithANetworkAndStopsWhenUnpaired() {
        val app = RuntimeEnvironment.getApplication()
        WorkManagerTestInitHelper.initializeTestWorkManager(app, Configuration.Builder().build())
        val work = WorkManager.getInstance(app)

        fun state() = work.getWorkInfosForUniqueWork(WORK_NAME).get().single()

        watch(app, paired = true)
        watch(app, paired = true)
        assertEquals(15 * 60 * 1000L, state().periodicityInfo?.repeatIntervalMillis)
        assertEquals(NetworkType.CONNECTED, state().constraints.requiredNetworkType)

        PreferencesMemory(app).write(Told(setOf("plan:a|failed"), refused = true))
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        AndroidNotifier(app).pairAgain()
        watch(app, paired = false)
        assertEquals(0, app.getSystemService(NotificationManager::class.java).activeNotifications.size)
        assertEquals(WorkInfo.State.CANCELLED, state().state)
        assertEquals(Told(), PreferencesMemory(app).read())
    }
}
