package com.astroweather.domain

data class MeteorShower(val name: String, val peakMonth: Int, val peakDay: Int, val zhr: Int)

val METEOR_SHOWERS = listOf(
    MeteorShower("Quadrantids", 1, 3, 120),
    MeteorShower("Lyrids", 4, 22, 18),
    MeteorShower("Eta Aquariids", 5, 6, 50),
    MeteorShower("Perseids", 8, 12, 100),
    MeteorShower("Draconids", 10, 8, 10),
    MeteorShower("Orionids", 10, 21, 20),
    MeteorShower("Leonids", 11, 17, 15),
    MeteorShower("Geminids", 12, 14, 120),
    MeteorShower("Ursids", 12, 22, 10)
)
