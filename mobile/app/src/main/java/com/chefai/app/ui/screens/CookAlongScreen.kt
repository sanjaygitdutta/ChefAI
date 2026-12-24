package com.chefai.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chefai.app.data.local.PantryItemEntity
import com.chefai.app.data.model.ChefPersona
import com.chefai.app.data.model.RecipeDetail
import com.chefai.app.data.model.StockStatus
import com.chefai.app.data.model.UserPreferences
import com.chefai.app.domain.engine.DailyKitchenPlanner
import com.chefai.app.domain.engine.IngredientNormalizer
import com.chefai.app.domain.engine.IngredientSubstitutionEngine
import com.chefai.app.domain.engine.VoiceCommandRouter
import com.chefai.app.domain.engine.VoiceIntent
import com.chefai.app.service.ActiveKitchenTimer
import com.chefai.app.service.ChefSpeaker
import com.chefai.app.ui.components.GroceryCheckInDialog
import com.chefai.app.ui.theme.ChefPalette
import java.util.Locale

@Composable
fun CookAlongScreen(
    recipe: RecipeDetail?,
    servings: Int,
    preferences: UserPreferences,
    activeTimers: List<ActiveKitchenTimer>,
    pantryItems: List<PantryItemEntity> = emptyList(),
    onBack: () -> Unit,
    onFinishedRecipe: () -> Unit,
    onSubmitPostCookCheckIn: (Map<PantryItemEntity, StockStatus>, Boolean) -> Unit = { _, _ -> },
    onSwitchPersona: (ChefPersona) -> Unit,
    onStartTimer: (seconds: Int, label: String) -> Unit,
    onDismissTimer: (String) -> Unit
) {
    val context = LocalContext.current

    // Keep kitchen display awake while cooking hands-free
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val speaker = remember { ChefSpeaker(context) }
    val isSpeaking by speaker.isSpeaking.collectAsState()

    DisposableEffect(speaker) {
        onDispose { speaker.release() }
    }

    LaunchedEffect(preferences.ttsSpeechRate) {
        speaker.updateRate(preferences.ttsSpeechRate)
    }

    if (recipe == null || recipe.steps.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ChefPalette.EspressoBg),
            contentAlignment = Alignment.Center
        ) {
            Text("Loading Cook-Along...", color = ChefPalette.MutedSand)
        }
        return
    }

    var stepIndex by remember(recipe.id) { mutableIntStateOf(0) }
    var chefMessage by remember(recipe.id) {
        mutableStateOf("Ready to cook ${recipe.name}! Tap the mic or say 'Next', 'Repeat', or 'Set 5 minute timer'.")
    }
    var typedCommand by remember { mutableStateOf("") }
    var showPostCookCheckIn by remember { mutableStateOf(false) }

    val usedPantryItems = remember(recipe.id, pantryItems) {
        DailyKitchenPlanner.findPantryItemsUsedInRecipe(recipe, pantryItems)
    }

    val scale = servings.toDouble() / recipe.servings.coerceAtLeast(1).toDouble()
    val currentStep = recipe.steps[stepIndex.coerceIn(recipe.steps.indices)]
    val isFiery = preferences.persona == ChefPersona.RAMSAY_PLAYFUL

    fun speakStyled(line: String, celebration: Boolean = false) {
        val styled = VoiceCommandRouter.styleLine(line, preferences.persona, celebration)
        chefMessage = styled
        val pitch = if (isFiery) 0.92f else 1.04f
        speaker.say(styled, pitch)
    }

    fun readCurrentStep() {
        speakStyled("Step ${stepIndex + 1} of ${recipe.steps.size}. ${currentStep.text}")
    }

    fun handleCommand(rawInput: String) {
        when (val intent = VoiceCommandRouter.parse(rawInput)) {
            VoiceIntent.NextStep -> {
                if (stepIndex < recipe.steps.lastIndex) {
                    stepIndex += 1
                    if (!preferences.autoReadSteps) {
                        val next = recipe.steps[stepIndex]
                        speakStyled("Step ${stepIndex + 1}. ${next.text}")
                    }
                } else {
                    if (usedPantryItems.isNotEmpty()) {
                        showPostCookCheckIn = true
                    } else {
                        onFinishedRecipe()
                    }
                    speakStyled("You finished ${recipe.name}! Plate it up and enjoy!", celebration = true)
                }
            }
            VoiceIntent.PreviousStep -> {
                if (stepIndex > 0) {
                    stepIndex -= 1
                    if (!preferences.autoReadSteps) {
                        val prev = recipe.steps[stepIndex]
                        speakStyled("Going back to step ${stepIndex + 1}. ${prev.text}")
                    }
                } else {
                    speakStyled("You are already on step one.")
                }
            }
            VoiceIntent.RepeatStep -> readCurrentStep()
            VoiceIntent.ReadIngredients -> {
                val listText = recipe.ingredients.joinToString(", ") { it.formatScaled(scale) }
                speakStyled("For $servings servings you need: $listText.")
            }
            is VoiceIntent.QueryIngredientAmount -> {
                val queryNorm = IngredientNormalizer.normalize(intent.ingredient)
                val match = recipe.ingredients.firstOrNull {
                    it.normalizedName.contains(queryNorm) || it.name.lowercase().contains(queryNorm)
                }
                if (match != null) {
                    speakStyled("You need ${match.formatScaled(scale)}.")
                } else {
                    speakStyled("I don't see ${intent.ingredient} listed in this recipe.")
                }
            }
            is VoiceIntent.SetTimer -> {
                onStartTimer(intent.seconds, intent.label)
                val mins = intent.seconds / 60
                val secs = intent.seconds % 60
                val readable = buildString {
                    if (mins > 0) append("$mins minute${if (mins == 1) "" else "s"}")
                    if (mins > 0 && secs > 0) append(" and ")
                    if (secs > 0) append("$secs second${if (secs == 1) "" else "s"}")
                }
                speakStyled("Timer set for $readable for ${intent.label}.")
            }
            is VoiceIntent.Substitute -> {
                val advice = IngredientSubstitutionEngine.findSubstitution(intent.ingredient)
                val firstTwo = advice.alternatives.take(2).joinToString(" or ")
                speakStyled("Instead of ${advice.ingredient}, try $firstTwo. ${advice.note}")
            }
            is VoiceIntent.SwitchPersona -> {
                onSwitchPersona(intent.persona)
                val line = when (intent.persona) {
                    ChefPersona.RAMSAY_PLAYFUL -> "FIERY MODE ENGAGED! Move fast, season well, no soggy pans!"
                    ChefPersona.PRO_CHEF -> "Focused Pro mode active. Sharp, clear steps ahead."
                    ChefPersona.WARM -> "Warm Chef Aika is back! Take a breath, you are doing great."
                }
                chefMessage = line
                speaker.say(line)
            }
            VoiceIntent.StopSpeaking -> {
                speaker.silence()
                chefMessage = "Muted. Tap Speak or Mic whenever you need me."
            }
            is VoiceIntent.Unknown -> {
                speakStyled("Try saying: Next step, Repeat, Set 5 minute timer, Ingredients, or Swap butter.")
            }
        }
    }

    LaunchedEffect(stepIndex, preferences.autoReadSteps) {
        if (preferences.autoReadSteps) {
            readCurrentStep()
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        when (result.resultCode) {
            Activity.RESULT_OK -> {
                val heard = result.data
                    ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                    ?.firstOrNull()
                if (!heard.isNullOrBlank()) {
                    handleCommand(heard)
                } else {
                    chefMessage = "Didn't catch that — speak a short command or tap the quick buttons below."
                }
            }
            RecognizerIntent.RESULT_NO_MATCH -> {
                chefMessage = "Didn't catch that — try saying 'Next', 'Repeat', or 'Set 5 minute timer', or tap the buttons below."
            }
            RecognizerIntent.RESULT_NETWORK_ERROR,
            RecognizerIntent.RESULT_SERVER_ERROR,
            RecognizerIntent.RESULT_CLIENT_ERROR -> {
                chefMessage = "Offline voice requires Android's free offline English pack (Android Settings → Voice Input). Meanwhile, tap Next, Repeat, or +5m Timer below!"
            }
            RecognizerIntent.RESULT_AUDIO_ERROR -> {
                chefMessage = "Microphone busy or unavailable — use the quick buttons or type a command below."
            }
        }
    }

    fun launchOfflineVoicePrompt() {
        speaker.silence()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Say: Next, Repeat, Set 5 min timer, Swap egg...")
        }
        val hasRecognizer = intent.resolveActivity(context.packageManager) != null
        if (!hasRecognizer) {
            chefMessage = "No voice recognizer installed on this phone — use the big Prev / Next / Timer buttons or type below!"
            return
        }
        runCatching {
            speechLauncher.launch(intent)
        }.onFailure {
            chefMessage = "Voice input unavailable offline — tap Next, Repeat, or +5m Timer below."
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "aikaPulse")
    val ringScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (isSpeaking) 1.12f else 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isFiery) 500 else 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChefPalette.EspressoBg)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                speaker.silence()
                onBack()
            }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Exit Cook-Along", tint = ChefPalette.Cream)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text(recipe.name, style = MaterialTheme.typography.titleMedium, color = ChefPalette.GoldLight, maxLines = 1)
                Text("Step ${stepIndex + 1} of ${recipe.steps.size} • Screen stays awake", fontSize = 11.sp, color = ChefPalette.MutedSand)
            }
            AssistChip(
                onClick = {
                    val nextPersona = when (preferences.persona) {
                        ChefPersona.WARM -> ChefPersona.RAMSAY_PLAYFUL
                        ChefPersona.RAMSAY_PLAYFUL -> ChefPersona.PRO_CHEF
                        ChefPersona.PRO_CHEF -> ChefPersona.WARM
                    }
                    onSwitchPersona(nextPersona)
                },
                label = { Text(preferences.persona.emoji) },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = if (isFiery) ChefPalette.FieryRed.copy(alpha = 0.25f) else ChefPalette.WarmCard
                )
            )
        }

        LinearProgressIndicator(
            progress = { (stepIndex + 1).toFloat() / recipe.steps.size.toFloat() },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
            color = if (isFiery) ChefPalette.FieryRed else ChefPalette.Gold,
            trackColor = ChefPalette.WarmCard
        )

        // Active Timers Row
        if (activeTimers.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                activeTimers.forEach { timer ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (timer.isFinished) ChefPalette.FieryRed else ChefPalette.WarmCardElevated
                        ),
                        border = BorderStroke(1.dp, if (timer.isFinished) ChefPalette.Cream else ChefPalette.Gold)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(16.dp), tint = ChefPalette.Cream)
                            Text(
                                "${timer.label}: ${if (timer.isFinished) "DONE!" else timer.formattedTime()}",
                                color = ChefPalette.Cream,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            IconButton(
                                onClick = { onDismissTimer(timer.id) },
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss timer", tint = ChefPalette.Cream, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
        }

        // Chef Aika Avatar + Speech Bubble
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .scale(ringScale)
                    .clip(CircleShape)
                    .background(ChefPalette.WarmCard)
                    .border(
                        width = 3.dp,
                        color = if (isFiery) ChefPalette.FieryRed else ChefPalette.Gold,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(preferences.persona.emoji, fontSize = 42.sp)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (isSpeaking) "${preferences.persona.label} is speaking..." else preferences.persona.label,
                color = if (isFiery) ChefPalette.FieryRed else ChefPalette.GoldLight,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
        }

        // Current Step Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = ChefPalette.WarmCard),
            border = BorderStroke(1.5.dp, if (isFiery) ChefPalette.FieryRed else ChefPalette.Gold)
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "STEP ${stepIndex + 1}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = ChefPalette.Gold
                )
                Text(
                    text = currentStep.text,
                    style = MaterialTheme.typography.headlineSmall,
                    color = ChefPalette.Cream,
                    lineHeight = 30.sp
                )

                val stepTimer = currentStep.suggestedTimerSeconds
                if (stepTimer != null && stepTimer > 0) {
                    Button(
                        onClick = {
                            onStartTimer(stepTimer, currentStep.timerLabel ?: "Step ${stepIndex + 1}")
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChefPalette.Amber,
                            contentColor = ChefPalette.EspressoBg
                        )
                    ) {
                        Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        val mins = stepTimer / 60
                        val rem = stepTimer % 60
                        val timeText = if (rem == 0) "${mins}m" else "${mins}m ${rem}s"
                        Text("Start ${currentStep.timerLabel ?: "Step"} Timer ($timeText)", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Chef Aika Reply Log
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = ChefPalette.RoastSurface),
            border = BorderStroke(1.dp, ChefPalette.WarmBorder)
        ) {
            Text(
                text = "👩‍🍳 $chefMessage",
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = ChefPalette.GoldLight
            )
        }

        // Primary Voice + Step Navigation Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = { handleCommand("previous") },
                enabled = stepIndex > 0,
                modifier = Modifier.height(54.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ChefPalette.WarmBorder)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous", tint = ChefPalette.Cream)
            }

            Button(
                onClick = { launchOfflineVoicePrompt() },
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isFiery) ChefPalette.FieryRed else ChefPalette.Gold,
                    contentColor = if (isFiery) ChefPalette.Cream else ChefPalette.EspressoBg
                )
            ) {
                Icon(Icons.Default.Mic, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Speak Command", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }

            Button(
                onClick = { handleCommand("next") },
                modifier = Modifier.height(54.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ChefPalette.SageGreen,
                    contentColor = ChefPalette.EspressoBg
                )
            ) {
                Text(
                    if (stepIndex == recipe.steps.lastIndex) "Done" else "Next",
                    fontWeight = FontWeight.Bold
                )
                if (stepIndex < recipe.steps.lastIndex) {
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }

        // One-tap Hands-Free Shortcut Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AssistChip(
                onClick = { readCurrentStep() },
                leadingIcon = { Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Repeat Step") }
            )
            AssistChip(
                onClick = { handleCommand("ingredients") },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Read Ingredients") }
            )
            AssistChip(
                onClick = { handleCommand("set 5 minute timer") },
                leadingIcon = { Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("+5m Timer") }
            )
            if (isSpeaking) {
                AssistChip(
                    onClick = { handleCommand("stop") },
                    leadingIcon = { Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Mute") }
                )
            }
        }

        // Text Command Fallback (accessible + quiet kitchens)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = typedCommand,
                onValueChange = { typedCommand = it },
                placeholder = { Text("Ask: 'swap butter', 'set 3 min timer', 'how much garlic'...") },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    if (typedCommand.isNotBlank()) {
                        handleCommand(typedCommand)
                        typedCommand = ""
                    }
                }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ChefPalette.Gold,
                    unfocusedBorderColor = ChefPalette.WarmBorder
                )
            )
            IconButton(
                onClick = {
                    if (typedCommand.isNotBlank()) {
                        handleCommand(typedCommand)
                        typedCommand = ""
                    }
                }
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send command", tint = ChefPalette.Gold)
            }
        }

        Spacer(Modifier.height(12.dp))
    }

    if (showPostCookCheckIn && usedPantryItems.isNotEmpty()) {
        GroceryCheckInDialog(
            title = "You Cooked ${recipe.name}!",
            subtitle = "Quick 1-click check on the ingredients you just used so your fridge & shopping list stay live:",
            items = usedPantryItems,
            confirmLabel = "Save Stock & Log Meal",
            dismissLabel = "Just Log Meal",
            onDismiss = {
                showPostCookCheckIn = false
                onFinishedRecipe()
            },
            onConfirm = { updates, addLow ->
                showPostCookCheckIn = false
                onSubmitPostCookCheckIn(updates, addLow)
            }
        )
    }
}
