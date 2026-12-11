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
private val cherryPearlStops = listOf(Color(0xFFF8E4ED), Color(0xFFF0D6E1), Color(0xFFDBB1C3))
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
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
    minHeight: Dp = 48.dp,
    shape: Shape? = null,
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val buttonShape = shape ?: RoundedCornerShape(50)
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
    val lift = if (!enabled) 0.dp else if (pressed) 1.dp else 3.dp
    // Reserve the touch target outside the single painted surface.
    // Do not paint behind Material Button's internal minimum-touch inset.
    Row(
        modifier = modifier.minimumInteractiveComponentSize()
            .heightIn(min = minHeight)
            .finalPremiumPress(interaction)
            .shadow(lift, buttonShape, ambientColor = Color(0x22880E4F),
                spotColor = Color(0x33880E4F))
            .clip(buttonShape)
            .background(Brush.verticalGradient(stops))
            .border(0.5.dp, rim.copy(alpha = .55f), buttonShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = finalPremiumFeedback(onClick),
            )
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val ink = when {
            !enabled -> Color(0xFF756870)
            secondary -> AppColors.PrimaryDeep
            else -> Color.White
        }
        val typography = if (minHeight <= 38.dp) MaterialTheme.typography.bodySmall
            else MaterialTheme.typography.labelLarge
        CompositionLocalProvider(LocalContentColor provides ink) {
            ProvideTextStyle(typography.copy(fontWeight = FontWeight.SemiBold)) {
                content()
            }
        }
    }
}

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun Cherry3DSecondaryActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
    minHeight: Dp = 48.dp,
    shape: Shape? = null,
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) = Cherry3DActionButton(
    onClick = onClick, modifier = modifier, enabled = enabled, secondary = true,
    contentPadding = contentPadding, minHeight = minHeight, shape = shape, interactionSource = interactionSource,
    content = content,
)

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun Cherry3DCompactPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 3.dp),
    shape: Shape? = null,
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) = Cherry3DActionButton(
    onClick = onClick, modifier = modifier, enabled = enabled, minHeight = 36.dp,
    contentPadding = contentPadding, shape = shape, interactionSource = interactionSource, content = content,
)

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun Cherry3DCompactSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 3.dp),
    shape: Shape? = null,
    colors: ButtonColors? = null,
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) = Cherry3DActionButton(
    onClick = onClick, modifier = modifier, enabled = enabled, secondary = true,
    minHeight = 36.dp, contentPadding = contentPadding, shape = shape,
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
        modifier = modifier.minimumInteractiveComponentSize().heightIn(min = 36.dp)
            .finalPremiumPress(interaction)
            .shadow(if (enabled) 2.dp else 0.dp, shape,
                ambientColor = Color(0x22880E4F), spotColor = Color(0x33880E4F))
            .clip(shape)
            .background(Brush.verticalGradient(stops))
            .border(0.5.dp, (if (selected && enabled) Color(0xFFD15A85) else Color(0xFFD2A1B6)).copy(alpha = .55f), shape)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 5.dp, vertical = 4.dp),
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
        modifier = modifier.minimumInteractiveComponentSize().defaultMinSize(minWidth = 36.dp, minHeight = 36.dp)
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
