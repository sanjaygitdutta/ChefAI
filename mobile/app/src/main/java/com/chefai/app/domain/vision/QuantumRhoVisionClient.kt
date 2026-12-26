package com.chefai.app.domain.vision

import android.util.Base64
import com.chefai.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

enum class VisionScanMode(val apiValue: String) {
    INGREDIENTS("ingredients"),
    DISH("dish")
}

enum class VisionDetailLevel(val apiValue: String, val label: String) {
    LOW("low", "1–3 Items (Fast)"),
    MEDIUM("medium", "Whole Fridge Shelf")
}

@Serializable
data class VisionScanRequest(
    val mode: String,
    val mimeType: String = "image/jpeg",
    val detail: String = "low",
    val imageBase64: String,
    val isPro: Boolean = false,
    val proPurchaseToken: String = "",
    val quotaToken: String = ""
)

@Serializable
data class RewardAdRequest(
    val quotaToken: String = ""
)

@Serializable
data class ServerQuotaDto(
    val dailyLimit: Int = ScanQuotaPolicy.DAILY_FREE_LIMIT,
    val usedToday: Int = 0,
    val freeRemaining: Int = ScanQuotaPolicy.DAILY_FREE_LIMIT,
    val bonusRemaining: Int = 0,
    val remaining: Int = ScanQuotaPolicy.DAILY_FREE_LIMIT,
    val adRewardsClaimedToday: Int = 0,
    val maxAdRewardsPerDay: Int = ScanQuotaPolicy.MAX_AD_REWARDS_PER_DAY,
    val isPro: Boolean = false,
    val resetDateUtc: String = "",
    val quotaToken: String = ""
)

@Serializable
data class VisionIngredientItem(
    val name: String,
    val quantityHint: String = "",
    val confidence: Int = 90,
    val category: String = "Other"
)

@Serializable
data class VisionIngredientsResult(
    val isFoodScene: Boolean = false,
    val sceneSummary: String = "",
    val items: List<VisionIngredientItem> = emptyList()
)

@Serializable
data class VisionDishResult(
    val isFoodDish: Boolean = false,
    val dishName: String = "",
    val confidence: Int = 0,
    val cuisine: String = "",
    val summary: String = "",
    val keyIngredients: List<String> = emptyList(),
    val estimatedCalories: Int = 0,
    val estimatedProteinGrams: Int = 0,
    val alternateNames: List<String> = emptyList()
)

@Serializable
private data class IngredientsApiResponse(
    val ok: Boolean = false,
    val error: String = "",
    val message: String = "",
    val modelUsed: String = "",
    val quota: ServerQuotaDto? = null,
    val result: VisionIngredientsResult? = null
)

@Serializable
private data class DishApiResponse(
    val ok: Boolean = false,
    val error: String = "",
    val message: String = "",
    val modelUsed: String = "",
    val quota: ServerQuotaDto? = null,
    val result: VisionDishResult? = null
)

@Serializable
private data class RewardAdApiResponse(
    val ok: Boolean = false,
    val error: String = "",
    val message: String = "",
    val bonusAdded: Int = 0,
    val quota: ServerQuotaDto? = null
)

sealed interface VisionScanApiOutcome {
    data class IngredientsSuccess(
        val items: List<VisionIngredientItem>,
        val sceneSummary: String,
        val isFoodScene: Boolean,
        val modelUsed: String,
        val serverQuota: ServerQuotaDto?
    ) : VisionScanApiOutcome

    data class DishSuccess(
        val dish: VisionDishResult,
        val modelUsed: String,
        val serverQuota: ServerQuotaDto?
    ) : VisionScanApiOutcome

    data class DailyLimitReached(
        val message: String,
        val serverQuota: ServerQuotaDto?
    ) : VisionScanApiOutcome

    data class OfflineOrUnreachable(val message: String) : VisionScanApiOutcome
    data class Error(val message: String) : VisionScanApiOutcome
}

/**
 * Lightweight, zero-dependency HTTP client for QuantumRho's Cloudflare Worker Vision AI Proxy.
 * Uses Android's built-in HttpURLConnection to keep DEX footprint minimal (< 6 MB).
 */
