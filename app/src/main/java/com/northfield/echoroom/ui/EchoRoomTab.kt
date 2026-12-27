package com.northfield.echoroom.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.graphics.vector.ImageVector

enum class EchoRoomTab(
    val label: String,
    val icon: ImageVector,
    val tag: String,
) {
    DECAY("Decay", Icons.Outlined.GraphicEq, "nav_decay"),
    RAYTRACE("Ray-Trace", Icons.Outlined.GridOn, "nav_raytrace"),
    TREATMENT("AI Plan", Icons.Outlined.AutoAwesome, "nav_treatment"),
    STUDIO("Studio", Icons.Outlined.Tune, "nav_studio"),
}
