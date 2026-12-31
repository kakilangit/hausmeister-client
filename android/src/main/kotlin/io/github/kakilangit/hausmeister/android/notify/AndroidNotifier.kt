package io.github.kakilangit.hausmeister.android.notify

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import io.github.kakilangit.hausmeister.android.R
import io.github.kakilangit.hausmeister.core.Item
import io.github.kakilangit.hausmeister.core.ItemKind
import io.github.kakilangit.hausmeister.core.visible

private const val CHANNEL = "needs"
private const val ID = 1

/** False when the app or its one channel is switched off. A channel not yet made is not. */
internal fun shows(manager: NotificationManager): Boolean =
    manager.areNotificationsEnabled() &&
        manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

/** Normal notifications; a locked screen only says that something needs the owner. */
internal class AndroidNotifier(
    private val context: Context,
) : Notifier {
    private val manager = context.getSystemService(NotificationManager::class.java)

    override fun allowed(): Boolean = shows(manager)

    override fun item(item: Item): Boolean {
        val tap = Tap(item.plan, item.plan != null && item.kind == ItemKind.ReviewPlan)
        return post(keyOf(item), visible(item.what), visible(item.title), tap)
    }

    override fun more(count: Int): Boolean {
        val title = context.resources.getQuantityString(R.plurals.notify_more, count, count)
        return post("more", title, null, Tap(null, review = false))
    }

    override fun pairAgain(): Boolean {
        val title = context.getString(R.string.notify_pair_again)
        return post("pair", title, null, Tap(null, review = false))
    }

    private fun post(
        tag: String,
        title: String,
        text: String?,
        tap: Tap,
    ): Boolean {
        val granted = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
        if (granted != PackageManager.PERMISSION_GRANTED || !allowed()) return false
        val name = context.getString(R.string.notify_channel)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_DEFAULT))
        val open =
            PendingIntent.getActivity(
                context,
                0,
                tap.intent(context, tag),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val locked = builder().setContentTitle(context.getString(R.string.notify_locked)).build()
        val shown =
            builder()
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(open)
                .setAutoCancel(true)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setPublicVersion(locked)
                .build()
        return try {
            manager.notify(tag, ID, shown)
            true
        } catch (_: SecurityException) {
            // The permission was taken back since it was checked.
            false
        }
    }

    private fun builder() = Notification.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_launcher_foreground)
}
