package com.chefai.app.domain.engine

import com.chefai.app.data.model.ChefPersona

sealed interface VoiceIntent {
    data object NextStep : VoiceIntent
    data object PreviousStep : VoiceIntent
    data object RepeatStep : VoiceIntent
    data object ReadIngredients : VoiceIntent
    data class QueryIngredientAmount(val ingredient: String) : VoiceIntent
    data class SetTimer(val seconds: Int, val label: String) : VoiceIntent
    data class Substitute(val ingredient: String) : VoiceIntent
    data class SwitchPersona(val persona: ChefPersona) : VoiceIntent
    data object StopSpeaking : VoiceIntent
    data class Unknown(val rawText: String) : VoiceIntent
}

object VoiceCommandRouter {

    private val numberWords = mapOf(
        "one" to 1, "a" to 1, "an" to 1, "two" to 2, "three" to 3, "four" to 4,
        "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
        "fifteen" to 15, "twenty" to 20, "thirty" to 30, "forty" to 40, "forty-five" to 45
    )

    fun parse(spokenText: String): VoiceIntent {
        val text = spokenText.lowercase().trim()
        if (text.isEmpty()) return VoiceIntent.Unknown("")

        // 1. Timer commands (check first because phrases can contain "next" or numbers)
        if (text.contains("timer") || Regex("\\bfor\\s+(\\d+|one|two|three|four|five|ten|fifteen|twenty|thirty)\\s+(min|minute|minutes|sec|second|seconds|hour|hours)").containsMatchIn(text)) {
            parseTimer(text)?.let { return it }
        }

        // 2. Persona switch
        if (text.contains("ramsay") || text.contains("fiery") || text.contains("angry chef")) {
            return VoiceIntent.SwitchPersona(ChefPersona.RAMSAY_PLAYFUL)
        }
        if (text.contains("warm mode") || text.contains("be nice") || text.contains("normal mode")) {
            return VoiceIntent.SwitchPersona(ChefPersona.WARM)
        }
        if (text.contains("pro mode") || text.contains("pro chef")) {
            return VoiceIntent.SwitchPersona(ChefPersona.PRO_CHEF)
        }

        // 3. Substitutions (word-bounded so "no stop" or "no wait" never misfires as a swap)
        val subRegex = Regex("\\b(?:substitute|swap|replace|instead of|out of|i have no|no more|don't have|dont have)\\s+(?:for\\s+)?([a-z\\s]{2,25})")
        subRegex.find(text)?.let { match ->
            val target = match.groupValues[1]
                .replace(Regex("\\b(any|some|the|a|an|please|here)\\b"), "")
                .trim()
            if (target.isNotEmpty()) return VoiceIntent.Substitute(target)
        }

        // 4. Navigation
        if (Regex("\\b(next|continue|done|ready|forward|proceed)\\b").containsMatchIn(text)) {
            return VoiceIntent.NextStep
        }
        if (Regex("\\b(back|previous|go back|before)\\b").containsMatchIn(text)) {
            return VoiceIntent.PreviousStep
        }
        if (Regex("\\b(repeat|again|what was that|say again|read step)\\b").containsMatchIn(text)) {
            return VoiceIntent.RepeatStep
        }

        // 5. Ingredient quantity queries
        val howMuchRegex = Regex("how much\\s+([a-z\\s]{2,25})")
        howMuchRegex.find(text)?.let { match ->
            val ing = match.groupValues[1].replace(Regex("\\b(do i need|of|the|is)\\b"), "").trim()
            if (ing.isNotEmpty()) return VoiceIntent.QueryIngredientAmount(ing)
        }
        if (text.contains("ingredient")) {
            return VoiceIntent.ReadIngredients
        }

        // 6. Stop / Pause
        if (Regex("\\b(stop|quiet|mute|pause|shush|be quiet)\\b").containsMatchIn(text)) {
            return VoiceIntent.StopSpeaking
        }

        return VoiceIntent.Unknown(spokenText)
    }

    private fun parseTimer(text: String): VoiceIntent.SetTimer? {
        val durationRegex = Regex("(\\d+|one|two|three|four|five|six|seven|eight|nine|ten|fifteen|twenty|thirty|forty|forty-five|a|an)\\s*(hour|hours|hr|hrs|minute|minutes|min|mins|second|seconds|sec|secs)")
        val matches = durationRegex.findAll(text).toList()
        if (matches.isEmpty()) return null

        var totalSeconds = 0
        for (m in matches) {
            val amountStr = m.groupValues[1]
            val unit = m.groupValues[2]
            val amount = amountStr.toIntOrNull() ?: numberWords[amountStr] ?: 0
            totalSeconds += when {
                unit.startsWith("h") -> amount * 3600
                unit.startsWith("m") -> amount * 60
                else -> amount
            }
        }
        if (totalSeconds <= 0) return null

        val labelRegex = Regex("(?:timer\\s+for\\s+|set\\s+(?:a\\s+)?)([a-z]+)\\s+timer")
        val forLabelRegex = Regex("for\\s+(?:the\\s+)?([a-z]{3,18})\\s*$")
        val rawLabel = labelRegex.find(text)?.groupValues?.get(1)
            ?: forLabelRegex.find(text)?.groupValues?.get(1)
            ?: "Kitchen Timer"

        val cleanedLabel = if (rawLabel in setOf("minutes", "minute", "seconds", "second", "mins", "secs", "hours")) {
            "Kitchen Timer"
        } else {
            rawLabel.replaceFirstChar { it.uppercase() }
        }

        return VoiceIntent.SetTimer(seconds = totalSeconds, label = cleanedLabel)
    }

    fun styleLine(baseLine: String, persona: ChefPersona, isCelebration: Boolean = false): String {
        return when (persona) {
            ChefPersona.WARM -> if (isCelebration) "Wonderful job! $baseLine" else baseLine
            ChefPersona.PRO_CHEF -> baseLine
            ChefPersona.RAMSAY_PLAYFUL -> if (isCelebration) {
                "NOW THAT'S COOKING! $baseLine"
            } else {
                "Eyes on the pan, chef! $baseLine"
            }
        }
    }
}
