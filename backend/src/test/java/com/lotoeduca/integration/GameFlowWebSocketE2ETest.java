package com.lotoeduca.integration;

import com.lotoeduca.application.dto.CreateRoomRequest;
import com.lotoeduca.application.dto.GameOverPayload;
import com.lotoeduca.application.dto.JoinRoomRequest;
import com.lotoeduca.application.dto.MarkCellRequest;
import com.lotoeduca.application.dto.WsEventType;
import com.lotoeduca.domain.port.RoomRepository;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Type;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GameFlowWebSocketE2ETest {

    private static final long TIMEOUT_SECONDS = 10L;

    @LocalServerPort
    private int port;

    @Autowired
    private RoomRepository roomRepository;

    private WebSocketStompClient stompClient;
    private final List<StompSession> openSessions = new ArrayList<>();

    @BeforeEach
    void setUp() {
        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        JsonMapper jsonMapper = JsonMapper.builder().build();
        stompClient.setMessageConverter(new JacksonJsonMessageConverter(jsonMapper));
    }

    @AfterEach
    void tearDown() {
        for (StompSession session : openSessions) {
            if (session.isConnected()) {
                session.disconnect();
            }
        }
        openSessions.clear();
        stompClient.stop();
    }

    @Test
    void fullMultiplayerHappyPathAndValidationErrorOverRealWebSocket() throws Exception {
        StompSession hostSession = connect();
        StompSession guestSession = connect();

        BlockingQueue<JsonNode> hostPrivateRoom = subscribeJson(hostSession, "/user/queue/room");
        BlockingQueue<JsonNode> hostBoardQueue = subscribeJson(hostSession, "/user/queue/board");
        BlockingQueue<JsonNode> hostErrorsQueue = subscribeJson(hostSession, "/user/queue/errors");

        BlockingQueue<JsonNode> guestBoardQueue = subscribeJson(guestSession, "/user/queue/board");
        subscribeJson(guestSession, "/user/queue/errors");

        // 1. Host creates room (math-multiplication, intervalSeconds = 3)
        hostSession.send("/app/room/create", new CreateRoomRequest("Carlos", "math-multiplication", 3));

        JsonNode createdEvent = pollEvent(hostPrivateRoom, WsEventType.ROOM_STATE_UPDATED);
        assertNotNull(Instant.parse(createdEvent.get("timestamp").asString()));
        String roomCode = createdEvent.get("payload").get("roomCode").asString();
        assertEquals(6, roomCode.length());

        // Subscribe both clients to /topic/room/{roomCode}
        BlockingQueue<JsonNode> hostTopic = subscribeJson(hostSession, "/topic/room/" + roomCode);
        BlockingQueue<JsonNode> guestTopic = subscribeJson(guestSession, "/topic/room/" + roomCode);

        // 2. Guest joins room
        guestSession.send("/app/room/" + roomCode + "/join", new JoinRoomRequest("Ana"));

        JsonNode hostLobbyState = pollEvent(hostTopic, WsEventType.ROOM_STATE_UPDATED);
        JsonNode guestLobbyState = pollEvent(guestTopic, WsEventType.ROOM_STATE_UPDATED);
        assertEquals(2, hostLobbyState.get("payload").get("players").size());
        assertEquals(2, guestLobbyState.get("payload").get("players").size());

        // 3. Host starts game -> both receive BOARD_ASSIGNED on /user/queue/board (16 unique cells each)
        hostSession.send("/app/room/" + roomCode + "/start", Map.of());

        JsonNode hostBoardEvent = pollEvent(hostBoardQueue, WsEventType.BOARD_ASSIGNED);
        JsonNode guestBoardEvent = pollEvent(guestBoardQueue, WsEventType.BOARD_ASSIGNED);

        Map<Integer, Integer> hostCardToCell = extractUniqueBoardMap(hostBoardEvent);
        Map<Integer, Integer> guestCardToCell = extractUniqueBoardMap(guestBoardEvent);
        assertEquals(16, hostCardToCell.size());
        assertEquals(16, guestCardToCell.size());

        // Both receive GAME_COUNTDOWN
        JsonNode countdownEvent = pollEvent(hostTopic, WsEventType.GAME_COUNTDOWN);
        assertEquals(3, countdownEvent.get("payload").get("secondsRemaining").asInt());

        // 4. After 3s countdown, both receive at least one CARD_CALLED
        JsonNode firstCardCalledHost = pollEvent(hostTopic, WsEventType.CARD_CALLED);
        JsonNode firstCardCalledGuest = pollEvent(guestTopic, WsEventType.CARD_CALLED);
        int firstCalledCardId = firstCardCalledHost.get("payload").get("cardId").asInt();
        assertEquals(firstCalledCardId, firstCardCalledGuest.get("payload").get("cardId").asInt());

        // 5. Host tries to mark a cell whose cardId has NOT been called -> private ERROR (CARD_NOT_CALLED)
        int uncalledCellIndex = hostCardToCell.entrySet().stream()
                .filter(e -> e.getKey() != firstCalledCardId)
                .map(Map.Entry::getValue)
                .findFirst()
                .orElseThrow();

        hostSession.send("/app/room/" + roomCode + "/mark", new MarkCellRequest(uncalledCellIndex));

        JsonNode errorEvent = pollEvent(hostErrorsQueue, WsEventType.ERROR);
        assertEquals("CARD_NOT_CALLED", errorEvent.get("payload").get("code").asString());
        assertEquals(uncalledCellIndex, errorEvent.get("payload").get("cellIndex").asInt());

        // 6. Wait for a called card matching either player's board and mark it -> both receive CELL_MARKED
        Set<Integer> calledCards = new HashSet<>();
        calledCards.add(firstCalledCardId);

        StompSession matchingSession = null;
        int matchingCellIndex = -1;

        for (int attempt = 0; attempt < 25; attempt++) {
            for (int calledId : calledCards) {
                if (hostCardToCell.containsKey(calledId)) {
                    matchingSession = hostSession;
                    matchingCellIndex = hostCardToCell.get(calledId);
                    break;
                }
                if (guestCardToCell.containsKey(calledId)) {
                    matchingSession = guestSession;
                    matchingCellIndex = guestCardToCell.get(calledId);
                    break;
                }
            }
            if (matchingSession != null) {
                break;
            }
            JsonNode nextCardEvent = pollEvent(hostTopic, WsEventType.CARD_CALLED);
            calledCards.add(nextCardEvent.get("payload").get("cardId").asInt());
        }

        assertNotNull(matchingSession, "Expected a called card to match at least one player's 4x4 board");

        matchingSession.send("/app/room/" + roomCode + "/mark", new MarkCellRequest(matchingCellIndex));

        JsonNode hostCellMarked = pollEvent(hostTopic, WsEventType.CELL_MARKED);
        JsonNode guestCellMarked = pollEvent(guestTopic, WsEventType.CELL_MARKED);

        assertEquals(matchingCellIndex, hostCellMarked.get("payload").get("cellIndex").asInt());
        assertEquals(1, hostCellMarked.get("payload").get("markedCount").asInt());
        assertEquals(matchingCellIndex, guestCellMarked.get("payload").get("cellIndex").asInt());
        assertEquals(1, guestCellMarked.get("payload").get("markedCount").asInt());
    }

    @Test
    void hostMigrationInLobbyWhenHostDisconnects() throws Exception {
        StompSession hostSession = connect();
        StompSession guestSession = connect();

        BlockingQueue<JsonNode> hostPrivateRoom = subscribeJson(hostSession, "/user/queue/room");

        hostSession.send("/app/room/create", new CreateRoomRequest("Carlos", "chemistry-elements", 4));
        JsonNode createdEvent = pollEvent(hostPrivateRoom, WsEventType.ROOM_STATE_UPDATED);
        String roomCode = createdEvent.get("payload").get("roomCode").asString();

        BlockingQueue<JsonNode> guestTopic = subscribeJson(guestSession, "/topic/room/" + roomCode);
        guestSession.send("/app/room/" + roomCode + "/join", new JoinRoomRequest("Ana"));

        JsonNode twoPlayersState = pollEvent(guestTopic, WsEventType.ROOM_STATE_UPDATED);
        assertEquals(2, twoPlayersState.get("payload").get("players").size());

        // Host disconnects in WAITING_FOR_PLAYERS -> Guest becomes the new host
        hostSession.disconnect();

        JsonNode afterDisconnectState = pollEvent(guestTopic, WsEventType.ROOM_STATE_UPDATED);
        JsonNode remainingPlayers = afterDisconnectState.get("payload").get("players");
        assertEquals(1, remainingPlayers.size());
        assertEquals("Ana", remainingPlayers.get(0).get("name").asString());
        assertTrue(remainingPlayers.get(0).get("isHost").asBoolean(), "Guest must be promoted to host");
    }

    @Test
    void disconnectDuringPlayingTriggersInsufficientPlayersAndRemovesRoomWhenEmpty() throws Exception {
        StompSession hostSession = connect();
        StompSession guestSession = connect();

        BlockingQueue<JsonNode> hostPrivateRoom = subscribeJson(hostSession, "/user/queue/room");
        BlockingQueue<JsonNode> hostBoardQueue = subscribeJson(hostSession, "/user/queue/board");
        BlockingQueue<JsonNode> guestBoardQueue = subscribeJson(guestSession, "/user/queue/board");

        hostSession.send("/app/room/create", new CreateRoomRequest("Carlos", "english-verbs", 3));
        JsonNode createdEvent = pollEvent(hostPrivateRoom, WsEventType.ROOM_STATE_UPDATED);
        String roomCode = createdEvent.get("payload").get("roomCode").asString();

        BlockingQueue<JsonNode> hostTopic = subscribeJson(hostSession, "/topic/room/" + roomCode);
        BlockingQueue<JsonNode> guestTopic = subscribeJson(guestSession, "/topic/room/" + roomCode);

        guestSession.send("/app/room/" + roomCode + "/join", new JoinRoomRequest("Ana"));
        pollEvent(hostTopic, WsEventType.ROOM_STATE_UPDATED);
        pollEvent(guestTopic, WsEventType.ROOM_STATE_UPDATED);

        // Start game and wait until PLAYING (confirmed by first CARD_CALLED)
        hostSession.send("/app/room/" + roomCode + "/start", Map.of());
        pollEvent(hostBoardQueue, WsEventType.BOARD_ASSIGNED);
        pollEvent(guestBoardQueue, WsEventType.BOARD_ASSIGNED);
        pollEvent(hostTopic, WsEventType.CARD_CALLED);

        // Guest abruptly disconnects during PLAYING -> Host receives GAME_OVER (INSUFFICIENT_PLAYERS)
        guestSession.disconnect();

        JsonNode gameOverEvent = pollEvent(hostTopic, WsEventType.GAME_OVER);
        assertEquals(
                GameOverPayload.REASON_INSUFFICIENT_PLAYERS,
                gameOverEvent.get("payload").get("reason").asString()
        );
        assertTrue(gameOverEvent.get("payload").get("winningLine").isArray());
        assertEquals(0, gameOverEvent.get("payload").get("winningLine").size());

        // Host disconnects as well -> room is closed and deleted from RoomRepository
        hostSession.disconnect();

        Awaitility.await()
                .atMost(Duration.ofSeconds(TIMEOUT_SECONDS))
                .untilAsserted(() -> assertFalse(
                        roomRepository.existsByCode(roomCode),
                        "Room " + roomCode + " must be deleted from RoomRepository when all players disconnect"
                ));
    }

    private StompSession connect() throws Exception {
        String url = "ws://localhost:" + port + "/ws";
        StompSession session = stompClient.connectAsync(url, new StompSessionHandlerAdapter() {
            @Override
            public void handleException(
                    StompSession session,
                    StompCommand command,
                    StompHeaders headers,
                    byte[] payload,
                    Throwable exception
            ) {
                throw new RuntimeException("STOMP error on command " + command, exception);
            }
        }).get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        openSessions.add(session);
        return session;
    }

    private BlockingQueue<JsonNode> subscribeJson(StompSession session, String destination) {
        BlockingQueue<JsonNode> queue = new LinkedBlockingQueue<>();
        session.subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return JsonNode.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                if (payload instanceof JsonNode node) {
                    queue.offer(node);
                }
            }
        });
        return queue;
    }

    private JsonNode pollEvent(BlockingQueue<JsonNode> queue, String expectedType) throws InterruptedException {
        long deadlineNanos = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
        while (true) {
            long remainingMs = TimeUnit.NANOSECONDS.toMillis(deadlineNanos - System.nanoTime());
            assertTrue(remainingMs > 0, "Timed out waiting for STOMP event of type: " + expectedType);
            JsonNode event = queue.poll(remainingMs, TimeUnit.MILLISECONDS);
            assertNotNull(event, "Timed out waiting for STOMP event of type: " + expectedType);
            if (expectedType.equals(event.get("type").asString())) {
                return event;
            }
        }
    }

    private static Map<Integer, Integer> extractUniqueBoardMap(JsonNode boardAssignedEvent) {
        JsonNode cells = boardAssignedEvent.get("payload").get("cells");
        assertEquals(16, cells.size(), "Board must have 16 cells");
        Map<Integer, Integer> cardIdToCellIndex = new HashMap<>();
        Set<Integer> seenCellIndices = new HashSet<>();
        for (JsonNode cell : cells) {
            int cellIndex = cell.get("cellIndex").asInt();
            int cardId = cell.get("cardId").asInt();
            assertTrue(seenCellIndices.add(cellIndex), "Duplicate cellIndex: " + cellIndex);
            assertTrue(cardIdToCellIndex.put(cardId, cellIndex) == null, "Duplicate cardId: " + cardId);
        }
        return cardIdToCellIndex;
    }
}
