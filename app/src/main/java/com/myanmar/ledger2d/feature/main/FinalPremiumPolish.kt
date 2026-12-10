package com.myanmar.ledger2d.feature.main

import android.animation.ValueAnimator
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.myanmar.ledger2d.core.design.AppColors

/** Opt-in only: commission review and Settings. Never use on individual money rows. */
internal val finalPremiumDialogColor = Color(0xFFFFF6FA)

internal fun Modifier.finalPremiumGlass(shape: Shape, elevation: Dp, rim: Dp = 1.dp): Modifier =
    this.shadow(elevation, shape, ambientColor = Color(0x26880E4F), spotColor = Color(0x35880E4F))
        .clip(shape)
        .background(Brush.verticalGradient(listOf(Color(0xFFFFFCFD), Color(0xFFFDF0F5), Color(0xFFF7DCE7))))
        .border(rim, Color.White, shape)

@Composable
internal fun FinalPremiumPane(
    contentPadding: Dp = 14.dp, itemSpacing: Dp = 10.dp,
    radius: Dp = 22.dp, elevation: Dp = 5.dp, rim: Dp = 1.5.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxWidth().finalPremiumGlass(RoundedCornerShape(radius), elevation, rim)
        .padding(contentPadding), verticalArrangement = Arrangement.spacedBy(itemSpacing), content = content)
}

@Composable
internal fun finalPremiumFeedback(onClick: () -> Unit): () -> Unit {
    val haptic = LocalHapticFeedback.current
    return {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
    }
}

/** Scale changes drawing only. Feedback fires on the actual click, not scroll/press cancellation. */
@Composable
internal fun Modifier.finalPremiumPress(interaction: MutableInteractionSource): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val motion = remember { ValueAnimator.areAnimatorsEnabled() }
    val scale by animateFloatAsState(if (pressed && motion) .975f else 1f, tween(120), label = "finalPremiumPress")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

@Composable
internal fun FinalPremiumSelectionChip(selected: Boolean, onClick: () -> Unit,
    label: @Composable () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val interaction = remember { MutableInteractionSource() }
    FilterChip(selected = selected, onClick = finalPremiumFeedback(onClick),
        label = label, modifier = modifier.finalPremiumPress(interaction),
        enabled = enabled, interactionSource = interaction,
        shape = RoundedCornerShape(13.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color(0xFFFFF9FC), labelColor = AppColors.PrimaryDeep,
            selectedContainerColor = AppColors.PrimaryDeep, selectedLabelColor = Color.White),
        border = FilterChipDefaults.filterChipBorder(enabled = enabled, selected = selected,
            borderColor = Color(0xFFF1CEDC), selectedBorderColor = Color.White,
            borderWidth = 1.dp, selectedBorderWidth = 1.dp))
}

@Composable
internal fun FinalPremiumSelectionButton(onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(19.dp)
    val decorated = if (enabled) modifier.finalPremiumPress(interaction)
        .shadow(3.dp, shape, ambientColor = Color(0x30880E4F), spotColor = Color(0x40880E4F))
        .background(Brush.verticalGradient(listOf(Color(0xFFD64A77), Color(0xFFB81C50), Color(0xFF8E1039))), shape)
        else modifier
    Button(onClick = finalPremiumFeedback(onClick), modifier = decorated, enabled = enabled,
        interactionSource = interaction, shape = shape,
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.White),
        border = if (enabled) BorderStroke(1.dp, Color.White.copy(alpha = .85f)) else null,
        content = content)
}

@Composable
internal fun FinalPremiumOutlinedButton(onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(50)
    val decorated = if (enabled) modifier.finalPremiumPress(interaction)
        .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFFCE9F1))), shape) else modifier
    OutlinedButton(onClick = finalPremiumFeedback(onClick), modifier = decorated,
        enabled = enabled, interactionSource = interaction, shape = shape,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = AppColors.PrimaryDeep),
        contentPadding = contentPadding,
        border = if (enabled) BorderStroke(1.dp, Color(0xFFD8A0B7)) else BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = .12f)),
        content = content)
}

/** Small local actions retain their original content padding and enabled state. */
@Composable
internal fun FinalPremiumTextButton(onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    TextButton(onClick = finalPremiumFeedback(onClick), modifier = modifier.finalPremiumPress(interaction),
        enabled = enabled, interactionSource = interaction, content = content)
}
