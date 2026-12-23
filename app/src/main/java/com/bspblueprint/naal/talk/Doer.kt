package com.bspblueprint.naal.talk

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.ContactsContract.CommonDataKinds.Phone as Numbers
import android.util.Log
import androidx.core.content.ContextCompat
import com.bspblueprint.naal.apps.Apps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Does on the phone what he was asked, with nothing but Android's own means, and tells him about the phone. */
class Doer(private val context: Context, private val apps: Apps) : Phone {
    override fun apps() = apps.all.map { it.key to listOfNotNull(it.label, it.tamil) }

    private fun may(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
    val mayRead get() = may(Manifest.permission.READ_CONTACTS)

    /** Read when someone is to be called, and kept nowhere. */
    override fun people(): List<Pair<String, String>>? {
        if (!mayRead) return null
        val out = ArrayList<Pair<String, String>>()
        runCatching {
            context.contentResolver.query(Numbers.CONTENT_URI, arrayOf(Numbers.DISPLAY_NAME, Numbers.NUMBER), null, null, "${Numbers.IS_SUPER_PRIMARY} DESC")?.use { c ->
                while (c.moveToNext()) { val name = c.getString(0); val number = c.getString(1); if (!name.isNullOrBlank() && !number.isNullOrBlank()) out += name to number }
            }
        }.onFailure { Log.w("Naal", "the contacts could not be read", it) }
        return out
    }

    override fun battery(): Pair<Int, Boolean> {
        val b = context.getSystemService(BatteryManager::class.java)
        val now = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = now?.let { val l = it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1); val s = it.getIntExtra(BatteryManager.EXTRA_SCALE, 100); if (l < 0 || s <= 0) null else l * 100 / s }
        return (level ?: b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)).coerceIn(0, 100) to b.isCharging
    }

    private fun start(i: Intent): Boolean { context.startActivity(i); return true }

    /** False if this phone can't. */
    suspend fun does(a: Act): Boolean = when (a) {
        is Act.Open -> apps.byKey[a.key]?.let { apps.open(it, null, null); true } ?: false
        // with the permission the call starts at once, since the name has just been tapped; without it the dialler shows the number
        is Act.Call -> start(Intent(if (may(Manifest.permission.CALL_PHONE)) Intent.ACTION_CALL else Intent.ACTION_DIAL, Uri.fromParts("tel", a.number, null)))
        is Act.Torch -> withContext(Dispatchers.Default) {
            val cameras = context.getSystemService(CameraManager::class.java)
            val id = cameras.cameraIdList.firstOrNull { cameras.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
            if (id != null) cameras.setTorchMode(id, a.on)
            id != null
        }
        is Act.Volume -> {
            val audio = context.getSystemService(AudioManager::class.java)
            val most = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val now = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            // the steps differ from phone to phone, so one is a fifteenth of the whole
            val to = when (a.steps) { 0 -> 0; Act.Volume.FULL -> most; else -> { val by = a.steps * most / 15; (now + if (by == 0) Integer.signum(a.steps) else by).coerceIn(if (a.steps < 0) minOf(1, now) else 0, most) } }
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, to, AudioManager.FLAG_SHOW_UI)
            true
        }
        is Act.Alarm -> start(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, a.hour).putExtra(AlarmClock.EXTRA_MINUTES, a.minute).putExtra(AlarmClock.EXTRA_MESSAGE, "Naal").putExtra(AlarmClock.EXTRA_SKIP_UI, true))
        is Act.Timer -> start(Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, a.seconds).putExtra(AlarmClock.EXTRA_MESSAGE, "Naal").putExtra(AlarmClock.EXTRA_SKIP_UI, true))
        else -> false
    }
}
