package com.chefai.app.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.chefai.app.ChefAiApplication
import com.chefai.app.MainActivity
import com.chefai.app.R
import com.chefai.app.data.model.DailyNutritionSummary
import com.chefai.app.domain.engine.DailyKitchenPlanner
import com.chefai.app.domain.engine.RecipeMatcherEngine
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * 100% Offline local notification worker powered by Android WorkManager.
 * Zero backend servers, zero Firebase, zero exact-alarm permissions.
 * Delivers one helpful daily kitchen stock & dietary meal reminder when opted-in by the user.
 */
class DailyKitchenReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        val app = applicationContext as? ChefAiApplication ?: return Result.success()
        val prefs = app.preferencesRepository.preferencesFlow.first()
        if (!prefs.dailyReminderEnabled) return Result.success()

        val todayEpoch = LocalDate.now().toEpochDay()
        val pantry = app.repository.getPantrySnapshotOnce()
        val activeShopping = app.repository.getActiveShoppingSnapshotOnce()
        val allRecipes = app.repository.getAllRecipesOnce()

        val matched = RecipeMatcherEngine.rankRecipes(
            recipes = allRecipes,
            pantry = pantry,
            preferences = prefs,
            activeDietaryFilters = prefs.dietaryTags,
            todayEpochDay = todayEpoch
        )
        val pulse = DailyKitchenPlanner.buildGroceryPulse(
            pantry = pantry,
            shoppingItems = activeShopping,
            matchedRecipes = matched,
            todayEpochDay = todayEpoch
        )
        val plan = DailyKitchenPlanner.buildDailyDietaryPlan(
            allRecipes = allRecipes,
            pantry = pantry,
            preferences = prefs,
            todayNutrition = DailyNutritionSummary(),
            pulse = pulse,
            todayEpochDay = todayEpoch
        )

        val statusSummary = buildList {
            if (pulse.runningLowItems.isNotEmpty()) add("${pulse.runningLowItems.size} low")
            if (pulse.expiringSoonItems.isNotEmpty()) add("${pulse.expiringSoonItems.size} expiring soon")
            if (pulse.toBuyCount > 0) add("${pulse.toBuyCount} on list")
        }.joinToString(" • ")

        val featured = plan.mainMealPick ?: plan.morningOrLightPick
        val body = buildString {
            if (statusSummary.isNotBlank()) {
                append("Kitchen status: $statusSummary. ")
            }
            if (featured != null) {
                append("Today's pick: ${featured.recipe.name} (${featured.recipe.proteinGrams}g protein). ")
            }
            append("Tap for your 5-sec grocery check-in!")
        }

        DailyReminderScheduler.ensureChannel(applicationContext)

        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            1401,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, DailyReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_chef_timer)
            .setContentTitle("Chef Aika • Daily Kitchen & Diet Pick")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
        }

        return Result.success()
    }

    companion object {
        private const val NOTIFICATION_ID = 1401
    }
}

object DailyReminderScheduler {
    const val CHANNEL_ID = "chef_aika_daily_kitchen"
    private const val WORK_NAME = "chef_aika_daily_kitchen_reminder"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Daily Kitchen & Diet Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Optional once-a-day offline kitchen stock check-in and personalized meal pick."
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun sync(context: Context, enabled: Boolean, reminderHour: Int) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        ensureChannel(context)

        val safeHour = reminderHour.coerceIn(6, 22)
        val now = LocalDateTime.now()
        var target = now.withHour(safeHour).withMinute(0).withSecond(0).withNano(0)
        if (!target.isAfter(now.plusMinutes(5))) {
            target = target.plusDays(1)
        }
        val initialDelayMinutes = Duration.between(now, target).toMinutes().coerceAtLeast(15L)

        val request = PeriodicWorkRequestBuilder<DailyKitchenReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
            .build()

        workManager.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}
