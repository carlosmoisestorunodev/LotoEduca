package com.lotoeduca.domain.model;

import com.lotoeduca.domain.exception.RoomDomainException;
import com.lotoeduca.domain.service.BoardGenerator;
import com.lotoeduca.domain.service.WinConditionValidator;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

public class GameRoom {

    public static final int MIN_PLAYERS_TO_START = 2;
    public static final int MAX_PLAYERS = 4;
    public static final Set<Integer> ALLOWED_INTERVAL_SECONDS = Set.of(3, 5, 10);
    public static final int DEFAULT_INTERVAL_SECONDS = 5;

    private final String roomCode;
    private RoomStatus status;
    private String deckId;
    private int intervalSeconds;
    private final List<Player> players;
    private final ReentrantLock lock;

    // Active game state
    private List<Card> shuffledDeck;
    private final Set<Integer> calledCardIds;
    private int nextCardIndex;
    private final Map<String, Board4x4> playerBoards;
    private final List<PlayerMatchRecord> abandonedPlayers;

    public GameRoom(String roomCode, String deckId, Integer intervalSeconds, Player host) {
        if (!RoomCodeGenerator.isValid(roomCode)) {
            throw new RoomDomainException(
                    RoomErrorCode.INVALID_ROOM_CODE,
                    "El código de sala debe tener 6 caracteres alfanuméricos sin caracteres ambiguos."
            );
        }
        validateDeckId(deckId);
        int resolvedInterval = resolveAndValidateInterval(intervalSeconds);
        Objects.requireNonNull(host, "host must not be null");
        if (!host.isHost()) {
            throw new RoomDomainException(RoomErrorCode.NOT_HOST, "El creador de la sala debe ser anfitrión.");
        }

        this.roomCode = roomCode;
        this.status = RoomStatus.WAITING_FOR_PLAYERS;
        this.deckId = deckId.trim();
        this.intervalSeconds = resolvedInterval;
        this.players = new ArrayList<>(MAX_PLAYERS);
        this.players.add(host);
        this.lock = new ReentrantLock();

        this.shuffledDeck = List.of();
        this.calledCardIds = new HashSet<>();
        this.nextCardIndex = 0;
        this.playerBoards = new LinkedHashMap<>();
        this.abandonedPlayers = new ArrayList<>();
    }

    public <T> T withLock(Supplier<T> action) {
        Objects.requireNonNull(action, "action must not be null");
        lock.lock();
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }

    public void runWithLock(Runnable action) {
        Objects.requireNonNull(action, "action must not be null");
        lock.lock();
        try {
            action.run();
        } finally {
            lock.unlock();
        }
    }

    public void addPlayer(Player player) {
        Objects.requireNonNull(player, "player must not be null");
        lock.lock();
        try {
            if (status == RoomStatus.PLAYING || status == RoomStatus.COUNTDOWN) {
                throw new RoomDomainException(
                        RoomErrorCode.GAME_IN_PROGRESS,
                        "La partida está en curso. Espera a que termine para unirte nuevamente."
                );
            }
            if (status != RoomStatus.WAITING_FOR_PLAYERS) {
                throw new RoomDomainException(
                        RoomErrorCode.ROOM_NOT_ACCEPTING_PLAYERS,
                        "La sala no está aceptando nuevos jugadores (estado actual: " + status + ")."
                );
            }
            boolean alreadyPresent = players.stream()
                    .anyMatch(p -> p.getSessionId().equals(player.getSessionId())
                            || p.getPlayerId().equals(player.getPlayerId()));
            if (alreadyPresent) {
                throw new RoomDomainException(
                        RoomErrorCode.PLAYER_ALREADY_IN_ROOM,
                        "El jugador ya forma parte de esta sala."
                );
            }
            if (players.size() >= MAX_PLAYERS) {
                throw new RoomDomainException(
                        RoomErrorCode.ROOM_FULL,
                        "La sala ya alcanzó el máximo de " + MAX_PLAYERS + " jugadores."
                );
            }
            players.add(player);
        } finally {
            lock.unlock();
        }
    }

