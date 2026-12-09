package com.lotoeduca.infrastructure.persistence;

import com.lotoeduca.domain.model.GameRoom;
import com.lotoeduca.domain.port.RoomRepository;
import org.springframework.stereotype.Repository;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryRoomRepository implements RoomRepository {

    private final ConcurrentHashMap<String, GameRoom> rooms = new ConcurrentHashMap<>();

    @Override
    public GameRoom save(GameRoom room) {
        Objects.requireNonNull(room, "room must not be null");
        rooms.put(normalize(room.getRoomCode()), room);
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
        rooms.remove(normalize(roomCode));
    }

    private static String normalize(String roomCode) {
        return roomCode.trim().toUpperCase(Locale.ROOT);
    }
}
