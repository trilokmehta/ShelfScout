package com.shelfscout.recognition.score

import com.shelfscout.recognition.model.MatchLevel

class ConfidenceScorer(
    val strongThreshold: Float = 80f,
    val possibleThreshold: Float = 55f
) {
    fun classify(confidence: Float): MatchLevel = when {
        confidence >= strongThreshold -> MatchLevel.Strong
        confidence >= possibleThreshold -> MatchLevel.Possible
        else -> MatchLevel.None
    }
}
