package com.lotoeduca.client

import com.badlogic.gdx.Game
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.scenes.scene2d.ui.Skin
import com.lotoeduca.client.network.LotoEducaSocketClient
import com.lotoeduca.client.network.NetworkConfig
import com.lotoeduca.client.network.UiThreadDispatcher
import com.lotoeduca.client.screens.BaseScreen
import com.lotoeduca.client.screens.HomeScreen
import com.lotoeduca.client.ui.UiSkinFactory

/** [com.badlogic.gdx.ApplicationListener] implementation shared by all platforms. */
class LotoEducaGame(
    private val serverUrlOverride: String? = null
) : Game() {

    private lateinit var skinFactory: UiSkinFactory

    val uiSkin: Skin
        get() = skinFactory.skin

    val supportsExtendedGlyphs: Boolean
        get() = skinFactory.supportsExtendedGlyphs

    lateinit var socketClient: LotoEducaSocketClient
        private set

    override fun create() {
        skinFactory = UiSkinFactory()
        val wsUrl = NetworkConfig.resolveWsUrl(overrideUrl = serverUrlOverride)
        socketClient = LotoEducaSocketClient(
            serverUrl = wsUrl,
            uiDispatcher = UiThreadDispatcher { action -> Gdx.app.postRunnable(action) }
        )

        navigateTo(HomeScreen(this))
        socketClient.connect()
    }

    fun navigateTo(newScreen: BaseScreen) {
        val previousScreen = screen
        socketClient.listener = newScreen
        setScreen(newScreen)
        previousScreen?.dispose()
    }

    override fun dispose() {
        screen?.dispose()
        screen = null
        if (::socketClient.isInitialized) {
            socketClient.shutdown()
        }
        if (::skinFactory.isInitialized) {
            skinFactory.dispose()
        }
    }
}
