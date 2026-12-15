package com.lotoeduca.domain.port;

import com.lotoeduca.domain.model.GameRoom;

import java.util.Optional;

public interface RoomRepository {

    GameRoom save(GameRoom room);

    Optional<GameRoom> findByCode(String roomCode);

    Optional<GameRoom> findBySessionId(String sessionId);

    boolean existsByCode(String roomCode);

    void deleteByCode(String roomCode);

    void unbindSession(String sessionId);
}