    public void updateConfig(String requestingSessionId, String newDeckId, Integer newIntervalSeconds) {
        lock.lock();
        try {
            if (!isHostInternal(requestingSessionId)) {
                throw new RoomDomainException(
                        RoomErrorCode.NOT_HOST,
                        "Solo el anfitrión puede modificar la configuración de la sala."
                );
            }
            if (status != RoomStatus.WAITING_FOR_PLAYERS) {
                throw new RoomDomainException(
                        RoomErrorCode.ROOM_NOT_ACCEPTING_CHANGES,
                        "No se puede cambiar la configuración cuando la partida no está en espera."
                );
            }

            String validatedDeckId = null;
            if (newDeckId != null) {
                validateDeckId(newDeckId);
                validatedDeckId = newDeckId.trim();
            }
            Integer validatedInterval = null;
            if (newIntervalSeconds != null) {
                validatedInterval = validateInterval(newIntervalSeconds);
            }

            if (validatedDeckId != null) {
                this.deckId = validatedDeckId;
            }
            if (validatedInterval != null) {
                this.intervalSeconds = validatedInterval;
            }
        } finally {
            lock.unlock();
        }
    }

    public boolean canStart(String requestingSessionId) {
        lock.lock();
        try {
            return status == RoomStatus.WAITING_FOR_PLAYERS
                    && players.size() >= MIN_PLAYERS_TO_START
                    && players.size() <= MAX_PLAYERS
                    && isHostInternal(requestingSessionId);
        } finally {
            lock.unlock();
        }
    }

    public Map<String, Board4x4> startCountdown(
            String requestingSessionId,
            Deck deck,
            BoardGenerator boardGenerator
    ) {
        return startCountdown(requestingSessionId, deck, boardGenerator, new SecureRandom());
    }

    public Map<String, Board4x4> startCountdown(
            String requestingSessionId,
            Deck deck,
            BoardGenerator boardGenerator,
            RandomGenerator randomGenerator
    ) {
        Objects.requireNonNull(deck, "deck must not be null");
        Objects.requireNonNull(boardGenerator, "boardGenerator must not be null");
        Objects.requireNonNull(randomGenerator, "randomGenerator must not be null");

        lock.lock();
        try {
            if (!isHostInternal(requestingSessionId)) {
                throw new RoomDomainException(
                        RoomErrorCode.NOT_HOST,
                        "Solo el anfitrión puede iniciar la partida."
                );
            }
            if (status != RoomStatus.WAITING_FOR_PLAYERS) {
                throw new RoomDomainException(
                        RoomErrorCode.ROOM_NOT_WAITING,
                        "La partida solo puede iniciarse desde el estado WAITING_FOR_PLAYERS (actual: " + status + ")."
                );
            }
            if (players.size() < MIN_PLAYERS_TO_START) {
                throw new RoomDomainException(
                        RoomErrorCode.NOT_ENOUGH_PLAYERS,
                        "Se necesitan al menos " + MIN_PLAYERS_TO_START + " jugadores para iniciar la partida."
                );
            }

            List<Card> deckCopy = new ArrayList<>(deck.cards());
            Collections.shuffle(deckCopy, randomGenerator);
            this.shuffledDeck = List.copyOf(deckCopy);
            this.calledCardIds.clear();
            this.nextCardIndex = 0;
            this.playerBoards.clear();
            this.abandonedPlayers.clear();

            Map<String, Board4x4> boardsBySessionId = new LinkedHashMap<>();
            for (Player player : players) {
                player.resetMarkedCount();
                Board4x4 board = boardGenerator.generate(deck);
                this.playerBoards.put(player.getPlayerId(), board);
                boardsBySessionId.put(player.getSessionId(), board);
            }

            this.status = RoomStatus.COUNTDOWN;
            return Map.copyOf(boardsBySessionId);
        } finally {
            lock.unlock();
        }
    }

    public boolean startPlaying() {
        lock.lock();
        try {
            if (status != RoomStatus.COUNTDOWN || players.size() < MIN_PLAYERS_TO_START) {
                return false;
            }
            this.status = RoomStatus.PLAYING;
            return true;
        } finally {
            lock.unlock();
        }
    }

