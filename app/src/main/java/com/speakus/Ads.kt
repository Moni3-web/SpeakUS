package com.speakus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Monetization placeholder. Ads are OFF. Later: add the Google AdMob SDK, put your ad unit id here,
 * flip ENABLED to true and replace the Box below with the real banner.
 */
object AdConfig {
    const val ENABLED = false
}

@Composable
fun AdSlot(modifier: Modifier = Modifier) {
    if (!AdConfig.ENABLED) return
    Box(
        modifier.fillMaxWidth().height(50.dp).background(Color(0xFF151B2B)),
        contentAlignment = Alignment.Center
    ) {
        Text("Ad space", color = Color(0xFF9AA4B8))
    }
}
