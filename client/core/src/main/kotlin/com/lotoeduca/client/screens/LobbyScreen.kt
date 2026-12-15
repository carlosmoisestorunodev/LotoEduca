package com.lotoeduca.client.screens

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.actions.Actions
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Array as GdxArray
import com.lotoeduca.client.LotoEducaGame
import com.lotoeduca.client.model.BoardAssignedDto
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
    private lateinit var countdownLabel: Label

    init {
        buildUi()
        renderState()
    }

    private fun buildUi() {
        val root = Table(skin).apply {
            setFillParent(true)
            pad(24f)
            top()
        }

        // Room Code Card
        val codeCard = Table(skin).apply {
            background = skin.getDrawable("card-bg")
            pad(18f)
        }
        val codeCaption = Label("CÓDIGO DE SALA", skin, "muted").apply {
            setAlignment(Align.center)
        }
        roomCodeLabel = Label(viewState.roomState.roomCode, skin, "code").apply {
            setAlignment(Align.center)
        }
        copyCodeButton = TextButton("Copiar Código", skin, "chip").apply {
            addListener(object : ChangeListener() {
                override fun changed(event: ChangeEvent?, actor: Actor?) {
                    Gdx.app.clipboard.contents = viewState.roomState.roomCode
                    copyCodeButton.setText("¡Copiado!")
                    copyCodeButton.clearActions()
                    copyCodeButton.addAction(
                        Actions.sequence(
                            Actions.delay(1.8f),
                            Actions.run { copyCodeButton.setText("Copiar Código") }
                        )
                    )
                }
            })
        }
        codeCard.add(codeCaption).growX().row()
        codeCard.add(roomCodeLabel).growX().padTop(6f).padBottom(10f).row()
        codeCard.add(copyCodeButton).width(200f).height(40f).row()
        root.add(codeCard).growX().padBottom(16f).row()

        // Players Card
        val playersCard = Table(skin).apply {
            background = skin.getDrawable("card-bg")
            pad(18f)
        }
        playersHeadingLabel = Label(viewState.playerCountLabel(), skin, "subtitle")
        playersListTable = Table(skin).apply {
            top().left()
        }
        playersCard.add(playersHeadingLabel).left().padBottom(10f).row()
        playersCard.add(playersListTable).growX().row()
        root.add(playersCard).growX().padBottom(16f).row()

        // Configuration Card
        val configCard = Table(skin).apply {
            background = skin.getDrawable("card-bg")
            pad(18f)
        }
        val configHeading = Label("Configuración de Partida", skin, "subtitle")
        configCard.add(configHeading).left().padBottom(12f).row()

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

        hostConfigContainer.add(Label("Temática", skin, "muted")).left().padBottom(6f).row()
        hostConfigContainer.add(deckSelectBox).growX().height(48f).padBottom(14f).row()
        hostConfigContainer.add(Label("Ritmo de canto", skin, "muted")).left().padBottom(6f).row()
        hostConfigContainer.add(intervalRow).growX().row()

        // Guest read-only controls
        guestConfigContainer = Table(skin)
        guestDeckValueLabel = Label("", skin, "default")
        guestIntervalValueLabel = Label("", skin, "default")
        guestConfigContainer.add(Label("Temática:", skin, "muted")).left().padRight(8f)
        guestConfigContainer.add(guestDeckValueLabel).left().expandX().row()
        guestConfigContainer.add(Label("Ritmo de canto:", skin, "muted")).left().padTop(8f).padRight(8f)
        guestConfigContainer.add(guestIntervalValueLabel).left().padTop(8f).expandX().row()

        configCard.add(hostConfigContainer).growX().row()
        configCard.add(guestConfigContainer).growX().row()
        root.add(configCard).growX().padBottom(16f).row()

        // Error feedback
        errorLabel = Label("", skin, "error").apply {
            wrap = true
            setAlignment(Align.center)
        }
        root.add(errorLabel).growX().padBottom(12f).row()

        // Action Buttons
        startGameButton = TextButton("Iniciar Partida", skin, "secondary").apply {
            addListener(object : ChangeListener() {
                override fun changed(event: ChangeEvent?, actor: Actor?) {
                    if (!viewState.canStartGame()) return
                    clearError()
                    game.socketClient.startGame(viewState.roomState.roomCode)
                }
            })
        }
        leaveButton = TextButton("Salir", skin, "danger").apply {
            addListener(object : ChangeListener() {
                override fun changed(event: ChangeEvent?, actor: Actor?) {
                    handleLeaveLobby()
                }
            })
        }

        root.add(startGameButton).growX().height(56f).padBottom(12f).row()
        root.add(leaveButton).growX().height(48f).row()

        stage.addActor(root)

        // Countdown Overlay (ready for LOT-11 GameScreen transition)
        countdownOverlay = Table(skin).apply {
            setFillParent(true)
            background = skin.getDrawable("overlay-bg")
            isVisible = false
        }
        countdownLabel = Label("", skin, "title").apply {
            setAlignment(Align.center)
        }
        countdownOverlay.add(countdownLabel).growX().pad(24f)
        stage.addActor(countdownOverlay)
    }

    private fun renderState() {
        isSyncingUi = true
        try {
            val state = viewState.roomState
            roomCodeLabel.setText(state.roomCode)
            playersHeadingLabel.setText(viewState.playerCountLabel())

            // Rebuild player rows
            playersListTable.clearChildren()
            val localPlayer = viewState.localPlayer()
            for (player in state.players) {
                val row = Table(skin).apply {
                    background = skin.getDrawable("panel-bg")
                    pad(10f, 14f, 10f, 14f)
                }
                val isLocal = localPlayer?.playerId == player.playerId
                val displayName = if (isLocal) "${player.name} (Tú)" else player.name
                row.add(Label(displayName, skin, "default")).left().expandX()
                if (player.isHost) {
                    row.add(Label("[Anfitrión]", skin, "host-badge")).right()
                }
                playersListTable.add(row).growX().padBottom(8f).row()
            }

            val isHost = viewState.isLocalPlayerHost()
            hostConfigContainer.isVisible = isHost
            guestConfigContainer.isVisible = !isHost

            if (isHost) {
                deckSelectBox.selected = viewState.deckLabel()
                intervalButtons.forEach { (seconds, button) ->
                    val styleName = if (seconds == state.intervalSeconds) "chip-selected" else "chip"
                    button.style = skin.get(styleName, TextButton.TextButtonStyle::class.java)
                }
            } else {
                guestDeckValueLabel.setText(viewState.deckLabel())
                guestIntervalValueLabel.setText("${state.intervalSeconds} segundos")
            }

            // Start button: visible only for host, enabled only when >= 2 players
            startGameButton.isVisible = isHost
            if (isHost) {
                val canStart = viewState.canStartGame()
                startGameButton.isDisabled = !canStart
                startGameButton.setText(
                    if (canStart) "Iniciar Partida" else "Esperando jugadores (mín. 2)"
                )
            }

            if (state.status == "WAITING_FOR_PLAYERS") {
                countdownOverlay.isVisible = false
            }
        } finally {
            isSyncingUi = false
        }
    }

    private fun handleLeaveLobby() {
        game.socketClient.disconnect()
        game.navigateTo(HomeScreen(game, initialPlayerName = viewState.localPlayerName))
        game.socketClient.connect()
    }

    override fun onRoomStateUpdated(state: RoomStateDto) {
        viewState = viewState.withUpdatedRoomState(state)
        renderState()
    }

    override fun onGameCountdown(countdown: GameCountdownDto) {
        countdownLabel.setText("Iniciando en ${countdown.secondsRemaining}...")
        countdownOverlay.isVisible = true
    }

    override fun onBoardAssigned(board: BoardAssignedDto) {
        val resolvedLocalId = viewState.localPlayer()?.playerId ?: viewState.localPlayerId
        game.navigateTo(
            GameScreen(
                game = game,
                initialRoomState = viewState.roomState,
                localPlayerId = resolvedLocalId,
                localPlayerName = viewState.localPlayerName,
                boardAssigned = board
            )
        )
    }

    override fun onError(error: ErrorDto) {
        errorLabel.setText(error.message.ifBlank { "Error: ${error.code}" })
    }

    override fun onDisconnected(reason: String) {
        game.navigateTo(HomeScreen(game, initialPlayerName = viewState.localPlayerName))
    }

    private fun clearError() {
        errorLabel.setText("")
    }
}
