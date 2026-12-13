package com.shelfscout.recognition.model

data class MatchResult(
    val bookId: Long,
    val title: String,
    val authors: List<String>,
    val confidence: Float,
    val level: MatchLevel,
    val matchedBoxes: List<TextBox>,
    val method: String,
    /** Optional rotated outline of the book: 4 corners (TL, TR, BR, BL) as x0,y0,..,x3,y3 in 0..1 image coordinates. */
    val quad: FloatArray? = null
)
