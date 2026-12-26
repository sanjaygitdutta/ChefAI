package com.chefai.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.chefai.app.service.ActiveKitchenTimer
import com.chefai.app.service.DailyReminderScheduler
import com.chefai.app.service.TimerHub
import com.chefai.app.ui.MainViewModel
import com.chefai.app.ui.screens.CookAlongScreen
import com.chefai.app.ui.screens.CookbookScreen
import com.chefai.app.ui.screens.FridgeScreen
import com.chefai.app.ui.screens.HomeDashboardScreen
import com.chefai.app.ui.screens.OnboardingScreen
import com.chefai.app.ui.screens.RecipeDetailScreen
import com.chefai.app.ui.screens.RecipesScreen
import com.chefai.app.ui.screens.ScannerScreen
import com.chefai.app.ui.screens.SettingsScreen
import com.chefai.app.ui.screens.ShoppingScreen
import com.chefai.app.ui.theme.ChefAiTheme
import com.chefai.app.ui.theme.ChefPalette

private object Routes {
    const val HOME = "home"
    const val FRIDGE = "fridge"
    const val RECIPES = "recipes"
    const val SHOPPING = "shopping"
    const val COOKBOOK = "cookbook"
    const val SCANNER = "scanner"
    const val DISH_SCANNER = "scanner/dish"
    const val SETTINGS = "settings"
    const val WELCOME_PREVIEW = "welcome_preview"
    const val RECIPE_DETAIL = "recipe/{recipeId}"
    const val COOK_ALONG = "cook/{recipeId}/{servings}"

    fun recipeDetail(id: String) = "recipe/$id"
    fun cookAlong(id: String, servings: Int) = "cook/$id/$servings"
}

