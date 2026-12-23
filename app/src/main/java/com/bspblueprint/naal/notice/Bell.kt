package com.bspblueprint.naal.notice

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.bspblueprint.naal.Store
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * Tells the boy that a notification came, and from which app. Only the app's package is passed on. What a notification says is
 * never read, kept or sent anywhere, and nothing is passed on unless the switch in the settings is on and the home screen is open.
 */
class Bell : NotificationListenerService() {
    private val last = HashMap<String, Long>()

    override fun onNotificationPosted(n: StatusBarNotification) {
        if (rung.subscriptionCount.value == 0 || !Store.of(this).bell) return
        val pkg = n.packageName
        if (pkg == packageName || n.isOngoing || n.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val ranking = Ranking()
        // the quiet ones that make no sound stay quiet here too
        if (runCatching { currentRanking.getRanking(n.key, ranking) && ranking.importance < NotificationManager.IMPORTANCE_DEFAULT }.getOrDefault(false)) return
        // an app that sends many at once is named once
        val now = System.currentTimeMillis()
        if (now - (last.put(pkg, now) ?: 0) < 30_000) return
        rung.tryEmit(pkg)
    }

    companion object {
        /** The package of each app that rang. */
        val rung = MutableSharedFlow<String>(extraBufferCapacity = 4)

        private fun me(context: Context) = ComponentName(context, Bell::class.java)

        fun allowed(context: Context): Boolean =
            Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty().split(':').any { ComponentName.unflattenFromString(it) == me(context) }

        /** Android's own page where notification access is given. */
        fun question(context: Context): Intent =
            if (Build.VERSION.SDK_INT >= 30) Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, me(context).flattenToString())
            else Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    }
}
