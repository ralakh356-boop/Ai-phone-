package com.vijay.aiphone.creatorassistant

/**
 * Reserved extensible module for future V1.1+ Creator Assistant workflows
 * (topic research, Hindi/English scripts, video shotlists).
 * Kept intentionally lightweight so it does not delay core V1.0 phone control.
 */
interface CreatorAssistantContract {
    val isAvailableInCurrentRelease: Boolean
        get() = false
    val roadmapSummary: String
}

object ComingSoonCreatorAssistant : CreatorAssistantContract {
    override val roadmapSummary: String =
        "Coming Later (V1.1+): Research notes, bilingual script drafting, and video checklist workflows."
}
