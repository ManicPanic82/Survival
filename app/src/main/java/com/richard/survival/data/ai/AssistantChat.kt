package com.richard.survival.data.ai

/**
 * Builds the message list sent to the model: a bounded slice of the conversation
 * history followed by the current, retrieval-grounded question.
 */
object AssistantChat {
    /** User+assistant messages kept from earlier turns (3 exchanges). */
    const val MAX_HISTORY_MESSAGES = 6

    /** Long assistant answers are clipped in history to protect the context window. */
    const val MAX_HISTORY_CHARS = 500

    fun build(history: List<ChatTurn>, grounding: AssistantRag.Grounding): List<ChatTurn> {
        val trimmed = history
            .filter { it.role == "user" || it.role == "assistant" }
            .takeLast(MAX_HISTORY_MESSAGES)
            .map { turn ->
                if (turn.role == "assistant") {
                    turn.copy(content = turn.content.take(MAX_HISTORY_CHARS))
                } else {
                    turn
                }
            }
        return trimmed + ChatTurn("user", grounding.prompt)
    }
}
