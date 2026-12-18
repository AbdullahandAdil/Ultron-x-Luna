
package com.ultone.assistant.data

/**
 * Chooses the AI model according to the user's request.
 *
 * Normal conversation -> Gemma (offline)
 * Research and task requests -> Gemini (online)
 */
enum class AIExecutionTarget {
    GEMMA_OFFLINE,
    GEMINI_ONLINE
}

data class AIRoutingDecision(
    val target: AIExecutionTarget,
    val reason: String
)

object AIRequestRouter {

    private val onlineIntentPatterns = listOf(
        // Research and live information
        Regex("""\b(research|latest|current|today|news|search|browse|internet|online|sources|citations)\b"""),
        Regex("""\b(weather|live price|stock price|exchange rate|updates)\b"""),

        // English task requests
        Regex("""\b(write me|draft|create|prepare|generate|design|build|develop)\b"""),
        Regex("""\b(plan|research|analyze|analyse|compare|investigate|find out)\b"""),
        Regex("""\b(solve|calculate|debug|fix this|code this|make a report)\b"""),
        Regex("""\b(summarize this|summarise this|review this|check this website)\b"""),

        // Roman Hindi / Hinglish
        Regex("""\b(research karo|search karo|internet par|online dhundo)\b"""),
        Regex("""\b(bana do|banao|likh do|taiyar karo|tayyar karo)\b"""),
        Regex("""\b(plan banao|report banao|design karo|code likho)\b"""),
        Regex("""\b(compare karo|analysis karo|analyze karo|solve karo)\b"""),
        Regex("""\b(pata lagao|dhundho|check karo|verify karo)\b"""),

        // Hindi script
        Regex("""(रिसर्च करो|खोज करो|इंटरनेट पर|ताज़ा जानकारी|आज की खबर)"""),
        Regex("""(बना दो|तैयार करो|लिख दो|योजना बनाओ|तुलना करो|विश्लेषण करो)"""),

        // Urdu script
        Regex("""(تلاش کرو|انٹرنیٹ پر|تازہ معلومات|تحقیق کرو|موازنہ کرو)"""),
        Regex("""(تیار کرو|لکھ دو|بنا دو|تجزیہ کرو)""")
    )

    fun decide(
        message: String,
        hasAttachment: Boolean = false
    ): AIRoutingDecision {

        val text = message.trim().lowercase()

        // Images and attachments need the online multimodal path
        if (hasAttachment) {
            return AIRoutingDecision(
                target = AIExecutionTarget.GEMINI_ONLINE,
                reason = "Attachment analysis"
            )
        }

        if (text.isBlank()) {
            return AIRoutingDecision(
                target = AIExecutionTarget.GEMMA_OFFLINE,
                reason = "Empty or normal conversation"
            )
        }

        val needsOnlineModel =
            onlineIntentPatterns.any { pattern ->
                pattern.containsMatchIn(text)
            }

        return if (needsOnlineModel) {
            AIRoutingDecision(
                target = AIExecutionTarget.GEMINI_ONLINE,
                reason = "Research or task request"
            )
        } else {
            AIRoutingDecision(
                target = AIExecutionTarget.GEMMA_OFFLINE,
                reason = "Normal conversation"
            )
        }
    }
}
