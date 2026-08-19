# Optional donation ads

AstroWeather is free and shows no advertising. This document describes the one
exception: a button in Settings that a user can press to watch a single rewarded
ad as a way of contributing. Nothing about it is on by default.

## What ships by default

With no configuration:

- `ADS_ENABLED` is `false`, so **the Google Mobile Ads SDK is not a dependency**
  and `app/src/ads/` is not compiled. The APK contains no ads code at all.
- `SupportProviders.current()` resolves to `NoOpRewardedAdProvider`.
- The **Support AstroWeather** section does not appear in Settings. There is no
  disabled button and no "unavailable" message — a control that cannot work is
  simply absent.

That is the state to ship in if you do not want ads.

## Turning it on

1. **Create an AdMob account and app.** At <https://apps.admob.com>, register the
   app and create one ad unit of type **Rewarded**. Note its unit id; it looks
   like `ca-app-pub-0000000000000000/0000000000`.

2. **Add your ids to `local.properties`** (which is git-ignored, so they never
   reach the repository):

   ```properties
   ADS_ENABLED=true
   ADMOB_REWARDED_UNIT_ID=ca-app-pub-XXXXXXXXXXXXXXXX/YYYYYYYYYY
   ```

3. **Add the AdMob application id to the manifest.** The SDK requires it as
   application metadata, and it is a different id from the ad unit:

   ```xml
   <meta-data
       android:name="com.google.android.gms.ads.APPLICATION_ID"
       android:value="ca-app-pub-XXXXXXXXXXXXXXXX~ZZZZZZZZZZ" />
   ```

   Put it inside `<application>` in `app/src/main/AndroidManifest.xml`. Note the
   `~` separator: an app id uses a tilde, an ad unit id a slash. Getting this
   wrong crashes the app at start-up with a message naming the missing metadata.

4. **Build.** Gradle now adds `play-services-ads` and
   `user-messaging-platform`, compiles `app/src/ads/`, and
   `SupportProviders.current()` finds `AdMobRewardedAdProvider` by name.

While testing, use Google's [sample ad units] so you never serve yourself live
ads — clicking your own ads is grounds for account termination.

[sample ad units]: https://developers.google.com/admob/android/test-ads

## How the flow is built, and why

The implementation is in `app/src/ads/java/com/astroweather/support/AdMobRewardedAdProvider.kt`.
Its ordering is deliberate and follows Google's published requirements:

| Step | Why it is in this order |
| --- | --- |
| Nothing loads until the button is pressed | Rewarded ads must be served only after the user affirmatively opts in. It also means a user who never presses it never causes an ad request or any data collection for one. |
| Consent form first | Since 16 January 2024, serving ads to users in the EEA or the UK requires a Google-certified CMP integrated with the IAB TCF. The User Messaging Platform is that CMP, and it must run before an ad is requested. |
| SDK initialised after consent | Initialisation processes no personal data, so it is permitted earlier — but there is no reason to run it for a user who has not asked for an ad. |
| Reward granted on the reward callback only | The reward must be delivered for an ad actually watched. Dismissing early gets no reward, and no complaint. |
| Privacy options stay reachable | Consent must be revocable. When the UMP reports that privacy options are required, Settings shows an entry point back into them. |

The reward itself is a supporter badge and a count in Settings. It is
deliberately cosmetic: nothing in AstroWeather is gated behind watching an ad,
because that would make the app not-free rather than free with a way to
contribute.

## Policy notes worth keeping in mind

- **Never encourage clicks.** The button says the ad supports the developer; it
  must not say or imply anything about clicking or about what the ad contains.
- **One button, one place.** Adding rewarded ads elsewhere — after a forecast
  refresh, on app open — changes the app's character and invites both user
  complaints and policy review.
- **Children.** AstroWeather is not directed at children and does not set
  `setTagForChildDirectedTreatment`. If that ever changes, the tag becomes
  mandatory and the ad content rating must change with it.
- **Declare data collection.** Turning ads on changes what the app collects, so
  the Play Console Data Safety form has to be updated to match. This is a
  frequent cause of rejected releases.

## Verification

Ads code cannot be exercised by this project's offline harness — it needs the
Google Maven repository and a device. Before releasing an ads-enabled build,
check by hand that:

- with `ADS_ENABLED=false`, the Support section is absent and no ads classes are
  in the APK (`./gradlew :app:dependencies` should not list `play-services-ads`);
- with it enabled and test unit ids, the consent form appears in a simulated EEA
  location, declining consent shows the "no ad available" message rather than an
  ad, and watching an ad through increments the supporter count exactly once.

## Alternatives to consider first

Rewarded ads are the option the app is built for, but they are not the only one.
A single "buy me a coffee" link costs nothing to maintain, has no consent
obligations, no SDK, no Data Safety implications, and typically earns more per
willing user than an ad impression does. It is worth putting that link in the
same Settings section, whether or not ads are turned on.
