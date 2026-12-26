package com.chefai.app.ui

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.chefai.app.data.local.MealLogEntity
import com.chefai.app.data.local.PantryItemEntity
import com.chefai.app.data.local.ShoppingItemEntity
import com.chefai.app.data.local.UserPreferencesRepository
import com.chefai.app.data.model.ChefPersona
import com.chefai.app.data.model.CookingSkill
import com.chefai.app.data.model.DailyNutritionSummary
import com.chefai.app.data.model.IngredientCategory
import com.chefai.app.data.model.MatchedRecipe
import com.chefai.app.data.model.RecipeDetail
import com.chefai.app.data.model.StockStatus
import com.chefai.app.data.model.UserPreferences
import com.chefai.app.data.monetization.BillingUiState
import com.chefai.app.data.monetization.ChefBillingManager
import com.chefai.app.data.monetization.ProPlanTier
import com.chefai.app.data.monetization.RewardedAdUiState
import com.chefai.app.data.monetization.RewardedScanAdManager
import com.chefai.app.data.repository.ChefRepository
import com.chefai.app.domain.engine.DailyDietaryPlan
import com.chefai.app.domain.engine.DailyKitchenPlanner
import com.chefai.app.domain.engine.GroceryPulse
import com.chefai.app.domain.engine.OfflineRecipeGeneratorEngine
import com.chefai.app.domain.engine.RecipeMatcherEngine
import com.chefai.app.domain.vision.QuantumRhoVisionClient
import com.chefai.app.domain.vision.ScanQuotaPolicy
import com.chefai.app.domain.vision.ScanQuotaState
import com.chefai.app.domain.vision.VisionDetailLevel
import com.chefai.app.domain.vision.VisionDishResult
import com.chefai.app.domain.vision.VisionScanApiOutcome
import com.chefai.app.domain.vision.VisionScanMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: ChefRepository,
    private val prefsRepository: UserPreferencesRepository,
    private val billingManager: ChefBillingManager,
    private val rewardedAdManager: RewardedScanAdManager
) : ViewModel() {

    val billingState: StateFlow<BillingUiState> = billingManager.uiState
    val rewardedAdState: StateFlow<RewardedAdUiState> = rewardedAdManager.uiState

    val preferencesState: StateFlow<UserPreferences?> = prefsRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val preferences: StateFlow<UserPreferences> = prefsRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    val pantryItems: StateFlow<List<PantryItemEntity>> = repository.pantryItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allRecipes: StateFlow<List<RecipeDetail>> = repository.allRecipes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val cookbookRecipes: StateFlow<List<RecipeDetail>> = repository.cookbookRecipes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val shoppingItems: StateFlow<List<ShoppingItemEntity>> = repository.shoppingItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Reactive current date so keeping the app open overnight refreshes Today's Nutrition & Daily Plan cleanly
    private val _currentEpochDay = MutableStateFlow(LocalDate.now().toEpochDay())
    val currentEpochDay: StateFlow<Long> = _currentEpochDay.asStateFlow()

    val scanQuotaState: StateFlow<ScanQuotaState> = combine(
        preferences,
        billingState,
        _currentEpochDay
    ) { prefs, billing, today ->
        val isPro = billing.isProActive || prefs.isProCached
        ScanQuotaState(
            epochDay = prefs.aiScanEpochDay,
            usedFreeToday = prefs.aiFreeScansUsed,
            bonusScansRemaining = prefs.aiBonusScansRemaining,
            adRewardsClaimedToday = prefs.aiAdRewardsClaimed,
            isPro = isPro,
            signedQuotaToken = prefs.aiQuotaToken
        ).normalizedForDay(today)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScanQuotaState())

    fun refreshCurrentDay() {
        val now = LocalDate.now().toEpochDay()
        if (_currentEpochDay.value != now) {
            _currentEpochDay.value = now
        }
        billingManager.refreshPurchases(silent = true)
    }

    fun prepareRewardedAd() {
        val isPro = billingState.value.isProActive || preferences.value.isProCached
        rewardedAdManager.ensureInitializedAndPreload(isPro = isPro)
    }

    fun showRewardedAdForBonusScans(
        activity: Activity,
        onUnlocked: () -> Unit,
        onUnavailable: (String) -> Unit
    ) {
        val today = LocalDate.now().toEpochDay()
        val currentQuota = scanQuotaState.value.normalizedForDay(today)
        if (!currentQuota.canWatchRewardedAd(today)) {
            onUnavailable("Daily ad bonus cap (${ScanQuotaPolicy.MAX_AD_REWARDS_PER_DAY}/day) reached — upgrade to Chef Aika Pro for unlimited AI scans.")
            return
        }
        rewardedAdManager.showRewardedAd(
            activity = activity,
            onRewardEarned = {
                viewModelScope.launch {
                    val granted = currentQuota.grantRewardedAdBonus(today)
                    prefsRepository.saveScanQuotaState(granted)

                    val deviceId = prefsRepository.getOrCreateDeviceId()
                    val serverQuota = QuantumRhoVisionClient.claimRewardedAdBonusOnServer(
                        deviceId = deviceId,
                        quotaToken = currentQuota.signedQuotaToken
                    )
                    if (serverQuota != null) {
                        val synced = granted.syncFromServer(
                            todayEpochDay = today,
                            freeRemainingFromServer = serverQuota.freeRemaining,
                            bonusRemainingFromServer = serverQuota.bonusRemaining,
                            adRewardsClaimedFromServer = serverQuota.adRewardsClaimedToday,
                            newSignedToken = serverQuota.quotaToken
                        )
                        prefsRepository.saveScanQuotaState(synced)
                    }
                    _statusBanner.value = "Unlocked +${ScanQuotaPolicy.REWARDED_AD_BONUS} bonus AI scans!"
                    onUnlocked()
                }
            },
            onUnavailable = onUnavailable
        )
    }

    fun launchProPurchase(activity: Activity, tier: ProPlanTier) {
        billingManager.launchSubscriptionFlow(activity, tier)
    }

    fun restoreProPurchases() {
        billingManager.refreshPurchases(silent = false)
    }

    fun clearBillingMessage() {
        billingManager.clearStatusMessage()
    }

    suspend fun scanPhotoWithCloudAi(
        jpegBytes: ByteArray,
        mode: VisionScanMode,
        detail: VisionDetailLevel
    ): VisionScanApiOutcome {
        val today = LocalDate.now().toEpochDay()
        val prefs = preferences.value
        val billing = billingState.value
        val isPro = billing.isProActive || prefs.isProCached
        val purchaseToken = billing.activePurchaseToken.ifBlank { prefs.proPurchaseTokenCached }
        val currentQuota = scanQuotaState.value.normalizedForDay(today).copy(isPro = isPro)

        if (!currentQuota.canRunAiScan(today)) {
            return VisionScanApiOutcome.DailyLimitReached(
                message = "You used all ${ScanQuotaPolicy.DAILY_FREE_LIMIT} free AI scans today. Watch a short ad for +${ScanQuotaPolicy.REWARDED_AD_BONUS} scans or upgrade to Chef Aika Pro.",
                serverQuota = null
            )
        }

        val deviceId = prefsRepository.getOrCreateDeviceId()
        val outcome = QuantumRhoVisionClient.scanPhoto(
            jpegBytes = jpegBytes,
            mode = mode,
            detail = detail,
            deviceId = deviceId,
            isPro = isPro,
            proPurchaseToken = purchaseToken,
            quotaToken = currentQuota.signedQuotaToken
        )

        when (outcome) {
            is VisionScanApiOutcome.IngredientsSuccess -> {
                val updated = if (outcome.serverQuota != null) {
                    currentQuota.syncFromServer(
                        todayEpochDay = today,
                        freeRemainingFromServer = outcome.serverQuota.freeRemaining,
                        bonusRemainingFromServer = outcome.serverQuota.bonusRemaining,
                        adRewardsClaimedFromServer = outcome.serverQuota.adRewardsClaimedToday,
                        newSignedToken = outcome.serverQuota.quotaToken
                    )
                } else {
                    currentQuota.consumeOneScan(today)
                }
                withContext(NonCancellable) { prefsRepository.saveScanQuotaState(updated) }
            }
            is VisionScanApiOutcome.DishSuccess -> {
                val updated = if (outcome.serverQuota != null) {
                    currentQuota.syncFromServer(
                        todayEpochDay = today,
                        freeRemainingFromServer = outcome.serverQuota.freeRemaining,
                        bonusRemainingFromServer = outcome.serverQuota.bonusRemaining,
                        adRewardsClaimedFromServer = outcome.serverQuota.adRewardsClaimedToday,
                        newSignedToken = outcome.serverQuota.quotaToken
                    )
                } else {
                    currentQuota.consumeOneScan(today)
                }
                withContext(NonCancellable) { prefsRepository.saveScanQuotaState(updated) }
            }
            is VisionScanApiOutcome.DailyLimitReached -> {
                val sq = outcome.serverQuota
                if (sq != null) {
                    val synced = currentQuota.syncFromServer(
                        todayEpochDay = today,
                        freeRemainingFromServer = sq.freeRemaining,
                        bonusRemainingFromServer = sq.bonusRemaining,
                        adRewardsClaimedFromServer = sq.adRewardsClaimedToday,
                        newSignedToken = sq.quotaToken
                    )
                    withContext(NonCancellable) { prefsRepository.saveScanQuotaState(synced) }
                }
            }
            else -> Unit
        }
        return outcome
    }

    fun craftRecipeFromVisionDish(dish: VisionDishResult, onCreated: (String) -> Unit) {
        val ingredients = dish.keyIngredients.filter { it.isNotBlank() }.ifEmpty { listOf("Onion", "Tomato", "Garlic") }
        viewModelScope.launch {
            val prefs = preferences.value
            val generated = OfflineRecipeGeneratorEngine.generateFromIngredients(
                ingredients = ingredients,
                servings = prefs.defaultServings,
                dietaryTags = prefs.dietaryTags,
                persona = prefs.persona
            ).copy(
                name = dish.dishName.ifBlank { "Chef Aika Dish" },
                description = dish.summary.ifBlank { "Step-by-step recipe generated from your scanned dish." },
                cuisine = dish.cuisine.ifBlank { "Home Kitchen" },
                caloriesPerServing = if (dish.estimatedCalories in 60..2000) dish.estimatedCalories else 380,
                proteinGrams = if (dish.estimatedProteinGrams in 2..120) dish.estimatedProteinGrams else 18
            )
            repository.saveCustomRecipe(generated)
            _statusBanner.value = "Saved recipe for ${generated.name}"
            onCreated(generated.id)
        }
    }

    val todayMealLogs: StateFlow<List<MealLogEntity>> = _currentEpochDay
        .flatMapLatest { day -> repository.observeMealLogsForDay(day) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val todayNutrition: StateFlow<DailyNutritionSummary> = todayMealLogs.map { logs ->
        DailyNutritionSummary(
            calories = logs.sumOf { it.calories },
            proteinGrams = logs.sumOf { it.proteinGrams },
            carbsGrams = logs.sumOf { it.carbsGrams },
            fatGrams = logs.sumOf { it.fatGrams },
            mealsCount = logs.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DailyNutritionSummary())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _maxMinutesFilter = MutableStateFlow<Int?>(null)
    val maxMinutesFilter: StateFlow<Int?> = _maxMinutesFilter.asStateFlow()

    private val _extraDietaryFilters = MutableStateFlow<Set<String>>(emptySet())
    val extraDietaryFilters: StateFlow<Set<String>> = _extraDietaryFilters.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    val matchedRecipes: StateFlow<List<MatchedRecipe>> = combine(
        allRecipes,
        pantryItems,
        preferences,
        _searchQuery.debounce(150).distinctUntilChanged(),
        _maxMinutesFilter,
        _extraDietaryFilters
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val recipes = values[0] as List<RecipeDetail>
        @Suppress("UNCHECKED_CAST")
        val pantry = values[1] as List<PantryItemEntity>
        val prefs = values[2] as UserPreferences
        val query = values[3] as String
        val maxMins = values[4] as Int?
        @Suppress("UNCHECKED_CAST")
        val extraDietary = values[5] as Set<String>

        RecipeMatcherEngine.rankRecipes(
            recipes = recipes,
            pantry = pantry,
            preferences = prefs,
            activeDietaryFilters = prefs.dietaryTags + extraDietary,
            maxMinutes = maxMins,
            searchQuery = query
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val groceryPulse: StateFlow<GroceryPulse> = combine(
        pantryItems,
        shoppingItems,
        matchedRecipes,
        _currentEpochDay
    ) { pantry, shopping, matched, today ->
        DailyKitchenPlanner.buildGroceryPulse(
            pantry = pantry,
            shoppingItems = shopping,
            matchedRecipes = matched,
            todayEpochDay = today
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GroceryPulse())

    val dailyDietaryPlan: StateFlow<DailyDietaryPlan> = combine(
        allRecipes,
        pantryItems,
        preferences,
        todayNutrition,
        groceryPulse,
        _currentEpochDay
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val recipes = values[0] as List<RecipeDetail>
        @Suppress("UNCHECKED_CAST")
        val pantry = values[1] as List<PantryItemEntity>
        val prefs = values[2] as UserPreferences
        val nutrition = values[3] as DailyNutritionSummary
        val pulse = values[4] as GroceryPulse
        val today = values[5] as Long

        DailyKitchenPlanner.buildDailyDietaryPlan(
            allRecipes = recipes,
            pantry = pantry,
            preferences = prefs,
            todayNutrition = nutrition,
            pulse = pulse,
            todayEpochDay = today
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DailyDietaryPlan())

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setMaxMinutesFilter(minutes: Int?) {
        _maxMinutesFilter.value = if (_maxMinutesFilter.value == minutes) null else minutes
    }

    fun toggleExtraDietaryFilter(tagId: String) {
        val current = _extraDietaryFilters.value
        _extraDietaryFilters.value = if (tagId in current) current - tagId else current + tagId
    }

    fun applyQuickUnder20Filter() {
        _searchQuery.value = ""
        _extraDietaryFilters.value = emptySet()
        _maxMinutesFilter.value = 20
    }

    fun applyQuickDietaryFilter(tagId: String) {
        _searchQuery.value = ""
        _maxMinutesFilter.value = null
        _extraDietaryFilters.value = setOf(tagId)
    }

    fun clearRecipeFilters() {
        _searchQuery.value = ""
        _maxMinutesFilter.value = null
        _extraDietaryFilters.value = emptySet()
    }

    fun stockStarterFridge() {
        val starters = listOf("Eggs", "Onion", "Tomato", "Garlic", "Cheese", "Spinach")
        viewModelScope.launch {
            repository.addPantryItemsBulk(starters)
            _statusBanner.value = "Stocked 6 everyday staples — your top matches are ready!"
        }
    }

    fun addPantryItem(
        name: String,
        quantity: String? = null,
        unit: String? = null,
        category: IngredientCategory? = null,
        expiryEpochDay: Long? = null
    ) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            repository.addPantryItem(cleaned, quantity, unit, category, expiryEpochDay)
            _statusBanner.value = "Added ${cleaned.replaceFirstChar { it.uppercase() }} to your fridge"
        }
    }

    fun addPantryItemsBulk(names: List<String>) {
        viewModelScope.launch {
            repository.addPantryItemsBulk(names)
            _statusBanner.value = "Added ${names.size} item(s) to your fridge"
        }
    }

    suspend fun lookupSavedBarcode(barcode: String): String? =
        repository.lookupSavedBarcode(barcode)

    fun rememberBarcode(barcode: String, ingredientName: String) {
        viewModelScope.launch {
            repository.rememberBarcode(barcode, ingredientName)
        }
    }

    fun removePantryItem(id: Long) {
        viewModelScope.launch { repository.removePantryItem(id) }
    }

    fun togglePantryStockLevel(item: PantryItemEntity) {
        val next = if (StockStatus.fromDb(item.stockLevel) == StockStatus.LOW) {
            StockStatus.PLENTY
        } else {
            StockStatus.LOW
        }
        viewModelScope.launch {
            repository.updatePantryStockLevel(item.id, next)
            _statusBanner.value = "${item.name} marked ${next.label}"
        }
    }

    fun applyGroceryCheckIn(
        updates: Map<PantryItemEntity, StockStatus>,
        addLowToShopping: Boolean = true,
        sourceLabel: String = "Daily Check-In",
        cookedRecipe: RecipeDetail? = null,
        servingsLogged: Int = 1
    ) {
        viewModelScope.launch {
            val today = LocalDate.now().toEpochDay()
            val (lowCount, addedToBuy) = repository.applyGroceryCheckIn(
                updates = updates,
                addLowToShopping = addLowToShopping,
                sourceLabel = sourceLabel
            )
            prefsRepository.markGroceryCheckInDone(today)

            if (cookedRecipe != null) {
                repository.markRecipeCooked(cookedRecipe.id)
                repository.logMeal(cookedRecipe, servings = servingsLogged, epochDay = today)
            }

            val parts = buildList {
                if (cookedRecipe != null) add("logged ${cookedRecipe.name}")
                if (lowCount > 0) add("$lowCount running low")
                if (addedToBuy > 0) add("$addedToBuy added to Shopping List")
            }
            _statusBanner.value = if (parts.isEmpty()) {
                "Kitchen stock is all up to date!"
            } else {
                "Updated: ${parts.joinToString(" • ")}"
            }
        }
    }

    fun dismissDailyCheckInToday() {
        viewModelScope.launch {
            prefsRepository.markGroceryCheckInDone(LocalDate.now().toEpochDay())
            _statusBanner.value = "All groceries confirmed in stock for today!"
        }
    }

    fun addAllLowStockToShopping() {
        val low = groceryPulse.value.runningLowItems
        if (low.isEmpty()) return
        viewModelScope.launch {
            val added = repository.addLowStockToShoppingList(low)
            _statusBanner.value = if (added > 0) {
                "Added $added low-stock item(s) to Shopping List"
            } else {
                "All low-stock items are already on your Shopping List"
            }
        }
    }

    fun updateDailyReminder(enabled: Boolean, hour: Int) {
        viewModelScope.launch {
            prefsRepository.updateDailyReminder(enabled, hour)
        }
    }

    fun clearPantry() {
        viewModelScope.launch {
            repository.clearPantry()
            _statusBanner.value = "Fridge cleared"
        }
    }

    fun generateCustomRecipeFromFridge(onCreated: (String) -> Unit) {
        val currentPantry = pantryItems.value
        if (currentPantry.isEmpty()) {
            _statusBanner.value = "Add at least one ingredient to generate a custom recipe"
            return
        }
        viewModelScope.launch {
            val prefs = preferences.value
            val custom = OfflineRecipeGeneratorEngine.generateFromIngredients(
                ingredients = currentPantry.map { it.name },
                servings = prefs.defaultServings,
                dietaryTags = prefs.dietaryTags,
                persona = prefs.persona
            )
            repository.saveCustomRecipe(custom)
            _statusBanner.value = "Chef Aika crafted: ${custom.name}"
            onCreated(custom.id)
        }
    }

    fun observeRecipe(id: String) = repository.observeRecipeById(id)

    fun toggleFavorite(recipeId: String) {
        viewModelScope.launch { repository.toggleFavorite(recipeId) }
    }

    fun markCooked(recipeId: String) {
        viewModelScope.launch {
            repository.markRecipeCooked(recipeId)
            repository.getRecipeById(recipeId)?.let { recipe ->
                repository.logMeal(recipe, servings = 1, epochDay = LocalDate.now().toEpochDay())
            }
        }
    }

    fun logMeal(recipe: RecipeDetail, servings: Int = 1) {
        viewModelScope.launch {
            repository.logMeal(recipe, servings = servings, epochDay = LocalDate.now().toEpochDay())
            val kcal = recipe.caloriesPerServing * servings
            val prot = recipe.proteinGrams * servings
            _statusBanner.value = "Logged ${recipe.name} ($kcal kcal • ${prot}g protein)"
        }
    }

    fun deleteMealLog(id: Long) {
        viewModelScope.launch {
            repository.deleteMealLog(id)
        }
    }

    fun updateNutritionGoals(calorieGoal: Int, proteinGoal: Int) {
        viewModelScope.launch {
            prefsRepository.updateNutritionGoals(calorieGoal, proteinGoal)
        }
    }

    fun deleteCustomRecipe(recipeId: String) {
        viewModelScope.launch { repository.deleteCustomRecipe(recipeId) }
    }

    fun addShoppingItem(name: String, quantity: String? = null) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            repository.addShoppingItem(cleaned, quantity)
            _statusBanner.value = "Added $cleaned to Shopping List"
        }
    }

    fun addMissingToShoppingList(missing: List<String>, recipeName: String) {
        viewModelScope.launch {
            repository.addMissingToShoppingList(missing, recipeName)
            _statusBanner.value = "Added ${missing.size} missing item(s) to shopping list"
        }
    }

    fun toggleShoppingItem(id: Long) {
        viewModelScope.launch { repository.toggleShoppingItem(id) }
    }

    fun deleteShoppingItem(id: Long) {
        viewModelScope.launch { repository.deleteShoppingItem(id) }
    }

    fun clearCheckedShopping() {
        viewModelScope.launch { repository.clearCheckedShoppingItems() }
    }

    fun moveCheckedToPantry() {
        viewModelScope.launch {
            val current = shoppingItems.value
            val count = current.count { it.isChecked }
            if (count > 0) {
                repository.moveCheckedShoppingToPantry(current)
                _statusBanner.value = "Moved $count purchased item(s) to your fridge"
            }
        }
    }

    fun completeOnboarding(
        dietaryTags: Set<String>,
        allergies: Set<String>,
        skillLevel: CookingSkill,
        defaultServings: Int,
        appliances: Set<String>,
        persona: ChefPersona,
        starterStaples: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            prefsRepository.completeOnboarding(
                dietaryTags, allergies, skillLevel, defaultServings, appliances, persona
            )
            if (starterStaples.isNotEmpty() && repository.getPantrySnapshotOnce().isEmpty()) {
                repository.addPantryItemsBulk(starterStaples)
            }
        }
    }

    fun updatePersona(persona: ChefPersona) {
        viewModelScope.launch { prefsRepository.updatePersona(persona) }
    }

    fun updateDietaryTags(tags: Set<String>) {
        viewModelScope.launch { prefsRepository.updateDietaryTags(tags) }
    }

    fun updateAllergies(allergies: Set<String>) {
        viewModelScope.launch { prefsRepository.updateAllergies(allergies) }
    }

    fun updateAppliances(appliances: Set<String>) {
        viewModelScope.launch { prefsRepository.updateAppliances(appliances) }
    }

    fun updateSkillLevel(skill: CookingSkill) {
        viewModelScope.launch { prefsRepository.updateSkillLevel(skill) }
    }

    fun updateDefaultServings(servings: Int) {
        viewModelScope.launch { prefsRepository.updateDefaultServings(servings) }
    }

    fun updateAutoRead(enabled: Boolean) {
        viewModelScope.launch { prefsRepository.updateAutoReadSteps(enabled) }
    }

    fun updateSpeechRate(rate: Float) {
        viewModelScope.launch { prefsRepository.updateSpeechRate(rate) }
    }

    class Factory(
        private val repository: ChefRepository,
        private val prefsRepository: UserPreferencesRepository,
        private val billingManager: ChefBillingManager,
        private val rewardedAdManager: RewardedScanAdManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository, prefsRepository, billingManager, rewardedAdManager) as T
        }
    }
}
