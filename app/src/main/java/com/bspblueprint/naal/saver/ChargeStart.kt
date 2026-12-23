package com.bspblueprint.naal.saver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.SystemClock
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.bspblueprint.naal.Store
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun Context.charging(): Boolean = ContextCompat.registerReceiver(this, null, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
    ?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0).let { it != null && it != 0 }

/**
 * Opens the screen saver when the charger is plugged in while the home screen is open. It waits a little first, so the phone's
 * own charging picture is gone by then, and does nothing if the phone is touched meanwhile. [ready] is true while the home
 * screen is in view with nothing going on.
 */
class ChargeStart(private val activity: ComponentActivity, private val store: Store, private val ready: () -> Boolean) : BroadcastReceiver(), DefaultLifecycleObserver {
    private var job: Job? = null
    private var pausedAt = Long.MIN_VALUE / 2
    private var open = false

    override fun onCreate(owner: LifecycleOwner) { ContextCompat.registerReceiver(activity, this, IntentFilter(Intent.ACTION_POWER_CONNECTED), ContextCompat.RECEIVER_NOT_EXPORTED) }
    override fun onResume(owner: LifecycleOwner) { open = true }
    // the phone's charging picture may cover the home screen for a moment
    override fun onPause(owner: LifecycleOwner) { open = false; pausedAt = SystemClock.elapsedRealtime() }
    override fun onDestroy(owner: LifecycleOwner) { activity.unregisterReceiver(this) }

    fun touched() { job?.cancel() }

    override fun onReceive(context: Context, intent: Intent) {
        val now = SystemClock.elapsedRealtime()
        if (!store.saverOnCharge || !(open || now - pausedAt < 3000) || now - SaverActivity.closedAt < REST) return
        job?.cancel()
        job = activity.lifecycleScope.launch {
            delay(WAIT)
            while (SystemClock.elapsedRealtime() - now < GIVE_UP) {
                if (!activity.charging()) return@launch
                if (open && ready()) {
                    Log.d("Naal", "charger: the screen saver starts")
                    activity.startActivity(Intent(activity, SaverActivity::class.java).putExtra(SaverActivity.CHARGING, true))
                    return@launch
                }
                delay(500)
            }
        }
    }

    private companion object {
        const val WAIT = 5_000L
        const val GIVE_UP = 30_000L
        /** After a touch has closed it, a loose cable or a fast charger starting again must not bring it straight back. */
        const val REST = 120_000L
    }
}
