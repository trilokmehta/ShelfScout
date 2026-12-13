package com.shelfscout.recognition.model

data class MatchResult(
    val bookId: Long,
    val title: String,
    val authors: List<String>,
    val confidence: Float,
    val level: MatchLevel,
    val matchedBoxes: List<TextBox>,
    val method: String
)
