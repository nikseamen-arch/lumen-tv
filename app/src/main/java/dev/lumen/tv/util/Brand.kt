package dev.lumen.tv.util

// RGB only. Unknown packages use sampled artwork for contrast.
fun brandBackground(pkg: String): Int? = when (pkg) {
    "com.google.android.youtube.tv", "com.google.android.youtube",
    "com.android.vending" -> 0xECEEF5
    "com.netflix.ninja", "com.netflix.mediaclient" -> 0x111114
    "com.plexapp.android" -> 0x242529
    "org.xbmc.kodi" -> 0x008CDE
    "ru.kinopoisk" -> 0xFF720A
    "org.videolan.vlc" -> 0xFFE2BE
    else -> null
}
