package com.shelfscout.recognition.model

data class OcrResult(
    val textBoxes: List<TextBox>,
    val fullText: String
)
