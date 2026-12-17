package com.unciv.ui.screens.worldscreen.mainmenu

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.ui.Cell
import com.badlogic.gdx.scenes.scene2d.ui.TextButton.TextButtonStyle
import com.unciv.ui.components.input.KeyboardBinding
import com.unciv.ui.components.input.onLongPress
import com.unciv.ui.popups.Popup
import com.unciv.logic.automation.civilization.GptStrategyClient
import com.unciv.ui.components.widgets.UncivTextField
import com.unciv.ui.components.extensions.toLabel
import com.unciv.ui.screens.basescreen.BaseScreen
import com.unciv.ui.screens.savescreens.LoadGameScreen
import com.unciv.ui.screens.victoryscreen.VictoryScreen
import com.unciv.ui.screens.worldscreen.WorldScreen

/** The in-game menu called from the "Hamburger" button top-left
 *
 *  Popup automatically opens as soon as it's initialized
 */
class WorldScreenMenuPopup(
    val worldScreen: WorldScreen,
    expertMode: Boolean = false
) : Popup(worldScreen, scrollable = Scrollability.All) {
    private val singleColumn: Boolean
    private fun <T: Actor?> Cell<T>.nextColumn() {
        if (!singleColumn && column == 0) return
        row()
    }

    init {
        worldScreen.autoPlay.stopAutoPlay()
        defaults().fillX()

        val showSave = !worldScreen.gameInfo.gameParameters.isOnlineMultiplayer
        val showMusic = worldScreen.game.musicController.isMusicAvailable()
        val showConsole = showSave && expertMode
        val buttonCount = 8 + (if (showSave) 1 else 0) + (if (showMusic) 1 else 0) + (if (showConsole) 1 else 0)

        val emptyPrefHeight = this.prefHeight
        val firstCell = addButton("Main menu") {
            worldScreen.game.goToMainMenu()
        }
        singleColumn = worldScreen.isCrampedPortrait() ||
            2 * prefWidth > maxPopupWidth ||  // Very coarse: Assume width of translated "Main menu" is representative
            buttonCount * (prefHeight - emptyPrefHeight) + emptyPrefHeight < maxPopupHeight
        firstCell.nextColumn()

        addButton("Civilopedia", KeyboardBinding.Civilopedia) {
            close()
            worldScreen.openCivilopedia()
        }.nextColumn()
        if (showSave)
            addButton("Save game", KeyboardBinding.SaveGame) {
                close()
                worldScreen.openSaveGameScreen()
            }.nextColumn()
        addButton("Load game", KeyboardBinding.LoadGame) {
            close()
            worldScreen.game.pushScreen { LoadGameScreen() }
        }.nextColumn()
        addButton("Start new game", KeyboardBinding.NewGame) {
            close()
            worldScreen.openNewGameScreen()
        }.nextColumn()
        addButton("Victory status", KeyboardBinding.VictoryScreen) {
            close()
            worldScreen.game.pushScreen { VictoryScreen(worldScreen) }
        }.nextColumn()
        val optionsCell = addButton("Options", KeyboardBinding.Options) {
            close()
            worldScreen.openOptionsPopup()
        }
        optionsCell.actor.onLongPress {
            close()
            worldScreen.openOptionsPopup(withDebug = true)
        }
        optionsCell.nextColumn()
        if (showMusic)
            addButton("Music", KeyboardBinding.MusicPlayer) {
                close()
                WorldScreenMusicPopup(worldScreen).open(force = true)
            }.nextColumn()

        if (showConsole)
            addButton("Developer Console", KeyboardBinding.DeveloperConsole) {
                close()
                worldScreen.openDeveloperConsole()
            }.nextColumn()
        
        val allyName = worldScreen.gameInfo.gameParameters.strategicAllyCiv
        if (showSave && allyName.isNotEmpty() && worldScreen.viewingCiv.isHuman()) {
            addButton("Parler à GPT") {
                close()
                GptDialoguePopup(worldScreen).open()
            }.nextColumn()
            addButton("Connexion GPT") {
                close()
                val config = Popup(worldScreen)
                val endpoint = UncivTextField("https://serveur/strategy", GptStrategyClient.endpoint)
                val token = UncivTextField("Jeton privé", GptStrategyClient.accessToken)
                token.setPasswordMode(true)
                config.add("Configuration GPT — session uniquement".toLabel()).row()
                config.add(endpoint).width(360f).row()
                config.add(token).width(360f).row()
                config.add(GptStrategyClient.lastStatus.toLabel()).row()
                config.addButton("Activer GPT") {
                    val address = endpoint.text.trim()
                    if (address.startsWith("https://") && token.text.isNotBlank()) {
                        GptStrategyClient.endpoint = address
                        GptStrategyClient.accessToken = token.text
                        GptStrategyClient.lastStatus = "GPT configuré — en attente de décision"
                        config.close()
                    }
                }.row()
                config.addButton("Désactiver GPT") {
                    GptStrategyClient.endpoint = ""
                    GptStrategyClient.accessToken = ""
                    GptStrategyClient.lastStatus = "GPT non configuré"
                    config.close()
                }.row()
                config.addCloseButton()
                config.open()
            }.nextColumn()
            addButton("État de mon allié") {
                close()
                val ally = worldScreen.gameInfo.civilizations.firstOrNull { it.civID == allyName }
                val report = Popup(worldScreen)
                report.add("Rapport stratégique".toLabel()).row()
                report.add(GptStrategyClient.lastStatus.toLabel()).row()
                if (ally == null || ally.isDefeated()) {
                    report.add("Votre allié est indisponible.".toLabel()).row()
                } else {
                    report.add(ally.civName.toLabel()).row()
                    report.add("Priorité : développement économique et scientifique.".toLabel()).row()
                    report.add("Villes : ${ally.cities.size}".toLabel()).row()
                    report.add("Guerres en cours : ${ally.getCivsAtWarWith().joinToString { it.civName }}".toLabel()).row()
                }
                report.addCloseButton()
                report.open()
            }.nextColumn()
        }

        addButton("Exit") {
            close()
            Gdx.app.exit()
        }.apply { actor.style = BaseScreen.skin.get("negative", TextButtonStyle::class.java) }
            .nextColumn()

        addCloseButton().run { colspan(if (singleColumn || column == 1) 1 else 2) }
        pack()

        open(force = true)
    }
}
