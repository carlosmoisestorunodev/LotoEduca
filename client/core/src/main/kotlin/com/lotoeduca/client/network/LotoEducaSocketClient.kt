package com.lotoeduca.client.network

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.lotoeduca.client.model.BoardAssignedDto
import com.lotoeduca.client.model.CardCalledDto
import com.lotoeduca.client.model.CellMarkedDto
import com.lotoeduca.client.model.ErrorDto
import com.lotoeduca.client.model.GameCountdownDto
import com.lotoeduca.client.model.GameOverDto
import com.lotoeduca.client.model.RoomStateDto
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class LotoEducaSocketClient(
    private val serverUrl: String = NetworkConfig.resolveWsUrl(),
    private val uiDispatcher: UiThreadDispatcher,
    @Volatile var listener: GameEventListener? = null,
    private val okHttpClient: OkHttpClient = defaultOkHttpClient(),
    private val gson: Gson = Gson()
) {

    @Volatile
    private var webSocket: WebSocket? = null

    @Volatile
    var isConnected: Boolean = false
        private set

    @Volatile
    private var subscribedRoomCode: String? = null

    @Volatile
    private var subscribedRoomSubId: String? = null

    internal var testFrameSender: ((String) -> Unit)? = null

    private val subscriptionCounter = AtomicInteger(0)

    fun connect() {
        val request = Request.Builder()
            .url(serverUrl)
            .build()

        webSocket = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send(StompCodec.encode(StompCodec.connect()))
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleIncomingRawMessage(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(NORMAL_CLOSURE_CODE, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                this@LotoEducaSocketClient.webSocket = null
                isConnected = false
                subscribedRoomCode = null
                subscribedRoomSubId = null
                val message = reason.ifBlank { "Conexión cerrada ($code)" }
                uiDispatcher.dispatch { listener?.onDisconnected(message) }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                this@LotoEducaSocketClient.webSocket = null
                isConnected = false
                subscribedRoomCode = null
                subscribedRoomSubId = null
                val message = t.message ?: "Error de conexión WebSocket"
                uiDispatcher.dispatch { listener?.onDisconnected(message) }
            }
        })
    }

    fun disconnect() {
        val currentSocket = webSocket ?: return
        webSocket = null
        isConnected = false
        subscribedRoomCode = null
        subscribedRoomSubId = null
        try {
            currentSocket.send(StompCodec.encode(StompCodec.disconnect()))
        } catch (_: Exception) {
            // Ignore send error while shutting down
        }
        currentSocket.close(NORMAL_CLOSURE_CODE, "Client disconnect")
    }

    fun shutdown() {
        disconnect()
        okHttpClient.dispatcher.executorService.shutdown()
        okHttpClient.connectionPool.evictAll()
    }

    fun subscribeToRoom(roomCode: String) {
        val normalizedCode = roomCode.trim().uppercase(Locale.ROOT)
        if (normalizedCode.isEmpty() || subscribedRoomCode == normalizedCode) {
            return
        }
        val subId = "sub-room-${subscriptionCounter.incrementAndGet()}"
        subscribedRoomCode = normalizedCode
        subscribedRoomSubId = subId
        sendFrame(
            StompCodec.subscribe(
                id = subId,
                destination = "/topic/room/$normalizedCode"
            )
        )
    }

    fun leaveRoom(roomCode: String) {
        val normalizedCode = roomCode.trim().uppercase(Locale.ROOT)
        if (normalizedCode.isEmpty()) return
        sendFrame(StompCodec.send("/app/room/$normalizedCode/leave", "{}"))
        val currentSubId = subscribedRoomSubId
        subscribedRoomCode = null
        subscribedRoomSubId = null
        if (currentSubId != null) {
            sendFrame(StompCodec.unsubscribe(currentSubId))
        }
    }

    fun createRoom(playerName: String, deckId: String, intervalSeconds: Int = 5) {
        val body = gson.toJson(
            mapOf(
                "playerName" to playerName,
                "deckId" to deckId,
                "intervalSeconds" to intervalSeconds
            )
        )
        sendFrame(StompCodec.send("/app/room/create", body))
    }

    fun joinRoom(roomCode: String, playerName: String) {
        val normalizedCode = roomCode.trim().uppercase(Locale.ROOT)
        val body = gson.toJson(mapOf("playerName" to playerName))
        sendFrame(StompCodec.send("/app/room/$normalizedCode/join", body))
    }

    fun updateConfig(roomCode: String, deckId: String? = null, intervalSeconds: Int? = null) {
        val normalizedCode = roomCode.trim().uppercase(Locale.ROOT)
        val payload = LinkedHashMap<String, Any>()
        if (deckId != null) {
            payload["deckId"] = deckId
        }
        if (intervalSeconds != null) {
            payload["intervalSeconds"] = intervalSeconds
        }
        sendFrame(StompCodec.send("/app/room/$normalizedCode/config", gson.toJson(payload)))
    }

    fun startGame(roomCode: String) {
        val normalizedCode = roomCode.trim().uppercase(Locale.ROOT)
        sendFrame(StompCodec.send("/app/room/$normalizedCode/start", "{}"))
    }

    fun markCell(roomCode: String, cellIndex: Int) {
        val normalizedCode = roomCode.trim().uppercase(Locale.ROOT)
        val body = gson.toJson(mapOf("cellIndex" to cellIndex))
        sendFrame(StompCodec.send("/app/room/$normalizedCode/mark", body))
    }

    fun requestRematch(roomCode: String) {
        val normalizedCode = roomCode.trim().uppercase(Locale.ROOT)
        sendFrame(StompCodec.send("/app/room/$normalizedCode/rematch", "{}"))
    }

    internal fun handleIncomingRawMessage(rawMessage: String) {
        val frame = StompCodec.decode(rawMessage) ?: return
        when (frame.command.uppercase(Locale.ROOT)) {
            "CONNECTED" -> {
                isConnected = true
                sendFrame(StompCodec.subscribe("sub-user-room", "/user/queue/room"))
                sendFrame(StompCodec.subscribe("sub-user-board", "/user/queue/board"))
                sendFrame(StompCodec.subscribe("sub-user-errors", "/user/queue/errors"))
                uiDispatcher.dispatch { listener?.onConnected() }
            }

            "MESSAGE" -> dispatchMessageBody(frame.body)

            "ERROR" -> {
                val errorMessage = frame.headers["message"] ?: frame.body.ifBlank { "Error de protocolo STOMP" }
                val errorDto = ErrorDto(code = "STOMP_ERROR", message = errorMessage)
                uiDispatcher.dispatch { listener?.onError(errorDto) }
            }
        }
    }

    private fun dispatchMessageBody(body: String) {
        if (body.isBlank()) return
        try {
            val root = JsonParser.parseString(body).asJsonObject
            val type = root.get("type")?.asString ?: return
            val payload = root.get("payload") ?: return

            when (type) {
                "ROOM_STATE_UPDATED" -> {
                    val dto = gson.fromJson(payload, RoomStateDto::class.java)
                    if (dto.roomCode.isNotBlank()) {
                        subscribeToRoom(dto.roomCode)
                    }
                    uiDispatcher.dispatch { listener?.onRoomStateUpdated(dto) }
                }

                "GAME_COUNTDOWN" -> {
                    val dto = gson.fromJson(payload, GameCountdownDto::class.java)
                    uiDispatcher.dispatch { listener?.onGameCountdown(dto) }
                }

                "BOARD_ASSIGNED" -> {
                    val dto = gson.fromJson(payload, BoardAssignedDto::class.java)
                    uiDispatcher.dispatch { listener?.onBoardAssigned(dto) }
                }

                "CARD_CALLED" -> {
                    val dto = gson.fromJson(payload, CardCalledDto::class.java)
                    uiDispatcher.dispatch { listener?.onCardCalled(dto) }
                }

                "CELL_MARKED" -> {
                    val dto = gson.fromJson(payload, CellMarkedDto::class.java)
                    uiDispatcher.dispatch { listener?.onCellMarked(dto) }
                }

                "GAME_OVER" -> {
                    val dto = gson.fromJson(payload, GameOverDto::class.java)
                    uiDispatcher.dispatch { listener?.onGameOver(dto) }
                }

                "ERROR" -> {
                    val dto = gson.fromJson(payload, ErrorDto::class.java)
                    uiDispatcher.dispatch { listener?.onError(dto) }
                }
            }
        } catch (ex: Exception) {
            val errorDto = ErrorDto(
                code = "CLIENT_PARSE_ERROR",
                message = ex.message ?: "Error al deserializar mensaje del servidor"
            )
            uiDispatcher.dispatch { listener?.onError(errorDto) }
        }
    }

    private fun sendFrame(frame: StompFrame) {
        val encoded = StompCodec.encode(frame)
        val sender = testFrameSender
        if (sender != null) {
            sender.invoke(encoded)
        } else {
            webSocket?.send(encoded)
        }
    }

    companion object {
        private const val NORMAL_CLOSURE_CODE = 1000

        fun defaultOkHttpClient(): OkHttpClient =
            OkHttpClient.Builder()
                .pingInterval(15, TimeUnit.SECONDS)
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .build()
    }
}
