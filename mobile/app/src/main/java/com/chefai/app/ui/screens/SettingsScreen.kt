package com.chefai.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chefai.app.BuildConfig
import com.chefai.app.data.model.ChefPersona
import com.chefai.app.data.model.DietaryTag
import com.chefai.app.data.model.KitchenAppliance
import com.chefai.app.data.model.UserPreferences
import com.chefai.app.domain.engine.DeviceHardwareInspector
import com.chefai.app.ui.theme.ChefPalette

private val ALLERGY_OPTIONS = listOf("peanut", "dairy", "gluten", "egg", "soy", "fish", "shellfish")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    onBack: () -> Unit,
    onPersonaChange: (ChefPersona) -> Unit,
    onDietaryChange: (Set<String>) -> Unit,
    onAllergiesChange: (Set<String>) -> Unit,
    onAppliancesChange: (Set<String>) -> Unit,
    onAutoReadChange: (Boolean) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onNutritionGoalsChange: (calorieGoal: Int, proteinGoal: Int) -> Unit = { _, _ -> },
    onDailyReminderChange: (enabled: Boolean, hour: Int) -> Unit = { _, _ -> },
    onReplayWelcome: () -> Unit = {}
) {
    val context = LocalContext.current
    val (deviceTier, totalRamGb) = remember { DeviceHardwareInspector.detectTier(context) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ChefPalette.EspressoBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ChefPalette.Cream)
                }
                Text("Kitchen & AI Settings", style = MaterialTheme.typography.headlineSmall, color = ChefPalette.GoldLight)
            }
        }

        // On-Device AI Status Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCardElevated),
                border = BorderStroke(1.dp, ChefPalette.SageGreen)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("On-Device AI Hardware", style = MaterialTheme.typography.titleMedium, color = ChefPalette.SageGreen)
                    Text(deviceTier.title, fontWeight = FontWeight.Bold, color = ChefPalette.GoldLight)
                    Text("Detected Device RAM: ~${totalRamGb} GB", fontSize = 12.sp, color = ChefPalette.Cream)
                    Text(deviceTier.summary, style = MaterialTheme.typography.bodyMedium, color = ChefPalette.MutedSand)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Zero cloud APIs • Zero subscriptions required • Works in Airplane Mode",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ChefPalette.SageGreen
                    )
                }
            }
        }

        // Chef Aika Persona
        item {
            SettingsCard("Chef Aika Personality") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChefPersona.entries.forEach { persona ->
                        val active = preferences.persona == persona
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPersonaChange(persona) },
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (active) ChefPalette.WarmCardElevated else ChefPalette.RoastSurface
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (active) ChefPalette.Gold else ChefPalette.WarmBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(persona.emoji, fontSize = 22.sp)
                                Column {
                                    Text(persona.label, color = ChefPalette.GoldLight, fontWeight = FontWeight.SemiBold)
                                    Text(persona.subtitle, color = ChefPalette.MutedSand, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Daily Nutrition Goals
        item {
            SettingsCard("Daily Nutrition Goals") {
                Text(
                    "Daily Calories: ${preferences.dailyCalorieGoal} kcal",
                    color = ChefPalette.Cream,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp
                )
                Slider(
                    value = preferences.dailyCalorieGoal.toFloat(),
                    onValueChange = { value ->
                        val rounded = (value.toInt() / 50) * 50
                        onNutritionGoalsChange(rounded, preferences.dailyProteinGoal)
                    },
                    valueRange = 1200f..3500f,
                    colors = SliderDefaults.colors(
                        thumbColor = ChefPalette.Gold,
                        activeTrackColor = ChefPalette.Gold
                    )
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Daily Protein Target: ${preferences.dailyProteinGoal}g",
                    color = ChefPalette.Cream,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp
                )
                Slider(
                    value = preferences.dailyProteinGoal.toFloat(),
                    onValueChange = { value ->
                        val rounded = (value.toInt() / 5) * 5
                        onNutritionGoalsChange(preferences.dailyCalorieGoal, rounded)
                    },
                    valueRange = 50f..220f,
                    colors = SliderDefaults.colors(
                        thumbColor = ChefPalette.SageGreen,
                        activeTrackColor = ChefPalette.SageGreen
                    )
                )
            }
        }

        // Optional Offline Daily Kitchen Reminder
        item {
            SettingsCard("Daily Kitchen Reminder (Offline)") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Daily stock check & diet pick",
                            color = ChefPalette.Cream,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            "100% local Android reminder — zero servers or spam",
                            color = ChefPalette.MutedSand,
                            fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = preferences.dailyReminderEnabled,
                        onCheckedChange = { enabled ->
                            onDailyReminderChange(enabled, preferences.dailyReminderHour)
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = ChefPalette.Gold)
                    )
                }

                if (preferences.dailyReminderEnabled) {
                    Spacer(Modifier.height(10.dp))
                    Text("Preferred reminder time:", fontSize = 12.sp, color = ChefPalette.MutedSand)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(8 to "8:00 AM", 13 to "1:00 PM", 19 to "7:00 PM").forEach { (hour, label) ->
                            FilterChip(
                                selected = preferences.dailyReminderHour == hour,
                                onClick = { onDailyReminderChange(true, hour) },
                                label = { Text(label, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ChefPalette.Gold,
                                    selectedLabelColor = ChefPalette.EspressoBg
                                )
                            )
                        }
                    }
                }
            }
        }

        // Voice Controls
        item {
            SettingsCard("Hands-Free Voice") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-read steps aloud", color = ChefPalette.Cream, fontWeight = FontWeight.Medium)
                        Text("Uses free Android Text-to-Speech", color = ChefPalette.MutedSand, fontSize = 12.sp)
                    }
                    Switch(
                        checked = preferences.autoReadSteps,
                        onCheckedChange = onAutoReadChange,
                        colors = SwitchDefaults.colors(checkedTrackColor = ChefPalette.Gold)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Voice speed: ${String.format("%.1f", preferences.ttsSpeechRate)}×",
                    color = ChefPalette.Cream,
                    fontSize = 13.sp
                )
                Slider(
                    value = preferences.ttsSpeechRate,
                    onValueChange = onSpeechRateChange,
                    valueRange = 0.7f..1.4f,
                    colors = SliderDefaults.colors(
                        thumbColor = ChefPalette.Gold,
                        activeTrackColor = ChefPalette.Gold
                    )
                )
            }
        }

        // Dietary & Allergies
        item {
            SettingsCard("Dietary Preferences") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DietaryTag.entries.forEach { tag ->
                        val active = tag.id in preferences.dietaryTags
                        FilterChip(
                            selected = active,
                            onClick = {
                                val updated = if (active) preferences.dietaryTags - tag.id else preferences.dietaryTags + tag.id
                                onDietaryChange(updated)
                            },
                            label = { Text(tag.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChefPalette.Gold,
                                selectedLabelColor = ChefPalette.EspressoBg
                            )
                        )
                    }
                }
            }
        }

        item {
            SettingsCard("Allergy Blocklist") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ALLERGY_OPTIONS.forEach { allergy ->
                        val active = allergy in preferences.allergies
                        FilterChip(
                            selected = active,
                            onClick = {
                                val updated = if (active) preferences.allergies - allergy else preferences.allergies + allergy
                                onAllergiesChange(updated)
                            },
                            label = { Text(allergy.replaceFirstChar { it.uppercase() }) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChefPalette.FieryRed,
                                selectedLabelColor = ChefPalette.Cream
                            )
                        )
                    }
                }
            }
        }

        item {
            SettingsCard("Available Appliances") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    KitchenAppliance.entries.forEach { app ->
                        val active = app.id in preferences.appliances
                        FilterChip(
                            selected = active,
                            onClick = {
                                val updated = if (active) preferences.appliances - app.id else preferences.appliances + app.id
                                onAppliancesChange(updated)
                            },
                            label = { Text(app.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChefPalette.Amber,
                                selectedLabelColor = ChefPalette.EspressoBg
                            )
                        )
                    }
                }
            }
        }

        // Privacy & Disclaimer (Play Store Trust Card)
        item {
            SettingsCard("Privacy & Food Safety") {
                Text(
                    "Chef Aika (${BuildConfig.VERSION_NAME}) requests no internet permission and stores all pantry, meal log, recipe, and shopping data strictly on your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChefPalette.Cream
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Always double-check ingredient labels for severe allergens and verify safe internal cooking temperatures.",
                    fontSize = 12.sp,
                    color = ChefPalette.MutedSand
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onReplayWelcome,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ChefPalette.Gold)
                ) {
                    Text("Replay Welcome & Setup Tour", color = ChefPalette.GoldLight, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // QuantumRho Publisher & Organic Share / Rate Card
        item {
            SettingsCard("About QuantumRho") {
                Text(
                    "Built by QuantumRho — Offline-First AI Engineering",
                    color = ChefPalette.Cream,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Website: quantumrho.com  •  Support: contact@quantumrho.com",
                    fontSize = 12.sp,
                    color = ChefPalette.MutedSand
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val marketIntent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("market://details?id=com.chefai.app")
                            )
                            val webIntent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://play.google.com/store/apps/details?id=com.chefai.app")
                            )
                            runCatching { context.startActivity(marketIntent) }
                                .onFailure { runCatching { context.startActivity(webIntent) } }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ChefPalette.Gold)
                    ) {
                        Text("Rate on Play", color = ChefPalette.GoldLight, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Chef Aika — Offline Fridge Recipes AI")
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Turn what's in your fridge into delicious meals 100% offline with Chef Aika (412 recipes, 2,000+ Dish AI, zero ads) by QuantumRho:\nhttps://play.google.com/store/apps/details?id=com.chefai.app"
                                )
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(shareIntent, "Share Chef Aika"))
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ChefPalette.SageGreen)
                    ) {
                        Text("Share App", color = ChefPalette.SageGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.quantumrho.com/"))
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ChefPalette.WarmBorder)
                ) {
                    Text("Visit quantumrho.com", color = ChefPalette.Cream, fontSize = 12.5.sp)
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
        border = BorderStroke(1.dp, ChefPalette.WarmBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = ChefPalette.GoldLight)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}
