package com.lotoeduca.application;

import com.lotoeduca.application.dto.ErrorPayload;
import com.lotoeduca.application.dto.GameOverPayload;
import com.lotoeduca.application.dto.MarkCellRequest;
import com.lotoeduca.application.dto.WsEvent;
import com.lotoeduca.application.dto.WsEventType;
import com.lotoeduca.application.usecase.MarkCellUseCase;
import com.lotoeduca.domain.model.Board4x4;
import com.lotoeduca.domain.model.Card;
import com.lotoeduca.domain.model.Deck;
import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.model.MarkCellResult;
import com.lotoeduca.domain.model.Player;
import com.lotoeduca.domain.model.RoomStatus;
import com.lotoeduca.domain.port.EventPublisher;
import com.lotoeduca.domain.port.RoomRepository;
import com.lotoeduca.domain.port.RoomSchedulerPort;
import com.lotoeduca.domain.service.BoardGenerator;
import com.lotoeduca.domain.service.WinConditionValidator;
import com.lotoeduca.infrastructure.persistence.InMemoryRoomRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GameRoomConcurrencyTest {

    private static final String ROOM_CODE = "K9M4P2";

    @Test
    void onlyOnePlayerShouldWinWhenTwoThreadsCompleteFourInARowAtTheExactSameMillisecond() throws Exception {
        RoomRepository roomRepository = new InMemoryRoomRepository();
        List<WsEvent<?>> roomEvents = new CopyOnWriteArrayList<>();
        List<WsEvent<ErrorPayload>> errorEvents = new CopyOnWriteArrayList<>();
        AtomicInteger cancelCount = new AtomicInteger(0);

        EventPublisher recordingPublisher = new EventPublisher() {
            @Override
            public void publishToRoom(String roomCode, Object event) {
                roomEvents.add((WsEvent<?>) event);
            }

            @Override
            @SuppressWarnings("unchecked")
            public void publishErrorToSession(String sessionId, Object errorEvent) {
                errorEvents.add((WsEvent<ErrorPayload>) errorEvent);
            }

            @Override
            public void publishToSession(String sessionId, String queueDestination, Object event) {
                // no-op for this test
            }
        };

        RoomSchedulerPort recordingScheduler = new RoomSchedulerPort() {
            @Override
            public void scheduleOneShot(String roomCode, long delayMs, Runnable task) {
            }

            @Override
            public void scheduleAtFixedRate(String roomCode, long intervalSeconds, Runnable task) {
            }

            @Override
            public void cancel(String roomCode) {
                cancelCount.incrementAndGet();
            }
        };

        Deck deck = sampleDeck();
        Player player1 = new Player("p-1", "sess-1", "Carlos", true);
        Player player2 = new Player("p-2", "sess-2", "Ana", false);

        GameRoom room = new GameRoom(ROOM_CODE, deck.deckId(), 5, player1);
        room.addPlayer(player2);
        room.startCountdown("sess-1", deck, new BoardGenerator(new Random(100L)), new Random(100L));
        room.startPlaying();

        // Draw all 54 cards so every cell on both boards is legally callable
        for (int i = 0; i < Deck.EXPECTED_CARD_COUNT; i++) {
            room.drawNextCard();
        }
        roomRepository.save(room);

        MarkCellUseCase useCase = new MarkCellUseCase(
                roomRepository,
                recordingPublisher,
                recordingScheduler,
                new WinConditionValidator()
        );

        // Prepare both players 1 cell away from completing row 0 (cells 0, 1, 2 already marked)
        for (int idx = 0; idx < 3; idx++) {
            assertTrue(useCase.execute(ROOM_CODE, "sess-1", new MarkCellRequest(idx)).isPresent());
            assertTrue(useCase.execute(ROOM_CODE, "sess-2", new MarkCellRequest(idx)).isPresent());
        }
        roomEvents.clear();
        errorEvents.clear();

        // Both threads race to mark cell 3 at the exact same instant
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<Optional<MarkCellResult>> f1 = executor.submit(() -> {
                readyLatch.countDown();
                startLatch.await(5, TimeUnit.SECONDS);
                return useCase.execute(ROOM_CODE, "sess-1", new MarkCellRequest(3));
            });

            Future<Optional<MarkCellResult>> f2 = executor.submit(() -> {
                readyLatch.countDown();
                startLatch.await(5, TimeUnit.SECONDS);
                return useCase.execute(ROOM_CODE, "sess-2", new MarkCellRequest(3));
            });

            assertTrue(readyLatch.await(5, TimeUnit.SECONDS));
            startLatch.countDown();

            Optional<MarkCellResult> res1 = f1.get(5, TimeUnit.SECONDS);
            Optional<MarkCellResult> res2 = f2.get(5, TimeUnit.SECONDS);

            // Strictly ONE player wins, the other is rejected
            long winnersCount = List.of(res1, res2).stream()
                    .filter(Optional::isPresent)
                    .filter(opt -> opt.get().isWinner())
                    .count();
            long rejectedCount = List.of(res1, res2).stream()
                    .filter(Optional::isEmpty)
                    .count();

            assertEquals(1, winnersCount, "Exactly ONE player must win");
            assertEquals(1, rejectedCount, "The second player must be rejected");
        }

        assertEquals(RoomStatus.FINISHED, room.getStatus());
        assertEquals(1, cancelCount.get(), "Scheduler must be cancelled exactly once");

        // GAME_OVER must be broadcast EXACTLY ONCE
        List<WsEvent<?>> gameOverEvents = roomEvents.stream()
                .filter(e -> WsEventType.GAME_OVER.equals(e.type()))
                .toList();
        assertEquals(1, gameOverEvents.size(), "GAME_OVER must be published exactly once");

        GameOverPayload gameOver = (GameOverPayload) gameOverEvents.getFirst().payload();
        assertEquals(GameOverPayload.REASON_WINNER_FOUND, gameOver.reason());
        assertNotNull(gameOver.winnerId());
        assertEquals(List.of(0, 1, 2, 3), gameOver.winningLine());

        // The losing thread must receive GAME_NOT_PLAYING error with cellIndex 3
        assertEquals(1, errorEvents.size(), "Rejected player must receive exactly one private error");
        assertEquals("GAME_NOT_PLAYING", errorEvents.getFirst().payload().code());
        assertEquals(3, errorEvents.getFirst().payload().cellIndex());
    }

    private static Deck sampleDeck() {
        List<Card> cards = IntStream.rangeClosed(1, Deck.EXPECTED_CARD_COUNT)
                .mapToObj(i -> new Card(i, "Q" + i, "A" + i))
                .toList();
        return new Deck("math-multiplication", "Tablas", "MATHEMATICS", "es", cards);
    }
}
