# AstroWeather

An Android observing-conditions app for amateur astronomers.

Consumer weather apps answer "will it be clear?". That question is necessary and
nowhere near sufficient. A cloudless night is still wasted if the air is too hazy
to reach faint galaxies, too unsteady to split a double star, or wet enough to
fog the corrector plate an hour in — and a forecast that reports only cloud
cannot tell you which of those is about to happen.

AstroWeather reports them separately, for the hours that are actually dark.

## What it tells you

**The verdict, first.** Clear, fair, cloudy or socked in, with the astronomical
dark window and the best stretch inside it. That is the whole go/no-go decision,
and it sits in the first screenful.

**Why.** Four measurements that fail independently:

| | What it means | Where it comes from |
| --- | --- | --- |
| **Cloud** | Whether there is a sky at all | Open-Meteo, averaged over the dark window |
| **Seeing** | How steady the air is — the limit on planetary detail | Jet-stream wind aloft, cirrus, instability; Meteoblue's index if a key is configured |
| **Transparency** | How much starlight gets through — the limit on faint objects | Humidity, visibility and high cloud |
| **Moon** | How much sky it washes out | Illumination weighted by altitude across the dark window |

**Advice, when there is any to give.** Dew warnings appear only on nights that
will actually dew, with the dew-point spread that caused them. When the Moon sets
partway through the night, the moonless stretch afterwards is named as a window
to save faint targets for.

**Hour by hour.** A clear-sky-chart style strip with the astronomically dark
hours shaded, so a run of clear hours in twilight is not mistaken for observing
time. Each hour carries its own cloud, transparency and seeing.

**Nights ahead**, graded on cloud *and* Moon together — the two things that
decide which night is worth taking off work for.

**And the parts that keep it honest**: which sources answered, when it last
updated, and a confidence figure that says plainly it measures data coverage
rather than agreement between models, because there is only one weather model
behind it.

## Other things it does

- **Object tracker** with an on-device ephemeris (no network needed) and a
  compass pointer to put the telescope on target.
- **Session planner** that picks targets for your equipment and tonight's
  conditions, computed on the device and optionally refined online.
- **Observing journal**, and **site calibration**: tell it what you actually saw
  and it learns how your site differs from the forecast. Reports never leave the
  device.
- **Red field mode** that preserves dark adaptation.
- **Home-screen widget** that adapts to the size you give it.
- **Alerts** when a night is worth it — with quiet hours, a cloud threshold you
  set, and a bar high enough that it does not cry wolf.

## Privacy

Your location goes to the weather provider to fetch a forecast, and nowhere else.
Positions, twilight and the planner are computed on the device. There is no
analytics, no account, and no advertising — except one button in Settings that
plays a single ad if you choose to press it, which is off unless the build opts
in (see [docs/ADS_SETUP.md](docs/ADS_SETUP.md)).

## Languages

English, Hungarian, German, French, Spanish, Italian, Portuguese, Dutch, Polish
and Czech. The language can be set in Settings independently of the device
language, and every surface — screens, widget, notifications — follows it.

## Building

```bash
./gradlew assembleDebug
```

Optional API keys go in `local.properties`; see `local.properties.example`. The
app works without any of them, falling back to Open-Meteo and on-device
astronomy — the keys add specialist seeing data, astronomy data and the online
planner refinement.

## Verifying without the Android SDK

`./gradlew build` is the authoritative check. Where the Android SDK or Google's
Maven repository is unreachable, `tools/verify.sh` covers most of the same
ground using only Maven Central:

```bash
tools/verify.sh          # everything
tools/verify.sh --quick  # skip the JVM compile and tests
```

It runs a Kotlin syntax check over every source file, a cross-file symbol check
that catches call-arity and missing-import breakage in the Compose layer that
cannot otherwise be type-checked, idiom checks for the mistakes this codebase has
actually made, resource validation (every `R.*` resolves, every translation
agrees with the default on format arguments), and a real compile and unit-test
run of every source that does not touch the Android framework.

## Layout

```
app/src/main/java/com/astroweather/
  data/model/     forecast, events and quality types — enums, not display strings
  data/api/       Open-Meteo, Meteoblue, StormGlass, SIMBAD, ISS
  data/local/     DataStore-backed settings, journal, calibration, widget state
  domain/         the calculations, all pure and unit-tested
  ui/             Compose screens and components
  widget/         Glance home-screen widget
  work/           scheduled checks and notifications
tools/            the offline verification harness
```

The rule that shapes the model layer: **no user-facing English below the UI**.
Qualities are enums and times are `LocalDateTime`, so a translated build never
leaks English and a cached forecast does not go stale in the wrong language.

## Data sources

Weather from [Open-Meteo](https://open-meteo.com). Positions and twilight from
[Astronomy Engine](https://github.com/cosinekitty/astronomy) (MIT), computed on
the device. Optional: [Meteoblue](https://www.meteoblue.com) seeing,
[StormGlass](https://stormglass.io) astronomy, [SIMBAD](https://simbad.u-strasbg.fr)
object lookup.
