package com.lotoeduca.client.screens

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.math.Interpolation
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.actions.Actions
import com.badlogic.gdx.scenes.scene2d.actions.SequenceAction
import com.badlogic.gdx.scenes.scene2d.ui.Container
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Array as GdxArray
import com.lotoeduca.client.LotoEducaGame
import com.lotoeduca.client.model.BoardAssignedDto
import com.lotoeduca.client.model.CardCalledDto
import com.lotoeduca.client.model.ErrorDto
import com.lotoeduca.client.model.GameCountdownDto
import com.lotoeduca.client.model.RoomStateDto
import com.lotoeduca.client.ui.state.LobbyViewState

class LobbyScreen(
    game: LotoEducaGame,
    initialRoomState: RoomStateDto,
    localPlayerName: String,
    localPlayerId: String? = null
) : BaseScreen(game) {

    private var viewState: LobbyViewState = LobbyViewState(
        roomState = initialRoomState,
        localPlayerName = localPlayerName,
        localPlayerId = localPlayerId
    )

    private var isSyncingUi = false
    private var isCountdownRunning = false
    private var countdownCompleted = false
    private var pendingBoard: BoardAssignedDto? = null

    private lateinit var voiceToggleButton: TextButton
    private lateinit var sfxToggleButton: TextButton
    private lateinit var roomCodeLabel: Label
    private lateinit var copyCodeButton: TextButton
    private lateinit var playersHeadingLabel: Label
    private lateinit var playersListTable: Table

    private lateinit var hostConfigContainer: Table
    private lateinit var guestConfigContainer: Table
    private lateinit var deckSelectBox: SelectBox<String>
    private val intervalButtons = LinkedHashMap<Int, TextButton>()
    private lateinit var guestDeckValueLabel: Label
    private lateinit var guestIntervalValueLabel: Label

    private lateinit var startGameButton: TextButton
    private lateinit var leaveButton: TextButton
    private lateinit var errorLabel: Label

    private lateinit var countdownOverlay: Table
    private lateinit var countdownContainer: Container<Label>
    private lateinit var countdownLabel: Label

    init {
        buildUi()
        renderState()
        syncAudioButtons()
    }

    private fun buildUi() {
        val root = Table(skin).apply {
            setFillParent(true)
            pad(20f, 24f, 24f, 24f)
            top()
        }

        // Top Audio Controls Row (Voice TTS + SFX independent toggles)
        val audioBar = Table(skin)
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
        audioBar.add(Label("Sala de Espera", skin, "subtitle")).left().expandX()
        audioBar.add(voiceToggleButton).height(34f).padRight(8f)
        audioBar.add(sfxToggleButton).height(34f)
        root.add(audioBar).growX().padBottom(12f).row()

        // Room Code Card (Azul Talavera decorative frame)
        val codeCard = Table(skin).apply {
            background = skin.getDrawable("hud-bg")
            pad(16f)
        }
        val codeCaption = Label(uiText("CÓDIGO DE SALA"), skin, "muted").apply {
            setAlignment(Align.center)
        }
        roomCodeLabel = Label(viewState.roomState.roomCode, skin, "code").apply {
            setAlignment(Align.center)
        }
        copyCodeButton = TextButton(uiText("Copiar Código"), skin, "secondary").apply {
            addListener(object : ChangeListener() {
                override fun changed(event: ChangeEvent?, actor: Actor?) {
                    game.audioManager.playClick()
                    Gdx.app.clipboard.contents = viewState.roomState.roomCode
                    copyCodeButton.setText(uiText("¡Copiado!"))
                    copyCodeButton.clearActions()
                    copyCodeButton.addAction(
                        Actions.sequence(
                            Actions.delay(1.8f),
                            Actions.run { copyCodeButton.setText(uiText("Copiar Código")) }
                        )
                    )
                }
            })
        }
        codeCard.add(codeCaption).growX().row()
        codeCard.add(roomCodeLabel).growX().padTop(4f).padBottom(8f).row()
        codeCard.add(copyCodeButton).width(200f).height(40f).row()
        root.add(codeCard).growX().padBottom(14f).row()

        // Players Card
        val playersCard = Table(skin).apply {
            background = skin.getDrawable("card-bg")
            pad(16f)
        }
        playersHeadingLabel = Label(viewState.playerCountLabel(), skin, "subtitle")
        playersListTable = Table(skin).apply {
            top().left()
        }
        playersCard.add(playersHeadingLabel).left().padBottom(10f).row()
        playersCard.add(playersListTable).growX().row()
        root.add(playersCard).growX().padBottom(14f).row()

        // Configuration Card
        val configCard = Table(skin).apply {
            background = skin.getDrawable("card-bg")
            pad(16f)
        }
        val configHeading = Label(uiText("Configuración de Partida"), skin, "subtitle")
        configCard.add(configHeading).left().padBottom(10f).row()

        // Host editable controls
        hostConfigContainer = Table(skin)
        val deckLabels = GdxArray<String>().apply {
            LobbyViewState.DECK_OPTIONS.forEach { add(it.label) }
        }
        deckSelectBox = SelectBox<String>(skin).apply {
            items = deckLabels
            addListener(object : ChangeListener() {
                override fun changed(event: ChangeEvent?, actor: Actor?) {
                    if (isSyncingUi || !viewState.isLocalPlayerHost()) return
                    val selectedDeckId = LobbyViewState.deckIdForLabel(selected) ?: return
                    if (selectedDeckId != viewState.roomState.deckId) {
                        game.audioManager.playClick()
                        clearError()
                        game.socketClient.updateConfig(
                            roomCode = viewState.roomState.roomCode,
                            deckId = selectedDeckId,
                            intervalSeconds = viewState.roomState.intervalSeconds
                        )
                    }
                }
            })
        }

        val intervalRow = Table(skin)
        LobbyViewState.INTERVAL_OPTIONS.forEach { seconds ->
            val btn = TextButton("${seconds}s", skin, "chip").apply {
                addListener(object : ChangeListener() {
                    override fun changed(event: ChangeEvent?, actor: Actor?) {
                        if (isSyncingUi || !viewState.isLocalPlayerHost()) return
                        if (seconds != viewState.roomState.intervalSeconds) {
                            game.audioManager.playClick()
                            clearError()
                            game.socketClient.updateConfig(
                                roomCode = viewState.roomState.roomCode,
                                deckId = viewState.roomState.deckId,
                                intervalSeconds = seconds
                            )
                        }
                    }
                })
            }
            intervalButtons[seconds] = btn
            intervalRow.add(btn).expandX().fillX().height(44f).padRight(8f)
        }

        hostConfigContainer.add(Label(uiText("Temática"), skin, "muted")).left().padBottom(6f).row()
        hostConfigContainer.add(deckSelectBox).growX().height(48f).padBottom(12f).row()
        hostConfigContainer.add(Label("Ritmo de canto", skin, "muted")).left().padBottom(6f).row()
        hostConfigContainer.add(intervalRow).growX().row()

        // Guest read-only controls
        guestConfigContainer = Table(skin)
        guestDeckValueLabel = Label("", skin, "default")
        guestIntervalValueLabel = Label("", skin, "default")
        guestConfigContainer.add(Label(uiText("Temática:"), skin, "muted")).left().padRight(8f)
        guestConfigContainer.add(guestDeckValueLabel).left().expandX().row()
        guestConfigContainer.add(Label("Ritmo de canto:", skin, "muted")).left().padTop(8f).padRight(8f)
        guestConfigContainer.add(guestIntervalValueLabel).left().padTop(8f).expandX().row()

        configCard.add(hostConfigContainer).growX().row()
        configCard.add(guestConfigContainer).growX().row()
        root.add(configCard).growX().padBottom(14f).row()

        // Error feedback
        errorLabel = Label("", skin, "error").apply {
            wrap = true
            setAlignment(Align.center)
        }
        root.add(errorLabel).growX().padBottom(10f).row()

        // Action Buttons
        startGameButton = TextButton("Iniciar Partida", skin, "primary").apply {
            addListener(object : ChangeListener() {
                override fun changed(event: ChangeEvent?, actor: Actor?) {
                    if (!viewState.canStartGame()) return
                    game.audioManager.playClick()
                    clearError()
                    game.socketClient.startGame(viewState.roomState.roomCode)
                }
            })
        }
        leaveButton = TextButton("Salir", skin, "danger").apply {
            addListener(object : ChangeListener() {
                override fun changed(event: ChangeEvent?, actor: Actor?) {
                    game.audioManager.playClick()
                    handleLeaveLobby()
                }
            })
        }

        root.add(startGameButton).growX().height(56f).padBottom(10f).row()
        root.add(leaveButton).growX().height(46f).row()

        stage.addActor(root)

        // Animated Countdown Overlay (Container with isTransform = true for smooth Scene2D scaleTo)
        countdownOverlay = Table(skin).apply {
            setFillParent(true)
            background = skin.getDrawable("overlay-bg")
            isVisible = false
        }
        val countdownCard = Table(skin).apply {
            background = skin.getDrawable("banner-bg")
            pad(28f, 32f, 28f, 32f)
        }
        countdownLabel = Label("", skin, "code").apply {
            setAlignment(Align.center)
        }
        countdownContainer = Container(countdownLabel).apply {
            isTransform = true
            setOrigin(Align.center)
        }
        countdownCard.add(countdownContainer).minWidth(340f).minHeight(64f)
        countdownOverlay.add(countdownCard).pad(24f)
        stage.addActor(countdownOverlay)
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

    private fun renderState() {
        isSyncingUi = true
        try {
            val state = viewState.roomState
            roomCodeLabel.setText(state.roomCode)
            playersHeadingLabel.setText(viewState.playerCountLabel())

            playersListTable.clearChildren()
            val localPlayer = viewState.localPlayer()
            for (player in state.players) {
                val row = Table(skin).apply {
                    background = skin.getDrawable("panel-bg")
                    pad(10f, 14f, 10f, 14f)
                }
                val isLocal = localPlayer?.playerId == player.playerId
                val displayName = uiText(if (isLocal) "${player.name} (Tú)" else player.name)
                row.add(Label(displayName, skin, "default")).left().expandX()
                if (player.isHost) {
                    row.add(Label(uiText("[Anfitrión]"), skin, "host-badge")).right()
                }
                playersListTable.add(row).growX().padBottom(8f).row()
            }

            val isHost = viewState.isLocalPlayerHost()
            hostConfigContainer.isVisible = isHost
            guestConfigContainer.isVisible = !isHost

            if (isHost) {
                deckSelectBox.isDisabled = isCountdownRunning
                deckSelectBox.selected = viewState.deckLabel()
                intervalButtons.forEach { (seconds, button) ->
                    button.isDisabled = isCountdownRunning
                    val styleName = if (seconds == state.intervalSeconds) "chip-selected" else "chip"
                    button.style = skin.get(styleName, TextButton.TextButtonStyle::class.java)
                }
            } else {
                guestDeckValueLabel.setText(uiText(viewState.deckLabel()))
                guestIntervalValueLabel.setText("${state.intervalSeconds} segundos")
            }

            startGameButton.isVisible = isHost
            if (isHost) {
                val canStart = viewState.canStartGame() && !isCountdownRunning
                startGameButton.isDisabled = !canStart
                startGameButton.setText(
                    uiText(if (viewState.canStartGame()) "Iniciar Partida" else "Esperando jugadores (mín. 2)")
                )
            }

            if (state.status == "WAITING_FOR_PLAYERS") {
                cancelCountdownOverlay()
            }
        } finally {
            isSyncingUi = false
        }
    }

    private fun setLobbyControlsDisabledDuringCountdown() {
        deckSelectBox.isDisabled = true
        intervalButtons.values.forEach { it.isDisabled = true }
        startGameButton.isDisabled = true
    }

    private fun cancelCountdownOverlay() {
        countdownOverlay.clearActions()
        countdownContainer.clearActions()
        countdownContainer.setScale(1f)
        countdownOverlay.isVisible = false
        isCountdownRunning = false
        countdownCompleted = false
        pendingBoard = null
    }

    private fun handleLeaveLobby() {
        game.socketClient.disconnect()
        game.navigateTo(HomeScreen(game, initialPlayerName = viewState.localPlayerName))
        game.socketClient.connect()
    }

    override fun onRoomStateUpdated(state: RoomStateDto) {
        viewState = viewState.withUpdatedRoomState(state)
        if (state.status == "WAITING_FOR_PLAYERS") {
            cancelCountdownOverlay()
        }
        renderState()
    }

    override fun onGameCountdown(countdown: GameCountdownDto) {
        val startSeconds = countdown.secondsRemaining.coerceAtLeast(1)
        countdownOverlay.clearActions()
        countdownContainer.clearActions()
        countdownContainer.setScale(1f)
        isCountdownRunning = true
        countdownCompleted = false
        setLobbyControlsDisabledDuringCountdown()
        countdownOverlay.isVisible = true

        val sequence = SequenceAction()
        for (sec in startSeconds downTo 1) {
            sequence.addAction(Actions.run {
                countdownLabel.setText(uiText("Iniciando en $sec..."))
                countdownContainer.pack()
                countdownContainer.setOrigin(Align.center)
                game.audioManager.playClick()
            })
            sequence.addAction(Actions.scaleTo(1.22f, 1.22f, 0.12f, Interpolation.swingOut))
            sequence.addAction(Actions.scaleTo(1.0f, 1.0f, 0.18f))
            sequence.addAction(Actions.delay(0.70f))
        }
        sequence.addAction(Actions.run {
            countdownLabel.setText(uiText("¡A jugar!"))
            countdownContainer.pack()
            countdownContainer.setOrigin(Align.center)
            game.audioManager.playClick()
        })
        sequence.addAction(Actions.scaleTo(1.22f, 1.22f, 0.12f, Interpolation.swingOut))
        sequence.addAction(Actions.scaleTo(1.0f, 1.0f, 0.18f))
        sequence.addAction(Actions.run {
            isCountdownRunning = false
            countdownCompleted = true
            pendingBoard?.let { board ->
                navigateToGameScreen(board)
            }
        })

        countdownContainer.addAction(sequence)
    }

    override fun onBoardAssigned(board: BoardAssignedDto) {
        pendingBoard = board
        when {
            countdownCompleted -> navigateToGameScreen(board)
            isCountdownRunning -> Unit // Wait for 3 -> 2 -> 1 -> ¡A jugar! sequence to finish
            else -> {
                // BOARD_ASSIGNED can arrive milliseconds before GAME_COUNTDOWN; brief guard before fallback
                countdownOverlay.clearActions()
                countdownOverlay.addAction(
                    Actions.sequence(
                        Actions.delay(0.25f),
                        Actions.run {
                            if (!isCountdownRunning) {
                                pendingBoard?.let { navigateToGameScreen(it) }
                            }
                        }
                    )
                )
            }
        }
    }

    override fun onCardCalled(card: CardCalledDto) {
        val board = pendingBoard ?: return
        val gameScreen = navigateToGameScreen(board)
        gameScreen.onCardCalled(card)
    }

    private fun navigateToGameScreen(board: BoardAssignedDto): GameScreen {
        val resolvedLocalId = viewState.localPlayer()?.playerId ?: viewState.localPlayerId
        val gameScreen = GameScreen(
            game = game,
            initialRoomState = viewState.roomState,
            localPlayerId = resolvedLocalId,
            localPlayerName = viewState.localPlayerName,
            boardAssigned = board
        )
        cancelCountdownOverlay()
        game.navigateTo(gameScreen)
        return gameScreen
    }

    override fun onError(error: ErrorDto) {
        errorLabel.setText(uiText(error.message.ifBlank { "Error: ${error.code}" }))
    }

    override fun onDisconnected(reason: String) {
        cancelCountdownOverlay()
        game.navigateTo(HomeScreen(game, initialPlayerName = viewState.localPlayerName))
    }

    override fun hide() {
        cancelCountdownOverlay()
    }

    override fun dispose() {
        cancelCountdownOverlay()
        super.dispose()
    }

    private fun clearError() {
        errorLabel.setText("")
    }
}
