package com.smk37.companion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.smk37.companion.audio.InstrumentAudioFocus
import com.smk37.companion.audio.SharedInstrumentAudioFocus
import com.smk37.companion.ui.StudioRecorderScreen
import com.smk37.companion.ui.theme.SMK37CompanionTheme

class StudioRecorderActivity : ComponentActivity() {
    private lateinit var instrumentAudioFocus: InstrumentAudioFocus
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        instrumentAudioFocus = SharedInstrumentAudioFocus.get(this)
        setContent {
            SMK37CompanionTheme {
                StudioRecorderScreen(onBack = { finish() })
            }
        }
    }

    override fun onResume() {
        super.onResume()
        instrumentAudioFocus.request()
    }

    override fun onPause() {
        // Stage and Studio share the same foreground playback service.
        super.onPause()
    }
}
