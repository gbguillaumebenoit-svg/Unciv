package com.unciv.logic.automation.civilization

import com.unciv.models.ruleset.tech.Technology
import com.unciv.view.CivView

/** Extension point for an opt-in strategic agent. Native AI remains the default. */
internal object StrategicResearch {
    fun choose(civView: CivView, candidates: List<Technology>, fallback: Technology): Technology {
        // A future per-game agent can supply a candidate name here.
        // Never allow an unavailable technology to enter the research queue.
        return candidates.firstOrNull {
            it.name == fallback.name && civView.getCiv().tech.canBeResearched(it.name)
        } ?: fallback
    }
}
