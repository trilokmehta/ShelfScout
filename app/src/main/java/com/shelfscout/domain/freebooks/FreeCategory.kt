package com.shelfscout.domain.freebooks

/**
 * The one table that maps Free library categories to Gutendex topics. [topic] is matched by Gutendex
 * against Project Gutenberg subjects and bookshelves (case-insensitive), so adjust it here only.
 */
enum class FreeCategory(val label: String, val topic: String) {
    Classics("Classics", "classics"),
    Fantasy("Fantasy", "fantasy"),
    SciFi("Sci-fi", "science fiction"),
    Mystery("Mystery", "mystery"),
    Romance("Romance", "romance"),
    Horror("Horror", "horror"),
    Adventure("Adventure", "adventure"),
    Historical("Historical", "historical fiction"),
    Biography("Biography", "biography"),
    SelfHelp("Self-help", "conduct of life"),
    Poetry("Poetry", "poetry"),
    Plays("Plays", "drama"),
    ShortStories("Short stories", "short stories"),
    Philosophy("Philosophy", "philosophy"),
    Science("Science", "science"),
    History("History", "history"),
    Children("Children's", "children"),
    Humor("Humor", "humor");

    companion object {
        fun fromKey(name: String?): FreeCategory? = values().firstOrNull { it.name == name }
    }
}
