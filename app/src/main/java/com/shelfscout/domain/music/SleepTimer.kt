package com.shelfscout.domain.music

/** Pure time maths for the sleep timer and the player's time labels. No Android types. */
object SleepTimer {
    val OPTIONS_MINUTES: List<Int> = listOf(15, 30, 60)

    /** Moment (epoch millis) at which playback should pause. */
    fun endsAtMillis(startMillis: Long, minutes: Int): Long = startMillis + minutes.coerceAtLeast(0) * 60_000L

    /** Time left until [endsAtMillis], never negative. */
    fun remainingMillis(endsAtMillis: Long, nowMillis: Long): Long = (endsAtMillis - nowMillis).coerceAtLeast(0L)

    /** Short label such as "29:05" or "1:02:03" for a remaining time. */
    fun formatRemaining(millis: Long): String = formatTime(millis)
}

/** Formats a duration as m:ss, or h:mm:ss from one hour up. Negative or unknown values show 0:00. */
fun formatTime(millis: Long): String {
    val totalSeconds = (millis.coerceAtLeast(0L) + 500L) / 1000L
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
