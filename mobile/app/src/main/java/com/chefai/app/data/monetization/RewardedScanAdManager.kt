package com.chefai.app.data.monetization

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.chefai.app.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

data class RewardedAdUiState(
    val isReady: Boolean = false,
    val isLoading: Boolean = false,
    val lastError: String? = null
)

/**
 * Lifecycle-safe Google AdMob Rewarded Ad manager for Chef Aika's free tier.
 *
 * Strictly zero intrusive banner/interstitial spam — users ONLY opt in to watch a rewarded video
 * when they want +3 bonus AI Vision scans after using their 3 free daily scans.
 * Initializes MobileAds strictly off the main thread to prevent ANRs on budget Android devices.
 * Pro subscribers never initialize or load ads.
 */
class RewardedScanAdManager(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val initExecutor = Executors.newSingleThreadExecutor()
    private val initialized = AtomicBoolean(false)

    private var rewardedAd: RewardedAd? = null
    private val _uiState = MutableStateFlow(RewardedAdUiState())
    val uiState: StateFlow<RewardedAdUiState> = _uiState.asStateFlow()

    fun ensureInitializedAndPreload(isPro: Boolean) {
        if (isPro) return
        if (initialized.compareAndSet(false, true)) {
            initExecutor.execute {
                runCatching {
                    MobileAds.initialize(appContext) {
                        preloadAd(isPro = false)
                    }
                }.onFailure {
                    initialized.set(false)
                }
            }
        } else {
            preloadAd(isPro = false)
        }
    }

    fun preloadAd(isPro: Boolean) {
        if (isPro) return
        mainHandler.post {
            if (rewardedAd != null || _uiState.value.isLoading) return@post
            _uiState.update { it.copy(isLoading = true, lastError = null) }
            runCatching {
                val adRequest = AdRequest.Builder().build()
                RewardedAd.load(
                    appContext,
                    BuildConfig.ADMOB_REWARDED_AD_UNIT_ID,
                    adRequest,
                    object : RewardedAdLoadCallback() {
                        override fun onAdLoaded(ad: RewardedAd) {
                            rewardedAd = ad
                            _uiState.update { it.copy(isReady = true, isLoading = false, lastError = null) }
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            rewardedAd = null
                            _uiState.update {
                                it.copy(
                                    isReady = false,
                                    isLoading = false,
                                    lastError = "Rewarded ad unavailable right now (check internet and try again)."
                                )
                            }
                        }
                    }
                )
            }.onFailure {
                rewardedAd = null
                _uiState.update {
                    it.copy(
                        isReady = false,
                        isLoading = false,
                        lastError = "Rewarded ads unavailable on this device."
                    )
                }
            }
        }
    }

    fun showRewardedAd(
        activity: Activity,
        onRewardEarned: () -> Unit,
        onUnavailable: (String) -> Unit
    ) {
        mainHandler.post {
            val ad = rewardedAd
            if (ad == null) {
                preloadAd(isPro = false)
                onUnavailable("Loading rewarded ad — please wait a few seconds and tap again.")
                return@post
            }

            var earned = false
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdShowedFullScreenContent() {
                    rewardedAd = null
                    _uiState.update { it.copy(isReady = false) }
                }

                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    rewardedAd = null
                    _uiState.update { it.copy(isReady = false, lastError = adError.message) }
                    onUnavailable("Could not play ad right now — please try again.")
                    preloadAd(isPro = false)
                }

                override fun onAdDismissedFullScreenContent() {
                    preloadAd(isPro = false)
                    if (!earned) {
                        onUnavailable("Finish watching the short ad to unlock +3 bonus AI scans.")
                    }
                }
            }

            runCatching {
                ad.show(activity) {
                    earned = true
                    onRewardEarned()
                }
            }.onFailure {
                rewardedAd = null
                _uiState.update { it.copy(isReady = false) }
                onUnavailable("Unable to display rewarded ad on this screen.")
            }
        }
    }
}
