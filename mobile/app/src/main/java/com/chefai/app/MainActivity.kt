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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.chefai.app.service.TimerHub
import com.chefai.app.ui.MainViewModel
import com.chefai.app.ui.screens.CookAlongScreen
import com.chefai.app.ui.screens.CookbookScreen
import com.chefai.app.ui.screens.FridgeScreen
import com.chefai.app.ui.screens.OnboardingScreen
import com.chefai.app.ui.screens.RecipeDetailScreen
import com.chefai.app.ui.screens.RecipesScreen
import com.chefai.app.ui.screens.ScannerScreen
import com.chefai.app.ui.screens.SettingsScreen
import com.chefai.app.ui.screens.ShoppingScreen
import com.chefai.app.ui.theme.ChefAiTheme
import com.chefai.app.ui.theme.ChefPalette

private object Routes {
    const val FRIDGE = "fridge"
    const val RECIPES = "recipes"
    const val COOKBOOK = "cookbook"
    const val SHOPPING = "shopping"
    const val SCANNER = "scanner"
    const val SETTINGS = "settings"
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
    BottomTab(Routes.FRIDGE, "Fridge", Icons.Default.Kitchen),
    BottomTab(Routes.RECIPES, "Recipes", Icons.Default.RestaurantMenu),
    BottomTab(Routes.COOKBOOK, "Cookbook", Icons.Default.Book),
    BottomTab(Routes.SHOPPING, "List", Icons.Default.ShoppingCart)
)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as ChefAiApplication
        val factory = MainViewModel.Factory(app.repository, app.preferencesRepository)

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
    val preferences by viewModel.preferences.collectAsState()
    val pantryItems by viewModel.pantryItems.collectAsState()
    val matchedRecipes by viewModel.matchedRecipes.collectAsState()
    val cookbookRecipes by viewModel.cookbookRecipes.collectAsState()
    val shoppingItems by viewModel.shoppingItems.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val maxMinutes by viewModel.maxMinutesFilter.collectAsState()
    val extraDietary by viewModel.extraDietaryFilters.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()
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

    fun launchKitchenTimer(seconds: Int, label: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        TimerHub.startTimer(context, seconds, label)
    }

    if (!preferences.onboardingCompleted) {
        OnboardingScreen(
            onComplete = { dietary, allergies, skill, servings, appliances, persona ->
                viewModel.completeOnboarding(dietary, allergies, skill, servings, appliances, persona)
            }
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showMainChrome = currentRoute in MAIN_TABS.map { it.route }

    Scaffold(
        containerColor = ChefPalette.EspressoBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (showMainChrome) {
                Column {
                    TopAppBar(
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("🍳", fontSize = 22.sp)
                                Column {
                                    Text(
                                        "Chef AI",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ChefPalette.GoldLight,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "${preferences.persona.label} • Offline",
                                        fontSize = 11.sp,
                                        color = ChefPalette.MutedSand
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(onClick = { navController.navigate(Routes.SETTINGS) }) {
                                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = ChefPalette.GoldLight)
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = ChefPalette.RoastSurface
                        )
                    )

                    if (activeTimers.isNotEmpty()) {
                        val nextTimer = activeTimers.first()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (nextTimer.isFinished) ChefPalette.FieryRed else ChefPalette.WarmCardElevated
                                )
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(16.dp), tint = ChefPalette.Cream)
                                Text(
                                    text = "${nextTimer.label}: ${if (nextTimer.isFinished) "DONE!" else nextTimer.formattedTime()}" +
                                        if (activeTimers.size > 1) " (+${activeTimers.size - 1} more)" else "",
                                    color = ChefPalette.Cream,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            IconButton(
                                onClick = { TimerHub.dismissTimer(context, nextTimer.id) },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = ChefPalette.Cream, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (showMainChrome) {
                NavigationBar(
                    containerColor = ChefPalette.RoastSurface,
                    contentColor = ChefPalette.GoldLight
                ) {
                    MAIN_TABS.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    navController.navigate(tab.route) {
                                        popUpTo(Routes.FRIDGE) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, fontSize = 11.sp) },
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
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.FRIDGE
            ) {
                composable(Routes.FRIDGE) {
                    FridgeScreen(
                        pantryItems = pantryItems,
                        onAddItem = { name, expiry -> viewModel.addPantryItem(name = name, expiryEpochDay = expiry) },
                        onRemoveItem = viewModel::removePantryItem,
                        onClearAll = viewModel::clearPantry,
                        onOpenScanner = { navController.navigate(Routes.SCANNER) },
                        onGenerateCustomRecipe = {
                            viewModel.generateCustomRecipeFromFridge { newId ->
                                navController.navigate(Routes.recipeDetail(newId))
                            }
                        },
                        onBrowseMatches = {
                            navController.navigate(Routes.RECIPES) {
                                popUpTo(Routes.FRIDGE) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }

                composable(Routes.RECIPES) {
                    RecipesScreen(
                        matchedRecipes = matchedRecipes,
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
                        onBack = { navController.popBackStack() },
                        onConfirmIngredients = { picked ->
                            viewModel.addPantryItemsBulk(picked)
                            navController.popBackStack()
                        }
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        preferences = preferences,
                        onBack = { navController.popBackStack() },
                        onPersonaChange = viewModel::updatePersona,
                        onDietaryChange = viewModel::updateDietaryTags,
                        onAllergiesChange = viewModel::updateAllergies,
                        onAppliancesChange = viewModel::updateAppliances,
                        onAutoReadChange = viewModel::updateAutoRead,
                        onSpeechRateChange = viewModel::updateSpeechRate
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
                        onBack = { navController.popBackStack() },
                        onFinishedRecipe = { viewModel.markCooked(id) },
                        onSwitchPersona = viewModel::updatePersona,
                        onStartTimer = { secs, label -> launchKitchenTimer(secs, label) },
                        onDismissTimer = { timerId -> TimerHub.dismissTimer(context, timerId) }
                    )
                }
            }
        }
    }
}
