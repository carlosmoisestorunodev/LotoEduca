package com.lotoeduca.client

import com.badlogic.gdx.Game
import com.badlogic.gdx.Gdx
import com.lotoeduca.client.network.LotoEducaSocketClient
import com.lotoeduca.client.network.NetworkConfig
import com.lotoeduca.client.network.UiThreadDispatcher

/** [com.badlogic.gdx.ApplicationListener] implementation shared by all platforms. */
class LotoEducaGame(
    private val serverUrlOverride: String? = null
) : Game() {

    lateinit var socketClient: LotoEducaSocketClient
        private set

    override fun create() {
        val wsUrl = NetworkConfig.resolveWsUrl(overrideUrl = serverUrlOverride)
        socketClient = LotoEducaSocketClient(
            serverUrl = wsUrl,
            uiDispatcher = UiThreadDispatcher { action -> Gdx.app.postRunnable(action) }
        )
    }

    override fun dispose() {
        super.dispose()
        if (::socketClient.isInitialized) {
            socketClient.shutdown()
        }
    }
}
