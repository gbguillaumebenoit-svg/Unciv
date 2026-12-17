package com.unciv.ui.screens.worldscreen.mainmenu

import com.badlogic.gdx.Gdx
import com.unciv.logic.automation.civilization.GptStrategyClient
import com.unciv.ui.components.extensions.toLabel
import com.unciv.ui.components.widgets.UncivTextField
import com.unciv.ui.components.widgets.WrappableLabel
import com.unciv.ui.popups.Popup
import com.unciv.ui.screens.worldscreen.WorldScreen
import com.badlogic.gdx.graphics.Color
import kotlin.concurrent.thread

internal class GptDialoguePopup(private val world: WorldScreen) : Popup(world, scrollable = Scrollability.All) {
    private val history = world.gameInfo.gptDialogueHistory
    private var pending = false

    init {
        val allyName = world.gameInfo.gameParameters.strategicAllyCiv
        val ally = world.gameInfo.civilizations.firstOrNull { it.civID == allyName }
        val width = minOf(460f, world.stage.width * 0.75f)
        add(("GPT — " + allyName).toLabel())
        row()
        val transcript = WrappableLabel(history.takeLast(8).joinToString("\n\n"), width, Color.WHITE)
        transcript.setWrap(true)
        add(transcript).width(width).row()
        val field = UncivTextField("Parler à votre allié…", "")
        add(field).width(width).row()
        fun send(message: String) {
            if (pending || message.isBlank() || ally == null || ally.isDefeated()) return
            if (GptStrategyClient.endpoint.isBlank() || GptStrategyClient.accessToken.isBlank()) {
                transcript.setText("Configurez la connexion GPT avant de dialoguer.")
                return
            }
            history.add("Tour " + world.gameInfo.turns + " — Vous : " + message.trim().take(500))
            val snapshot = history.takeLast(8)
            val turn = world.gameInfo.turns
            val cities = ally.cities.size
            pending = true
            field.text = ""
            transcript.setText(history.takeLast(8).joinToString("\n\n") + "\n\nGPT réfléchit…")
            thread(isDaemon = true, name = "Unciv-GPT-chat") {
                val reply = GptStrategyClient.chat(allyName, cities, snapshot)
                Gdx.app.postRunnable {
                    history.add("Tour " + turn + " — GPT : " + reply.reply.take(4000))
                    if (reply.order in listOf("SCIENCE", "JOIN_PARTNER_WARS") &&
                        !world.gameInfo.gameParameters.isOnlineMultiplayer &&
                        world.gameInfo.gameParameters.strategicAllyCiv == allyName &&
                        !ally.isHuman() && !ally.isDefeated()) {
                        val orders = world.gameInfo.gptPendingOrders
                        if (reply.order !in orders) orders.add(reply.order)
                        history.add("Ordre en attente : " + reply.order)
                    }
                    pending = false
                    transcript.setText(history.takeLast(8).joinToString("\n\n"))
                }
            }
        }
        addButton("Envoyer") { send(field.text) }.row()
        addButton("Stratégie commune") { send("Quelle stratégie commune proposes-tu ?") }.row()
        addButton("Renseignements") { send("Quels renseignements pouvons-nous partager ?") }.row()
        addButton("Renforts militaires") { send("Quels renforts militaires peux-tu proposer ?") }.row()
        addButton("Échanges commerciaux") { send("Quels échanges commerciaux proposes-tu ?") }.row()
        addCloseButton()
    }
}
