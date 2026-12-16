package com.lotoeduca.client.android

import android.os.Bundle
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import com.lotoeduca.client.LotoEducaGame
import com.lotoeduca.client.R

/** Launches the Android application. */
class AndroidLauncher : AndroidApplication() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val wsUrlOverride = getString(R.string.lotoeduca_ws_url).takeIf { it.isNotBlank() }
        initialize(
            LotoEducaGame(
                cardAnnouncer = AndroidTtsAnnouncer(this),
                serverUrlOverride = wsUrlOverride
            ),
            AndroidApplicationConfiguration().apply {
                useImmersiveMode = true
            }
        )
    }
}
