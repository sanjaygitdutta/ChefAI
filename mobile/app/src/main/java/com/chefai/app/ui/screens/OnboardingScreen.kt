package com.chefai.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chefai.app.data.model.ChefPersona
import com.chefai.app.data.model.CookingSkill
import com.chefai.app.data.model.DietaryTag
import com.chefai.app.data.model.KitchenAppliance
import com.chefai.app.ui.components.WelcomeHeroPhotoBanner
import com.chefai.app.ui.theme.ChefAiTheme
import com.chefai.app.ui.theme.ChefPalette

private val COMMON_ALLERGIES = listOf("Peanut", "Dairy", "Gluten", "Egg", "Soy", "Fish", "Shellfish")

fun starterStaplesForProfile(dietaryTags: Set<String>, allergies: Set<String>): List<String> {
    val isVegan = "vegan" in dietaryTags || ("dairy" in allergies && "egg" in allergies)
    val isVeg = "vegetarian" in dietaryTags
    val noDairy = "dairy" in allergies || "dairy-free" in dietaryTags
    val noEgg = "egg" in allergies

    return when {
        isVegan -> listOf("Chickpeas", "Tomato", "Onion", "Garlic", "Spinach", "Rice")
        isVeg && !noDairy -> listOf("Paneer", "Tomato", "Onion", "Garlic", "Spinach", "Yogurt")
        noEgg && !noDairy -> listOf("Paneer", "Tomato", "Onion", "Garlic", "Spinach", "Cheese")
        noDairy && !noEgg -> listOf("Eggs", "Tomato", "Onion", "Garlic", "Spinach", "Rice")
        else -> listOf("Eggs", "Onion", "Tomato", "Garlic", "Cheese", "Spinach")
    }
}

