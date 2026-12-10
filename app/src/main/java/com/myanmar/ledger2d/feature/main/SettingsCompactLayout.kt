package com.myanmar.ledger2d.feature.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
    val feedback = finalPremiumFeedback(onClick)
    Row(modifier.heightIn(min = 48.dp).finalPremiumPress(interaction)
        .background(if (selected) Color(0xFFF5D6E2) else Color(0xFFFFF9FC), shape)
        .border(1.dp, if (selected) AppColors.PrimaryDeep else Color.White, shape)
        .selectable(selected = selected, onClick = feedback, role = Role.RadioButton,
            interactionSource = interaction, indication = null)
        .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RadioButton(selected = selected, onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = AppColors.PrimaryDeep))
        Text(label, color = AppColors.Ink, style = MaterialTheme.typography.bodyMedium)
    }
}
