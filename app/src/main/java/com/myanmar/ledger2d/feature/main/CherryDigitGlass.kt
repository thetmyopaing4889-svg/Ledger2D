package com.myanmar.ledger2d.feature.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

internal val cherryDigitGlassShape = RoundedCornerShape(11.dp)

/**
 * Lightweight single-pane Cherry glass shared by agent and customer digits.
 * Static brushes and a small Compose shadow, no bitmap, blur or repeating animation.
 * Base and edge are supplied by the caller so status semantics stay with its screen.
 * Empty cards sit flat; occupied or marked cards have a restrained lift.
 */
internal fun Modifier.cherryDigitGlass(
    base: Color,
    edge: Color,
    raised: Boolean,
    emphasized: Boolean = false,
): Modifier {
    val light = base.luminance() > .5f
    val sheen = lerp(base, Color.White, if (light) .80f else .10f)
    val lower = if (light) {
        lerp(base, Color(0xFFE6A6BE), if (raised) .13f else .035f)
    } else {
        lerp(base, Color.Black, .08f)
    }
    val upperEdge = lerp(edge, Color.White, if (emphasized) .16f else if (light) .68f else .12f)
    val lowerEdge = if (emphasized) edge else lerp(edge, Color(0xFFB56887), .12f)
    val tint = Color(0x30880E4F)
    return this
        .shadow(if (raised) 2.dp else 0.dp, cherryDigitGlassShape, clip = false,
            ambientColor = tint, spotColor = tint)
        .background(Brush.verticalGradient(listOf(sheen, base, lower)), cherryDigitGlassShape)
        .border(
            width = if (emphasized) 1.5.dp else 1.dp,
            brush = Brush.verticalGradient(listOf(upperEdge, edge, lowerEdge)),
            shape = cherryDigitGlassShape,
        )
}