@Composable
fun OnboardingScreen(
    initialDietary: Set<String> = emptySet(),
    initialAllergies: Set<String> = emptySet(),
    initialSkill: CookingSkill = CookingSkill.BEGINNER,
    initialServings: Int = 2,
    initialAppliances: Set<String> = setOf("stovetop", "oven", "microwave", "no-cook"),
    initialPersona: ChefPersona = ChefPersona.WARM,
    defaultPreloadStaples: Boolean = true,
    onComplete: (
        dietaryTags: Set<String>,
        allergies: Set<String>,
        skillLevel: CookingSkill,
        defaultServings: Int,
        appliances: Set<String>,
        persona: ChefPersona,
        starterStaples: List<String>
    ) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var selectedDietary by remember { mutableStateOf(initialDietary) }
    var selectedAllergies by remember { mutableStateOf(initialAllergies) }
    var selectedAppliances by remember { mutableStateOf(initialAppliances) }
    var selectedSkill by remember { mutableStateOf(initialSkill) }
    var defaultServings by remember { mutableIntStateOf(initialServings) }
    var selectedPersona by remember { mutableStateOf(initialPersona) }
    var preloadStaples by remember { mutableStateOf(defaultPreloadStaples) }

    val computedStarters = remember(selectedDietary, selectedAllergies) {
        starterStaplesForProfile(selectedDietary, selectedAllergies)
    }

    fun finishOnboarding() {
        onComplete(
            selectedDietary,
            selectedAllergies,
            selectedSkill,
            defaultServings,
            selectedAppliances,
            selectedPersona,
            if (preloadStaples) computedStarters else emptyList()
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ChefPalette.BackgroundGlow)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar: back button + animated step indicator + skip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (step > 0) {
                    IconButton(
                        onClick = { step -= 1 },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ChefPalette.WarmCard)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = ChefPalette.Cream
                        )
                    }
                } else {
                    Spacer(Modifier.size(40.dp))
                }

                // Animated step progress pills
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(3) { index ->
                        val width by animateDpAsState(
                            targetValue = if (index == step) 28.dp else 8.dp,
                            animationSpec = tween(250),
                            label = "dotWidth"
                        )
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(width)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    when {
                                        index == step -> ChefPalette.Gold
                                        index < step -> ChefPalette.Gold.copy(alpha = 0.55f)
                                        else -> ChefPalette.WarmBorder
                                    }
                                )
                        )
                    }
                }

                TextButton(onClick = { finishOnboarding() }) {
                    Text(
                        text = if (step == 2) "Done" else "Skip",
                        color = ChefPalette.MutedSand,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Animated step body
            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    if (targetState > initialState) {
                        (slideInHorizontally { it / 3 } + fadeIn(tween(260))) togetherWith
                            (slideOutHorizontally { -it / 3 } + fadeOut(tween(200)))
                    } else {
                        (slideInHorizontally { -it / 3 } + fadeIn(tween(260))) togetherWith
                            (slideOutHorizontally { it / 3 } + fadeOut(tween(200)))
                    }
                },
                label = "onboardingStep"
            ) { currentStep ->
                when (currentStep) {
                    0 -> WelcomeHeroStep()
                    1 -> KitchenProfileStep(
                        selectedDietary = selectedDietary,
                        onToggleDietary = { id ->
                            selectedDietary = if (id in selectedDietary) selectedDietary - id else selectedDietary + id
                        },
                        selectedAllergies = selectedAllergies,
                        onToggleAllergy = { key ->
                            selectedAllergies = if (key in selectedAllergies) selectedAllergies - key else selectedAllergies + key
                        },
                        selectedAppliances = selectedAppliances,
                        onToggleAppliance = { id ->
                            selectedAppliances = if (id in selectedAppliances) selectedAppliances - id else selectedAppliances + id
                        },
                        selectedSkill = selectedSkill,
                        onSelectSkill = { selectedSkill = it },
                        defaultServings = defaultServings,
                        onChangeServings = { defaultServings = it.coerceIn(1, 8) }
                    )
                    else -> PersonaChoiceStep(
                        selectedPersona = selectedPersona,
                        onSelectPersona = { selectedPersona = it },
                        preloadStaples = preloadStaples,
                        onTogglePreloadStaples = { preloadStaples = it },
                        starterPreview = computedStarters
                    )
                }
            }

            // Bottom Sticky CTA Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, ChefPalette.EspressoBg, ChefPalette.EspressoBg)
                        )
                    )
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (step == 2) {
                    Text(
                        text = "Pantry & recipes stay on your device. Always double-check severe allergens & safe internal food temperatures.",
                        fontSize = 11.sp,
                        color = ChefPalette.SoftSand,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(ChefPalette.GoldGradient)
                        .clickable {
                            if (step < 2) step += 1 else finishOnboarding()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = when (step) {
                                0 -> "Get Started"
                                1 -> "Choose Chef Aika's Vibe"
                                else -> "Enter My Kitchen"
                            },
                            color = ChefPalette.EspressoBg,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Icon(
                            imageVector = if (step < 2) Icons.AutoMirrored.Rounded.ArrowForward else Icons.Rounded.Check,
                            contentDescription = null,
                            tint = ChefPalette.EspressoBg,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeHeroStep() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Edge-to-edge editorial culinary photography hero
        WelcomeHeroPhotoBanner(height = 242.dp)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(6.dp))

            Text(
                text = "Cook Amazing Meals\nFrom What You Have",
                style = MaterialTheme.typography.displaySmall,
                color = ChefPalette.Cream,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(10.dp))

            // Crisp 3-pill trust strip
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WelcomeTrustPill("AI Fridge Scan", ChefPalette.SageGreen)
                WelcomeTrustPill("412 Offline Recipes", ChefPalette.GoldLight)
                WelcomeTrustPill("3 Free AI/Day", ChefPalette.Amber)
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = "Snap raw groceries, open fridges, or cooked dishes with Vision AI — plus 412 offline recipes, live fridge stock & hands-free voice.",
                style = MaterialTheme.typography.bodyMedium,
                color = ChefPalette.MutedSand,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(18.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WelcomeFeatureTile(
                    icon = Icons.Rounded.CameraAlt,
                    accent = ChefPalette.Gold,
                    title = "AI Fridge, Dish & Offline Receipt OCR",
                    subtitle = "3 free Vision AI scans daily (photos discarded immediately) + unlimited offline OCR & Barcodes."
                )
                WelcomeFeatureTile(
                    icon = Icons.Rounded.GraphicEq,
                    accent = ChefPalette.Amber,
                    title = "Live Grocery Stock & Daily Diet Picks",
                    subtitle = "1-tap post-cook updates show what you have & what to buy next."
                )
                WelcomeFeatureTile(
                    icon = Icons.Rounded.Shield,
                    accent = ChefPalette.SageGreen,
                    title = "Hands-Free Voice & Allergy Guard",
                    subtitle = "Spoken step coaching, multi-timers & strict allergen filtering."
                )
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun WelcomeTrustPill(text: String, accent: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun WelcomeFeatureTile(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
        border = BorderStroke(1.dp, ChefPalette.SubtleBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = ChefPalette.Cream)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = ChefPalette.MutedSand)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KitchenProfileStep(
    selectedDietary: Set<String>,
    onToggleDietary: (String) -> Unit,
    selectedAllergies: Set<String>,
    onToggleAllergy: (String) -> Unit,
    selectedAppliances: Set<String>,
    onToggleAppliance: (String) -> Unit,
    selectedSkill: CookingSkill,
    onSelectSkill: (CookingSkill) -> Unit,
    defaultServings: Int,
    onChangeServings: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            Text(
                text = "Personalize Your Kitchen",
                style = MaterialTheme.typography.headlineMedium,
                color = ChefPalette.GoldLight
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Every recipe recommendation will automatically match your tastes and safety profile.",
                style = MaterialTheme.typography.bodyMedium,
                color = ChefPalette.MutedSand
            )
        }

        // Dietary Preferences
        OnboardingGroupCard(title = "Dietary Style", badge = "Optional") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DietaryTag.entries.forEach { tag ->
                    val active = tag.id in selectedDietary
                    FilterChip(
                        selected = active,
                        onClick = { onToggleDietary(tag.id) },
                        label = { Text(tag.label, fontSize = 13.sp) },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChefPalette.Gold,
                            selectedLabelColor = ChefPalette.EspressoBg,
                            containerColor = ChefPalette.RoastSurface
                        )
                    )
                }
            }
        }

        // Strict Allergy Shield
        OnboardingGroupCard(
            title = "Allergy Blocklist",
            badge = "Strict Filter",
            badgeColor = ChefPalette.FieryRed
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                COMMON_ALLERGIES.forEach { allergen ->
                    val key = allergen.lowercase()
                    val active = key in selectedAllergies
                    FilterChip(
                        selected = active,
                        onClick = { onToggleAllergy(key) },
                        label = { Text(allergen, fontSize = 13.sp) },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChefPalette.FieryRed,
                            selectedLabelColor = Color.White,
                            containerColor = ChefPalette.RoastSurface
                        )
                    )
                }
            }
        }

        // Servings + Skill + Appliances
        OnboardingGroupCard(title = "Servings & Kitchen Gear") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Usually cooking for", style = MaterialTheme.typography.titleSmall, color = ChefPalette.Cream)
                    Text("Recipes auto-scale portions", fontSize = 12.sp, color = ChefPalette.MutedSand)
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(ChefPalette.RoastSurface)
                        .border(1.dp, ChefPalette.WarmBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onChangeServings(defaultServings - 1) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease", tint = ChefPalette.GoldLight, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = "$defaultServings",
                        color = ChefPalette.Cream,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                    IconButton(
                        onClick = { onChangeServings(defaultServings + 1) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase", tint = ChefPalette.GoldLight, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text("Comfort Level", fontSize = 12.sp, color = ChefPalette.MutedSand, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CookingSkill.entries.forEach { skill ->
                    val active = selectedSkill == skill
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) ChefPalette.Gold else ChefPalette.RoastSurface)
                            .border(
                                1.dp,
                                if (active) ChefPalette.Gold else ChefPalette.SubtleBorder,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { onSelectSkill(skill) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = skill.label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (active) ChefPalette.EspressoBg else ChefPalette.Cream
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text("Appliances You Have", fontSize = 12.sp, color = ChefPalette.MutedSand, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                KitchenAppliance.entries.forEach { app ->
                    val active = app.id in selectedAppliances
                    FilterChip(
                        selected = active,
                        onClick = { onToggleAppliance(app.id) },
                        label = { Text(app.label, fontSize = 12.5.sp) },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChefPalette.Amber,
                            selectedLabelColor = ChefPalette.EspressoBg,
                            containerColor = ChefPalette.RoastSurface
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun PersonaChoiceStep(
    selectedPersona: ChefPersona,
    onSelectPersona: (ChefPersona) -> Unit,
    preloadStaples: Boolean,
    onTogglePreloadStaples: (Boolean) -> Unit,
    starterPreview: List<String>
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column {
            Text(
                text = "Meet Chef Aika",
                style = MaterialTheme.typography.headlineMedium,
                color = ChefPalette.GoldLight
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Pick how your offline voice companion coaches you during Cook-Along mode.",
                style = MaterialTheme.typography.bodyMedium,
                color = ChefPalette.MutedSand
            )
        }

        Spacer(Modifier.height(4.dp))

        PersonaPreviewCard(
            persona = ChefPersona.WARM,
            icon = Icons.Rounded.Restaurant,
            accent = ChefPalette.Gold,
            sampleQuote = "\"You've got this! Let's turn what's in your fridge into something cozy and delicious.\"",
            selected = selectedPersona == ChefPersona.WARM,
            onClick = { onSelectPersona(ChefPersona.WARM) }
        )

        PersonaPreviewCard(
            persona = ChefPersona.PRO_CHEF,
            icon = Icons.Rounded.Timer,
            accent = ChefPalette.SageGreen,
            sampleQuote = "\"Prep done. Pan hot, oil shimmering — 12 minutes to plate. Step one starts now.\"",
            selected = selectedPersona == ChefPersona.PRO_CHEF,
            onClick = { onSelectPersona(ChefPersona.PRO_CHEF) }
        )

        PersonaPreviewCard(
            persona = ChefPersona.RAMSAY_PLAYFUL,
            icon = Icons.Rounded.LocalFireDepartment,
            accent = ChefPalette.FieryRed,
            sampleQuote = "\"EYES ON THE PAN, CHEF! Season it properly and let's make this dish unforgettable!\"",
            selected = selectedPersona == ChefPersona.RAMSAY_PLAYFUL,
            onClick = { onSelectPersona(ChefPersona.RAMSAY_PLAYFUL) }
        )

        // Instant-Alive Starter Fridge Toggle (auto-tailored to diet & allergies!)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onTogglePreloadStaples(!preloadStaples) },
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = ChefPalette.SageGreen.copy(alpha = 0.12f)),
            border = BorderStroke(1.dp, ChefPalette.SageGreen.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Checkbox(
                    checked = preloadStaples,
                    onCheckedChange = onTogglePreloadStaples,
                    colors = CheckboxDefaults.colors(
                        checkedColor = ChefPalette.SageGreen,
                        checkmarkColor = ChefPalette.EspressoBg
                    )
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Start with 6 everyday kitchen staples",
                        style = MaterialTheme.typography.titleSmall,
                        color = ChefPalette.Cream
                    )
                    Text(
                        text = starterPreview.joinToString(", ") + " — instant matches right away!",
                        fontSize = 11.5.sp,
                        color = ChefPalette.MutedSand
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun PersonaPreviewCard(
    persona: ChefPersona,
    icon: ImageVector,
    accent: Color,
    sampleQuote: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) ChefPalette.WarmCardElevated else ChefPalette.WarmCard
        ),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accent else ChefPalette.SubtleBorder
        )
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.18f))
                            .border(1.dp, accent.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
                    }
                    Column {
                        Text(
                            text = persona.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (selected) ChefPalette.GoldLight else ChefPalette.Cream
                        )
                        Text(
                            text = persona.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChefPalette.MutedSand
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (selected) accent else Color.Transparent)
                        .border(1.5.dp, if (selected) accent else ChefPalette.WarmBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = ChefPalette.EspressoBg,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ChefPalette.RoastSurface)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = sampleQuote,
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic,
                    color = if (selected) ChefPalette.Cream else ChefPalette.MutedSand
                )
            }
        }
    }
}

@Composable
private fun OnboardingGroupCard(
    title: String,
    badge: String? = null,
    badgeColor: Color = ChefPalette.Gold,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
        border = BorderStroke(1.dp, ChefPalette.SubtleBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = ChefPalette.GoldLight)
                if (badge != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(badgeColor.copy(alpha = 0.16f))
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(badge, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = badgeColor)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0C0805)
@Composable
private fun OnboardingPreview() {
    ChefAiTheme {
        OnboardingScreen(onComplete = { _, _, _, _, _, _, _ -> })
    }
}
