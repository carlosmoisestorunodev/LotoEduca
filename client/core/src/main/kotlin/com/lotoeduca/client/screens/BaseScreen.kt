package com.lotoeduca.client.screens

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Screen
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.ui.Skin
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.lotoeduca.client.LotoEducaGame
import com.lotoeduca.client.model.BoardAssignedDto
import com.lotoeduca.client.model.CardCalledDto
import com.lotoeduca.client.model.CellMarkedDto
import com.lotoeduca.client.model.ErrorDto
import com.lotoeduca.client.model.GameCountdownDto
import com.lotoeduca.client.model.GameOverDto
import com.lotoeduca.client.model.RoomStateDto
import com.lotoeduca.client.network.GameEventListener
import com.lotoeduca.client.ui.UiSkinFactory
import com.lotoeduca.client.ui.UiTextSanitizer

abstract class BaseScreen(
    protected val game: LotoEducaGame
) : Screen, GameEventListener {

    protected val skin: Skin = game.uiSkin
    protected val stage: Stage = Stage(ExtendViewport(VIRTUAL_WIDTH, VIRTUAL_HEIGHT))

    protected fun uiText(raw: String): String =
        UiTextSanitizer.sanitize(raw, game.supportsExtendedGlyphs)

    override fun show() {
        Gdx.input.inputProcessor = stage
    }

    override fun render(delta: Float) {
        val bg = UiSkinFactory.COLOR_BACKGROUND
        Gdx.gl.glClearColor(bg.r, bg.g, bg.b, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        stage.act(delta)
        stage.draw()
    }

    override fun resize(width: Int, height: Int) {
        stage.viewport.update(width, height, true)
    }

    override fun pause() = Unit

    override fun resume() = Unit

    override fun hide() = Unit

    override fun dispose() {
        stage.dispose()
    }

    // Default empty GameEventListener implementations so subclasses override only what they need
    override fun onConnected() = Unit
    override fun onDisconnected(reason: String) = Unit
    override fun onRoomStateUpdated(state: RoomStateDto) = Unit
    override fun onGameCountdown(countdown: GameCountdownDto) = Unit
    override fun onBoardAssigned(board: BoardAssignedDto) = Unit
    override fun onCardCalled(card: CardCalledDto) = Unit
    override fun onCellMarked(cell: CellMarkedDto) = Unit
    override fun onGameOver(result: GameOverDto) = Unit
    override fun onError(error: ErrorDto) = Unit

    companion object {
        const val VIRTUAL_WIDTH = 540f
        const val VIRTUAL_HEIGHT = 960f
    }
}
