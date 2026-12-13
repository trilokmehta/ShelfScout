package com.shelfscout.recognition.score

import com.shelfscout.recognition.model.MatchLevel

class ConfidenceScorer(
    @Volatile var strongThreshold: Float = 80f,
    @Volatile var possibleThreshold: Float = 55f
) {
    fun classify(confidence: Float): MatchLevel = when {
        confidence >= strongThreshold -> MatchLevel.Strong
        confidence >= possibleThreshold -> MatchLevel.Possible
        else -> MatchLevel.None
    }
}
