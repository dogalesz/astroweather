package com.astroweather.support

import android.app.Activity

/**
 * The one place ads can enter AstroWeather.
 *
 * The app is free and shows no advertising anywhere. This exists only so that
 * someone who wants to contribute can choose to watch one ad, from one button, in
 * settings. Everything about the shape of this interface follows from that
 * promise and from Google's rewarded-ad policy:
 *
 *  * nothing loads until the user presses the button — [prepare] is called on
 *    that press, not at start-up, so a user who never presses it never causes an
 *    ad request and never has data collected for one;
 *  * consent comes first. In the EEA and the UK a certified consent flow is
 *    required before any personalised ad request, so [showConsentFormIfRequired]
 *    runs ahead of the first load and the user can decline;
 *  * the reward is delivered. Rewarded ads must give something in return, so
 *    watching one records a supporter count the settings screen acknowledges;
 *  * the user can change their mind — [showPrivacyOptions] reopens the consent
 *    choices at any time.
 *
 * The default implementation is [NoOpRewardedAdProvider], which reports itself
 * unavailable. That keeps the app buildable and shippable with no ads SDK at all;
 * see docs/ADS_SETUP.md for wiring a real one in.
 */
interface RewardedAdProvider {

    /** Whether this build can show ads at all. False for the no-op provider. */
    val isConfigured: Boolean

    /**
     * Shows the consent form if the user's region and status require one.
     *
     * @return true when it is permissible to request an ad afterwards.
     */
    suspend fun showConsentFormIfRequired(activity: Activity): Boolean

    /** Loads one rewarded ad. Returns false when none could be loaded. */
    suspend fun prepare(activity: Activity): Boolean

    /**
     * Presents the loaded ad.
     *
     * @return [Outcome.Rewarded] only when the user actually watched it through.
     */
    suspend fun show(activity: Activity): Outcome

    /** Whether the privacy-options entry point should be offered to this user. */
    fun isPrivacyOptionsRequired(): Boolean

    /** Reopens the consent choices. */
    suspend fun showPrivacyOptions(activity: Activity)

    sealed interface Outcome {
        /** The user watched the ad and earned the reward. */
        data object Rewarded : Outcome

        /** The user dismissed it early; nothing is owed and nothing is complained about. */
        data object Dismissed : Outcome

        /** Something went wrong; [reason] is for logging, not for the user. */
        data class Failed(val reason: String) : Outcome
    }
}

/**
 * The provider used when no ads SDK is present.
 *
 * Reporting `isConfigured = false` makes the settings screen hide the support
 * section entirely rather than offer a button that does nothing — a dead control
 * is worse than an absent one.
 */
object NoOpRewardedAdProvider : RewardedAdProvider {
    override val isConfigured: Boolean = false
    override suspend fun showConsentFormIfRequired(activity: Activity): Boolean = false
    override suspend fun prepare(activity: Activity): Boolean = false
    override suspend fun show(activity: Activity): RewardedAdProvider.Outcome =
        RewardedAdProvider.Outcome.Failed("no ads provider configured")
    override fun isPrivacyOptionsRequired(): Boolean = false
    override suspend fun showPrivacyOptions(activity: Activity) = Unit
}

/**
 * Resolves the provider for this build.
 *
 * The real AdMob implementation lives in the `ads` source set, which Gradle only
 * compiles when `ADS_ENABLED=true` is set in local.properties — so a default
 * build contains no ads SDK at all, not merely a disabled one. Because main
 * cannot reference a class that may not exist, it is looked up by name once and
 * cached; failing to find it is the expected case, not an error.
 *
 * See docs/ADS_SETUP.md.
 */
object SupportProviders {

    private const val ADMOB_PROVIDER = "com.astroweather.support.AdMobRewardedAdProvider"

    @Volatile
    private var resolved: RewardedAdProvider? = null

    /** Installs a provider explicitly. Used by tests and by manual wiring. */
    fun install(provider: RewardedAdProvider) {
        resolved = provider
    }

    fun current(): RewardedAdProvider {
        resolved?.let { return it }
        val provider = loadAdMobProvider() ?: NoOpRewardedAdProvider
        resolved = provider
        return provider
    }

    private fun loadAdMobProvider(): RewardedAdProvider? = try {
        val type = Class.forName(ADMOB_PROVIDER)
        // Kotlin objects expose their singleton through INSTANCE.
        val instance = type.getDeclaredField("INSTANCE").get(null)
        instance as? RewardedAdProvider
    } catch (_: Throwable) {
        // Absent in every build that did not opt in, which is the normal case.
        null
    }
}
