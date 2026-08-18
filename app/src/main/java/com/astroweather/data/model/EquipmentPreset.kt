package com.astroweather.data.model

/**
 * Ready-made equipment choices, so nobody has to type millimetres to get started.
 *
 * Asking a new user for aperture and focal length before showing them anything is
 * the fastest way to lose them, and it is unnecessary: the planner only needs a
 * limiting magnitude, and a preset gets close enough to be useful on the first
 * night. Anyone who wants exact numbers can still enter them.
 *
 * The aperture attached to each preset is the middle of its range, chosen so the
 * resulting limiting magnitude matches what that class of instrument realistically
 * reaches from a suburban site.
 */
enum class EquipmentPreset(val apertureMm: Int, val focalLengthMm: Int?) {
    /** Naked eye: modelled as a 7 mm dark-adapted pupil. */
    NAKED_EYE(7, null),
    BINOCULARS(50, null),
    SMALL_TELESCOPE(80, 640),
    MEDIUM_TELESCOPE(150, 1200),
    LARGE_TELESCOPE(250, 1500);

    fun toProfile(): TelescopeProfile = TelescopeProfile(
        apertureMm = apertureMm,
        focalLengthMm = focalLengthMm
    )

    companion object {
        /** The preset a stored profile most closely matches, if any. */
        fun matching(profile: TelescopeProfile?): EquipmentPreset? {
            if (profile == null) return null
            return entries.firstOrNull { it.apertureMm == profile.apertureMm }
        }

        /** A sensible starting point for someone who skips the question entirely. */
        val default: EquipmentPreset = SMALL_TELESCOPE
    }
}
