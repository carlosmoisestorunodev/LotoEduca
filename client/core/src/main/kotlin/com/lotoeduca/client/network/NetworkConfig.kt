package com.lotoeduca.client.network

import com.badlogic.gdx.Application
import com.badlogic.gdx.Gdx

object NetworkConfig {

    const val WS_URL_ENV_KEY = "LOTOEDUCA_WS_URL"
    const val DEFAULT_ANDROID_WS_URL = "ws://10.0.2.2:8080/ws"
    const val DEFAULT_DESKTOP_WS_URL = "ws://localhost:8080/ws"

    fun resolveWsUrl(
        overrideUrl: String? = null,
        applicationType: Application.ApplicationType? = Gdx.app?.type
    ): String {
        if (!overrideUrl.isNullOrBlank()) {
            return overrideUrl.trim()
        }
        val sysProp = System.getProperty(WS_URL_ENV_KEY)
        if (!sysProp.isNullOrBlank()) {
            return sysProp.trim()
        }
        val envVar = System.getenv(WS_URL_ENV_KEY)
        if (!envVar.isNullOrBlank()) {
            return envVar.trim()
        }
        return when (applicationType) {
            Application.ApplicationType.Android -> DEFAULT_ANDROID_WS_URL
            else -> DEFAULT_DESKTOP_WS_URL
        }
    }
}
