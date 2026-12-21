package com.chefai.app.domain.scanner

import android.content.Context

/**
 * Resolves Google AIY Food V1 class indices to clean English food dish names.
 *
 * Google's food_v1.tflite embeds both Knowledge Graph MIDs (probability-labels.txt)
 * and English names (probability-labels-en.txt). On non-English device locales,
 * ML Kit can fall back to the raw MIDs (e.g. "/g/11b60_8qq2"). Loading the bundled
 * English table guarantees clean human-readable names on every phone and filters out
 * "__background__" or unmapped MIDs so users never see raw internal IDs.
 */
class FoodLabelResolver(private val labelsEn: List<String>) {

    fun resolve(index: Int, rawText: String): String? {
        val trimmedRaw = rawText.trim()
        if (isCleanLabel(trimmedRaw)) return trimmedRaw

        val fromTable = labelsEn.getOrNull(index)?.trim().orEmpty()
        if (isCleanLabel(fromTable)) return fromTable

        return null
    }

    companion object {
        private fun isCleanLabel(value: String): Boolean {
            if (value.isBlank()) return false
            if (value.equals("__background__", ignoreCase = true)) return false
            if (value.startsWith("/")) return false
            return true
        }

        fun fromAssets(context: Context, assetName: String = "food_v1_labels_en.txt"): FoodLabelResolver {
            val lines = runCatching {
                context.assets.open(assetName).bufferedReader().use { it.readLines() }
            }.getOrDefault(emptyList())
            return FoodLabelResolver(lines)
        }
    }
}
