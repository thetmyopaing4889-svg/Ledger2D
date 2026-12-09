package com.myanmar.ledger2d.feature.main

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp

/**
 * Decoration only on existing report surfaces. The enclosing Surface clips the
 * sheen to its original shape. No measurement, padding, click or state changes.
 * Preserve the original semantic hue; darker headers use white-ink-safe tones.
 */
internal fun Modifier.cherryReportSheen(base: Color, deep: Boolean = false): Modifier {
    val upper = lerp(base, Color.White, if (deep) .10f else .48f)
    val lower = lerp(base, if (deep) Color.Black else Color(0xFFD5A4B7),
        if (deep) .10f else .09f)
    return background(Brush.verticalGradient(listOf(upper, base, lower)))
}

/** Same original shape/elevation for summary cards; a subtle 2dp table lift. */
internal fun Modifier.cherryReportDepth(radius: Dp, elevation: Dp): Modifier =
    shadow(elevation, RoundedCornerShape(radius), clip = false,
        ambientColor = Color(0x30880E4F), spotColor = Color(0x40880E4F))
