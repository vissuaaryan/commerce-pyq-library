package com.commercepyq.library.data.local.entity

enum class PaperType(val displayName: String, val folderName: String) {
    PYQ("Previous Year Questions", "pyq"),
    MODEL_PAPER("Model Papers", "model_papers"),
    GUESS_PAPER("Guess Papers", "guess_papers");

    companion object {
        fun fromNameOrDefault(value: String?, default: PaperType = PYQ): PaperType {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: default
        }
    }
}

enum class AnalysisStatus(val displayLabel: String) {
    PENDING("Pending"),
    ANALYZING("Analyzing"),
    READY_FOR_REVIEW("Ready to Publish"),
    NEEDS_REVIEW("Needs Review"),
    DUPLICATE("Duplicate"),
    FAILED("Failed"),
    PUBLISHED("Published");

    companion object {
        fun fromNameOrDefault(value: String?, default: AnalysisStatus = PENDING): AnalysisStatus {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: default
        }
    }
}
