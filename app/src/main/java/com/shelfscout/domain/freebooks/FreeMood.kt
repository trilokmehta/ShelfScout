package com.shelfscout.domain.freebooks

/**
 * Mood chips on the Free library. [topic] is sent to Gutendex as its topic filter, which matches
 * Project Gutenberg subjects and bookshelves (case-insensitive). Adjust the mapping here only.
 */
enum class FreeMood(val label: String, val topic: String) {
    Cozy("Cozy", "domestic fiction"),
    Adventurous("Adventurous", "adventure"),
    Thoughtful("Thoughtful", "philosophy"),
    Spooky("Spooky", "ghost stories"),
    Romantic("Romantic", "romance"),
    Funny("Funny", "humor");

    companion object {
        fun fromKey(name: String?): FreeMood? = values().firstOrNull { it.name == name }
    }
}
