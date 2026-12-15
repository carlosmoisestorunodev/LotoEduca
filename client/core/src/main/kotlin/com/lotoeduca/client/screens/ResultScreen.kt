package com.lotoeduca.client.screens

import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener
import com.badlogic.gdx.utils.Align
import com.lotoeduca.client.LotoEducaGame
import com.lotoeduca.client.model.GameOverDto
import com.lotoeduca.client.model.RoomStateDto

class ResultScreen(
    game: LotoEducaGame,
    private val gameOver: GameOverDto,
    private var roomState: RoomStateDto,
    private val localPlayerId: String?,
    private val localPlayerName: String
) : BaseScreen(game) {

    private lateinit var backToLobbyButton: TextButton

    init {
        buildUi()
    }

    private fun buildUi() {
        val root = Table(skin).apply {
            setFillParent(true)
            pad(24f)
            top()
        }

        // Outcome Header Card
        val headerCard = Table(skin).apply {
            background = skin.getDrawable("banner-bg")
            pad(24f, 18f, 24f, 18f)
        }

        val isLocalWinner = gameOver.reason == "WINNER_FOUND" &&
            !localPlayerId.isNullOrBlank() &&
            gameOver.winnerId == localPlayerId

        val outcomeTitle = when (gameOver.reason) {
            "WINNER_FOUND" -> "¡Lotería! Ganó ${gameOver.winnerName ?: "Jugador"}"
            "DECK_EXHAUSTED" -> "Mazo agotado — Empate técnico"
            "INSUFFICIENT_PLAYERS" -> "Partida finalizada por falta de jugadores"
            else -> "Fin de la partida"
        }

        val outcomeSubtitle = when {
            isLocalWinner -> "¡Felicidades, completaste 4 en línea!"
            gameOver.reason == "WINNER_FOUND" -> "¡Buen intento! Sigue practicando."
            gameOver.reason == "DECK_EXHAUSTED" -> "Se cantaron las 54 cartas sin completar 4 en línea."
            gameOver.reason == "INSUFFICIENT_PLAYERS" -> "Se requieren al menos 2 jugadores activos."
            else -> ""
        }

        val titleLabel = Label(outcomeTitle, skin, if (isLocalWinner) "code" else "title").apply {
            wrap = true
            setAlignment(Align.center)
        }
        headerCard.add(titleLabel).growX().padBottom(10f).row()
        if (outcomeSubtitle.isNotBlank()) {
            val subtitleLabel = Label(outcomeSubtitle, skin, if (isLocalWinner) "success" else "muted").apply {
                wrap = true
                setAlignment(Align.center)
            }
            headerCard.add(subtitleLabel).growX().row()
        }

        root.add(headerCard).growX().padTop(20f).padBottom(20f).row()

        // Player Summary Card
        val summaryCard = Table(skin).apply {
            background = skin.getDrawable("card-bg")
            pad(18f)
        }
        summaryCard.add(Label("Resumen de Jugadores", skin, "subtitle")).left().padBottom(12f).row()

        val sortedPlayers = roomState.players.sortedByDescending { it.markedCount }
        for (player in sortedPlayers) {
            val row = Table(skin).apply {
                background = skin.getDrawable("panel-bg")
                pad(10f, 14f, 10f, 14f)
            }
            val isLocal = player.playerId == localPlayerId
            val isWinner = gameOver.reason == "WINNER_FOUND" && player.playerId == gameOver.winnerId
            val nameText = buildString {
                append(player.name)
                if (isLocal) append(" (Tú)")
                if (isWinner) append(" [Ganador]")
            }
            val nameStyle = if (isWinner) "host-badge" else "default"
            row.add(Label(nameText, skin, nameStyle)).left().expandX()
            row.add(Label("${player.markedCount} marcadas", skin, "muted")).right()
            summaryCard.add(row).growX().padBottom(8f).row()
        }

        root.add(summaryCard).growX().padBottom(24f).row()

        // Action Buttons
        val canReturnToLobby = game.socketClient.isConnected &&
            gameOver.reason != "INSUFFICIENT_PLAYERS" &&
            roomState.roomCode.isNotBlank()

        backToLobbyButton = TextButton("Volver al Lobby", skin, "primary").apply {
            isDisabled = !canReturnToLobby
            addListener(object : ChangeListener() {
                override fun changed(event: ChangeEvent?, actor: Actor?) {
                    if (isDisabled) return
                    game.socketClient.requestRematch(roomState.roomCode)
                    game.navigateTo(
                        LobbyScreen(
                            game = game,
                            initialRoomState = roomState.copy(status = "WAITING_FOR_PLAYERS"),
                            localPlayerName = localPlayerName,
                            localPlayerId = localPlayerId
                        )
                    )
                }
            })
        }

        val exitHomeButton = TextButton("Salir al Inicio", skin, "danger").apply {
            addListener(object : ChangeListener() {
                override fun changed(event: ChangeEvent?, actor: Actor?) {
                    game.socketClient.disconnect()
                    game.navigateTo(HomeScreen(game, initialPlayerName = localPlayerName))
                    game.socketClient.connect()
                }
            })
        }

        root.add(backToLobbyButton).growX().height(54f).padBottom(12f).row()
        root.add(exitHomeButton).growX().height(50f).row()

        stage.addActor(root)
    }

    override fun onRoomStateUpdated(state: RoomStateDto) {
        roomState = state
        backToLobbyButton.isDisabled = !game.socketClient.isConnected || state.roomCode.isBlank()
    }

    override fun onDisconnected(reason: String) {
        backToLobbyButton.isDisabled = true
    }
}
