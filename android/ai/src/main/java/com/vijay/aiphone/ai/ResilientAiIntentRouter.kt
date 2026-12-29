package com.vijay.aiphone.ai

import com.vijay.aiphone.core.model.AppLanguage
import com.vijay.aiphone.core.model.AppResult
import com.vijay.aiphone.domain.contract.AiIntentProvider
import com.vijay.aiphone.domain.model.ActionPlan
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Routes requests to Firebase AI Logic first; transparently falls back to deterministic local
 * rules when offline, unconfigured, or rate-limited.
 */
@Singleton
class ResilientAiIntentRouter @Inject constructor(
    private val firebaseAiLogicProvider: FirebaseAiLogicProvider,
    private val offlineFallbackProvider: OfflineRuleBasedIntentProvider,
) : AiIntentProvider {

    override val providerName: String = "resilient_router"

    override suspend fun interpret(
        userText: String,
        language: AppLanguage,
        requestId: String,
        memoryContext: List<String>,
    ): AppResult<ActionPlan> {
        val primary = firebaseAiLogicProvider.interpret(userText, language, requestId, memoryContext)
        if (primary is AppResult.Success) {
            return primary
        }
        return offlineFallbackProvider.interpret(userText, language, requestId, memoryContext)
    }
}