    public DrawCardResult drawNextCard() {
        lock.lock();
        try {
            if (status != RoomStatus.PLAYING) {
                return DrawCardResult.notPlaying();
            }
            if (nextCardIndex >= shuffledDeck.size()) {
                this.status = RoomStatus.FINISHED;
                return DrawCardResult.deckExhausted();
            }

            Card nextCard = shuffledDeck.get(nextCardIndex);
            nextCardIndex++;
            calledCardIds.add(nextCard.id());

            DrawnCard drawn = new DrawnCard(
                    nextCard,
                    nextCardIndex,
                    shuffledDeck.size(),
                    intervalSeconds * 1000L
            );
            return DrawCardResult.cardDrawn(drawn);
        } finally {
            lock.unlock();
        }
    }

    public MarkCellResult markCell(
            String sessionId,
            int cellIndex,
            WinConditionValidator winConditionValidator
    ) {
        Objects.requireNonNull(winConditionValidator, "winConditionValidator must not be null");
        lock.lock();
        try {
            if (status != RoomStatus.PLAYING) {
                throw new RoomDomainException(
                        RoomErrorCode.GAME_NOT_PLAYING,
                        "No se pueden marcar celdas cuando la sala no está en curso (estado actual: " + status + ")."
                );
            }
            if (cellIndex < 0 || cellIndex >= Board4x4.TOTAL_CELLS) {
                throw new RoomDomainException(
                        RoomErrorCode.INVALID_CELL_INDEX,
                        "El índice de celda debe estar entre 0 y 15 (recibido: " + cellIndex + ")."
                );
            }

            Player player = players.stream()
                    .filter(p -> p.getSessionId().equals(sessionId))
                    .findFirst()
                    .orElseThrow(() -> new RoomDomainException(
                            RoomErrorCode.PLAYER_NOT_IN_ROOM,
                            "El jugador no pertenece a esta sala."
                    ));

            Board4x4 board = playerBoards.get(player.getPlayerId());
            if (board == null) {
                throw new RoomDomainException(
                        RoomErrorCode.BOARD_NOT_FOUND,
                        "No se encontró un tablero asignado para el jugador."
                );
            }

            BoardCell cell = board.getCell(cellIndex);
            if (cell.isMarked()) {
                throw new RoomDomainException(
                        RoomErrorCode.CELL_ALREADY_MARKED,
                        "La celda " + cellIndex + " ya fue marcada previamente."
                );
            }
            if (!calledCardIds.contains(cell.getCardId())) {
                throw new RoomDomainException(
                        RoomErrorCode.CARD_NOT_CALLED,
                        "La carta de la celda " + cellIndex + " aún no ha sido cantada."
                );
            }

            cell.mark();
            player.incrementMarkedCount();

            Optional<List<Integer>> winningLine = winConditionValidator.findWinningLine(board);
            if (winningLine.isPresent()) {
                this.status = RoomStatus.FINISHED;
            }

            return new MarkCellResult(
                    player.getPlayerId(),
                    player.getName(),
                    cellIndex,
                    player.getMarkedCount(),
                    winningLine.orElse(null)
            );
        } finally {
            lock.unlock();
        }
    }

    public void finishGame() {
        lock.lock();
        try {
            this.status = RoomStatus.FINISHED;
        } finally {
            lock.unlock();
        }
    }

    public void resetToLobby() {
        lock.lock();
        try {
            if (status == RoomStatus.WAITING_FOR_PLAYERS) {
                return;
            }
            if (status != RoomStatus.FINISHED) {
                throw new RoomDomainException(
                        RoomErrorCode.ROOM_NOT_FINISHED,
                        "Solo se puede reiniciar al lobby desde una partida finalizada (estado actual: " + status + ")."
                );
            }
            this.status = RoomStatus.WAITING_FOR_PLAYERS;
            clearActiveGameState();
        } finally {
            lock.unlock();
        }
    }

    public boolean hasPlayerSession(String sessionId) {
        lock.lock();
        try {
            if (sessionId == null || sessionId.isBlank()) {
                return false;
            }
            return players.stream().anyMatch(p -> p.getSessionId().equals(sessionId));
        } finally {
            lock.unlock();
        }
    }

