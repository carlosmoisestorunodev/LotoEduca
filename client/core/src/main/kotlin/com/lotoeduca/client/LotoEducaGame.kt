package com.lotoeduca.client

import com.badlogic.gdx.Game
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.scenes.scene2d.ui.Skin
import com.lotoeduca.client.audio.AudioManager
import com.lotoeduca.client.audio.CardAnnouncer
import com.lotoeduca.client.audio.NoOpCardAnnouncer
import com.lotoeduca.client.network.LotoEducaSocketClient
import com.lotoeduca.client.network.NetworkConfig
import com.lotoeduca.client.network.UiThreadDispatcher
import com.lotoeduca.client.screens.BaseScreen
import com.lotoeduca.client.screens.HomeScreen
import com.lotoeduca.client.ui.UiSkinFactory

/** [com.badlogic.gdx.ApplicationListener] implementation shared by all platforms. */
class LotoEducaGame(
    val cardAnnouncer: CardAnnouncer = NoOpCardAnnouncer(),
    private val serverUrlOverride: String? = null
) : Game() {

    private lateinit var skinFactory: UiSkinFactory

    val uiSkin: Skin
        get() = skinFactory.skin

    val supportsExtendedGlyphs: Boolean
        get() = skinFactory.supportsExtendedGlyphs

    lateinit var audioManager: AudioManager
        private set

    lateinit var socketClient: LotoEducaSocketClient
        private set

    override fun create() {
        skinFactory = UiSkinFactory()
        audioManager = AudioManager()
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
        cardAnnouncer.stop()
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
        if (::audioManager.isInitialized) {
            audioManager.dispose()
        }
        cardAnnouncer.dispose()
        if (::skinFactory.isInitialized) {
            skinFactory.dispose()
        }
    }
}
