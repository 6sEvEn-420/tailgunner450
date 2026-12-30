package com.tailgunner450.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.unit.dp
import com.tailgunner450.app.ui.TailGunnerTheme
import com.tailgunner450.app.ui.Ink
import com.tailgunner450.app.ui.Muted
import com.tailgunner450.app.ui.SectionHead

/**
 * Debug builds only: renders every [ShizukuCard] step on one scrolling page so the onboarding copy,
 * progress track and button layouts can be checked on a phone without uninstalling or stopping the
 * real Shizuku server. Never included in release builds.
 */
class DebugShizukuPreview : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent { Preview() }
    }
}

@Composable
private fun Preview() {
    TailGunnerTheme(DashThemes.byId("bluehour")) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(ComposeColor(0xFF101216), Ink, Ink)))
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionHead("Shizuku card preview", "Debug builds only — every onboarding step as rendered in Setup")
            ShizukuCard(ShizukuStep.NOT_INSTALLED, denied = false, onAction = {}, onOpenShizuku = {}, onCheck = {}, simulatorNote = true)
            ShizukuCard(ShizukuStep.STOPPED, denied = false, onAction = {}, onOpenShizuku = {}, onCheck = {}, simulatorNote = true)
            ShizukuCard(ShizukuStep.PERMISSION_NEEDED, denied = false, onAction = {}, onOpenShizuku = {}, onCheck = {}, simulatorNote = true)
            ShizukuCard(ShizukuStep.PERMISSION_NEEDED, denied = true, onAction = {}, onOpenShizuku = {}, onCheck = {}, simulatorNote = true)
            ShizukuCard(ShizukuStep.READY, denied = false, onAction = {}, onOpenShizuku = {}, onCheck = {}, simulatorNote = true)
            Text("Ride tab variant (no Check again, no simulator note):", style = MaterialTheme.typography.bodySmall, color = Muted)
            ShizukuCard(ShizukuStep.STOPPED, denied = false, onAction = {}, onOpenShizuku = {})
        }
    }
}