object QuantumRhoVisionClient {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    /**
     * Pure-Kotlin parser so JSON decoding, error mapping, and 429 quota handling are 100% JVM unit-tested.
     */
    fun parseScanResponse(
        httpCode: Int,
        responseBody: String,
        mode: VisionScanMode
    ): VisionScanApiOutcome {
        return when (mode) {
            VisionScanMode.INGREDIENTS -> {
                val parsed = runCatching {
                    json.decodeFromString<IngredientsApiResponse>(responseBody)
                }.getOrNull()

                if (httpCode == 429 || parsed?.error == "DAILY_LIMIT_REACHED") {
                    return VisionScanApiOutcome.DailyLimitReached(
                        message = parsed?.message?.ifBlank { null }
                            ?: "You used all 3 free AI scans today. Watch a short ad for +3 scans or upgrade to Chef Aika Pro.",
                        serverQuota = parsed?.quota
                    )
                }
                if (httpCode !in 200..299 || parsed == null || !parsed.ok || parsed.result == null) {
                    return VisionScanApiOutcome.Error(
                        parsed?.message?.ifBlank { null }
                            ?: "Vision AI couldn't analyze this photo right now (HTTP $httpCode). Try Offline Label OCR or retry."
                    )
                }
                val filteredItems = parsed.result.items
                    .filter { it.name.isNotBlank() && it.confidence >= 60 }
                    .distinctBy { it.name.lowercase().trim() }

                VisionScanApiOutcome.IngredientsSuccess(
                    items = filteredItems,
                    sceneSummary = parsed.result.sceneSummary,
                    isFoodScene = parsed.result.isFoodScene,
                    modelUsed = parsed.modelUsed,
                    serverQuota = parsed.quota
                )
            }

            VisionScanMode.DISH -> {
                val parsed = runCatching {
                    json.decodeFromString<DishApiResponse>(responseBody)
                }.getOrNull()

                if (httpCode == 429 || parsed?.error == "DAILY_LIMIT_REACHED") {
                    return VisionScanApiOutcome.DailyLimitReached(
                        message = parsed?.message?.ifBlank { null }
                            ?: "You used all 3 free AI scans today. Watch a short ad for +3 scans or upgrade to Chef Aika Pro.",
                        serverQuota = parsed?.quota
                    )
                }
                if (httpCode !in 200..299 || parsed == null || !parsed.ok || parsed.result == null) {
                    return VisionScanApiOutcome.Error(
                        parsed?.message?.ifBlank { null }
                            ?: "Dish AI couldn't analyze this photo right now (HTTP $httpCode). Please retry."
                    )
                }
                VisionScanApiOutcome.DishSuccess(
                    dish = parsed.result,
                    modelUsed = parsed.modelUsed,
                    serverQuota = parsed.quota
                )
            }
        }
    }

    suspend fun scanPhoto(
        jpegBytes: ByteArray,
        mode: VisionScanMode,
        detail: VisionDetailLevel,
        deviceId: String,
        isPro: Boolean,
        proPurchaseToken: String,
        quotaToken: String,
        baseUrl: String = BuildConfig.VISION_PROXY_BASE_URL
    ): VisionScanApiOutcome = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (cleanBase.isBlank()) {
            return@withContext VisionScanApiOutcome.OfflineOrUnreachable(
                "QuantumRho Vision AI endpoint is not configured yet — use Offline Label/Receipt OCR or Barcode right now."
            )
        }

        val imageBase64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val payload = json.encodeToString(
            VisionScanRequest(
                mode = mode.apiValue,
                mimeType = "image/jpeg",
                detail = detail.apiValue,
                imageBase64 = imageBase64,
                isPro = isPro,
                proPurchaseToken = if (isPro) proPurchaseToken else "",
                quotaToken = quotaToken
            )
        )

        executePost(
            urlStr = "$cleanBase/v1/vision/scan",
            jsonBody = payload,
            deviceId = deviceId
        ).fold(
            onSuccess = { (code, body) -> parseScanResponse(code, body, mode) },
            onFailure = { err ->
                when (err) {
                    is UnknownHostException, is SocketTimeoutException, is IOException ->
                        VisionScanApiOutcome.OfflineOrUnreachable(
                            "AI Photo Scan needs an internet connection — your Offline Receipt/Label OCR, Barcode Scanner & 412 Recipes still work!"
                        )
                    else ->
                        VisionScanApiOutcome.Error(err.localizedMessage ?: "Vision AI scan failed. Please try again.")
                }
            }
        )
    }

    suspend fun claimRewardedAdBonusOnServer(
        deviceId: String,
        quotaToken: String,
        baseUrl: String = BuildConfig.VISION_PROXY_BASE_URL
    ): ServerQuotaDto? = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (cleanBase.isBlank()) return@withContext null

        val payload = json.encodeToString(RewardAdRequest(quotaToken = quotaToken))
        executePost(
            urlStr = "$cleanBase/v1/quota/reward-ad",
            jsonBody = payload,
            deviceId = deviceId
        ).getOrNull()?.let { (code, body) ->
            if (code in 200..299) {
                runCatching { json.decodeFromString<RewardAdApiResponse>(body) }
                    .getOrNull()?.quota
            } else null
        }
    }

    private fun executePost(
        urlStr: String,
        jsonBody: String,
        deviceId: String
    ): Result<Pair<Int, String>> = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 12_000
            readTimeout = 35_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("X-App-Package", BuildConfig.APPLICATION_ID)
            setRequestProperty("X-Device-Id", deviceId)
            if (BuildConfig.VISION_APP_TOKEN.isNotBlank()) {
                setRequestProperty("X-App-Token", BuildConfig.VISION_APP_TOKEN)
            }
        }
        try {
            conn.outputStream.use { os ->
                os.write(jsonBody.toByteArray(Charsets.UTF_8))
                os.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            code to body
        } finally {
            conn.disconnect()
        }
    }
}
