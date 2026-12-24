package com.chefai.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chefai.app.data.local.PantryItemEntity
import com.chefai.app.data.model.IngredientCategory
import com.chefai.app.data.model.StockStatus
import com.chefai.app.domain.engine.IngredientNormalizer
import com.chefai.app.ui.theme.ChefPalette
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FridgeScreen(
    pantryItems: List<PantryItemEntity>,
    onAddItem: (name: String, expiryEpochDay: Long?) -> Unit,
    onRemoveItem: (Long) -> Unit,
    onToggleStockLevel: (PantryItemEntity) -> Unit = {},
    onClearAll: () -> Unit,
    onOpenScanner: () -> Unit,
    onGenerateCustomRecipe: () -> Unit,
    onBrowseMatches: () -> Unit
) {
    var manualInput by remember { mutableStateOf("") }
    var selectedExpiryDays by remember { mutableStateOf<Int?>(null) }
    var showQuickPicker by remember { mutableStateOf(pantryItems.isEmpty()) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val todayEpoch = remember { LocalDate.now().toEpochDay() }
    val normalizedExisting = remember(pantryItems) {
        pantryItems.map { it.normalizedName }.toSet()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ChefPalette.EspressoBg)
            .imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Scanner + Custom Recipe Actions
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
                border = BorderStroke(1.dp, ChefPalette.WarmBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Your Offline Fridge",
                                style = MaterialTheme.typography.headlineSmall,
                                color = ChefPalette.GoldLight
                            )
                            Text(
                                text = "${pantryItems.size} ingredients tracked on-device",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ChefPalette.MutedSand
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(ChefPalette.RoastSurface)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("100% Offline", fontSize = 11.sp, color = ChefPalette.SageGreen, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onOpenScanner,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChefPalette.Gold,
                                contentColor = ChefPalette.EspressoBg
                            )
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Scan Fridge", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onGenerateCustomRecipe,
                            enabled = pantryItems.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ChefPalette.Amber)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp), tint = ChefPalette.GoldLight)
                            Spacer(Modifier.width(6.dp))
                            Text("Craft Recipe", color = ChefPalette.GoldLight, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (pantryItems.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        TextButton(
                            onClick = onBrowseMatches,
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("See matched recipes →", color = ChefPalette.Gold)
                        }
                    }
                }
            }
        }

        // Manual Add + Expiry Quick Chips
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = ChefPalette.RoastSurface),
                border = BorderStroke(1.dp, ChefPalette.WarmBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = manualInput,
                            onValueChange = { manualInput = it },
                            placeholder = { Text("Add ingredient (e.g. eggs, paneer, spinach)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                if (manualInput.isNotBlank()) {
                                    val exp = selectedExpiryDays?.let { todayEpoch + it }
                                    onAddItem(manualInput, exp)
                                    manualInput = ""
                                    selectedExpiryDays = null
                                }
                            }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ChefPalette.Gold,
                                unfocusedBorderColor = ChefPalette.WarmBorder
                            )
                        )
                        Button(
                            onClick = {
                                if (manualInput.isNotBlank()) {
                                    val exp = selectedExpiryDays?.let { todayEpoch + it }
                                    onAddItem(manualInput, exp)
                                    manualInput = ""
                                    selectedExpiryDays = null
                                }
                            },
                            modifier = Modifier.height(54.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChefPalette.Gold,
                                contentColor = ChefPalette.EspressoBg
                            )
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add")
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Expires in:", style = MaterialTheme.typography.bodyMedium, color = ChefPalette.MutedSand)
                        listOf(2 to "2d", 5 to "5d", 14 to "2w").forEach { (days, label) ->
                            FilterChip(
                                selected = selectedExpiryDays == days,
                                onClick = {
                                    selectedExpiryDays = if (selectedExpiryDays == days) null else days
                                },
                                label = { Text(label, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ChefPalette.Amber,
                                    selectedLabelColor = ChefPalette.EspressoBg
                                )
                            )
                        }
                    }
                }
            }
        }

        // Quick-Add Pantry Grid
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = ChefPalette.RoastSurface),
                border = BorderStroke(1.dp, ChefPalette.WarmBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showQuickPicker = !showQuickPicker },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Quick Tap Ingredients",
                            style = MaterialTheme.typography.titleMedium,
                            color = ChefPalette.GoldLight
                        )
                        Icon(
                            imageVector = if (showQuickPicker) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Toggle quick picker",
                            tint = ChefPalette.MutedSand
                        )
                    }

                    AnimatedVisibility(visible = showQuickPicker) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IngredientNormalizer.quickAddSuggestions.forEach { (category, suggestions) ->
                                Text(
                                    "${category.emoji} ${category.label}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ChefPalette.MutedSand
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    suggestions.forEach { itemName ->
                                        val norm = IngredientNormalizer.normalize(itemName)
                                        val inFridge = norm in normalizedExisting
                                        FilterChip(
                                            selected = inFridge,
                                            onClick = {
                                                if (!inFridge) {
                                                    onAddItem(itemName, null)
                                                }
                                            },
                                            label = { Text(if (inFridge) "✓ $itemName" else "+ $itemName", fontSize = 12.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = ChefPalette.SageGreen.copy(alpha = 0.25f),
                                                selectedLabelColor = ChefPalette.SageGreen
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Current Pantry Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "In Your Fridge (${pantryItems.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = ChefPalette.Cream
                )
                if (pantryItems.isNotEmpty()) {
                    TextButton(onClick = { showClearConfirm = true }) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp), tint = ChefPalette.FieryRed)
                        Spacer(Modifier.width(4.dp))
                        Text("Clear All", color = ChefPalette.FieryRed, fontSize = 12.sp)
                    }
                }
            }
        }

        if (pantryItems.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Your fridge is empty — tap Quick Ingredients above or scan with your camera!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChefPalette.MutedSand
                    )
                }
            }
        } else {
            items(pantryItems, key = { it.id }, contentType = { "pantry_row" }) { item ->
                val cat = IngredientCategory.fromString(item.category)
                val daysLeft = item.expiryEpochDay?.let { (it - todayEpoch).toInt() }
                val expiringSoon = daysLeft != null && daysLeft <= 3
                val isLow = StockStatus.fromDb(item.stockLevel) == StockStatus.LOW

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
                    border = BorderStroke(
                        1.dp,
                        when {
                            expiringSoon -> ChefPalette.FieryRed
                            isLow -> ChefPalette.Amber
                            else -> ChefPalette.WarmBorder
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(cat.emoji, fontSize = 22.sp)
                            Column {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ChefPalette.Cream
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = cat.label,
                                        fontSize = 12.sp,
                                        color = ChefPalette.Gold
                                    )
                                    if (daysLeft != null) {
                                        val label = when {
                                            daysLeft < 0 -> "Expired"
                                            daysLeft == 0 -> "Use today!"
                                            daysLeft <= 3 -> "Use in ${daysLeft}d"
                                            else -> "${daysLeft}d left"
                                        }
                                        Text(
                                            text = "• $label",
                                            fontSize = 12.sp,
                                            fontWeight = if (expiringSoon) FontWeight.Bold else FontWeight.Normal,
                                            color = if (expiringSoon) ChefPalette.FieryRed else ChefPalette.SageGreen
                                        )
                                    }
                                }
                            }
                        }

                        // 1-tap stock status toggle pill (In Stock <-> Low)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isLow) ChefPalette.Amber.copy(alpha = 0.22f)
                                    else ChefPalette.SageGreen.copy(alpha = 0.16f)
                                )
                                .clickable { onToggleStockLevel(item) }
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (isLow) "Low" else "In Stock",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isLow) ChefPalette.Amber else ChefPalette.SageGreen
                            )
                        }

                        IconButton(onClick = { onRemoveItem(item.id) }) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Remove ${item.name}",
                                tint = ChefPalette.MutedSand
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = ChefPalette.WarmCardElevated,
            title = { Text("Clear your fridge?", color = ChefPalette.GoldLight) },
            text = {
                Text(
                    "This will remove all ${pantryItems.size} tracked ingredients from your offline pantry.",
                    color = ChefPalette.Cream
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearAll()
                    }
                ) {
                    Text("Clear All", color = ChefPalette.FieryRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel", color = ChefPalette.MutedSand)
                }
            }
        )
    }
}
