package com.myanmar.ledger2d.feature.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.myanmar.ledger2d.core.design.AppColors

/** Shared presentation only. Callers continue to own enabled, saving and action state. */
@Composable
internal fun Cherry3DActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    secondary: Boolean = false,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    minHeight: Dp = 54.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(50)
    val stops = when {
        !enabled -> listOf(Color(0xFFE9E1E5), Color(0xFFDAD1D6), Color(0xFFCAC0C7))
        secondary -> listOf(Color(0xFFFFFAFD), Color(0xFFF3DCE5), Color(0xFFDAB0C1))
        else -> listOf(Color(0xFFF44982), Color(0xFFBC0C50), Color(0xFF820A38))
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
            .shadow(lift, shape, ambientColor = Color(0x30880E4F),
                spotColor = Color(0x40880E4F))
            .clip(shape)
            .background(Brush.verticalGradient(stops)),
        interactionSource = interaction,
        shape = shape,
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
