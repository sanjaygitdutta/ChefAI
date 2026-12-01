package com.chefai.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chefai.app.data.model.ChefPersona
import com.chefai.app.data.model.CookingSkill
import com.chefai.app.data.model.DietaryTag
import com.chefai.app.data.model.KitchenAppliance
import com.chefai.app.ui.theme.ChefPalette

private val COMMON_ALLERGIES = listOf("Peanut", "Dairy", "Gluten", "Egg", "Soy", "Fish", "Shellfish")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    onComplete: (
        dietaryTags: Set<String>,
        allergies: Set<String>,
        skillLevel: CookingSkill,
        defaultServings: Int,
        appliances: Set<String>,
        persona: ChefPersona
    ) -> Unit
) {
    var selectedDietary by remember { mutableStateOf(emptySet<String>()) }
    var selectedAllergies by remember { mutableStateOf(emptySet<String>()) }
    var selectedAppliances by remember {
        mutableStateOf(setOf("stovetop", "oven", "microwave", "no-cook"))
    }
    var selectedSkill by remember { mutableStateOf(CookingSkill.BEGINNER) }
    var defaultServings by remember { mutableIntStateOf(2) }
    var selectedPersona by remember { mutableStateOf(ChefPersona.WARM) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ChefPalette.RoastSurface, ChefPalette.EspressoBg)
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Spacer(Modifier.height(12.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(ChefPalette.WarmCard),
                contentAlignment = Alignment.Center
            ) {
                Text("👩‍🍳", fontSize = 44.sp)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Welcome to Chef AI",
                style = MaterialTheme.typography.displaySmall,
                color = ChefPalette.GoldLight,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "100% offline kitchen companion. Your ingredients and voice never leave your phone.",
                style = MaterialTheme.typography.bodyMedium,
                color = ChefPalette.MutedSand,
                textAlign = TextAlign.Center
            )
        }

        SectionCard("Dietary Style (Optional)") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DietaryTag.entries.forEach { tag ->
                    val active = tag.id in selectedDietary
                    FilterChip(
                        selected = active,
                        onClick = {
                            selectedDietary = if (active) selectedDietary - tag.id else selectedDietary + tag.id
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

        SectionCard("Allergies to Avoid Strictly") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                COMMON_ALLERGIES.forEach { allergen ->
                    val key = allergen.lowercase()
                    val active = key in selectedAllergies
                    FilterChip(
                        selected = active,
                        onClick = {
                            selectedAllergies = if (active) selectedAllergies - key else selectedAllergies + key
                        },
                        label = { Text(allergen) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChefPalette.FieryRed,
                            selectedLabelColor = ChefPalette.Cream
                        )
                    )
                }
            }
        }

        SectionCard("Kitchen Gear & Servings") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                KitchenAppliance.entries.forEach { app ->
                    val active = app.id in selectedAppliances
                    FilterChip(
                        selected = active,
                        onClick = {
                            selectedAppliances = if (active) selectedAppliances - app.id else selectedAppliances + app.id
                        },
                        label = { Text(app.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChefPalette.Amber,
                            selectedLabelColor = ChefPalette.EspressoBg
                        )
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Default servings", style = MaterialTheme.typography.titleMedium, color = ChefPalette.Cream)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 4, 6).forEach { count ->
                        FilterChip(
                            selected = defaultServings == count,
                            onClick = { defaultServings = count },
                            label = { Text("$count") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChefPalette.Gold,
                                selectedLabelColor = ChefPalette.EspressoBg
                            )
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CookingSkill.entries.forEach { skill ->
                    FilterChip(
                        selected = selectedSkill == skill,
                        onClick = { selectedSkill = skill },
                        label = { Text(skill.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChefPalette.Gold,
                            selectedLabelColor = ChefPalette.EspressoBg
                        )
                    )
                }
            }
        }

        SectionCard("Choose Chef Aika's Vibe") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChefPersona.entries.forEach { persona ->
                    val active = selectedPersona == persona
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedPersona = persona },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (active) ChefPalette.WarmCardElevated else ChefPalette.RoastSurface
                        ),
                        border = BorderStroke(
                            width = if (active) 1.5.dp else 1.dp,
                            color = if (active) {
                                if (persona == ChefPersona.RAMSAY_PLAYFUL) ChefPalette.FieryRed else ChefPalette.Gold
                            } else ChefPalette.WarmBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(persona.emoji, fontSize = 26.sp)
                            Column {
                                Text(
                                    persona.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ChefPalette.GoldLight
                                )
                                Text(
                                    persona.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ChefPalette.MutedSand
                                )
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "Safety note: Recipes and food detections run locally on your device for guidance. Always verify allergens and safe cooking temperatures.",
            style = MaterialTheme.typography.bodyMedium,
            color = ChefPalette.MutedSand,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                onComplete(
                    selectedDietary,
                    selectedAllergies,
                    selectedSkill,
                    defaultServings,
                    selectedAppliances,
                    selectedPersona
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ChefPalette.Gold,
                contentColor = ChefPalette.EspressoBg
            )
        ) {
            Text(
                text = "Start Cooking Offline",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SectionCard(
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
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = ChefPalette.GoldLight
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}
