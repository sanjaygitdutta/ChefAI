package com.chefai.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chefai.app.data.local.PantryItemEntity
import com.chefai.app.data.model.IngredientCategory
import com.chefai.app.data.model.StockStatus
import com.chefai.app.ui.theme.ChefPalette

/**
 * Ultra-fast 1-click grocery check-in dialog used right after cooking a dish
 * or during the daily kitchen status check.
 * Each item defaults to its current stock level so users only tap items that got LOW or OUT.
 */
@Composable
fun GroceryCheckInDialog(
    title: String,
    subtitle: String,
    items: List<PantryItemEntity>,
    confirmLabel: String = "Save Stock Updates",
    dismissLabel: String = "Skip",
    onDismiss: () -> Unit,
    onConfirm: (updates: Map<PantryItemEntity, StockStatus>, addLowToShopping: Boolean) -> Unit
) {
    val selections = remember(items) {
        mutableStateMapOf<Long, StockStatus>().apply {
            items.forEach { item ->
                put(item.id, StockStatus.fromDb(item.stockLevel))
            }
        }
    }
    var addLowToShopping by remember { mutableStateOf(true) }

    val lowCount = selections.values.count { it == StockStatus.LOW }
    val outCount = selections.values.count { it == StockStatus.OUT }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ChefPalette.WarmCardElevated,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = ChefPalette.GoldLight
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ChefPalette.MutedSand
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 310.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items.forEach { item ->
                        val cat = IngredientCategory.fromString(item.category)
                        val selected = selections[item.id] ?: StockStatus.PLENTY

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ChefPalette.RoastSurface)
                                .border(
                                    1.dp,
                                    when (selected) {
                                        StockStatus.OUT -> ChefPalette.FieryRed.copy(alpha = 0.65f)
                                        StockStatus.LOW -> ChefPalette.Amber.copy(alpha = 0.65f)
                                        StockStatus.PLENTY -> ChefPalette.SubtleBorder
                                    },
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(cat.emoji, fontSize = 15.sp)
                                Text(
                                    text = item.name,
                                    color = ChefPalette.Cream,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StockChoicePill(
                                    label = "Plenty",
                                    selected = selected == StockStatus.PLENTY,
                                    accent = ChefPalette.SageGreen,
                                    onClick = { selections[item.id] = StockStatus.PLENTY },
                                    modifier = Modifier.weight(1f)
                                )
                                StockChoicePill(
                                    label = "Low",
                                    selected = selected == StockStatus.LOW,
                                    accent = ChefPalette.Amber,
                                    onClick = { selections[item.id] = StockStatus.LOW },
                                    modifier = Modifier.weight(1f)
                                )
                                StockChoicePill(
                                    label = "Out",
                                    selected = selected == StockStatus.OUT,
                                    accent = ChefPalette.FieryRed,
                                    onClick = { selections[item.id] = StockStatus.OUT },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Auto-add low items toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ChefPalette.WarmCard)
                        .clickable { addLowToShopping = !addLowToShopping }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = addLowToShopping,
                        onCheckedChange = { addLowToShopping = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = ChefPalette.Gold,
                            checkmarkColor = ChefPalette.EspressoBg
                        )
                    )
                    Text(
                        text = "Also add 'Low' items to Shopping List ('Out' always adds)",
                        fontSize = 11.5.sp,
                        color = ChefPalette.Cream
                    )
                }

                if (lowCount > 0 || outCount > 0) {
                    val toBuy = outCount + if (addLowToShopping) lowCount else 0
                    Text(
                        text = buildString {
                            if (lowCount > 0) append("$lowCount running low")
                            if (lowCount > 0 && outCount > 0) append(" • ")
                            if (outCount > 0) append("$outCount used up")
                            if (toBuy > 0) append(" → $toBuy to Shopping List")
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ChefPalette.GoldLight
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val result = items.associateWith { selections[it.id] ?: StockStatus.PLENTY }
                    onConfirm(result, addLowToShopping)
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ChefPalette.Gold,
                    contentColor = ChefPalette.EspressoBg
                )
            ) {
                Text(confirmLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(dismissLabel, color = ChefPalette.MutedSand)
            }
        }
    )
}

@Composable
private fun StockChoicePill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) accent else ChefPalette.WarmBorder,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) ChefPalette.EspressoBg else ChefPalette.MutedSand
        )
    }
}
