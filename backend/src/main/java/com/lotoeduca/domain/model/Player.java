package com.lotoeduca.domain.model;

import com.lotoeduca.domain.exception.RoomDomainException;

import java.util.Objects;

public class Player {

    public static final int MAX_NAME_LENGTH = 30;

    private final String playerId;
    private final String sessionId;
    private final String name;
    private boolean host;
    private int markedCount;

    public Player(String playerId, String sessionId, String name, boolean isHost) {
        if (playerId == null || playerId.isBlank()) {
            throw new IllegalArgumentException("playerId must not be blank");
        }
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId must not be blank");
        }
        if (name == null || name.isBlank()) {
            throw new RoomDomainException(RoomErrorCode.INVALID_PLAYER_NAME, "El nombre del jugador es obligatorio.");
        }
        String trimmedName = name.trim();
        if (trimmedName.length() > MAX_NAME_LENGTH) {
            throw new RoomDomainException(
                    RoomErrorCode.INVALID_PLAYER_NAME,
                    "El nombre del jugador no puede superar " + MAX_NAME_LENGTH + " caracteres."
            );
        }
        this.playerId = playerId;
        this.sessionId = sessionId;
        this.name = trimmedName;
        this.host = isHost;
        this.markedCount = 0;
    }

    public String getPlayerId() {
        return playerId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public String getName() {
        return name;
    }

    public boolean isHost() {
        return host;
    }

    public void setHost(boolean host) {
        this.host = host;
    }

    public int getMarkedCount() {
        return markedCount;
    }

    public void incrementMarkedCount() {
        this.markedCount++;
    }

    public void resetMarkedCount() {
        this.markedCount = 0;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Player player)) return false;
        return Objects.equals(playerId, player.playerId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(playerId);
    }
}
