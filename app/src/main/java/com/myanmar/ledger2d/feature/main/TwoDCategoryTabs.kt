package com.myanmar.ledger2d.feature.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.myanmar.ledger2d.core.design.LedgerTextRole
import com.myanmar.ledger2d.core.design.LedgerTypographyStandard

/**
 * User-approved one-row selection system: 3 options occupy 3 equal cells;
 * 4 occupy 4, 5 occupy 5. Never wrap into a 2x2 grid or show all
 * category detail panes simultaneously. The cells share Cherry's raised
 * ruby/pearl treatment while preserving the approved 64dp frame.
 */
@Composable
internal fun TwoDCategoryTabs(
    options: List<Pair<String, String>>,
    selected: String,
    en: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    require(options.size in 1..5) { "The single-row selector supports up to five categories." }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (options.size >= 5) 4.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (key, label) ->
            val active = key == selected
            val interaction = remember(key) { MutableInteractionSource() }
            val shape = RoundedCornerShape(14.dp)
            val gradient = if (active) {
                listOf(Color(0xFFF44982), Color(0xFFBC0C50), Color(0xFF820A38))
            } else {
                listOf(Color(0xFFF8E4ED), Color(0xFFF0D6E1), Color(0xFFDBB1C3))
            }
            val ink = if (active) Color.White else Color(0xFF820A38)
            Box(
                modifier = Modifier.weight(1f).height(64.dp)
                    .finalPremiumPress(interaction)
                    .shadow(if (active) 3.dp else 2.dp, shape,
                        ambientColor = Color(0x22880E4F), spotColor = Color(0x33880E4F))
                    .clip(shape)
                    .background(Brush.verticalGradient(gradient))
                    .border(0.5.dp, (if (active) Color(0xFFD15A85) else Color(0xFFD2A1B6)).copy(alpha = .55f), shape)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClick = finalPremiumFeedback { onSelect(key) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier.fillMaxWidth()
                        .padding(horizontal = if (options.size >= 5) 1.dp else 3.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    androidx.compose.material3.ProvideTextStyle(
                        androidx.compose.material3.MaterialTheme.typography.labelMedium,
                    ) {
                        androidx.compose.material3.Text(
                            label,
                            style = LedgerTypographyStandard.style(
                                if (options.size >= 5) LedgerTextRole.HELPER else LedgerTextRole.BUTTON,
                                if (en) "en" else "my",
                            ),
                            color = ink,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier.width(if (active) 23.dp else 8.dp).height(3.dp)
                            .background(if (active) Color.White else Color(0xFFBD8DA2),
                                RoundedCornerShape(3.dp)),
                    )
                }
            }
        }
    }
}
