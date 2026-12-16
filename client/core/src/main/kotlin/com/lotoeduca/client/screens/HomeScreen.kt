package com.lotoeduca.client.screens

import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.actions.Actions
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.ui.TextField
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener
import com.badlogic.gdx.utils.Align
import com.lotoeduca.client.LotoEducaGame
import com.lotoeduca.client.model.ErrorDto
import com.lotoeduca.client.model.RoomStateDto
import com.lotoeduca.client.ui.state.HomeInputValidator
import com.lotoeduca.client.ui.state.ValidationResult
import java.util.Locale

class HomeScreen(
    game: LotoEducaGame,
    initialPlayerName: String = "",
    private val statusBanner: String? = null,
    private val prefillRoomCode: String? = null
) : BaseScreen(game) {

    private lateinit var connectionLabel: Label
    private lateinit var retryButton: TextButton
    private lateinit var nameField: TextField
    private lateinit var roomCodeField: TextField
    private lateinit var createRoomButton: TextButton
    private lateinit var joinRoomButton: TextButton
    private lateinit var errorLabel: Label

    private var pendingPlayerName: String = initialPlayerName.trim()

    init {
        buildUi(initialPlayerName)
        syncConnectionUi(connected = game.socketClient.isConnected, disconnectedMessage = null)
    }

    private fun buildUi(initialPlayerName: String) {
        val root = Table(skin).apply {
            setFillParent(true)
            pad(28f)
            top()
        }

        // Header
        val titleLabel = Label("LotoEduca", skin, "title").apply {
            setAlignment(Align.center)
        }
        val subtitleLabel = Label("Lotería Educativa Multijugador", skin, "muted").apply {
            setAlignment(Align.center)
        }

        connectionLabel = Label("Conectando...", skin, "muted").apply {
            setAlignment(Align.center)
        }
        retryButton = TextButton("Reintentar", skin, "chip").apply {
            isVisible = false
            addListener(object : ChangeListener() {
                override fun changed(event: ChangeEvent?, actor: Actor?) {
                    clearError()
                    syncConnectionUi(connected = false, disconnectedMessage = null)
                    game.socketClient.connect()
                }
            })
        }

        val statusRow = Table(skin).apply {
            add(connectionLabel).padRight(10f)
            add(retryButton).height(34f)
        }

        root.add(titleLabel).growX().padTop(16f).row()
        root.add(subtitleLabel).growX().padTop(4f).row()
        root.add(statusRow).padTop(12f).padBottom(18f).row()

        if (!statusBanner.isNullOrBlank()) {
            val bannerCard = Table(skin).apply {
                background = skin.getDrawable("banner-bg")
                pad(12f, 14f, 12f, 14f)
            }
            val bannerLabel = Label(statusBanner, skin, "host-badge").apply {
                wrap = true
                setAlignment(Align.center)
            }
            bannerCard.add(bannerLabel).growX()
            root.add(bannerCard).growX().padBottom(16f).row()
        }

        // Player Name Card
        val nameCard = Table(skin).apply {
            background = skin.getDrawable("card-bg")
            pad(18f)
        }
        val nameHeading = Label("Tu Nombre", skin, "subtitle")
        nameField = TextField(initialPlayerName, skin).apply {
            messageText = "Ej. Carlos"
            maxLength = HomeInputValidator.MAX_NAME_LENGTH
        }
        nameCard.add(nameHeading).left().padBottom(10f).row()
        nameCard.add(nameField).growX().height(50f).row()
        root.add(nameCard).growX().padBottom(18f).row()

        // Create Room Card
        val createCard = Table(skin).apply {
            background = skin.getDrawable("card-bg")
            pad(18f)
        }
        val createHeading = Label("Crear Sala", skin, "subtitle")
        val createDesc = Label("Inicia una partida como anfitrión (2 a 4 jugadores).", skin, "muted").apply {
            wrap = true
        }
        createRoomButton = TextButton("Crear Sala", skin, "primary").apply {
            addListener(object : ChangeListener() {
                override fun changed(event: ChangeEvent?, actor: Actor?) {
                    handleCreateRoom()
                }
            })
        }
        createCard.add(createHeading).left().padBottom(6f).row()
        createCard.add(createDesc).growX().left().padBottom(14f).row()
        createCard.add(createRoomButton).growX().height(54f).row()
        root.add(createCard).growX().padBottom(18f).row()

        // Join Room Card
        val joinCard = Table(skin).apply {
            background = skin.getDrawable("card-bg")
            pad(18f)
        }
        val joinHeading = Label("Unirse con Código", skin, "subtitle")
        val initialCode = prefillRoomCode?.trim()?.uppercase(Locale.ROOT).orEmpty()
        roomCodeField = TextField(initialCode, skin).apply {
            messageText = "Código de 6 caracteres"
            maxLength = HomeInputValidator.ROOM_CODE_LENGTH
            setTextFieldListener { textField, _ ->
                val upper = textField.text.uppercase(Locale.ROOT)
                if (upper != textField.text) {
                    val cursor = textField.cursorPosition
                    textField.text = upper
                    textField.cursorPosition = cursor.coerceAtMost(upper.length)
                }
            }
        }
        joinRoomButton = TextButton("Unirse", skin, "secondary").apply {
            addListener(object : ChangeListener() {
                override fun changed(event: ChangeEvent?, actor: Actor?) {
                    handleJoinRoom()
                }
            })
        }
        joinCard.add(joinHeading).left().padBottom(10f).row()
        joinCard.add(roomCodeField).growX().height(50f).padBottom(12f).row()
        joinCard.add(joinRoomButton).growX().height(54f).row()
        root.add(joinCard).growX().padBottom(16f).row()

        // Error label
        errorLabel = Label("", skin, "error").apply {
            wrap = true
            setAlignment(Align.center)
        }
        root.add(errorLabel).growX().padTop(6f).row()

        stage.addActor(root)
    }

    private fun handleCreateRoom() {
        clearError()
        if (!game.socketClient.isConnected) {
            showError("Aún no hay conexión con el servidor.")
            return
        }
        when (val nameResult = HomeInputValidator.validatePlayerName(nameField.text)) {
            is ValidationResult.Invalid -> showError(nameResult.message)
            is ValidationResult.Valid -> {
                pendingPlayerName = nameResult.value
                game.socketClient.createRoom(
                    playerName = nameResult.value,
                    deckId = DEFAULT_DECK_ID,
                    intervalSeconds = DEFAULT_INTERVAL_SECONDS
                )
            }
        }
    }

    private fun handleJoinRoom() {
        clearError()
        if (!game.socketClient.isConnected) {
            showError("Aún no hay conexión con el servidor.")
            return
        }
        val nameResult = HomeInputValidator.validatePlayerName(nameField.text)
        if (nameResult is ValidationResult.Invalid) {
            showError(nameResult.message)
            return
        }
        val codeResult = HomeInputValidator.validateAndNormalizeRoomCode(roomCodeField.text)
        if (codeResult is ValidationResult.Invalid) {
            showError(codeResult.message)
            return
        }

        val validName = (nameResult as ValidationResult.Valid).value
        val validCode = (codeResult as ValidationResult.Valid).value
        pendingPlayerName = validName

        game.socketClient.subscribeToRoom(validCode)
        game.socketClient.joinRoom(validCode, validName)
    }

    override fun onConnected() {
        syncConnectionUi(connected = true, disconnectedMessage = null)
    }

    override fun onDisconnected(reason: String) {
        syncConnectionUi(connected = false, disconnectedMessage = "Desconectado")
    }

    override fun onRoomStateUpdated(state: RoomStateDto) {
        if (state.roomCode.isBlank()) return
        val localName = pendingPlayerName.ifBlank { nameField.text.trim() }
        val localPlayerId = state.players
            .lastOrNull { it.name.trim().equals(localName, ignoreCase = true) }
            ?.playerId

        game.navigateTo(
            LobbyScreen(
                game = game,
                initialRoomState = state,
                localPlayerName = localName,
                localPlayerId = localPlayerId
            )
        )
    }

    override fun onError(error: ErrorDto) {
        val message = when (error.code) {
            "ROOM_NOT_FOUND" -> "No se encontró ninguna sala con ese código."
            "ROOM_FULL" -> "La sala está llena (máximo 4 jugadores)."
            "GAME_IN_PROGRESS" -> error.message.ifBlank {
                "La partida está en curso. Espera a que termine para unirte nuevamente."
            }
            else -> error.message.ifBlank { "Error: ${error.code}" }
        }
        showError(message)
    }

    private fun syncConnectionUi(connected: Boolean, disconnectedMessage: String?) {
        connectionLabel.clearActions()
        if (connected) {
            connectionLabel.setText("Conectado")
            connectionLabel.style = skin.get("success", Label.LabelStyle::class.java)
            retryButton.isVisible = false
            createRoomButton.isDisabled = false
            joinRoomButton.isDisabled = false
        } else if (disconnectedMessage != null) {
            connectionLabel.setText(disconnectedMessage)
            connectionLabel.style = skin.get("error", Label.LabelStyle::class.java)
            retryButton.isVisible = true
            createRoomButton.isDisabled = true
            joinRoomButton.isDisabled = true
        } else {
            connectionLabel.setText("Conectando...")
            connectionLabel.style = skin.get("muted", Label.LabelStyle::class.java)
            retryButton.isVisible = false
            createRoomButton.isDisabled = true
            joinRoomButton.isDisabled = true
            // Progressive message if server is waking up from Cloud Run cold start (min-instances=0)
            connectionLabel.addAction(
                Actions.sequence(
                    Actions.delay(COLD_START_HINT_DELAY_SECONDS),
                    Actions.run {
                        if (!game.socketClient.isConnected && !retryButton.isVisible) {
                            connectionLabel.setText(uiText("Despertando servidor (puede tardar ~5s)..."))
                            connectionLabel.style = skin.get("host-badge", Label.LabelStyle::class.java)
                        }
                    }
                )
            )
        }
    }

    private fun showError(message: String) {
        errorLabel.setText(message)
    }

    private fun clearError() {
        errorLabel.setText("")
    }

    companion object {
        private const val DEFAULT_DECK_ID = "math-multiplication"
        private const val DEFAULT_INTERVAL_SECONDS = 5
        private const val COLD_START_HINT_DELAY_SECONDS = 1.5f
    }
}
