package com.rakibul.hisabflow.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rakibul.hisabflow.ui.components.EmptyState
import com.rakibul.hisabflow.ui.components.WaveBackground

/**
 * Temporary placeholder for screens not built yet.
 * TODO(HisabFlow): replace with the real screen.
 */
@Composable
fun ComingSoonScreen(title: String) {
    WaveBackground {
    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
        EmptyState(
            title = title,
            subtitle = "This screen is under construction and will be added in a later update."
        )
    }
    }
}
