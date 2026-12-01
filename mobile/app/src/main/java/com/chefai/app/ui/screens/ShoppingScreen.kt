package com.chefai.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chefai.app.data.local.ShoppingItemEntity
import com.chefai.app.ui.theme.ChefPalette

@Composable
fun ShoppingScreen(
    items: List<ShoppingItemEntity>,
    onAddItem: (String) -> Unit,
    onToggleItem: (Long) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onMoveCheckedToPantry: () -> Unit,
    onClearChecked: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    val checkedCount = items.count { it.isChecked }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ChefPalette.EspressoBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "Shopping List",
                style = MaterialTheme.typography.headlineSmall,
                color = ChefPalette.GoldLight
            )
            Text(
                "Check off groceries at the store, then move them straight into your fridge",
                style = MaterialTheme.typography.bodyMedium,
                color = ChefPalette.MutedSand
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Add grocery item...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (draft.isNotBlank()) {
                            onAddItem(draft)
                            draft = ""
                        }
                    }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ChefPalette.Gold,
                        unfocusedBorderColor = ChefPalette.WarmBorder
                    )
                )
                Button(
                    onClick = {
                        if (draft.isNotBlank()) {
                            onAddItem(draft)
                            draft = ""
                        }
                    },
                    modifier = Modifier.height(54.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChefPalette.Gold,
                        contentColor = ChefPalette.EspressoBg
                    )
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add grocery")
                }
            }
        }

        if (checkedCount > 0) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onMoveCheckedToPantry,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChefPalette.SageGreen,
                            contentColor = ChefPalette.EspressoBg
                        )
                    ) {
                        Icon(Icons.Default.Kitchen, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Move $checkedCount to Fridge", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onClearChecked,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ChefPalette.WarmBorder)
                    ) {
                        Text("Clear", color = ChefPalette.MutedSand)
                    }
                }
            }
        }

        if (items.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("🛒", fontSize = 36.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("Your shopping list is empty", color = ChefPalette.Cream, style = MaterialTheme.typography.titleMedium)
                        Text("Add missing items from any recipe or type above", color = ChefPalette.MutedSand, fontSize = 13.sp)
                    }
                }
            }
        } else {
            items(items, key = { it.id }) { entry ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
                    border = BorderStroke(1.dp, ChefPalette.WarmBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = entry.isChecked,
                            onCheckedChange = { onToggleItem(entry.id) },
                            colors = CheckboxDefaults.colors(
                                checkedColor = ChefPalette.SageGreen,
                                checkmarkColor = ChefPalette.EspressoBg
                            )
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (entry.isChecked) ChefPalette.MutedSand else ChefPalette.Cream,
                                textDecoration = if (entry.isChecked) TextDecoration.LineThrough else TextDecoration.None
                            )
                            entry.recipeSource?.let { src ->
                                Text("For $src", fontSize = 11.sp, color = ChefPalette.Gold)
                            }
                        }
                        IconButton(onClick = { onDeleteItem(entry.id) }) {
                            Icon(Icons.Default.Close, contentDescription = "Remove", tint = ChefPalette.MutedSand)
                        }
                    }
                }
            }
        }
    }
}
