package com.lotoeduca.client.network

fun interface UiThreadDispatcher {
    fun dispatch(action: Runnable)
}
