package com.ultone.assistant.data

/**
 * Current AI architecture:
 * All AI requests are handled by Gemini Online.
 * Gemma Offline support is removed for now.
 */
enum class AIExecutionTarget {
    GEMINI_ONLINE
}

data class AIRoutingDecision(
    val target: AIExecutionTarget,
    val reason: String
)

object AIRequestRouter {

    fun decide(
        message: String,
        hasAttachment: Boolean = false
    ): AIRoutingDecision {

        val reason = when {
            hasAttachment ->
                "Gemini image or attachment request"

            message.isBlank() ->
                "Gemini normal conversation"

            else ->
                "Gemini AI request"
        }

        return AIRoutingDecision(
            target = AIExecutionTarget.GEMINI_ONLINE,
            reason = reason
        )
    }
}