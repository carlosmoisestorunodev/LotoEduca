package com.lotoeduca.client.screens

import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.actions.Actions
import com.badlogic.gdx.scenes.scene2d.ui.Dialog
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener
import com.badlogic.gdx.utils.Align
import com.lotoeduca.client.LotoEducaGame
import com.lotoeduca.client.model.BoardAssignedDto
import com.lotoeduca.client.model.CardCalledDto
import com.lotoeduca.client.model.CellMarkedDto
import com.lotoeduca.client.model.ErrorDto
import com.lotoeduca.client.model.GameCountdownDto
import com.lotoeduca.client.model.GameOverDto
import com.lotoeduca.client.model.RoomStateDto
import com.lotoeduca.client.ui.state.GameBoardViewState

class GameScreen(
    game: LotoEducaGame,
    initialRoomState: RoomStateDto,
    localPlayerId: String?,
    localPlayerName: String,
    boardAssigned: BoardAssignedDto
) : BaseScreen(game) {

    private var latestRoomState: RoomStateDto = initialRoomState
    private val boardState = GameBoardViewState(
        roomCode = boardAssigned.roomCode.ifBlank { initialRoomState.roomCode },
        cells = boardAssigned.cells,
        localPlayerId = localPlayerId,
        localPlayerName = localPlayerName,
        players = initialRoomState.players
    )

    private var isGameOver = false

    private lateinit var deckCounterLabel: Label
    private lateinit var playersHudTable: Table
    private lateinit var questionBannerTable: Table
    private lateinit var questionLabel: Label
    private lateinit var feedbackLabel: Label
    private val cellButtons = LinkedHashMap<Int, TextButton>()

    init {
        buildUi()
        renderPlayersHud()
    }

    private fun buildUi() {
        val root = Table(skin).apply {
            setFillParent(true)
            pad(16f)
            top()
        }

        // Top HUD Bar
        val hudCard = Table(skin).apply {
            background = skin.getDrawable("card-bg")
            pad(12f, 14f, 12f, 14f)
        }
        val topInfoRow = Table(skin)
        val roomLabel = Label("Sala: ${boardState.roomCode}", skin, "host-badge")
        deckCounterLabel = Label(boardState.deckCounterLabel(), skin, "muted").apply {
            setAlignment(Align.center)
        }
        val leaveButton = TextButton("Abandonar", skin, "danger").apply {
            addListener(object : ChangeListener() {
                override fun changed(event: ChangeEvent?, actor: Actor?) {
                    if (!isGameOver) {
                        showAbandonConfirmationDialog()
                    }
                }
            })
        }
        topInfoRow.add(roomLabel).left().expandX()
        topInfoRow.add(deckCounterLabel).center().padRight(8f)
        topInfoRow.add(leaveButton).right().height(34f).padLeft(4f)

        playersHudTable = Table(skin).apply {
            left()
        }

        hudCard.add(topInfoRow).growX().padBottom(8f).row()
        hudCard.add(playersHudTable).growX().row()
        root.add(hudCard).growX().padBottom(14f).row()

        // Central Called-Card Banner
        questionBannerTable = Table(skin).apply {
            background = skin.getDrawable("banner-bg")
            pad(20f, 16f, 20f, 16f)
            isTransform = true
        }
        val bannerCaption = Label("CARTA CANTADA", skin, "muted").apply {
            setAlignment(Align.center)
        }
        questionLabel = Label(uiText("¡Prepárate! Iniciando..."), skin, "title").apply {
            wrap = true
            setAlignment(Align.center)
        }
        questionBannerTable.add(bannerCaption).growX().padBottom(6f).row()
        questionBannerTable.add(questionLabel).growX().minHeight(58f).row()
        root.add(questionBannerTable).growX().padBottom(10f).row()

        // Short feedback label (errors / status)
        feedbackLabel = Label("", skin, "error").apply {
            wrap = true
            setAlignment(Align.center)
        }
        root.add(feedbackLabel).growX().minHeight(28f).padBottom(8f).row()

        // Interactive 4x4 Grid
        val gridTable = Table(skin).apply {
            background = skin.getDrawable("card-bg")
            pad(10f)
        }

        val sortedCells = boardState.cells
        for (rowIdx in 0 until 4) {
            for (colIdx in 0 until 4) {
                val cellIndex = rowIdx * 4 + colIdx
                val cell = sortedCells.getOrNull(cellIndex)
                val answerText = uiText(cell?.answer ?: "")

                val cellButton = TextButton(answerText, skin, "cell").apply {
                    label.wrap = true
                    label.setAlignment(Align.center)
                    addListener(object : ChangeListener() {
                        override fun changed(event: ChangeEvent?, actor: Actor?) {
                            if (isGameOver || boardState.isCellMarked(cellIndex)) return
                            game.socketClient.markCell(boardState.roomCode, cellIndex)
                        }
                    })
                }
                cellButtons[cellIndex] = cellButton
                gridTable.add(cellButton).expand().fill().minHeight(104f).pad(4f)
            }
            gridTable.row()
        }

        root.add(gridTable).grow().row()
        stage.addActor(root)
    }

    private fun renderPlayersHud() {
        playersHudTable.clearChildren()
        for (player in boardState.players) {
            val marked = boardState.getPlayerMarkedCount(player.playerId)
            val isLocal = player.playerId == boardState.localPlayerId
            val chipStyle = if (isLocal) "host-badge" else "muted"
            val chipTable = Table(skin).apply {
                background = skin.getDrawable("panel-bg")
                pad(4f, 8f, 4f, 8f)
            }
            chipTable.add(Label("${player.name}: $marked/4", skin, chipStyle))
            playersHudTable.add(chipTable).padRight(6f).padTop(2f)
        }
    }

    override fun onGameCountdown(countdown: GameCountdownDto) {
        if (boardState.currentCard == null) {
            questionLabel.setText("Iniciando en ${countdown.secondsRemaining}...")
        }
    }

    override fun onCardCalled(card: CardCalledDto) {
        boardState.onCardCalled(card)
        deckCounterLabel.setText(boardState.deckCounterLabel())
        questionLabel.setText(uiText(card.question))

        questionBannerTable.validate()
        questionBannerTable.setOrigin(Align.center)
        questionBannerTable.clearActions()
        questionBannerTable.setScale(1f)
        questionBannerTable.addAction(
            Actions.sequence(
                Actions.scaleTo(1.06f, 1.06f, 0.12f),
                Actions.scaleTo(1f, 1f, 0.12f)
            )
        )
    }

    override fun onCellMarked(cell: CellMarkedDto) {
        boardState.updatePlayerProgress(cell.playerId, cell.markedCount)
        renderPlayersHud()

        if (cell.playerId == boardState.localPlayerId) {
            boardState.markCell(cell.cellIndex)
            cellButtons[cell.cellIndex]?.let { button ->
                button.clearActions()
                button.style = skin.get("cell-marked", TextButton.TextButtonStyle::class.java)
                button.isDisabled = true
            }
        }
    }

    override fun onRoomStateUpdated(state: RoomStateDto) {
        latestRoomState = state
        for (player in state.players) {
            boardState.updatePlayerProgress(player.playerId, player.markedCount)
        }
        renderPlayersHud()
    }

    override fun onError(error: ErrorDto) {
        val targetIndex = error.cellIndex
        if (targetIndex != null) {
            shakeCell(targetIndex)
            val feedback = if (error.code == "CARD_NOT_CALLED") {
                "¡Esa carta aún no ha salido!"
            } else {
                error.message.ifBlank { "Jugada inválida (${error.code})" }
            }
            showTemporaryFeedback(feedback)
        } else {
            showTemporaryFeedback(error.message.ifBlank { "Error: ${error.code}" })
        }
    }

    override fun onGameOver(result: GameOverDto) {
        if (isGameOver) return
        isGameOver = true

        // Highlight winning line when the local player completed 4-in-a-row
        val winningLine = result.winningLine
        if (!winningLine.isNullOrEmpty() && result.winnerId == boardState.localPlayerId) {
            for (index in winningLine) {
                cellButtons[index]?.let { button ->
                    button.clearActions()
                    button.style = skin.get("cell-winner", TextButton.TextButtonStyle::class.java)
                    button.isDisabled = true
                }
            }
        }

        val bannerText = when (result.reason) {
            "WINNER_FOUND" -> uiText("¡Lotería! Ganó ${result.winnerName ?: "un jugador"}")
            "OPPONENT_ABANDONED" -> uiText("¡Victoria por abandono! Ganó ${result.winnerName ?: "un jugador"}")
            "DECK_EXHAUSTED" -> uiText("Mazo agotado — Empate")
            "INSUFFICIENT_PLAYERS" -> uiText("Partida finalizada")
            else -> uiText("Fin de la partida")
        }
        questionLabel.setText(bannerText)

        val finalPlayers = boardState.playersWithFinalProgress()
        val updatedRoomState = latestRoomState.copy(
            status = "FINISHED",
            players = finalPlayers
        )

        stage.addAction(
            Actions.sequence(
                Actions.delay(GAME_OVER_DELAY_SECONDS),
                Actions.run {
                    game.navigateTo(
                        ResultScreen(
                            game = game,
                            gameOver = result,
                            roomState = updatedRoomState,
                            localPlayerId = boardState.localPlayerId,
                            localPlayerName = boardState.localPlayerName
                        )
                    )
                }
            )
        )
    }

    override fun onDisconnected(reason: String) {
        game.navigateTo(HomeScreen(game, initialPlayerName = boardState.localPlayerName))
    }

    private fun shakeCell(cellIndex: Int) {
        val button = cellButtons[cellIndex] ?: return
        if (boardState.isCellMarked(cellIndex)) return

        button.clearActions()
        button.style = skin.get("cell-error", TextButton.TextButtonStyle::class.java)
        button.addAction(
            Actions.sequence(
                Actions.moveBy(-8f, 0f, 0.045f),
                Actions.moveBy(16f, 0f, 0.045f),
                Actions.moveBy(-14f, 0f, 0.045f),
                Actions.moveBy(10f, 0f, 0.045f),
                Actions.moveBy(-4f, 0f, 0.045f),
                Actions.run {
                    if (!boardState.isCellMarked(cellIndex)) {
                        button.style = skin.get("cell", TextButton.TextButtonStyle::class.java)
                    }
                }
            )
        )
    }

    private fun showAbandonConfirmationDialog() {
        val dialog = object : Dialog("¿Abandonar partida?", skin) {
            override fun result(confirmObject: Any?) {
                if (confirmObject == true && !isGameOver) {
                    isGameOver = true
                    val abandonedCode = boardState.roomCode
                    game.socketClient.leaveRoom(abandonedCode)
                    game.navigateTo(
                        HomeScreen(
                            game = game,
                            initialPlayerName = boardState.localPlayerName,
                            statusBanner = "Abandonaste la sala $abandonedCode (Derrota registrada). " +
                                "Puedes crear/unirte a otra sala o esperar a que termine para volver a entrar.",
                            prefillRoomCode = abandonedCode
                        )
                    )
                }
            }
        }
        dialog.isModal = true
        dialog.isMovable = false
        dialog.pad(20f)
        dialog.contentTable.pad(14f, 8f, 18f, 8f)
        val messageLabel = Label(
            "Si abandonas ahora, perderás esta partida en tu historial de puntajes.\n" +
                "Podrás crear otra sala, unirte a otra o volver a esta cuando termine.",
            skin,
            "default"
        ).apply {
            wrap = true
            setAlignment(Align.center)
        }
        dialog.contentTable.add(messageLabel).width(420f)
        dialog.buttonTable.padTop(8f).defaults().height(46f).minWidth(160f).pad(6f)
        dialog.button("Cancelar", false, skin.get("chip", TextButton.TextButtonStyle::class.java))
        dialog.button("Sí, abandonar", true, skin.get("danger", TextButton.TextButtonStyle::class.java))
        dialog.show(stage)
    }

    private fun showTemporaryFeedback(message: String) {
        feedbackLabel.setText(message)
        feedbackLabel.clearActions()
        feedbackLabel.addAction(
            Actions.sequence(
                Actions.delay(2.0f),
                Actions.run { feedbackLabel.setText("") }
            )
        )
    }

    companion object {
        private const val GAME_OVER_DELAY_SECONDS = 1.2f
    }
}
