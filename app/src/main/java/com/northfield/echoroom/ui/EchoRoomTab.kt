package com.northfield.echoroom.ui

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import com.northfield.echoroom.R

enum class EchoRoomTab(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val tag: String,
) {
    DECAY(R.string.tab_decay, Icons.Outlined.GraphicEq, "nav_decay"),
    RAYTRACE(R.string.tab_raytrace, Icons.Outlined.GridOn, "nav_raytrace"),
    TREATMENT(R.string.tab_treatment, Icons.Outlined.AutoAwesome, "nav_treatment"),
    STUDIO(R.string.tab_studio, Icons.Outlined.Tune, "nav_studio"),
}