    public PlayerDisconnectResult removePlayerBySessionId(String sessionId) {
        lock.lock();
        try {
            if (sessionId == null || sessionId.isBlank()) {
                return PlayerDisconnectResult.notFound(this.status);
            }

            Player removedPlayer = null;
            for (int i = 0; i < players.size(); i++) {
                if (players.get(i).getSessionId().equals(sessionId)) {
                    removedPlayer = players.remove(i);
                    break;
                }
            }
            if (removedPlayer == null) {
                return PlayerDisconnectResult.notFound(this.status);
            }

            playerBoards.remove(removedPlayer.getPlayerId());

            RoomStatus previousStatus = this.status;
            boolean hostMigrated = false;
            if (removedPlayer.isHost() && !players.isEmpty()) {
                players.getFirst().setHost(true);
                hostMigrated = true;
            }

            boolean shouldCancelScheduler = false;
            boolean insufficientPlayersGameOver = false;

            switch (previousStatus) {
                case WAITING_FOR_PLAYERS -> {
                    if (players.isEmpty()) {
                        this.status = RoomStatus.CLOSED;
                    }
                }
                case COUNTDOWN -> {
                    if (players.isEmpty()) {
                        this.status = RoomStatus.CLOSED;
                        shouldCancelScheduler = true;
                        clearActiveGameState();
                    } else if (players.size() < MIN_PLAYERS_TO_START) {
                        this.status = RoomStatus.WAITING_FOR_PLAYERS;
                        shouldCancelScheduler = true;
                        clearActiveGameState();
                    }
                }
                case PLAYING -> {
                    if (players.isEmpty()) {
                        this.status = RoomStatus.CLOSED;
                        shouldCancelScheduler = true;
                    } else if (players.size() < MIN_PLAYERS_TO_START) {
                        this.status = RoomStatus.FINISHED;
                        shouldCancelScheduler = true;
                        insufficientPlayersGameOver = true;
                    }
                }
                case FINISHED -> {
                    if (players.isEmpty()) {
                        this.status = RoomStatus.CLOSED;
                    }
                }
                case CLOSED -> {
                    // Already closed
                }
            }

            return new PlayerDisconnectResult(
                    true,
                    previousStatus,
                    this.status,
                    hostMigrated,
                    shouldCancelScheduler,
                    insufficientPlayersGameOver
            );
        } finally {
            lock.unlock();
        }
    }

    public LeaveRoomResult leaveRoom(String sessionId) {
        lock.lock();
        try {
            if (sessionId == null || sessionId.isBlank()) {
                throw new RoomDomainException(
                        RoomErrorCode.PLAYER_NOT_IN_ROOM,
                        "El jugador no pertenece a esta sala."
                );
            }

            Player removedPlayer = null;
            for (int i = 0; i < players.size(); i++) {
                if (players.get(i).getSessionId().equals(sessionId)) {
                    removedPlayer = players.remove(i);
                    break;
                }
            }
            if (removedPlayer == null) {
                throw new RoomDomainException(
                        RoomErrorCode.PLAYER_NOT_IN_ROOM,
                        "El jugador no pertenece a esta sala."
                );
            }

            playerBoards.remove(removedPlayer.getPlayerId());

            RoomStatus previousStatus = this.status;
            if (previousStatus == RoomStatus.PLAYING) {
                abandonedPlayers.add(new PlayerMatchRecord(
                        removedPlayer.getPlayerId(),
                        removedPlayer.getName(),
                        removedPlayer.getMarkedCount(),
                        PlayerOutcome.ABANDONED
                ));
            }

            boolean hostMigrated = false;
            if (removedPlayer.isHost() && !players.isEmpty()) {
                players.getFirst().setHost(true);
                hostMigrated = true;
            }

            boolean shouldCancelScheduler = false;
            boolean opponentAbandonedWin = false;
            String winnerId = null;
            String winnerName = null;
            List<PlayerMatchRecord> standings = List.of();

            if (players.isEmpty()) {
                this.status = RoomStatus.CLOSED;
                shouldCancelScheduler = (previousStatus == RoomStatus.PLAYING || previousStatus == RoomStatus.COUNTDOWN);
            } else {
                switch (previousStatus) {
                    case PLAYING -> {
                        if (players.size() == 1) {
                            this.status = RoomStatus.FINISHED;
                            shouldCancelScheduler = true;
                            opponentAbandonedWin = true;
                            Player soleWinner = players.getFirst();
                            winnerId = soleWinner.getPlayerId();
                            winnerName = soleWinner.getName();
                            standings = buildStandingsInternal(winnerId);
                        }
                    }
                    case COUNTDOWN -> {
                        if (players.size() < MIN_PLAYERS_TO_START) {
                            this.status = RoomStatus.WAITING_FOR_PLAYERS;
                            shouldCancelScheduler = true;
                            clearActiveGameState();
                        }
                    }
                    case WAITING_FOR_PLAYERS, FINISHED, CLOSED -> {
                        // Keep current status
                    }
                }
            }

            return new LeaveRoomResult(
                    previousStatus,
                    this.status,
                    hostMigrated,
                    shouldCancelScheduler,
                    opponentAbandonedWin,
                    winnerId,
                    winnerName,
                    standings
            );
        } finally {
            lock.unlock();
        }
    }

