package com.klarity.debugkit.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt

/**
 * Android "shake to open the debugger". Registers an accelerometer listener that calls
 * [onShake] (default: [toggleDebugger]) when the device is shaken. Pair it with
 * [DebugOverlayHost] in your Compose tree:
 *
 * ```
 * class App : Application() {
 *   override fun onCreate() { super.onCreate(); DebugKit.install(); DebugKitShake.start(this) }
 * }
 * // setContent { DebugOverlayHost { MyApp() } }
 * ```
 *
 * [start] returns a [Handle]; call [Handle.stop] to unregister (e.g. from an Activity's
 * onDestroy). For an app-lifetime registration you can ignore the handle.
 */
object DebugKitShake {

    /** Peak acceleration (in g) that counts as a shake. ~1g is rest; a deliberate shake spikes well past this. */
    private const val SHAKE_G_THRESHOLD = 2.7f

    /** Debounce window so one shake doesn't toggle the overlay several times. */
    private const val MIN_INTERVAL_MS = 1000L

    fun start(context: Context, onShake: () -> Unit = { toggleDebugger() }): Handle {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return Handle.NONE
        val accelerometer = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return Handle.NONE

        val listener = object : SensorEventListener {
            private var lastShakeMs = 0L
            override fun onSensorChanged(event: SensorEvent) {
                val x = event.values[0]; val y = event.values[1]; val z = event.values[2]
                val gForce = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
                if (gForce > SHAKE_G_THRESHOLD) {
                    val nowMs = event.timestamp / 1_000_000 // event time (ns since boot) → ms, monotonic
                    if (nowMs - lastShakeMs > MIN_INTERVAL_MS) {
                        lastShakeMs = nowMs
                        onShake()
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) { /* unused */ }
        }

        sm.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
        return Handle { sm.unregisterListener(listener) }
    }

    /** Unregisters the shake listener. */
    class Handle(private val onStop: () -> Unit) {
        fun stop() = onStop()
        companion object { val NONE = Handle { } }
    }
}
