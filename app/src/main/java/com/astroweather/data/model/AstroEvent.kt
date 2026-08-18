package com.astroweather.data.model

import java.time.LocalDateTime

/**
 * Something worth telling the observer about.
 *
 * Events carry facts, not sentences. The old version stored an English title and
 * body, which meant a translated build would still have announced "clear skies
 * tonight" in English, and a cached event would have kept whatever language it
 * was written in. Rendering happens in the Android layer, against resources, at
 * the moment the notification is posted.
 */
sealed interface AstroEvent {

    /** Stable identity, so the same event is not announced twice in one night. */
    val dedupeKey: String

    /** Tonight is clear enough to be worth setting up for. */
    data class ClearSky(
        val cloudPercent: Int,
        val seeingScore: Int,
        val darkStart: LocalDateTime?,
        val darkEnd: LocalDateTime?
    ) : AstroEvent {
        override val dedupeKey: String get() = "clear-sky"
    }

    /** The air is steady enough for planetary and double-star work. */
    data class GoodSeeing(val seeingScore: Int) : AstroEvent {
        override val dedupeKey: String get() = "good-seeing"
    }

    /** A good observing window is about to start. */
    data class WindowOpening(
        val start: LocalDateTime,
        val end: LocalDateTime,
        val minutesAway: Int
    ) : AstroEvent {
        override val dedupeKey: String get() = "window-opening"
    }

    /** A bright, long-enough ISS pass falls inside tonight's darkness. */
    data class IssPass(
        val at: LocalDateTime,
        val durationSeconds: Int,
        val maxElevationDegrees: Int
    ) : AstroEvent {
        override val dedupeKey: String get() = "iss-pass"
    }

    /**
     * A meteor shower peaks tonight.
     *
     * [showerName] stays as the catalogue name, which is what observers use in
     * every language, and the Moon figure is included because a shower peak under
     * a full Moon is not the same news as one under a new Moon.
     */
    data class MeteorShowerPeak(
        val showerName: String,
        val zenithHourlyRate: Int,
        val moonPercent: Int
    ) : AstroEvent {
        override val dedupeKey: String get() = "shower-$showerName"
    }

    /** The darkest nights of the month are coming. */
    data class NewMoonWeek(val daysAway: Int) : AstroEvent {
        override val dedupeKey: String get() = "new-moon"
    }
}
