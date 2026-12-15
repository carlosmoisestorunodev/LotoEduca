package com.lotoeduca.infrastructure.persistence;

import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.model.Player;
import com.lotoeduca.domain.port.RoomRepository;
import org.springframework.stereotype.Repository;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Repository
public class InMemoryRoomRepository implements RoomRepository {

    private final ConcurrentHashMap<String, GameRoom> rooms = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> sessionToRoomCode = new ConcurrentHashMap<>();

    @Override
    public GameRoom save(GameRoom room) {
        Objects.requireNonNull(room, "room must not be null");
        String code = normalize(room.getRoomCode());
        rooms.put(code, room);

        Set<String> activeSessions = room.getPlayers().stream()
                .map(Player::getSessionId)
                .collect(Collectors.toSet());

        // Purge stale sessions previously mapped to this room (prevents memory leaks)
        sessionToRoomCode.entrySet().removeIf(
                entry -> code.equals(entry.getValue()) && !activeSessions.contains(entry.getKey())
        );
        for (String sessionId : activeSessions) {
            sessionToRoomCode.put(sessionId, code);
        }
        return room;
    }

    @Override
    public Optional<GameRoom> findByCode(String roomCode) {
        if (roomCode == null || roomCode.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(rooms.get(normalize(roomCode)));
    }

    @Override
    public Optional<GameRoom> findBySessionId(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return Optional.empty();
        }
        String roomCode = sessionToRoomCode.get(sessionId);
        if (roomCode != null) {
            Optional<GameRoom> indexed = findByCode(roomCode);
            if (indexed.isPresent()) {
                return indexed;
            }
            sessionToRoomCode.remove(sessionId, roomCode);
        }

        // Fallback scan in case a room was mutated without calling save()
        for (GameRoom room : rooms.values()) {
            boolean match = room.getPlayers().stream()
                    .anyMatch(player -> sessionId.equals(player.getSessionId()));
            if (match) {
                sessionToRoomCode.put(sessionId, normalize(room.getRoomCode()));
                return Optional.of(room);
            }
        }
        return Optional.empty();
    }

    @Override
    public boolean existsByCode(String roomCode) {
        if (roomCode == null || roomCode.isBlank()) {
            return false;
        }
        return rooms.containsKey(normalize(roomCode));
    }

    @Override
    public void deleteByCode(String roomCode) {
        if (roomCode == null || roomCode.isBlank()) {
            return;
        }
        String code = normalize(roomCode);
        rooms.remove(code);
        sessionToRoomCode.entrySet().removeIf(entry -> code.equals(entry.getValue()));
    }

    @Override
    public void unbindSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }
        sessionToRoomCode.remove(sessionId);
    }

    private static String normalize(String roomCode) {
        return roomCode.trim().toUpperCase(Locale.ROOT);
    }
}
