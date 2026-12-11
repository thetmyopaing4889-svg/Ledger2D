package com.myanmar.ledger2d.feature.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.myanmar.ledger2d.core.design.AppColors

private val cherryRubyStops = listOf(Color(0xFFF44982), Color(0xFFBC0C50), Color(0xFF820A38))
private val cherryPearlStops = listOf(Color(0xFFFFFAFD), Color(0xFFF3DCE5), Color(0xFFDAB0C1))
private val cherryDisabledStops = listOf(Color(0xFFE9E1E5), Color(0xFFDAD1D6), Color(0xFFCAC0C7))

/** Shared action surface. Legacy Material style arguments are accepted for source compatibility,
 * but the Cherry 3D treatment is deliberately authoritative across screens.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun Cherry3DActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    secondary: Boolean = false,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    minHeight: Dp = 54.dp,
    shape: Shape? = null,
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val buttonShape = RoundedCornerShape(50)
    val stops = when {
        !enabled -> cherryDisabledStops
        secondary -> cherryPearlStops
        else -> cherryRubyStops
    }
    val rim = when {
        !enabled -> Color(0xFFCEC0C7)
        secondary -> Color(0xFFD2A1B6)
        else -> Color(0xFFD15A85)
    }
    val lift = if (!enabled) 0.dp else if (pressed) 1.dp else 4.dp
    Button(
        onClick = finalPremiumFeedback(onClick),
        enabled = enabled,
        modifier = modifier.heightIn(min = minHeight)
            .finalPremiumPress(interaction)
            .shadow(lift, buttonShape, ambientColor = Color(0x30880E4F),
                spotColor = Color(0x40880E4F))
            .clip(buttonShape)
            .background(Brush.verticalGradient(stops)),
        interactionSource = interaction,
        shape = buttonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            contentColor = if (secondary) AppColors.PrimaryDeep else Color.White,
            disabledContentColor = Color(0xFF756870),
        ),
        border = BorderStroke(1.dp, rim),
        elevation = null,
        contentPadding = contentPadding,
    ) {
        ProvideTextStyle(MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) {
            content()
        }
    }
}

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun Cherry3DSecondaryActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    minHeight: Dp = 54.dp,
    shape: Shape? = null,
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) = Cherry3DActionButton(
    onClick = onClick, modifier = modifier, enabled = enabled, secondary = true,
    contentPadding = contentPadding, minHeight = minHeight, interactionSource = interactionSource,
    content = content,
)

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun Cherry3DCompactPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
    shape: Shape? = null,
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) = Cherry3DActionButton(
    onClick = onClick, modifier = modifier, enabled = enabled, minHeight = 40.dp,
    contentPadding = contentPadding, interactionSource = interactionSource, content = content,
)

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun Cherry3DCompactSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
    shape: Shape? = null,
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) = Cherry3DActionButton(
    onClick = onClick, modifier = modifier, enabled = enabled, secondary = true,
    minHeight = 40.dp, contentPadding = contentPadding,
    interactionSource = interactionSource, content = content,
)

/** Compact, raised selector used in place of Material FilterChip. */
@Composable
internal fun Cherry3DSelectionChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(14.dp)
    val stops = when {
        !enabled -> cherryDisabledStops
        selected -> cherryRubyStops
        else -> cherryPearlStops
    }
    val ink = if (selected && enabled) Color.White else AppColors.PrimaryDeep
    Row(
        modifier = modifier.heightIn(min = 40.dp)
            .finalPremiumPress(interaction)
            .shadow(if (enabled) 2.dp else 0.dp, shape,
                ambientColor = Color(0x22880E4F), spotColor = Color(0x33880E4F))
            .clip(shape)
            .background(Brush.verticalGradient(stops))
            .border(1.dp, if (selected && enabled) Color(0xFFD15A85) else Color(0xFFD2A1B6), shape)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 5.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
    ) {
        if (leadingIcon != null) CompositionLocalProvider(LocalContentColor provides ink) { leadingIcon() }
        CompositionLocalProvider(LocalContentColor provides ink) {
            ProvideTextStyle(MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)) {
                label()
            }
        }
        if (trailingIcon != null) CompositionLocalProvider(LocalContentColor provides ink) { trailingIcon() }
    }
}

/** Small round 3D icon action. Use for toolbar/edit actions; preserve Home's approved header. */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun Cherry3DIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: IconButtonColors? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit,
) {
    val interaction = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = CircleShape
    val stops = if (enabled) cherryPearlStops else cherryDisabledStops
    Box(
        modifier = modifier.defaultMinSize(minWidth = 40.dp, minHeight = 40.dp)
            .finalPremiumPress(interaction)
            .shadow(if (!enabled) 0.dp else if (pressed) 1.dp else 3.dp, shape,
                ambientColor = Color(0x22880E4F), spotColor = Color(0x33880E4F))
            .clip(shape)
            .background(Brush.verticalGradient(stops))
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = finalPremiumFeedback(onClick),
            ),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides if (enabled) AppColors.PrimaryDeep else Color(0xFF756870)) {
            content()
        }
    }
}
