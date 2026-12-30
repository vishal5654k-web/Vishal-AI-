package com.example.data

import kotlin.math.ceil

data class CostBreakdown(
    val sceneCount: Int,
    val characterCount: Int,
    val animatedSceneCount: Int,
    val pendingSceneImages: Int,
    val pendingCharacterPortraits: Int,
    val storyboardCostUsd: Double,
    val characterImageCostUsd: Double,
    val sceneImageCostUsd: Double,
    val veoAnimationCostUsd: Double,
    val audioAndExportCostUsd: Double
) {
    val totalUsd: Double
        get() = storyboardCostUsd + characterImageCostUsd + sceneImageCostUsd +
            veoAnimationCostUsd + audioAndExportCostUsd

    val totalInr: Double
        get() = totalUsd * USD_TO_INR

    companion object {
        // Transparent reference estimates (INR/USD) so users see cost before generating
        const val USD_TO_INR = 84.0
        const val STORYBOARD_GEN_USD = 0.002       // ~₹0.17 (Gemini Hydrogen text/JSON)
        const val IMAGE_GEN_UNIT_USD = 0.039       // ~₹3.28 per 1K 3D image (Nano Banana 2.1)
        const val VEO_CLIP_ESTIMATE_USD = 0.15     // ~₹12.60 estimated per Veo 5s cloud clip (when enabled)
        const val ON_DEVICE_AUDIO_MP4_USD = 0.0    // Free on-device Hindi TTS + Music + MP4 muxing

        fun formatInr(usd: Double): String {
            val inr = usd * USD_TO_INR
            return when {
                inr == 0.0 -> "₹0"
                inr < 1.0 -> "₹${"%.2f".format(inr)}"
                else -> "₹${"%.1f".format(inr)}"
            }
        }

        fun formatUsd(usd: Double): String =
            if (usd == 0.0) "$0.00" else "$${"%.3f".format(usd)}"
    }
}

object CostEstimator {
    /**
     * Estimates total cost before storyboard generation from target duration alone.
     */
    fun estimateFromDuration(
        targetDurationSec: Int,
        estimatedCharacters: Int = 2,
        includeVeoForAll: Boolean = false
    ): CostBreakdown {
        val estimatedScenes = ceil(targetDurationSec / 8.5).toInt().coerceIn(4, 12)
        val animatedCount = if (includeVeoForAll) estimatedScenes else 0
        return CostBreakdown(
            sceneCount = estimatedScenes,
            characterCount = estimatedCharacters,
            animatedSceneCount = animatedCount,
            pendingSceneImages = estimatedScenes,
            pendingCharacterPortraits = estimatedCharacters,
            storyboardCostUsd = CostBreakdown.STORYBOARD_GEN_USD,
            characterImageCostUsd = estimatedCharacters * CostBreakdown.IMAGE_GEN_UNIT_USD,
            sceneImageCostUsd = estimatedScenes * CostBreakdown.IMAGE_GEN_UNIT_USD,
            veoAnimationCostUsd = animatedCount * CostBreakdown.VEO_CLIP_ESTIMATE_USD,
            audioAndExportCostUsd = CostBreakdown.ON_DEVICE_AUDIO_MP4_USD
        )
    }

    /**
     * Estimates remaining + full cost for an active project, subtracting already-generated images.
     */
    fun estimateForProject(
        project: StoryProject,
        onlyPendingAssets: Boolean = true
    ): CostBreakdown {
        val pendingChars = if (onlyPendingAssets) {
            project.characters.count { it.portraitFileName.isBlank() }
        } else {
            project.characters.size
        }
        val pendingScenes = if (onlyPendingAssets) {
            project.scenes.count { it.imageFileName.isBlank() }
        } else {
            project.scenes.size
        }
        val animatedCount = project.scenes.count { it.animateWithVeo }
        return CostBreakdown(
            sceneCount = project.scenes.size,
            characterCount = project.characters.size,
            animatedSceneCount = animatedCount,
            pendingSceneImages = pendingScenes,
            pendingCharacterPortraits = pendingChars,
            storyboardCostUsd = if (onlyPendingAssets) 0.0 else CostBreakdown.STORYBOARD_GEN_USD,
            characterImageCostUsd = pendingChars * CostBreakdown.IMAGE_GEN_UNIT_USD,
            sceneImageCostUsd = pendingScenes * CostBreakdown.IMAGE_GEN_UNIT_USD,
            veoAnimationCostUsd = animatedCount * CostBreakdown.VEO_CLIP_ESTIMATE_USD,
            audioAndExportCostUsd = CostBreakdown.ON_DEVICE_AUDIO_MP4_USD
        )
    }
}
