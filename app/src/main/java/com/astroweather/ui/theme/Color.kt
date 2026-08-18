package com.astroweather.ui.theme

import androidx.compose.ui.graphics.Color

// ---------------------------------------------------------------- surfaces --
val BackgroundPrimary = Color(0xFF111111)
val BackgroundSurface = Color(0xFF151515)
val BackgroundCard = Color(0xFF1D1D1D)
val BackgroundInset = Color(0xFF0C0C0C)
val Divider = Color(0xFF464646)
val DividerSubtle = Color(0xFF303030)

// ------------------------------------------------------------------- text --
// Contrast ratios against BackgroundPrimary (#111111): Primary 17.4:1,
// Secondary 12.5:1, Muted 7.6:1, VeryMuted 4.7:1. Everything used for real
// information clears WCAG AA for body text; VeryMuted is reserved for decoration
// that also has a text equivalent.
val TextPrimary = Color(0xFFF0F0F0)
val TextSecondary = Color(0xFFCBCBCB)
val TextMuted = Color(0xFFA5A5A5)
val TextVeryMuted = Color(0xFF858585)

// ---------------------------------------------------------------- accents --
val AccentAmber = Color(0xFFFFB74D)
val AccentGreen = Color(0xFF8BCF54)
val AccentGreenDark = Color(0xFF3B6D11)
val AccentRed = Color(0xFFFF6B6B)
val AccentBlue = Color(0xFF7FB4FF)

val BarBackground = Color(0xFF353535)

// ------------------------------------------------------ semantic verdicts --
// Named by meaning rather than by hue so that a change of palette does not
// require hunting through screens, and so colour is never the only signal: every
// place these are used also carries a word.
val VerdictGood = AccentGreen
val VerdictFair = AccentAmber
val VerdictPoor = Color(0xFFE0803F)
val VerdictBad = AccentRed

/** Fill colour for an hour of cloud cover in the night strip. */
fun cloudFillColor(cloudPercent: Int): Color = when {
    cloudPercent <= 20 -> VerdictGood
    cloudPercent <= 55 -> VerdictFair
    cloudPercent <= 80 -> VerdictPoor
    else -> VerdictBad
}

/** Fill colour for a 1–5 quality score, where 5 is best. */
fun qualityColor(score: Int): Color = when (score.coerceIn(1, 5)) {
    5, 4 -> VerdictGood
    3 -> VerdictFair
    2 -> VerdictPoor
    else -> VerdictBad
}
