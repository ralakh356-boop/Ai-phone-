package com.vijay.aiphone.ai

import com.vijay.aiphone.core.model.AppError
import com.vijay.aiphone.core.model.AppResult
import com.vijay.aiphone.domain.model.ActionPlan
import com.vijay.aiphone.domain.model.ActionType
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Locale

@Serializable
data class RawAiActionDto(
    val action: String,
    val parameters: Map<String, String?> = emptyMap(),
    val userFacingMessage: String,
    val spokenReply: String,
    val confidence: Float = 0.0f,
)

/**
 * Strictly parses AI JSON output into an allowlisted ActionPlan.
 * Rejects unknown actions, malformed JSON, and oversized payloads.
 */
object ActionPlanJsonParser {
    private val json = Json {
        ignoreUnknownKeys = false
        isLenient = false
    }

    fun parse(
        rawJson: String,
        requestId: String,
        providerSource: String,
    ): AppResult<ActionPlan> {
        if (rawJson.isBlank() || rawJson.length > 4096) {
            return AppResult.Failure(
                AppError.ValidationFailed("Model response was empty or exceeded safe size."),
            )
        }

        val cleaned = rawJson.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val dto = try {
            json.decodeFromString<RawAiActionDto>(cleaned)
        } catch (e: Exception) {
            return AppResult.Failure(
                AppError.ValidationFailed("Model returned malformed structured JSON: ${e.message?.take(80)}"),
            )
        }

        val actionType = ActionType.entries.firstOrNull { it.name == dto.action.uppercase(Locale.ROOT) }
            ?: return AppResult.Failure(
                AppError.UnsupportedAction(
                    action = dto.action,
                    message = "Rejected unknown action '${dto.action}' not present in allowlist.",
                ),
            )

        val cleanParams = dto.parameters.mapNotNull { (key, value) ->
            value?.let { key to it }
        }.toMap()

        return AppResult.Success(
            ActionPlan(
                requestId = requestId,
                action = actionType,
                parameters = cleanParams,
                userFacingMessage = dto.userFacingMessage,
                spokenReply = dto.spokenReply,
                confidence = dto.confidence,
                providerSource = providerSource,
            ),
        )
    }
}
