package com.astroweather.support

import android.app.Activity
import com.astroweather.BuildConfig
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * The AdMob implementation of [RewardedAdProvider].
 *
 * This file lives in the `ads` source set and is compiled only when
 * `ADS_ENABLED=true` is set in local.properties. A default build never sees it
 * and never depends on the Google Mobile Ads SDK. See docs/ADS_SETUP.md.
 *
 * The ordering here is what keeps it policy-compliant, and it is deliberate:
 *
 *  1. Nothing happens until the user presses the support button. The SDK is not
 *     initialised at start-up, so a user who never presses it never triggers an
 *     ad request.
 *  2. Consent is gathered first. In the EEA and the UK a Google-certified
 *     consent flow is required before a personalised ad request, and a user who
 *     declines simply gets no ad rather than a non-consented one.
 *  3. Only then is an ad requested, and only a rewarded format is used —
 *     the one format the user affirmatively opts into.
 *  4. The reward callback is what marks the support as given, so the reward is
 *     only granted for an ad actually watched through.
 */
object AdMobRewardedAdProvider : RewardedAdProvider {

    private val initialised = AtomicBoolean(false)

    @Volatile
    private var loadedAd: RewardedAd? = null

    @Volatile
    private var consentInformation: ConsentInformation? = null

    override val isConfigured: Boolean
        get() = BuildConfig.ADS_ENABLED && BuildConfig.ADMOB_REWARDED_UNIT_ID.isNotBlank()

    override suspend fun showConsentFormIfRequired(activity: Activity): Boolean {
        val information = UserMessagingPlatform.getConsentInformation(activity)
        consentInformation = information

        val parameters = ConsentRequestParameters.Builder()
            .setTagForUnderAgeOfConsent(false)
            .apply {
                if (BuildConfig.DEBUG) {
                    // Lets a developer exercise the EEA flow from anywhere.
                    setConsentDebugSettings(
                        ConsentDebugSettings.Builder(activity)
                            .setDebugGeography(ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA)
                            .build()
                    )
                }
            }
            .build()

        val updated = suspendCancellableCoroutine { continuation ->
            information.requestConsentInfoUpdate(
                activity,
                parameters,
                { continuation.resume(true) },
                { continuation.resume(false) }
            )
        }
        if (!updated) return false

        // Shows the form only where one is required; elsewhere it returns at once.
        val formResult = suspendCancellableCoroutine { continuation ->
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                continuation.resume(error == null)
            }
        }
        if (!formResult) return false

        return information.canRequestAds() && ensureInitialised(activity)
    }

    override suspend fun prepare(activity: Activity): Boolean {
        if (!isConfigured) return false
        if (loadedAd != null) return true

        return suspendCancellableCoroutine { continuation ->
            RewardedAd.load(
                activity,
                BuildConfig.ADMOB_REWARDED_UNIT_ID,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        loadedAd = ad
                        if (continuation.isActive) continuation.resume(true)
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        loadedAd = null
                        if (continuation.isActive) continuation.resume(false)
                    }
                }
            )
        }
    }

    override suspend fun show(activity: Activity): RewardedAdProvider.Outcome {
        val ad = loadedAd ?: return RewardedAdProvider.Outcome.Failed("no ad loaded")
        loadedAd = null

        return suspendCancellableCoroutine { continuation ->
            var earned = false

            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    if (!continuation.isActive) return
                    continuation.resume(
                        if (earned) {
                            RewardedAdProvider.Outcome.Rewarded
                        } else {
                            // Backing out early is a legitimate choice.
                            RewardedAdProvider.Outcome.Dismissed
                        }
                    )
                }

                override fun onAdFailedToShowFullScreenContent(
                    error: com.google.android.gms.ads.AdError
                ) {
                    if (continuation.isActive) {
                        continuation.resume(
                            RewardedAdProvider.Outcome.Failed(error.message)
                        )
                    }
                }
            }

            ad.show(activity) { earned = true }
        }
    }

    override fun isPrivacyOptionsRequired(): Boolean =
        consentInformation?.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    override suspend fun showPrivacyOptions(activity: Activity) {
        suspendCancellableCoroutine { continuation ->
            UserMessagingPlatform.showPrivacyOptionsForm(activity) {
                if (continuation.isActive) continuation.resume(Unit)
            }
        }
    }

    /**
     * Initialises the SDK once, off the main thread.
     *
     * Initialisation itself processes no personal data, so running it after
     * consent — and never before the user asks — is both compliant and simple.
     */
    private suspend fun ensureInitialised(activity: Activity): Boolean {
        if (initialised.get()) return true
        val applicationContext = activity.applicationContext
        return withContext(Dispatchers.IO) {
            runCatching {
                MobileAds.initialize(applicationContext)
                initialised.set(true)
                true
            }.getOrDefault(false)
        }
    }
}
