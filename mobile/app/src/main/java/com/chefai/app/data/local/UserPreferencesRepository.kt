package com.chefai.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.chefai.app.data.model.ChefPersona
import com.chefai.app.data.model.CookingSkill
import com.chefai.app.data.model.UserPreferences
import com.chefai.app.domain.vision.ScanQuotaState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.chefDataStore: DataStore<Preferences> by preferencesDataStore(name = "chef_ai_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DIETARY_TAGS = stringSetPreferencesKey("dietary_tags")
        val ALLERGIES = stringSetPreferencesKey("allergies")
        val SKILL_LEVEL = stringPreferencesKey("skill_level")
        val DEFAULT_SERVINGS = intPreferencesKey("default_servings")
        val APPLIANCES = stringSetPreferencesKey("appliances")
        val PERSONA = stringPreferencesKey("persona")
        val AUTO_READ_STEPS = booleanPreferencesKey("auto_read_steps")
        val TTS_SPEECH_RATE = floatPreferencesKey("tts_speech_rate")
        val DAILY_CALORIE_GOAL = intPreferencesKey("daily_calorie_goal")
        val DAILY_PROTEIN_GOAL = intPreferencesKey("daily_protein_goal")
        val LAST_GROCERY_CHECK_DAY = longPreferencesKey("last_grocery_check_day")
        val DAILY_REMINDER_ENABLED = booleanPreferencesKey("daily_reminder_enabled")
        val DAILY_REMINDER_HOUR = intPreferencesKey("daily_reminder_hour")
        val ANONYMOUS_DEVICE_ID = stringPreferencesKey("anonymous_device_id")
        val AI_SCAN_EPOCH_DAY = longPreferencesKey("ai_scan_epoch_day")
        val AI_FREE_SCANS_USED = intPreferencesKey("ai_free_scans_used")
        val AI_BONUS_SCANS_REMAINING = intPreferencesKey("ai_bonus_scans_remaining")
        val AI_AD_REWARDS_CLAIMED = intPreferencesKey("ai_ad_rewards_claimed")
        val AI_QUOTA_TOKEN = stringPreferencesKey("ai_quota_token")
        val IS_PRO_CACHED = booleanPreferencesKey("is_pro_cached")
        val PRO_PURCHASE_TOKEN = stringPreferencesKey("pro_purchase_token")
    }

    val preferencesFlow: Flow<UserPreferences> = context.chefDataStore.data.map { prefs ->
        UserPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            dietaryTags = prefs[Keys.DIETARY_TAGS] ?: emptySet(),
            allergies = prefs[Keys.ALLERGIES] ?: emptySet(),
            skillLevel = prefs[Keys.SKILL_LEVEL]?.let { name ->
                CookingSkill.entries.firstOrNull { it.name == name }
            } ?: CookingSkill.BEGINNER,
            defaultServings = prefs[Keys.DEFAULT_SERVINGS] ?: 2,
            appliances = prefs[Keys.APPLIANCES]
                ?: setOf("stovetop", "oven", "microwave", "no-cook"),
            persona = prefs[Keys.PERSONA]?.let { name ->
                ChefPersona.entries.firstOrNull { it.name == name }
            } ?: ChefPersona.WARM,
            autoReadSteps = prefs[Keys.AUTO_READ_STEPS] ?: true,
            ttsSpeechRate = prefs[Keys.TTS_SPEECH_RATE] ?: 1.0f,
            dailyCalorieGoal = prefs[Keys.DAILY_CALORIE_GOAL] ?: 2000,
            dailyProteinGoal = prefs[Keys.DAILY_PROTEIN_GOAL] ?: 90,
            lastGroceryCheckEpochDay = prefs[Keys.LAST_GROCERY_CHECK_DAY] ?: 0L,
            dailyReminderEnabled = prefs[Keys.DAILY_REMINDER_ENABLED] ?: false,
            dailyReminderHour = prefs[Keys.DAILY_REMINDER_HOUR] ?: 19,
            anonymousDeviceId = prefs[Keys.ANONYMOUS_DEVICE_ID] ?: "",
            aiScanEpochDay = prefs[Keys.AI_SCAN_EPOCH_DAY] ?: 0L,
            aiFreeScansUsed = prefs[Keys.AI_FREE_SCANS_USED] ?: 0,
            aiBonusScansRemaining = prefs[Keys.AI_BONUS_SCANS_REMAINING] ?: 0,
            aiAdRewardsClaimed = prefs[Keys.AI_AD_REWARDS_CLAIMED] ?: 0,
            aiQuotaToken = prefs[Keys.AI_QUOTA_TOKEN] ?: "",
            isProCached = prefs[Keys.IS_PRO_CACHED] ?: false,
            proPurchaseTokenCached = prefs[Keys.PRO_PURCHASE_TOKEN] ?: ""
        )
    }

    suspend fun getOrCreateDeviceId(): String {
        val current = context.chefDataStore.data.first()[Keys.ANONYMOUS_DEVICE_ID]
        if (!current.isNullOrBlank()) return current
        val generated = UUID.randomUUID().toString()
        context.chefDataStore.edit { it[Keys.ANONYMOUS_DEVICE_ID] = generated }
        return generated
    }

    suspend fun saveScanQuotaState(state: ScanQuotaState) {
        context.chefDataStore.edit { prefs ->
            prefs[Keys.AI_SCAN_EPOCH_DAY] = state.epochDay
            prefs[Keys.AI_FREE_SCANS_USED] = state.usedFreeToday
            prefs[Keys.AI_BONUS_SCANS_REMAINING] = state.bonusScansRemaining
            prefs[Keys.AI_AD_REWARDS_CLAIMED] = state.adRewardsClaimedToday
            prefs[Keys.AI_QUOTA_TOKEN] = state.signedQuotaToken
        }
    }

    suspend fun saveProEntitlement(isPro: Boolean, purchaseToken: String) {
        context.chefDataStore.edit { prefs ->
            prefs[Keys.IS_PRO_CACHED] = isPro
            prefs[Keys.PRO_PURCHASE_TOKEN] = if (isPro) purchaseToken else ""
        }
    }

    suspend fun completeOnboarding(
        dietaryTags: Set<String>,
        allergies: Set<String>,
        skillLevel: CookingSkill,
        defaultServings: Int,
        appliances: Set<String>,
        persona: ChefPersona
    ) {
        context.chefDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = true
            prefs[Keys.DIETARY_TAGS] = dietaryTags
            prefs[Keys.ALLERGIES] = allergies
            prefs[Keys.SKILL_LEVEL] = skillLevel.name
            prefs[Keys.DEFAULT_SERVINGS] = defaultServings
            prefs[Keys.APPLIANCES] = appliances.ifEmpty { setOf("stovetop", "no-cook") }
            prefs[Keys.PERSONA] = persona.name
        }
    }

    suspend fun updateDietaryTags(tags: Set<String>) {
        context.chefDataStore.edit { it[Keys.DIETARY_TAGS] = tags }
    }

    suspend fun updateAllergies(allergies: Set<String>) {
        context.chefDataStore.edit { it[Keys.ALLERGIES] = allergies }
    }

    suspend fun updateAppliances(appliances: Set<String>) {
        context.chefDataStore.edit {
            it[Keys.APPLIANCES] = appliances.ifEmpty { setOf("stovetop", "no-cook") }
        }
    }

    suspend fun updateSkillLevel(skill: CookingSkill) {
        context.chefDataStore.edit { it[Keys.SKILL_LEVEL] = skill.name }
    }

    suspend fun updateDefaultServings(servings: Int) {
        context.chefDataStore.edit { it[Keys.DEFAULT_SERVINGS] = servings.coerceIn(1, 12) }
    }

    suspend fun updatePersona(persona: ChefPersona) {
        context.chefDataStore.edit { it[Keys.PERSONA] = persona.name }
    }

    suspend fun updateAutoReadSteps(enabled: Boolean) {
        context.chefDataStore.edit { it[Keys.AUTO_READ_STEPS] = enabled }
    }

    suspend fun updateSpeechRate(rate: Float) {
        context.chefDataStore.edit { it[Keys.TTS_SPEECH_RATE] = rate.coerceIn(0.6f, 1.6f) }
    }

    suspend fun updateNutritionGoals(calorieGoal: Int, proteinGoal: Int) {
        context.chefDataStore.edit {
            it[Keys.DAILY_CALORIE_GOAL] = calorieGoal.coerceIn(1000, 5000)
            it[Keys.DAILY_PROTEIN_GOAL] = proteinGoal.coerceIn(30, 300)
        }
    }

    suspend fun markGroceryCheckInDone(epochDay: Long) {
        context.chefDataStore.edit {
            it[Keys.LAST_GROCERY_CHECK_DAY] = epochDay
        }
    }

    suspend fun updateDailyReminder(enabled: Boolean, hour: Int) {
        context.chefDataStore.edit {
            it[Keys.DAILY_REMINDER_ENABLED] = enabled
            it[Keys.DAILY_REMINDER_HOUR] = hour.coerceIn(6, 22)
        }
    }

    suspend fun resetAll() {
        context.chefDataStore.edit { it.clear() }
    }
}
