package com.lotoeduca.domain.model;

import com.lotoeduca.domain.exception.RoomDomainException;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

public class GameRoom {

    public static final int MIN_PLAYERS_TO_START = 2;
    public static final int MAX_PLAYERS = 4;
    public static final int MIN_INTERVAL_SECONDS = 3;
    public static final int MAX_INTERVAL_SECONDS = 5;
    public static final int DEFAULT_INTERVAL_SECONDS = 4;

    private final String roomCode;
    private RoomStatus status;
    private String deckId;
    private int intervalSeconds;
    private final List<Player> players;
    private final ReentrantLock lock;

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

            // Validate both fields before applying any mutation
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
        if (intervalSeconds < MIN_INTERVAL_SECONDS || intervalSeconds > MAX_INTERVAL_SECONDS) {
            throw new RoomDomainException(
                    RoomErrorCode.INVALID_INTERVAL,
                    "El intervalo entre cartas debe estar entre "
                            + MIN_INTERVAL_SECONDS + " y " + MAX_INTERVAL_SECONDS + " segundos."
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
}
