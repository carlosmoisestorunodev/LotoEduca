package com.lotoeduca.domain.port;

public interface EventPublisher {

    /**
     * Broadcasts an event to all subscribers of a room topic (/topic/room/{roomCode}).
     */
    void publishToRoom(String roomCode, Object event);

    /**
     * Publishes a private error event to a specific user session (/user/queue/errors).
     */
    void publishErrorToSession(String sessionId, Object errorEvent);

    /**
     * Publishes a private event to a specific user session queue (e.g. /user/queue/room).
     */
    void publishToSession(String sessionId, String queueDestination, Object event);
}
