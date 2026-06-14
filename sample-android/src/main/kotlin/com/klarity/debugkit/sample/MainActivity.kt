package com.klarity.debugkit.sample

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.klarity.debugkit.ui.DebugOverlayHost

/**
 * The whole integration: wrap your app's content in [DebugOverlayHost]. The overlay draws on
 * top only while open (shake the device, or tap "Open debugger" in [SampleScreen]).
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DebugOverlayHost {
                SampleScreen()
            }
        }
    }
}
