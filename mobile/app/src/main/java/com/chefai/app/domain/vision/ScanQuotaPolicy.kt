package com.chefai.app.domain.vision

/**
 * Pure-Kotlin daily AI scan quota engine (100% JVM-testable).
 *
 * Business & Trust Policy:
 * - Every user gets [DAILY_FREE_LIMIT] (3) free AI Vision scans every day, automatically resetting at midnight.
 * - Offline Label/Receipt OCR, Barcode Scanner, and all 412 Recipes are ALWAYS unlimited and free.
 * - Free users who finish their 3 daily scans can watch 1 short Rewarded Ad for +[REWARDED_AD_BONUS] (3) bonus scans
 *   (up to [MAX_AD_REWARDS_PER_DAY] ad bonuses/day), or subscribe to Chef Aika Pro for unlimited AI scans.
 */
object ScanQuotaPolicy {
    const val DAILY_FREE_LIMIT = 3
    const val REWARDED_AD_BONUS = 3
    const val MAX_AD_REWARDS_PER_DAY = 4
}

data class ScanQuotaState(
    val epochDay: Long = 0L,
    val usedFreeToday: Int = 0,
    val bonusScansRemaining: Int = 0,
    val adRewardsClaimedToday: Int = 0,
    val isPro: Boolean = false,
    val signedQuotaToken: String = ""
) {
    fun normalizedForDay(todayEpochDay: Long): ScanQuotaState {
        if (epochDay == todayEpochDay) return this
        return copy(
            epochDay = todayEpochDay,
            usedFreeToday = 0,
            // Unused bonus scans earned today do not roll across days so daily server/client state stays aligned
            bonusScansRemaining = 0,
            adRewardsClaimedToday = 0,
            signedQuotaToken = ""
        )
    }

    fun freeRemaining(todayEpochDay: Long): Int {
        val norm = normalizedForDay(todayEpochDay)
        if (norm.isPro) return ScanQuotaPolicy.DAILY_FREE_LIMIT
        return (ScanQuotaPolicy.DAILY_FREE_LIMIT - norm.usedFreeToday).coerceAtLeast(0)
    }

    fun bonusRemaining(todayEpochDay: Long): Int {
        val norm = normalizedForDay(todayEpochDay)
        if (norm.isPro) return 0
        return norm.bonusScansRemaining.coerceAtLeast(0)
    }

    fun totalRemaining(todayEpochDay: Long): Int {
        val norm = normalizedForDay(todayEpochDay)
        if (norm.isPro) return Int.MAX_VALUE
        return freeRemaining(todayEpochDay) + bonusRemaining(todayEpochDay)
    }

    fun canRunAiScan(todayEpochDay: Long): Boolean =
        isPro || totalRemaining(todayEpochDay) > 0

    fun canWatchRewardedAd(todayEpochDay: Long): Boolean {
        val norm = normalizedForDay(todayEpochDay)
        return !norm.isPro && norm.adRewardsClaimedToday < ScanQuotaPolicy.MAX_AD_REWARDS_PER_DAY
    }

    fun consumeOneScan(todayEpochDay: Long): ScanQuotaState {
        val norm = normalizedForDay(todayEpochDay)
        if (norm.isPro) return norm
        val freeLeft = (ScanQuotaPolicy.DAILY_FREE_LIMIT - norm.usedFreeToday).coerceAtLeast(0)
        return if (freeLeft > 0) {
            norm.copy(usedFreeToday = norm.usedFreeToday + 1)
        } else if (norm.bonusScansRemaining > 0) {
            norm.copy(bonusScansRemaining = norm.bonusScansRemaining - 1)
        } else {
            norm
        }
    }

    fun grantRewardedAdBonus(
        todayEpochDay: Long,
        bonus: Int = ScanQuotaPolicy.REWARDED_AD_BONUS
    ): ScanQuotaState {
        val norm = normalizedForDay(todayEpochDay)
        if (norm.isPro) return norm
        if (norm.adRewardsClaimedToday >= ScanQuotaPolicy.MAX_AD_REWARDS_PER_DAY) return norm
        return norm.copy(
            bonusScansRemaining = norm.bonusScansRemaining + bonus.coerceAtLeast(1),
            adRewardsClaimedToday = norm.adRewardsClaimedToday + 1
        )
    }

    fun syncFromServer(
        todayEpochDay: Long,
        freeRemainingFromServer: Int,
        bonusRemainingFromServer: Int,
        adRewardsClaimedFromServer: Int,
        newSignedToken: String
    ): ScanQuotaState {
        val norm = normalizedForDay(todayEpochDay)
        if (norm.isPro) {
            return norm.copy(signedQuotaToken = newSignedToken.ifBlank { norm.signedQuotaToken })
        }
        val usedFree = (ScanQuotaPolicy.DAILY_FREE_LIMIT - freeRemainingFromServer)
            .coerceIn(0, ScanQuotaPolicy.DAILY_FREE_LIMIT)
        return norm.copy(
            usedFreeToday = usedFree,
            bonusScansRemaining = bonusRemainingFromServer.coerceAtLeast(0),
            adRewardsClaimedToday = adRewardsClaimedFromServer.coerceAtLeast(norm.adRewardsClaimedToday),
            signedQuotaToken = newSignedToken.ifBlank { norm.signedQuotaToken }
        )
    }
}
