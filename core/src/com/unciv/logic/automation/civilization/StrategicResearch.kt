package com.unciv.logic.automation.civilization

import com.unciv.models.ruleset.tech.Technology
import com.unciv.view.CivView

/** Extension point for an opt-in strategic agent. Native AI remains the default. */
internal object StrategicResearch {
    fun choose(civView: CivView, candidates: List<Technology>, fallback: Technology): Technology {
        val civ = civView.getCiv()
        val parameters = civ.gameInfo.gameParameters
        if (!parameters.isOnlineMultiplayer && parameters.strategicAllyCiv == civ.civID) {
            val available = candidates.filter { civ.tech.canBeResearched(it.name) }
            if (!civ.isHuman() && "SCIENCE" in civ.gameInfo.gptPendingOrders) {
                val scientific = listOf("Education", "Scientific Theory", "Writing", "Philosophy", "Pottery")
                    .firstNotNullOfOrNull { name -> available.firstOrNull { it.name == name } }
                if (scientific != null) {
                    civ.gameInfo.gptPendingOrders.remove("SCIENCE")
                    civ.gameInfo.gptDialogueHistory.add("Tour ${civ.gameInfo.turns} — Ordre exécuté : recherche ${scientific.name}")
                    return scientific
                }
            }
            val decision = GptStrategyClient.choose(civ.civID, civ.cities.size, available.map { it.name })
            available.firstOrNull { it.name == decision }?.let { return it }
            // Local deterministic policy, not an LLM: prioritize economic and scientific foundations.
            val priorities = listOf("Pottery", "Writing", "Mining", "Animal Husbandry", "Calendar", "Education")
            for (name in priorities) {
                val candidate = candidates.firstOrNull { it.name == name && civ.tech.canBeResearched(it.name) }
                if (candidate != null) return candidate
            }
        }
        // Never allow an unavailable technology to enter the research queue.
        return candidates.firstOrNull {
            it.name == fallback.name && civView.getCiv().tech.canBeResearched(it.name)
        } ?: fallback
    }
}
