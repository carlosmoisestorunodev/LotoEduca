package com.lotoeduca.domain.port;

public interface RoomSchedulerPort {

    void scheduleOneShot(String roomCode, long delayMs, Runnable task);

    void scheduleAtFixedRate(String roomCode, long intervalSeconds, Runnable task);

    void cancel(String roomCode);
}
