package com.lotoeduca.client.screens

import com.badlogic.gdx.math.Interpolation
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.actions.Actions
import com.badlogic.gdx.scenes.scene2d.ui.Dialog
import com.badlogic.gdx.scenes.scene2d.ui.Image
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
import com.lotoeduca.client.ui.UiSkinFactory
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

    private lateinit var deckProgressLabel: Label
    private lateinit var voiceToggleButton: TextButton
    private lateinit var sfxToggleButton: TextButton
    private lateinit var playersHudTable: Table
    private lateinit var questionBannerTable: Table
    private lateinit var questionLabel: Label
    private lateinit var timerFillBar: Image
    private lateinit var feedbackLabel: Label
    private val cellButtons = LinkedHashMap<Int, TextButton>()
    private val cellSizeTiers = LinkedHashMap<Int, String>()

    init {
        buildUi()
        renderPlayersHud()
        syncAudioButtons()
    }

    private fun buildUi() {
        val root = Table(skin).apply {
            setFillParent(true)
            pad(14f)
            top()
        }

        // Top HUD Card (Azul Talavera decorative frame)
        val hudCard = Table(skin).apply {
            background = skin.getDrawable("hud-bg")
            pad(10f, 12f, 10f, 12f)
        }

        val topInfoRow = Table(skin)
        val roomLabel = Label("Sala: ${boardState.roomCode}", skin, "host-badge")
        val leaveButton = TextButton("Abandonar", skin, "danger").apply {
            addListener(object : ChangeListener() {
                override fun changed(event: ChangeEvent?, actor: Actor?) {
                    if (!isGameOver) {
                        game.audioManager.playClick()
                        showAbandonConfirmationDialog()
                    }
                }
            })
        }
        topInfoRow.add(roomLabel).left().expandX()
        topInfoRow.add(leaveButton).right().height(34f)

        // Compact audio controls row + players HUD
        val controlsRow = Table(skin)
        voiceToggleButton = TextButton("", skin, "chip").apply {
            addListener(object : ChangeListener() {
                override fun changed(event: ChangeEvent?, actor: Actor?) {
                    game.cardAnnouncer.toggleVoiceMute()
                    game.audioManager.playClick()
                    syncAudioButtons()
                }
            })
        }
        sfxToggleButton = TextButton("", skin, "chip").apply {
            addListener(object : ChangeListener() {
                override fun changed(event: ChangeEvent?, actor: Actor?) {
                    val muted = game.audioManager.toggleSfxMute()
                    if (!muted) {
                        game.audioManager.playClick()
                    }
                    syncAudioButtons()
                }
            })
        }
        playersHudTable = Table(skin).apply {
            left()
        }
        controlsRow.add(playersHudTable).left().expandX().padRight(6f)
        controlsRow.add(voiceToggleButton).height(30f).padRight(6f)
        controlsRow.add(sfxToggleButton).height(30f)

        hudCard.add(topInfoRow).growX().padBottom(8f).row()
        hudCard.add(controlsRow).growX().row()
        root.add(hudCard).growX().padBottom(12f).row()

        // Central Called-Card Banner: Azul Talavera outer frame + Crema Papel Amate inner card with Tinta Carbón text
        questionBannerTable = Table(skin).apply {
            background = skin.getDrawable("banner-bg")
            pad(12f, 14f, 12f, 14f)
            isTransform = true
        }
        val bannerCaption = Label("CARTA CANTADA", skin, "host-badge").apply {
            setAlignment(Align.center)
        }
        val questionInnerCard = Table(skin).apply {
            background = skin.getDrawable("question-card-bg")
            pad(12f, 14f, 12f, 14f)
        }
        questionLabel = Label(uiText("¡Prepárate!"), skin, "question-dark").apply {
            wrap = true
            setAlignment(Align.center)
        }
        questionInnerCard.add(questionLabel).growX().minHeight(58f)

        deckProgressLabel = Label(boardState.formatDeckProgress(), skin, "host-badge").apply {
            setAlignment(Align.center)
        }

        val timerTrack = Table(skin).apply {
            background = skin.getDrawable("progress-bg")
            pad(1f)
        }
        timerFillBar = Image(skin.getDrawable("progress-fill")).apply {
            setOrigin(Align.left)
            scaleX = 0f
        }
        timerTrack.add(timerFillBar).growX().height(8f)

        questionBannerTable.add(bannerCaption).growX().padBottom(6f).row()
        questionBannerTable.add(questionInnerCard).growX().padBottom(8f).row()
        questionBannerTable.add(deckProgressLabel).growX().padBottom(8f).row()
        questionBannerTable.add(timerTrack).growX().height(10f).row()
        root.add(questionBannerTable).growX().padBottom(8f).row()

        // Short feedback label (errors / status)
        feedbackLabel = Label("", skin, "error").apply {
            wrap = true
            setAlignment(Align.center)
        }
        root.add(feedbackLabel).growX().minHeight(24f).padBottom(6f).row()

        // Interactive 4x4 Ivory Card Grid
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
                val sizeTier = UiSkinFactory.cardSizeTier(answerText)
                cellSizeTiers[cellIndex] = sizeTier

                val cellButton = TextButton(answerText, skin, "cell-$sizeTier").apply {
                    isTransform = true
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
                gridTable.add(cellButton).expand().fill().minHeight(100f).pad(5f)
            }
            gridTable.row()
        }

        root.add(gridTable).grow().row()
        stage.addActor(root)
    }

    private fun syncAudioButtons() {
        val voiceOn = !game.cardAnnouncer.isVoiceMuted
        voiceToggleButton.setText(if (voiceOn) "Voz: ON" else "Voz: OFF")
        voiceToggleButton.style = skin.get(
            if (voiceOn) "chip-selected" else "chip",
            TextButton.TextButtonStyle::class.java
        )

        val sfxOn = !game.audioManager.isSfxMuted
        sfxToggleButton.setText(if (sfxOn) "SFX: ON" else "SFX: OFF")
        sfxToggleButton.style = skin.get(
            if (sfxOn) "chip-selected" else "chip",
            TextButton.TextButtonStyle::class.java
        )
    }

    private fun renderPlayersHud() {
        playersHudTable.clearChildren()
        for (player in boardState.players) {
            val marked = boardState.getPlayerMarkedCount(player.playerId)
            val isLocal = player.playerId == boardState.localPlayerId
            val chipStyle = if (isLocal) "host-badge" else "muted"
            val chipTable = Table(skin).apply {
                background = skin.getDrawable("panel-bg")
                pad(3f, 7f, 3f, 7f)
            }
            chipTable.add(Label(uiText(boardState.formatPlayerProgress(player.name, marked)), skin, chipStyle))
            playersHudTable.add(chipTable).padRight(5f)
        }
    }

    override fun onGameCountdown(countdown: GameCountdownDto) {
        if (boardState.currentCard == null) {
            questionLabel.setText(uiText("Iniciando en ${countdown.secondsRemaining}..."))
        }
    }

    override fun onCardCalled(card: CardCalledDto) {
        boardState.onCardCalled(card)
        deckProgressLabel.setText(boardState.formatDeckProgress())
        questionLabel.setText(uiText(card.question))

        // Play chime SFX + announce aloud via native TTS (if enabled)
        game.audioManager.playCardCalled()
        game.cardAnnouncer.announceCard(card.question, latestRoomState.deckId)

        // Banner pulse animation (1.06f -> 1.0f)
        questionBannerTable.validate()
        questionBannerTable.setOrigin(Align.center)
        questionBannerTable.clearActions()
        questionBannerTable.setScale(1f)
        questionBannerTable.addAction(
            Actions.sequence(
                Actions.scaleTo(1.06f, 1.06f, 0.12f, Interpolation.sineOut),
                Actions.scaleTo(1f, 1f, 0.12f, Interpolation.sineIn)
            )
        )

        // Smooth timer progress bar draining over card.timeLimitMs
        val durationSec = (card.timeLimitMs.coerceAtLeast(500L)) / 1000f
        timerFillBar.clearActions()
        timerFillBar.setOrigin(Align.left)
        timerFillBar.scaleX = 1f
        timerFillBar.addAction(Actions.scaleTo(0f, 1f, durationSec))
    }

    override fun onCellMarked(cell: CellMarkedDto) {
        boardState.updatePlayerProgress(cell.playerId, cell.markedCount)
        renderPlayersHud()

        if (cell.playerId == boardState.localPlayerId) {
            boardState.markCell(cell.cellIndex)
            game.audioManager.playMarkSuccess()
            cellButtons[cell.cellIndex]?.let { button ->
                val tier = cellSizeTiers[cell.cellIndex] ?: "medium"
                button.clearActions()
                button.style = skin.get("cell-marked-$tier", TextButton.TextButtonStyle::class.java)
                button.isDisabled = true
                button.validate()
                button.setOrigin(Align.center)
                button.setScale(0.88f)
                button.addAction(
                    Actions.sequence(
                        Actions.scaleTo(1.10f, 1.10f, 0.14f, Interpolation.swingOut),
                        Actions.scaleTo(1f, 1f, 0.14f, Interpolation.swingOut)
                    )
                )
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
            game.audioManager.playMarkError()
            shakeCell(targetIndex)
            val feedback = if (error.code == "CARD_NOT_CALLED") {
                uiText("¡Esa carta aún no ha salido!")
            } else {
                uiText(error.message.ifBlank { "Jugada inválida (${error.code})" })
            }
            showTemporaryFeedback(feedback)
        } else {
            showTemporaryFeedback(uiText(error.message.ifBlank { "Error: ${error.code}" }))
        }
    }

    override fun onGameOver(result: GameOverDto) {
        if (isGameOver) return
        isGameOver = true
        timerFillBar.clearActions()
        game.cardAnnouncer.stop()

        if (result.reason == "WINNER_FOUND" || result.reason == "OPPONENT_ABANDONED") {
            game.audioManager.playWin()
        }

        // Sequential golden highlight on the 4 winning cells when local player won
        val winningLine = result.winningLine
        if (!winningLine.isNullOrEmpty() && result.winnerId == boardState.localPlayerId) {
            winningLine.forEachIndexed { step, cellIndex ->
                cellButtons[cellIndex]?.let { button ->
                    button.clearActions()
                    button.validate()
                    button.setOrigin(Align.center)
                    button.addAction(
                        Actions.sequence(
                            Actions.delay(step * 0.12f),
                            Actions.run {
                                val tier = cellSizeTiers[cellIndex] ?: "medium"
                                button.style = skin.get("cell-winner-$tier", TextButton.TextButtonStyle::class.java)
                                button.isDisabled = true
                            },
                            Actions.scaleTo(1.12f, 1.12f, 0.12f, Interpolation.swingOut),
                            Actions.scaleTo(1f, 1f, 0.12f, Interpolation.sineIn)
                        )
                    )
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
        game.cardAnnouncer.stop()
        game.navigateTo(HomeScreen(game, initialPlayerName = boardState.localPlayerName))
    }

    private fun shakeCell(cellIndex: Int) {
        val button = cellButtons[cellIndex] ?: return
        if (boardState.isCellMarked(cellIndex)) return

        val tier = cellSizeTiers[cellIndex] ?: "medium"
        button.clearActions()
        button.style = skin.get("cell-error-$tier", TextButton.TextButtonStyle::class.java)
        button.addAction(
            Actions.sequence(
                Actions.moveBy(-10f, 0f, 0.045f),
                Actions.moveBy(20f, 0f, 0.045f),
                Actions.moveBy(-18f, 0f, 0.045f),
                Actions.moveBy(14f, 0f, 0.045f),
                Actions.moveBy(-6f, 0f, 0.045f),
                Actions.run {
                    if (!boardState.isCellMarked(cellIndex)) {
                        button.style = skin.get("cell-$tier", TextButton.TextButtonStyle::class.java)
                    }
                }
            )
        )
    }

    private fun showAbandonConfirmationDialog() {
        val dialog = object : Dialog(uiText("¿Abandonar partida?"), skin) {
            override fun result(confirmObject: Any?) {
                game.audioManager.playClick()
                if (confirmObject == true && !isGameOver) {
                    isGameOver = true
                    game.cardAnnouncer.stop()
                    val abandonedCode = boardState.roomCode
                    game.socketClient.leaveRoom(abandonedCode)
                    game.navigateTo(
                        HomeScreen(
                            game = game,
                            initialPlayerName = boardState.localPlayerName,
                            statusBanner = uiText(
                                "Abandonaste la sala $abandonedCode (Derrota registrada). " +
                                    "Puedes crear/unirte a otra sala o esperar a que termine para volver a entrar."
                            ),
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
            uiText(
                "Si abandonas ahora, perderás esta partida en tu historial de puntajes.\n" +
                    "Podrás crear otra sala, unirte a otra o volver a esta cuando termine."
            ),
            skin,
            "default"
        ).apply {
            wrap = true
            setAlignment(Align.center)
        }
        dialog.contentTable.add(messageLabel).width(420f)
        dialog.buttonTable.padTop(8f).defaults().height(46f).minWidth(160f).pad(6f)
        dialog.button("Cancelar", false, skin.get("chip", TextButton.TextButtonStyle::class.java))
        dialog.button(uiText("Sí, abandonar"), true, skin.get("danger", TextButton.TextButtonStyle::class.java))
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
