package com.smk37.companion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.smk37.companion.audio.SharedAudioEngine
import com.smk37.companion.ui.StudioRecorderScreen
import com.smk37.companion.ui.theme.SMK37CompanionTheme

class StudioRecorderActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SMK37CompanionTheme {
                StudioRecorderScreen(onBack = { finish() })
            }
        }
    }

    override fun onResume() {
        super.onResume()
        SharedAudioEngine.instance.start()
    }
}