private data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val MAIN_TABS = listOf(
    BottomTab(Routes.HOME, "Home", Icons.Rounded.Home),
    BottomTab(Routes.FRIDGE, "Fridge", Icons.Rounded.Kitchen),
    BottomTab(Routes.RECIPES, "Recipes", Icons.Rounded.RestaurantMenu),
    BottomTab(Routes.SHOPPING, "List", Icons.Rounded.ShoppingCart)
)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as ChefAiApplication
        val factory = MainViewModel.Factory(
            repository = app.repository,
            prefsRepository = app.preferencesRepository,
            billingManager = app.billingManager,
            rewardedAdManager = app.rewardedAdManager
        )

        setContent {
            ChefAiTheme {
                val viewModel: MainViewModel = viewModel(factory = factory)
                ChefAiRoot(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChefAiRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Refresh current day on app resume so midnight rollover updates Nutrition & Daily Picks automatically
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshCurrentDay()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val loadedPreferences by viewModel.preferencesState.collectAsState()
    val pantryItems by viewModel.pantryItems.collectAsState()
    val allRecipes by viewModel.allRecipes.collectAsState()
    val matchedRecipes by viewModel.matchedRecipes.collectAsState()
    val cookbookRecipes by viewModel.cookbookRecipes.collectAsState()
    val shoppingItems by viewModel.shoppingItems.collectAsState()
    val todayMealLogs by viewModel.todayMealLogs.collectAsState()
    val todayNutrition by viewModel.todayNutrition.collectAsState()
    val groceryPulse by viewModel.groceryPulse.collectAsState()
    val dailyDietaryPlan by viewModel.dailyDietaryPlan.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val maxMinutes by viewModel.maxMinutesFilter.collectAsState()
    val extraDietary by viewModel.extraDietaryFilters.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()
    val currentEpochDay by viewModel.currentEpochDay.collectAsState()
    val scanQuotaState by viewModel.scanQuotaState.collectAsState()
    val billingState by viewModel.billingState.collectAsState()
    val rewardedAdState by viewModel.rewardedAdState.collectAsState()
    val activeTimers by TimerHub.timers.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        statusBanner?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.clearBanner()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    fun requestNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun launchKitchenTimer(seconds: Int, label: String) {
        requestNotificationsIfNeeded()
        TimerHub.startTimer(context, seconds, label)
    }

    // Wait briefly for DataStore so returning users never see a 1-frame flash of Onboarding
    val preferences = loadedPreferences
    if (preferences == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ChefPalette.EspressoBg)
        )
        return
    }

    if (!preferences.onboardingCompleted) {
        OnboardingScreen(
            defaultPreloadStaples = true,
            onComplete = { dietary, allergies, skill, servings, appliances, persona, starters ->
                viewModel.completeOnboarding(dietary, allergies, skill, servings, appliances, persona, starters)
            }
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in MAIN_TABS.map { it.route }
    val showCompactTopBar = currentRoute in listOf(Routes.FRIDGE, Routes.RECIPES, Routes.SHOPPING)

    fun switchToTab(route: String) {
        navController.navigate(route) {
            popUpTo(Routes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = ChefPalette.EspressoBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                if (showCompactTopBar) {
                    val headerTitle = when (currentRoute) {
                        Routes.FRIDGE -> "My Fridge"
                        Routes.RECIPES -> "Recipes"
                        Routes.SHOPPING -> "Shopping List"
                        else -> "Chef Aika"
                    }
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = headerTitle,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = ChefPalette.GoldLight
                                )
                                Text(
                                    text = "${preferences.persona.label} • ${if (scanQuotaState.isPro) "Chef Aika Pro" else "Offline Core + Vision AI"}",
                                    fontSize = 11.sp,
                                    color = ChefPalette.MutedSand
                                )
                            }
                        },
                        actions = {
                            IconButton(onClick = { navController.navigate(Routes.SETTINGS) }) {
                                Icon(
                                    Icons.Rounded.Settings,
                                    contentDescription = "Settings",
                                    tint = ChefPalette.GoldLight
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = ChefPalette.RoastSurface
                        )
                    )
                    HorizontalDivider(color = ChefPalette.SubtleBorder, thickness = 1.dp)
                } else if (currentRoute == Routes.HOME) {
                    // Preserve clean status bar spacing on Home where the greeting header sits directly on the canvas
                    Box(modifier = Modifier.statusBarsPadding())
                }

                if (showBottomBar && activeTimers.isNotEmpty()) {
                    GlobalTimerBanner(
                        timers = activeTimers,
                        onDismiss = { timerId -> TimerHub.dismissTimer(context, timerId) }
                    )
                }
            }
        },
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(color = ChefPalette.SubtleBorder, thickness = 1.dp)
                    NavigationBar(
                        containerColor = ChefPalette.RoastSurface,
                        contentColor = ChefPalette.GoldLight,
                        tonalElevation = 0.dp
                    ) {
                        MAIN_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { if (!selected) switchToTab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = {
                                    Text(
                                        tab.label,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ChefPalette.EspressoBg,
                                    selectedTextColor = ChefPalette.GoldLight,
                                    indicatorColor = ChefPalette.Gold,
                                    unselectedIconColor = ChefPalette.MutedSand,
                                    unselectedTextColor = ChefPalette.MutedSand
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.HOME
            ) {
                composable(Routes.HOME) {
                    HomeDashboardScreen(
                        preferences = preferences,
                        pantryItems = pantryItems,
                        matchedRecipes = matchedRecipes,
                        cookbookRecipes = cookbookRecipes,
                        todayNutrition = todayNutrition,
                        todayMealLogs = todayMealLogs,
                        groceryPulse = groceryPulse,
                        dailyDietaryPlan = dailyDietaryPlan,
                        onOpenScanner = { navController.navigate(Routes.SCANNER) },
                        onOpenDishScanner = { navController.navigate(Routes.DISH_SCANNER) },
                        onOpenFridge = { switchToTab(Routes.FRIDGE) },
                        onOpenShopping = { switchToTab(Routes.SHOPPING) },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onOpenCookbook = { navController.navigate(Routes.COOKBOOK) },
                        onOpenAllRecipes = {
                            viewModel.clearRecipeFilters()
                            switchToTab(Routes.RECIPES)
                        },
                        onQuickFilterUnder20 = {
                            viewModel.applyQuickUnder20Filter()
                            switchToTab(Routes.RECIPES)
                        },
                        onQuickFilterDietary = { tagId ->
                            viewModel.applyQuickDietaryFilter(tagId)
                            switchToTab(Routes.RECIPES)
                        },
                        onStockStarterFridge = viewModel::stockStarterFridge,
                        onGenerateCustomRecipe = {
                            viewModel.generateCustomRecipeFromFridge { newId ->
                                navController.navigate(Routes.recipeDetail(newId))
                            }
                        },
                        onRecipeClick = { id -> navController.navigate(Routes.recipeDetail(id)) },
                        onToggleFavorite = viewModel::toggleFavorite,
                        onDeleteMealLog = viewModel::deleteMealLog,
                        onAddBuyNextToShopping = { itemName -> viewModel.addShoppingItem(itemName) },
                        onAddAllLowToShopping = viewModel::addAllLowStockToShopping,
                        onSubmitDailyCheckIn = { updates, addLow ->
                            viewModel.applyGroceryCheckIn(
                                updates = updates,
                                addLowToShopping = addLow,
                                sourceLabel = "Daily Check-In"
                            )
                        },
                        onDismissDailyCheckIn = viewModel::dismissDailyCheckInToday
                    )
                }

                composable(Routes.FRIDGE) {
                    FridgeScreen(
                        pantryItems = pantryItems,
                        onAddItem = { name, expiry -> viewModel.addPantryItem(name = name, expiryEpochDay = expiry) },
                        onRemoveItem = viewModel::removePantryItem,
                        onToggleStockLevel = viewModel::togglePantryStockLevel,
                        onClearAll = viewModel::clearPantry,
                        onOpenScanner = { navController.navigate(Routes.SCANNER) },
                        onGenerateCustomRecipe = {
                            viewModel.generateCustomRecipeFromFridge { newId ->
                                navController.navigate(Routes.recipeDetail(newId))
                            }
                        },
                        onBrowseMatches = { switchToTab(Routes.RECIPES) }
                    )
                }

                composable(Routes.RECIPES) {
                    RecipesScreen(
                        matchedRecipes = matchedRecipes,
                        isCatalogLoading = allRecipes.isEmpty(),
                        pantryCount = pantryItems.size,
                        searchQuery = searchQuery,
                        maxMinutesFilter = maxMinutes,
                        extraDietaryFilters = extraDietary,
                        onSearchChange = viewModel::updateSearchQuery,
                        onToggleMaxMinutes = viewModel::setMaxMinutesFilter,
                        onToggleDietary = viewModel::toggleExtraDietaryFilter,
                        onRecipeClick = { id -> navController.navigate(Routes.recipeDetail(id)) },
                        onToggleFavorite = viewModel::toggleFavorite,
                        onGenerateCustomRecipe = {
                            viewModel.generateCustomRecipeFromFridge { newId ->
                                navController.navigate(Routes.recipeDetail(newId))
                            }
                        }
                    )
                }

                composable(Routes.COOKBOOK) {
                    CookbookScreen(
                        recipes = cookbookRecipes,
                        onBack = { navController.popBackStack() },
                        onRecipeClick = { id -> navController.navigate(Routes.recipeDetail(id)) },
                        onToggleFavorite = viewModel::toggleFavorite
                    )
                }

                composable(Routes.SHOPPING) {
                    ShoppingScreen(
                        items = shoppingItems,
                        onAddItem = { name -> viewModel.addShoppingItem(name) },
                        onToggleItem = viewModel::toggleShoppingItem,
                        onDeleteItem = viewModel::deleteShoppingItem,
                        onMoveCheckedToPantry = viewModel::moveCheckedToPantry,
                        onClearChecked = viewModel::clearCheckedShopping
                    )
                }

                composable(Routes.SCANNER) {
                    ScannerScreen(
                        initialDishMode = false,
                        recipeCatalog = allRecipes,
                        userAllergies = preferences.allergies,
                        todayEpochDay = currentEpochDay,
                        scanQuotaState = scanQuotaState,
                        billingState = billingState,
                        rewardedAdState = rewardedAdState,
                        onBack = { navController.popBackStack() },
                        onPrepareRewardedAd = viewModel::prepareRewardedAd,
                        onRunCloudAiScan = { bytes, mode, detail ->
                            viewModel.scanPhotoWithCloudAi(bytes, mode, detail)
                        },
                        onWatchRewardedAd = { act, onOk, onErr ->
                            viewModel.showRewardedAdForBonusScans(act, onOk, onErr)
                        },
                        onSelectProPlan = { act, tier -> viewModel.launchProPurchase(act, tier) },
                        onRestorePurchases = viewModel::restoreProPurchases,
                        onClearBillingMessage = viewModel::clearBillingMessage,
                        onLookupBarcode = { code -> viewModel.lookupSavedBarcode(code) },
                        onRememberBarcode = { code, name -> viewModel.rememberBarcode(code, name) },
                        onConfirmIngredients = { picked ->
                            viewModel.addPantryItemsBulk(picked)
                            navController.popBackStack()
                        },
                        onOpenRecipe = { recipeId -> navController.navigate(Routes.recipeDetail(recipeId)) },
                        onCraftDishRecipe = { dish, onCreated ->
                            viewModel.craftRecipeFromVisionDish(dish, onCreated)
                        }
                    )
                }

                composable(Routes.DISH_SCANNER) {
                    ScannerScreen(
                        initialDishMode = true,
                        recipeCatalog = allRecipes,
                        userAllergies = preferences.allergies,
                        todayEpochDay = currentEpochDay,
                        scanQuotaState = scanQuotaState,
                        billingState = billingState,
                        rewardedAdState = rewardedAdState,
                        onBack = { navController.popBackStack() },
                        onPrepareRewardedAd = viewModel::prepareRewardedAd,
                        onRunCloudAiScan = { bytes, mode, detail ->
                            viewModel.scanPhotoWithCloudAi(bytes, mode, detail)
                        },
                        onWatchRewardedAd = { act, onOk, onErr ->
                            viewModel.showRewardedAdForBonusScans(act, onOk, onErr)
                        },
                        onSelectProPlan = { act, tier -> viewModel.launchProPurchase(act, tier) },
                        onRestorePurchases = viewModel::restoreProPurchases,
                        onClearBillingMessage = viewModel::clearBillingMessage,
                        onLookupBarcode = { code -> viewModel.lookupSavedBarcode(code) },
                        onRememberBarcode = { code, name -> viewModel.rememberBarcode(code, name) },
                        onConfirmIngredients = { picked ->
                            viewModel.addPantryItemsBulk(picked)
                            navController.popBackStack()
                        },
                        onOpenRecipe = { recipeId -> navController.navigate(Routes.recipeDetail(recipeId)) },
                        onCraftDishRecipe = { dish, onCreated ->
                            viewModel.craftRecipeFromVisionDish(dish, onCreated)
                        }
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        preferences = preferences,
                        todayEpochDay = currentEpochDay,
                        scanQuotaState = scanQuotaState,
                        billingState = billingState,
                        rewardedAdState = rewardedAdState,
                        onBack = { navController.popBackStack() },
                        onPrepareRewardedAd = viewModel::prepareRewardedAd,
                        onWatchRewardedAd = { act, onOk, onErr ->
                            viewModel.showRewardedAdForBonusScans(act, onOk, onErr)
                        },
                        onSelectProPlan = { act, tier -> viewModel.launchProPurchase(act, tier) },
                        onRestorePurchases = viewModel::restoreProPurchases,
                        onClearBillingMessage = viewModel::clearBillingMessage,
                        onPersonaChange = viewModel::updatePersona,
                        onDietaryChange = viewModel::updateDietaryTags,
                        onAllergiesChange = viewModel::updateAllergies,
                        onAppliancesChange = viewModel::updateAppliances,
                        onAutoReadChange = viewModel::updateAutoRead,
                        onSpeechRateChange = viewModel::updateSpeechRate,
                        onNutritionGoalsChange = viewModel::updateNutritionGoals,
                        onDailyReminderChange = { enabled, hour ->
                            if (enabled) requestNotificationsIfNeeded()
                            viewModel.updateDailyReminder(enabled, hour)
                            DailyReminderScheduler.sync(context, enabled, hour)
                        },
                        onReplayWelcome = { navController.navigate(Routes.WELCOME_PREVIEW) }
                    )
                }

                composable(Routes.WELCOME_PREVIEW) {
                    OnboardingScreen(
                        initialDietary = preferences.dietaryTags,
                        initialAllergies = preferences.allergies,
                        initialSkill = preferences.skillLevel,
                        initialServings = preferences.defaultServings,
                        initialAppliances = preferences.appliances,
                        initialPersona = preferences.persona,
                        defaultPreloadStaples = pantryItems.isEmpty(),
                        onComplete = { dietary, allergies, skill, servings, appliances, persona, starters ->
                            viewModel.completeOnboarding(dietary, allergies, skill, servings, appliances, persona, starters)
                            navController.popBackStack()
                        }
                    )
                }

                composable(
                    route = Routes.RECIPE_DETAIL,
                    arguments = listOf(navArgument("recipeId") { type = NavType.StringType })
                ) { entry ->
                    val id = entry.arguments?.getString("recipeId").orEmpty()
                    val recipe by viewModel.observeRecipe(id).collectAsState(initial = null)
                    RecipeDetailScreen(
                        recipe = recipe,
                        pantryItems = pantryItems,
                        onBack = { navController.popBackStack() },
                        onToggleFavorite = { viewModel.toggleFavorite(id) },
                        onDeleteCustom = {
                            viewModel.deleteCustomRecipe(id)
                            navController.popBackStack()
                        },
                        onLogMeal = {
                            recipe?.let { viewModel.logMeal(it, servings = 1) }
                        },
                        onSubmitPostCookCheckIn = { updates, addLow ->
                            recipe?.let { cooked ->
                                viewModel.applyGroceryCheckIn(
                                    updates = updates,
                                    addLowToShopping = addLow,
                                    sourceLabel = cooked.name,
                                    cookedRecipe = cooked,
                                    servingsLogged = 1
                                )
                            }
                        },
                        onStartCookAlong = { servings ->
                            navController.navigate(Routes.cookAlong(id, servings))
                        },
                        onAddMissingToShopping = { missing ->
                            viewModel.addMissingToShoppingList(missing, recipe?.name ?: "Recipe")
                        },
                        onStartQuickTimer = { secs, label -> launchKitchenTimer(secs, label) }
                    )
                }

                composable(
                    route = Routes.COOK_ALONG,
                    arguments = listOf(
                        navArgument("recipeId") { type = NavType.StringType },
                        navArgument("servings") { type = NavType.IntType }
                    )
                ) { entry ->
                    val id = entry.arguments?.getString("recipeId").orEmpty()
                    val servings = entry.arguments?.getInt("servings") ?: 2
                    val recipe by viewModel.observeRecipe(id).collectAsState(initial = null)
                    CookAlongScreen(
                        recipe = recipe,
                        servings = servings,
                        preferences = preferences,
                        activeTimers = activeTimers,
                        pantryItems = pantryItems,
                        onBack = { navController.popBackStack() },
                        onFinishedRecipe = { viewModel.markCooked(id) },
                        onSubmitPostCookCheckIn = { updates, addLow ->
                            recipe?.let { cooked ->
                                viewModel.applyGroceryCheckIn(
                                    updates = updates,
                                    addLowToShopping = addLow,
                                    sourceLabel = cooked.name,
                                    cookedRecipe = cooked,
                                    servingsLogged = 1
                                )
                            }
                        },
                        onSwitchPersona = viewModel::updatePersona,
                        onStartTimer = { secs, label -> launchKitchenTimer(secs, label) },
                        onDismissTimer = { timerId -> TimerHub.dismissTimer(context, timerId) }
                    )
                }
            }
        }
    }
}

@Composable
private fun GlobalTimerBanner(
    timers: List<ActiveKitchenTimer>,
    onDismiss: (String) -> Unit
) {
    val nextTimer = timers.first()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (nextTimer.isFinished) ChefPalette.FieryRed else ChefPalette.WarmCardElevated
            )
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Rounded.Timer,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = ChefPalette.Cream
            )
            Text(
                text = "${nextTimer.label}: ${if (nextTimer.isFinished) "DONE!" else nextTimer.formattedTime()}" +
                    if (timers.size > 1) " (+${timers.size - 1} more)" else "",
                color = ChefPalette.Cream,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }
        IconButton(
            onClick = { onDismiss(nextTimer.id) },
            modifier = Modifier.size(24.dp)
        ) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = "Dismiss",
                tint = ChefPalette.Cream,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
