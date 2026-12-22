package me.rerere.ai.ui

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.uuid.Uuid

@Serializable
sealed class UIMessageAnnotation {
    @Serializable
    @SerialName("url_citation")
    data class UrlCitation(
        val title: String,
        val url: String
    ) : UIMessageAnnotation()

    @Serializable
    @SerialName("steering")
    data class Steering(
        val commandId: String,
        val persistent: Boolean,
    ) : UIMessageAnnotation()

    /** Audit identity for a user message submitted by a privileged conversation. */
    @Serializable
    @SerialName("second_user")
    data class SecondUser(
        val sourceAssistantId: Uuid,
        val sourceConversationId: Uuid,
        val displayName: String,
    ) : UIMessageAnnotation()

    /**
     * Marks provider-visible history produced by the explicit manual-compression command.
     * The marker is internal and is not rendered in chat; it keeps the resulting summary and
     * retained tail as one stable prefix instead of applying a per-turn sliding message window.
     */
    @Serializable
    @SerialName("manual_compression_summary")
    data class ManualCompressionSummary(
        val batchIndex: Int,
        val batchCount: Int,
    ) : UIMessageAnnotation()

    /** Internal correlation marker for a QuickCapture user message and its generated answer. */
    @Serializable
    @SerialName("quick_capture")
    data class QuickCapture(
        val commandId: String,
        val captureSessionId: String,
    ) : UIMessageAnnotation()

    /** Internal correlation marker for a pet handoff and the answer generated for it. */
    @Serializable
    @SerialName("pet_handoff")
    data class PetHandoff(
        val commandId: String,
        val requestId: String,
    ) : UIMessageAnnotation()

    @Serializable
    @SerialName("final_answer_recovery")
    data class FinalAnswerRecovery(
        val commandId: String,
        val reason: String,
        val status: FinalAnswerRecoveryStatus,
        val attempt: Int = 1,
    ) : UIMessageAnnotation()
}
