package com.example.model

enum class AiCapability(val id: String, val displayName: String, val description: String) {
    TEXT_GENERATION(
        id = "text_generation",
        displayName = "Prompt Enhancement",
        description = "Expand and refine creative prompts using an external LLM endpoint"
    ),
    IMAGE_GENERATION(
        id = "image_generation",
        displayName = "Image Generation",
        description = "Generate base artwork or textures via external diffusion/image endpoints"
    ),
    IMAGE_EDITING(
        id = "image_editing",
        displayName = "Image Editing",
        description = "Apply AI-driven style or prompt edits to an existing layer"
    ),
    BACKGROUND_REMOVAL(
        id = "background_removal",
        displayName = "Background Removal",
        description = "Cut out foreground subjects via external segmentation APIs"
    ),
    IMAGE_UPSCALING(
        id = "image_upscaling",
        displayName = "AI Upscaling",
        description = "Super-resolution upscaling via an external upscaler API"
    );

    companion object {
        fun fromId(id: String): AiCapability =
            entries.firstOrNull { it.id == id } ?: TEXT_GENERATION
    }
}

data class AiExecutionResult(
    val success: Boolean,
    val providerName: String,
    val capability: AiCapability,
    val textOutput: String? = null,
    val imageBytes: ByteArray? = null,
    val latencyMs: Long = 0L,
    val httpCode: Int? = null,
    val errorMessage: String? = null
)

data class ApiUsageSummary(
    val totalCalls: Int = 0,
    val successCalls: Int = 0,
    val failedCalls: Int = 0,
    val avgLatencyMs: Long = 0L,
    val enabledProviders: Int = 0
) {
    val successRatePercent: Int
        get() = if (totalCalls == 0) 100 else ((successCalls * 100f) / totalCalls).toInt().coerceIn(0, 100)
}