    public List<PlayerMatchRecord> buildStandings(String winnerId) {
        lock.lock();
        try {
            return buildStandingsInternal(winnerId);
        } finally {
            lock.unlock();
        }
    }

    private List<PlayerMatchRecord> buildStandingsInternal(String winnerId) {
        List<PlayerMatchRecord> records = new ArrayList<>(players.size() + abandonedPlayers.size());
        for (Player player : players) {
            PlayerOutcome outcome = (winnerId != null && winnerId.equals(player.getPlayerId()))
                    ? PlayerOutcome.WINNER
                    : PlayerOutcome.LOST;
            records.add(new PlayerMatchRecord(
                    player.getPlayerId(),
                    player.getName(),
                    player.getMarkedCount(),
                    outcome
            ));
        }
        records.addAll(abandonedPlayers);
        return List.copyOf(records);
    }

    private void clearActiveGameState() {
        this.shuffledDeck = List.of();
        this.calledCardIds.clear();
        this.nextCardIndex = 0;
        this.playerBoards.clear();
        this.abandonedPlayers.clear();
        for (Player player : players) {
            player.resetMarkedCount();
        }
    }

    public void transitionTo(RoomStatus newStatus) {
        Objects.requireNonNull(newStatus, "newStatus must not be null");
        lock.lock();
        try {
            this.status = newStatus;
        } finally {
            lock.unlock();
        }
    }

    public boolean isHost(String sessionId) {
        lock.lock();
        try {
            return isHostInternal(sessionId);
        } finally {
            lock.unlock();
        }
    }

    private boolean isHostInternal(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return false;
        }
        return players.stream()
                .anyMatch(p -> p.getSessionId().equals(sessionId) && p.isHost());
    }

    private static void validateDeckId(String deckId) {
        if (deckId == null || deckId.isBlank()) {
            throw new RoomDomainException(RoomErrorCode.INVALID_DECK_ID, "El deckId es obligatorio.");
        }
    }

    private static int resolveAndValidateInterval(Integer intervalSeconds) {
        if (intervalSeconds == null) {
            return DEFAULT_INTERVAL_SECONDS;
        }
        return validateInterval(intervalSeconds);
    }

    private static int validateInterval(int intervalSeconds) {
        if (!ALLOWED_INTERVAL_SECONDS.contains(intervalSeconds)) {
            throw new RoomDomainException(
                    RoomErrorCode.INVALID_INTERVAL,
                    "El intervalo entre cartas debe ser 3, 5 o 10 segundos (recibido: " + intervalSeconds + ")."
            );
        }
        return intervalSeconds;
    }

    public String getRoomCode() {
        return roomCode;
    }

    public RoomStatus getStatus() {
        lock.lock();
        try {
            return status;
        } finally {
            lock.unlock();
        }
    }

    public String getDeckId() {
        lock.lock();
        try {
            return deckId;
        } finally {
            lock.unlock();
        }
    }

    public int getIntervalSeconds() {
        lock.lock();
        try {
            return intervalSeconds;
        } finally {
            lock.unlock();
        }
    }

    public List<Player> getPlayers() {
        lock.lock();
        try {
            return List.copyOf(players);
        } finally {
            lock.unlock();
        }
    }

    public Set<Integer> getCalledCardIds() {
        lock.lock();
        try {
            return Set.copyOf(calledCardIds);
        } finally {
            lock.unlock();
        }
    }

    public int getNextCardIndex() {
        lock.lock();
        try {
            return nextCardIndex;
        } finally {
            lock.unlock();
        }
    }

    public Optional<Board4x4> getPlayerBoard(String playerId) {
        lock.lock();
        try {
            return Optional.ofNullable(playerBoards.get(playerId));
        } finally {
            lock.unlock();
        }
    }
}
