package com.myanmar.ledger2d.feature.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.myanmar.ledger2d.core.design.AppColors

/** Settings-only layout. Original owners retain all state and actions.
 * Narrow or high-font devices stack controls and scroll naturally.
 */
internal fun settingsPairSideBySide(widthDp: Float, fontScale: Float): Boolean =
    widthDp >= 300f && fontScale <= 1.2f

@Composable
internal fun SettingsActionPair(
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    radioGroup: Boolean = false,
) {
    BoxWithConstraints((if (radioGroup) modifier.selectableGroup() else modifier).fillMaxWidth()) {
        if (settingsPairSideBySide(maxWidth.value, LocalDensity.current.fontScale)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                first(Modifier.weight(1f))
                second(Modifier.weight(1f))
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                first(Modifier.fillMaxWidth())
                second(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
internal fun SettingsLanguageChoice(label: String, selected: Boolean, modifier: Modifier = Modifier,
    onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(14.dp)
    val gradient = if (selected) listOf(Color(0xFFE45A87), Color(0xFFC42A60), Color(0xFF98123F)) else listOf(Color(0xFFF8E4ED), Color(0xFFF0D6E1), Color(0xFFE5BFD0))
    val ink = if (selected) Color.White else AppColors.PrimaryDeep
    Row(modifier.heightIn(min = 48.dp).finalPremiumPress(interaction)
        .shadow(2.dp, shape, ambientColor = Color(0x22880E4F), spotColor = Color(0x33880E4F))
        .clip(shape)
        .background(Brush.verticalGradient(gradient))
        .border(0.5.dp, (if (selected) Color(0xFFD15A85) else Color(0xFFD2A1B6)).copy(alpha = .55f), shape)
        .selectable(selected = selected, onClick = finalPremiumFeedback(onClick), role = Role.RadioButton,
            interactionSource = interaction, indication = null)
        .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RadioButton(selected = selected, onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = if (selected) Color.White else AppColors.PrimaryDeep,
                unselectedColor = AppColors.PrimaryDeep))
        Text(label, color = ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
