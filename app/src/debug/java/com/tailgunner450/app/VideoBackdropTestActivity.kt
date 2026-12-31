package com.tailgunner450.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Instrumentation host: renders one real 16 s theme film inside the actual rounded hero clip.
 * The instrumentation process captures two screenshots to prove hardware playback and clipping.
 */
class VideoBackdropTestActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )
        setContent {
            Box(Modifier.fillMaxSize().background(Color(0xFF08080C)).padding(24.dp)) {
                val clip = ThemeVideoClip.Rounded(with(LocalDensity.current) { 22.dp.toPx() })
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(ThemeVideo.ASPECT)
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    ThemeVideoBackdrop(
                        "bluehour",
                        BlueHourStudioArt.stageImage,
                        Modifier.matchParentSize(),
                        live = true,
                        clip = clip
                    )
                }
            }
        }
    }
}
