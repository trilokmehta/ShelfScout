package com.shelfscout.domain.music

/** Whether a track may stream right now. */
enum class StreamDecision { Allowed, Offline, WifiOnly }

object StreamPolicy {
    /**
     * Music only streams online. With "Wi-Fi only" on, mobile data is never used for music
     * (Ethernet counts as a wired connection, so it is allowed too).
     */
    fun decide(online: Boolean, onWifi: Boolean, wifiOnly: Boolean): StreamDecision = when {
        !online -> StreamDecision.Offline
        wifiOnly && !onWifi -> StreamDecision.WifiOnly
        else -> StreamDecision.Allowed
    }

    fun message(decision: StreamDecision): String? = when (decision) {
        StreamDecision.Allowed -> null
        StreamDecision.Offline -> "Music needs an internet connection. Check your connection and try again."
        StreamDecision.WifiOnly -> "Music streaming is set to Wi-Fi only. Connect to Wi-Fi, or turn the option off in Settings."
    }
}
